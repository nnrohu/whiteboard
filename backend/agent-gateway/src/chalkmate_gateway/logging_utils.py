"""Structured JSON logging helpers that never emit prompts, snapshots, tokens, or keys."""

from __future__ import annotations

import hashlib
import json
import logging
from datetime import UTC, datetime
from typing import Any


def hash_device_id(device_id: str) -> str:
    """Returns a short non-reversible SHA-256 fingerprint for log correlation."""
    return hashlib.sha256(device_id.encode("utf-8")).hexdigest()[:12]


def log_event(logger: logging.Logger, level: int, event: str, **fields: Any) -> None:
    """Emits a single-line JSON log record."""
    payload: dict[str, Any] = {
        "ts": datetime.now(UTC).isoformat(),
        "event": event,
        **fields,
    }
    logger.log(level, json.dumps(payload, separators=(",", ":"), sort_keys=True))
