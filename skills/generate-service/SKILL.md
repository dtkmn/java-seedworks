---
name: generate-service
description: Generate and verify a Java Seedworks service using Spring Boot MVC/JPA, WebFlux/R2DBC or experimental Quarkus REST. Includes experimental local Ollama workflows with Spring AI and Quarkus LangChain4j.
---

# Generate a service

Use the bundled generator to create an independent service. The manual CLI and
this skill use the same templates and generation contract.

## Choose the output

Default to `mvc-jpa` and purpose `api`. Select `webflux-r2dbc` for a reactive
requirement and `quarkus` for Quarkus REST. The variant determines the framework.
For AI, default to `mvc-jpa` with `--purpose ai`. Use `--variant quarkus --purpose ai`
when the user selects Quarkus LangChain4j. WebFlux supports API generation only.

| Variant | Purpose | Support |
| --- | --- | --- |
| `mvc-jpa` | `api` | Maintained API with host, Compose and Helm support |
| `webflux-r2dbc` | `api` | Maintained API with host, Compose and Helm support |
| `quarkus` | `api` | Experimental JVM API with Dev Services, Compose and Helm |
| `mvc-jpa` | `ai` | Experimental Spring AI order support for host and local Compose |
| `quarkus` | `ai` | Experimental LangChain4j order support for host and local Compose |

API output starts with the Customer sample domain. A project name does not
replace that sample with a custom business API; explain the starting domain and
where it needs adapting when handing off the generated service.

The AI output uses opt-in Ollama classification followed by Java-owned lookups.
Its default Order API requires fresh local bearer credentials and runs without
a model. Regular tests use a fake model endpoint. It has no Helm chart or
production identity integration. Using this skill for an API adds no runtime AI.

Collect the service name, group ID, artifact ID, Java package and destination.
Infer values from the request or project conventions; suggest matching service
and artifact names. Ask for critical missing choices and resolve unsupported
requirements before writing output. Ports default to `8080` and `8081`.

## Run the bundled generator

Locate this skill's absolute `SKILL.md` path from the loaded path, or append
`/SKILL.md` to the skill directory supplied by the client. Set
`skill_file` to that path and derive the plugin root from it, independently of
the shell working directory:

```bash
plugin_root="$(cd "$(dirname "$skill_file")/../.." && pwd -P)"
```

Use a new absolute destination in the user's workspace, outside the plugin
installation/cache. The generator rejects existing directories and symlinks.
Generation needs Bash, `tar`, `find` and standard Unix tools on macOS, Linux or
WSL2. Java and Docker are needed for verification, not for copying the scaffold.

Claude Code can strip Git metadata from its installed copy. If both Git and
`STARTER_SOURCE` are absent, inspect `installed_plugins.json` in the plugin cache
parent (the directory containing `cache/`). Use `gitCommitSha` only from an
unambiguous `java-seedworks@java-seedworks` entry whose physical `installPath`
and plugin version match this installation. A missing, malformed or ambiguous
record leaves provenance unknown. Do not edit the cache or infer cleanliness.

Set the selected values and pass them as quoted arguments:

```bash
generator_args=(
  --plugin
  --variant "$variant" --purpose "$purpose"
  --service-name "$service_name" --group-id "$group_id"
  --artifact-id "$artifact_id" --package-name "$package_name"
  --output-dir "$output_dir"
)
# Append --app-port / --management-port when the user selected other ports.
# If the matching installation record supplied a full commit, append:
# generator_args+=(--source-commit "$installed_source_commit")
bash "$plugin_root/scripts/init-service.sh" "${generator_args[@]}"
```

Always pass `--plugin`: it requires an explicit destination outside the
installation, including Git-backed caches that retain their own Git metadata.

If a packaged asset is missing, report an incomplete installation instead of
reconstructing the starter with model-written replacement files.

## Verify and hand off

Read the generated `README.md` and `STARTER.md`. With JDK 21 and Docker running,
run the matching verification command once from the generated directory.

| Framework in `STARTER.md` | Verify | Develop |
| --- | --- | --- |
| `spring-boot` | `./gradlew check bootJar` | `./gradlew bootRun` |
| `quarkus` | `./gradlew check quarkusBuild` | `./gradlew quarkusDev` |

Integration tests use disposable PostgreSQL containers. Quarkus Dev Services
starts PostgreSQL automatically. Follow the generated README to set up a private
`.env` with a unique `POSTGRES_PASSWORD` before starting Spring Boot or Compose.
If prerequisites are unavailable, keep the generated project and report the
checks that could not run.

Model inference remains opt-in. Tool installation, model downloads, deployment
and Git publication require their own user request; they are not generation steps.

Report the absolute output path, framework, selected variant/purpose and coordinates,
verification results and relevant first-run commands. Describe source version,
commit and working-tree state as recorded in `STARTER.md`; a development plugin
version does not establish a released starter baseline.
Git-backed installs can retain Git metadata; if neither that metadata nor a
packaged source stamp is available, an installation record can identify the
commit through `--source-commit`. Version and cache state remain `unknown`.
Without a matching record, report `unknown` rather than guessing.
