package com.chalkmate.feature.board.internal

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.chalkmate.core.domain.api.CalculatorState
import com.chalkmate.core.domain.api.GraphPlotterState
import com.chalkmate.feature.board.api.BoardStemToolsActions
import com.chalkmate.feature.board.api.BoardUiState
import com.chalkmate.feature.board.api.BoardViewModel

/** Ephemeral UI state controller for the offline Graph Plotter and Scientific Calculator (`S25-07`). */
internal class BoardStemToolsController {
    var isGraphPlotterOpen: Boolean = false
        private set

    var graphPlotter: GraphPlotterState = GraphPlotterState()
        private set

    var isCalculatorOpen: Boolean = false
        private set

    var calculator: CalculatorState = CalculatorState()
        private set

    fun openGraphPlotter() {
        isGraphPlotterOpen = true
    }

    fun updateGraph(state: GraphPlotterState) {
        graphPlotter = state
    }

    fun closeGraphPlotter() {
        isGraphPlotterOpen = false
    }

    fun openCalculator() {
        isCalculatorOpen = true
    }

    fun updateCalculator(state: CalculatorState) {
        calculator = state
    }

    fun closeCalculator() {
        isCalculatorOpen = false
    }

    fun closeAll() {
        isGraphPlotterOpen = false
        isCalculatorOpen = false
    }
}

internal fun BoardViewModel.asStemToolsActions(): BoardStemToolsActions = BoardStemToolsActions(
    onOpenGraphPlotter = ::onOpenGraphPlotter,
    onGraphStateChange = ::onGraphPlotterStateChange,
    onInsertGraph = ::onInsertGraphPlot,
    onSolveGraphWithSymPy = ::onSolveGraphWithSymPy,
    onCloseGraphPlotter = ::onCloseGraphPlotter,
    onOpenCalculator = ::onOpenCalculator,
    onCalculatorStateChange = ::onCalculatorStateChange,
    onInsertCalculatorResult = ::onInsertCalculatorResult,
    onCloseCalculator = ::onCloseCalculator,
)

@Composable
internal fun BoardGraphPlotterSlot(uiState: BoardUiState, actions: BoardStemToolsActions) {
    if (uiState.isReady && !uiState.isCorrupt && uiState.isGraphPlotterOpen) {
        GraphPlotterDialog(
            state = uiState.graphPlotter,
            onStateChange = actions.onGraphStateChange,
            onInsertGraph = actions.onInsertGraph,
            onSolveWithSymPy = actions.onSolveGraphWithSymPy,
            onDismiss = actions.onCloseGraphPlotter,
        )
    }
}

@Composable
internal fun BoardFloatingCalculatorSlot(
    uiState: BoardUiState,
    isFloating: Boolean,
    actions: BoardStemToolsActions,
    modifier: Modifier = Modifier,
) {
    if (uiState.isReady && !uiState.isCorrupt && uiState.isCalculatorOpen) {
        FloatingCalculatorCard(
            state = uiState.calculator,
            isFloating = isFloating,
            onStateChange = actions.onCalculatorStateChange,
            onInsertResult = actions.onInsertCalculatorResult,
            onDismiss = actions.onCloseCalculator,
            modifier = modifier,
        )
    }
}
