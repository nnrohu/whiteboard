"""FastAPI application factory for the Chalkmate Autopilot agent gateway."""

import asyncio
import logging
import secrets
import time
from collections.abc import AsyncIterable
from typing import Annotated

from chalkmate_tools import MathSolveError, solve_math
from fastapi import Depends, FastAPI, Header, HTTPException, status
from fastapi.sse import EventSourceResponse, ServerSentEvent
from jsonschema import ValidationError

from chalkmate_gateway.auth import (
    AuthError,
    GatewayStateDb,
    SqliteDailyCostTracker,
    SqliteRateLimiter,
    issue_beta_token,
    verify_beta_token,
)
from chalkmate_gateway.config import GatewaySettings, load_settings
from chalkmate_gateway.logging_utils import hash_device_id, log_event
from chalkmate_gateway.models import (
    AgentRunRequest,
    BetaTokenRequest,
    BetaTokenResponse,
    MathSolveRequest,
    MathSolveResponse,
)
from chalkmate_gateway.providers import LlmProvider, build_provider
from chalkmate_gateway.schema_validator import ToolCallSchemaValidator, validate_page_ref_order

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
    state_db = GatewayStateDb(cfg.state_db_path)
    auth_limiter = SqliteRateLimiter(state_db, "auth", cfg.rate_limit_per_minute)
    run_limiter = SqliteRateLimiter(state_db, "run", cfg.rate_limit_per_minute)
    math_limiter = SqliteRateLimiter(state_db, "math", cfg.rate_limit_per_minute)
    cost_tracker = SqliteDailyCostTracker(state_db, cfg.daily_cost_cap_usd)

    app = FastAPI(title="Chalkmate Agent Gateway", version="0.3.0")
    app.state.gateway_state_db = state_db

    def require_device_id(authorization: Annotated[str | None, Header()] = None) -> str:
        token = _extract_bearer_token(authorization)
        try:
            return verify_beta_token(token, cfg)
        except AuthError as exc:
            log_event(
                logger,
                logging.WARNING,
                "beta_token_rejected",
                status=status.HTTP_401_UNAUTHORIZED,
            )
            raise HTTPException(
                status_code=status.HTTP_401_UNAUTHORIZED,
                detail=str(exc),
            ) from exc

    @app.get("/healthz")
    async def healthz() -> dict[str, str]:
        return {"status": "ok", "provider": cfg.llm_provider, "schemaVersion": "1.1"}

    @app.post("/v1/auth/beta-token", response_model=BetaTokenResponse)
    async def mint_beta_token(request: BetaTokenRequest) -> BetaTokenResponse:
        device_hash = hash_device_id(request.deviceId)
        if not auth_limiter.allow(request.deviceId):
            log_event(
                logger,
                logging.WARNING,
                "beta_token_rate_limited",
                device_id_hash=device_hash,
                status=status.HTTP_429_TOO_MANY_REQUESTS,
            )
            raise HTTPException(
                status_code=status.HTTP_429_TOO_MANY_REQUESTS,
                detail="Rate limit exceeded for token requests.",
            )
        token, ttl = issue_beta_token(request.deviceId, cfg)
        log_event(
            logger,
            logging.INFO,
            "beta_token_issued",
            device_id_hash=device_hash,
            ttl_seconds=ttl,
        )
        return BetaTokenResponse(token=token, expiresInSeconds=ttl)

    @app.post("/v1/tools/math/solve", response_model=MathSolveResponse)
    async def solve_math_endpoint(
        request: MathSolveRequest,
        device_id: Annotated[str, Depends(require_device_id)],
    ) -> MathSolveResponse:
        device_hash = hash_device_id(device_id)
        started_at = time.monotonic()
        if not math_limiter.allow(device_id):
            log_event(
                logger,
                logging.WARNING,
                "math_solve_rejected",
                device_id_hash=device_hash,
                reason="rate_limit",
                status=status.HTTP_429_TOO_MANY_REQUESTS,
            )
            raise HTTPException(
                status_code=status.HTTP_429_TOO_MANY_REQUESTS,
                detail="Rate limit exceeded. Try again in a moment.",
            )
        try:
            solved = await asyncio.wait_for(
                asyncio.to_thread(solve_math, request.expression, request.operation, request.variable),
                timeout=5.0,
            )
        except MathSolveError as exc:
            log_event(
                logger,
                logging.WARNING,
                "math_solve_rejected",
                device_id_hash=device_hash,
                operation=request.operation,
                expression_len=len(request.expression),
                reason="invalid_expression",
                status=status.HTTP_422_UNPROCESSABLE_CONTENT,
            )
            raise HTTPException(
                status_code=status.HTTP_422_UNPROCESSABLE_CONTENT,
                detail=str(exc),
            ) from exc
        except TimeoutError as exc:
            log_event(
                logger,
                logging.WARNING,
                "math_solve_failed",
                device_id_hash=device_hash,
                operation=request.operation,
                expression_len=len(request.expression),
                reason="timeout",
                status=status.HTTP_504_GATEWAY_TIMEOUT,
            )
            raise HTTPException(
                status_code=status.HTTP_504_GATEWAY_TIMEOUT,
                detail="Math solver timed out. Simplify the expression and retry.",
            ) from exc
        duration_ms = round((time.monotonic() - started_at) * 1000.0, 2)
        log_event(
            logger,
            logging.INFO,
            "math_solve_completed",
            device_id_hash=device_hash,
            operation=solved.operation,
            expression_len=len(request.expression),
            duration_ms=duration_ms,
        )
        return MathSolveResponse(
            operation=solved.operation,
            variable=solved.variable,
            result=solved.result,
            latex=solved.latex,
            steps=list(solved.steps),
        )

    def authorize_and_check_run(
        request: AgentRunRequest,
        device_id: Annotated[str, Depends(require_device_id)],
    ) -> str:
        device_hash = hash_device_id(device_id)
        if not run_limiter.allow(device_id):
            log_event(
                logger,
                logging.WARNING,
                "agent_run_rejected",
                device_id_hash=device_hash,
                reason="rate_limit",
                status=status.HTTP_429_TOO_MANY_REQUESTS,
            )
            raise HTTPException(
                status_code=status.HTTP_429_TOO_MANY_REQUESTS,
                detail="Rate limit exceeded. Try again in a moment.",
            )
        if not cost_tracker.has_budget(device_id):
            log_event(
                logger,
                logging.WARNING,
                "agent_run_rejected",
                device_id_hash=device_hash,
                reason="daily_budget",
                status=status.HTTP_429_TOO_MANY_REQUESTS,
            )
            raise HTTPException(
                status_code=status.HTTP_429_TOO_MANY_REQUESTS,
                detail="Daily AI budget reached for this device.",
            )
        snapshot_bytes = len(request.snapshot.model_dump_json().encode("utf-8"))
        if snapshot_bytes > cfg.max_snapshot_bytes:
            log_event(
                logger,
                logging.WARNING,
                "agent_run_rejected",
                device_id_hash=device_hash,
                reason="snapshot_too_large",
                status=status.HTTP_413_CONTENT_TOO_LARGE,
            )
            raise HTTPException(
                status_code=status.HTTP_413_CONTENT_TOO_LARGE,
                detail="Board snapshot exceeds maximum allowed size.",
            )
        if (
            request.snapshot.boardId != request.boardId
            or request.snapshot.activePageId != request.activePageId
        ):
            log_event(
                logger,
                logging.WARNING,
                "agent_run_rejected",
                device_id_hash=device_hash,
                reason="snapshot_mismatch",
                status=status.HTTP_422_UNPROCESSABLE_CONTENT,
            )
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
        device_hash = hash_device_id(device_id)
        started_at = time.monotonic()
        yield ServerSentEvent(event="run_started", data={"runId": run_id})
        yield ServerSentEvent(event="status", data={"message": "Drafting lesson plan..."})
        try:
            result = await asyncio.wait_for(
                llm_provider.generate(request, run_id),
                timeout=cfg.request_timeout_seconds,
            )
        except TimeoutError:
            duration_ms = round((time.monotonic() - started_at) * 1000.0, 2)
            log_event(
                logger,
                logging.WARNING,
                "agent_run_failed",
                run_id=run_id,
                device_id_hash=device_hash,
                provider=cfg.llm_provider,
                kind="timeout",
                duration_ms=duration_ms,
            )
            yield ServerSentEvent(
                event="error",
                data={
                    "kind": "timeout",
                    "message": "Lesson generation timed out. Try a shorter prompt or retry.",
                },
            )
            return
        except Exception:
            duration_ms = round((time.monotonic() - started_at) * 1000.0, 2)
            log_event(
                logger,
                logging.ERROR,
                "agent_run_failed",
                run_id=run_id,
                device_id_hash=device_hash,
                provider=cfg.llm_provider,
                kind="server_error",
                duration_ms=duration_ms,
            )
            yield ServerSentEvent(
                event="error",
                data={"kind": "server_error", "message": "Unable to generate lesson draft."},
            )
            return

        cost_tracker.record(device_id, result.estimated_cost_usd)
        known_page_ids = {page.pageId for page in request.snapshot.pages}
        declared_temp_page_ids: set[str] = set()
        emitted = 0
        dropped = 0
        for raw_call in result.tool_calls[: request.maxToolCalls]:
            try:
                validator.validate(raw_call)
            except ValidationError:
                dropped += 1
                log_event(
                    logger,
                    logging.WARNING,
                    "tool_call_dropped",
                    run_id=run_id,
                    tool=str(raw_call.get("tool", "unknown")),
                    reason="schema_validation",
                )
                continue
            ref_error = validate_page_ref_order(raw_call, known_page_ids, declared_temp_page_ids)
            if ref_error is not None:
                dropped += 1
                log_event(
                    logger,
                    logging.WARNING,
                    "tool_call_dropped",
                    run_id=run_id,
                    tool=str(raw_call.get("tool", "unknown")),
                    reason=ref_error,
                )
                continue
            emitted += 1
            yield ServerSentEvent(event="tool_call", data=raw_call)

        duration_ms = round((time.monotonic() - started_at) * 1000.0, 2)
        if emitted == 0 and result.tool_calls:
            log_event(
                logger,
                logging.WARNING,
                "agent_run_failed",
                run_id=run_id,
                device_id_hash=device_hash,
                provider=cfg.llm_provider,
                kind="invalid_response",
                dropped_tool_calls=dropped,
                duration_ms=duration_ms,
            )
            yield ServerSentEvent(
                event="error",
                data={"kind": "invalid_response", "message": "Model returned only invalid tool calls."},
            )
            return

        log_event(
            logger,
            logging.INFO,
            "agent_run_completed",
            run_id=run_id,
            device_id_hash=device_hash,
            provider=cfg.llm_provider,
            emitted_tool_calls=emitted,
            dropped_tool_calls=dropped,
            estimated_cost_usd=round(result.estimated_cost_usd, 6),
            duration_ms=duration_ms,
        )
        yield ServerSentEvent(
            event="completed",
            data={
                "runId": run_id,
                "summary": result.summary,
                "estimatedCostUsd": round(result.estimated_cost_usd, 6),
            },
        )

    return app
