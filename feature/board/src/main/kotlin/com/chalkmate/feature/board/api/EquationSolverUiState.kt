package com.chalkmate.feature.board.api

import androidx.compose.runtime.Immutable
import com.chalkmate.core.domain.api.MathOperation
import com.chalkmate.core.domain.api.MathSolveResult

/** Immutable UI state for the optional SymPy solver section inside the Equation dialog (`S22-04`). */
@Immutable
data class EquationSolverUiState(
    val operation: MathOperation = MathOperation.SOLVE,
    val isSolving: Boolean = false,
    val result: MathSolveResult? = null,
    val errorMessage: String? = null,
)
