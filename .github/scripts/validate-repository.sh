#!/usr/bin/env bash
set -euo pipefail

repo_root="$(cd "$(dirname "${BASH_SOURCE[0]}")/../.." && pwd)"
cd "$repo_root"

required_paths=(
  "variants/mvc-jpa/template/compose.yaml"
  "variants/webflux-r2dbc/template/compose.yaml"
  "variants/quarkus/template/gradle.properties"
  "variants/quarkus/template/scripts/smoke-common.sh"
  "variants/quarkus/ai/gradle/ai.gradle"
  "variants/quarkus/ai/src/main/resources/application.properties"
  "variants/quarkus/ai/docker-compose.yml"
  "variants/quarkus/ai/README.md"
  "variants/quarkus/ai/AGENTS.md"
  "variants/quarkus/ai/.github/workflows/ci.yml"
  "variants/quarkus/ai/scripts/smoke-common.sh"
  "variants/mvc-jpa/ai/gradle/ai.gradle"
  "variants/mvc-jpa/ai/src/main/resources/application-ai.yaml"
  "variants/mvc-jpa/ai/compose.yaml"
  "variants/mvc-jpa/ai/docker-compose.yml"
  "variants/mvc-jpa/ai/README.md"
  "variants/mvc-jpa/ai/AGENTS.md"
  "variants/mvc-jpa/ai/.github/workflows/ci.yml"
  "variants/mvc-jpa/ai/.github/workflows/publish.yml"
  "variants/mvc-jpa/ai/scripts/dev-smoke-test.sh"
  "variants/mvc-jpa/ai/scripts/smoke-test.sh"
  "examples/kafka-basic"
  "examples/kafka-streams"
  "examples/binance-websocket"
  "examples/ai-mcp"
  "deploy/helm/spring-service-starter"
  "deploy/helm/spring-service-starter/values.schema.json"
  ".github/ISSUE_TEMPLATE/pilot-feedback.yml"
  "docs/adr/ADR-001-default-starter-and-variants.md"
  "docs/adr/ADR-002-kubernetes-and-helm.md"
  "docs/adr/ADR-003-2026-modernization-tranches.md"
  "docs/adr/ADR-004-promotion-and-supply-chain-baseline.md"
  "docs/adoption/pilot-playbook.md"
  "docs/adoption/promotion-brief.md"
  "docs/releases/release-readiness-checklist.md"
  "docs/releases/version-policy.md"
  "docs/security/supply-chain-baseline.md"
  "RELEASING.md"
  "scripts/init-service.sh"
  "scripts/starter-provenance.sh"
  "scripts/package-plugin.sh"
  "plugin.json"
  ".agents/plugins/marketplace.json"
  ".claude-plugin/plugin.json"
  ".claude-plugin/marketplace.json"
  "skills/generate-service/SKILL.md"
  ".github/scripts/test-generator.sh"
)

templates=(variants/mvc-jpa/template variants/webflux-r2dbc/template variants/quarkus/template)
for template in "${templates[@]}"; do
  for file in .gitignore .dockerignore docker-compose.yml README.md AGENTS.md SUPPORT.md CHANGELOG.md RELEASING.md \
      .github/workflows/ci.yml .github/workflows/publish.yml .github/dependabot.yaml \
      scripts/dev-smoke-test.sh scripts/smoke-test.sh deploy/helm/values-{dev,staging,prod}.yaml; do
    required_paths+=("$template/$file")
  done
done

failures=0

for path in "${required_paths[@]}"; do
  if [[ ! -e "$path" ]]; then
    echo "::error::Missing required repository path: $path"
    failures=1
  fi
done

require_contains() {
  local file="$1"
  local needle="$2"
  local message="$3"

  if ! grep -Fq -- "$needle" "$file"; then
    echo "::error file=$file::$message"
    failures=1
  fi
}

for template_path in "${templates[@]}"; do
  require_contains "$template_path/build.gradle" "id 'org.cyclonedx.bom'" \
    "Missing CycloneDX SBOM plugin"
  if [[ "$template_path" == variants/quarkus/template ]]; then
    require_contains "$template_path/build.gradle" "io.quarkus:quarkus-jacoco" "Missing Quarkus JaCoCo integration"
    require_contains "$template_path/Dockerfile" 'CMD ["quarkus-run.jar"]' "Missing Quarkus fast JAR entrypoint"
    require_contains "$template_path/.github/workflows/publish.yml" 'uses: ./.github/workflows/ci.yml' \
      "Publish workflow must run the generated Quarkus CI workflow"
  else
    require_contains "$template_path/build.gradle" "id 'jacoco'" "Missing JaCoCo coverage plugin"
    require_contains "$template_path/Dockerfile" 'CMD ["app.jar"]' "Missing Spring Boot JAR entrypoint"
    require_contains "$template_path/.github/workflows/publish.yml" "./gradlew check --no-daemon" \
      "Publish workflow must run Gradle check"
  fi
  require_contains "$template_path/Dockerfile" "FROM gcr.io/distroless/java21-debian13:nonroot@sha256:" \
    "Dockerfile must pin the supported distroless Java runtime"
  require_contains "$template_path/Dockerfile" "USER 65532:65532" \
    "Dockerfile must run as the distroless non-root user"
  require_contains "$template_path/.github/workflows/ci.yml" "./gradlew check --no-daemon" \
    "CI must run Gradle check"
  require_contains "$template_path/.github/dependabot.yaml" 'package-ecosystem: "docker"' \
    "Dependabot must track Docker updates"
done

if [[ "$failures" -ne 0 ]]; then
  exit 1
fi

python3 - <<'PY'
import json
import re
import sys
from pathlib import Path

codex = json.loads(Path('plugin.json').read_text())
claude = json.loads(Path('.claude-plugin/plugin.json').read_text())
for key in ('name', 'version', 'description', 'author', 'repository', 'license'):
    assert codex[key] == claude[key], f'Plugin metadata differs between clients: {key}'
for catalog in ('.agents/plugins/marketplace.json', '.claude-plugin/marketplace.json'):
    marketplace = json.loads(Path(catalog).read_text())
    assert marketplace['name'] == codex['name'], f'Marketplace identity differs: {catalog}'
    assert [plugin['name'] for plugin in marketplace['plugins']] == [codex['name']], catalog

dockerfiles = (
    'variants/mvc-jpa/template/Dockerfile',
    'variants/webflux-r2dbc/template/Dockerfile',
    'variants/quarkus/template/Dockerfile',
    'examples/ai-mcp/Dockerfile',
    'examples/binance-websocket/Dockerfile',
    'examples/kafka-basic/Dockerfile',
    'examples/kafka-streams/Dockerfile',
)
from_re = re.compile(r'^\s*FROM\s+(\S+)(?:\s+AS\s+\S+)?\s*$', re.IGNORECASE)
builder_re = re.compile(r'^gradle:[^\s@]+-jdk21(?:@sha256:[0-9a-f]{64})?$')
runtime_re = re.compile(r'^gcr\.io/distroless/java21-debian13:nonroot@sha256:[0-9a-f]{64}$')

errors = []
builders = {}
runtimes = {}
for df in dockerfiles:
    path = Path(df)
    if not path.is_file():
        errors.append(f'::error file={df}::Missing Dockerfile required for base image parity check')
        continue
    images = [m.group(1) for line in path.read_text().splitlines() if (m := from_re.match(line))]
    matched_builders = [img for img in images if builder_re.match(img)]
    matched_runtimes = [img for img in images if runtime_re.match(img)]
    if len(matched_builders) != 1:
        errors.append(
            f'::error file={df}::Expected exactly one gradle:*-jdk21 builder image, found: {matched_builders or "none"}'
        )
    else:
        builders[df] = matched_builders[0]
    if len(matched_runtimes) != 1:
        errors.append(
            '::error file='
            f'{df}::Expected exactly one digest-pinned gcr.io/distroless/java21-debian13:nonroot runtime image, '
            f'found: {matched_runtimes or "none"}'
        )
    else:
        runtimes[df] = matched_runtimes[0]

if len(set(builders.values())) > 1:
    summary = ', '.join(f'{df}={img}' for df, img in builders.items())
    errors.append(f'::error::Builder image drift across Dockerfiles: {summary}')
if len(set(runtimes.values())) > 1:
    summary = ', '.join(f'{df}={img}' for df, img in runtimes.items())
    errors.append(f'::error::Runtime image digest drift across Dockerfiles: {summary}')

if errors:
    print('\n'.join(errors), file=sys.stderr)
    sys.exit(1)
PY

echo "Repository layout and starter contracts are valid."
