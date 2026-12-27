# __SERVICE_NAME__

Spring WebFlux + R2DBC starter service generated from Java Seedworks.

The copied starter scaffold is covered by the [MIT License](LICENSE). Retain its
copyright and permission notice when distributing copies or substantial portions.
Third-party components, including the Gradle wrapper, retain their own licenses
and notices. The application owner chooses the license for their own additions.

## Stack
- Java 21
- Spring Boot
- Spring WebFlux
- Spring Data R2DBC
- PostgreSQL
- Flyway
- RFC 9457 problem details
- Actuator + Prometheus + OTLP-ready tracing
- Docker + Docker Compose
- CycloneDX SBOM output
- JaCoCo coverage reports
- Helm for Kubernetes deployment

## Local development

Run commands from this generated service directory with a Java 21 JDK and a
running Docker engine with Docker Compose v2. Install OpenSSL for password
generation, plus Bash and `curl` for the smoke scripts.

Create a private `.env` with a random password on first use. This preserves
any existing file. See `.env.example` for optional settings.

```bash
[ -e .env ] || (umask 077; set -C; password=$(openssl rand -hex 32) && echo "POSTGRES_PASSWORD=$password" > .env)
```

Keep `.env` out of Git. Start the service in the foreground. By default,
`bootRun` binds both the application and management endpoints to loopback.

```bash
./gradlew bootRun
```

Spring Boot uses `compose.yaml` to start PostgreSQL on a free loopback port and
configure the database connection. Flyway creates the schema and seeds a customer.
Once startup completes, use a second terminal:

```bash
curl -fsS http://localhost:__APP_PORT__/api/v1/customers
```

A fresh database returns:

```json
[{"id":1,"firstName":"John","lastName":"Doe"}]
```

Health is available at `http://localhost:__MANAGEMENT_PORT__/actuator/health`.
Press Ctrl-C in the application terminal to stop the application and its managed
PostgreSQL container. Restart with `./gradlew bootRun`; data survives while you keep
the database container. If you started PostgreSQL separately, stop it with
`docker compose -f compose.yaml --env-file .env stop`.

If the application ports are occupied, set process environment variables:

```bash
SERVER_PORT=18080 MANAGEMENT_SERVER_PORT=18081 ./gradlew bootRun
```

Use the overridden ports in requests. `APP_HOST_PORT` and `MANAGEMENT_HOST_PORT`
in `.env` configure the container workflow and smoke scripts, not a plain `bootRun`.

## Build, test, and extend

- `./gradlew check`: run the tests and produce coverage and SBOM reports. Integration tests use disposable PostgreSQL containers, so Docker must be running.
- `./gradlew bootJar`: package the application as `build/libs/app.jar`.
- `./gradlew test --tests '*CustomerApiIntegrationTest'`: run a focused API integration check while developing.

Extend the `web`, `service`, `domain`, and `repository` packages under your chosen
Java package in `src/main/java`. Add database changes as new versioned SQL files in
`src/main/resources/db/migration`; keep migrations that have already been applied
unchanged. Keep configuration in `src/main/resources/application.yaml`, with
credentials supplied through the environment. Add API and persistence coverage
under `src/test/java`, using the existing customer tests as examples. Keep request handling non-blocking and compose Reactor publishers rather than calling `block()` or manually subscribing. Coding agents can start with `AGENTS.md`.

### Replace `Customer` with your first resource
1. Add a new versioned migration in `src/main/resources/db/migration/` (keep `V1` untouched if already applied).
2. Add your record/entity, request, and response types under `domain/`.
3. Add a reactive R2DBC repository under `repository/`.
4. Add reactive service and controller classes under `service/` and `web/`, keeping RFC 9457 errors via `ApiExceptionHandler`.
5. Update or add WebTestClient and Testcontainers integration tests under `src/test/java`, then run `./gradlew check`.

## Disposable smoke checks

Use available ports for each check.

- `./scripts/dev-smoke-test.sh`: start `bootRun`, check health and the seeded API, then stop it.
- `./scripts/smoke-test.sh`: build and start the packaged container, then check health and the seeded API.

Each run generates its own Compose project name and database password, then
removes only that project's resources on exit. The scripts work without `.env`.
If it exists, they read only numeric port overrides such as `APP_HOST_PORT=18080`.
Ports set in the shell take precedence over values in `.env`.

## Local container workflow

To run the application and PostgreSQL entirely in containers, use this alternative
to `bootRun`. Create `.env` as above if this is a fresh copy. Switching Compose
configurations can recreate the database container; use a separate generated copy
if you need to preserve your `bootRun` database.

```bash
docker compose -f docker-compose.yml --env-file .env up --build
```

Press Ctrl-C to stop the containers and keep local data. Restart with the same
command. Compose publishes ports on `127.0.0.1`. Host ports `8080` and `8081` map
to application port `__APP_PORT__` and management port `__MANAGEMENT_PORT__`.
PostgreSQL uses host port `5432`. Override `APP_HOST_PORT`, `MANAGEMENT_HOST_PORT`
or `POSTGRES_EXPORT_PORT` in `.env` if those ports are already in use.

## Database connections

The R2DBC pool opens connections on demand. `spring.r2dbc.pool.acquire-retry`
is set to `10` so the pool can discard all ten default connections if they go
stale and open a fresh one before running SQL. Retries also apply to connection
refusals and timeouts, so requests can take longer to fail during an outage.

## HTTP API
- `GET /api/v1/customers`
- `GET /api/v1/customers/{id}`
- `POST /api/v1/customers`

The starter seeds one customer record through Flyway so health and API checks have immediate data.

## Error contract

Application errors use RFC `9457` problem details with:
- `type`
- `title`
- `status`
- `detail`
- `instance`
- `errors` for validation failures only

## Observability

Prometheus metrics are exposed at `/actuator/prometheus` on the management port. Spring Boot's OpenTelemetry starter enables request tracing and adds `traceId` and `spanId` to logs written within a trace. The default sampling probability is 10%; tune it with `MANAGEMENT_TRACING_SAMPLING_PROBABILITY` (from `0.0` to `1.0`).

Automatic Reactor context propagation is enabled so trace context and log correlation survive asynchronous boundaries in reactive request handling.

OTLP metric export is disabled by default; Prometheus remains the metrics backend. No collector is required for local development: traces are not exported until an OTLP endpoint is configured. With an OTLP HTTP collector running locally, enable export and sample every request for troubleshooting:

```bash
MANAGEMENT_OPENTELEMETRY_TRACING_EXPORT_OTLP_ENDPOINT=http://localhost:4318/v1/traces \
MANAGEMENT_TRACING_SAMPLING_PROBABILITY=1.0 \
./gradlew bootRun
```

Spring Boot 4 uses `MANAGEMENT_OPENTELEMETRY_TRACING_EXPORT_OTLP_ENDPOINT`; replace the old `MANAGEMENT_OTLP_TRACING_ENDPOINT` setting. Pass the new variable to the application process or container at runtime. For Helm, use the chart's `env` map with a collector address reachable from the pod:

```yaml
env:
  MANAGEMENT_OPENTELEMETRY_TRACING_EXPORT_OTLP_ENDPOINT: http://otel-collector:4318/v1/traces
```

Structured JSON console logs are opt-in with `SPRING_PROFILES_ACTIVE=structured-logging`. They include trace correlation fields when a trace is active. See [Spring Boot tracing](https://docs.spring.io/spring-boot/4.2/reference/actuator/tracing.html) for configuration and propagation details.

## Supply chain

`./gradlew check` generates a CycloneDX SBOM under `build/reports/cyclonedx/` and JaCoCo coverage output under `build/reports/jacoco/`. CI uploads these reports as build artifacts.

The production image uses a digest-pinned distroless Java runtime and runs as a non-root user. The packaged-container smoke test verifies that the application starts and serves its health and API endpoints. Dependabot tracks Gradle, GitHub Actions, and Docker updates.

The production image intentionally has no shell or package manager. Use application logs, Actuator, metrics, traces, JVM diagnostics, or an ephemeral debug container for investigation. A service that requires OS packages, native libraries, fonts, or shell execution must document and test its runtime-image exception.

## Kubernetes deployment

Create the database secret:

```bash
kubectl create secret generic __ARTIFACT_ID__-db \
  --from-literal=POSTGRES_USER=postgres \
  --from-literal=POSTGRES_PASSWORD=change-me
```

For new installs, choose a Helm release name unique to the namespace and no
longer than 53 characters. Start with a lowercase letter for compatibility
with older Kubernetes clusters. If needed, change only `release` below
(for example, `svc-123`). For upgrades, keep the existing release name.

```bash
release=__ARTIFACT_ID__
helm lint deploy/helm/spring-service-starter
helm template "$release" deploy/helm/spring-service-starter -f deploy/helm/values-dev.yaml
helm upgrade --install "$release" deploy/helm/spring-service-starter \
  -f deploy/helm/values-dev.yaml \
  --set image.repository=ghcr.io/your-org/__ARTIFACT_ID__ \
  --set image.tag=latest
```

Service-specific deployment values live under `deploy/helm/`.
Optional hardening values include service-account controls, pod annotations, pod/container security contexts, node scheduling hints, and a pod disruption budget.

## Starter updates

[STARTER.md](STARTER.md) records this scaffold's origin and original generation
options. Follow the [manual upgrade guide](https://github.com/dtkmn/java-seedworks/blob/main/docs/adoption/upgrading-generated-services.md)
to adopt newer starter changes while preserving application code. Dependency
updates do not synchronize copied code, workflows, scripts, or Helm assets.

## Release workflow

Create and push a `v*` tag to publish the container image to GHCR:

```bash
git tag v1.0.0
git push origin v1.0.0
```

Release tags must be created from commits already promoted to `main`. See `RELEASING.md` for the full release checklist.
