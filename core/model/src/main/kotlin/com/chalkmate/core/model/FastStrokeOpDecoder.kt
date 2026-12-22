package com.chalkmate.core.model

/**
 * Single-pass fast decoder for canonical `add_element` stroke JSON rows (matching
 * `contracts/canvas-ops.schema.json` 1.0 with teacher author and no `groupId`/`revertsOpId`/`rotation`).
 *
 * Returns `null` on any deviation (reordered/unknown/duplicate keys, escapes, non-stroke elements,
 * optional fields, or syntax mismatch) so [CanvasOpJson.decodeOp] falls back to the full
 * `kotlinx.serialization` decoder for identical validation and error semantics.
 */
@Suppress("ReturnCount", "TooManyFunctions")
internal object FastStrokeOpDecoder {
    private const val MAX_FAST_DOUBLE_FRAC_DIGITS = 15
    private const val MAX_FAST_DOUBLE_INT_DIGITS = 12
    private const val MAX_LONG_DIGITS = 18
    private const val DECIMAL_BASE = 10L
    private const val MAX_DECIMAL_DIGIT = 9
    private const val ASCII_ZERO = '0'.code
    private val POW10 = doubleArrayOf(
        1.0,
        1e1,
        1e2,
        1e3,
        1e4,
        1e5,
        1e6,
        1e7,
        1e8,
        1e9,
        1e10,
        1e11,
        1e12,
        1e13,
        1e14,
        1e15,
    )

    fun decodeAddStrokeOrNull(json: String): CanvasOp.AddElement? = try {
        decodeAddStrokeStrict(json)
    } catch (_: IllegalArgumentException) {
        null
    }

    private fun decodeAddStrokeStrict(json: String): CanvasOp.AddElement? {
        val s = Scanner(json)
        if (!s.consumeAddElementHeader()) return null
        val opId = s.readCommaFieldString("opId") ?: return null
        val boardId = s.readCommaFieldString("boardId") ?: return null
        val pageId = s.readCommaFieldString("pageId") ?: return null
        val userId = s.readTeacherAuthor() ?: return null
        val stroke = s.readStrokeElement() ?: return null
        val createdAtRaw = s.readCommaFieldString("createdAt") ?: return null
        val schemaVersion = s.readCommaFieldString("schemaVersion") ?: return null
        if (!s.finishCanonicalObject(schemaVersion)) return null
        val createdAt = UtcInstantSerializer.parseUtcInstantOrNull(createdAtRaw) ?: return null
        return CanvasOp.AddElement(
            opId = OpId(opId),
            boardId = BoardId(boardId),
            pageId = PageId(pageId),
            author = Author.Teacher(UserId(userId)),
            element = stroke,
            createdAt = createdAt,
            schemaVersion = schemaVersion,
        )
    }

    private class ParsedDigits(val value: Long, val count: Int)

    private class Scanner(val input: String) {
        val length: Int = input.length
        var pos: Int = 0

        val atEnd: Boolean get() = pos >= length

        fun consumeAddElementHeader(): Boolean =
            consumeChar('{') && consumeFieldName("type") && consumeStringLiteral("add_element")

        fun finishCanonicalObject(schemaVersion: String): Boolean {
            if (schemaVersion != CanvasOp.SCHEMA_VERSION_1_0 || !consumeChar('}')) return false
            skipWhitespace()
            return atEnd
        }

        fun skipWhitespace() {
            while (pos < length) {
                when (input[pos]) {
                    ' ', '\t', '\n', '\r' -> pos++
                    else -> return
                }
            }
        }

        fun consumeChar(expected: Char): Boolean {
            skipWhitespace()
            if (pos < length && input[pos] == expected) {
                pos++
                return true
            }
            return false
        }

        fun consumeFieldName(name: String): Boolean = consumeStringLiteral(name) && consumeChar(':')

        fun consumeStringLiteral(expected: String): Boolean {
            skipWhitespace()
            val len = expected.length
            if (pos + len + 2 > length || input[pos] != '"') return false
            if (!input.regionMatches(pos + 1, expected, 0, len)) return false
            if (input[pos + 1 + len] != '"') return false
            pos += len + 2
            return true
        }

        fun readPlainString(): String? {
            skipWhitespace()
            if (pos >= length || input[pos] != '"') return null
            val start = ++pos
            while (pos < length) {
                val ch = input[pos]
                if (ch == '"') {
                    val result = input.substring(start, pos)
                    pos++
                    return result
                }
                if (ch == '\\' || ch < ' ') return null
                pos++
            }
            return null
        }

        fun readCommaFieldString(name: String): String? =
            if (consumeChar(',') && consumeFieldName(name)) readPlainString() else null

        fun readCommaFieldDouble(name: String): Double? =
            if (consumeChar(',') && consumeFieldName(name)) readDouble() else null

        fun readTeacherAuthor(): String? {
            if (!consumeChar(',') || !consumeFieldName("author") || !consumeChar('{')) return null
            if (!consumeFieldName("kind") || !consumeStringLiteral("teacher")) return null
            val userId = readCommaFieldString("userId") ?: return null
            return if (consumeChar('}')) userId else null
        }

        fun readStrokeElement(): Element.Stroke? {
            if (!consumeChar(',') || !consumeFieldName("element") || !consumeChar('{')) return null
            if (!consumeFieldName("kind") || !consumeStringLiteral("stroke")) return null
            val id = readCommaFieldString("id") ?: return null
            val bounds = readBounds() ?: return null
            val brush = readBrush() ?: return null
            val points = readPoints() ?: return null
            if (!consumeChar('}')) return null
            return Element.Stroke(id = ElementId(id), bounds = bounds, brush = brush, points = points)
        }

        private fun readBounds(): Bounds? {
            if (!consumeChar(',') || !consumeFieldName("bounds") || !consumeChar('{')) return null
            val x = if (consumeFieldName("x")) readDouble() else null
            val y = readCommaFieldDouble("y")
            val w = readCommaFieldDouble("w")
            val h = readCommaFieldDouble("h")
            if (x == null || y == null || w == null) return null
            return if (h != null && consumeChar('}')) Bounds(x = x, y = y, w = w, h = h) else null
        }

        private fun readBrush(): Brush? {
            if (!consumeChar(',') || !consumeFieldName("brush") || !consumeChar('{')) return null
            val familyRaw = if (consumeFieldName("family")) readPlainString() else null
            val family = when (familyRaw) {
                "pen" -> BrushFamily.PEN
                "marker" -> BrushFamily.MARKER
                "highlighter" -> BrushFamily.HIGHLIGHTER
                else -> return null
            }
            val size = readCommaFieldDouble("size") ?: return null
            val color = readCommaFieldString("color") ?: return null
            return if (consumeChar('}')) Brush(family = family, size = size, color = ColorToken(color)) else null
        }

        private fun readPoints(): List<StrokePoint>? {
            if (!consumeChar(',') || !consumeFieldName("points") || !consumeChar('[')) return null
            skipWhitespace()
            if (pos < length && input[pos] == ']') return null
            val points = ArrayList<StrokePoint>(INITIAL_POINTS_CAPACITY)
            while (true) {
                val point = readStrokePoint() ?: return null
                points += point
                skipWhitespace()
                if (pos >= length) return null
                when (input[pos]) {
                    ',' -> pos++

                    ']' -> {
                        pos++
                        return points
                    }

                    else -> return null
                }
            }
        }

        private fun readStrokePoint(): StrokePoint? {
            if (!consumeChar('{') || !consumeFieldName("x")) return null
            val x = readDouble() ?: return null
            val y = readCommaFieldDouble("y") ?: return null
            val p = readOptionalPressureBeforeTime() ?: return null
            val t = readNonNegativeLong() ?: return null
            return if (consumeChar('}')) StrokePoint(x = x, y = y, p = p.takeUnless { it.isNaN() }, t = t) else null
        }

        /** Reads optional `"p": <num>, "t":` or `"t":`; returns `Double.NaN` sentinel when `"p"` is omitted. */
        private fun readOptionalPressureBeforeTime(): Double? {
            if (!consumeChar(',')) return null
            return if (consumeFieldName("p")) {
                val value = readDouble() ?: return null
                if (!consumeChar(',') || !consumeFieldName("t")) null else value
            } else if (consumeFieldName("t")) {
                Double.NaN
            } else {
                null
            }
        }

        fun readDouble(): Double? {
            skipWhitespace()
            val start = pos
            if (pos >= length) return null
            val negative = input[pos] == '-'
            if (negative) pos++
            val intStart = pos
            val intPart = readDecimalRun(MAX_FAST_DOUBLE_INT_DIGITS) ?: return null
            if (intPart.count > 1 && input[intStart] == '0') return null
            val fracPart = readFractionRunOrNull() ?: return null
            if (hasExponent()) return null
            val fitsFastPath = intPart.count <= MAX_FAST_DOUBLE_INT_DIGITS &&
                fracPart.count <= MAX_FAST_DOUBLE_FRAC_DIGITS
            if (fitsFastPath) {
                val abs = intPart.value.toDouble() +
                    if (fracPart.count > 0) fracPart.value.toDouble() / POW10[fracPart.count] else 0.0
                return if (negative) -abs else abs
            }
            return input.substring(start, pos).toDoubleOrNull()
        }

        private fun readFractionRunOrNull(): ParsedDigits? = if (pos < length && input[pos] == '.') {
            pos++
            readDecimalRun(MAX_FAST_DOUBLE_FRAC_DIGITS)
        } else {
            ZERO_DIGITS
        }

        private fun hasExponent(): Boolean = pos < length && (input[pos] == 'e' || input[pos] == 'E')

        private fun readDecimalRun(maxAccumulatedDigits: Int): ParsedDigits? {
            val start = pos
            var value = 0L
            while (pos < length) {
                val d = input[pos].code - ASCII_ZERO
                if (d !in 0..MAX_DECIMAL_DIGIT) break
                if (pos - start < maxAccumulatedDigits) value = value * DECIMAL_BASE + d
                pos++
            }
            val count = pos - start
            return if (count > 0) ParsedDigits(value, count) else null
        }

        fun readNonNegativeLong(): Long? {
            skipWhitespace()
            val intStart = pos
            val digits = readDecimalRun(MAX_LONG_DIGITS) ?: return null
            val leadingZero = digits.count > 1 && input[intStart] == '0'
            return if (!leadingZero && digits.count <= MAX_LONG_DIGITS) digits.value else null
        }

        private companion object {
            const val INITIAL_POINTS_CAPACITY = 160
            val ZERO_DIGITS = ParsedDigits(0L, 0)
        }
    }
}
