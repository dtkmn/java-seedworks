# __SERVICE_NAME__ agent guide

Experimental local Java 21 Quarkus JVM service. Keep code under `__PACKAGE_NAME__`.
See [README.md](README.md) for setup and preserve [STARTER.md](STARTER.md).

- Keep the Order API available with AI off. Validate both local Bearer tokens
  on startup and enforce the authenticated owner in every database lookup.
- Pass only the question to the classifier. Keep identity, records, tools and
  answer construction in Java. Never log credentials, questions or model output.
- Preserve one model call without retries, two lookups, two concurrent workers,
  the 256-token cap and the deadline. Keep cancelled workers counted until exit.
- Keep the API and management listener private. Use synthetic data and a
  dedicated local database. Append Flyway migrations and preserve applied SQL.
- Use the Gradle wrapper with Docker running. Run `./gradlew check quarkusBuild`
  and both smoke scripts. Keep ordinary tests independent of a live model.
  Run `./gradlew ollamaTest` separately after prompt or model changes.
