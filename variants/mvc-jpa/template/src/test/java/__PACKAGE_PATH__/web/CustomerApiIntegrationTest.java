package __PACKAGE_NAME__.web;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Testcontainers
class CustomerApiIntegrationTest {

    private static final String CUSTOMERS = "/api/v1/customers";

    @Container
    @ServiceConnection
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:17");

    @Autowired
    private MockMvc mockMvc;

    @Test
    void shouldReturnSeededCustomer() throws Exception {
        mockMvc.perform(get(CUSTOMERS))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$[?(@.firstName == 'John' && @.lastName == 'Doe')]").isNotEmpty());
    }

    @Test
    void shouldCreateCustomerAtTheNameLengthLimit() throws Exception {
        String lastName = "D".repeat(255);
        mockMvc.perform(post(CUSTOMERS)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {"firstName":"Jane","lastName":"%s"}
                    """.formatted(lastName)))
            .andExpect(status().isCreated())
            .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
            .andExpect(jsonPath("$.id").isNumber())
            .andExpect(jsonPath("$.firstName").value("Jane"))
            .andExpect(jsonPath("$.lastName").value(lastName));
    }

    @Test
    void shouldReturnNotFoundErrorEnvelope() throws Exception {
        mockMvc.perform(get(CUSTOMERS + "/999?details=true"))
            .andExpect(status().isNotFound())
            .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
            .andExpect(jsonPath("$.type").value("about:blank"))
            .andExpect(jsonPath("$.title").value("Not Found"))
            .andExpect(jsonPath("$.status").value(404))
            .andExpect(jsonPath("$.detail").value("Customer not found"))
            .andExpect(jsonPath("$.instance").value(CUSTOMERS + "/999"))
            .andExpect(jsonPath("$.errors").doesNotExist());
    }

    @Test
    void shouldReportBlankAndOverlongNamesByField() throws Exception {
        mockMvc.perform(post(CUSTOMERS)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {"firstName":"","lastName":"%s"}
                    """.formatted("D".repeat(256))))
            .andExpect(status().isBadRequest())
            .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
            .andExpect(jsonPath("$.type").value("about:blank"))
            .andExpect(jsonPath("$.title").value("Bad Request"))
            .andExpect(jsonPath("$.status").value(400))
            .andExpect(jsonPath("$.detail").value("Request validation failed"))
            .andExpect(jsonPath("$.instance").value(CUSTOMERS))
            .andExpect(jsonPath("$.errors.firstName").value("must not be blank"))
            .andExpect(jsonPath("$.errors.lastName").isNotEmpty());
    }
}
