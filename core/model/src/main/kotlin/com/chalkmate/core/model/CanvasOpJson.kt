package com.chalkmate.core.model

import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.json.Json

/**
 * Canonical JSON codec configured for `contracts/canvas-ops.schema.json` (1.0, 1.1, 1.2, 1.3, and 1.4).
 *
 * Exposes `String`-based helpers so callers outside `core:model` can serialise and parse ops and
 * scene-graph types without adding a direct `kotlinx-serialization-json` dependency.
 */
object CanvasOpJson {
    @OptIn(ExperimentalSerializationApi::class)
    internal val format: Json = Json {
        encodeDefaults = true
        explicitNulls = false
        ignoreUnknownKeys = false
    }

    fun encodeOp(op: CanvasOp): String = format.encodeToString(CanvasOp.serializer(), op)

    fun decodeOp(json: String): CanvasOp =
        FastStrokeOpDecoder.decodeAddStrokeOrNull(json) ?: format.decodeFromString(CanvasOp.serializer(), json)

    fun encodeOps(ops: List<CanvasOp>): String = format.encodeToString(ops)

    fun decodeOps(json: String): List<CanvasOp> = format.decodeFromString(json)

    fun encodeElement(element: Element): String = format.encodeToString(Element.serializer(), element)

    fun decodeElement(json: String): Element = format.decodeFromString(Element.serializer(), json)

    fun encodeBoard(board: Board): String = format.encodeToString(Board.serializer(), board)

    fun decodeBoard(json: String): Board = format.decodeFromString(Board.serializer(), json)
}
