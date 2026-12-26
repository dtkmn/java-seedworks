# Support Policy

## Audience

Java Seedworks supports teams building Java backend services. The maintained
scope covers both Spring Boot API variants, local development assets and the
shared Helm chart. The Quarkus API and both AI starters are experimental.

Both Spring Boot API variants are validated using generated services with PostgreSQL, Docker Compose, and local Kubernetes. See [adoption guidance](docs/adoption/promotion-brief.md) for checks in a service's target environment.

## Update Cadence

- Review dependency alerts, update pull requests, and CI failures weekly.
- Plan dependency and framework refreshes quarterly.
- Apply compatible patches promptly after generated-service validation.
- Prioritize security fixes and critical regressions outside the planned refresh cycle, with the same validation requirements.

## Release Channel

- `dev`: active integration branch
- `main`: stabilized release branch
- `v*` tags: immutable release points

Maintenance targets the latest stable starter release. Older releases remain available as snapshots; historical release branches are not routinely maintained. Backports require an explicit maintainer decision for the affected release and fix.

## Compatibility Baseline

- Java 21
- Spring Boot 4.2.x maintained line
- PostgreSQL as the default persistence contract
- Kubernetes plus Helm as the supported cloud deployment path for maintained API output

See `docs/releases/version-policy.md` for baseline and migration rules.

## Support Levels

- `mvc-jpa` / `--purpose api`: primary supported path
- `webflux-r2dbc` / `--purpose api`: supported advanced variant
- `quarkus` / `--purpose api`: experimental Quarkus 4.0.2.1 JVM starter with best-effort support for Dev Services, Compose and Helm
- `mvc-jpa` or `quarkus` / `--purpose ai`: experimental Spring AI or Quarkus LangChain4j order support on the host and local Compose only, without Helm or production identity
- `examples/`: reference only, best-effort support

Both AI starters use at most one Ollama classification call followed by
owner-scoped read-only lookups in Java. Two-token authentication is a local fixture.
Model requests are opt-in; regular checks use a fake model endpoint. Other model
choices require their own live evaluation, and passing sample questions does not
establish general language accuracy. No response-time or model-availability
commitment is provided.

Consuming applications own their authentication, authorization, secrets, and production configuration.

Application maintainers also own dependency upgrades and updates to copied application code, build files, workflows, scripts, and Helm assets. Generating a service creates an independent copy: starter releases do not update it automatically, and Dependabot does not synchronize these copied assets. Review starter release notes and apply relevant changes with the application's own validation.

## Supply Chain Baseline

- Generated starters produce CycloneDX SBOM output during `./gradlew check`.
- Generated starter CI uploads test, coverage, and SBOM reports.
- Generated Dockerfiles use a digest-pinned distroless Java runtime.
- Dependabot tracks Gradle, GitHub Actions, and Docker base images.
