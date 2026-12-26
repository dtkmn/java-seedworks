#!/usr/bin/env bash
set -euo pipefail

cd "$(dirname "$0")/.."

# Read only numeric ports from .env and keep explicit environment overrides.
if [[ -f .env ]]; then
  while IFS= read -r port; do
    export "$port"
  done < <(awk -F= '/^(APP_HOST_PORT|MANAGEMENT_HOST_PORT|POSTGRES_EXPORT_PORT)=[0-9]+$/ && ENVIRON[$1] == ""' .env)
fi
project="smoke-$(openssl rand -hex 8)"
POSTGRES_PASSWORD=$(openssl rand -hex 32)
export POSTGRES_PASSWORD
APP_HOST_PORT=${APP_HOST_PORT:-__APP_PORT__}
MANAGEMENT_HOST_PORT=${MANAGEMENT_HOST_PORT:-__MANAGEMENT_PORT__}
health_file=$(mktemp)
customers_file=$(mktemp)
boot_log=$(mktemp)
boot_pid=""

cleanup() {
  if [[ -n "$boot_pid" ]] && kill -0 "$boot_pid" 2>/dev/null; then
    kill "$boot_pid" >/dev/null 2>&1 || true
    wait "$boot_pid" >/dev/null 2>&1 || true
  fi
  rm -f "$health_file" "$customers_file" "$boot_log"
  docker compose -p "$project" --env-file /dev/null -f compose.yaml down --volumes
}
trap cleanup EXIT

# Only the EXIT trap tears down this run's database.
COMPOSE_PROJECT_NAME="$project" SPRING_DOCKER_COMPOSE_ARGUMENTS=--env-file=/dev/null \
SPRING_DOCKER_COMPOSE_LIFECYCLE_MANAGEMENT=start-only \
SERVER_PORT="$APP_HOST_PORT" MANAGEMENT_SERVER_PORT="$MANAGEMENT_HOST_PORT" ./gradlew bootRun --no-daemon >"$boot_log" 2>&1 &
boot_pid=$!

for _ in {1..30}; do
  if curl -fsS "http://127.0.0.1:${MANAGEMENT_HOST_PORT}/actuator/health" >"$health_file"; then
    if grep -q '"status":"UP"' "$health_file"; then
      break
    fi
  fi

  if ! kill -0 "$boot_pid" 2>/dev/null; then
    cat "$boot_log"
    exit 1
  fi

  sleep 2
done

curl -fsS "http://127.0.0.1:${MANAGEMENT_HOST_PORT}/actuator/health" >"$health_file"
grep -q '"status":"UP"' "$health_file"

curl -fsS "http://127.0.0.1:${APP_HOST_PORT}/api/v1/customers" >"$customers_file"
grep -q '"firstName":"John"' "$customers_file"
