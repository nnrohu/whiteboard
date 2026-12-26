"""Environment-driven configuration for the Chalkmate agent gateway."""

from __future__ import annotations

import os
import secrets
from pathlib import Path
from typing import Literal

from pydantic import BaseModel, Field


def _default_schema_path() -> Path:
    # Works both from repo checkout (`backend/agent-gateway/src/chalkmate_gateway/config.py`)
    # and inside Docker via CONTRACT_SCHEMA_PATH.
    env_override = os.environ.get("CONTRACT_SCHEMA_PATH")
    if env_override:
        return Path(env_override)
    return Path(__file__).resolve().parents[4] / "contracts" / "agent-tools.schema.json"


class GatewaySettings(BaseModel):
    """Runtime settings parsed from environment variables."""

    app_env: Literal["dev", "prod"] = "dev"
    llm_provider: Literal["mock", "gemini"] = "mock"
    gemini_api_key: str = ""
    gemini_model: str = "gemini-2.5-flash"
    jwt_secret: str = Field(default_factory=lambda: secrets.token_urlsafe(32))
    jwt_ttl_seconds: int = Field(default=900, ge=60, le=86_400)
    daily_cost_cap_usd: float = Field(default=1.00, gt=0.0, le=100.0)
    rate_limit_per_minute: int = Field(default=20, ge=1, le=600)
    max_prompt_chars: int = Field(default=2_000, ge=100, le=4_000)
    max_snapshot_bytes: int = Field(default=65_536, ge=1_024, le=262_144)
    request_timeout_seconds: float = Field(default=45.0, gt=0.0, le=300.0)
    state_db_path: str = ":memory:"
    contract_schema_path: Path = Field(default_factory=_default_schema_path)


def load_settings() -> GatewaySettings:
    """Loads settings from process environment, failing closed in production."""
    app_env_raw = os.environ.get("APP_ENV", "dev").strip().lower()
    if app_env_raw not in {"dev", "prod"}:
        raise ValueError(f"Invalid APP_ENV: {app_env_raw}")
    app_env: Literal["dev", "prod"] = "prod" if app_env_raw == "prod" else "dev"

    provider_raw = os.environ.get("LLM_PROVIDER", "mock").strip().lower()
    if provider_raw not in {"mock", "gemini"}:
        raise ValueError(f"Invalid LLM_PROVIDER: {provider_raw}")
    llm_provider: Literal["mock", "gemini"] = "gemini" if provider_raw == "gemini" else "mock"

    jwt_secret_env = os.environ.get("JWT_SECRET", "").strip()
    if app_env == "prod" and len(jwt_secret_env) < 32:
        raise ValueError("JWT_SECRET must be set to at least 32 characters when APP_ENV=prod")

    gemini_key = os.environ.get("GEMINI_API_KEY", "").strip()
    if llm_provider == "gemini" and not gemini_key:
        raise ValueError("GEMINI_API_KEY must be set when LLM_PROVIDER=gemini")

    return GatewaySettings(
        app_env=app_env,
        llm_provider=llm_provider,
        gemini_api_key=gemini_key,
        gemini_model=os.environ.get("GEMINI_MODEL", "gemini-2.5-flash").strip() or "gemini-2.5-flash",
        jwt_secret=jwt_secret_env or secrets.token_urlsafe(32),
        jwt_ttl_seconds=int(os.environ.get("JWT_TTL_SECONDS", "900")),
        daily_cost_cap_usd=float(os.environ.get("DAILY_COST_CAP_USD", "1.00")),
        rate_limit_per_minute=int(os.environ.get("RATE_LIMIT_PER_MINUTE", "20")),
        max_prompt_chars=int(os.environ.get("MAX_PROMPT_CHARS", "2000")),
        max_snapshot_bytes=int(os.environ.get("MAX_SNAPSHOT_BYTES", "65536")),
        request_timeout_seconds=float(os.environ.get("GEMINI_REQUEST_TIMEOUT_SECONDS", "45")),
        state_db_path=os.environ.get("GATEWAY_STATE_DB", ":memory:").strip() or ":memory:",
        contract_schema_path=_default_schema_path(),
    )
