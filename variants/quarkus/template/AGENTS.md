# __SERVICE_NAME__ agent guide

This is a Java 21 Quarkus REST JVM API. Use the local Gradle wrapper and keep
the Quarkus plugin and platform aligned through `quarkusVersion` in `gradle.properties`.

- Put application code in `__PACKAGE_NAME__`. Keep request and response records
  separate from persistence entities. Use Panache repositories and transactional writes.
- Preserve HTTP status codes and `application/problem+json` errors. Use
  `CustomerResourceTest` for shared HTTP checks and `CustomerResourceIT` for packaged runs.
- Append Flyway migrations under `src/main/resources/db/migration/`. Preserve applied migrations.
- Keep secrets outside version control. Use a dedicated local database for development.
- Run `./gradlew check quarkusBuild` with Docker available. Keep the complete
  `build/quarkus-app/` directory in the non-root runtime image.
- Run `./gradlew quarkusDev` for live reload. The API listens on `__APP_PORT__`,
  and health and metrics are on `__MANAGEMENT_PORT__` under `/q`.
- Use the generated Helm overrides to select Quarkus. Keep the management port private.
- Preserve `STARTER.md` as the original baseline. See [README.md](README.md)
  for smoke tests and configuration.
