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

# Both entry points isolate their database and ignore the developer's .env file.
PILOT_CALLER_A_TOKEN=$(openssl rand -hex 32)
PILOT_CALLER_B_TOKEN=$(openssl rand -hex 32)
export PILOT_CALLER_A_TOKEN PILOT_CALLER_B_TOKEN PILOT_AI_ENABLED=false
smoke_dir=$(mktemp -d)
api="http://127.0.0.1:$APP_HOST_PORT/api"
management="http://127.0.0.1:$MANAGEMENT_HOST_PORT/q"

request() {
  curl --noproxy '*' -sS --max-time 5 "$@"
}

expect_status() {
  local expected=$1 token=$2 actual
  shift 2
  # Pass the credential through stdin so it stays out of curl's process arguments.
  actual=$(
    if [[ -n "$token" ]]; then printf 'header = "Authorization: Bearer %s"\n' "$token"; fi |
      request --config - -o "$smoke_dir/body" -w '%{http_code}' "$@"
  )
  [[ "$actual" == "$expected" ]] || { echo "Expected HTTP $expected, got $actual." >&2; return 1; }
}

check_service() {
  local check port
  for _ in {1..90}; do
    if [[ -n "${dev_pid:-}" ]] && ! kill -0 "$dev_pid" 2>/dev/null; then
      echo "Quarkus development server stopped before readiness." >&2
      return 1
    fi
    if request -f "$management/health/ready" > /dev/null 2>&1; then break; fi
    sleep 2
  done

  for check in ready live started; do
    request -f "$management/health/$check" | grep -E '"status"[[:space:]]*:[[:space:]]*"UP"' > /dev/null
  done
  expect_status 401 '' "$api/v1/orders/1001"
  expect_status 200 "$PILOT_CALLER_A_TOKEN" "$api/v1/orders/1001"
  grep -Eq '"status"[[:space:]]*:[[:space:]]*"DELIVERED"' "$smoke_dir/body"
  expect_status 404 "$PILOT_CALLER_A_TOKEN" "$api/v1/orders/2001"
  grep -q 'Order not accessible' "$smoke_dir/body"
  expect_status 200 "$PILOT_CALLER_B_TOKEN" "$api/v1/orders/2001"
  grep -Eq '"id"[[:space:]]*:[[:space:]]*2001' "$smoke_dir/body"

  # A missing ID would clarify without inference if AI were accidentally enabled.
  expect_status 503 "$PILOT_CALLER_A_TOKEN" "$api/ai/order-support" \
    -H 'Content-Type: application/json' -d '{"question":"What is the status?"}'
  grep -q 'Assistant unavailable' "$smoke_dir/body"
  request -f "$management/metrics" -o "$smoke_dir/metrics"
  grep -q '^jvm_memory_used_bytes' "$smoke_dir/metrics"
  grep -q '^http_server_requests_seconds_count' "$smoke_dir/metrics"
  for port in "$1" "$2"; do
    [[ $(grep -c "^http_server_active_requests{.*server_port=\"$port\"" "$smoke_dir/metrics") == 1 ]] ||
      { echo "Expected one active request gauge for port $port." >&2; return 1; }
  done
  echo "Health, order access, caller isolation, disabled AI and metrics passed."
}
