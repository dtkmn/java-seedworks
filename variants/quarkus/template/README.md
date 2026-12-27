# __SERVICE_NAME__

A Java 21 customer API generated from the experimental Quarkus 4.0.2.1 JVM
starter in Java Seedworks. The service has its own Gradle wrapper. See
`STARTER.md` for the original generation options.

## First run

With JDK 21 and Docker running, start the application from this directory.

```bash
./gradlew quarkusDev
```

Dev Services starts disposable PostgreSQL 17. Flyway creates the table and
inserts John Doe. Hibernate validates the schema. Keep the terminal open for
live reload. Try [Swagger UI](http://127.0.0.1:__MANAGEMENT_PORT__/q/swagger-ui/)
in dev mode or use another terminal.

```bash
api=http://127.0.0.1:__APP_PORT__/api/v1/customers
curl -fsS "$api/1"
curl -i -H 'Content-Type: application/json' \
  -d '{"firstName":"Ada","lastName":"Lovelace"}' "$api"
curl -fsS "$api"
```

Creation returns HTTP 201 and a `Location` header. GET that URL to retrieve
the new customer. Both names must be nonblank and at most 255 characters.
Invalid bodies return 400 and absent customers return 404 with
`application/problem+json`. Unsupported methods return 405. Both 405 and
`OPTIONS` responses list the route's supported methods in `Allow`. Only the
collection accepts `POST`. The sample API is unauthenticated.

Check the management interface separately from the public API.

```bash
management=http://127.0.0.1:__MANAGEMENT_PORT__/q
curl -fsS "$management/health/started"
curl -fsS "$management/health/live"
curl -fsS "$management/health/ready"
curl -fsS "$management/metrics"
```

Readiness includes PostgreSQL. The OpenAPI document is available at
[`/q/openapi`](http://127.0.0.1:__MANAGEMENT_PORT__/q/openapi?format=json).
Press Ctrl+C before starting another copy on these ports.

## Run with persistent data

Docker Compose builds a non-root JVM image and keeps PostgreSQL on a private
network. Generate a local password once. If you already have an `.env`, set
`POSTGRES_PASSWORD` there. See [`.env.example`](.env.example) for port overrides.

```bash
if [ ! -e .env ]; then
  (umask 077 && printf 'POSTGRES_PASSWORD=%s\n' "$(openssl rand -hex 32)" > .env)
fi
docker compose up --build
```

Use the same API and management URLs. Only loopback ports are published.
Run `docker compose down` to stop the stack and keep the volume. Retain the
same credentials for the existing volume. Keep `.env` private.

## Verify and package

```bash
./gradlew check quarkusBuild
./scripts/dev-smoke-test.sh
./scripts/smoke-test.sh
```

The tests exercise the HTTP API, health and metrics against real PostgreSQL
in both Quarkus test mode and the packaged JVM process. The build writes
test results under `build/reports/tests/`, coverage under `build/jacoco-report/`
and a CycloneDX XML SBOM at `build/reports/cyclonedx/bom.xml`. The smoke tests
exercise dev mode and the Docker Compose stack respectively.

Keep the entire `build/quarkus-app/` directory when distributing the fast JAR.
Set `QUARKUS_DATASOURCE_JDBC_URL`, `QUARKUS_DATASOURCE_USERNAME` and
`QUARKUS_DATASOURCE_PASSWORD` for a dedicated database before running
`java -jar build/quarkus-app/quarkus-run.jar`. Flyway migrates it at startup.

Prometheus metrics are enabled by default. To export traces to an OTLP/HTTP
collector, set `QUARKUS_OTEL_SDK_DISABLED=false`,
`QUARKUS_OTEL_EXPORTER_OTLP_PROTOCOL=http/protobuf` and
`QUARKUS_OTEL_EXPORTER_OTLP_ENDPOINT` to its base URL.

## Deploy with Helm

The shared chart retains its historical name. Always pass the generated
environment values file to select Quarkus ports, probes and database settings.
Adapt the image and PostgreSQL host and database to your environment. Supply
`QUARKUS_DATASOURCE_USERNAME` and `QUARKUS_DATASOURCE_PASSWORD` through the
Kubernetes Secret named `__ARTIFACT_ID__-db` in the target namespace.

On shutdown, the API waits up to 10 seconds for active HTTP requests to finish.
To adjust the timeout, set `QUARKUS_SHUTDOWN_TIMEOUT` in the chart's `env` map.
Leave enough time for the JVM to exit within the pod's termination grace period.

For new installs, choose a Helm release name unique to the namespace and no
longer than 53 characters. Start with a lowercase letter for compatibility
with older Kubernetes clusters. If needed, change only `release` below
(for example, `svc-123`). For upgrades, keep the existing release name.

```bash
release=__ARTIFACT_ID__
chart=deploy/helm/spring-service-starter
helm lint "$chart" -f deploy/helm/values-dev.yaml
helm template "$release" "$chart" -f deploy/helm/values-dev.yaml
```

After reviewing the values, Secret and current Kubernetes context, deploy to the
target namespace and wait for the pods to become ready.

```bash
helm upgrade --install "$release" "$chart" -f deploy/helm/values-dev.yaml --wait
kubectl get pods -l "app.kubernetes.io/instance=$release"
```

See [SUPPORT.md](SUPPORT.md) for scope and [RELEASING.md](RELEASING.md) for delivery.

## Adapt the service

Start in the `__PACKAGE_NAME__` package. `CustomerResource` defines the HTTP
contract, `CustomerProblems` maps errors, and `CustomerRepository` provides
Panache queries for the `Customer` entity. When changing routes, update the
`Allow` headers in `CustomerResource.advertiseCustomerMethods` too. Add schema
changes as new migrations in `src/main/resources/db/migration/`.
Update `CustomerResourceTest` to cover
each change. `CustomerResourceIT` reruns the same cases against the packaged app.
