"""Unit tests for bounded server-side SymPy verify_math loop in GeminiLlmProvider (S22-03)."""

from __future__ import annotations

import logging
from dataclasses import dataclass
from typing import Any

import pytest

from chalkmate_gateway.models import AgentRunRequest, BoardSnapshotModel, PageSnapshotModel
from chalkmate_gateway.providers import _run_gemini_with_math_verification


@dataclass
class _FakeFnCall:
    name: str
    args: dict[str, Any]


@dataclass
class _FakeUsage:
    prompt_token_count: int
    candidates_token_count: int


@dataclass
class _FakeResponse:
    function_calls: list[_FakeFnCall]
    text: str | None
    usage_metadata: _FakeUsage


class _FakeTypes:
    class FunctionDeclaration:
        @staticmethod
        def model_validate(spec: dict[str, Any]) -> dict[str, Any]:
            return spec

    class Tool:
        def __init__(self, function_declarations: list[dict[str, Any]]) -> None:
            self.function_declarations = function_declarations

    class AutomaticFunctionCallingConfig:
        def __init__(self, disable: bool) -> None:
            self.disable = disable

    class GenerateContentConfig:
        def __init__(self, **kwargs: Any) -> None:
            self.kwargs = kwargs


class _FakeModels:
    def __init__(self, responses: list[_FakeResponse]) -> None:
        self._responses = responses
        self.calls: list[dict[str, Any]] = []

    def generate_content(self, *, model: str, contents: str, config: Any) -> _FakeResponse:
        self.calls.append({"model": model, "contents": contents, "config": config})
        return self._responses[len(self.calls) - 1]


class _FakeClient:
    def __init__(self, responses: list[_FakeResponse]) -> None:
        self.models = _FakeModels(responses)


def _request() -> AgentRunRequest:
    return AgentRunRequest(
        boardId="b_1",
        activePageId="p_1",
        prompt="Solve 2x + 5 = 17 with steps",
        snapshot=BoardSnapshotModel(
            boardId="b_1",
            activePageId="p_1",
            pages=[PageSnapshotModel(pageId="p_1", index=0, background="plain", elements=[])],
        ),
        maxToolCalls=8,
    )


def test_verify_math_runs_deterministically_and_never_emits_verify_math_or_logs_expr(
    caplog: pytest.LogCaptureFixture,
) -> None:
    expr = "2*x + 5 = 17"
    client = _FakeClient(
        [
            _FakeResponse(
                function_calls=[_FakeFnCall("verify_math", {"expression": expr, "operation": "solve"})],
                text=None,
                usage_metadata=_FakeUsage(prompt_token_count=100, candidates_token_count=20),
            ),
            _FakeResponse(
                function_calls=[
                    _FakeFnCall(
                        "add_equation",
                        {
                            "pageId": "p_1",
                            "bounds": {"x": 80.0, "y": 80.0, "w": 520.0, "h": 120.0},
                            "latex": "x = 6",
                            "style": {"font": "print", "size": 44.0, "color": "ink.default"},
                        },
                    ),
                    _FakeFnCall("verify_math", {"expression": "1+1", "operation": "evaluate"}),
                ],
                text="Verified and placed solution.",
                usage_metadata=_FakeUsage(prompt_token_count=150, candidates_token_count=30),
            ),
        ]
    )
    with caplog.at_level(logging.INFO, logger="chalkmate_gateway"):
        result = _run_gemini_with_math_verification(
            client=client,
            types=_FakeTypes,
            model="gemini-3.5-flash-lite",
            prompt_text="Teacher request: Solve 2x + 5 = 17",
            request=_request(),
            run_id="run_verify01",
        )
    assert len(client.models.calls) == 2
    assert "x = 6" in client.models.calls[1]["contents"]
    turn2_decls = client.models.calls[1]["config"].kwargs["tools"][0].function_declarations
    assert all(d["name"] != "verify_math" for d in turn2_decls)
    assert [tc["tool"] for tc in result.tool_calls] == ["add_equation"]
    assert result.estimated_cost_usd > 0.0
    log_text = "\n".join(r.getMessage() for r in caplog.records)
    assert expr not in log_text
    assert "verify_math_completed" in log_text


def test_verify_math_catches_invalid_expression_without_crashing() -> None:
    bad_expr = "__import__('os').system('id')"
    client = _FakeClient(
        [
            _FakeResponse(
                function_calls=[_FakeFnCall("verify_math", {"expression": bad_expr, "operation": "solve"})],
                text=None,
                usage_metadata=_FakeUsage(prompt_token_count=50, candidates_token_count=10),
            ),
            _FakeResponse(
                function_calls=[],
                text="Could not verify unsafe expression.",
                usage_metadata=_FakeUsage(prompt_token_count=80, candidates_token_count=15),
            ),
        ]
    )
    result = _run_gemini_with_math_verification(
        client=client,
        types=_FakeTypes,
        model="gemini-3.5-flash-lite",
        prompt_text="test",
        request=_request(),
        run_id="run_verify02",
    )
    assert "'ok': False" in client.models.calls[1]["contents"]
    assert result.tool_calls == []


def test_no_verify_math_skips_second_turn() -> None:
    client = _FakeClient(
        [
            _FakeResponse(
                function_calls=[
                    _FakeFnCall(
                        "set_page_title",
                        {"pageId": "p_1", "title": "Fractions"},
                    )
                ],
                text="Title set.",
                usage_metadata=_FakeUsage(prompt_token_count=60, candidates_token_count=10),
            )
        ]
    )
    result = _run_gemini_with_math_verification(
        client=client,
        types=_FakeTypes,
        model="gemini-3.5-flash-lite",
        prompt_text="test",
        request=_request(),
        run_id="run_verify03",
    )
    assert len(client.models.calls) == 1
    assert [tc["tool"] for tc in result.tool_calls] == ["set_page_title"]
