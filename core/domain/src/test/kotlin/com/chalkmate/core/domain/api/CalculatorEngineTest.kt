package com.chalkmate.core.domain.api

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class CalculatorEngineTest {
    @Test
    fun `evaluates trig in DEG and updates live preview when toggling to RAD`() {
        var state = CalculatorEngine.appendToken(CalculatorState(), "sin(30)")
        assertEquals("0.5", state.previewResult)
        assertEquals("sin(30) = 0.5", CalculatorEngine.formatInsertEquation(state))

        state = CalculatorEngine.evaluate(state)
        assertEquals("0.5", state.expression)
        assertEquals(0.5, state.lastAnswer, 1e-9)
        assertEquals(listOf(CalculatorHistoryEntry("sin(30)", "0.5")), state.history)

        val radPreview = CalculatorEngine.toggleAngleUnit(
            CalculatorEngine.appendToken(state, "").copy(expression = "sin(30)"),
        )
        assertEquals(AngleUnit.RAD, radPreview.angleUnit)
        assertTrue(radPreview.previewResult != "0.5")
    }

    @Test
    fun `supports Ans substitution AC preservation and 5-entry capped tape`() {
        var state = CalculatorState()
        for (i in 1..6) {
            state = CalculatorEngine.evaluate(CalculatorEngine.clear(state).copy(expression = "$i + 10"))
        }
        assertEquals(CalculatorEngine.MAX_HISTORY, state.history.size)
        assertEquals("6 + 10", state.history.first().expression)
        assertEquals("2 + 10", state.history.last().expression)

        state = CalculatorEngine.clear(state)
        assertEquals("", state.expression)
        assertEquals(16.0, state.lastAnswer, 1e-9)
        state = CalculatorEngine.evaluate(CalculatorEngine.appendToken(state, "ans * 2"))
        assertEquals("32", state.expression)

        val restored = CalculatorEngine.restoreHistoryEntry(state, CalculatorHistoryEntry("6 + 10", "16"))
        assertEquals("6 + 10", restored.expression)
        assertEquals("16", restored.previewResult)
    }

    @Test
    fun `wraps functions toggles sign handles backspace and isolates errors`() {
        var state = CalculatorEngine.appendToken(CalculatorState(), "4")
        state = CalculatorEngine.wrapWithFunction(state, "sqrt(")
        assertEquals("sqrt(4)", state.expression)
        assertEquals("2", state.previewResult)

        state = CalculatorEngine.toggleSign(state)
        assertEquals("-(sqrt(4))", state.expression)
        assertEquals("-2", state.previewResult)
        state = CalculatorEngine.toggleSign(state)
        assertEquals("sqrt(4)", state.expression)

        state = CalculatorEngine.backspace(state)
        assertEquals("sqrt(4", state.expression)
        assertNull(state.previewResult)
        assertNull(CalculatorEngine.formatInsertEquation(state))

        val errorState = CalculatorEngine.evaluate(CalculatorState(expression = "1 / 0", lastAnswer = 7.0))
        assertNotNull(errorState.errorMessage)
        assertEquals(7.0, errorState.lastAnswer, 1e-9)
        assertTrue(errorState.history.isEmpty())
    }
}
