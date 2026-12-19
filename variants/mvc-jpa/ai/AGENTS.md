# __SERVICE_NAME__ Agent Guide

Experimental Java 21 + Spring Boot 4.2.x **Spring MVC + JPA** order-support service with optional **Spring AI + Ollama** classification, generated from Java Seedworks. Local host and Docker Compose only — **no Helm chart or production authentication**. See `README.md` for first-run commands and `STARTER.md` for provenance.

## Layout
- `src/main/java/` (package `__PACKAGE_NAME__`): `ai/` (`OrderAssistant`, `OrderTools`, `InvocationBudget`), `security/` (`LocalBearerSecurityConfiguration`, local fixture only), `web/`, `service/`, `domain/`, `repository/`
- `src/main/resources/` — `application.yaml`, `application-docker.yaml`, `application-ai.yaml`, and Flyway `db/migration/`
- `gradle/ai.gradle` — opt-in Spring AI dependencies and Ollama test tasks
- `src/test/java/` (package `__PACKAGE_NAME__`) — deterministic `ScriptedOllama` tests, auth startup checks, and opt-in `OllamaOrderEvaluationTest`

## Conventions & Guardrails
- **Preserve data isolation:** The model performs intent-only classification (`STATUS`, `DELAY_REASON`, `CLARIFY`). Never send application records, authenticated caller identity, or tool definitions to the model; Java owns authorized, owner-scoped read-only lookups and constructs factual answers.
- **Keep bounds & timeouts:** Respect `InvocationBudget` (one model call, two Java lookups, bounded concurrency/tokens/deadlines, no retries). Do not log prompt/result content, tokens, or caller identifiers.
- **Auth & CSRF:** `LocalBearerSecurityConfiguration` is a non-production local fixture requiring distinct >=32-character Bearer tokens via `Authorization` header (constant-time SHA-256). Keep CSRF enabled (Bearer exemption stays intact) and loopback binding (`127.0.0.1:__APP_PORT__` / `127.0.0.1:__MANAGEMENT_PORT__`).
- **Error contract:** Extend `BaseApiExceptionHandler` (`ApiExceptionHandler.java`) for RFC 9457 `ProblemDetail` responses with `instance` set to the request URI.
- **Database:** Never edit already-applied Flyway migrations (`V1`, `V2`); always add a new versioned SQL file.
- **Tests:** Ordinary `./gradlew check` uses `ScriptedOllama` and disposable PostgreSQL — never require a live Ollama server or download models in default tests.
- **Scope boundary:** Replace `PurchaseOrder`/`Shipment` and the local auth fixture with real domain/identity logic before production use; do not add MCP or claim Helm support unless explicitly requested.

## Commands
- Verify (fake-model tests + Testcontainers + JaCoCo + SBOM): `./gradlew check bootJar`
- Opt-in live Ollama evaluation: `OLLAMA_MODEL='<installed-model>' ./gradlew ollamaTest` (`ollamaExploreTest`, `ollamaHeldoutTest`)
- **Caution:** `scripts/dev-smoke-test.sh` and `scripts/smoke-test.sh` remove disposable database volumes; run them only from a separate copy.
