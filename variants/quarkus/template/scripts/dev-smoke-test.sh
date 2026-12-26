#!/usr/bin/env bash
set -Eeuo pipefail
source "$(dirname "$0")/smoke-common.sh"

cleanup() {
  if [[ -n "${dev_pid:-}" ]]; then
    kill -TERM -- "-$dev_pid" 2>/dev/null || true
    wait "$dev_pid" 2>/dev/null || true
  fi
  rm -rf "$smoke_dir"
}
trap cleanup EXIT

# Quarkus automatically reads .env. Run a clean project copy against Dev Services.
cp -R gradle gradlew build.gradle gradle.properties settings.gradle src "$smoke_dir/"
# Bash job control gives the wrapper and its children a dedicated process group.
set -m
(
  cd "$smoke_dir"
  for key in "${!QUARKUS_@}"; do unset "$key"; done
  export QUARKUS_HTTP_PORT="$APP_HOST_PORT" QUARKUS_MANAGEMENT_PORT="$MANAGEMENT_HOST_PORT"
  exec ./gradlew --no-daemon quarkusDev -Ddebug=false -Dquarkus.console.enabled=false -Dquarkus.analytics.disabled=true
) > "$smoke_dir/dev.log" 2>&1 < /dev/null &
dev_pid=$!
set +m
trap 'tail -100 "$smoke_dir/dev.log" >&2' ERR
check_service "$APP_HOST_PORT" "$MANAGEMENT_HOST_PORT"
