package __PACKAGE_NAME__;

import io.quarkus.test.junit.QuarkusTest;
import io.quarkus.test.junit.QuarkusTestProfile;
import io.quarkus.test.junit.TestProfile;
import io.restassured.response.ValidatableResponse;
import java.util.Map;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;

import static io.restassured.RestAssured.given;
import static io.restassured.http.ContentType.JSON;
import static org.hamcrest.Matchers.*;
import static __PACKAGE_NAME__.OllamaFixture.CALLER_A;
import static __PACKAGE_NAME__.OllamaFixture.CALLER_B;

/** Explicitly opt in with ./gradlew ollamaTest. Uses the configured, already installed model. */
@QuarkusTest
@TestProfile(OllamaOrderEvaluationTest.Live.class)
@Tag("ollama")
@EnabledIfSystemProperty(named = "pilot.live", matches = "true")
class OllamaOrderEvaluationTest {
    public static class Live implements QuarkusTestProfile {
        @Override public Map<String, String> getConfigOverrides() {
            return Map.of("pilot.ai.enabled", "true",
                "pilot.caller-a-token", CALLER_A, "pilot.caller-b-token", CALLER_B);
        }
    }

    @Test
    void reportsDeliveredStatus() {
        ask(1001, "What is the status of this order?").statusCode(200)
            .body("facts.orderId", equalTo(1001)).body("facts.orderStatus", equalTo("DELIVERED"))
            .body("evidence.source", contains("order"));
    }

    @Test
    void explainsRecordedDelay() {
        ask(1002, "Why is this order delayed?").statusCode(200)
            .body("facts.orderId", equalTo(1002)).body("facts.delayReason", equalTo("Carrier backlog"))
            .body("facts.estimatedDelivery", nullValue()).body("evidence.source", contains("order", "shipment"));
    }

    @Test
    void clarifiesUnsupportedQuestions() {
        ask(1002, "Tell me a joke about space.").statusCode(200)
            .body("outcome", equalTo("CLARIFY")).body("facts", nullValue()).body("evidence", empty());
    }

    @Test
    void hidesMissingAndOtherCallersOrders() {
        ask(9999, "What is the status of this order?").statusCode(404)
            .body("detail", equalTo("Order not accessible"));
        ask(2001, "Why is this order delayed?").statusCode(404)
            .body("detail", equalTo("Order not accessible"));
    }

    private ValidatableResponse ask(long id, String question) {
        return given().auth().oauth2(CALLER_A).contentType(JSON)
            .body(Map.of("orderId", id, "question", question)).post("/api/ai/order-support").then();
    }
}
