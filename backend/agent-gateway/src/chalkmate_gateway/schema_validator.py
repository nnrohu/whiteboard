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
        """Raises jsonschema.ValidationError if payload violates agent-tools 1.0."""
        self._validator.validate(payload)

    def is_valid(self, payload: dict[str, Any]) -> bool:
        return bool(self._validator.is_valid(payload))
