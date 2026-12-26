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
APP_HOST_PORT=${APP_HOST_PORT:-8080}
MANAGEMENT_HOST_PORT=${MANAGEMENT_HOST_PORT:-8081}
health_file=$(mktemp)
customers_file=$(mktemp)

compose=(docker compose -p "$project" --env-file /dev/null -f docker-compose.yml)
cleanup() {
  rm -f "$health_file" "$customers_file"
  "${compose[@]}" down --volumes --rmi local
}
trap cleanup EXIT

"${compose[@]}" up -d --build

for _ in {1..30}; do
  if curl -fsS "http://127.0.0.1:${MANAGEMENT_HOST_PORT}/actuator/health" >"$health_file"; then
    if grep -q '"status":"UP"' "$health_file"; then
      break
    fi
  fi
  sleep 2
done

curl -fsS "http://127.0.0.1:${MANAGEMENT_HOST_PORT}/actuator/health" >"$health_file"
grep -q '"status":"UP"' "$health_file"

curl -fsS "http://127.0.0.1:${APP_HOST_PORT}/api/v1/customers" >"$customers_file"
grep -q '"firstName":"John"' "$customers_file"
