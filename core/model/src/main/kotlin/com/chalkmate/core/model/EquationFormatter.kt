package com.chalkmate.core.model

/**
 * Pure-Kotlin offline formatter that turns a classroom subset of LaTeX into readable Unicode text
 * for identical display across `core:ink` rendering (Board, Present, PDF, PNG) and `feature:board`
 * live previews (`EQ1`).
 *
 * Supported subset:
 * - Fractions (`\frac{a}{b}`) and square roots (`\sqrt{x}`)
 * - Superscripts (`^2`, `^{10}`) and subscripts (`_i`, `_{n+1}`)
 * - Greek letters (`\pi`, `\alpha`, `\beta`, `\gamma`, `\theta`, `\Delta`, `\Sigma`, `\lambda`,
 *   `\mu`, `\sigma`, `\omega`)
 * - Operators (`\times`, `\div`, `\pm`, `\leq`, `\geq`, `\neq`, `\approx`, `\infty`,
 *   `\rightarrow`, `\sum`, `\int`, `\degree`)
 *
 * Unsupported commands, unclosed braces, and deeply nested expressions (`> MAX_DEPTH`) fall back
 * safely to raw text without dropping user input or throwing.
 */
object EquationFormatter {
    const val MAX_DEPTH: Int = 16

    private val SYMBOL_MAP: Map<String, String> = mapOf(
        "pi" to "π",
        "alpha" to "α",
        "beta" to "β",
        "gamma" to "γ",
        "theta" to "θ",
        "Delta" to "Δ",
        "Sigma" to "Σ",
        "lambda" to "λ",
        "mu" to "μ",
        "sigma" to "σ",
        "omega" to "ω",
        "times" to "×",
        "div" to "÷",
        "pm" to "±",
        "leq" to "≤",
        "geq" to "≥",
        "neq" to "≠",
        "approx" to "≈",
        "infty" to "∞",
        "rightarrow" to "→",
        "sum" to "∑",
        "int" to "∫",
        "degree" to "°",
    )

    private val SUPERSCRIPTS: Map<Char, Char> = mapOf(
        '0' to '⁰',
        '1' to '¹',
        '2' to '²',
        '3' to '³',
        '4' to '⁴',
        '5' to '⁵',
        '6' to '⁶',
        '7' to '⁷',
        '8' to '⁸',
        '9' to '⁹',
        '+' to '⁺',
        '-' to '⁻',
        '=' to '⁼',
        '(' to '⁽',
        ')' to '⁾',
        'n' to 'ⁿ',
        'i' to 'ⁱ',
    )

    private val SUBSCRIPTS: Map<Char, Char> = mapOf(
        '0' to '₀',
        '1' to '₁',
        '2' to '₂',
        '3' to '₃',
        '4' to '₄',
        '5' to '₅',
        '6' to '₆',
        '7' to '₇',
        '8' to '₈',
        '9' to '₉',
        '+' to '₊',
        '-' to '₋',
        '=' to '₌',
        '(' to '₍',
        ')' to '₎',
        'a' to 'ₐ',
        'e' to 'ₑ',
        'h' to 'ₕ',
        'i' to 'ᵢ',
        'j' to 'ⱼ',
        'k' to 'ₖ',
        'l' to 'ₗ',
        'm' to 'ₘ',
        'n' to 'ₙ',
        'o' to 'ₒ',
        'p' to 'ₚ',
        'r' to 'ᵣ',
        's' to 'ₛ',
        't' to 'ₜ',
        'u' to 'ᵤ',
        'v' to 'ᵥ',
        'x' to 'ₓ',
    )

    /** Formats [rawLatex] into classroom-readable Unicode text, preserving unsupported tokens. */
    fun format(rawLatex: String): String = if (rawLatex.isEmpty()) {
        rawLatex
    } else {
        LatexParser(rawLatex).parseSegment(depth = 0, stopAtClosingBrace = false)
    }

    private class LatexParser(private val input: String) {
        private var index: Int = 0

        fun parseSegment(depth: Int, stopAtClosingBrace: Boolean): String {
            val out = StringBuilder(input.length - index)
            while (index < input.length) {
                val ch = input[index]
                if (stopAtClosingBrace && ch == '}') {
                    index++
                    return out.toString()
                }
                if (depth >= MAX_DEPTH) {
                    out.append(ch)
                    index++
                } else {
                    appendNextToken(out, ch, depth)
                }
            }
            return out.toString()
        }

        private fun appendNextToken(out: StringBuilder, ch: Char, depth: Int) {
            when (ch) {
                '\\' -> out.append(parseCommand(depth))

                '^' -> out.append(parseScript(depth, '^', SUPERSCRIPTS))

                '_' -> out.append(parseScript(depth, '_', SUBSCRIPTS))

                '{' -> out.append(parseBraceGroupOrRaw(depth))

                else -> {
                    out.append(ch)
                    index++
                }
            }
        }

        private fun parseCommand(depth: Int): String {
            val start = index
            index++ // consume '\\'
            val name = readCommandName()
            return if (name.isEmpty()) {
                if (index < input.length) input[index++].toString() else "\\"
            } else {
                when (name) {
                    "frac" -> parseFraction(start, depth)

                    "sqrt" -> parseSquareRoot(start, depth)

                    else -> SYMBOL_MAP[name] ?: run {
                        consumeRawBracedGroups()
                        input.substring(start, index)
                    }
                }
            }
        }

        private fun readCommandName(): String {
            val start = index
            while (index < input.length && input[index].isLetter()) {
                index++
            }
            return input.substring(start, index)
        }

        private fun parseFraction(commandStart: Int, depth: Int): String {
            val afterCommand = index
            val numerator = readBracedArgument(depth + 1)
            val afterNumerator = index
            val denominator = if (numerator != null) readBracedArgument(depth + 1) else null
            return if (numerator != null && denominator != null) {
                "${wrapIfCompound(numerator)}/${wrapIfCompound(denominator)}"
            } else {
                index = if (numerator != null) afterNumerator else afterCommand
                input.substring(commandStart, index)
            }
        }

        private fun parseSquareRoot(commandStart: Int, depth: Int): String {
            val afterCommand = index
            val radicand = readBracedArgument(depth + 1)
            return if (radicand != null) {
                "√${wrapIfCompound(radicand)}"
            } else {
                index = afterCommand
                input.substring(commandStart, index)
            }
        }

        private fun parseScript(depth: Int, marker: Char, table: Map<Char, Char>): String {
            index++ // consume '^' or '_'
            val saved = index
            skipSpaces()
            val formatted = when {
                index >= input.length -> null
                input[index] == '{' -> readBracedArgument(depth + 1)
                input[index] == '\\' -> parseCommand(depth + 1)
                else -> input[index++].toString()
            }
            return if (formatted == null) {
                index = saved
                marker.toString()
            } else {
                mapScriptChars(formatted, table) ?: "$marker${wrapIfCompound(formatted)}"
            }
        }

        private fun parseBraceGroupOrRaw(depth: Int): String {
            val groupStart = index
            val inner = readBracedArgument(depth + 1)
            return if (inner != null) {
                inner
            } else {
                index = groupStart + 1
                "{"
            }
        }

        private fun readBracedArgument(depth: Int): String? {
            val saved = index
            skipSpaces()
            if (index >= input.length || input[index] != '{') {
                index = saved
                return null
            }
            index++ // consume '{'
            val result = parseSegment(depth = depth, stopAtClosingBrace = true)
            val closed = index > saved && input[index - 1] == '}'
            return if (closed) {
                result
            } else {
                index = saved
                null
            }
        }

        private fun consumeRawBracedGroups() {
            while (index < input.length && input[index] == '{') {
                val end = findMatchingBraceEnd(input, index) ?: break
                index = end + 1
            }
        }

        private fun skipSpaces() {
            while (index < input.length && input[index] == ' ') {
                index++
            }
        }
    }

    private fun mapScriptChars(text: String, table: Map<Char, Char>): String? =
        if (text.isEmpty() || text.any { it !in table }) {
            null
        } else {
            buildString(text.length) {
                for (ch in text) append(table.getValue(ch))
            }
        }

    private fun wrapIfCompound(value: String): String = if (isSimpleAtom(value)) value else "($value)"

    private fun isSimpleAtom(value: String): Boolean =
        value.length == 1 || (value.isNotEmpty() && value.all(Char::isDigit))

    private fun findMatchingBraceEnd(input: String, openIndex: Int): Int? {
        var depth = 0
        var cursor = openIndex
        while (cursor < input.length) {
            when (input[cursor]) {
                '{' -> depth++

                '}' -> {
                    depth--
                    if (depth == 0) return cursor
                }
            }
            cursor++
        }
        return null
    }
}
