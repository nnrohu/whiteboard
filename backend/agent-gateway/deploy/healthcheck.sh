#!/usr/bin/env bash
set -euo pipefail

GATEWAY_URL="${1:-https://3.6.120.164.sslip.io}"
LOCAL_HEALTH="$(curl -sf --max-time 5 http://127.0.0.1:8080/healthz)"
PUBLIC_HEALTH="$(curl -sf --max-time 10 "${GATEWAY_URL%/}/healthz")"
PROBE_CODE="$(curl -s -o /dev/null -w '%{http_code}' --max-time 10 "${GATEWAY_URL%/}/.env.production")"

echo "local=${LOCAL_HEALTH}"
echo "public=${PUBLIC_HEALTH}"
echo "scanner_probe_status=${PROBE_CODE}"
systemctl is-active chalkmate-gateway.service caddy.service
test "$PROBE_CODE" -eq 404
