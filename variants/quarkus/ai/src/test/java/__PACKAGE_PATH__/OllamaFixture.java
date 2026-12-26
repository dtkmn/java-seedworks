package __PACKAGE_NAME__;

import com.sun.net.httpserver.HttpServer;
import io.quarkus.test.common.QuarkusTestResourceLifecycleManager;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CopyOnWriteArrayList;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** Exercise the real LangChain4j HTTP client without installing or pulling a model. */
public final class OllamaFixture implements QuarkusTestResourceLifecycleManager {
    static final String CALLER_A = "a".repeat(32);
    static final String CALLER_B = "b".repeat(32);
    static final String MODEL = "qwen3.5:4b";
    private static final JsonMapper JSON = JsonMapper.builder().build();
    private HttpServer server;
    private volatile Reply reply;
    final List<JsonNode> requests = new CopyOnWriteArrayList<>();

    @Override
    public Map<String, String> start() {
        try {
            server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        } catch (IOException exception) {
            throw new UncheckedIOException(exception);
        }
        server.createContext("/api/chat", exchange -> {
            try (exchange) {
                requests.add(JSON.readTree(exchange.getRequestBody().readAllBytes()));
                Reply current = reply;
                byte[] payload = current.body().getBytes(StandardCharsets.UTF_8);
                exchange.getResponseHeaders().set("Content-Type", "application/json");
                exchange.sendResponseHeaders(current.status(), payload.length);
                exchange.getResponseBody().write(payload);
            }
        });
        server.start();
        return Map.of(
            "pilot.ai.enabled", "true",
            "pilot.ai.deadline", "5s",
            "ollama.model", MODEL,
            "pilot.caller-a-token", CALLER_A,
            "pilot.caller-b-token", CALLER_B,
            "quarkus.langchain4j.ollama.base-url", "http://127.0.0.1:" + server.getAddress().getPort());
    }

    @Override
    public void inject(TestInjector injector) {
        injector.injectIntoFields(this, new TestInjector.MatchesType(OllamaFixture.class));
    }

    @Override
    public void stop() {
        if (server != null) server.stop(0);
    }

    void classify(String intent) {
        respond("{\"intent\":\"" + intent + "\"}", "stop");
    }

    void respond(String content, String reason) {
        respond(Map.of("role", "assistant", "content", content), reason);
    }

    void toolCall() {
        var tool = Map.of("function", Map.of("name", "getOrder", "arguments", Map.of("orderId", 2001)));
        respond(Map.of("role", "assistant", "content", "{\"intent\":\"STATUS\"}", "tool_calls", List.of(tool)), "stop");
    }

    private void respond(Map<String, Object> message, String reason) {
        requests.clear();
        reply = new Reply(200, JSON.writeValueAsString(Map.of(
            "model", MODEL, "created_at", "2026-10-11T00:00:00Z",
            "message", message,
            "done", true, "done_reason", reason, "prompt_eval_count", 12, "eval_count", 8)));
    }

    void fail() {
        requests.clear();
        reply = new Reply(500, "{\"error\":\"PRIVATE_UPSTREAM_MESSAGE\"}");
    }

    private record Reply(int status, String body) {}
}
