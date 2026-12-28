# Pilot Playbook

Use a fresh generated service for a local trial or an adoption review. A
maintainer can run the trial without creating a downstream repository.

## Generate and start

1. Choose a [variant and purpose](../../README.md#generation-choices) and a
   fresh artifact ID. Check the [prerequisites and Spring Boot example](../../README.md#start-a-new-service).
   From the Java Seedworks root, use that generator command or the example for
   [Quarkus REST](../../README.md#quarkus) or
   [order support](../../README.md#experimental-ai-starters).
2. Work from the generated directory. Follow its README to create a private
   `.env` with a unique `POSTGRES_PASSWORD` for Compose. Both AI starters also
   require two distinct caller tokens, even with inference disabled.
3. Start the service and try the sample request in its README. For order
   support, verify that caller A can read order 1001 and caller B gets 404.
   Stop the app and free the ports before running the checks.

| Framework | Host command | Local PostgreSQL | Test and package |
| --- | --- | --- | --- |
| Spring Boot | `./gradlew bootRun` | Docker Compose via `compose.yaml` | `./gradlew check bootJar` |
| Quarkus JVM | `./gradlew quarkusDev` | Dev Services starts a disposable database | `./gradlew check quarkusBuild` |

## Check the generated service

Run the test and package command above. For Spring Boot also check
`docker compose -f compose.yaml --env-file .env config --quiet`.
For either framework, run the following in the disposable copy. The smoke
scripts start and remove their own test databases.

```bash
docker compose -f docker-compose.yml --env-file .env config --quiet
./scripts/dev-smoke-test.sh
./scripts/smoke-test.sh
```

For **order support**, the smoke tests cover both host and container paths
with inference off. For an optional live test, start Ollama and run
`OLLAMA_MODEL='<installed-model>' ./gradlew ollamaTest`. Skip Kubernetes.

For a **Customer API**, start the full stack with
`docker compose -f docker-compose.yml --env-file .env up --build`. In another
terminal, create a customer on the default host port and save the returned ID.

```bash
customers=http://127.0.0.1:8080/api/v1/customers
curl -i -H 'Content-Type: application/json' \
  -d '{"firstName":"Ada","lastName":"Lovelace"}' "$customers"
```

Expect 201. Restart only the app with `docker compose -f docker-compose.yml restart app`.
Once ready, run `curl -fsS "$customers/<id>"` with the saved ID and verify both
names. Check that a blank name returns 400. Include concurrent reads for WebFlux.

## Deploy a Customer API

Use Helm and kubectl with a local or development cluster. Confirm the target
with `kubectl config current-context`. This example assumes an existing,
dedicated `seedworks-trial` namespace. Prepare the
[image, PostgreSQL connection and Secret](../../README.md#kubernetes-and-helm)
and use the generated values file so the probes match the framework.

```bash
helm upgrade --install customer-trial deploy/helm/spring-service-starter \
  --namespace seedworks-trial -f deploy/helm/values-dev.yaml --wait
kubectl -n seedworks-trial port-forward \
  service/customer-trial-spring-service-starter 18080:http 18081:management
```

In another terminal, repeat the customer read/write check at
`http://127.0.0.1:18080/api/v1/customers`. Check readiness and metrics on port
18081 at `/actuator/health/readiness` and `/actuator/prometheus` for Spring Boot,
or `/q/health/ready` and `/q/metrics` for Quarkus.

## Record the outcome

Summarize the trial in the existing pilot or release tracker. Use a
`Pilot Feedback` issue when sharing a service repository. Include the starter
revision and generation options from `STARTER.md`, checks run, coverage and
SBOM results, deployment outcome if applicable, and any measured setup and
deployment times. Keep credentials and detailed logs private.

Record deviations and recommend keeping the starter as-is, keeping it with
follow-up fixes, or deferring adoption. The maintainer or service owner reviews
the result, resolves blockers and accepts any remaining limitations. For ongoing
adoption, keep the service in its own repository and
[apply starter updates manually](upgrading-generated-services.md).
