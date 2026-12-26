# Version Policy

## Purpose

This document keeps the starter from drifting into accidental legacy. Dependency movement should be intentional, tested, and tied to the starter contract.

## Current Baseline

Updated December 23, 2026.

| Layer | Default | Status |
| --- | --- | --- |
| Java | 21 | Stable starter baseline |
| Spring Boot | 4.2.1 | Stable starter baseline |
| Gradle | 9.9.4 | Current wrapper and Docker builder baseline |
| PostgreSQL | 17 | Local and integration-test baseline |
| Runtime image | Distroless Java 21 on Debian 13 | Digest-pinned, non-root baseline |
| Quarkus | 4.0.2.1 | Experimental JVM alternative to Spring Boot |
| Spring AI | 2.1.1 | Experimental in `--variant mvc-jpa --purpose ai` and `examples/ai-mcp` |
| Quarkus LangChain4j | Managed by the Quarkus platform | Experimental in `--variant quarkus --purpose ai` |
| Java 25 | Future migration tranche | Not the default yet |

References:

- [Spring Boot 4.2.1 release](https://github.com/spring-projects/spring-boot/releases/tag/v4.2.1)
- Oracle announced Java 25 on September 16, 2025 with long-term support: https://www.oracle.com/news/announcement/oracle-releases-java-25-2025-09-16
- Gradle 9.9.4 release notes: https://docs.gradle.org/9.9.4/release-notes.html

## Baseline Rules

- Patch updates on the current stable line should be applied promptly when generated starters remain green.
- Minor or major platform changes require generated starter validation, not a casual version bump.
- Java baseline changes require generated service tests, smoke tests, Docker builds, and Helm rendering to pass.
- Spring Boot major-version changes require migration notes and generated starter validation.
- Gradle wrapper and Docker builder image versions should stay aligned.
- Distroless runtime digest updates require generated container smoke validation.
- Examples should follow the starter baseline unless an example has a documented integration constraint.

## Stable Line

Maintenance targets the latest stable starter release. Older tags are snapshots, with no routine backports or maintained historical branches; exceptions require an explicit maintainer decision. See [Support Policy](../../SUPPORT.md) for scope and downstream ownership.

The stable line is Java 21 and Spring Boot 4.2.1. It remains stable only while:

- generated `mvc-jpa` and `webflux-r2dbc` services compile and test cleanly
- Docker images build and run
- generated images pass packaged-container smoke tests on the pinned non-root distroless runtime
- the Helm chart renders without compatibility changes
- RFC 9457 problem details still behave consistently
- Flyway, Testcontainers, Actuator, Micrometer, and OTLP hooks remain compatible
- pilot feedback does not expose unacceptable migration cost

## Next Line

The next line is Java 25 on the Spring Boot 4.x baseline.

The Java 25 migration should be treated as a product decision, not a dependency chore. It should produce migration notes for generated services, call out breaking changes, and define whether Java 25 becomes required or optional.

## Dependency Review Rules

- Remove redundant dependency overrides once Spring Boot supplies the intended version and compatibility has been checked. Managed versions still need advisory review; retain targeted overrides when a required security fix is newer than the platform default.
- WebFlux/R2DBC uses Spring Boot's managed Testcontainers 2.x modules. Keep the Testcontainers 1.21.4 BOM and Commons Compress constraint in MVC/JPA and the Binance WebSocket example until their module coordinates and Java imports migrate together to 2.x.
- Keep the Kafka examples' LZ4 constraints while Kafka selects an older version.
- Generated services must keep Dependabot enabled for Gradle, GitHub Actions, and Docker.
- Generated services must produce a CycloneDX SBOM during CI.
- Dependency updates that affect the starter contract require generated output validation, not just root repository validation.
- Plan broader dependency and platform refreshes quarterly; compatible patch updates should not wait for that cycle.
- Prioritize security fixes and critical regressions promptly, with generated starter validation before release.
