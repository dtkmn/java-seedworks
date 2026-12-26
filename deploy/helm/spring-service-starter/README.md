# spring-service-starter Helm Chart

The shared chart keeps its original name and Spring Boot defaults. Generated
Quarkus services select the experimental Quarkus settings through their
`deploy/helm/values-*.yaml` overrides.

Expected contract:
- `framework` (`spring-boot` or `quarkus`)
- `image.repository`
- `image.tag`
- `service.port`
- `preStopDelaySeconds`
- `env`
- `secrets.existingSecret`
- `serviceAccount`
- `podAnnotations`
- `podSecurityContext`
- `containerSecurityContext`
- `resources`
- `autoscaling.enabled`
- `ingress.enabled`
- `ingress.hosts`
- `nodeSelector`
- `tolerations`
- `affinity`
- `podDisruptionBudget`
- `postgres.enabled`
- `postgres.host`
- `postgres.port`
- `postgres.database`
- `management.port`

Defaults:
- external PostgreSQL
- no bundled Kafka
- Actuator-backed liveness, readiness, and startup probes
- optional service-account, scheduling, and disruption-budget hardening

## Rolling updates

On Kubernetes 1.34 and later, the chart uses a native [preStop sleep hook](https://kubernetes.io/docs/concepts/containers/container-lifecycle-hooks/)
to keep the API serving for two seconds while routing updates reach clients.
The hook runs before SIGTERM and counts against the pod's 30-second termination
grace period. Allow time for active requests and JVM shutdown when tuning
`preStopDelaySeconds`. Set it to `0` to disable the hook. The chart omits it on
older clusters. Only pods created with the hook benefit when they terminate.

## Secret Contract

When `secrets.existingSecret` is set, the deployment reads all key/value pairs from that secret through `envFrom`.

Spring Boot services expect these database secrets:
- `POSTGRES_USER`
- `POSTGRES_PASSWORD`

Quarkus services use `QUARKUS_DATASOURCE_USERNAME` and
`QUARKUS_DATASOURCE_PASSWORD`. With `postgres.enabled=true`, the chart builds
`QUARKUS_DATASOURCE_JDBC_URL` from the configured database host, port and name.
Quarkus probes use `/q/health/started`, `/q/health/live` and `/q/health/ready` on
the management port. Optional application secrets can be added to the same Secret.

## Spring Boot example

```bash
kubectl create secret generic customer-profile-db \
  --from-literal=POSTGRES_USER=app \
  --from-literal=POSTGRES_PASSWORD=change-me

helm upgrade --install customer-profile deploy/helm/spring-service-starter \
  -f deploy/helm/spring-service-starter/values-dev.yaml \
  --set image.repository=ghcr.io/example-org/customer-profile \
  --set image.tag=1.0.0 \
  --set secrets.existingSecret=customer-profile-db \
  --set postgres.host=postgres.dev.svc.cluster.local \
  --set postgres.database=customer_profile
```

For a generated service use its own `-f deploy/helm/values-dev.yaml` to select
the correct framework, ports and Secret name.
