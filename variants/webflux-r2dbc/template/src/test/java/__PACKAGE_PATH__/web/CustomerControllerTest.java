package __PACKAGE_NAME__.web;

import __PACKAGE_NAME__.service.CustomerService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webflux.test.autoconfigure.WebFluxTest;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.reactive.server.WebTestClient;
import reactor.core.publisher.Flux;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

@WebFluxTest(CustomerController.class)
class CustomerControllerTest {

    private static final String CUSTOMERS = "/api/v1/customers";

    @Autowired
    private WebTestClient webTestClient;

    @MockitoBean
    private CustomerService customerService;

    @Test
    void shouldAdvertiseAllowedMethods() {
        var response = webTestClient.put().uri(CUSTOMERS)
            .exchange()
            .expectStatus().isEqualTo(HttpStatus.METHOD_NOT_ALLOWED)
            .returnResult(Void.class);

        assertThat(response.getResponseHeaders().getAllow()).contains(HttpMethod.GET, HttpMethod.POST);
    }

    @Test
    void shouldRejectUnsupportedContentWithoutExposingTheRequestClass() {
        webTestClient.post().uri(CUSTOMERS)
            .contentType(MediaType.TEXT_PLAIN)
            .bodyValue("plain text")
            .exchange()
            .expectStatus().isEqualTo(HttpStatus.UNSUPPORTED_MEDIA_TYPE)
            .expectBody().jsonPath("$.detail").isEqualTo("Unsupported Media Type");
    }

    @Test
    void shouldReturnUnexpectedProblemDetails() {
        when(customerService.findAll()).thenReturn(Flux.error(new RuntimeException("boom")));

        webTestClient.get()
            .uri(CUSTOMERS)
            .exchange()
            .expectStatus().is5xxServerError()
            .expectHeader().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON)
            .expectBody()
            .jsonPath("$.type").isEqualTo("about:blank")
            .jsonPath("$.title").isEqualTo("Internal Server Error")
            .jsonPath("$.status").isEqualTo(500)
            .jsonPath("$.detail").isEqualTo("Unexpected error")
            .jsonPath("$.instance").isEqualTo(CUSTOMERS)
            .jsonPath("$.errors").doesNotExist();
    }
}
