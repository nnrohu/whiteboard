"""Strict Pydantic request/response models for the Chalkmate agent gateway."""

from __future__ import annotations

from typing import Literal

from pydantic import BaseModel, ConfigDict, Field


class StrictModel(BaseModel):
    model_config = ConfigDict(extra="forbid")


class BetaTokenRequest(StrictModel):
    deviceId: str = Field(pattern=r"^dev_[A-Za-z0-9_-]{8,64}$")


class BetaTokenResponse(StrictModel):
    token: str
    tokenType: Literal["bearer"] = "bearer"
    expiresInSeconds: int


class BoundsModel(StrictModel):
    x: float = Field(ge=0.0, le=1600.0)
    y: float = Field(ge=0.0, le=900.0)
    w: float = Field(ge=0.0, le=1600.0)
    h: float = Field(ge=0.0, le=900.0)


class ElementSummaryModel(StrictModel):
    elementId: str = Field(pattern=r"^e_[A-Za-z0-9]{1,40}$")
    kind: Literal["stroke", "text", "shape", "equation", "image"]
    bounds: BoundsModel
    label: str | None = Field(default=None, max_length=200)


class PageSnapshotModel(StrictModel):
    pageId: str = Field(pattern=r"^p_[A-Za-z0-9]{1,40}$")
    index: int = Field(ge=0, le=500)
    title: str | None = Field(default=None, max_length=80)
    background: Literal["plain", "ruled", "grid", "dots"]
    elements: list[ElementSummaryModel] = Field(default_factory=list, max_length=50)


class BoardSnapshotModel(StrictModel):
    boardId: str = Field(pattern=r"^b_[A-Za-z0-9]{1,40}$")
    title: str | None = Field(default=None, max_length=80)
    activePageId: str = Field(pattern=r"^p_[A-Za-z0-9]{1,40}$")
    pages: list[PageSnapshotModel] = Field(min_length=1, max_length=100)


class AgentRunRequest(StrictModel):
    boardId: str = Field(pattern=r"^b_[A-Za-z0-9]{1,40}$")
    activePageId: str = Field(pattern=r"^p_[A-Za-z0-9]{1,40}$")
    prompt: str = Field(min_length=1, max_length=2_000)
    snapshot: BoardSnapshotModel
    maxToolCalls: int = Field(default=12, ge=1, le=30)


class MathSolveRequest(StrictModel):
    expression: str = Field(min_length=1, max_length=200)
    operation: Literal[
        "evaluate", "simplify", "factor", "expand", "solve", "differentiate", "integrate"
    ] = "solve"
    variable: str | None = Field(default=None, max_length=4)


class MathSolveResponse(StrictModel):
    operation: Literal[
        "evaluate", "simplify", "factor", "expand", "solve", "differentiate", "integrate"
    ]
    variable: str | None
    result: str
    latex: str
    steps: list[str]
