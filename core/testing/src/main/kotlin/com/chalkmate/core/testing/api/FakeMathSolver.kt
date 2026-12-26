package com.chalkmate.core.testing.api

import com.chalkmate.core.domain.api.MathSolveRequest
import com.chalkmate.core.domain.api.MathSolveResult
import com.chalkmate.core.domain.api.MathSolver

/** Deterministic test fake for [MathSolver] (ADR 0020). */
class FakeMathSolver(
    private var handler: (MathSolveRequest) -> Result<MathSolveResult> = { request ->
        Result.success(
            MathSolveResult(
                operation = request.operation,
                variable = request.variable ?: "x",
                result = "x = 6",
                latex = "x = 6",
                steps = listOf("Equation: ${request.expression}", "Solution: x = 6"),
            ),
        )
    },
) : MathSolver {
    /** All requests passed to [solve], in call order. */
    val recordedRequests: MutableList<MathSolveRequest> = mutableListOf()

    /** Replaces the response behavior for subsequent calls. */
    fun setHandler(next: (MathSolveRequest) -> Result<MathSolveResult>) {
        handler = next
    }

    override suspend fun solve(request: MathSolveRequest): Result<MathSolveResult> {
        recordedRequests.add(request)
        return handler(request)
    }
}
