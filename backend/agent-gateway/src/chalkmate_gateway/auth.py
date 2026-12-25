"""Short-lived HS256 beta JWT auth, per-device rate limiting, and daily USD cost caps."""

from __future__ import annotations

import sqlite3
import threading
import time
from collections import defaultdict, deque
from collections.abc import Callable
from datetime import UTC, datetime
from pathlib import Path
from typing import Protocol

import jwt

from chalkmate_gateway.config import GatewaySettings


class AuthError(Exception):
    """Raised when a bearer token is missing, malformed, or expired."""


class RateLimiter(Protocol):
    """Per-key sliding-window rate limiter contract."""

    def allow(self, key: str) -> bool: ...


class CostTracker(Protocol):
    """Per-(device_id, UTC day) spend ledger contract."""

    def remaining(self, device_id: str) -> float: ...
    def has_budget(self, device_id: str) -> bool: ...
    def record(self, device_id: str, amount_usd: float) -> float: ...


def issue_beta_token(
    device_id: str,
    settings: GatewaySettings,
    now_fn: Callable[[], float] = time.time,
) -> tuple[str, int]:
    """Issues a signed HS256 beta JWT scoped to an anonymous device ID."""
    now = int(now_fn())
    ttl = settings.jwt_ttl_seconds
    payload = {
        "sub": device_id,
        "iat": now,
        "exp": now + ttl,
        "scope": "agent:run",
    }
    token = jwt.encode(payload, settings.jwt_secret, algorithm="HS256")
    return token, ttl


def verify_beta_token(token: str, settings: GatewaySettings) -> str:
    """Verifies signature, expiry, and required claims; returns the anonymous device ID."""
    try:
        payload = jwt.decode(
            token,
            settings.jwt_secret,
            algorithms=["HS256"],
            options={"require": ["sub", "iat", "exp"]},
        )
    except jwt.PyJWTError as exc:
        raise AuthError("Invalid or expired beta token.") from exc

    sub = payload.get("sub")
    if not isinstance(sub, str) or not sub.startswith("dev_"):
        raise AuthError("Token subject is missing or malformed.")
    return sub


class SlidingWindowRateLimiter:
    """Thread-safe in-memory per-key sliding 60-second request limiter."""

    def __init__(
        self,
        max_requests_per_minute: int,
        clock_fn: Callable[[], float] = time.monotonic,
    ) -> None:
        self._limit = max_requests_per_minute
        self._clock = clock_fn
        self._hits: dict[str, deque[float]] = defaultdict(deque)
        self._lock = threading.Lock()

    def allow(self, key: str) -> bool:
        now = self._clock()
        cutoff = now - 60.0
        with self._lock:
            bucket = self._hits[key]
            while bucket and bucket[0] <= cutoff:
                bucket.popleft()
            if len(bucket) >= self._limit:
                return False
            bucket.append(now)
            return True


class DailyCostTracker:
    """Thread-safe in-memory per-(device_id, UTC day) spend ledger enforcing DAILY_COST_CAP_USD."""

    def __init__(
        self,
        daily_cap_usd: float,
        utc_date_fn: Callable[[], str] | None = None,
    ) -> None:
        self._cap = daily_cap_usd
        self._utc_date = utc_date_fn or (lambda: datetime.now(UTC).date().isoformat())
        self._spend: dict[tuple[str, str], float] = defaultdict(float)
        self._lock = threading.Lock()

    def remaining(self, device_id: str) -> float:
        key = (device_id, self._utc_date())
        with self._lock:
            return max(0.0, self._cap - self._spend[key])

    def has_budget(self, device_id: str) -> bool:
        return self.remaining(device_id) > 0.0

    def record(self, device_id: str, amount_usd: float) -> float:
        if amount_usd < 0.0:
            raise ValueError("Cost delta must be non-negative")
        key = (device_id, self._utc_date())
        with self._lock:
            self._spend[key] += amount_usd
            return self._spend[key]


class GatewayStateDb:
    """Thread-safe SQLite store backing persistent rate limits and daily cost caps."""

    def __init__(self, db_path: str) -> None:
        if db_path != ":memory:":
            Path(db_path).parent.mkdir(parents=True, exist_ok=True)
        self._conn = sqlite3.connect(db_path, check_same_thread=False)
        self._lock = threading.Lock()
        with self._lock:
            if db_path != ":memory:":
                self._conn.execute("PRAGMA journal_mode=WAL")
            self._conn.execute(
                """
                CREATE TABLE IF NOT EXISTS rate_hits (
                    scope TEXT NOT NULL,
                    device_key TEXT NOT NULL,
                    ts REAL NOT NULL
                )
                """
            )
            self._conn.execute(
                "CREATE INDEX IF NOT EXISTS idx_rate_hits_lookup ON rate_hits (scope, device_key, ts)"
            )
            self._conn.execute(
                """
                CREATE TABLE IF NOT EXISTS daily_spend (
                    device_id TEXT NOT NULL,
                    utc_date TEXT NOT NULL,
                    spend_usd REAL NOT NULL,
                    PRIMARY KEY (device_id, utc_date)
                )
                """
            )
            self._conn.commit()

    def conn(self) -> sqlite3.Connection:
        return self._conn

    def lock(self) -> threading.Lock:
        return self._lock

    def close(self) -> None:
        with self._lock:
            self._conn.close()


class SqliteRateLimiter:
    """Persistent per-(scope, key) sliding 60-second request limiter backed by SQLite."""

    def __init__(
        self,
        state_db: GatewayStateDb,
        scope: str,
        max_requests_per_minute: int,
        clock_fn: Callable[[], float] = time.time,
    ) -> None:
        self._db = state_db
        self._scope = scope
        self._limit = max_requests_per_minute
        self._clock = clock_fn

    def allow(self, key: str) -> bool:
        now = self._clock()
        cutoff = now - 60.0
        with self._db.lock():
            conn = self._db.conn()
            conn.execute(
                "DELETE FROM rate_hits WHERE scope = ? AND device_key = ? AND ts <= ?",
                (self._scope, key, cutoff),
            )
            row = conn.execute(
                "SELECT COUNT(*) FROM rate_hits WHERE scope = ? AND device_key = ?",
                (self._scope, key),
            ).fetchone()
            count = int(row[0]) if row is not None else 0
            if count >= self._limit:
                conn.commit()
                return False
            conn.execute(
                "INSERT INTO rate_hits (scope, device_key, ts) VALUES (?, ?, ?)",
                (self._scope, key, now),
            )
            conn.commit()
            return True


class SqliteDailyCostTracker:
    """Persistent per-(device_id, UTC day) USD spend ledger backed by SQLite."""

    def __init__(
        self,
        state_db: GatewayStateDb,
        daily_cap_usd: float,
        utc_date_fn: Callable[[], str] | None = None,
    ) -> None:
        self._db = state_db
        self._cap = daily_cap_usd
        self._utc_date = utc_date_fn or (lambda: datetime.now(UTC).date().isoformat())

    def remaining(self, device_id: str) -> float:
        utc_date = self._utc_date()
        with self._db.lock():
            row = self._db.conn().execute(
                "SELECT spend_usd FROM daily_spend WHERE device_id = ? AND utc_date = ?",
                (device_id, utc_date),
            ).fetchone()
            spent = float(row[0]) if row is not None else 0.0
            return max(0.0, self._cap - spent)

    def has_budget(self, device_id: str) -> bool:
        return self.remaining(device_id) > 0.0

    def record(self, device_id: str, amount_usd: float) -> float:
        if amount_usd < 0.0:
            raise ValueError("Cost delta must be non-negative")
        utc_date = self._utc_date()
        with self._db.lock():
            conn = self._db.conn()
            conn.execute(
                """
                INSERT INTO daily_spend (device_id, utc_date, spend_usd)
                VALUES (?, ?, ?)
                ON CONFLICT(device_id, utc_date)
                DO UPDATE SET spend_usd = spend_usd + excluded.spend_usd
                """,
                (device_id, utc_date, amount_usd),
            )
            row = conn.execute(
                "SELECT spend_usd FROM daily_spend WHERE device_id = ? AND utc_date = ?",
                (device_id, utc_date),
            ).fetchone()
            conn.commit()
            return float(row[0]) if row is not None else amount_usd
