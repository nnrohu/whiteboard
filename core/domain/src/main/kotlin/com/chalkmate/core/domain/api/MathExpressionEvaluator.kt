package com.chalkmate.core.domain.api

import com.chalkmate.core.domain.internal.MathExprNode
import com.chalkmate.core.domain.internal.MathExprParser
import com.chalkmate.core.domain.internal.evalMathNode
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.log10
import kotlin.math.pow
import kotlin.math.round

/** Angle unit applied to trigonometric and inverse-trigonometric calls (`S25-02`). */
enum class AngleUnit {
    RAD,
    DEG,
}

/** Raised when a math expression violates syntax or resource bounds (`S25-02`). */
class MathExpressionException(message: String) : IllegalArgumentException(message)

/**
 * Compiled, bounded AST for repeated fast offline evaluation (`S25-02`).
 * Safe against reflection, code execution, and unbounded exponentiation.
 */
class CompiledMathExpression internal constructor(
    val source: String,
    val variables: Set<String>,
    private val root: MathExprNode,
) {
    /** Returns the evaluated value, or [Double.NaN] for non-finite / domain-error results. */
    fun eval(vars: Map<String, Double> = emptyMap(), angleUnit: AngleUnit = AngleUnit.RAD): Double {
        val value = evalMathNode(root, vars, angleUnit)
        return if (value.isFinite()) value else Double.NaN
    }
}

/**
 * Pure-Kotlin offline recursive-descent math expression evaluator shared by the
 * interactive Function Graph Plotter and Scientific Calculator (`S25-02`, Option B).
 */
object MathExpressionEvaluator {
    const val MAX_LENGTH: Int = 200
    const val MAX_NODES: Int = 128
    const val MAX_DEPTH: Int = 16
    const val MAX_EXPONENT_ABS: Double = 100.0
    private const val ZERO_SNAP_EPSILON: Double = 1e-12
    private const val INTEGER_EPSILON: Double = 1e-10
    private const val MAX_PLAIN_INTEGER: Double = 1e12
    private const val SIGNIFICANT_DIGITS: Int = 8
    private const val MANTISSA_MIN: Long = 10_000_000L
    private const val MANTISSA_OVERFLOW: Long = 100_000_000L
    private const val DECIMAL_MIN_EXP: Int = -4
    private const val DECIMAL_MAX_EXP: Int = 11
    private const val BASE_TEN: Double = 10.0
    private const val LONG_TEN: Long = 10L

    val ALLOWED_VARIABLES: Set<String> = setOf("x", "a", "b", "c", "ans")

    /** Parses [expression] into a reusable [CompiledMathExpression]. */
    fun compile(expression: String): CompiledMathExpression {
        val trimmed = expression.trim()
        if (trimmed.isEmpty()) throw MathExpressionException("Expression is empty.")
        if (trimmed.length > MAX_LENGTH) {
            throw MathExpressionException("Expression exceeds $MAX_LENGTH characters.")
        }
        val parser = MathExprParser(trimmed)
        val root = parser.parse()
        return CompiledMathExpression(
            source = trimmed,
            variables = parser.referencedVariables.toSet(),
            root = root,
        )
    }

    /** Compiles and evaluates [expression] once with [vars] and [angleUnit]. */
    fun eval(expression: String, vars: Map<String, Double> = emptyMap(), angleUnit: AngleUnit = AngleUnit.RAD): Double =
        compile(expression).eval(vars, angleUnit)

    /** Formats a numeric value cleanly for calculator display, axis labels, and equation inserts. */
    fun formatNumber(value: Double): String {
        val formatted = when {
            !value.isFinite() -> "Undefined"

            abs(value) < ZERO_SNAP_EPSILON -> "0"

            abs(value) < MAX_PLAIN_INTEGER && abs(value - round(value)) < INTEGER_EPSILON -> round(value).toLong()
                .toString()

            else -> formatSignificant(value)
        }
        return if (formatted == "-0") "0" else formatted
    }

    private fun formatSignificant(value: Double): String {
        val sign = if (value < 0.0) "-" else ""
        val absVal = abs(value)
        var exp = floor(log10(absVal)).toInt()
        var scaled = round(absVal * BASE_TEN.pow(SIGNIFICANT_DIGITS - 1 - exp)).toLong()
        if (scaled >= MANTISSA_OVERFLOW) {
            scaled /= LONG_TEN
            exp++
        } else if (scaled < MANTISSA_MIN) {
            scaled = MANTISSA_MIN
        }
        val digits = scaled.toString()
        val body = if (exp in DECIMAL_MIN_EXP..DECIMAL_MAX_EXP) {
            val decimalPos = exp + 1
            val raw = when {
                decimalPos <= 0 -> "0." + "0".repeat(-decimalPos) + digits
                decimalPos >= digits.length -> digits + "0".repeat(decimalPos - digits.length)
                else -> digits.substring(0, decimalPos) + "." + digits.substring(decimalPos)
            }
            if ('.' in raw) raw.trimEnd('0').trimEnd('.') else raw
        } else {
            val frac = digits.substring(1).trimEnd('0')
            val mantissa = if (frac.isEmpty()) digits.substring(0, 1) else "${digits[0]}.$frac"
            "${mantissa}e$exp"
        }
        return sign + body
    }
}
