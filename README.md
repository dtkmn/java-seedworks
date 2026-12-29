# Java Seedworks

Generate a Java 21 backend with PostgreSQL, tests and containers. Spring Boot
MVC/JPA is the default. Choose WebFlux/R2DBC for reactive services or try the
[experimental Quarkus REST starter](#quarkus).

## Quickstart — Pick Your Path

| Path | Install / Start | Then |
| --- | --- | --- |
| **CLI** ([walkthrough](#start-a-new-service)) | `git clone --branch main --depth 1 https://github.com/dtkmn/java-seedworks.git` | Run `./scripts/init-service.sh` and follow the printed next steps |
| **Codex** ([details](#codex-plugin)) | `codex plugin marketplace add dtkmn/java-seedworks --ref main && codex plugin add java-seedworks@java-seedworks` | Ask Codex to generate a service with Java Seedworks |
| **Claude Code** ([details](#claude-code-plugin)) | `claude plugin marketplace add 'dtkmn/java-seedworks#main' && claude plugin install java-seedworks@java-seedworks` | Run `/java-seedworks:generate-service ...` |
| **Google Antigravity** ([details](#google-antigravity-plugin)) | `agy plugin install https://github.com/dtkmn/java-seedworks` | Ask Antigravity to use `generate-service` |

See [generation choices](#generation-choices) for support levels and the
experimental local Ollama workflow. Each service includes an `AGENTS.md` guide.

Previously `dtkmn/spring-boot-playground`. Update existing clones with:

```bash
git remote set-url origin https://github.com/dtkmn/java-seedworks.git
```

Your local directory can keep its existing name. For installed Codex plugins,
follow the [source migration instructions](#codex-plugin) below.

## Release Scope

Both maintained Spring Boot 4.2.1 API variants have been validated with PostgreSQL,
Docker Compose and local Kubernetes. The [v1.1.0 release](https://github.com/dtkmn/java-seedworks/releases/tag/v1.1.0)
predates the experimental Quarkus JVM starters. Use `main` to try them.
See the [adoption guide](docs/adoption/promotion-brief.md) for what the trials
covered and the [pilot playbook](docs/adoption/pilot-playbook.md) to run your own.

## Starter Contract

Maintained API outputs provide:
- Java 21 and the maintained Spring Boot 4.2.x line
- PostgreSQL plus Flyway
- Actuator, Prometheus metrics, and OTLP-ready tracing hooks
- Docker Compose-backed local development plus standalone container smoke coverage
- digest-pinned, non-root distroless Java runtime
- test baselines suitable for CI
- Kubernetes deployment support through Helm

Both experimental AI starters include PostgreSQL, observability, containers and tests.
They use local authentication fixtures and omit Helm and production deployment support.

The default starter contract does not include:
- Kafka and Kafka Streams
- websocket ingest pipelines
- domain-specific integrations
- a broad demo runtime at the repository root

## Generation Choices

Both flags are optional. The defaults are `--variant mvc-jpa` and `--purpose api`.
WebFlux supports API generation only. See the [version table](docs/releases/version-policy.md#current-baseline)
for the Java, framework, Gradle and PostgreSQL versions used together.

| `--variant` | `--purpose` | Stack | Support | Deployment |
| --- | --- | --- | --- | --- |
| `mvc-jpa` | `api` | [Spring MVC + JPA](#start-a-new-service) | Maintained default | Host, Compose, Helm |
| `webflux-r2dbc` | `api` | [Spring WebFlux + R2DBC](#webflux-r2dbc) | Maintained advanced | Host, Compose, Helm |
| `quarkus` | `api` | [Quarkus REST + Hibernate ORM Panache](#quarkus) | Experimental JVM | Host, Compose, Helm |
| `mvc-jpa` | `ai` | [Spring AI + JPA](variants/mvc-jpa/ai/README.md) | Experimental | Host and local Compose |
| `quarkus` | `ai` | [Quarkus LangChain4j + JDBC](variants/quarkus/ai/README.md) | Experimental JVM | Host and local Compose |

Generated services omit MCP. API output omits AI dependencies and AI credentials.
Both AI starters run the Order API without a model by default and require fresh
local authentication tokens. Configure the Ollama model and endpoint at runtime.

## Repository Layout

- `variants/mvc-jpa`: default API starter plus experimental AI assets
- `variants/webflux-r2dbc`: supported advanced variant for reactive workloads
- `variants/quarkus`: experimental REST API with Hibernate ORM Panache and a separate LangChain4j workflow
- `examples/kafka-basic`: minimal HTTP-to-Kafka example
- `examples/kafka-streams`: isolated stream-processing example
- `examples/binance-websocket`: websocket-to-Kafka market-data example
- `examples/ai-mcp`: REST and read-only MCP example with optional Ollama summaries
- [`examples/quarkus-ai`](examples/quarkus-ai/README.md): paired comparison of both generated AI starters
- `deploy/helm/spring-service-starter`: shared Kubernetes deployment chart
- `docs/adr`: architecture decision records
- `docs/adoption`: pilot execution guidance
- `docs/releases`: release readiness checklists
- `scripts/init-service.sh`: starter bootstrap script

## Start A New Service

Prerequisites: Git, a Java 21 JDK, a running Docker engine with Docker Compose v2,
OpenSSL, and Bash with standard Unix tools (`tar`, `find`, and `curl`). Use macOS,
Linux, or WSL2. The first run downloads Gradle, dependencies and container images.

The traditional clone-and-script workflow below remains supported. The
[Codex](#codex-plugin), [Claude Code](#claude-code-plugin), and
[Google Antigravity](#google-antigravity-plugin) plugins provide additional
generation entry points using the same assets.

Start from the stabilized `main` branch in a new directory:

```bash
git clone --branch main --depth 1 https://github.com/dtkmn/java-seedworks.git
cd java-seedworks
./scripts/init-service.sh \
  --variant mvc-jpa \
  --service-name customer-profile \
  --group-id tech.company.platform \
  --artifact-id customer-profile \
  --package-name tech.company.platform.customerprofile
cd generated/customer-profile
[ -e .env ] || (umask 077; set -C; password=$(openssl rand -hex 32) && echo "POSTGRES_PASSWORD=$password" > .env)
./gradlew bootRun
```

The setup command creates a private `.env` with a random PostgreSQL password
and preserves any existing file. Keep that terminal running. Spring Boot
starts PostgreSQL on loopback through `compose.yaml` and Flyway creates the schema
and seed data. Once the application has started, run this request in a second terminal:

```bash
curl -fsS http://localhost:8080/api/v1/customers
```

A fresh database returns:

```json
[{"id":1,"firstName":"John","lastName":"Doe"}]
```

Press Ctrl-C in the first terminal to stop the application and its managed database.
Restart with `./gradlew bootRun` from `generated/customer-profile`; keep the database
container to retain local data. For build/test commands, port overrides, and where
to extend the application, see the current
[MVC/JPA instructions](variants/mvc-jpa/template/README.md) or
[WebFlux/R2DBC instructions](variants/webflux-r2dbc/template/README.md).

For the reactive variant, choose `--variant webflux-r2dbc` and an unused artifact
name/output directory. The generation and first-run steps are otherwise the same.

Each Spring API smoke test uses its own temporary Compose project and database.
Use free ports for the smoke tests. If you generated your service from an older
version, check its cleanup commands before running them against local data.

Output is created under `generated/<artifact-id>` by default.

### Experimental AI starters

Generate the default Spring AI service from the repository root. To try
Quarkus LangChain4j, replace `--variant mvc-jpa` with `--variant quarkus`.

```bash
./scripts/init-service.sh \
  --variant mvc-jpa \
  --purpose ai \
  --service-name order-support \
  --group-id tech.company.platform \
  --artifact-id order-support \
  --package-name tech.company.platform.ordersupport
cd generated/order-support
```

Follow **First run** in the generated `README.md` to create private credentials
and start the Order API. For optional local inference, set `OLLAMA_MODEL` to an
installed model such as `qwen3.5:4b`. Enable `PILOT_AI_ENABLED=true` on Quarkus
or the `ai` profile on Spring Boot.

The model classifies a question as status, delay reason or clarification.
Java performs owner-scoped read-only lookups and constructs the factual answer.
The model receives only the question and classification instructions, without
application records, authenticated identity or tools.

### Generated service files

The raw templates use the repository's shared Gradle wrapper. The generator
copies that wrapper into each generated service; do not add separate wrappers
under `variants/*/template`. In IntelliJ IDEA, import a generated service as a
Gradle project. Linking a raw template can cause the IDE to generate another
wrapper inside it.

To pin the API walkthrough to `v1.0.0`, replace `--branch main` with
`--branch v1.0.0`. That release generates APIs only and requires Perl. It lacks
the `--purpose` option, `STARTER.md` and a bundled license. Copy [LICENSE](LICENSE)
into services generated from that tag to retain the starter's copyright and
permission notice.

Generated services include the following assets.
- application code for the selected variant
- the starter's MIT license and copyright notice
- `STARTER.md` with the source commit, release status, framework, variant, purpose, model integration, generator contract, and original generation options
- `AGENTS.md` with layout, conventions, guardrails, and commands for coding agents
- `.dockerignore` and `.gitignore`
- `gradlew`, `gradlew.bat`, and `gradle/wrapper`
- a starter CI workflow under `.github/workflows/ci.yml`
- a tag-gated publish workflow under `.github/workflows/publish.yml`
- Dependabot and baseline support/changelog docs
- CycloneDX SBOM generation through `./gradlew check`
- JaCoCo coverage reports from the default test lifecycle
- `RELEASING.md` with branch and tag rules
- `compose.yaml` for Spring Boot development with `bootRun`, or automatic PostgreSQL Dev Services with `quarkusDev`
- `docker-compose.yml` for full container smoke validation
- `scripts/dev-smoke-test.sh` and `scripts/smoke-test.sh`
- local env template and OTLP tracing hooks, plus an opt-in structured logging profile for Spring Boot
- digest-pinned distroless Java runtime running as non-root
- for API output, a vendored Helm chart under `deploy/helm/spring-service-starter` and service-specific values for dev, staging, and prod

For an existing service, follow the [manual upgrade guide](docs/adoption/upgrading-generated-services.md)
to compare starter versions and apply relevant changes while preserving application code.

## Codex plugin

The experimental Codex plugin generates and verifies services using its bundled
templates. For unreleased variants, package your local checkout using the
maintainer instructions below.

Install directly from GitHub without cloning the repository. With a Codex CLI
providing `plugin add` (validated with 0.163.0):

```bash
codex plugin marketplace add dtkmn/java-seedworks --ref main
codex plugin add java-seedworks@java-seedworks
codex plugin list --marketplace java-seedworks
```

For the Codex desktop app, register the GitHub marketplace with the first command,
quit and reopen the app, then install Java Seedworks from that source in
**Plugins**. If you already installed it with the CLI, check that it is enabled
in the app. Start a new local conversation after installation.

In a new local Codex conversation, ask:

> Use Java Seedworks to generate a service named orders-api in my projects
> directory, using PostgreSQL, tests and Docker. Ask me for any missing details.

The `generate-service` skill resolves the installed assets, writes to your chosen
new project directory, and runs the generated Gradle checks when Java 21 and
Docker are ready. Inspect `STARTER.md` for the generation baseline. Java/Docker
are not needed just to copy the scaffold; they are needed to build and run it.
Use the generated README for first-run credentials and optional AI setup.

<details>
<summary>Maintainer packaging, updates, and migration from the old repo name</summary>

Maintainers can test changes before pushing by preparing a local package. Choose
a new directory outside the checkout whose parent already exists:

```bash
./scripts/package-plugin.sh /tmp/java-seedworks-plugin
codex plugin marketplace add /tmp/java-seedworks-plugin
codex plugin add java-seedworks@java-seedworks
```

The package contains the generator, templates, wrapper, license, API deployment
assets, generation skill and marketplace catalog. It excludes local build/cache
files and private environment files. `STARTER_SOURCE` retains the source commit,
release label when available, and clean/modified state. A package made from a
modified checkout retains that fact; its plugin version is not a claim that the
starter has been released.

If your marketplace uses the former `dtkmn/spring-boot-playground` source,
remove the previous installation and marketplace first. Use the same steps to
reinstall from updated GitHub contents, switch between GitHub and a local
package, or change the local package path:

```bash
codex plugin remove java-seedworks@java-seedworks
codex plugin marketplace remove java-seedworks
```

Then repeat the installation commands for your chosen source and start a new
conversation. When publishing changed plugin assets, maintainers should set the
same new version in both `plugin.json` and `.claude-plugin/plugin.json`.
An installed plugin uses its cached copy. Existing generated applications
follow the manual update process in the
[upgrade guide](docs/adoption/upgrading-generated-services.md).

</details>

GitHub installation does not require a release archive or an official plugin
directory listing. The manual generator remains available without installing
Codex.

## Claude Code plugin

The experimental Claude Code adapter uses the same `generate-service` skill,
generator and assets as the Codex plugin.
Generation needs Bash and standard Unix tools; Java 21 and Docker are needed
for the generated checks and application.

With Claude Code installed, register the GitHub marketplace and install:

```bash
claude plugin marketplace add 'dtkmn/java-seedworks#main'
claude plugin install java-seedworks@java-seedworks
claude plugin list
```

Start a new Claude Code session in your workspace, then invoke the skill:

```text
/java-seedworks:generate-service Create a customer-profile MVC/JPA API in my projects directory with PostgreSQL, tests and Docker. Ask me for any missing details.
```

Choose a new destination outside the plugin installation. The skill gathers
missing coordinates and runs the selected framework's checks and packaging task
when prerequisites are ready. Follow the generated README to run or adapt the
Customer API and inspect `STARTER.md` for its source baseline.

<details>
<summary>Local testing and updates</summary>

For local testing before pushing, prepare a new package with
`./scripts/package-plugin.sh /tmp/java-seedworks-plugin` as described above,
then register that directory instead of the GitHub source:

```bash
claude plugin marketplace add /tmp/java-seedworks-plugin
claude plugin install java-seedworks@java-seedworks
```

For updates, refresh the marketplace and installed plugin, then start a new
session:

```bash
claude plugin marketplace update java-seedworks
claude plugin update java-seedworks@java-seedworks
```

Claude Code keeps the cached GitHub installation when the plugin version is
unchanged, even if new commits are available. For existing generated services,
follow the [manual upgrade guide](docs/adoption/upgrading-generated-services.md).

</details>

## Google Antigravity plugin

The experimental Google Antigravity adapter uses the root `plugin.json`,
`skills/generate-service`, generator, and packaged assets directly.
Antigravity reads `name`, `version`, `description`,
`author`, and `repository` from `plugin.json` and ignores Codex-only keys.

Install directly from GitHub with the Antigravity CLI (`agy`):

```bash
agy plugin install https://github.com/dtkmn/java-seedworks
agy plugin list
```

In a new conversation, ask Antigravity to use `generate-service` with a new
destination outside the plugin directory.

<details>
<summary>Local testing, provenance, and validation notes</summary>

For local testing before pushing, prepare a new package with
`./scripts/package-plugin.sh /tmp/java-seedworks-plugin` as described above,
then validate or install it directly:

```bash
agy plugin validate --strict /tmp/java-seedworks-plugin
```

Packaging preserves `STARTER_SOURCE`; if Git metadata and `STARTER_SOURCE` are
both absent, pass `--source-commit` explicitly or report source provenance as
`unknown`.

*Validation note:* Verified with Antigravity CLI `1.6.1` (`agy plugin validate --strict`
passed with 0 errors and 0 warnings on the checkout, packaged directory, and
GitHub URL; isolated GitHub and local-package install, `init-service.sh --plugin`
generation with `v1.1.0` clean provenance from GitHub, and uninstall all passed)
and the live Antigravity App plugin loader (`hub-2.42.0`). The existing
`.agents/plugins/marketplace.json` catalog uses Codex's local-source format and
is not used for Antigravity installation.

</details>

## Variants

### `mvc-jpa`
Use this when:
- the service is request/response heavy
- the team wants the lowest-friction Spring path
- JPA and standard blocking I/O are acceptable

### `webflux-r2dbc`
Use this when:
- the service has a real reactive requirement
- the team is comfortable with Reactor and reactive persistence
- non-blocking I/O provides clear value

### `quarkus`

Try the experimental Quarkus 4.0.2.1 JVM API from the repository root with
JDK 21 and Docker running.

```bash
./scripts/init-service.sh \
  --variant quarkus \
  --service-name customer-rest \
  --group-id tech.company.platform \
  --artifact-id customer-rest \
  --package-name tech.company.platform.customerrest
cd generated/customer-rest
./gradlew quarkusDev
```

Dev Services starts PostgreSQL automatically. Try the seeded
[Customer API](http://127.0.0.1:8080/api/v1/customers) or open
[Swagger UI](http://127.0.0.1:8081/q/swagger-ui/) in dev mode. The management
port also serves [readiness](http://127.0.0.1:8081/q/health/ready) and
[Prometheus metrics](http://127.0.0.1:8081/q/metrics).

Press Ctrl-C to stop dev mode. Run the checks and build the JVM package from
the generated directory.

```bash
./gradlew check quarkusBuild
```

Configure the service in `src/main/resources/application.properties`. For Docker
Compose, copy `.env.example` to `.env` if needed, set a unique `POSTGRES_PASSWORD`
and run `docker compose up --build`. See the [Quarkus starter guide](variants/quarkus/template/README.md).

## Examples

Examples are runnable, isolated projects outside the generator.

Run the Kafka Basic example from the repository root.

```bash
./gradlew -p examples/kafka-basic test
cp examples/kafka-basic/.env.example examples/kafka-basic/.env
cd examples/kafka-basic && docker compose --env-file .env up --build
```

## Kubernetes And Helm

All API variants share `deploy/helm/spring-service-starter`. AI output omits
Helm. Preview from the generated service root with its own values file.
For Quarkus this selects the JVM runtime settings and SmallRye Health probes.

```bash
helm template customer-rest deploy/helm/spring-service-starter -f deploy/helm/values-dev.yaml
```

Before installing, replace the example `image.repository` and `image.tag` in
`deploy/helm/values-dev.yaml` with an image your cluster can run. Set
`postgres.host`, `postgres.port` and `postgres.database` for an existing,
reachable PostgreSQL database. Set `secrets.existingSecret` to the name of a
[Secret in the release namespace](deploy/helm/spring-service-starter/README.md#secret-contract)
with `POSTGRES_USER` and `POSTGRES_PASSWORD` for Spring Boot or
`QUARKUS_DATASOURCE_USERNAME` and `QUARKUS_DATASOURCE_PASSWORD` for Quarkus.

Supported chart contract:
- `framework` (defaults to `spring-boot`)
- `image.repository`
- `image.tag`
- `service.port`
- [`preStopDelaySeconds`](deploy/helm/spring-service-starter/README.md#rolling-updates) (defaults to 2 on Kubernetes 1.34+, set to 0 to disable)
- `env`
- `secrets.existingSecret`
- `serviceAccount`
- `podAnnotations`
- `podSecurityContext`
- `containerSecurityContext`
- `resources`
- `autoscaling.enabled`
- `ingress.enabled`
- `ingress.hosts`
- `nodeSelector`
- `tolerations`
- `affinity`
- `podDisruptionBudget`
- `postgres.enabled`
- `postgres.host`
- `postgres.port`
- `postgres.database`
- `management.port`

Default deployment assumptions:
- external PostgreSQL
- no bundled Kafka
- Spring Boot Actuator health probes or Quarkus SmallRye Health probes
- HPA support is optional and disabled by default
- Java 25 migration remains a separate modernization tranche

## Governance

- `SUPPORT.md`: support window and update cadence
- `CHANGELOG.md`: release history
- `RELEASING.md`: release process and stabilization rules
- `CONTRIBUTING.md`: contribution and review rules
- `docs/adoption/pilot-playbook.md`: pilot execution and evidence rules
- `docs/adoption/promotion-brief.md`: adoption guidance and validation boundaries
- `docs/releases/release-readiness-checklist.md`: readiness checks for each release
- `docs/releases/version-policy.md`: Java, Spring Boot, Gradle, and migration policy
- `docs/security/supply-chain-baseline.md`: SBOM, Dependabot, and scanner guardrails
- `docs/adr`: architectural decisions

## Root Repository Behavior

The repository root is no longer a runnable Spring application. Runtime code lives under `variants/` and `examples/`. This keeps the root of the repository focused on starter assets, governance, and validation.

## License

The starter's original code, documentation, and templates are available under the
[MIT License](LICENSE). The generator in this checkout includes a copy of this
license for the copied scaffold. You may use and modify it in public, private, or
commercial applications; retain the copyright and permission notice when distributing copies
or substantial portions. Third-party components, including the Gradle wrapper,
retain their own licenses and notices.
