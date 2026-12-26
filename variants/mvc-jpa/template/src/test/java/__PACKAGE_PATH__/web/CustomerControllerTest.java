package __PACKAGE_NAME__.web;

import __PACKAGE_NAME__.service.CustomerService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import static org.hamcrest.Matchers.containsString;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(CustomerController.class)
class CustomerControllerTest {

    private static final String CUSTOMERS = "/api/v1/customers";

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private CustomerService customerService;

    @Test
    void shouldRejectInvalidCustomerId() throws Exception {
        mockMvc.perform(get(CUSTOMERS + "/abc"))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.detail").value("Invalid request"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"{", ""})
    void shouldRejectUnreadableJson(String body) throws Exception {
        mockMvc.perform(post(CUSTOMERS).contentType(MediaType.APPLICATION_JSON).content(body))
            .andExpect(status().isBadRequest())
            .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
            .andExpect(jsonPath("$.detail").value("Invalid request"))
            .andExpect(jsonPath("$.errors").doesNotExist());
    }

    @Test
    void shouldAdvertiseAllowedMethods() throws Exception {
        mockMvc.perform(put(CUSTOMERS))
            .andExpect(status().isMethodNotAllowed())
            .andExpect(header().string(HttpHeaders.ALLOW, containsString("GET")))
            .andExpect(header().string(HttpHeaders.ALLOW, containsString("POST")))
            .andExpect(jsonPath("$.detail").value("Method Not Allowed"));
    }

    @Test
    void shouldAdvertiseSupportedContentTypes() throws Exception {
        mockMvc.perform(post(CUSTOMERS).contentType(MediaType.TEXT_PLAIN).content("plain text"))
            .andExpect(status().isUnsupportedMediaType())
            .andExpect(header().string(HttpHeaders.ACCEPT, containsString(MediaType.APPLICATION_JSON_VALUE)))
            .andExpect(jsonPath("$.detail").value("Unsupported Media Type"));
    }

    @Test
    void shouldReturnNotFoundForMissingResource() throws Exception {
        mockMvc.perform(get("/actuator/prometheus"))
            .andExpect(status().isNotFound())
            .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
            .andExpect(jsonPath("$.detail").value("Resource not found"));
    }

    @Test
    void shouldReturnUnexpectedProblemDetails() throws Exception {
        when(customerService.findAll()).thenThrow(new RuntimeException("boom"));

        mockMvc.perform(get(CUSTOMERS))
            .andExpect(status().isInternalServerError())
            .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
            .andExpect(jsonPath("$.type").value("about:blank"))
            .andExpect(jsonPath("$.title").value("Internal Server Error"))
            .andExpect(jsonPath("$.status").value(500))
            .andExpect(jsonPath("$.detail").value("Unexpected error"))
            .andExpect(jsonPath("$.instance").value(CUSTOMERS))
            .andExpect(jsonPath("$.errors").doesNotExist());
    }
}
