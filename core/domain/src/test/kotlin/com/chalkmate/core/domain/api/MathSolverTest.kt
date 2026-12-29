package com.chalkmate.core.domain.api

import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class MathSolverTest {
    @Test
    fun requestValidatesLengthAndBlankness() {
        val valid = MathSolveRequest(expression = "2*x + 5 = 17", operation = MathOperation.SOLVE, variable = "x")
        assertEquals("2*x + 5 = 17", valid.expression)
        assertTrue(runCatching { MathSolveRequest("   ") }.isFailure)
        assertTrue(runCatching { MathSolveRequest("x".repeat(MAX_MATH_EXPRESSION_LENGTH + 1)) }.isFailure)
    }

    @Test
    fun solverContractReturnsStructuredStepsAndPropagatesFailure() = runTest {
        val expected = MathSolveResult(
            operation = MathOperation.SIMPLIFY,
            variable = null,
            result = "x + 1",
            latex = "x + 1",
            steps = listOf("Expression: (x^2-1)/(x-1)", "Simplified: x + 1"),
        )
        val okSolver = object : MathSolver {
            override suspend fun solve(request: MathSolveRequest): Result<MathSolveResult> = Result.success(expected)
        }
        assertEquals(expected, okSolver.solve(MathSolveRequest("(x^2-1)/(x-1)", MathOperation.SIMPLIFY)).getOrThrow())
        assertEquals(MathOperation.FACTOR, MathSolveRequest("x^2 - 5*x + 6", MathOperation.FACTOR).operation)
        assertEquals(MathOperation.EXPAND, MathSolveRequest("(x + 2)^2", MathOperation.EXPAND).operation)

        val failSolver = object : MathSolver {
            override suspend fun solve(request: MathSolveRequest): Result<MathSolveResult> =
                Result.failure(IllegalArgumentException("Unsupported syntax"))
        }
        assertTrue(failSolver.solve(MathSolveRequest("1+1")).isFailure)
    }
}
