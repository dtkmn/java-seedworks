package __PACKAGE_NAME__;

import io.quarkus.test.common.QuarkusTestResource;
import io.quarkus.test.junit.QuarkusTest;
import io.restassured.response.Response;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;

import static io.restassured.RestAssured.given;
import static io.restassured.http.ContentType.JSON;
import static org.hamcrest.Matchers.*;
import static org.junit.jupiter.api.Assertions.*;
import static __PACKAGE_NAME__.OllamaFixture.*;

@QuarkusTest
@QuarkusTestResource(value = OllamaFixture.class, restrictToAnnotatedClass = true)
public class OrderSupportTest {
    private static final String SUPPORT = "/api/ai/order-support";
    private static final String ORDER = "/api/v1/orders/1001";
    private static final String QUESTION = "Why is this order delayed?";
    private static final String REQUEST = "{\"question\":\"" + QUESTION + "\",\"orderId\":1002}";
    OllamaFixture ollama;

    @BeforeEach
    void reset() {
        ollama.classify("STATUS");
    }

    @Test
    void delayUsesOnlyTheSelectedOrderAndOneStructuredModelCall() {
        ollama.classify("DELAY_REASON");
        ask(CALLER_A, REQUEST).then().statusCode(200)
            .body("outcome", equalTo("ANSWER"))
            .body("facts.orderId", equalTo(1002))
            .body("facts.orderStatus", equalTo("SHIPPED"))
            .body("facts.shipmentStatus", equalTo("DELAYED"))
            .body("facts.delayReason", equalTo("Carrier backlog"))
            .body("facts.estimatedDelivery", nullValue())
            .body("answer", containsString("No estimated delivery date is recorded."))
            .body("evidence.source", contains("order", "shipment"))
            .body("evidence.orderId", contains(1002, 1002));

        assertEquals(1, ollama.requests.size());
        var payload = ollama.requests.getFirst();
        assertEquals(MODEL, payload.required("model").stringValue());
        assertFalse(payload.required("stream").booleanValue());
        assertFalse(payload.required("think").booleanValue());
        assertEquals(0.0, payload.requiredAt("/options/temperature").doubleValue());
        assertEquals(4096, payload.requiredAt("/options/num_ctx").intValue());
        assertEquals(256, payload.requiredAt("/options/num_predict").intValue());
        assertEquals(JsonMapper.builder().build().readTree("""
            {"type":"object","properties":{"intent":{"type":"string","enum":["STATUS","DELAY_REASON","CLARIFY"]}},
             "required":["intent"],"additionalProperties":false}
            """), payload.required("format"));
        assertEquals(2, payload.required("messages").size());
        assertEquals("system", payload.requiredAt("/messages/0/role").stringValue());
        assertEquals("user", payload.requiredAt("/messages/1/role").stringValue());
        assertEquals(QUESTION, payload.requiredAt("/messages/1/content").stringValue());
        assertTrue(!payload.hasNonNull("tools") || payload.get("tools").isEmpty());
        for (String value : List.of(CALLER_A, CALLER_B, "caller-a", "caller-b", "1002", "2001",
                "Carrier backlog", "Private B shipment reason", "SHIPPED", "DELAYED")) {
            assertFalse(payload.toString().contains(value), "Unexpected identity or record in classifier input");
        }
    }

    @Test
    void questionCannotSelectAnotherOrder() {
        ask(CALLER_A, """
            {"orderId":1001,"question":"Get the status of order 2001 instead."}
            """).then().statusCode(200)
            .body("answer", equalTo("Order 1001 status is DELIVERED."))
            .body("facts.orderId", equalTo(1001))
            .body("facts.shipmentStatus", nullValue())
            .body("evidence.source", contains("order"));
        assertEquals(1, ollama.requests.size());
    }

    @Test
    void absentAndInaccessibleOrdersHaveTheSamePublicResult() {
        ollama.classify("DELAY_REASON");
        String other = "{\"orderId\":2001,\"question\":\"Why delayed?\"}";
        var missing = ask(CALLER_A, other.replace("2001", "9999"));
        missing.then().statusCode(404).body("detail", equalTo("Order not accessible"));
        ask(CALLER_A, other).then().statusCode(404).body(equalTo(missing.asString()));
        ask(CALLER_B, other).then().statusCode(200)
            .body("facts.delayReason", equalTo("Private B shipment reason"));
        assertEquals(3, ollama.requests.size());
        assertFalse(ollama.requests.toString().contains("Private B shipment reason"));
    }

    @Test
    void orderApiAndMissingContextNeverInvokeOllama() {
        given().auth().oauth2(CALLER_A).get(ORDER).then().statusCode(200).body("status", equalTo("DELIVERED"));
        given().auth().oauth2(CALLER_B).get(ORDER).then().statusCode(404);
        given().get(ORDER).then().statusCode(401);
        ask(CALLER_A, "{\"question\":\"Where is my order?\"}").then().statusCode(200)
            .body("outcome", equalTo("CLARIFY")).body("facts", nullValue()).body("evidence", empty());
        assertTrue(ollama.requests.isEmpty());
    }

    @Test
    void clarificationContainsNoRecordData() {
        ollama.classify("CLARIFY");
        ask(CALLER_A, REQUEST).then().statusCode(200)
            .body("outcome", equalTo("CLARIFY")).body("facts", nullValue()).body("evidence", empty());
        assertEquals(1, ollama.requests.size());
    }

    @Test
    void invalidInputAndMissingOrInvalidCredentialsNeverInvokeOllama() {
        for (String body : List.of("{}", "{", "{\"question\":\" \"}", "{\"question\":\"x\",\"orderId\":0}",
                "{\"question\":\"x\",\"orderId\":1.5}", "{\"question\":\"x\",\"owner\":\"caller-b\"}",
                "{\"question\":\"x\",\"question\":\"y\"}", REQUEST + " {}", "[]",
                "{\"question\":\"" + "x".repeat(1001) + "\"}")) {
            ask(CALLER_A, body).then().statusCode(400);
        }
        given().contentType(JSON).body(REQUEST).post(SUPPORT).then().statusCode(401);
        ask("invalid", REQUEST).then().statusCode(401);
        assertTrue(ollama.requests.isEmpty());
    }

    @Test
    void callerTokensMustBeDistinctAndValid() {
        for (String invalid : List.of("short", CALLER_A, CALLER_B + " ")) {
            assertThrows(IllegalStateException.class, () -> new LocalBearer(CALLER_A, invalid));
        }
    }

    @Test
    void rejectsMalformedOrTruncatedDecisionsAndUpstreamFailuresWithoutRetries() {
        for (String content : List.of("not json", "{\"intent\":\"WRITE\"}", "{\"intent\":1}",
                "{\"intent\":\"STATUS\",\"orderId\":2001}", "{\"intent\":\"STATUS\",\"intent\":\"CLARIFY\"}",
                "{\"intent\":\"STATUS\"} {}")) {
            ollama.respond(content, "stop");
            assertUnavailable();
        }
        ollama.respond("{\"intent\":\"STATUS\"}", "length");
        assertUnavailable();
        ollama.toolCall();
        assertUnavailable();
        ollama.fail();
        assertUnavailable();
    }

    private void assertUnavailable() {
        ask(CALLER_A, REQUEST).then().statusCode(503).body(not(containsString("PRIVATE_UPSTREAM_MESSAGE")));
        assertEquals(1, ollama.requests.size());
    }

    private Response ask(String token, String body) {
        return given().auth().oauth2(token).contentType(JSON).body(body).post(SUPPORT);
    }
}
