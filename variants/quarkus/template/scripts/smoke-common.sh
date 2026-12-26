#!/usr/bin/env bash
# Shared by the development and Compose smoke tests.
cd "$(dirname "${BASH_SOURCE[0]}")/.."
export APP_HOST_PORT=${APP_HOST_PORT:-__APP_PORT__}
export MANAGEMENT_HOST_PORT=${MANAGEMENT_HOST_PORT:-__MANAGEMENT_PORT__}

for port in "$APP_HOST_PORT" "$MANAGEMENT_HOST_PORT"; do
  if [[ ! "$port" =~ ^[1-9][0-9]{0,4}$ ]] || (( port > 65535 )) ||
      [[ "$APP_HOST_PORT" == "$MANAGEMENT_HOST_PORT" ]] || (: >"/dev/tcp/127.0.0.1/$port") 2>/dev/null; then
    echo "Set APP_HOST_PORT and MANAGEMENT_HOST_PORT to distinct, available ports." >&2
    exit 1
  fi
done

smoke_dir=$(mktemp -d)
customers="http://127.0.0.1:$APP_HOST_PORT/api/v1/customers"
management="http://127.0.0.1:$MANAGEMENT_HOST_PORT/q"

request() {
  curl --noproxy '*' -fsS --max-time 5 "$@"
}

check_service() {
  local status id port
  for _ in {1..90}; do
    if [[ -n "${dev_pid:-}" ]] && ! kill -0 "$dev_pid" 2>/dev/null; then
      echo "Quarkus development server stopped before readiness." >&2
      return 1
    fi
    if request "$management/health/ready" > /dev/null 2>&1; then break; fi
    sleep 2
  done

  for check in ready live started; do
    request "$management/health/$check" | grep -E '"status"[[:space:]]*:[[:space:]]*"UP"' > /dev/null
  done
  request "$customers" | grep -E '"firstName"[[:space:]]*:[[:space:]]*"John"' > /dev/null
  status=$(request "$customers" -H 'Content-Type: application/json' \
    -d '{"firstName":"Quarkus","lastName":"Smoke"}' -o "$smoke_dir/customer" -w '%{http_code}')
  [[ "$status" == 201 ]] || { echo "Expected HTTP 201, got $status." >&2; return 1; }
  id=$(sed -nE 's/.*"id"[[:space:]]*:[[:space:]]*([0-9]+).*/\1/p' "$smoke_dir/customer")
  [[ "$id" =~ ^[0-9]+$ ]] || { echo "Missing customer ID." >&2; return 1; }
  request "$customers/$id" | grep -E '"firstName"[[:space:]]*:[[:space:]]*"Quarkus"' > /dev/null
  request "$management/metrics" -o "$smoke_dir/metrics"
  grep -q '^jvm_memory_used_bytes' "$smoke_dir/metrics"
  grep -q '^http_server_requests_seconds_count' "$smoke_dir/metrics"
  for port in "$1" "$2"; do
    [[ $(grep -c "^http_server_active_requests{.*server_port=\"$port\"" "$smoke_dir/metrics") == 1 ]] ||
      { echo "Expected one active request gauge for port $port." >&2; return 1; }
  done
  echo "Health, customer creation and retrieval, and metrics passed."
}
