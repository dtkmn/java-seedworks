package __PACKAGE_NAME__;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.ws.rs.NotFoundException;
import jakarta.ws.rs.ServiceUnavailableException;
import jakarta.ws.rs.WebApplicationException;
import java.time.Duration;
import java.time.LocalDate;
import java.util.List;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.FutureTask;
import java.util.concurrent.Semaphore;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import org.eclipse.microprofile.config.inject.ConfigProperty;
import __PACKAGE_NAME__.OrderClassifier.Intent;

@ApplicationScoped
public class OrderAssistant {
    private final OrderClassifier classifier;
    private final OrderService orders;
    private final long deadlineNanos;
    private final Semaphore slots = new Semaphore(2);

    OrderAssistant(OrderClassifier classifier, OrderService orders,
                   @ConfigProperty(name = "pilot.ai.deadline") Duration deadline) {
        if (deadline.isNegative() || deadline.isZero() || deadline.compareTo(Duration.ofMinutes(1)) > 0) {
            throw new IllegalArgumentException("Deadline must be positive and no greater than 60 seconds");
        }
        this.classifier = classifier;
        this.orders = orders;
        this.deadlineNanos = deadline.toNanos();
    }

    public Reply ask(String owner, Long orderId, String question) {
        if (orderId == null) return clarify();
        if (!slots.tryAcquire()) throw new WebApplicationException(429);
        long end = System.nanoTime() + deadlineNanos;
        var work = new FutureTask<>(() -> infer(owner, orderId, question, end));
        // A cancelled Future can finish before the HTTP client does. Hold the slot until the worker exits.
        Thread.startVirtualThread(() -> {
            try { work.run(); }
            finally { slots.release(); }
        });
        try {
            return work.get(end - System.nanoTime(), TimeUnit.NANOSECONDS);
        } catch (TimeoutException expired) {
            work.cancel(true);
            throw new WebApplicationException(504);
        } catch (InterruptedException interrupted) {
            work.cancel(true);
            Thread.currentThread().interrupt();
            throw new ServiceUnavailableException();
        } catch (ExecutionException failed) {
            if (failed.getCause() instanceof WebApplicationException status) throw status;
            throw new ServiceUnavailableException();
        }
    }

    private Reply infer(String owner, long orderId, String question, long end) {
        checkDeadline(end);
        Intent intent;
        try {
            intent = classifier.classify(question);
        } catch (RuntimeException invalidOrUnavailable) {
            throw new ServiceUnavailableException();
        }
        checkDeadline(end);
        if (intent == Intent.CLARIFY) return clarify();
        var order = orders.findOrder(owner, orderId).orElseThrow(NotFoundException::new);
        checkDeadline(end);
        var shipment = intent == Intent.DELAY_REASON ? orders.findShipment(owner, orderId).orElse(null) : null;
        checkDeadline(end);
        return canonicalReply(order, shipment, intent);
    }

    private static void checkDeadline(long end) {
        if (Thread.currentThread().isInterrupted() || end - System.nanoTime() <= 0) {
            throw new WebApplicationException(504);
        }
    }

    private static Reply canonicalReply(OrderService.OrderFacts order, OrderService.ShipmentFacts shipment, Intent intent) {
        Facts facts = new Facts(order.id(), order.status(), shipment == null ? null : shipment.status(),
            shipment == null ? null : shipment.delayReason(), shipment == null ? null : shipment.estimatedDelivery());
        List<Evidence> evidence = shipment != null
            ? List.of(new Evidence("order", order.id()), new Evidence("shipment", order.id()))
            : List.of(new Evidence("order", order.id()));
        String answer = "Order " + order.id() + " status is " + order.status() + ".";
        if (intent == Intent.DELAY_REASON) {
            if (shipment == null) answer += " No shipment information is recorded.";
            else {
                answer += " Shipment status is " + shipment.status() + ".";
                answer += shipment.delayReason() == null || shipment.delayReason().isBlank()
                    ? " No delay reason is recorded." : " Recorded delay reason: " + shipment.delayReason() + ".";
                answer += shipment.estimatedDelivery() == null
                    ? " No estimated delivery date is recorded."
                    : " Recorded estimated delivery date: " + shipment.estimatedDelivery() + ".";
            }
        }
        return new Reply("ANSWER", answer, facts, evidence);
    }

    private static Reply clarify() {
        return new Reply("CLARIFY", "Please provide an order number and ask about its status or delay reason.",
            null, List.of());
    }

    public record Reply(String outcome, String answer, Facts facts, List<Evidence> evidence) {}
    public record Facts(long orderId, String orderStatus, String shipmentStatus, String delayReason,
                        LocalDate estimatedDelivery) {}
    public record Evidence(String source, long orderId) {}
}
