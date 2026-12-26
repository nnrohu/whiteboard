package com.chalkmate.core.ai.internal

import com.chalkmate.core.domain.api.AiErrorKind
import com.chalkmate.core.domain.api.AiPageTarget
import com.chalkmate.core.domain.api.AiProvider
import com.chalkmate.core.domain.api.AiRunRequest
import com.chalkmate.core.domain.api.AiStreamEvent
import com.chalkmate.core.domain.api.AiToolCall
import com.chalkmate.core.domain.api.TempPageId
import com.chalkmate.core.domain.api.pageTargetOrNull
import com.chalkmate.core.model.PageId
import com.chalkmate.core.model.RunId
import com.chalkmate.core.network.api.GatewayClient
import com.chalkmate.core.network.api.GatewayErrorKind
import com.chalkmate.core.network.api.GatewaySseEvent
import com.chalkmate.core.network.api.GatewayStreamItem
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonObject
import javax.inject.Inject

/**
 * [AiProvider] implementation reaching `backend/agent-gateway` strictly via [GatewayClient]
 * (ADR 0003, ADR 0017). Validates every untrusted tool call before surfacing it to the UI.
 */
internal class GatewayAiProvider @Inject constructor(private val gatewayClient: GatewayClient) : AiProvider {
    private val json = Json { ignoreUnknownKeys = true }

    override val isConfigured: Boolean
        get() = gatewayClient.isConfigured

    override fun streamRun(request: AiRunRequest): Flow<AiStreamEvent> = flow {
        val payload = AgentRequestSerializer.encode(request)
        val knownPageIds = request.snapshot.pages.mapTo(mutableSetOf()) { it.pageId }
        val declaredTempPages = mutableSetOf<TempPageId>()
        var failed = false
        gatewayClient.streamAgentRun(payload).collect { item ->
            if (failed) return@collect
            when (item) {
                is GatewayStreamItem.Failure -> {
                    failed = true
                    emit(AiStreamEvent.Error(item.kind.toAiErrorKind(), item.message))
                }

                is GatewayStreamItem.Event -> {
                    val mapped = mapSseEvent(item.sse, knownPageIds, declaredTempPages)
                    if (mapped != null) {
                        if (mapped is AiStreamEvent.Error) failed = true
                        emit(mapped)
                    }
                }
            }
        }
    }

    private fun mapSseEvent(
        sse: GatewaySseEvent,
        knownPageIds: Set<PageId>,
        declaredTempPages: MutableSet<TempPageId>,
    ): AiStreamEvent? = when (sse.event) {
        "run_started" -> parseRunStarted(sse.data)

        "status" -> parseStatus(sse.data)

        "tool_call" -> AgentToolCallParser.parse(sse.data).fold(
            onSuccess = { call -> validateAndRegisterToolCall(call, knownPageIds, declaredTempPages) },
            onFailure = { exc ->
                AiStreamEvent.Error(
                    AiErrorKind.INVALID_RESPONSE,
                    exc.message ?: "Received invalid tool call from gateway.",
                )
            },
        )

        "completed" -> parseCompleted(sse.data)

        "error" -> parseError(sse.data)

        else -> null
    }

    private fun validateAndRegisterToolCall(
        call: AiToolCall,
        knownPageIds: Set<PageId>,
        declaredTempPages: MutableSet<TempPageId>,
    ): AiStreamEvent {
        val error = when (call) {
            is AiToolCall.CreatePage -> {
                val tempId = call.tempPageId
                if (tempId != null && !declaredTempPages.add(tempId)) {
                    "Duplicate tempPageId '${tempId.value}' in gateway stream."
                } else {
                    null
                }
            }

            else -> when (val target = call.pageTargetOrNull) {
                is AiPageTarget.Existing -> if (target.pageId !in knownPageIds) {
                    "Tool call references unknown pageId '${target.pageId.value}'."
                } else {
                    null
                }

                is AiPageTarget.Temp -> if (target.tempPageId !in declaredTempPages) {
                    "Tool call references undeclared or forward tempPageId '${target.tempPageId.value}'."
                } else {
                    null
                }

                null -> null
            }
        }
        return if (error != null) {
            AiStreamEvent.Error(AiErrorKind.INVALID_RESPONSE, error)
        } else {
            AiStreamEvent.ToolCall(call)
        }
    }

    private fun parseRunStarted(data: String): AiStreamEvent = runCatching {
        val id = json.parseToJsonElement(data).jsonObject.stringField("runId")
            ?: error("Missing runId")
        AiStreamEvent.RunStarted(RunId(id))
    }.getOrElse {
        AiStreamEvent.Error(AiErrorKind.INVALID_RESPONSE, "Malformed run_started event.")
    }

    private fun parseStatus(data: String): AiStreamEvent? = runCatching {
        val msg = json.parseToJsonElement(data).jsonObject.stringField("message") ?: return null
        AiStreamEvent.Status(msg)
    }.getOrNull()

    private fun parseCompleted(data: String): AiStreamEvent = runCatching {
        val obj = json.parseToJsonElement(data).jsonObject
        val id = obj.stringField("runId") ?: error("Missing runId")
        AiStreamEvent.Completed(RunId(id), obj.stringField("summary"))
    }.getOrElse {
        AiStreamEvent.Error(AiErrorKind.INVALID_RESPONSE, "Malformed completed event.")
    }

    private fun parseError(data: String): AiStreamEvent = runCatching {
        val obj = json.parseToJsonElement(data).jsonObject
        val kind = when (obj.stringField("kind")) {
            "rate_limited" -> AiErrorKind.RATE_LIMITED
            "quota_exceeded" -> AiErrorKind.QUOTA_EXCEEDED
            "invalid_response" -> AiErrorKind.INVALID_RESPONSE
            "unauthorized" -> AiErrorKind.UNAUTHORIZED
            "timeout" -> AiErrorKind.TIMEOUT
            else -> AiErrorKind.SERVER_ERROR
        }
        AiStreamEvent.Error(kind, obj.stringField("message") ?: "Autopilot failed.")
    }.getOrElse {
        AiStreamEvent.Error(AiErrorKind.SERVER_ERROR, "Autopilot failed.")
    }

    private fun kotlinx.serialization.json.JsonObject.stringField(key: String): String? =
        (this[key] as? JsonPrimitive)?.takeIf { it.isString }?.content

    private fun GatewayErrorKind.toAiErrorKind(): AiErrorKind = when (this) {
        GatewayErrorKind.OFFLINE -> AiErrorKind.OFFLINE
        GatewayErrorKind.UNCONFIGURED -> AiErrorKind.UNCONFIGURED
        GatewayErrorKind.UNAUTHORIZED -> AiErrorKind.UNAUTHORIZED
        GatewayErrorKind.RATE_LIMITED -> AiErrorKind.RATE_LIMITED
        GatewayErrorKind.QUOTA_EXCEEDED -> AiErrorKind.QUOTA_EXCEEDED
        GatewayErrorKind.PAYLOAD_TOO_LARGE -> AiErrorKind.INVALID_RESPONSE
        GatewayErrorKind.INVALID_RESPONSE -> AiErrorKind.INVALID_RESPONSE
        GatewayErrorKind.TIMEOUT -> AiErrorKind.TIMEOUT
        GatewayErrorKind.SERVER_ERROR -> AiErrorKind.SERVER_ERROR
        GatewayErrorKind.CANCELLED -> AiErrorKind.CANCELLED
    }
}
