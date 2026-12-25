"""FastAPI application factory for the Chalkmate Autopilot agent gateway."""

import logging
import secrets
from collections.abc import AsyncIterable
from typing import Annotated

from fastapi import Depends, FastAPI, Header, HTTPException, status
from fastapi.sse import EventSourceResponse, ServerSentEvent
from jsonschema import ValidationError

from chalkmate_gateway.auth import (
    AuthError,
    DailyCostTracker,
    SlidingWindowRateLimiter,
    issue_beta_token,
    verify_beta_token,
)
from chalkmate_gateway.config import GatewaySettings, load_settings
from chalkmate_gateway.models import AgentRunRequest, BetaTokenRequest, BetaTokenResponse
from chalkmate_gateway.providers import LlmProvider, build_provider
from chalkmate_gateway.schema_validator import ToolCallSchemaValidator

logger = logging.getLogger("chalkmate_gateway")


def _extract_bearer_token(authorization: str | None) -> str:
    if not authorization or not authorization.startswith("Bearer "):
        raise HTTPException(
            status_code=status.HTTP_401_UNAUTHORIZED,
            detail="Missing bearer token.",
        )
    token = authorization.removeprefix("Bearer ").strip()
    if not token:
        raise HTTPException(
            status_code=status.HTTP_401_UNAUTHORIZED,
            detail="Empty bearer token.",
        )
    return token


def create_app(
    settings: GatewaySettings | None = None,
    provider: LlmProvider | None = None,
) -> FastAPI:
    """Builds the FastAPI gateway with injectable settings and provider for tests."""
    cfg = settings or load_settings()
    llm_provider = provider or build_provider(cfg)
    validator = ToolCallSchemaValidator(cfg.contract_schema_path)
    auth_limiter = SlidingWindowRateLimiter(cfg.rate_limit_per_minute)
    run_limiter = SlidingWindowRateLimiter(cfg.rate_limit_per_minute)
    cost_tracker = DailyCostTracker(cfg.daily_cost_cap_usd)

    app = FastAPI(title="Chalkmate Agent Gateway", version="0.1.0")

    def require_device_id(authorization: Annotated[str | None, Header()] = None) -> str:
        token = _extract_bearer_token(authorization)
        try:
            return verify_beta_token(token, cfg)
        except AuthError as exc:
            raise HTTPException(
                status_code=status.HTTP_401_UNAUTHORIZED,
                detail=str(exc),
            ) from exc

    @app.get("/healthz")
    async def healthz() -> dict[str, str]:
        return {"status": "ok", "provider": cfg.llm_provider, "schemaVersion": "1.0"}

    @app.post("/v1/auth/beta-token", response_model=BetaTokenResponse)
    async def mint_beta_token(request: BetaTokenRequest) -> BetaTokenResponse:
        if not auth_limiter.allow(request.deviceId):
            raise HTTPException(
                status_code=status.HTTP_429_TOO_MANY_REQUESTS,
                detail="Rate limit exceeded for token requests.",
            )
        token, ttl = issue_beta_token(request.deviceId, cfg)
        return BetaTokenResponse(token=token, expiresInSeconds=ttl)

    def authorize_and_check_run(
        request: AgentRunRequest,
        device_id: Annotated[str, Depends(require_device_id)],
    ) -> str:
        if not run_limiter.allow(device_id):
            raise HTTPException(
                status_code=status.HTTP_429_TOO_MANY_REQUESTS,
                detail="Rate limit exceeded. Try again in a moment.",
            )
        if not cost_tracker.has_budget(device_id):
            raise HTTPException(
                status_code=status.HTTP_429_TOO_MANY_REQUESTS,
                detail="Daily AI budget reached for this device.",
            )
        snapshot_bytes = len(request.snapshot.model_dump_json().encode("utf-8"))
        if snapshot_bytes > cfg.max_snapshot_bytes:
            raise HTTPException(
                status_code=status.HTTP_413_CONTENT_TOO_LARGE,
                detail="Board snapshot exceeds maximum allowed size.",
            )
        if (
            request.snapshot.boardId != request.boardId
            or request.snapshot.activePageId != request.activePageId
        ):
            raise HTTPException(
                status_code=status.HTTP_422_UNPROCESSABLE_CONTENT,
                detail="Snapshot IDs must match request boardId and activePageId.",
            )
        return device_id

    @app.post("/v1/agent/run", response_class=EventSourceResponse)
    async def run_agent(
        request: AgentRunRequest,
        device_id: Annotated[str, Depends(authorize_and_check_run)],
    ) -> AsyncIterable[ServerSentEvent]:
        run_id = f"run_{secrets.token_hex(8)}"
        yield ServerSentEvent(event="run_started", data={"runId": run_id})
        yield ServerSentEvent(event="status", data={"message": "Drafting lesson plan..."})
        try:
            result = await llm_provider.generate(request, run_id)
        except Exception:
            logger.exception("LLM provider failure during run %s", run_id)
            yield ServerSentEvent(
                event="error",
                data={"kind": "server_error", "message": "Unable to generate lesson draft."},
            )
            return

        cost_tracker.record(device_id, result.estimated_cost_usd)
        emitted = 0
        for raw_call in result.tool_calls[: request.maxToolCalls]:
            try:
                validator.validate(raw_call)
            except ValidationError as exc:
                logger.warning("Dropping invalid tool call in run %s: %s", run_id, exc.message)
                continue
            emitted += 1
            yield ServerSentEvent(event="tool_call", data=raw_call)

        if emitted == 0 and result.tool_calls:
            yield ServerSentEvent(
                event="error",
                data={"kind": "invalid_response", "message": "Model returned only invalid tool calls."},
            )
            return

        yield ServerSentEvent(
            event="completed",
            data={
                "runId": run_id,
                "summary": result.summary,
                "estimatedCostUsd": round(result.estimated_cost_usd, 6),
            },
        )

    return app
