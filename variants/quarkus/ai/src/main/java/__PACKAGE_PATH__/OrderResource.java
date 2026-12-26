package __PACKAGE_NAME__;

import jakarta.ws.rs.BadRequestException;
import jakarta.ws.rs.Consumes;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.NotFoundException;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.PathParam;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.ServiceUnavailableException;
import jakarta.ws.rs.WebApplicationException;
import jakarta.ws.rs.core.Context;
import jakarta.ws.rs.core.HttpHeaders;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import jakarta.ws.rs.core.UriInfo;
import java.util.Set;
import org.eclipse.microprofile.config.inject.ConfigProperty;
import org.jboss.resteasy.reactive.server.ServerExceptionMapper;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.DeserializationFeature;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

@Path("/api")
@Produces(MediaType.APPLICATION_JSON)
public class OrderResource {
    private static final String QUESTION_FIELD = "question";
    private static final Set<String> SUPPORT_FIELDS = Set.of(QUESTION_FIELD, "orderId");
    private static final JsonMapper JSON = JsonMapper.builder()
        .enable(DeserializationFeature.FAIL_ON_READING_DUP_TREE_KEY)
        .enable(DeserializationFeature.FAIL_ON_TRAILING_TOKENS).build();

    private final LocalBearer callers;
    private final OrderService orders;
    private final OrderAssistant assistant;
    private final boolean enabled;

    OrderResource(LocalBearer callers, OrderService orders, OrderAssistant assistant,
                  @ConfigProperty(name = "pilot.ai.enabled") boolean enabled) {
        this.callers = callers;
        this.orders = orders;
        this.assistant = assistant;
        this.enabled = enabled;
    }

    @GET
    @Path("/v1/orders/{id}")
    public OrderService.OrderFacts order(@Context HttpHeaders headers, @PathParam("id") String id) {
        String owner = callers.owner(headers);
        long orderId;
        try {
            orderId = Long.parseLong(id);
        } catch (NumberFormatException invalid) {
            throw new BadRequestException();
        }
        if (orderId <= 0) throw new BadRequestException();
        return orders.findOrder(owner, orderId).orElseThrow(NotFoundException::new);
    }

    @POST
    @Path("/ai/order-support")
    @Consumes(MediaType.APPLICATION_JSON)
    public OrderAssistant.Reply support(@Context HttpHeaders headers, byte[] body) {
        String owner = callers.owner(headers);
        if (body == null) throw new BadRequestException();
        JsonNode request;
        try {
            request = JSON.readTree(body);
        } catch (JacksonException malformed) {
            throw new BadRequestException();
        }
        if (request == null || !request.isObject() || !request.path(QUESTION_FIELD).isString()
                || !SUPPORT_FIELDS.containsAll(request.propertyNames())) {
            throw new BadRequestException();
        }
        String question = request.path(QUESTION_FIELD).asString();
        if (question.isBlank() || question.length() > 1000) throw new BadRequestException();
        Long orderId = null;
        JsonNode id = request.path("orderId");
        if (!id.isMissingNode() && !id.isNull()) {
            if (!id.isIntegralNumber() || !id.canConvertToLong() || id.asLong() <= 0) throw new BadRequestException();
            orderId = id.asLong();
        }
        if (!enabled) throw new ServiceUnavailableException();
        return assistant.ask(owner, orderId, question);
    }

    @ServerExceptionMapper
    Response problem(WebApplicationException exception, UriInfo uri) {
        int status = exception.getResponse().getStatus();
        if (status == 401) return exception.getResponse();
        String path = uri.getRequestUri().getRawPath();
        String detail = switch (status) {
            case 400 -> path.equals("/api/ai/order-support") ? "Invalid support request" : "Invalid request";
            case 404 -> "Order not accessible";
            case 429 -> "Assistant capacity reached";
            case 503 -> "Assistant unavailable";
            case 504 -> "Assistant deadline exceeded";
            default -> "Unexpected error";
        };
        String title = Response.Status.fromStatusCode(status).getReasonPhrase();
        return Response.status(status).type("application/problem+json")
            .entity(new Problem("about:blank", title, status, detail, path)).build();
    }

    record Problem(String type, String title, int status, String detail, String instance) {}
}
