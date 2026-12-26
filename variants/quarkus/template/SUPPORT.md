# Support

The experimental Java Seedworks Quarkus starter targets Java 21 in JVM mode
with PostgreSQL, Gradle, Docker Compose and the shared Helm chart. Native
executables, reactive persistence, AI integrations and production identity
are outside this starter's scope.

The service owner maintains the generated code, dependencies, authentication,
secrets, migrations and deployment configuration. Review upstream changes
against `STARTER.md` and apply updates selectively.

Report reproducible generator problems to
[Java Seedworks](https://github.com/dtkmn/java-seedworks/issues) with the
origin and sanitized reproduction steps. Keep credentials and private data out of reports.

Quarkus 4.0.2.1 can warn at startup when HTTP workers register the same
`http.server.active.requests` gauge. They share a counter for each listener.
Both smoke tests verify one gauge per port. See the related
[Quarkus issue](https://github.com/quarkusio/quarkus/issues/57954).
