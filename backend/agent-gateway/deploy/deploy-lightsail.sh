#!/usr/bin/env bash
set -euo pipefail

# Repeatable code-only redeploy to the Lightsail host (never modifies gateway.env or unrelated services).
HOST="${DEPLOY_HOST:-ubuntu@3.6.120.164}"
SSH_KEY="${DEPLOY_SSH_KEY:-$HOME/.ssh/sarkariai-worker-key.pem}"
REPO_ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/../../.." && pwd)"
TARBALL="$(mktemp /tmp/chalkmate-gateway-src.XXXXXX.tgz)"
trap 'rm -f "$TARBALL"' EXIT

tar -C "$REPO_ROOT" \
  --exclude='*.env' \
  --exclude='.env' \
  --exclude='.venv' \
  --exclude='__pycache__' \
  --exclude='.pytest_cache' \
  --exclude='.mypy_cache' \
  --exclude='.ruff_cache' \
  --exclude='tests' \
  -czf "$TARBALL" \
  contracts/agent-tools.schema.json \
  backend/tools \
  backend/agent-gateway

scp -i "$SSH_KEY" -o BatchMode=yes "$TARBALL" "${HOST}:/tmp/chalkmate-gateway-src.tgz"

ssh -i "$SSH_KEY" -o BatchMode=yes "$HOST" 'set -euo pipefail
sudo rm -rf /opt/chalkmate-gateway/contracts /opt/chalkmate-gateway/backend
sudo tar -xzf /tmp/chalkmate-gateway-src.tgz -C /opt/chalkmate-gateway
rm -f /tmp/chalkmate-gateway-src.tgz
cd /opt/chalkmate-gateway/backend/agent-gateway
sudo /usr/local/bin/uv sync --frozen --no-dev --no-editable
sudo chown -R chalkmate:chalkmate /opt/chalkmate-gateway
sudo install -m 644 /opt/chalkmate-gateway/backend/agent-gateway/deploy/chalkmate-gateway.service /etc/systemd/system/chalkmate-gateway.service
sudo install -m 644 /opt/chalkmate-gateway/backend/agent-gateway/deploy/Caddyfile.lightsail /etc/caddy/Caddyfile
sudo caddy validate --config /etc/caddy/Caddyfile
sudo systemctl daemon-reload
sudo systemctl restart chalkmate-gateway.service
sudo systemctl reload caddy.service
for attempt in $(seq 1 15); do
  if body="$(curl -sf --max-time 2 http://127.0.0.1:8080/healthz)"; then
    echo "${body}"
    exit 0
  fi
  sleep 1
done
echo "ERROR: chalkmate-gateway did not become healthy within 15s" >&2
sudo systemctl status --no-pager chalkmate-gateway.service >&2 || true
exit 1
'
