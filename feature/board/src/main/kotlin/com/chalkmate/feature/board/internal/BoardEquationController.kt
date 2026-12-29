package com.chalkmate.feature.board.internal

import com.chalkmate.core.domain.api.AddEquationUseCase
import com.chalkmate.core.domain.api.InsertSolvedStepsUseCase
import com.chalkmate.core.domain.api.MAX_MATH_EXPRESSION_LENGTH
import com.chalkmate.core.domain.api.MathOperation
import com.chalkmate.core.domain.api.MathSolveRequest
import com.chalkmate.core.domain.api.MathSolver
import com.chalkmate.core.domain.api.SolvedStepsInsertRequest
import com.chalkmate.core.domain.api.UpdateEquationUseCase
import com.chalkmate.core.model.BoardId
import com.chalkmate.core.model.Bounds
import com.chalkmate.core.model.ColorToken
import com.chalkmate.core.model.ElementId
import com.chalkmate.core.model.Page
import com.chalkmate.core.model.PageId
import com.chalkmate.core.model.TextFont
import com.chalkmate.core.model.TextStyle
import com.chalkmate.core.model.UndoRedoHistory
import com.chalkmate.core.model.Viewport
import com.chalkmate.feature.board.api.EquationSolverUiState
import kotlinx.coroutines.CancellationException

private const val DEFAULT_EQUATION_BOX_WIDTH = 520.0
private const val DEFAULT_EQUATION_BOX_HEIGHT = 140.0
private const val HALF_DIVISOR = 2.0

/** Ephemeral dialog state and command runner for offline `Element.Equation` blocks (`EQ1`) and SymPy (`S22-04`). */
internal class BoardEquationController {
    var pendingInsertBounds: Bounds? = null
        private set

    var pendingInitialLatex: String = ""
        private set

    var editingElementId: ElementId? = null
        private set

    var solverState: EquationSolverUiState = EquationSolverUiState()
        private set

    fun openCreator(viewport: Viewport) {
        editingElementId = null
        pendingInitialLatex = ""
        pendingInsertBounds = computeEquationInsertBounds(viewport)
        solverState = EquationSolverUiState()
    }

    /** Opens the Equation dialog pre-filled with [initialLatex] without sending any network request (`S25-07`). */
    fun openCreatorWithPrefill(viewport: Viewport, initialLatex: String) {
        editingElementId = null
        pendingInitialLatex = initialLatex
        pendingInsertBounds = computeEquationInsertBounds(viewport)
        solverState = EquationSolverUiState()
    }

    fun openEditor(elementId: ElementId) {
        pendingInsertBounds = null
        pendingInitialLatex = ""
        editingElementId = elementId
        solverState = EquationSolverUiState()
    }

    fun dismissDialog() {
        pendingInsertBounds = null
        pendingInitialLatex = ""
        editingElementId = null
        solverState = EquationSolverUiState()
    }

    fun selectSolverOperation(operation: MathOperation) {
        solverState = solverState.copy(operation = operation, result = null, errorMessage = null)
    }

    fun clearSolverFeedback() {
        if (solverState.result != null || solverState.errorMessage != null) {
            solverState = solverState.copy(result = null, errorMessage = null)
        }
    }

    suspend fun solve(mathSolver: MathSolver?, rawLatex: String, onStateChanged: () -> Unit) {
        val trimmed = rawLatex.trim()
        val error = when {
            trimmed.isEmpty() || trimmed.length > MAX_MATH_EXPRESSION_LENGTH ->
                "Enter 1 to $MAX_MATH_EXPRESSION_LENGTH characters for the math solver."

            mathSolver == null ->
                "Math solver requires a configured gateway URL in Settings."

            solverState.isSolving -> return

            else -> null
        }
        if (error != null) {
            solverState = solverState.copy(isSolving = false, result = null, errorMessage = error)
            onStateChanged()
            return
        }
        val solver = requireNotNull(mathSolver)
        solverState = solverState.copy(isSolving = true, result = null, errorMessage = null)
        onStateChanged()
        val outcome = try {
            solver.solve(MathSolveRequest(expression = trimmed, operation = solverState.operation))
        } catch (exc: CancellationException) {
            solverState = solverState.copy(isSolving = false)
            throw exc
        }
        solverState = outcome.fold(
            onSuccess = { res -> solverState.copy(isSolving = false, result = res, errorMessage = null) },
            onFailure = { err ->
                solverState.copy(
                    isSolving = false,
                    result = null,
                    errorMessage = err.message ?: "Could not solve this expression.",
                )
            },
        )
        onStateChanged()
    }

    @Suppress("LongParameterList")
    suspend fun insertSolvedSteps(
        insertSolvedSteps: InsertSolvedStepsUseCase?,
        boardId: BoardId,
        pageId: PageId,
        color: ColorToken,
        size: Double,
        snapshot: UndoRedoHistory.Snapshot?,
        awaitNext: suspend () -> Unit,
    ) {
        val result = solverState.result
        val useCase = insertSolvedSteps
        val page = snapshot?.board?.pages?.firstOrNull { it.id == pageId }
        if (result == null || useCase == null || page == null) return
        val anchor = pendingInsertBounds
            ?: page.elements.firstOrNull { it.id == editingElementId }?.bounds
            ?: computeEquationInsertBounds(Viewport.FIT)
        useCase(
            SolvedStepsInsertRequest(
                boardId = boardId,
                pageId = pageId,
                anchorBounds = anchor,
                result = result,
                color = color,
                equationSize = size,
            ),
        )
        dismissDialog()
        awaitNext()
    }

    fun pruneMissingTarget(snapshot: UndoRedoHistory.Snapshot, pageId: PageId?) {
        val id = editingElementId ?: return
        val exists = snapshot.board.pages.firstOrNull { it.id == pageId }?.elements?.any { it.id == id } == true
        if (!exists) {
            editingElementId = null
            solverState = EquationSolverUiState()
        }
    }

    @Suppress("LongParameterList")
    suspend fun saveEquation(
        addEquation: AddEquationUseCase?,
        updateEquation: UpdateEquationUseCase?,
        boardId: BoardId,
        pageId: PageId,
        rawLatex: String,
        color: ColorToken,
        size: Double,
        snapshot: UndoRedoHistory.Snapshot?,
        awaitNext: suspend () -> Unit,
    ) {
        val editingId = editingElementId
        val insertBounds = pendingInsertBounds
        if (snapshot?.board?.pages?.none { it.id == pageId } == true) return
        if (editingId != null && updateEquation != null) {
            val updated = updateEquation(boardId, pageId, editingId, rawLatex, TextStyle(TextFont.PRINT, color, size))
            dismissDialog()
            if (updated != null) awaitNext()
        } else if (insertBounds != null && addEquation != null) {
            addEquation(boardId, pageId, insertBounds, rawLatex, color, size)
            dismissDialog()
            awaitNext()
        }
    }
}

internal fun computeEquationInsertBounds(viewport: Viewport): Bounds {
    val safeZoom = viewport.zoom.coerceAtLeast(1.0)
    val visibleW = Page.WIDTH / safeZoom
    val visibleH = Page.HEIGHT / safeZoom
    val centerX = viewport.originX + visibleW / HALF_DIVISOR
    val centerY = viewport.originY + visibleH / HALF_DIVISOR
    val left = (centerX - DEFAULT_EQUATION_BOX_WIDTH / HALF_DIVISOR)
        .coerceIn(0.0, Page.WIDTH - DEFAULT_EQUATION_BOX_WIDTH)
    val top = (centerY - DEFAULT_EQUATION_BOX_HEIGHT / HALF_DIVISOR)
        .coerceIn(0.0, Page.HEIGHT - DEFAULT_EQUATION_BOX_HEIGHT)
    return Bounds(x = left, y = top, w = DEFAULT_EQUATION_BOX_WIDTH, h = DEFAULT_EQUATION_BOX_HEIGHT)
}
