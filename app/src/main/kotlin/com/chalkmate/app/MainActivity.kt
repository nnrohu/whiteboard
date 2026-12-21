package com.chalkmate.app

import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.FullyDrawnReporter
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.chalkmate.app.navigation.ChalkmateNavHost
import com.chalkmate.core.designsystem.ChalkmateTheme
import com.chalkmate.core.domain.api.IdGenerator
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

/**
 * Single activity hosting the Navigation 3 graph between `feature:home` and `feature:board`
 * (`S1-19`, `S3-12`, `ADR 0007`).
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
                ChalkmateNavHost(idGenerator = idGenerator)
            }
        }
    }
}
