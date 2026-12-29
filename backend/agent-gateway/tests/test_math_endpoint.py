"""Tests for JWT-protected /v1/tools/math/solve and zero-leak logging (ADR 0020)."""

from __future__ import annotations

import logging
from pathlib import Path

import pytest
from httpx import ASGITransport, AsyncClient

from chalkmate_gateway.app import create_app
from chalkmate_gateway.config import GatewaySettings

SCHEMA_PATH = Path(__file__).resolve().parents[3] / "contracts" / "agent-tools.schema.json"


def _settings(tmp_path: Path, rate_limit: int = 20) -> GatewaySettings:
    return GatewaySettings(
        app_env="dev",
        llm_provider="mock",
        jwt_secret="test-secret-key-at-least-32-bytes-long",
        jwt_ttl_seconds=900,
        gemini_api_key="",
        gemini_model="gemini-2.5-flash",
        daily_cost_cap_usd=1.0,
        rate_limit_per_minute=rate_limit,
        max_snapshot_bytes=64_000,
        contract_schema_path=SCHEMA_PATH,
        state_db_path=str(tmp_path / "gateway_state.db"),
    )


async def _mint_token(client: AsyncClient, device_id: str = "dev_mathtest01") -> str:
    resp = await client.post("/v1/auth/beta-token", json={"deviceId": device_id})
    assert resp.status_code == 200
    return str(resp.json()["token"])


@pytest.mark.asyncio
async def test_math_endpoint_requires_bearer_token(tmp_path: Path) -> None:
    app = create_app(settings=_settings(tmp_path))
    async with AsyncClient(transport=ASGITransport(app=app), base_url="http://test") as client:
        resp = await client.post("/v1/tools/math/solve", json={"expression": "2*x + 5 = 17"})
    assert resp.status_code == 401


@pytest.mark.asyncio
async def test_math_endpoint_solves_and_does_not_log_raw_expression(
    tmp_path: Path,
    caplog: pytest.LogCaptureFixture,
) -> None:
    app = create_app(settings=_settings(tmp_path))
    expr = "x^2 - 5*x + 6 = 0"
    with caplog.at_level(logging.INFO, logger="chalkmate_gateway"):
        async with AsyncClient(transport=ASGITransport(app=app), base_url="http://test") as client:
            token = await _mint_token(client)
            resp = await client.post(
                "/v1/tools/math/solve",
                headers={"Authorization": f"Bearer {token}"},
                json={"expression": expr, "operation": "solve"},
            )
    assert resp.status_code == 200
    body = resp.json()
    assert body["result"] == "x = 2, x = 3"
    assert "steps" in body and len(body["steps"]) == 3
    log_text = "\n".join(record.getMessage() for record in caplog.records)
    assert expr not in log_text
    assert "math_solve_completed" in log_text


@pytest.mark.asyncio
async def test_math_endpoint_rejects_unsafe_expression(tmp_path: Path) -> None:
    app = create_app(settings=_settings(tmp_path))
    async with AsyncClient(transport=ASGITransport(app=app), base_url="http://test") as client:
        token = await _mint_token(client)
        resp = await client.post(
            "/v1/tools/math/solve",
            headers={"Authorization": f"Bearer {token}"},
            json={"expression": "__import__('os').system('id')", "operation": "solve"},
        )
    assert resp.status_code == 422


@pytest.mark.asyncio
async def test_math_endpoint_supports_factor_and_expand_without_logging_expr(
    tmp_path: Path,
    caplog: pytest.LogCaptureFixture,
) -> None:
    app = create_app(settings=_settings(tmp_path))
    factor_expr = "x^2 - 5*x + 6"
    expand_expr = "(x + 3)^2"
    with caplog.at_level(logging.INFO, logger="chalkmate_gateway"):
        async with AsyncClient(transport=ASGITransport(app=app), base_url="http://test") as client:
            token = await _mint_token(client, device_id="dev_mathfact01")
            headers = {"Authorization": f"Bearer {token}"}
            r_factor = await client.post(
                "/v1/tools/math/solve",
                headers=headers,
                json={"expression": factor_expr, "operation": "factor"},
            )
            r_expand = await client.post(
                "/v1/tools/math/solve",
                headers=headers,
                json={"expression": expand_expr, "operation": "expand"},
            )
    assert r_factor.status_code == 200
    assert r_factor.json()["result"] == "(x - 3)*(x - 2)"
    assert r_expand.status_code == 200
    assert r_expand.json()["result"] == "x**2 + 6*x + 9"
    log_text = "\n".join(record.getMessage() for record in caplog.records)
    assert factor_expr not in log_text
    assert expand_expr not in log_text


@pytest.mark.asyncio
async def test_math_endpoint_enforces_rate_limit(tmp_path: Path) -> None:
    app = create_app(settings=_settings(tmp_path, rate_limit=2))
    async with AsyncClient(transport=ASGITransport(app=app), base_url="http://test") as client:
        token = await _mint_token(client, device_id="dev_mathlimit01")
        headers = {"Authorization": f"Bearer {token}"}
        r1 = await client.post("/v1/tools/math/solve", headers=headers, json={"expression": "1+1"})
        r2 = await client.post("/v1/tools/math/solve", headers=headers, json={"expression": "2+2"})
        third = await client.post("/v1/tools/math/solve", headers=headers, json={"expression": "3+3"})
    assert r1.status_code == 200
    assert r2.status_code == 200
    assert third.status_code == 429
