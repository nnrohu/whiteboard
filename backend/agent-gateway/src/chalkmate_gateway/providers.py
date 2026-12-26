"""LLM provider interface with deterministic MockLlmProvider and Google Gemini provider."""

from __future__ import annotations

import asyncio
import secrets
from dataclasses import dataclass
from typing import Any, Protocol

from chalkmate_tools import solve_math

from chalkmate_gateway.config import GatewaySettings
from chalkmate_gateway.models import AgentRunRequest

SCHEMA_VERSION = "1.0"
SCHEMA_VERSION_1_1 = "1.1"
GEMINI_INPUT_USD_PER_M = 0.30
GEMINI_OUTPUT_USD_PER_M = 2.50

SYSTEM_INSTRUCTION = (
    "You are Chalkmate Autopilot, an assistant helping teachers draft clear, structured whiteboard lessons. "
    "Use ONLY the provided tools to propose lesson content inside a 1600x900 page coordinate space. "
    "Keep layout legible with generous spacing, never overlap text boxes, and use only design-token colors "
    "such as ink.default, accent.primary, ink.muted, or highlight.blue. "
    "For multi-page lessons, assign a unique tempPageId like 'tmp_page2' on create_page and pass that "
    "exact tempPageId as pageId in subsequent calls targeting the new page."
)


def _schema_version_for_call(tool: str, args: dict[str, Any]) -> str:
    if tool == "create_page" and "tempPageId" in args:
        return SCHEMA_VERSION_1_1
    page_ref = args.get("pageId")
    if isinstance(page_ref, str) and page_ref.startswith("tmp_"):
        return SCHEMA_VERSION_1_1
    return SCHEMA_VERSION


def _wants_multipage(prompt: str) -> bool:
    lowered = prompt.lower()
    return any(tok in lowered for tok in ("multi-page", "multipage", "two pages", "2 pages", "new page"))


@dataclass(frozen=True)
class ProviderResult:
    """Output returned by one LlmProvider execution."""

    tool_calls: list[dict[str, Any]]
    summary: str
    estimated_cost_usd: float


class LlmProvider(Protocol):
    """Provider abstraction keeping Gemini or future vendors behind one boundary."""

    async def generate(self, request: AgentRunRequest, run_id: str) -> ProviderResult: ...


def _new_tool_call_id(index: int) -> str:
    return f"tc_{secrets.token_hex(4)}{index}"


class MockLlmProvider:
    """Deterministic offline provider emitting schema-valid classroom lesson tool calls."""

    async def generate(self, request: AgentRunRequest, run_id: str) -> ProviderResult:
        page_id = request.activePageId
        topic = request.prompt.strip().replace("\n", " ")[:48].strip() or "Lesson Outline"
        title = topic if len(topic) <= 80 else topic[:80].rstrip()
        calls: list[dict[str, Any]] = [
            {
                "schemaVersion": SCHEMA_VERSION,
                "toolCallId": _new_tool_call_id(1),
                "tool": "set_page_title",
                "args": {"pageId": page_id, "title": title},
            },
            {
                "schemaVersion": SCHEMA_VERSION,
                "toolCallId": _new_tool_call_id(2),
                "tool": "add_text",
                "args": {
                    "pageId": page_id,
                    "bounds": {"x": 80.0, "y": 72.0, "w": 1120.0, "h": 92.0},
                    "text": f"Lesson Overview: {title}",
                    "style": {"font": "print", "size": 44.0, "color": "ink.default"},
                },
            },
            {
                "schemaVersion": SCHEMA_VERSION,
                "toolCallId": _new_tool_call_id(3),
                "tool": "add_shape",
                "args": {
                    "pageId": page_id,
                    "bounds": {"x": 80.0, "y": 190.0, "w": 1440.0, "h": 24.0},
                    "shape": "line",
                    "style": {"stroke": "accent.primary", "strokeWidth": 4.0},
                },
            },
            {
                "schemaVersion": SCHEMA_VERSION,
                "toolCallId": _new_tool_call_id(4),
                "tool": "add_text",
                "args": {
                    "pageId": page_id,
                    "bounds": {"x": 80.0, "y": 240.0, "w": 920.0, "h": 220.0},
                    "text": (
                        "1. Key idea & classroom motivation\n"
                        "2. Worked step-by-step example\n"
                        "3. Quick check-for-understanding question"
                    ),
                    "style": {"font": "print", "size": 32.0, "color": "ink.default"},
                },
            },
            {
                "schemaVersion": SCHEMA_VERSION,
                "toolCallId": _new_tool_call_id(5),
                "tool": "add_equation",
                "args": {
                    "pageId": page_id,
                    "bounds": {"x": 80.0, "y": 500.0, "w": 680.0, "h": 110.0},
                    "latex": r"y = mx + b",
                    "style": {"font": "print", "size": 48.0, "color": "ink.default"},
                },
            },
        ]
        if _wants_multipage(request.prompt):
            temp_id = "tmp_page2"
            calls.extend(
                [
                    {
                        "schemaVersion": SCHEMA_VERSION_1_1,
                        "toolCallId": _new_tool_call_id(6),
                        "tool": "create_page",
                        "args": {
                            "background": "ruled",
                            "title": "Practice Problems",
                            "tempPageId": temp_id,
                        },
                    },
                    {
                        "schemaVersion": SCHEMA_VERSION_1_1,
                        "toolCallId": _new_tool_call_id(7),
                        "tool": "add_text",
                        "args": {
                            "pageId": temp_id,
                            "bounds": {"x": 80.0, "y": 80.0, "w": 920.0, "h": 140.0},
                            "text": f"Try solving these problems on '{title}':",
                            "style": {"font": "print", "size": 34.0, "color": "ink.default"},
                        },
                    },
                    {
                        "schemaVersion": SCHEMA_VERSION_1_1,
                        "toolCallId": _new_tool_call_id(8),
                        "tool": "add_equation",
                        "args": {
                            "pageId": temp_id,
                            "bounds": {"x": 80.0, "y": 260.0, "w": 680.0, "h": 110.0},
                            "latex": (
                                r"2x + 5 = 17 \Rightarrow "
                                + solve_math("2*x + 5 = 17", operation="solve").latex
                            ),
                            "style": {"font": "print", "size": 44.0, "color": "ink.default"},
                        },
                    },
                ]
            )
        return ProviderResult(
            tool_calls=calls[: request.maxToolCalls],
            summary=f"Drafted a {min(len(calls), request.maxToolCalls)}-step lesson outline for '{title}'.",
            estimated_cost_usd=0.0,
        )


def _gemini_tool_declarations() -> list[dict[str, Any]]:
    bounds_schema: dict[str, Any] = {
        "type": "OBJECT",
        "properties": {
            "x": {"type": "NUMBER"},
            "y": {"type": "NUMBER"},
            "w": {"type": "NUMBER"},
            "h": {"type": "NUMBER"},
        },
        "required": ["x", "y", "w", "h"],
    }
    text_style_schema: dict[str, Any] = {
        "type": "OBJECT",
        "properties": {
            "font": {"type": "STRING", "enum": ["hand", "print"]},
            "size": {"type": "NUMBER"},
            "color": {"type": "STRING"},
        },
        "required": ["font", "color"],
    }
    shape_style_schema: dict[str, Any] = {
        "type": "OBJECT",
        "properties": {
            "stroke": {"type": "STRING"},
            "fill": {"type": "STRING"},
            "strokeWidth": {"type": "NUMBER"},
        },
        "required": ["stroke"],
    }
    return [
        {
            "name": "create_page",
            "description": (
                "Add a new page to the active board. Provide tempPageId (e.g. 'tmp_page2') "
                "if later calls will populate this new page."
            ),
            "parameters": {
                "type": "OBJECT",
                "properties": {
                    "background": {"type": "STRING", "enum": ["plain", "ruled", "grid", "dots"]},
                    "title": {"type": "STRING"},
                    "tempPageId": {"type": "STRING"},
                },
                "required": ["background"],
            },
        },
        {
            "name": "set_page_background",
            "description": "Set background pattern on an existing page.",
            "parameters": {
                "type": "OBJECT",
                "properties": {
                    "pageId": {"type": "STRING"},
                    "background": {"type": "STRING", "enum": ["plain", "ruled", "grid", "dots"]},
                },
                "required": ["pageId", "background"],
            },
        },
        {
            "name": "set_page_title",
            "description": "Set or clear the title on an existing page.",
            "parameters": {
                "type": "OBJECT",
                "properties": {
                    "pageId": {"type": "STRING"},
                    "title": {"type": "STRING", "nullable": True},
                },
                "required": ["pageId", "title"],
            },
        },
        {
            "name": "add_text",
            "description": "Place a text block inside 1600x900 page bounds.",
            "parameters": {
                "type": "OBJECT",
                "properties": {
                    "pageId": {"type": "STRING"},
                    "bounds": bounds_schema,
                    "text": {"type": "STRING"},
                    "style": text_style_schema,
                },
                "required": ["pageId", "bounds", "text", "style"],
            },
        },
        {
            "name": "add_shape",
            "description": "Place a geometric shape inside 1600x900 page bounds.",
            "parameters": {
                "type": "OBJECT",
                "properties": {
                    "pageId": {"type": "STRING"},
                    "bounds": bounds_schema,
                    "shape": {
                        "type": "STRING",
                        "enum": ["line", "arrow", "rectangle", "ellipse", "triangle"],
                    },
                    "style": shape_style_schema,
                },
                "required": ["pageId", "bounds", "shape", "style"],
            },
        },
        {
            "name": "add_equation",
            "description": "Place a LaTeX equation inside 1600x900 page bounds.",
            "parameters": {
                "type": "OBJECT",
                "properties": {
                    "pageId": {"type": "STRING"},
                    "bounds": bounds_schema,
                    "latex": {"type": "STRING"},
                    "style": text_style_schema,
                },
                "required": ["pageId", "bounds", "latex", "style"],
            },
        },
    ]


class GeminiLlmProvider:
    """Google Gemini provider via the official `google-genai` SDK (manual function calling)."""

    def __init__(self, api_key: str, model: str) -> None:
        if not api_key:
            raise ValueError("GEMINI_API_KEY is required for GeminiLlmProvider")
        self._api_key = api_key
        self._model = model

    async def generate(self, request: AgentRunRequest, run_id: str) -> ProviderResult:
        return await asyncio.to_thread(self._generate_sync, request, run_id)

    def _generate_sync(self, request: AgentRunRequest, run_id: str) -> ProviderResult:
        from google import genai
        from google.genai import types

        client = genai.Client(api_key=self._api_key)
        snapshot_json = request.snapshot.model_dump_json()
        prompt_text = (
            f"Run ID: {run_id}\n"
            f"Active pageId: {request.activePageId}\n"
            f"Max tool calls: {request.maxToolCalls}\n"
            f"Sanitized board snapshot JSON:\n{snapshot_json}\n\n"
            f"Teacher request:\n{request.prompt}"
        )
        declarations = [
            types.FunctionDeclaration.model_validate(spec) for spec in _gemini_tool_declarations()
        ]
        response = client.models.generate_content(
            model=self._model,
            contents=prompt_text,
            config=types.GenerateContentConfig(
                system_instruction=SYSTEM_INSTRUCTION,
                tools=[types.Tool(function_declarations=declarations)],
                automatic_function_calling=types.AutomaticFunctionCallingConfig(disable=True),
                temperature=0.3,
            ),
        )
        raw_calls = getattr(response, "function_calls", None) or []
        tool_calls: list[dict[str, Any]] = []
        for idx, fc in enumerate(raw_calls[: request.maxToolCalls], start=1):
            name = getattr(fc, "name", None)
            args = getattr(fc, "args", None)
            if isinstance(name, str) and isinstance(args, dict):
                call_args = dict(args)
                tool_calls.append(
                    {
                        "schemaVersion": _schema_version_for_call(name, call_args),
                        "toolCallId": _new_tool_call_id(idx),
                        "tool": name,
                        "args": call_args,
                    }
                )
        usage = getattr(response, "usage_metadata", None)
        input_tokens = int(getattr(usage, "prompt_token_count", 0) or 0)
        output_tokens = int(getattr(usage, "candidates_token_count", 0) or 0)
        estimated_cost = (
            (input_tokens / 1_000_000.0) * GEMINI_INPUT_USD_PER_M
            + (output_tokens / 1_000_000.0) * GEMINI_OUTPUT_USD_PER_M
        )
        summary_text = getattr(response, "text", None) or f"Prepared {len(tool_calls)} proposed changes."
        return ProviderResult(
            tool_calls=tool_calls,
            summary=str(summary_text).strip()[:300],
            estimated_cost_usd=estimated_cost,
        )


def build_provider(settings: GatewaySettings) -> LlmProvider:
    """Selects the configured LlmProvider backend."""
    if settings.llm_provider == "gemini":
        return GeminiLlmProvider(api_key=settings.gemini_api_key, model=settings.gemini_model)
    return MockLlmProvider()
