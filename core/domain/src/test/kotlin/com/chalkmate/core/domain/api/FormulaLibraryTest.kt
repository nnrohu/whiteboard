package com.chalkmate.core.domain.api

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class FormulaLibraryTest {
    @Test
    fun `catalog contains over 100 unique teacher-verified cards across all three subjects`() {
        val all = FormulaLibrary.all
        assertTrue(all.size >= 100, "Expected >= 100 formulas, got ${all.size}")
        assertEquals(all.size, all.map { it.id }.toSet().size, "Formula IDs must be unique")
        FormulaSubject.entries.forEach { subject ->
            assertTrue(all.any { it.subject == subject }, "Missing cards for $subject")
        }
    }

    @Test
    fun `every sympy prefill uses only backend allow-listed symbols and length bounds`() {
        val allowedSymbols = setOf("x", "y", "z", "t", "a", "b", "c", "pi", "e", "E")
        val allowedFuncs = setOf("sin", "cos", "tan", "sqrt", "log", "exp", "abs", "Abs")
        val tokenRegex = Regex("[A-Za-z]+")
        val withSympy = FormulaLibrary.all.filter { it.sympyExpression != null }
        assertTrue(withSympy.size >= 10, "Expected >= 10 SymPy-enabled math cards")
        withSympy.forEach { card ->
            val expr = requireNotNull(card.sympyExpression)
            assertTrue(expr.length <= MAX_MATH_EXPRESSION_LENGTH, "Expression too long in ${card.id}")
            val tokens = tokenRegex.findAll(expr).map { it.value }.toSet()
            val invalid = tokens - allowedSymbols - allowedFuncs
            assertTrue(invalid.isEmpty(), "Disallowed SymPy symbol(s) $invalid in ${card.id}: $expr")
        }
    }

    @Test
    fun `search filters accurately by subject and case-insensitive text`() {
        val ohm = FormulaLibrary.search(query = "ohm", subject = FormulaSubject.PHYSICS)
        assertEquals(listOf("p_ohm"), ohm.map { it.id })

        val quad = FormulaLibrary.search(query = "QUADRATIC")
        assertTrue(quad.any { it.id == "m_quad" })

        val chemOnly = FormulaLibrary.search(subject = FormulaSubject.CHEMISTRY)
        assertTrue(chemOnly.all { it.subject == FormulaSubject.CHEMISTRY })
        assertTrue(chemOnly.size >= 25)
    }
}
