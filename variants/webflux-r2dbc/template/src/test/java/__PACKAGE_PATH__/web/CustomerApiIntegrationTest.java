package __PACKAGE_NAME__.web;

import io.r2dbc.spi.Connection;
import io.r2dbc.spi.ConnectionFactory;
import java.sql.SQLException;
import java.time.Duration;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.r2dbc.autoconfigure.R2dbcProperties;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.boot.webtestclient.autoconfigure.AutoConfigureWebTestClient;
import org.springframework.http.MediaType;
import org.springframework.test.web.reactive.server.WebTestClient;
import org.testcontainers.postgresql.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import reactor.core.publisher.Flux;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureWebTestClient
@Testcontainers
class CustomerApiIntegrationTest {

    private static final String CUSTOMERS = "/api/v1/customers";

    @Container
    @ServiceConnection
    static PostgreSQLContainer postgres = new PostgreSQLContainer("postgres:17");

    @Autowired
    private WebTestClient webTestClient;

    @Autowired
    private ConnectionFactory connectionFactory;

    @Autowired
    private R2dbcProperties r2dbc;

    @Test
    void shouldReturnSeededCustomer() {
        webTestClient.get()
            .uri(CUSTOMERS)
            .exchange()
            .expectStatus().isOk()
            .expectBody()
            .jsonPath("$[?(@.firstName == 'John' && @.lastName == 'Doe')]").isNotEmpty();
    }

    @Test
    void shouldServeFirstReadAfterIdleConnectionsAreDropped() throws SQLException {
        dropIdleConnections();

        webTestClient.get()
            .uri(CUSTOMERS + "/1")
            .exchange()
            .expectStatus().isOk()
            .expectBody()
            .jsonPath("$.firstName").isEqualTo("John");
    }

    @Test
    void shouldCreateOnlyOneCustomerAfterIdleConnectionsAreDropped() throws SQLException {
        dropIdleConnections();

        String lastName = "L".repeat(255);
        webTestClient.post()
            .uri(CUSTOMERS)
            .contentType(MediaType.APPLICATION_JSON)
            .bodyValue("""
                {"firstName":"Ada","lastName":"%s"}
                """.formatted(lastName))
            .exchange()
            .expectStatus().isCreated()
            .expectBody()
            .jsonPath("$.id").isNumber()
            .jsonPath("$.firstName").isEqualTo("Ada")
            .jsonPath("$.lastName").isEqualTo(lastName);

        assertThat(queryCount("SELECT count(*) FROM customer WHERE first_name = 'Ada'")).isOne();
    }

    @Test
    void shouldReturnNotFoundProblemDetails() {
        webTestClient.get()
            .uri(CUSTOMERS + "/999?details=true")
            .exchange()
            .expectStatus().isNotFound()
            .expectHeader().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON)
            .expectBody()
            .jsonPath("$.type").isEqualTo("about:blank")
            .jsonPath("$.title").isEqualTo("Not Found")
            .jsonPath("$.status").isEqualTo(404)
            .jsonPath("$.detail").isEqualTo("Customer not found")
            .jsonPath("$.instance").isEqualTo(CUSTOMERS + "/999")
            .jsonPath("$.errors").doesNotExist();
    }

    @Test
    void shouldReportBlankAndOverlongNamesByField() {
        webTestClient.post()
            .uri(CUSTOMERS)
            .contentType(MediaType.APPLICATION_JSON)
            .bodyValue("""
                {"firstName":"","lastName":"%s"}
                """.formatted("L".repeat(256)))
            .exchange()
            .expectStatus().isBadRequest()
            .expectHeader().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON)
            .expectBody()
            .jsonPath("$.type").isEqualTo("about:blank")
            .jsonPath("$.title").isEqualTo("Bad Request")
            .jsonPath("$.status").isEqualTo(400)
            .jsonPath("$.detail").isEqualTo("Request validation failed")
            .jsonPath("$.instance").isEqualTo(CUSTOMERS)
            .jsonPath("$.errors.firstName").isEqualTo("must not be blank")
            .jsonPath("$.errors.lastName").isNotEmpty();
    }

    private void dropIdleConnections() throws SQLException {
        // Hold the entire pool before releasing it so no healthy sessions escape the reset.
        int poolSize = r2dbc.getPool().getMaxSize();
        Flux.range(0, poolSize)
            .flatMap(i -> connectionFactory.create())
            .collectList()
            .flatMapMany(Flux::fromIterable)
            .flatMap(Connection::close)
            .blockLast(Duration.ofSeconds(10));

        assertThat(queryCount("""
            SELECT count(*) FILTER (WHERE pg_terminate_backend(pid, 5000))
            FROM pg_stat_activity
            WHERE datname = current_database() AND usename = current_user
              AND backend_type = 'client backend' AND state = 'idle'
            """)).isEqualTo(poolSize);
    }

    private static int queryCount(String sql) throws SQLException {
        try (var admin = postgres.createConnection("");
             var statement = admin.prepareStatement(sql);
             var result = statement.executeQuery()) {
            assertThat(result.next()).isTrue();
            return result.getInt(1);
        }
    }
}
