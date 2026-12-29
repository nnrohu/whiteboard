package com.chalkmate.core.domain.api

import org.junit.jupiter.api.Test
import kotlin.math.PI
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

class MathExpressionEvaluatorTest {
    @Test
    fun `respects operator precedence right associative power and unary minus`() {
        assertEquals(14.0, MathExpressionEvaluator.eval("2 + 3 * (5 - 1)"), 1e-9)
        assertEquals(512.0, MathExpressionEvaluator.eval("2^3^2"), 1e-9)
        assertEquals(-4.0, MathExpressionEvaluator.eval("-2^2"), 1e-9)
        assertEquals(4.0, MathExpressionEvaluator.eval("(-2)^2"), 1e-9)
        assertEquals(1.0, MathExpressionEvaluator.eval("7 % 3"), 1e-9)
    }

    @Test
    fun `evaluates trig functions in rad and deg and guards asymptotes`() {
        assertEquals(0.5, MathExpressionEvaluator.eval("sin(30)", angleUnit = AngleUnit.DEG), 1e-9)
        assertEquals(1.0, MathExpressionEvaluator.eval("sin(pi/2)", angleUnit = AngleUnit.RAD), 1e-9)
        assertEquals(30.0, MathExpressionEvaluator.eval("asin(0.5)", angleUnit = AngleUnit.DEG), 1e-9)
        assertEquals(60.0, MathExpressionEvaluator.eval("acos(0.5)", angleUnit = AngleUnit.DEG), 1e-9)
        assertEquals(45.0, MathExpressionEvaluator.eval("atan(1)", angleUnit = AngleUnit.DEG), 1e-9)
        assertTrue(MathExpressionEvaluator.eval("tan(90)", angleUnit = AngleUnit.DEG).isNaN())
        assertTrue(MathExpressionEvaluator.eval("tan(pi/2)", angleUnit = AngleUnit.RAD).isNaN())
    }

    @Test
    fun `evaluates algebra log exp rounding constants and variables`() {
        assertEquals(3.0, MathExpressionEvaluator.eval("sqrt(9)"), 1e-9)
        assertEquals(5.0, MathExpressionEvaluator.eval("abs(-5)"), 1e-9)
        assertEquals(1.0, MathExpressionEvaluator.eval("ln(e)"), 1e-9)
        assertEquals(2.0, MathExpressionEvaluator.eval("log10(100)"), 1e-9)
        assertEquals(2.0, MathExpressionEvaluator.eval("log(100)"), 1e-9)
        assertEquals(kotlin.math.E, MathExpressionEvaluator.eval("exp(1)"), 1e-9)
        assertEquals(2.0, MathExpressionEvaluator.eval("floor(2.9)"), 1e-9)
        assertEquals(3.0, MathExpressionEvaluator.eval("ceil(2.1)"), 1e-9)
        assertEquals(PI, MathExpressionEvaluator.eval("pi"), 1e-9)
        val compiled = MathExpressionEvaluator.compile("a*sin(b*x + c)")
        assertEquals(setOf("a", "b", "c", "x"), compiled.variables)
        assertEquals(2.0, compiled.eval(mapOf("a" to 2.0, "b" to 1.0, "c" to 0.0, "x" to PI / 2)), 1e-9)
        assertEquals(12.0, MathExpressionEvaluator.eval("ans * 2", mapOf("ans" to 6.0)), 1e-9)
    }

    @Test
    fun `returns NaN safely on domain errors and large exponents`() {
        assertTrue(MathExpressionEvaluator.eval("1 / 0").isNaN())
        assertTrue(MathExpressionEvaluator.eval("5 % 0").isNaN())
        assertTrue(MathExpressionEvaluator.eval("sqrt(-4)").isNaN())
        assertTrue(MathExpressionEvaluator.eval("ln(0)").isNaN())
        assertTrue(MathExpressionEvaluator.eval("2^500").isNaN())
    }

    @Test
    fun `rejects empty oversized deeply nested unknown symbols and bad syntax`() {
        assertEquals(3.0, MathExpressionEvaluator.eval("(((1 + 2)))"), 1e-9)
        assertFailsWith<MathExpressionException> { MathExpressionEvaluator.compile("   ") }
        assertFailsWith<MathExpressionException> { MathExpressionEvaluator.compile("1+".repeat(120) + "1") }
        assertFailsWith<MathExpressionException> {
            MathExpressionEvaluator.compile("(".repeat(17) + "1" + ")".repeat(17))
        }
        assertFailsWith<MathExpressionException> { MathExpressionEvaluator.compile("-".repeat(20) + "1") }
        assertFailsWith<MathExpressionException> { MathExpressionEvaluator.compile("foo(2)") }
        assertFailsWith<MathExpressionException> { MathExpressionEvaluator.compile("z + 1") }
        assertFailsWith<MathExpressionException> { MathExpressionEvaluator.compile("(1 + 2") }
        assertFailsWith<MathExpressionException> { MathExpressionEvaluator.compile("1 + ") }
    }

    @Test
    fun `formats numbers cleanly without negative zero or trailing zeros`() {
        assertEquals("0", MathExpressionEvaluator.formatNumber(-0.0))
        assertEquals("0", MathExpressionEvaluator.formatNumber(1e-15))
        assertEquals("42", MathExpressionEvaluator.formatNumber(42.0))
        assertEquals("0.5", MathExpressionEvaluator.formatNumber(0.5))
        assertEquals("0.3", MathExpressionEvaluator.formatNumber(0.1 + 0.2))
        assertEquals("-3.1415927", MathExpressionEvaluator.formatNumber(-PI))
        assertEquals("1e-5", MathExpressionEvaluator.formatNumber(1e-5))
        assertEquals("1e15", MathExpressionEvaluator.formatNumber(1e15))
        assertEquals("Undefined", MathExpressionEvaluator.formatNumber(Double.NaN))
    }
}
