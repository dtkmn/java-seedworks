package __PACKAGE_NAME__;

import jakarta.ws.rs.WebApplicationException;
import java.time.Duration;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import org.junit.jupiter.api.Test;

import static java.util.concurrent.TimeUnit.SECONDS;
import static org.junit.jupiter.api.Assertions.*;

class OrderAssistantTest {
    @Test
    void timedOutClassifiersKeepBothSlotsUntilTheirWorkersExit() throws Exception {
        var entered = new CountDownLatch(2);
        var interrupted = new CountDownLatch(2);
        var release = new CountDownLatch(1);
        var workers = new CopyOnWriteArrayList<Thread>();
        var classifier = new OrderClassifier(null) {
            @Override Intent classify(String question) {
                workers.add(Thread.currentThread());
                entered.countDown();
                while (release.getCount() > 0) {
                    try {
                        release.await();
                    } catch (InterruptedException cancelled) {
                        // Simulate an in-flight provider that cannot stop immediately.
                        interrupted.countDown();
                    }
                }
                return Intent.CLARIFY;
            }
        };
        var assistant = new OrderAssistant(classifier, null, Duration.ofSeconds(1));
        try (var callers = Executors.newVirtualThreadPerTaskExecutor()) {
            var first = callers.submit(() -> status(assistant));
            var second = callers.submit(() -> status(assistant));
            assertTrue(entered.await(3, SECONDS));
            assertEquals(429, status(assistant));
            assertEquals(504, first.get(3, SECONDS));
            assertEquals(504, second.get(3, SECONDS));
            assertTrue(interrupted.await(3, SECONDS));
            assertEquals(429, status(assistant));
            assertEquals(2, workers.size());
        } finally {
            release.countDown();
            for (Thread worker : workers) assertTrue(worker.join(Duration.ofSeconds(3)));
        }
        assertEquals("CLARIFY", assistant.ask("caller-a", 1001L, "Help?").outcome());
    }

    private static int status(OrderAssistant assistant) {
        return assertThrows(WebApplicationException.class,
            () -> assistant.ask("caller-a", 1001L, "Help?")).getResponse().getStatus();
    }
}
