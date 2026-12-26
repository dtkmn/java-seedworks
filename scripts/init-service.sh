#!/usr/bin/env bash
set -Eeuo pipefail

usage() {
  cat <<USAGE
Usage:
  ./scripts/init-service.sh \\
    [--variant mvc-jpa|webflux-r2dbc|quarkus] \\
    [--purpose api|ai] \\
    --service-name <name> \\
    --group-id <group> \\
    --artifact-id <artifact> \\
    --package-name <package> \\
    [--output-dir <dir>] \\
    [--plugin] \\
    [--source-commit <full-commit>] \\
    [--app-port <port>] \\
    [--management-port <port>]

Defaults to Spring Boot mvc-jpa and purpose api. Quarkus is experimental.
Experimental ai uses Ollama with Spring AI (mvc-jpa) or LangChain4j (quarkus).
Plugin mode requires --output-dir outside the starter installation.
Source commit can identify an installation without Git; it must agree with any known origin.
USAGE
}
fail() { echo "$*" >&2; exit 1; }

variant="mvc-jpa"
purpose="api"
service_name=""
group_id=""
artifact_id=""
package_name=""
output_dir=""
app_port="8080"
management_port="8081"
plugin_mode=false
source_commit=""

while [[ $# -gt 0 ]]; do
  case "$1" in
    -h|--help) usage; exit 0 ;;
    --plugin) plugin_mode=true; shift ;;
    --variant|--purpose|--service-name|--group-id|--artifact-id|--package-name|--output-dir|--app-port|--management-port|--source-commit)
      [[ $# -ge 2 && -n "$2" && "$2" != --* ]] || fail "Missing value for $1"
      option=$1
      value=$2
      case "$option" in
        --variant) variant=$value ;;
        --purpose) purpose=$value ;;
        --service-name) service_name=$value ;;
        --group-id) group_id=$value ;;
        --artifact-id) artifact_id=$value ;;
        --package-name) package_name=$value ;;
        --output-dir) output_dir=$value ;;
        --app-port) app_port=$value ;;
        --management-port) management_port=$value ;;
        --source-commit) source_commit=$value ;;
      esac
      shift 2
      ;;
    *) fail "Unknown argument: $1" ;;
  esac
done

[[ -n "$service_name" && -n "$group_id" && -n "$artifact_id" && -n "$package_name" ]] ||
  { usage >&2; fail "Service name, group, artifact and package are required"; }
case "$variant" in
  mvc-jpa|webflux-r2dbc) framework=spring-boot ;;
  quarkus) framework=quarkus ;;
  *) fail "Unsupported variant: $variant" ;;
esac
case "$purpose" in api|ai) ;; *) fail "Unsupported purpose: $purpose" ;; esac
[[ "$purpose" != ai || "$variant" == mvc-jpa || "$variant" == quarkus ]] ||
  fail "AI purpose requires the mvc-jpa or quarkus variant"

for name in "$service_name" "$artifact_id"; do
  [[ "$name" =~ ^[a-z0-9]+(-[a-z0-9]+)*$ && ${#name} -le 63 ]] ||
    fail "Service and artifact names must be lowercase letters/digits separated by hyphens, at most 63 characters"
done
[[ "$group_id" =~ ^[A-Za-z_][A-Za-z0-9_]*(\.[A-Za-z_][A-Za-z0-9_]*)*$ ]] ||
  fail "Group ID must contain dot-separated identifiers"
[[ "$package_name" =~ ^[A-Za-z_][A-Za-z0-9_]*(\.[A-Za-z_][A-Za-z0-9_]*)*$ ]] ||
  fail "Package must contain dot-separated Java identifiers"
IFS='.' read -r -a package_parts <<< "$package_name"
for part in "${package_parts[@]}"; do
  case "$part" in
    abstract|assert|boolean|break|byte|case|catch|char|class|const|continue|default|do|double|else|enum|extends|final|finally|float|for|goto|if|implements|import|instanceof|int|interface|long|native|new|package|private|protected|public|return|short|static|strictfp|super|switch|synchronized|this|throw|throws|transient|try|void|volatile|while|true|false|null|_)
      fail "Package contains a reserved Java identifier: $part" ;;
  esac
done
for port in "$app_port" "$management_port"; do
  [[ "$port" =~ ^[0-9]+$ && ${#port} -le 5 ]] || fail "Ports must be integers from 1 to 65535"
  (( 10#$port >= 1 && 10#$port <= 65535 )) || fail "Ports must be integers from 1 to 65535"
done
app_port=$((10#$app_port))
management_port=$((10#$management_port))
[[ "$app_port" != "$management_port" ]] || fail "Application and management ports must differ"

script_dir=$(cd "$(dirname "$0")" && pwd)
repo_root=$(cd "$script_dir/.." && pwd -P)
template_dir="$repo_root/variants/$variant/template"
ai_dir="$repo_root/variants/$variant/ai"
shared_chart_dir="$repo_root/deploy/helm/spring-service-starter"
[[ "$plugin_mode" != true || -n "$output_dir" ]] || fail "Plugin mode requires --output-dir outside its installation"
output_dir=${output_dir:-"$repo_root/generated/$artifact_id"}
package_path=${package_name//./\/}

# Resolve the existing ancestor without creating anything. Refuse a dangling
# link, a file parent or a destination inside any source assets.
[[ ! -e "$output_dir" && ! -L "$output_dir" ]] || fail "Output directory already exists: $output_dir"
[[ "$output_dir" == /* ]] || output_dir="$PWD/$output_dir"
while [[ "$output_dir" == */ ]]; do output_dir=${output_dir%/}; done
leaf=${output_dir##*/}
[[ -n "$leaf" && "$leaf" != . && "$leaf" != .. ]] || fail "Choose a new output directory"
parent=${output_dir%/*}
suffix="/$leaf"
while [[ ! -d "$parent" ]]; do
  [[ ! -e "$parent" && ! -L "$parent" ]] || fail "Output parent is not a directory: $parent"
  component=${parent##*/}
  [[ "$component" != . && "$component" != .. && -n "$component" ]] ||
    fail "Normalize output parents before generation"
  suffix="/$component$suffix"
  parent=${parent%/*}
  [[ -n "$parent" ]] || parent="/"
done
parent=$(cd "$parent" && pwd -P)
output_dir="${parent%/}$suffix"
case "$output_dir/" in
  "$repo_root/variants/"*|"$repo_root/deploy/"*|"$repo_root/gradle/"*|"$repo_root/scripts/"*)
    fail "Output must be outside starter source assets" ;;
esac
if [[ "$plugin_mode" == true || -e "$repo_root/STARTER_SOURCE" || -L "$repo_root/STARTER_SOURCE" ]]; then
  case "$output_dir/" in
    "$repo_root/"*) fail "Plugin or packaged starter output must be outside its installation; pass --output-dir" ;;
  esac
fi

require_file() { [[ -f "$1" && ! -L "$1" ]] || fail "Required asset missing or not a regular file: $1"; }
common_files=(
  .env.example .gitignore .dockerignore build.gradle settings.gradle Dockerfile
  README.md AGENTS.md SUPPORT.md CHANGELOG.md RELEASING.md docker-compose.yml
  .github/workflows/ci.yml .github/workflows/publish.yml .github/dependabot.yaml
  scripts/dev-smoke-test.sh scripts/smoke-test.sh
)
if [[ "$framework" == quarkus ]]; then
  common_files+=(gradle.properties scripts/smoke-common.sh src/main/resources/application.properties)
  customer_files=(
    src/main/resources/db/migration/V1__create_customer_table.sql
    src/main/java/__PACKAGE_PATH__/Customer.java
    src/main/java/__PACKAGE_PATH__/CustomerRepository.java
    src/main/java/__PACKAGE_PATH__/CustomerResource.java
    src/main/java/__PACKAGE_PATH__/CustomerProblems.java
    src/test/java/__PACKAGE_PATH__/CustomerResourceTest.java
    src/integrationTest/java/__PACKAGE_PATH__/CustomerResourceIT.java
  )
else
  common_files+=(
    compose.yaml src/main/java/__PACKAGE_PATH__/Application.java
    src/main/java/__PACKAGE_PATH__/web/ApiExceptionHandler.java
    src/main/resources/application.yaml src/main/resources/application-docker.yaml
    src/main/resources/application-structured-logging.yaml
    src/test/java/__PACKAGE_PATH__/observability/TracingConfigurationTest.java
  )
  if [[ "$variant" == mvc-jpa ]]; then
    common_files+=(src/main/java/__PACKAGE_PATH__/web/BaseApiExceptionHandler.java)
  fi
  customer_files=(
    src/main/java/__PACKAGE_PATH__/domain/Customer.java
    src/main/java/__PACKAGE_PATH__/domain/CustomerRequest.java
    src/main/java/__PACKAGE_PATH__/domain/CustomerResponse.java
    src/main/java/__PACKAGE_PATH__/repository/CustomerRepository.java
    src/main/java/__PACKAGE_PATH__/service/CustomerService.java
    src/main/java/__PACKAGE_PATH__/web/CustomerController.java
    src/test/java/__PACKAGE_PATH__/web/CustomerApiIntegrationTest.java
    src/test/java/__PACKAGE_PATH__/web/CustomerControllerTest.java
    src/main/resources/db/migration/V1__create_customer_table.sql
  )
fi
for file in "${common_files[@]}" "${customer_files[@]}"; do require_file "$template_dir/$file"; done
for file in gradlew gradlew.bat LICENSE gradle/wrapper/gradle-wrapper.jar gradle/wrapper/gradle-wrapper.properties; do
  require_file "$repo_root/$file"
done
if [[ "$purpose" == api ]]; then
  for file in Chart.yaml values.yaml values.schema.json README.md values-dev.yaml values-staging.yaml values-prod.yaml \
      templates/_helpers.tpl templates/deployment.yaml templates/service.yaml templates/serviceaccount.yaml \
      templates/hpa.yaml templates/ingress.yaml templates/pdb.yaml; do
    require_file "$shared_chart_dir/$file"
  done
  for file in values-dev.yaml values-staging.yaml values-prod.yaml; do require_file "$template_dir/deploy/helm/$file"; done
elif [[ "$framework" == quarkus ]]; then
  for file in .env.example README.md AGENTS.md SUPPORT.md CHANGELOG.md RELEASING.md docker-compose.yml \
      gradle/ai.gradle .github/workflows/ci.yml scripts/smoke-common.sh src/main/resources/application.properties \
      src/main/java/__PACKAGE_PATH__/{LocalBearer,OrderAssistant,OrderClassifier,OrderResource,OrderService}.java \
      src/test/java/__PACKAGE_PATH__/{OllamaFixture,OllamaOrderEvaluationTest,OrderAssistantTest,OrderSupportTest}.java \
      src/integrationTest/java/__PACKAGE_PATH__/OrderSupportIT.java; do
    require_file "$ai_dir/$file"
  done
  # Both AI services ship independent copies of the same order schema and fixtures.
  migrations="$repo_root/variants/mvc-jpa/ai/src/main/resources/db/migration"
  order_sql=(V1__create_order_tables.sql V2__seed_order_fixtures.sql)
  for file in "${order_sql[@]}"; do require_file "$migrations/$file"; done
  docker_anchor='COPY build.gradle settings.gradle gradle.properties ./'
else
  ai_files=(
    .env.example README.md AGENTS.md SUPPORT.md CHANGELOG.md RELEASING.md compose.yaml docker-compose.yml gradle/ai.gradle
    .github/workflows/ci.yml .github/workflows/publish.yml scripts/dev-smoke-test.sh scripts/smoke-test.sh
    src/main/resources/application.yaml src/main/resources/application-docker.yaml src/main/resources/application-ai.yaml
    src/main/resources/db/migration/V1__create_order_tables.sql src/main/resources/db/migration/V2__seed_order_fixtures.sql
    src/main/java/__PACKAGE_PATH__/domain/PurchaseOrder.java src/main/java/__PACKAGE_PATH__/domain/Shipment.java
    src/main/java/__PACKAGE_PATH__/repository/OrderRepository.java src/main/java/__PACKAGE_PATH__/repository/ShipmentRepository.java
    src/main/java/__PACKAGE_PATH__/service/OrderService.java src/main/java/__PACKAGE_PATH__/security/LocalBearerSecurityConfiguration.java
    src/main/java/__PACKAGE_PATH__/ai/OrderAssistant.java src/main/java/__PACKAGE_PATH__/ai/InvocationBudget.java
    src/main/java/__PACKAGE_PATH__/ai/OrderTools.java src/main/java/__PACKAGE_PATH__/web/OrderController.java
    src/main/java/__PACKAGE_PATH__/web/OrderSupportController.java src/main/java/__PACKAGE_PATH__/web/ApiExceptionHandler.java
    src/test/java/__PACKAGE_PATH__/OrderAssistantIntegrationTest.java src/test/java/__PACKAGE_PATH__/ScriptedOllama.java
    src/test/java/__PACKAGE_PATH__/OllamaOrderEvaluationTest.java src/test/java/__PACKAGE_PATH__/LocalBearerStartupTest.java
    src/test/java/__PACKAGE_PATH__/ai/InvocationBudgetTest.java
  )
  for file in "${ai_files[@]}"; do require_file "$ai_dir/$file"; done
  docker_anchor='COPY settings.gradle .'
fi
if [[ "$purpose" == ai ]]; then
  docker_anchor_count=0
  while IFS= read -r line; do
    [[ "$line" != "$docker_anchor" ]] || docker_anchor_count=$((docker_anchor_count + 1))
  done < "$template_dir/Dockerfile"
  [[ "$docker_anchor_count" == 1 ]] || fail "$variant Dockerfile must have exactly one settings.gradle copy step"
fi

# Capture provenance before creating output; packages retain their source stamp.
# shellcheck source=starter-provenance.sh
source "$script_dir/starter-provenance.sh"
read_starter_provenance "$repo_root" "$source_commit" || fail "Could not read starter source provenance; supplied commit must be full-length and match any known origin"

copy_assets() {
  tar -C "$1" \
    --exclude='.gradle' --exclude='build' --exclude='out' \
    --exclude='.idea' --exclude='*.iml' --exclude='.git' \
    --exclude='.env' --exclude='.env.*' --exclude='.DS_Store' --exclude='*.log' \
    -cf - . | tar -C "$output_dir" -xf -
  cp "$1/.env.example" "$output_dir/.env.example"
}
mkdir -p "$(dirname "$output_dir")"
mkdir "$output_dir"
# Remove only this invocation's new output on an extraction/composition failure.
trap 'rm -rf -- "$output_dir"' ERR
copy_assets "$template_dir"
if [[ "$purpose" == ai ]]; then
  for file in "${customer_files[@]}"; do rm -- "$output_dir/$file"; done
  rm -rf -- "$output_dir/deploy"
  copy_assets "$ai_dir"
  if [[ "$framework" == quarkus ]]; then
    for file in "${order_sql[@]}"; do cp "$migrations/$file" "$output_dir/src/main/resources/db/migration/"; done
    # The order service uses JDBC and validates the request tree explicitly.
    sed '/io\.quarkus:quarkus-hibernate-orm-panache/d; /io\.quarkus:quarkus-hibernate-validator/d' \
      "$template_dir/build.gradle" > "$output_dir/build.gradle"
  fi
  printf "\napply from: 'gradle/ai.gradle'\n" >> "$output_dir/build.gradle"
  printf '!gradle/\n!gradle/ai.gradle\n' >> "$output_dir/.dockerignore"
  docker_content=""
  while IFS= read -r line || [[ -n "$line" ]]; do
    docker_content+="$line"$'\n'
    if [[ "$line" == "$docker_anchor" ]]; then
      docker_content+='COPY gradle/ai.gradle ./gradle/ai.gradle'$'\n'
    fi
  done < "$output_dir/Dockerfile"
  printf '%s' "$docker_content" > "$output_dir/Dockerfile"
fi
cp "$repo_root/gradlew" "$repo_root/gradlew.bat" "$repo_root/LICENSE" "$output_dir/"
mkdir -p "$output_dir/gradle/wrapper"
cp "$repo_root/gradle/wrapper/gradle-wrapper.jar" "$repo_root/gradle/wrapper/gradle-wrapper.properties" "$output_dir/gradle/wrapper/"
if [[ "$purpose" == api ]]; then
  mkdir -p "$output_dir/deploy/helm"
  cp -R "$shared_chart_dir" "$output_dir/deploy/helm/"
fi

while IFS= read -r -d '' dir; do
  target_dir=$(dirname "$dir")/$package_path
  mkdir -p "$(dirname "$target_dir")"
  mv "$dir" "$target_dir"
done < <(find "$output_dir" -depth -type d -name '__PACKAGE_PATH__' -print0)

while IFS= read -r -d '' file; do
  # Read through EOF including trailing newlines. A NUL marks binary assets.
  if IFS= read -r -d '' content < "$file"; then continue; fi
  original_content=$content
  content=${content//__SERVICE_NAME__/"$service_name"}
  content=${content//__GROUP_ID__/"$group_id"}
  content=${content//__ARTIFACT_ID__/"$artifact_id"}
  content=${content//__PACKAGE_NAME__/"$package_name"}
  content=${content//__APP_PORT__/"$app_port"}
  content=${content//__MANAGEMENT_PORT__/"$management_port"}
  if [[ "$content" != "$original_content" ]]; then printf '%s' "$content" > "$file"; fi
done < <(find "$output_dir" -type f -print0)

model_integration="none"
[[ "$purpose" != ai ]] || model_integration="ollama"
{
  cat <<EOF
# Starter origin

- Upstream repository: https://github.com/dtkmn/java-seedworks
- Source commit: $starter_commit
- Source version: $starter_version
- Working tree: $starter_worktree
- Generation contract: 2
- Framework: $framework
- Variant: $variant
- Purpose: $purpose
- MCP: off
- Model integration: $model_integration

This records the original generation baseline, not the current application version
or which later starter changes have been applied. Only a clean checkout with an
exact local release tag, or a plugin package built from one, records a release version.
A modified checkout includes
local changes that the recorded commit cannot reproduce; retain that source copy.
Plugin packages retain their build-time source information without Git metadata.
Git-backed plugin installations use their retained Git metadata when available.
Unknown values mean neither Git metadata nor a packaged source stamp was available.
A supplied installation commit identifies the source baseline but does not establish
a release version or the current state of cached files.

Runtime model names, endpoints and secrets are application settings, not generation options.
Older origin records without purpose mean API output with MCP off.

## Original generation options

Run from the matching starter checkout. Add --output-dir with a fresh directory
when comparing versions; keep the existing application separate.

EOF
  printf '\140\140\140bash\n./scripts/init-service.sh'
  printf ' \\\n  --%s %q' \
    variant "$variant" purpose "$purpose" service-name "$service_name" group-id "$group_id" \
    artifact-id "$artifact_id" package-name "$package_name" app-port "$app_port" management-port "$management_port"
  printf '\n\140\140\140\n\n'
  cat <<'EOF'
For manual updates, follow the [upgrade guide](https://github.com/dtkmn/java-seedworks/blob/main/docs/adoption/upgrading-generated-services.md).
Keep this origin record and append the target commit and selected changes after
each upgrade; replacing it with a new sample's record would lose the original baseline.
Preserve applied Flyway migration history; never replace a downstream schema with a fresh sample.
EOF
} > "$output_dir/STARTER.md"
trap - ERR
echo "Generated $variant ($purpose) starter at $output_dir"
echo ""
echo "Next steps:"
printf '  cd "%s"\n' "$output_dir"
if [[ "$purpose" == ai ]]; then
  echo "  Follow \"First run\" in README.md to create private credentials in .env and start the Order API."
  echo "  See AGENTS.md for agent conventions and data-isolation boundaries."
elif [[ "$framework" == quarkus ]]; then
  echo "  # Experimental Quarkus API. Start Docker for PostgreSQL Dev Services."
  echo "  ./gradlew quarkusDev"
  printf '  # In a second terminal\n  curl -fsS http://127.0.0.1:%s/api/v1/customers\n' "$app_port"
else
  echo '  [ -e .env ] || (umask 077; set -C; password=$(openssl rand -hex 32) && echo "POSTGRES_PASSWORD=$password" > .env)'
  echo "  ./gradlew bootRun"
  printf '  curl -fsS http://localhost:%s/api/v1/customers\n' "$app_port"
  echo "  See README.md for build/test options and AGENTS.md for agent conventions."
fi
