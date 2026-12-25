"""Short-lived HS256 beta JWT auth, per-device rate limiting, and daily USD cost caps."""

from __future__ import annotations

import threading
import time
from collections import defaultdict, deque
from collections.abc import Callable
from datetime import UTC, datetime

import jwt

from chalkmate_gateway.config import GatewaySettings


class AuthError(Exception):
    """Raised when a bearer token is missing, malformed, or expired."""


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
    """Thread-safe per-key sliding 60-second request limiter."""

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
    """Thread-safe per-(device_id, UTC day) spend ledger enforcing DAILY_COST_CAP_USD."""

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
