#!/usr/bin/env bash
# Run both packaged applications against a dedicated local PostgreSQL database.
set -euo pipefail
cd "$(dirname "$0")/../.."
: "${POSTGRES_PORT:?Set POSTGRES_PORT for a disposable loopback database}"
: "${POSTGRES_DB:?Set POSTGRES_DB for the order fixtures}"
: "${POSTGRES_USER:?Set POSTGRES_USER}"
: "${POSTGRES_PASSWORD:?Set POSTGRES_PASSWORD}"
if ! [[ "$POSTGRES_PORT" =~ ^[0-9]+$ && "${OLLAMA_PORT:-11434}" =~ ^[0-9]+$ ]]; then
  echo 'Use numeric loopback ports' >&2
  exit 1
fi
export POSTGRES_HOST=127.0.0.1
export OLLAMA_MODEL=qwen3.5:4b OLLAMA_BASE_URL="http://127.0.0.1:${OLLAMA_PORT:-11434}"
curl -fsS --max-time 5 "$OLLAMA_BASE_URL/api/tags" | python3 -c '
import json, os, sys
name = os.environ["OLLAMA_MODEL"]
model = next((m for m in json.load(sys.stdin)["models"] if m["name"] == name), None)
if not model:
    sys.exit("Install " + name + " in local Ollama first")
print(name, model["digest"])'

mkdir -p generated
work=$(mktemp -d "${TMPDIR:-/tmp}/seedworks-orders.XXXXXXXX")
cleanup() {
  if [[ -n "${spring_pid:-}" ]]; then kill "$spring_pid" 2>/dev/null || true; fi
  if [[ -n "${quarkus_pid:-}" ]]; then kill "$quarkus_pid" 2>/dev/null || true; fi
  wait || true
  rm -rf -- "$work"
}
trap cleanup EXIT
trap 'exit 1' INT TERM

./scripts/init-service.sh --purpose ai --service-name spring-compare --group-id tech.seedworks \
  --artifact-id spring-compare --package-name tech.seedworks.orders --output-dir "$work/spring"
./scripts/init-service.sh --variant quarkus --purpose ai --service-name quarkus-compare --group-id tech.seedworks \
  --artifact-id quarkus-compare --package-name tech.seedworks.orders --output-dir "$work/quarkus" \
  --app-port 9080 --management-port 9081
./gradlew -p "$work/spring" bootJar
./gradlew -p "$work/quarkus" quarkusBuild

PILOT_CALLER_A_TOKEN=$(openssl rand -hex 32)
PILOT_CALLER_B_TOKEN=$(openssl rand -hex 32)
export PILOT_CALLER_A_TOKEN PILOT_CALLER_B_TOKEN
export QUARKUS_DATASOURCE_JDBC_URL="jdbc:postgresql://127.0.0.1:$POSTGRES_PORT/$POSTGRES_DB"
export QUARKUS_DATASOURCE_USERNAME="$POSTGRES_USER" QUARKUS_DATASOURCE_PASSWORD="$POSTGRES_PASSWORD"

ready() {
  for ((i=0; i<120; i++)); do
    kill -0 "$1" 2>/dev/null || break
    if printf 'header = "Authorization: Bearer %s"\n' "$PILOT_CALLER_A_TOKEN" |
      curl --config - --max-time 2 -fs "http://127.0.0.1:$2/api/v1/orders/1001" >/dev/null; then
      return
    fi
    sleep 0.5
  done
  echo "Service on port $2 failed to start" >&2
  exit 1
}

SERVER_ADDRESS=127.0.0.1 SERVER_PORT=8080 MANAGEMENT_SERVER_PORT=8081 SPRING_DOCKER_COMPOSE_ENABLED=false SPRING_PROFILES_ACTIVE=ai \
  java -Xms128m -Xmx512m -jar "$work/spring/build/libs/app.jar" &
spring_pid=$!
ready "$spring_pid" 8080
PILOT_AI_ENABLED=true QUARKUS_HTTP_HOST=127.0.0.1 QUARKUS_MANAGEMENT_HOST=127.0.0.1 \
  java -Xms128m -Xmx512m -jar "$work/quarkus/build/quarkus-app/quarkus-run.jar" &
quarkus_pid=$!
ready "$quarkus_pid" 9080

result=$(mktemp -d generated/quarkus-ai.XXXXXXXX)/results.json
echo "Writing paired results to $result"
python3 examples/quarkus-ai/compare.py --output "$result" --rounds "${ROUNDS:-4}"
