package com.chalkmate.core.model

import org.junit.jupiter.api.Test
import kotlin.test.assertEquals

class EquationFormatterTest {
    @Test
    fun `formats fractions, roots, superscripts, and subscripts`() {
        assertEquals("1/2", EquationFormatter.format("""\frac{1}{2}"""))
        assertEquals("a/b", EquationFormatter.format("""\frac{a}{b}"""))
        assertEquals("(x+1)/(2a)", EquationFormatter.format("""\frac{x+1}{2a}"""))
        assertEquals("√x", EquationFormatter.format("""\sqrt{x}"""))
        assertEquals("√25", EquationFormatter.format("""\sqrt{25}"""))
        assertEquals("√(b² - 4ac)", EquationFormatter.format("""\sqrt{b^2 - 4ac}"""))
        assertEquals("x¹⁰ + e⁻¹", EquationFormatter.format("""x^{10} + e^{-1}"""))
        assertEquals("aᵢ + xₙ₊₁", EquationFormatter.format("""a_i + x_{n+1}"""))
    }

    @Test
    fun `formats nested quadratic formula with Greek letters and operators`() {
        val quadratic = """x = \frac{-b \pm \sqrt{b^2 - 4ac}}{2a}"""
        assertEquals("x = (-b ± √(b² - 4ac))/(2a)", EquationFormatter.format(quadratic))

        val symbols = """\pi \alpha \beta \gamma \theta \Delta \Sigma \lambda \mu \sigma \omega"""
        assertEquals("π α β γ θ Δ Σ λ μ σ ω", EquationFormatter.format(symbols))

        val operators = """\times \div \pm \leq \geq \neq \approx \infty \rightarrow \sum \int \degree"""
        assertEquals("× ÷ ± ≤ ≥ ≠ ≈ ∞ → ∑ ∫ °", EquationFormatter.format(operators))
    }

    @Test
    fun `preserves unsupported commands, unclosed braces, and deep nesting safely`() {
        assertEquals("""\unknown{x}""", EquationFormatter.format("""\unknown{x}"""))
        assertEquals("""\frac{a}""", EquationFormatter.format("""\frac{a}"""))
        assertEquals("""\frac{a}{b""", EquationFormatter.format("""\frac{a}{b"""))
        assertEquals("""\sqrt""", EquationFormatter.format("""\sqrt"""))
        assertEquals("""\sqrt{x""", EquationFormatter.format("""\sqrt{x"""))
        assertEquals("a^(b+c)", EquationFormatter.format("a^{b+c}"))
        assertEquals("x^q", EquationFormatter.format("x^q"))
        assertEquals("", EquationFormatter.format(""))

        val deep = "{".repeat(40) + "x" + "}".repeat(40)
        val formatted = EquationFormatter.format(deep)
        assertEquals(true, formatted.contains("x"))
    }
}
