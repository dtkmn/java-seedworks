package __PACKAGE_NAME__;

import com.fasterxml.jackson.annotation.JsonInclude;
import jakarta.validation.ConstraintViolationException;
import jakarta.validation.ElementKind;
import jakarta.ws.rs.NotFoundException;
import jakarta.ws.rs.WebApplicationException;
import jakarta.ws.rs.core.Response;
import jakarta.ws.rs.core.UriInfo;
import java.util.Map;
import java.util.TreeMap;
import org.jboss.resteasy.reactive.server.ServerExceptionMapper;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.exc.MismatchedInputException;

import static jakarta.ws.rs.core.Response.Status.BAD_REQUEST;
import static jakarta.ws.rs.core.Response.Status.NOT_FOUND;

class CustomerProblems {

    record Problem(String type, String title, int status, String detail, String instance,
                   @JsonInclude(JsonInclude.Include.NON_EMPTY) Map<String, String> errors) {}

    @ServerExceptionMapper
    Response validation(ConstraintViolationException exception, UriInfo uri) {
        Map<String, String> errors = new TreeMap<>();
        for (var violation : exception.getConstraintViolations()) {
            for (var node : violation.getPropertyPath()) {
                if (node.getKind() == ElementKind.PROPERTY) {
                    errors.put(node.getName(), violation.getMessage());
                }
            }
        }
        return errors.isEmpty() ? invalidBody(uri) : problem(BAD_REQUEST, "Request validation failed", uri, errors);
    }

    // Quarkus REST wraps malformed JSON in a WebApplicationException.
    @ServerExceptionMapper
    Response httpError(WebApplicationException exception, UriInfo uri) {
        if (exception.getResponse().getStatus() == 400 && exception.getCause() instanceof JacksonException) {
            return invalidBody(uri);
        }
        return exception.getResponse();
    }

    @ServerExceptionMapper(MismatchedInputException.class)
    Response invalidBody(UriInfo uri) {
        return problem(BAD_REQUEST, "Invalid request body", uri, Map.of());
    }

    @ServerExceptionMapper
    Response notFound(NotFoundException exception, UriInfo uri) {
        return problem(NOT_FOUND, exception.getMessage(), uri, Map.of());
    }

    private static Response problem(Response.Status status, String detail, UriInfo uri, Map<String, String> errors) {
        var body = new Problem("about:blank", status.getReasonPhrase(), status.getStatusCode(),
            detail, uri.getRequestUri().getRawPath(), errors);
        return Response.status(status).type("application/problem+json").entity(body).build();
    }
}
