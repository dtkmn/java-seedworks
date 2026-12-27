# Changelog

All notable changes to this repository should be documented in this file.

The format follows a simple keep-a-changelog style with concise user-visible entries.

## [Unreleased]

### Added
- Experimental `--variant quarkus` API starter with Quarkus 4.0.2.1, PostgreSQL Dev Services, packaged JVM tests, Docker Compose and Helm
- Experimental `--variant quarkus --purpose ai` for local LangChain4j order support with optional Ollama inference and a paired comparison with Spring AI in `examples/quarkus-ai`
- Generated `AGENTS.md` guide with layout, conventions, guardrails, and verification commands for coding agents
- README documentation for Google Antigravity plugin installation (`plugin.json` and `skills/generate-service`), verified with Antigravity CLI `1.6.1` and App `hub-2.42.0`

### Changed
- Give shell port overrides precedence over `.env` in Spring API smoke scripts
- Delay SIGTERM by two seconds during API pod termination on Kubernetes 1.34+ so routing can update. Set Helm's `preStopDelaySeconds` to `0` to disable the delay
- Let the Quarkus API finish active HTTP requests for up to 10 seconds during shutdown
- Default to `mvc-jpa` when `--variant` is omitted and record the framework in `STARTER.md` under generation contract 2
- Upgrade the Gradle wrapper and Docker builder images to 9.9.4
- Add a Quickstart table to `README.md`, fold plugin maintainer notes into `<details>`, print setup commands after generation, and include a first-resource checklist in API READMEs
- Preserve existing `.env` files in API setup instructions and distinguish Compose host ports from generated application ports
- Override `r2dbc-postgresql` to `1.1.4.RELEASE` in the WebFlux/R2DBC starter and remove the temporary `scram-client` 3.4 constraint (driver now ships SCRAM 3.4 directly for CVE-2026-53712)

### Fixed
- Use a fixed Helm preview release and lowercase image paths in Spring API workflows so mixed-case repository names work
- Preserve names such as `on` and `123` as strings in Spring API configuration, database settings, Helm name overrides and Kubernetes release labels
- Return 404 problem details for missing MVC resources, including requests sent to the wrong port
- Use the R2DBC pool's built-in retries to recover from dropped idle PostgreSQL connections in WebFlux before executing SQL
- Isolate Spring API smoke tests in disposable Compose projects so cleanup leaves development databases intact
- Bind Spring API development listeners and Compose ports to loopback by default and generate a private PostgreSQL password on first setup
- Return 400, 405 or 415 for invalid MVC requests and validate both customer names against the 255-character limit in both Spring APIs
- Preserve Spring's HTTP error headers and keep Java class names out of WebFlux 415 responses
- Return the supported methods for each Quarkus customer route in the `Allow` header on 405 and `OPTIONS` responses

## [1.1.0] - 2026-12-19

### Added
- Claude Code plugin installation and a namespaced generation skill using the same generator, templates and package as Codex and the manual CLI
- Experimental `--purpose ai` generation for MVC/JPA, with an opt-in Ollama classifier, owner-scoped order lookups, local authentication fixtures and host/Compose checks
- Explicit generation selections in `STARTER.md`, including purpose, model integration and generator contract; maintained API outputs retain Helm support
- Optional AI/MCP example with a shared customer service, a read-only MCP tool, and local Ollama summaries
- Generated `STARTER.md` records source provenance and regeneration options, with a manual upgrade guide for existing services
- MIT licensing for the starter and copied scaffold, with the license included in newly generated services

### Changed
- Upgrade templates and examples to Spring Boot 4.2.1 and remove redundant Jackson, Tomcat, and OpenTelemetry version overrides
- Upgrade the Gradle wrapper and Docker builder images to 9.9.3 and the CycloneDX BOM plugin to 3.6.1
- Upgrade Spring AI to 2.1.1 in the experimental MVC/JPA AI starter and the AI/MCP example
- Refactor MVC exception handling with `BaseApiExceptionHandler` and enhanced error logging
- Preserve the request path in problem responses by setting `ProblemDetail.instance` explicitly
- Use Spring Boot's managed Testcontainers 2 modules for WebFlux PostgreSQL integration tests
- Rename the project to Java Seedworks (`dtkmn/java-seedworks`) and update active repository, generator and plugin references; retain existing Spring variant and Helm chart identifiers
- Remove the generator's Perl dependency by using Bash's built-in placeholder replacement
- Clarify the public starter's purpose and contributor entry point
- Document a complete first run and separate everyday development from disposable smoke checks
- Define latest-stable maintenance, patch cadence, and application owners' responsibility for dependencies and copied starter assets

### Fixed
- Upgrade the WebFlux starter's PostgreSQL SCRAM libraries to 3.4 for TLS channel binding (CVE-2026-53712)
- Remove unnecessary global CSRF disabling from experimental MVC AI services, retaining Spring Security's default protection and Bearer-request exemption
- Remove outdated PostgreSQL JDBC overrides so both variants use Spring Boot's patched 42.7.15 driver (CVE-2026-54291)
- Constrain `lz4-java` to 1.15.0 in Kafka examples for security advisories

## [1.0.0] - 2026-09-24

First versioned release of the Spring service starter, with MVC/JPA as the default and WebFlux/R2DBC as the advanced variant.

### Added
- Formal release process and stabilization rules for the starter repository
- Pilot playbook, pilot feedback template, and release readiness checklist
- `compose.yaml` development-services path and `dev-smoke-test.sh` for generated starters
- RFC 9457 problem-details error contract for both starter variants
- OTLP-ready tracing dependencies, log correlation support, and opt-in structured logging profile
- Optional Helm values for service accounts, pod security context, scheduling, and disruption budgets
- Promotion brief, version policy, and supply-chain baseline docs for controlled internal adoption
- CycloneDX SBOM generation and JaCoCo coverage reports for generated starters
- Repository validation for starter promotion contract requirements

### Changed
- Remove duplicate starter dependencies and redundant Kafka listener/serde configuration; keep template wrapper files centralized at the repository root
- Reposition repository from playground to Spring service starter
- Add starter variants, examples scaffolding, bootstrap script, and Helm chart
- Upgrade the starter and example baseline to Spring Boot 4.1.1, upgrade CycloneDX to 3.4.1, and align the Gradle wrapper and Docker builder images on Gradle 9.7.1
- Move starter integration tests to Spring Boot Testcontainers service connections
- Run generated starter CI and publish workflows through `./gradlew check`
- Replace starter and example Alpine runtimes with a digest-pinned, non-root distroless Java image

### Fixed
- Set up Docker Buildx before publishing generated service images so GitHub Actions build caching has a compatible builder
- Keep local build output, caches, IDE files, and `.env` out of generated services, and preserve binary assets during placeholder replacement
- Complete Kafka Streams startup on Boot 4 with Jackson 3 and Boot-managed Kafka dependencies, and add context and trade-aggregation regression tests
- Analyze each Gradle project separately with CodeQL to avoid failed root dependency discovery and duplicate template class exclusions
- Restore Spring Boot 4 tracing auto-configuration and log correlation in both starter variants, with documented opt-in OTLP export and no collector required by default
