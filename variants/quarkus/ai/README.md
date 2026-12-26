# __SERVICE_NAME__

An experimental Java 21 order-support service generated from Java Seedworks.
It uses Quarkus REST, PostgreSQL, Flyway and optional LangChain4j classification
through Ollama. Use synthetic data and local development credentials only.
See [STARTER.md](STARTER.md) for the original generation options.

## First run

Use JDK 21, Docker with Compose v2, Bash, curl and OpenSSL. In the generated
service directory, create a private `.env` once. Keep existing credentials if
restarting. See [.env.example](.env.example) for optional settings.

```bash
if [ ! -e .env ]; then
  (umask 077 && {
    printf 'POSTGRES_PASSWORD=%s\n' "$(openssl rand -hex 32)"
    printf 'PILOT_CALLER_A_TOKEN=%s\n' "$(openssl rand -hex 32)"
    printf 'PILOT_CALLER_B_TOKEN=%s\n' "$(openssl rand -hex 32)"
  } > .env)
fi
./gradlew quarkusDev
```

Quarkus reads `.env`. It requires two distinct Bearer tokens of at least 32
non-whitespace characters, even with AI off. Dev Services starts disposable
PostgreSQL 17. Flyway creates these synthetic orders.

| Caller | Order | Status | Shipment |
| --- | --- | --- | --- |
| caller-a | 1001 | DELIVERED | DELIVERED |
| caller-a | 1002 | SHIPPED | DELAYED due to carrier backlog |
| caller-b | 2001 | SHIPPED | Separate shipment fixture |

In a second Bash terminal in this directory, load the credentials you created
and try the Order API. This helper keeps the token out of curl's arguments.

```bash
source .env
api=http://127.0.0.1:__APP_PORT__/api
authcurl() {
  printf 'header = "Authorization: Bearer %s"\n' "$PILOT_CALLER_A_TOKEN" | curl --config - "$@"
}
authcurl -fsS "$api/v1/orders/1001"
curl -fsS http://127.0.0.1:__MANAGEMENT_PORT__/q/health/ready
curl -fsS http://127.0.0.1:__MANAGEMENT_PORT__/q/metrics
```

Order 1001 returns `{"id":1001,"status":"DELIVERED"}`. Missing or inaccessible
orders return 404. Missing or invalid tokens return 401. Management endpoints
are unauthenticated on loopback. Keep them private.

## Enable the assistant

The AI route returns 503 by default. To opt in, start a local Ollama server
and use `ollama list` to check for the reference model `qwen3.5:4b`. The
application never installs a model. Other models must support JSON schema
output and need their own evaluation. Stop dev mode with Ctrl+C, then restart.

```bash
PILOT_AI_ENABLED=true OLLAMA_MODEL=qwen3.5:4b \
  OLLAMA_BASE_URL=http://127.0.0.1:11434 ./gradlew quarkusDev
```

In the terminal with `authcurl`, ask why the shipment is late.

```bash
authcurl -fsS -H 'Content-Type: application/json' \
  -d '{"orderId":1002,"question":"Why is this order delayed?"}' \
  "$api/ai/order-support"
```

The reply reports a `SHIPPED` order, a `DELAYED` shipment, `Carrier backlog`
and no estimated delivery date. It includes the underlying facts and evidence.
Only the question goes to the model. Java authorizes each read-only lookup
and builds the answer. The classifier selects `STATUS`, `DELAY_REASON` or
`CLARIFY`. Unsupported questions ask for clarification. An omitted order ID
skips inference. Questions must be nonblank and at most 1,000 characters.

Each request permits one model call, 256 output tokens, two lookups and a
60-second deadline. Two requests can run concurrently. Excess requests
return 429, model failures return 503 and deadline expiry returns 504.

## Run with Docker Compose

Stop dev mode first. Compose reads `.env`, builds the non-root JVM image and
uses a private PostgreSQL volume separate from Dev Services. Keep the original
password when reusing the volume. By default the assistant stays disabled.

```bash
docker compose up --build
```

To enable inference, run `PILOT_AI_ENABLED=true docker compose up --build`
with Ollama reachable from the app at `http://host.docker.internal:11434`.
Override `OLLAMA_BASE_URL` for a different container-reachable address.
If the host server accepts only loopback connections, use host dev mode.
Compose publishes the API and management ports only on `127.0.0.1`. Set
`APP_HOST_PORT` and `MANAGEMENT_HOST_PORT` to change host ports. Run
`docker compose down` to stop the stack and retain its volume.

## Verify and package

```bash
./gradlew check quarkusBuild
./scripts/dev-smoke-test.sh
./scripts/smoke-test.sh
```

The tests use a local Ollama stub and real PostgreSQL. Both smoke scripts
use disposable credentials and isolated databases with AI off. Run them with
the service stopped or choose unused host ports. Test reports, JaCoCo coverage
and the CycloneDX XML SBOM are under `build/reports/tests/`, `build/jacoco-report/`
and `build/reports/cyclonedx/`. Keep the entire `build/quarkus-app/` directory
for the JVM package.

Run the separate live test only with the selected model already installed.

```bash
OLLAMA_MODEL=qwen3.5:4b ./gradlew ollamaTest
```
