package __PACKAGE_NAME__;

import io.quarkus.panache.common.Sort;
import jakarta.transaction.Transactional;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import jakarta.ws.rs.Consumes;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.HttpMethod;
import jakarta.ws.rs.NotFoundException;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.PathParam;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.container.ContainerRequestContext;
import jakarta.ws.rs.container.ContainerResponseContext;
import jakarta.ws.rs.core.Context;
import jakarta.ws.rs.core.HttpHeaders;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.PathSegment;
import jakarta.ws.rs.core.UriInfo;
import java.util.Arrays;
import java.util.List;
import org.eclipse.microprofile.openapi.annotations.media.Content;
import org.eclipse.microprofile.openapi.annotations.media.Schema;
import org.eclipse.microprofile.openapi.annotations.responses.APIResponse;
import org.eclipse.microprofile.openapi.annotations.responses.APIResponseSchema;
import org.jboss.resteasy.reactive.RestResponse;
import org.jboss.resteasy.reactive.server.ServerResponseFilter;

@Path(CustomerResource.PATH)
@Produces(MediaType.APPLICATION_JSON)
public class CustomerResource {

    static final String PATH = "/api/v1/customers";
    private static final List<String> COLLECTION = Arrays.stream(PATH.split("/"))
        .filter(segment -> !segment.isEmpty())
        .toList();

    public record CreateCustomer(
        @NotBlank @Size(max = 255) String firstName,
        @NotBlank @Size(max = 255) String lastName
    ) {}

    public record CustomerResponse(Long id, String firstName, String lastName) {
        static CustomerResponse from(Customer customer) {
            return new CustomerResponse(customer.id, customer.firstName, customer.lastName);
        }
    }

    private final CustomerRepository customers;

    public CustomerResource(CustomerRepository customers) {
        this.customers = customers;
    }

    @GET
    public List<CustomerResponse> list() {
        return customers.listAll(Sort.by("id")).stream().map(CustomerResponse::from).toList();
    }

    @GET
    @Path("/{id}")
    @APIResponseSchema(value = CustomerResponse.class, responseCode = "200", responseDescription = "OK")
    @APIResponse(responseCode = "404", description = "Customer not found",
        content = @Content(mediaType = "application/problem+json",
            schema = @Schema(implementation = CustomerProblems.Problem.class)))
    public CustomerResponse get(@PathParam("id") long id) {
        return customers.findByIdOptional(id)
            .map(CustomerResponse::from)
            .orElseThrow(() -> new NotFoundException("Customer not found"));
    }

    @POST
    @Consumes(MediaType.APPLICATION_JSON)
    @APIResponseSchema(value = CustomerResponse.class, responseCode = "201", responseDescription = "Created")
    @APIResponse(responseCode = "400", description = "Invalid customer request",
        content = @Content(mediaType = "application/problem+json",
            schema = @Schema(implementation = CustomerProblems.Problem.class)))
    @Transactional
    public RestResponse<CustomerResponse> create(@NotNull @Valid CreateCustomer request, @Context UriInfo uri) {
        var customer = new Customer(request.firstName(), request.lastName());
        customers.persist(customer);
        return RestResponse.ResponseBuilder
            .create(RestResponse.Status.CREATED, CustomerResponse.from(customer))
            .location(uri.getAbsolutePathBuilder().path(customer.id.toString()).build())
            .build();
    }

    // Quarkus REST 4.0.2.1 omits Allow on 405 and lists the whole class for OPTIONS.
    @ServerResponseFilter
    void advertiseCustomerMethods(ContainerRequestContext request, ContainerResponseContext response) {
        boolean options = response.getStatus() == 200 && HttpMethod.OPTIONS.equals(request.getMethod());
        if (response.getStatus() != 405 && !options) {
            return;
        }

        var path = request.getUriInfo().getPathSegments().stream().map(PathSegment::getPath).toList();
        if (path.equals(COLLECTION)) {
            response.getHeaders().putSingle(HttpHeaders.ALLOW, "GET, HEAD, OPTIONS, POST");
        } else if (!path.isEmpty() && path.subList(0, path.size() - 1).equals(COLLECTION)) {
            response.getHeaders().putSingle(HttpHeaders.ALLOW, "GET, HEAD, OPTIONS");
        }
    }
}
