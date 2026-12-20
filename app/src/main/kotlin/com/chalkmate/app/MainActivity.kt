package com.chalkmate.app

import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.FullyDrawnReporter
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.chalkmate.core.designsystem.ChalkmateTheme
import com.chalkmate.core.domain.api.IdGenerator
import com.chalkmate.feature.board.api.BoardRoute
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

/**
 * Single activity launching straight onto the wired board screen (`S1-19`, `ADR 0007`).
 */
@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    @Inject
    internal lateinit var idGenerator: IdGenerator

    override val fullyDrawnReporter: FullyDrawnReporter by lazy {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) {
            lateinit var executor: AttachedDrawExecutor
            val host = WindowDecorDrawHost(
                window = window,
                lifecycle = lifecycle,
                onDestroyed = { executor.clear() },
            )
            executor = AttachedDrawExecutor(host)
            FullyDrawnReporter(executor) { reportFullyDrawn() }
        } else {
            super.fullyDrawnReporter
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            ChalkmateTheme {
                BoardRoute { slotState ->
                    BoardInkPageSlot(
                        slotState = slotState,
                        idGenerator = idGenerator,
                    )
                }
            }
        }
    }
}
