package com.chalkmate.core.ai.internal

import com.chalkmate.core.domain.api.AGENT_TOOLS_SCHEMA_VERSION_1_1
import com.chalkmate.core.domain.api.AiPageTarget
import com.chalkmate.core.domain.api.AiToolCall
import com.chalkmate.core.domain.api.SUPPORTED_AGENT_TOOLS_SCHEMA_VERSIONS
import com.chalkmate.core.domain.api.TempPageId
import com.chalkmate.core.model.Bounds
import com.chalkmate.core.model.ColorToken
import com.chalkmate.core.model.PageBackground
import com.chalkmate.core.model.PageId
import com.chalkmate.core.model.ShapeKind
import com.chalkmate.core.model.ShapeStyle
import com.chalkmate.core.model.TextFont
import com.chalkmate.core.model.TextStyle
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject

private val ENVELOPE_KEYS = setOf("schemaVersion", "toolCallId", "tool", "args")
private val BOUNDS_KEYS = setOf("x", "y", "w", "h")
private val TEXT_STYLE_KEYS = setOf("font", "size", "color")
private val SHAPE_STYLE_KEYS = setOf("stroke", "fill", "strokeWidth")

/**
 * Strictly parses and validates untrusted `tool_call` JSON against
 * `contracts/agent-tools.schema.json` `1.0` / `1.1` before converting to [AiToolCall]
 * (ADR 0003, ADR 0017, ADR 0019).
 */
internal object AgentToolCallParser {
    private val json = Json { isLenient = false }

    fun parse(rawJson: String): Result<AiToolCall> = runCatching {
        val obj = json.parseToJsonElement(rawJson).jsonObject
        requireExactKeys(obj, ENVELOPE_KEYS, "envelope")
        val schemaVersion = obj.requireString("schemaVersion")
        require(schemaVersion in SUPPORTED_AGENT_TOOLS_SCHEMA_VERSIONS) {
            "Unsupported agent-tools schemaVersion: $schemaVersion"
        }
        val toolCallId = obj.requireString("toolCallId")
        val tool = obj.requireString("tool")
        val args = obj["args"] as? JsonObject ?: error("args must be an object")
        parseTool(tool, toolCallId, args, schemaVersion)
    }

    private fun parseTool(tool: String, toolCallId: String, args: JsonObject, schemaVersion: String): AiToolCall =
        when (tool) {
            "create_page" -> parseCreatePage(toolCallId, args, schemaVersion)
            "set_page_background" -> parseSetPageBackground(toolCallId, args, schemaVersion)
            "set_page_title" -> parseSetPageTitle(toolCallId, args, schemaVersion)
            "add_text" -> parseAddText(toolCallId, args, schemaVersion)
            "add_shape" -> parseAddShape(toolCallId, args, schemaVersion)
            "add_equation" -> parseAddEquation(toolCallId, args, schemaVersion)
            else -> error("Unsupported agent tool: $tool")
        }

    private fun parseCreatePage(toolCallId: String, args: JsonObject, schemaVersion: String): AiToolCall.CreatePage {
        val optional = if (schemaVersion == AGENT_TOOLS_SCHEMA_VERSION_1_1) {
            setOf("title", "tempPageId")
        } else {
            setOf("title")
        }
        requireAllowedKeys(args, required = setOf("background"), optional = optional, "create_page")
        val tempPageId = args.optionalString("tempPageId")?.let(::TempPageId)
        return AiToolCall.CreatePage(
            toolCallId = toolCallId,
            background = parseBackground(args.requireString("background")),
            title = args.optionalString("title"),
            tempPageId = tempPageId,
            schemaVersion = schemaVersion,
        )
    }

    private fun parseSetPageBackground(
        toolCallId: String,
        args: JsonObject,
        schemaVersion: String,
    ): AiToolCall.SetPageBackground {
        requireExactKeys(args, setOf("pageId", "background"), "set_page_background")
        return AiToolCall.SetPageBackground(
            toolCallId = toolCallId,
            target = parsePageTarget(args.requireString("pageId"), schemaVersion),
            background = parseBackground(args.requireString("background")),
            schemaVersion = schemaVersion,
        )
    }

    private fun parseSetPageTitle(
        toolCallId: String,
        args: JsonObject,
        schemaVersion: String,
    ): AiToolCall.SetPageTitle {
        requireExactKeys(args, setOf("pageId", "title"), "set_page_title")
        return AiToolCall.SetPageTitle(
            toolCallId = toolCallId,
            target = parsePageTarget(args.requireString("pageId"), schemaVersion),
            title = args.requireNullableString("title"),
            schemaVersion = schemaVersion,
        )
    }

    private fun parseAddText(toolCallId: String, args: JsonObject, schemaVersion: String): AiToolCall.AddText {
        requireExactKeys(args, setOf("pageId", "bounds", "text", "style"), "add_text")
        return AiToolCall.AddText(
            toolCallId = toolCallId,
            target = parsePageTarget(args.requireString("pageId"), schemaVersion),
            bounds = parseBounds(args.requireObject("bounds")),
            text = args.requireString("text"),
            style = parseTextStyle(args.requireObject("style")),
            schemaVersion = schemaVersion,
        )
    }

    private fun parseAddShape(toolCallId: String, args: JsonObject, schemaVersion: String): AiToolCall.AddShape {
        requireExactKeys(args, setOf("pageId", "bounds", "shape", "style"), "add_shape")
        return AiToolCall.AddShape(
            toolCallId = toolCallId,
            target = parsePageTarget(args.requireString("pageId"), schemaVersion),
            bounds = parseBounds(args.requireObject("bounds")),
            shape = parseShapeKind(args.requireString("shape")),
            style = parseShapeStyle(args.requireObject("style")),
            schemaVersion = schemaVersion,
        )
    }

    private fun parseAddEquation(toolCallId: String, args: JsonObject, schemaVersion: String): AiToolCall.AddEquation {
        requireExactKeys(args, setOf("pageId", "bounds", "latex", "style"), "add_equation")
        return AiToolCall.AddEquation(
            toolCallId = toolCallId,
            target = parsePageTarget(args.requireString("pageId"), schemaVersion),
            bounds = parseBounds(args.requireObject("bounds")),
            latex = args.requireString("latex"),
            style = parseTextStyle(args.requireObject("style")),
            schemaVersion = schemaVersion,
        )
    }

    private fun parsePageTarget(raw: String, schemaVersion: String): AiPageTarget =
        if (raw.startsWith(TempPageId.PREFIX)) {
            require(schemaVersion == AGENT_TOOLS_SCHEMA_VERSION_1_1) {
                "tempPageId reference '$raw' requires agent-tools schemaVersion '$AGENT_TOOLS_SCHEMA_VERSION_1_1'"
            }
            AiPageTarget.Temp(TempPageId(raw))
        } else {
            AiPageTarget.Existing(PageId(raw))
        }
}

private fun parseBounds(obj: JsonObject): Bounds {
    requireExactKeys(obj, BOUNDS_KEYS, "bounds")
    return Bounds(
        x = obj.requireNumber("x"),
        y = obj.requireNumber("y"),
        w = obj.requireNumber("w"),
        h = obj.requireNumber("h"),
    )
}

private fun parseTextStyle(obj: JsonObject): TextStyle {
    requireAllowedKeys(obj, required = setOf("font", "color"), optional = setOf("size"), "textStyle")
    val font = when (val raw = obj.requireString("font")) {
        "hand" -> TextFont.HAND
        "print" -> TextFont.PRINT
        else -> error("Invalid font: $raw")
    }
    return TextStyle(
        font = font,
        color = ColorToken(obj.requireString("color")),
        size = obj.optionalNumber("size"),
    )
}

private fun parseShapeStyle(obj: JsonObject): ShapeStyle {
    requireAllowedKeys(
        obj,
        required = setOf("stroke"),
        optional = setOf("fill", "strokeWidth"),
        "shapeStyle",
    )
    return ShapeStyle(
        stroke = ColorToken(obj.requireString("stroke")),
        fill = obj.optionalString("fill")?.let(::ColorToken),
        strokeWidth = obj.optionalNumber("strokeWidth"),
    )
}

private fun parseBackground(raw: String): PageBackground = when (raw) {
    "plain" -> PageBackground.PLAIN
    "ruled" -> PageBackground.RULED
    "grid" -> PageBackground.GRID
    "dots" -> PageBackground.DOTS
    else -> error("Invalid page background: $raw")
}

private fun parseShapeKind(raw: String): ShapeKind = when (raw) {
    "line" -> ShapeKind.LINE
    "arrow" -> ShapeKind.ARROW
    "rectangle" -> ShapeKind.RECTANGLE
    "ellipse" -> ShapeKind.ELLIPSE
    "triangle" -> ShapeKind.TRIANGLE
    else -> error("Invalid shape kind: $raw")
}
