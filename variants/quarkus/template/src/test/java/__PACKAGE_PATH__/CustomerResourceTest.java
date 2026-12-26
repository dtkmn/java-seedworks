package __PACKAGE_NAME__;

import io.quarkus.test.common.http.TestHTTPResource;
import io.quarkus.test.junit.QuarkusTest;
import io.restassured.response.Response;
import io.restassured.response.ValidatableResponse;
import java.net.URI;
import java.util.Arrays;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static io.restassured.RestAssured.given;
import static io.restassured.http.ContentType.JSON;
import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.blankOrNullString;
import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.endsWith;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.greaterThan;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.hasKey;
import static org.hamcrest.Matchers.not;

@QuarkusTest
public class CustomerResourceTest {

    private static final String CUSTOMERS = "/api/v1/customers";

    @TestHTTPResource(management = true)
    URI management;

    @Test
    public void exposesHealthAndMetricsOnManagementInterface() {
        given().get(management.resolve("/q/health/live")).then()
            .statusCode(200).body("status", equalTo("UP"));
        given().get(management.resolve("/q/health/ready")).then()
            .statusCode(200).body("status", equalTo("UP"))
            .body("checks.name", hasItem("Database connections health check"));
        given().get(management.resolve("/q/metrics")).then()
            .statusCode(200).body(containsString("jvm_memory_used_bytes"));
        given().get("/q/metrics").then().statusCode(404);
    }

    @Test
    public void listsCustomerSeededByFlyway() {
        given().get(CUSTOMERS).then()
            .statusCode(200).contentType(JSON)
            .body("$", hasItem(Map.of("id", 1, "firstName", "John", "lastName", "Doe")));
    }

    @Test
    public void advertisesPostOnTheCustomerCollection() {
        assertAllowed(given().put(CUSTOMERS), 405, "GET", "HEAD", "OPTIONS", "POST");
        assertAllowed(given().options(CUSTOMERS), 200, "GET", "HEAD", "OPTIONS", "POST");
    }

    @ParameterizedTest
    @ValueSource(strings = {"1", "a%2Fb"})
    public void advertisesReadOnlyMethodsOnIndividualCustomers(String id) {
        String path = CUSTOMERS + "/" + id;
        assertAllowed(given().urlEncodingEnabled(false).post(path), 405, "GET", "HEAD", "OPTIONS");
        assertAllowed(given().urlEncodingEnabled(false).options(path), 200, "GET", "HEAD", "OPTIONS");
    }

    @Test
    public void createsAndReadsCustomerAtTheNameLengthLimit() {
        String lastName = "X".repeat(255);
        Response created = given().contentType(JSON)
            .body("""
                {"firstName":"Jane","lastName":"%s"}
                """.formatted(lastName))
            .post(CUSTOMERS);

        created.then().statusCode(201).contentType(JSON).body("id", greaterThan(1));
        int id = created.path("id");
        String path = CUSTOMERS + "/" + id;
        created.then().header("Location", endsWith(path));

        given().get(path).then()
            .statusCode(200).contentType(JSON)
            .body("id", equalTo(id))
            .body("firstName", equalTo("Jane"))
            .body("lastName", equalTo(lastName));
    }

    @Test
    public void reportsBlankAndOverlongNamesByField() {
        Response response = given().contentType(JSON)
            .body("""
                {"firstName":"  ","lastName":"%s"}
                """.formatted("X".repeat(256)))
            .post(CUSTOMERS);

        problem(response, 400, "Bad Request", CUSTOMERS)
            .body("detail", equalTo("Request validation failed"))
            .body("errors.firstName", not(blankOrNullString()))
            .body("errors.lastName", not(blankOrNullString()));
    }

    @ParameterizedTest
    @ValueSource(strings = {"{", "[]", "null", ""})
    public void rejectsInvalidRequestBody(String body) {
        Response response = given().contentType(JSON).body(body).post(CUSTOMERS);
        problem(response, 400, "Bad Request", CUSTOMERS)
            .body("detail", equalTo("Invalid request body"))
            .body("$", not(hasKey("errors")));
    }

    @Test
    public void reportsMissingCustomerWithoutIncludingQueryInInstance() {
        String path = CUSTOMERS + "/999999";
        Response response = given().queryParam("details", true).get(path);
        problem(response, 404, "Not Found", path)
            .body("detail", equalTo("Customer not found"))
            .body("$", not(hasKey("errors")));
    }

    private static void assertAllowed(Response response, int status, String... methods) {
        response.then().statusCode(status);
        var allowed = response.headers().getValues("Allow").stream()
            .flatMap(value -> Arrays.stream(value.split(",\\s*")))
            .toList();
        assertThat(allowed, containsInAnyOrder(methods));
    }

    private static ValidatableResponse problem(Response response, int status, String title, String path) {
        return response.then()
            .statusCode(status).contentType("application/problem+json")
            .body("type", equalTo("about:blank"))
            .body("title", equalTo(title))
            .body("status", equalTo(status))
            .body("instance", equalTo(path));
    }
}
