"""Contract, auth, rate-limit, cost-cap, and SSE tests for the Chalkmate agent gateway."""

from __future__ import annotations

import json
import time
from pathlib import Path
from typing import Any

import jwt
import pytest
from httpx import ASGITransport, AsyncClient

from chalkmate_gateway.app import create_app
from chalkmate_gateway.auth import DailyCostTracker, SlidingWindowRateLimiter
from chalkmate_gateway.config import GatewaySettings
from chalkmate_gateway.models import AgentRunRequest
from chalkmate_gateway.providers import ProviderResult, build_provider
from chalkmate_gateway.schema_validator import ToolCallSchemaValidator

REPO_ROOT = Path(__file__).resolve().parents[3]
FIXTURES_DIR = REPO_ROOT / "contracts" / "fixtures" / "agent-tools"
SCHEMA_PATH = REPO_ROOT / "contracts" / "agent-tools.schema.json"


def _sample_run_payload() -> dict[str, Any]:
    return {
        "boardId": "b_board01",
        "activePageId": "p_page01",
        "prompt": "Explain linear equations to grade 8",
        "snapshot": {
            "boardId": "b_board01",
            "title": "Algebra",
            "activePageId": "p_page01",
            "pages": [
                {
                    "pageId": "p_page01",
                    "index": 0,
                    "title": "Intro",
                    "background": "plain",
                    "elements": [],
                }
            ],
        },
        "maxToolCalls": 10,
    }


def _parse_sse(raw_body: str) -> list[tuple[str, dict[str, Any]]]:
    events: list[tuple[str, dict[str, Any]]] = []
    event_name = "message"
    data_lines: list[str] = []
    for line in raw_body.splitlines():
        if line.startswith("event:"):
            event_name = line.removeprefix("event:").strip()
        elif line.startswith("data:"):
            data_lines.append(line.removeprefix("data:").strip())
        elif line == "" and data_lines:
            events.append((event_name, json.loads("\n".join(data_lines))))
            event_name = "message"
            data_lines = []
    if data_lines:
        events.append((event_name, json.loads("\n".join(data_lines))))
    return events


def _test_settings(**overrides: Any) -> GatewaySettings:
    defaults: dict[str, Any] = {
        "app_env": "dev",
        "llm_provider": "mock",
        "jwt_secret": "test-only-secret-at-least-32-characters-long",
        "jwt_ttl_seconds": 900,
        "daily_cost_cap_usd": 1.00,
        "rate_limit_per_minute": 10,
        "contract_schema_path": SCHEMA_PATH,
    }
    defaults.update(overrides)
    return GatewaySettings(**defaults)


def test_contract_valid_fixtures_pass() -> None:
    validator = ToolCallSchemaValidator(SCHEMA_PATH)
    valid_files = sorted((FIXTURES_DIR / "valid").glob("*.json"))
    assert len(valid_files) >= 6
    for path in valid_files:
        payload = json.loads(path.read_text(encoding="utf-8"))
        validator.validate(payload)


def test_contract_invalid_fixtures_fail() -> None:
    validator = ToolCallSchemaValidator(SCHEMA_PATH)
    invalid_files = sorted((FIXTURES_DIR / "invalid").glob("*.json"))
    assert len(invalid_files) >= 7
    for path in invalid_files:
        payload = json.loads(path.read_text(encoding="utf-8"))
        assert not validator.is_valid(payload), f"Expected invalid fixture to fail: {path.name}"


async def test_healthz_and_beta_token_and_sse_run() -> None:
    app = create_app(settings=_test_settings())
    validator = ToolCallSchemaValidator(SCHEMA_PATH)
    async with AsyncClient(transport=ASGITransport(app=app), base_url="http://test") as client:
        health = await client.get("/healthz")
        assert health.status_code == 200
        assert health.json()["schemaVersion"] == "1.1"

        bad_token_req = await client.post("/v1/auth/beta-token", json={"deviceId": "short"})
        assert bad_token_req.status_code == 422

        token_resp = await client.post("/v1/auth/beta-token", json={"deviceId": "dev_teacher1234"})
        assert token_resp.status_code == 200
        token = token_resp.json()["token"]

        run_resp = await client.post(
            "/v1/agent/run",
            headers={"Authorization": f"Bearer {token}"},
            json=_sample_run_payload(),
        )
        assert run_resp.status_code == 200
        assert "text/event-stream" in run_resp.headers["content-type"]

        events = _parse_sse(run_resp.text)
        names = [name for name, _ in events]
        assert names[0] == "run_started"
        assert "status" in names
        assert "tool_call" in names
        assert names[-1] == "completed"
        for name, data in events:
            if name == "tool_call":
                validator.validate(data)


async def test_unauthorized_and_expired_jwt_rejected() -> None:
    cfg = _test_settings()
    app = create_app(settings=cfg)
    expired = jwt.encode(
        {"sub": "dev_teacher1234", "iat": int(time.time()) - 120, "exp": int(time.time()) - 60},
        cfg.jwt_secret,
        algorithm="HS256",
    )
    async with AsyncClient(transport=ASGITransport(app=app), base_url="http://test") as client:
        missing = await client.post("/v1/agent/run", json=_sample_run_payload())
        assert missing.status_code == 401

        exp_resp = await client.post(
            "/v1/agent/run",
            headers={"Authorization": f"Bearer {expired}"},
            json=_sample_run_payload(),
        )
        assert exp_resp.status_code == 401


async def test_rate_limit_and_daily_cost_cap_enforced() -> None:
    class ExpensiveProvider:
        async def generate(self, request: AgentRunRequest, run_id: str) -> ProviderResult:
            return ProviderResult(
                tool_calls=[
                    {
                        "schemaVersion": "1.0",
                        "toolCallId": "tc_cost1",
                        "tool": "create_page",
                        "args": {"background": "plain"},
                    }
                ],
                summary="Done",
                estimated_cost_usd=1.00,
            )

    app = create_app(
        settings=_test_settings(rate_limit_per_minute=2, daily_cost_cap_usd=1.00),
        provider=ExpensiveProvider(),
    )
    async with AsyncClient(transport=ASGITransport(app=app), base_url="http://test") as client:
        tok = (await client.post("/v1/auth/beta-token", json={"deviceId": "dev_budget01"})).json()["token"]
        headers = {"Authorization": f"Bearer {tok}"}

        first = await client.post("/v1/agent/run", headers=headers, json=_sample_run_payload())
        assert first.status_code == 200

        second = await client.post("/v1/agent/run", headers=headers, json=_sample_run_payload())
        assert second.status_code == 429
        assert "budget" in second.json()["detail"].lower()

        # Token endpoint enforces rate limit independently per device.
        await client.post("/v1/auth/beta-token", json={"deviceId": "dev_budget01"})
        limited = await client.post("/v1/auth/beta-token", json={"deviceId": "dev_budget01"})
        assert limited.status_code == 429


async def test_invalid_tool_calls_from_provider_never_emitted() -> None:
    class BrokenProvider:
        async def generate(self, request: AgentRunRequest, run_id: str) -> ProviderResult:
            return ProviderResult(
                tool_calls=[
                    {
                        "schemaVersion": "1.0",
                        "toolCallId": "tc_badtool",
                        "tool": "remove_page",
                        "args": {"pageId": "p_page01"},
                    }
                ],
                summary="Bad",
                estimated_cost_usd=0.01,
            )

    app = create_app(settings=_test_settings(), provider=BrokenProvider())
    async with AsyncClient(transport=ASGITransport(app=app), base_url="http://test") as client:
        tok = (await client.post("/v1/auth/beta-token", json={"deviceId": "dev_broken01"})).json()["token"]
        resp = await client.post(
            "/v1/agent/run",
            headers={"Authorization": f"Bearer {tok}"},
            json=_sample_run_payload(),
        )
        assert resp.status_code == 200
        events = _parse_sse(resp.text)
        assert all(name != "tool_call" for name, _ in events)
        assert events[-1][0] == "error"
        assert events[-1][1]["kind"] == "invalid_response"


def test_helpers_and_gemini_provider_requires_key() -> None:
    now = [100.0]
    limiter = SlidingWindowRateLimiter(1, clock_fn=lambda: now[0])
    assert limiter.allow("dev_a")
    assert not limiter.allow("dev_a")
    now[0] = 161.0
    assert limiter.allow("dev_a")

    tracker = DailyCostTracker(1.00, utc_date_fn=lambda: "2026-12-25")
    assert tracker.has_budget("dev_a")
    tracker.record("dev_a", 1.00)
    assert not tracker.has_budget("dev_a")

    with pytest.raises(ValueError, match="GEMINI_API_KEY"):
        build_provider(_test_settings(llm_provider="gemini", gemini_api_key=""))


async def test_sqlite_limits_and_cost_cap_persist_across_restart(tmp_path: Path) -> None:
    db_file = str(tmp_path / "gateway_state.db")

    class HalfDollarProvider:
        async def generate(self, request: AgentRunRequest, run_id: str) -> ProviderResult:
            return ProviderResult(
                tool_calls=[
                    {
                        "schemaVersion": "1.0",
                        "toolCallId": "tc_persist1",
                        "tool": "create_page",
                        "args": {"background": "plain"},
                    }
                ],
                summary="Done",
                estimated_cost_usd=1.00,
            )

    app1 = create_app(
        settings=_test_settings(state_db_path=db_file, rate_limit_per_minute=2, daily_cost_cap_usd=1.00),
        provider=HalfDollarProvider(),
    )
    async with AsyncClient(transport=ASGITransport(app=app1), base_url="http://test") as client:
        tok_resp = await client.post("/v1/auth/beta-token", json={"deviceId": "dev_restart01"})
        assert tok_resp.status_code == 200
        tok = tok_resp.json()["token"]
        first = await client.post(
            "/v1/agent/run",
            headers={"Authorization": f"Bearer {tok}"},
            json=_sample_run_payload(),
        )
        assert first.status_code == 200
        tok_resp_2 = await client.post("/v1/auth/beta-token", json={"deviceId": "dev_restart01"})
        assert tok_resp_2.status_code == 200
    app1.state.gateway_state_db.close()

    # Recreate a brand-new app instance against the same SQLite file (simulates container restart).
    app2 = create_app(
        settings=_test_settings(state_db_path=db_file, rate_limit_per_minute=2, daily_cost_cap_usd=1.00),
        provider=HalfDollarProvider(),
    )
    try:
        async with AsyncClient(transport=ASGITransport(app=app2), base_url="http://test") as client:
            limited = await client.post("/v1/auth/beta-token", json={"deviceId": "dev_restart01"})
            assert limited.status_code == 429

            over_budget = await client.post(
                "/v1/agent/run",
                headers={"Authorization": f"Bearer {tok}"},
                json=_sample_run_payload(),
            )
            assert over_budget.status_code == 429
            assert "budget" in over_budget.json()["detail"].lower()
    finally:
        app2.state.gateway_state_db.close()


async def test_structured_json_logs_never_leak_prompt_snapshot_or_token(
    caplog: pytest.LogCaptureFixture,
) -> None:
    app = create_app(settings=_test_settings())
    payload = _sample_run_payload()
    payload["prompt"] = "SECRET_PROMPT_SENTINEL_XYZ"
    payload["snapshot"]["title"] = "SECRET_SNAPSHOT_TITLE_XYZ"
    with caplog.at_level("INFO", logger="chalkmate_gateway"):
        async with AsyncClient(transport=ASGITransport(app=app), base_url="http://test") as client:
            tok_resp = await client.post("/v1/auth/beta-token", json={"deviceId": "dev_logtest01"})
            tok = tok_resp.json()["token"]
            run = await client.post(
                "/v1/agent/run",
                headers={"Authorization": f"Bearer {tok}"},
                json=payload,
            )
            assert run.status_code == 200

    records = [json.loads(rec.getMessage()) for rec in caplog.records]
    events = {rec["event"]: rec for rec in records}
    assert "beta_token_issued" in events
    assert "agent_run_completed" in events
    completed = events["agent_run_completed"]
    assert "device_id_hash" in completed
    assert "duration_ms" in completed
    raw_logs = "\n".join(rec.getMessage() for rec in caplog.records)
    assert "SECRET_PROMPT_SENTINEL_XYZ" not in raw_logs
    assert "SECRET_SNAPSHOT_TITLE_XYZ" not in raw_logs
    assert tok not in raw_logs
    assert "dev_logtest01" not in raw_logs


async def test_mock_multipage_v1_1_and_page_ref_order_validation() -> None:
    app = create_app(settings=_test_settings())
    validator = ToolCallSchemaValidator(SCHEMA_PATH)
    payload = _sample_run_payload()
    payload["prompt"] = "Create a two pages multi-page lesson on linear equations"
    async with AsyncClient(transport=ASGITransport(app=app), base_url="http://test") as client:
        tok = (await client.post("/v1/auth/beta-token", json={"deviceId": "dev_multipage01"})).json()["token"]
        resp = await client.post(
            "/v1/agent/run",
            headers={"Authorization": f"Bearer {tok}"},
            json=payload,
        )
        assert resp.status_code == 200
        events = _parse_sse(resp.text)
        calls = [data for name, data in events if name == "tool_call"]
        assert any(c["schemaVersion"] == "1.1" and c["tool"] == "create_page" for c in calls)
        assert any(c["schemaVersion"] == "1.1" and c["args"].get("pageId") == "tmp_page2" for c in calls)
        for call in calls:
            validator.validate(call)

    class BadRefProvider:
        async def generate(self, request: AgentRunRequest, run_id: str) -> ProviderResult:
            return ProviderResult(
                tool_calls=[
                    {
                        "schemaVersion": "1.1",
                        "toolCallId": "tc_fwd01",
                        "tool": "set_page_title",
                        "args": {"pageId": "tmp_late", "title": "Forward"},
                    },
                    {
                        "schemaVersion": "1.1",
                        "toolCallId": "tc_cp01",
                        "tool": "create_page",
                        "args": {"background": "plain", "tempPageId": "tmp_late"},
                    },
                    {
                        "schemaVersion": "1.1",
                        "toolCallId": "tc_dup01",
                        "tool": "create_page",
                        "args": {"background": "grid", "tempPageId": "tmp_late"},
                    },
                    {
                        "schemaVersion": "1.0",
                        "toolCallId": "tc_unk01",
                        "tool": "set_page_background",
                        "args": {"pageId": "p_missing", "background": "dots"},
                    },
                ],
                summary="Mixed refs",
                estimated_cost_usd=0.0,
            )

    ref_app = create_app(settings=_test_settings(), provider=BadRefProvider())
    async with AsyncClient(transport=ASGITransport(app=ref_app), base_url="http://test") as client:
        tok = (await client.post("/v1/auth/beta-token", json={"deviceId": "dev_reforder01"})).json()["token"]
        resp = await client.post(
            "/v1/agent/run",
            headers={"Authorization": f"Bearer {tok}"},
            json=_sample_run_payload(),
        )
        events = _parse_sse(resp.text)
        emitted_ids = [data["toolCallId"] for name, data in events if name == "tool_call"]
        assert emitted_ids == ["tc_cp01"]


async def test_provider_timeout_emits_timeout_sse_error() -> None:
    import asyncio

    class SlowProvider:
        async def generate(self, request: AgentRunRequest, run_id: str) -> ProviderResult:
            await asyncio.sleep(0.5)
            return ProviderResult(tool_calls=[], summary="Never", estimated_cost_usd=0.0)

    app = create_app(
        settings=_test_settings(request_timeout_seconds=0.05),
        provider=SlowProvider(),
    )
    async with AsyncClient(transport=ASGITransport(app=app), base_url="http://test") as client:
        tok = (await client.post("/v1/auth/beta-token", json={"deviceId": "dev_timeout01"})).json()["token"]
        resp = await client.post(
            "/v1/agent/run",
            headers={"Authorization": f"Bearer {tok}"},
            json=_sample_run_payload(),
        )
        assert resp.status_code == 200
        events = _parse_sse(resp.text)
        assert events[-1][0] == "error"
        assert events[-1][1]["kind"] == "timeout"
