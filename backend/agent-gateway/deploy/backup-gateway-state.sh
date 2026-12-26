#!/usr/bin/env bash
set -euo pipefail

DB_PATH="${GATEWAY_STATE_DB:-/var/lib/chalkmate-gateway/gateway_state.db}"
BACKUP_DIR="${BACKUP_DIR:-/var/backups/chalkmate-gateway}"
KEEP_DAYS="${KEEP_DAYS:-14}"

mkdir -p "$BACKUP_DIR"
chmod 700 "$BACKUP_DIR"

if [[ ! -f "$DB_PATH" ]]; then
  echo "No SQLite DB at $DB_PATH yet; skipping backup."
  exit 0
fi

STAMP="$(date -u +%Y%m%dT%H%M%SZ)"
OUT="${BACKUP_DIR}/gateway_state-${STAMP}.db"

python3 - "$DB_PATH" "$OUT" <<'PY'
import sqlite3
import sys
from pathlib import Path

src_path, dst_path = sys.argv[1], sys.argv[2]
src = sqlite3.connect(f"file:{src_path}?mode=ro", uri=True)
dst = sqlite3.connect(dst_path)
try:
    src.backup(dst)
finally:
    dst.close()
    src.close()
Path(dst_path).chmod(0o600)
PY

find "$BACKUP_DIR" -name 'gateway_state-*.db' -type f -mtime +"$KEEP_DAYS" -delete
echo "Backup saved: $OUT"
