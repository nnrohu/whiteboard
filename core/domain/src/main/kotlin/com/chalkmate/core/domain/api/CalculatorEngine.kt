package com.chalkmate.core.domain.api

/** Single evaluated calculation stored in the ephemeral session history tape (`S25-04`). */
data class CalculatorHistoryEntry(val expression: String, val result: String)

/** Ephemeral offline Scientific Calculator state — never written to Room (`S25-04`, `S25-06`). */
data class CalculatorState(
    val expression: String = "",
    val previewResult: String? = null,
    val errorMessage: String? = null,
    val angleUnit: AngleUnit = AngleUnit.DEG,
    val lastAnswer: Double = 0.0,
    val history: List<CalculatorHistoryEntry> = emptyList(),
)

/**
 * Pure-Kotlin state transitions for the offline Scientific Calculator (`S25-04`).
 * Reuses [MathExpressionEvaluator] so calculator and plotter share one bounded parser.
 */
object CalculatorEngine {
    const val MAX_HISTORY: Int = 5
    private const val UNDEFINED_ERROR: String = "Undefined result."

    /** Appends [token] if within [MathExpressionEvaluator.MAX_LENGTH] and refreshes the live preview. */
    fun appendToken(state: CalculatorState, token: String): CalculatorState {
        val next = state.expression + token
        return if (token.isEmpty() || next.length > MathExpressionEvaluator.MAX_LENGTH) {
            state
        } else {
            withExpression(state, next)
        }
    }

    /** Wraps the current expression when non-empty (e.g. `1/(expr)` or `sqrt(expr)`), else opens [prefix]. */
    fun wrapWithFunction(state: CalculatorState, prefix: String, suffix: String = ")"): CalculatorState {
        val next = if (state.expression.isBlank()) prefix else "$prefix${state.expression}$suffix"
        return if (next.length > MathExpressionEvaluator.MAX_LENGTH) state else withExpression(state, next)
    }

    /** Toggles leading unary negation around the current expression. */
    fun toggleSign(state: CalculatorState): CalculatorState {
        val expr = state.expression
        val next = when {
            expr.isEmpty() -> "-"
            expr.startsWith("-(") && expr.endsWith(")") -> expr.substring(2, expr.lastIndex)
            expr == "-" -> ""
            else -> "-($expr)"
        }
        return if (next.length > MathExpressionEvaluator.MAX_LENGTH) state else withExpression(state, next)
    }

    /** Deletes the last character from the active expression and refreshes the live preview. */
    fun backspace(state: CalculatorState): CalculatorState =
        if (state.expression.isEmpty()) state else withExpression(state, state.expression.dropLast(1))

    /** Clears the active expression and error while keeping `Ans`, `angleUnit`, and session history. */
    fun clear(state: CalculatorState): CalculatorState =
        state.copy(expression = "", previewResult = null, errorMessage = null)

    /** Flips between [AngleUnit.DEG] and [AngleUnit.RAD] and refreshes the live preview. */
    fun toggleAngleUnit(state: CalculatorState): CalculatorState {
        val nextUnit = if (state.angleUnit == AngleUnit.DEG) AngleUnit.RAD else AngleUnit.DEG
        return withExpression(state.copy(angleUnit = nextUnit), state.expression)
    }

    /** Loads a prior history entry back into the expression bar for quick re-evaluation. */
    fun restoreHistoryEntry(state: CalculatorState, entry: CalculatorHistoryEntry): CalculatorState =
        withExpression(state, entry.expression)

    /** Evaluates the current expression, updating `Ans` and the 5-entry tape on finite success. */
    fun evaluate(state: CalculatorState): CalculatorState {
        val trimmed = state.expression.trim()
        if (trimmed.isEmpty()) return state
        return runCatching {
            MathExpressionEvaluator.eval(trimmed, mapOf("ans" to state.lastAnswer), state.angleUnit)
        }.fold(
            onFailure = { exc ->
                state.copy(previewResult = null, errorMessage = exc.message ?: "Invalid expression.")
            },
            onSuccess = { value ->
                if (!value.isFinite()) {
                    state.copy(previewResult = null, errorMessage = UNDEFINED_ERROR)
                } else {
                    val formatted = MathExpressionEvaluator.formatNumber(value)
                    val entry = CalculatorHistoryEntry(expression = trimmed, result = formatted)
                    val nextHistory = (listOf(entry) + state.history).take(MAX_HISTORY)
                    state.copy(
                        expression = formatted,
                        previewResult = formatted,
                        errorMessage = null,
                        lastAnswer = value,
                        history = nextHistory,
                    )
                }
            },
        )
    }

    /** Formats `"expression = result"` for insertion as an `Element.Equation`, or `null` if invalid. */
    fun formatInsertEquation(state: CalculatorState): String? {
        val trimmed = state.expression.trim()
        val value = trimmed.takeIf { it.isNotEmpty() }?.let { expr ->
            runCatching {
                MathExpressionEvaluator.eval(expr, mapOf("ans" to state.lastAnswer), state.angleUnit)
            }.getOrNull()?.takeIf { it.isFinite() }
        } ?: return null
        val formatted = MathExpressionEvaluator.formatNumber(value)
        return if (trimmed == formatted) formatted else "$trimmed = $formatted"
    }

    private fun withExpression(state: CalculatorState, nextExpression: String): CalculatorState {
        val preview = if (nextExpression.isBlank()) {
            null
        } else {
            runCatching {
                MathExpressionEvaluator.eval(
                    nextExpression.trim(),
                    mapOf("ans" to state.lastAnswer),
                    state.angleUnit,
                )
            }.getOrNull()?.takeIf { it.isFinite() }?.let(MathExpressionEvaluator::formatNumber)
        }
        return state.copy(expression = nextExpression, previewResult = preview, errorMessage = null)
    }
}
