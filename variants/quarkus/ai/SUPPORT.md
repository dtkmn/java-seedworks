# Support

This experimental JVM service targets local Java 21 development and Docker
Compose with PostgreSQL 17 and optional Quarkus LangChain4j with Ollama.
The two-token identity fixture and open management endpoints are for local
use. Production deployment, Helm, native builds and MCP are outside scope.

Quarkus 4.0.2.1 can warn at startup when HTTP workers register the same
`http.server.active.requests` gauge. They share a counter for each listener.
Both smoke tests verify one gauge per port. See the related
[Quarkus issue](https://github.com/quarkusio/quarkus/issues/57954).

The service owner maintains credentials, dependencies, tests and copied code.
Review upstream changes against [STARTER.md](STARTER.md). Report generator
problems to [Java Seedworks](https://github.com/dtkmn/java-seedworks/issues)
with sanitized reproduction steps. Omit secrets and business data.
