#!/usr/bin/env bash
set -euo pipefail
source "$(dirname "$0")/smoke-common.sh"

# Use an independent Compose project, password and volume on each run.
project="smoke-$(openssl rand -hex 8)"
POSTGRES_PASSWORD=$(openssl rand -hex 24)
export POSTGRES_PASSWORD
: > "$smoke_dir/empty.env"
compose=(docker compose -p "$project" -f docker-compose.yml --env-file "$smoke_dir/empty.env")
cleanup() {
  "${compose[@]}" down --volumes --rmi local
  rm -rf "$smoke_dir"
}
trap cleanup EXIT

"${compose[@]}" config --quiet
"${compose[@]}" up -d --build
# Micrometer labels the listening ports inside the container.
check_service __APP_PORT__ __MANAGEMENT_PORT__
