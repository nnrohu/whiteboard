package com.chalkmate.core.domain.api

/** Maximum math expression length accepted by the backend SymPy solver (ADR 0020). */
const val MAX_MATH_EXPRESSION_LENGTH: Int = 200

/** Symbolic operations supported by [MathSolver] and `backend/tools/` (ADR 0020). */
enum class MathOperation {
    EVALUATE,
    SIMPLIFY,
    FACTOR,
    EXPAND,
    SOLVE,
    DIFFERENTIATE,
    INTEGRATE,
}

/** Input passed to [MathSolver.solve]. */
data class MathSolveRequest(
    val expression: String,
    val operation: MathOperation = MathOperation.SOLVE,
    val variable: String? = null,
) {
    init {
        require(expression.isNotBlank()) { "Math expression must not be blank." }
        require(expression.length <= MAX_MATH_EXPRESSION_LENGTH) {
            "Math expression exceeds $MAX_MATH_EXPRESSION_LENGTH characters."
        }
    }
}

/** Deterministic symbolic output returned by [MathSolver.solve]. */
data class MathSolveResult(
    val operation: MathOperation,
    val variable: String?,
    val result: String,
    val latex: String,
    val steps: List<String>,
)

/**
 * Pure-Kotlin port for deterministic symbolic math solving (`docs/architecture.md`, ADR 0020).
 * Backed on the server by `backend/tools/` (`POST /v1/tools/math/solve`).
 */
interface MathSolver {
    /** Solves [request] deterministically, returning [Result.failure] on invalid input or network failure. */
    suspend fun solve(request: MathSolveRequest): Result<MathSolveResult>
}
