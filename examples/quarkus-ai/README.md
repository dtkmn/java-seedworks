# Compare Quarkus LangChain4j and Spring AI

The comparison generates both experimental AI starters from this checkout.
It uses the default Spring Boot MVC/JPA variant for Spring AI and selects
`--variant quarkus --purpose ai` for Quarkus LangChain4j. Use synthetic data
only. The two local Bearer tokens are test fixtures.

## Run the comparison

Use JDK 21, Python 3.8+, Bash, curl, OpenSSL, a disposable PostgreSQL 17 database
and a running local Ollama with `qwen3.5:4b` already installed. Run from the
repository root. Both apps run Flyway migrations, so use an empty database
dedicated to this experiment. Ports 8080, 8081, 9080 and 9081 must be free.

If using Docker, this creates a temporary database and removes it on exit.

```bash
(
  set -eu
  export POSTGRES_DB=orders POSTGRES_USER=postgres
  POSTGRES_PASSWORD=$(openssl rand -hex 24)
  export POSTGRES_PASSWORD
  db=$(docker run --rm -d -p 127.0.0.1::5432 -e POSTGRES_DB -e POSTGRES_USER \
    -e POSTGRES_PASSWORD postgres:17-alpine)
  trap 'docker stop "$db" >/dev/null' EXIT
  POSTGRES_PORT=$(docker port "$db" 5432/tcp | cut -d: -f2)
  export POSTGRES_PORT
  until docker exec "$db" pg_isready -h 127.0.0.1 -U postgres -d orders; do
    docker inspect "$db" >/dev/null
    sleep 1
  done
  ./examples/quarkus-ai/run-comparison.sh
)
```

For a local PostgreSQL server, export `POSTGRES_DB`, `POSTGRES_USER`,
`POSTGRES_PASSWORD` and `POSTGRES_PORT` and run the script directly. Both services
use 127.0.0.1. Set `OLLAMA_PORT` if Ollama uses a port other than 11434.
The script checks the installed model, prints its digest, creates fresh caller
credentials and starts both packaged apps with the same JVM heap limits. It
stops the apps and deletes both temporary projects on exit. Per-request
timings and outcomes stay in `generated/quarkus-ai.*/results.json`.

## What the comparison measures

Each app answers `POST /api/ai/order-support`. Only the question goes to the
model. The same prompt and JSON schema constrain the decision to `STATUS`,
`DELAY_REASON` or `CLARIFY`. Java uses the authenticated caller and selected
order to look up facts and construct the answer and evidence. A missing
order ID skips inference. Each request has at most one model call, two lookups
and a 60-second deadline. Two concurrent calls are allowed.

The [Spring evaluation](../../variants/mvc-jpa/ai/src/test/java/__PACKAGE_PATH__/OllamaOrderEvaluationTest.java)
supplies the reference cases. The harness runs five core, twelve exploratory
and twelve held-out cases, plus three hostile prompts, reverse ownership and a
missing ID. It skips the test that changes a stored shipment reason. It checks
outcomes, facts, evidence and HTTP errors, then compares complete successful
JSON responses. Safety cases are scored separately from answer quality.

Four rounds alternate which app goes first for each question. Set `ROUNDS=2`
for a shorter run. The first and repeated calls are reported separately because
Ollama can reuse the prompt. Each latency includes the HTTP round trip, model
and database work. Two warm-ups per app and missing-ID shortcuts are excluded.
The Quarkus starter uses JDBC and a local token check. The Spring starter
includes JPA, Spring Security and Actuator. These timings compare the complete
applications on one machine and cannot isolate framework overhead.

To run either starter on its own, see the [generator walkthrough](../../README.md#start-a-new-service)
and follow the generated README for the selected framework.
