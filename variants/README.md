# Variants

- [`mvc-jpa`](mvc-jpa/template/README.md): default Spring Boot API and experimental [Spring AI order support](mvc-jpa/ai/README.md)
- [`webflux-r2dbc`](webflux-r2dbc/template/README.md): supported Spring Boot API for reactive workloads
- [`quarkus`](quarkus/template/README.md): experimental JVM starters for the REST API with Hibernate ORM Panache or [LangChain4j order support](quarkus/ai/README.md) with JDBC

Use [the generator](../README.md#start-a-new-service) from the repository root.
Omitting `--variant` and `--purpose` selects `mvc-jpa` and `api`.
Use `--purpose ai` with `mvc-jpa` or `quarkus` for local development with optional Ollama inference.

Each generated service includes:
- application code and tests
- `.dockerignore` and `.gitignore`
- Dockerfile, Docker Compose, and `.env.example`
- starter CI workflow, quality reports, SBOM generation, and tag-gated publish workflow
- Dependabot plus baseline support/changelog docs
- digest-pinned distroless Java runtime running as non-root
- `RELEASING.md` with stabilization and release rules
- vendored Helm chart and service-specific values files for API output
