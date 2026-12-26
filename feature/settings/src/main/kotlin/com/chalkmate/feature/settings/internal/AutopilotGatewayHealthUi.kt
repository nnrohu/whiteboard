package com.chalkmate.feature.settings.internal

/** Read-only UI snapshot of the last `/healthz` check for the Autopilot gateway card (`S21-04`, ADR 0021). */
internal data class AutopilotGatewayHealthUi(
    val isChecking: Boolean = false,
    val provider: String? = null,
    val schemaVersion: String? = null,
    val errorMessage: String? = null,
)
