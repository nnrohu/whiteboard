package com.chalkmate.core.testing.api

import com.chalkmate.core.domain.api.GatewayHealthChecker
import com.chalkmate.core.domain.api.GatewayHealthResult

/** Deterministic in-memory fake for [GatewayHealthChecker] (`S21-03`, ADR 0021). */
class FakeGatewayHealthChecker(
    var nextResult: GatewayHealthResult = GatewayHealthResult.Ok(provider = "gemini", schemaVersion = "1.1"),
) : GatewayHealthChecker {
    /** Every URL passed to [checkHealth], in call order. */
    val checkedUrls: MutableList<String> = mutableListOf()

    override suspend fun checkHealth(rawUrl: String): GatewayHealthResult {
        checkedUrls.add(rawUrl)
        return nextResult
    }
}
