# Adopting Java Seedworks

## Choose a starter

Use the [generation choices](../../README.md#generation-choices) and
[version table](../releases/version-policy.md#current-baseline) to select a Java 21
service with PostgreSQL and Flyway.

- **Spring Boot MVC/JPA** (`mvc-jpa`) is the maintained default for a conventional
  request/response API. Choose the maintained advanced `webflux-r2dbc` variant
  when the application needs reactive persistence and non-blocking I/O.
- **Quarkus REST** (`quarkus`) is an experimental JVM alternative with Hibernate
  ORM Panache. Use `main` for a trial. The [v1.1.0 release](https://github.com/dtkmn/java-seedworks/releases/tag/v1.1.0)
  predates both Quarkus starters.
- **Order support** (`--purpose ai`) is experimental on both Spring AI and
  Quarkus LangChain4j. Use synthetic data on the host or local Compose. The
  sample uses local tokens, optional Ollama inference and no Helm chart.

## What the trials covered

All three Customer APIs passed [local Kubernetes trials](https://github.com/dtkmn/java-seedworks/issues/184)
with PostgreSQL, health probes and rolling updates. In a separate
[upgrade trial](https://github.com/dtkmn/java-seedworks/issues/186), customized
services retained their changes, existing records and Flyway history in Compose
and Kubernetes. Each accepted new writes after the upgrade.

The trials used local images. Publishing a generated service from a version tag,
pulling it from the registry and reusing the remote build cache remain
[unverified](https://github.com/dtkmn/java-seedworks/issues/170). The
[support policy](../../SUPPORT.md#support-levels) still classifies Quarkus as
experimental. Expanding support requires a maintainer commitment to dependency
updates, security fixes and ongoing validation.

## Adopt and maintain a service

Use the [pilot playbook](pilot-playbook.md) to try the service in your environment.
Record setup difficulties, deployment failures and any changes needed to the
starter. Review recurring gaps before changing the defaults. Integrations in
`examples/` are optional recipes.

Your team owns the generated service, including authentication, authorization,
secrets, production configuration and operations. Keep the original `STARTER.md`.
[Apply starter updates manually](upgrading-generated-services.md), including
changes to copied workflows, scripts and Helm assets. Dependabot can update
dependencies but does not synchronize the scaffold.

Starter maintainers use the [release readiness checklist](../releases/release-readiness-checklist.md)
to review each release.
