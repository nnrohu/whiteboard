package com.chalkmate.core.network.api

/** Input payload for `POST /v1/tools/math/solve` (`S22-02`, ADR 0020). */
data class GatewayMathRequest(val expression: String, val operation: String, val variable: String? = null)

/** Deterministic symbolic output returned by `POST /v1/tools/math/solve` (`S22-02`, ADR 0020). */
data class GatewayMathResponse(
    val operation: String,
    val variable: String?,
    val result: String,
    val latex: String,
    val steps: List<String>,
)

/** Outcome of calling `POST <baseUrl>/v1/tools/math/solve`. */
sealed interface GatewayMathStatus {
    data class Ok(val response: GatewayMathResponse) : GatewayMathStatus
    data class Error(val kind: GatewayErrorKind, val message: String) : GatewayMathStatus
}

/** HTTP client for deterministic backend math solving owned by `core:network` (ADR 0003, ADR 0020). */
fun interface GatewayMathClient {
    suspend fun solve(request: GatewayMathRequest): GatewayMathStatus
}
