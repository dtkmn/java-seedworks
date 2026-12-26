# __SERVICE_NAME__ Agent Guide

Java 21 + Spring Boot 4.2.x **Spring WebFlux + R2DBC** reactive service generated from Java Seedworks. See `README.md` for first-run commands and `STARTER.md` for origin provenance.

## Layout
- `src/main/java/` (package `__PACKAGE_NAME__`) — `Application.java`, `web/`, `service/`, `domain/`, `repository/`
- `src/main/resources/db/migration/` — versioned Flyway SQL migrations (`V<n>__description.sql`, run over JDBC at startup)
- `src/main/resources/application*.yaml` — runtime config (`docker`, `structured-logging` profiles)
- `src/test/java/` (package `__PACKAGE_NAME__`) — WebTestClient tests, Testcontainers PostgreSQL/R2DBC integration tests, and tracing checks
- `deploy/helm/spring-service-starter/` — vendored Helm chart + `values-{dev,staging,prod}.yaml`

## Conventions & Guardrails
- **Stay reactive end-to-end:** Use `Mono`/`Flux` and reactive repositories (`CustomerRepository`). Never introduce blocking I/O or JDBC/JPA calls inside WebFlux request handlers.
- **Error contract:** Follow `ApiExceptionHandler.java` and return RFC 9457 `ProblemDetail` with `type`, `title`, `status`, `detail`, `instance` (request URI), and `errors` for validation failures only.
- **Database:** Never edit an already-applied Flyway migration; always add a new versioned SQL file. Keep the `r2dbc-postgresql` version override in `build.gradle` until Spring Boot's BOM ships `1.1.4.RELEASE` or newer (SCRAM 3.4 / CVE-2026-53712).
- **Configuration & secrets:** Supply credentials via environment variables (`.env` is gitignored); never commit secrets or tokens. Keep `SERVER_PORT` (`__APP_PORT__`) and `MANAGEMENT_SERVER_PORT` (`__MANAGEMENT_PORT__`) configurable.
- **Observability:** Prometheus scrapes `/actuator/prometheus`; OTLP export uses `MANAGEMENT_OPENTELEMETRY_TRACING_EXPORT_OTLP_ENDPOINT` (disabled by default); JSON logs use `SPRING_PROFILES_ACTIVE=structured-logging`.
- **Container & supply chain:** Keep the runtime image digest-pinned, non-root (`USER 65532:65532`), and distroless (`CMD ["app.jar"]`). Keep JaCoCo and CycloneDX SBOM wired into `./gradlew check`.
- **Sample domain:** `Customer` is starter scaffolding — replace or extend `domain`, `repository`, `service`, `web`, migrations, and tests together.

## Commands
- Verify (tests + Testcontainers + JaCoCo + SBOM): `./gradlew check`
- Package JAR: `./gradlew bootJar` (`build/libs/app.jar`)
- Focused test: `./gradlew test --tests '*CustomerApiIntegrationTest'`
- Follow the README's first-run instructions to create a private `.env` with a unique database password. Preserve existing credentials.
- `./gradlew bootRun` starts local development. Each smoke script uses its own temporary Compose project and database, so it does not require a disposable copy.
