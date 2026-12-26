"""Draft 2020-12 JSON Schema validator backed by contracts/agent-tools.schema.json."""

from __future__ import annotations

import json
from pathlib import Path
from typing import Any

from jsonschema import Draft202012Validator


class ToolCallSchemaValidator:
    """Validates every streamed tool call against contracts/agent-tools.schema.json."""

    def __init__(self, schema_path: Path) -> None:
        if not schema_path.is_file():
            raise FileNotFoundError(f"agent-tools schema not found at {schema_path}")
        raw_schema = json.loads(schema_path.read_text(encoding="utf-8"))
        Draft202012Validator.check_schema(raw_schema)
        self._validator = Draft202012Validator(raw_schema)

    def validate(self, payload: dict[str, Any]) -> None:
        """Raises jsonschema.ValidationError if payload violates agent-tools 1.0/1.1."""
        self._validator.validate(payload)

    def is_valid(self, payload: dict[str, Any]) -> bool:
        return bool(self._validator.is_valid(payload))


def validate_page_ref_order(
    payload: dict[str, Any],
    known_page_ids: set[str],
    declared_temp_page_ids: set[str],
) -> str | None:
    """Checks cross-call tempPageId and snapshot pageId integrity; registers new temp IDs."""
    tool = payload.get("tool")
    args = payload.get("args")
    if not isinstance(args, dict):
        return "args_not_object"
    if tool == "create_page":
        temp_id = args.get("tempPageId")
        if isinstance(temp_id, str):
            if temp_id in declared_temp_page_ids:
                return "duplicate_temp_page_id"
            declared_temp_page_ids.add(temp_id)
        return None
    page_ref = args.get("pageId")
    if not isinstance(page_ref, str):
        return "missing_page_id"
    if page_ref.startswith("tmp_"):
        return None if page_ref in declared_temp_page_ids else "undeclared_temp_page_id"
    return None if page_ref in known_page_ids else "unknown_page_id"
