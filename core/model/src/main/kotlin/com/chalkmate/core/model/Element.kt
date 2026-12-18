package com.chalkmate.core.model

import kotlinx.serialization.DeserializationStrategy
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.JsonClassDiscriminator
import kotlinx.serialization.json.JsonContentPolymorphicSerializer
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.jsonObject

private const val MIN_ROTATION_DEGREES: Double = -360.0
private const val MAX_ROTATION_DEGREES: Double = 360.0

internal fun requireValidRotation(rotation: Double?) {
    require(rotation == null || (rotation.isFinite() && rotation in MIN_ROTATION_DEGREES..MAX_ROTATION_DEGREES)) {
        "Invalid rotation degrees: $rotation"
    }
}

/** Axis-aligned bounding box on a page, measured in page units. */
@Serializable
data class Bounds(val x: Double, val y: Double, val w: Double, val h: Double) {
    init {
        require(x.isFinite() && y.isFinite()) { "Bounds origin must be finite: ($x, $y)" }
        require(w.isFinite() && w >= 0.0) { "Bounds width must be >= 0 and finite, got $w" }
        require(h.isFinite() && h >= 0.0) { "Bounds height must be >= 0 and finite, got $h" }
    }
}

/** One sampled stylus or finger point in page units with optional pressure and elapsed ms. */
@Serializable
data class StrokePoint(val x: Double, val y: Double, val p: Double? = null, val t: Long) {
    init {
        require(x.isFinite() && y.isFinite()) { "StrokePoint position must be finite: ($x, $y)" }
        require(p == null || (p.isFinite() && p in 0.0..1.0)) {
            "StrokePoint pressure must be in 0..1, got $p"
        }
        require(t >= 0L) { "StrokePoint time t must be >= 0, got $t" }
    }
}

/** Brush families supported by the whiteboard (`canvas-ops` `$defs/brush`). */
@Serializable
enum class BrushFamily {
    @SerialName("pen")
    PEN,

    @SerialName("marker")
    MARKER,

    @SerialName("highlighter")
    HIGHLIGHTER,
}

/** Stroke brush configuration in page units and a theme-resolved [ColorToken]. */
@Serializable
data class Brush(val family: BrushFamily, val size: Double, val color: ColorToken) {
    init {
        require(size.isFinite() && size > 0.0 && size <= MAX_SIZE) {
            "Brush size must be in (0, $MAX_SIZE], got $size"
        }
    }

    companion object {
        const val MAX_SIZE: Double = 200.0
    }
}

/** Typography styles for text and equation elements. */
@Serializable
enum class TextFont {
    @SerialName("hand")
    HAND,

    @SerialName("print")
    PRINT,
}

/** Geometric shape variants for [Element.Shape]. */
@Serializable
enum class ShapeKind {
    @SerialName("line")
    LINE,

    @SerialName("arrow")
    ARROW,

    @SerialName("rectangle")
    RECTANGLE,

    @SerialName("ellipse")
    ELLIPSE,

    @SerialName("triangle")
    TRIANGLE,
}

/** Untagged union of [TextStyle] and [ShapeStyle] for element styling and partial updates. */
@Serializable(with = ElementStyleSerializer::class)
sealed interface ElementStyle

/** Style for [Element.Text] and [Element.Equation]. */
@Serializable
data class TextStyle(val font: TextFont, val color: ColorToken, val size: Double? = null) : ElementStyle {
    init {
        require(size == null || (size.isFinite() && size > 0.0 && size <= MAX_SIZE)) {
            "Text size must be in (0, $MAX_SIZE], got $size"
        }
    }

    companion object {
        const val MAX_SIZE: Double = 400.0
    }
}

/** Style for [Element.Shape]. */
@Serializable
data class ShapeStyle(val stroke: ColorToken, val fill: ColorToken? = null, val strokeWidth: Double? = null) :
    ElementStyle {
    init {
        require(strokeWidth == null || (strokeWidth.isFinite() && strokeWidth > 0.0 && strokeWidth <= MAX_WIDTH)) {
            "Shape strokeWidth must be in (0, $MAX_WIDTH], got $strokeWidth"
        }
    }

    companion object {
        const val MAX_WIDTH: Double = 100.0
    }
}

internal object ElementStyleSerializer : JsonContentPolymorphicSerializer<ElementStyle>(ElementStyle::class) {
    override fun selectDeserializer(element: JsonElement): DeserializationStrategy<ElementStyle> {
        val obj = element.jsonObject
        val hasTextKeys = "font" in obj || "size" in obj || "color" in obj
        val hasShapeKeys = "stroke" in obj || "fill" in obj || "strokeWidth" in obj
        return when {
            hasTextKeys && !hasShapeKeys -> TextStyle.serializer()
            hasShapeKeys && !hasTextKeys -> ShapeStyle.serializer()
            else -> throw SerializationException("Style must match textStyle or shapeStyle: ${obj.keys}")
        }
    }
}

/** Scene graph item placed on a [Page]. */
@OptIn(ExperimentalSerializationApi::class)
@Serializable
@JsonClassDiscriminator("kind")
sealed interface Element {
    val id: ElementId
    val bounds: Bounds
    val rotation: Double?

    /** Freehand stroke (`kind = "stroke"`). */
    @Serializable
    @SerialName("stroke")
    data class Stroke(
        override val id: ElementId,
        override val bounds: Bounds,
        val brush: Brush,
        val points: List<StrokePoint>,
        override val rotation: Double? = null,
    ) : Element {
        init {
            requireValidRotation(rotation)
            require(points.size in 1..MAX_POINTS) { "Stroke points count out of range: ${points.size}" }
        }

        companion object {
            const val MAX_POINTS: Int = 10_000
        }
    }

    /** Text block (`kind = "text"`). */
    @Serializable
    @SerialName("text")
    data class Text(
        override val id: ElementId,
        override val bounds: Bounds,
        val text: String,
        val style: TextStyle,
        override val rotation: Double? = null,
    ) : Element {
        init {
            requireValidRotation(rotation)
            require(text.length in 1..MAX_LENGTH) { "Text length out of range: ${text.length}" }
        }

        companion object {
            const val MAX_LENGTH: Int = 5_000
        }
    }

    /** Geometric shape (`kind = "shape"`). */
    @Serializable
    @SerialName("shape")
    data class Shape(
        override val id: ElementId,
        override val bounds: Bounds,
        val shape: ShapeKind,
        val style: ShapeStyle,
        override val rotation: Double? = null,
    ) : Element {
        init {
            requireValidRotation(rotation)
        }
    }

    /** LaTeX equation (`kind = "equation"`). */
    @Serializable
    @SerialName("equation")
    data class Equation(
        override val id: ElementId,
        override val bounds: Bounds,
        val latex: String,
        val style: TextStyle,
        override val rotation: Double? = null,
    ) : Element {
        init {
            requireValidRotation(rotation)
            require(latex.length in 1..MAX_LENGTH) { "Equation latex length out of range: ${latex.length}" }
        }

        companion object {
            const val MAX_LENGTH: Int = 5_000
        }
    }

    /** Referenced image with required alt text (`kind = "image"`). */
    @Serializable
    @SerialName("image")
    data class Image(
        override val id: ElementId,
        override val bounds: Bounds,
        val assetId: AssetId,
        val alt: String,
        override val rotation: Double? = null,
    ) : Element {
        init {
            requireValidRotation(rotation)
            require(alt.length in 1..MAX_ALT_LENGTH) { "Image alt length out of range: ${alt.length}" }
        }

        companion object {
            const val MAX_ALT_LENGTH: Int = 1_000
        }
    }
}

/** Top-level alias matching the whiteboard domain glossary. */
typealias Stroke = Element.Stroke
