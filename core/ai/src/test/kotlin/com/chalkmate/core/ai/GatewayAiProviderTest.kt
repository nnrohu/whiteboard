package com.chalkmate.core.ai

import com.chalkmate.core.ai.internal.AgentToolCallParser
import com.chalkmate.core.ai.internal.GatewayAiProvider
import com.chalkmate.core.domain.api.AiErrorKind
import com.chalkmate.core.domain.api.AiRunRequest
import com.chalkmate.core.domain.api.AiStreamEvent
import com.chalkmate.core.domain.api.AiToolCall
import com.chalkmate.core.domain.api.toAiSnapshot
import com.chalkmate.core.model.AssetId
import com.chalkmate.core.model.Board
import com.chalkmate.core.model.BoardId
import com.chalkmate.core.model.Bounds
import com.chalkmate.core.model.Element
import com.chalkmate.core.model.ElementId
import com.chalkmate.core.model.Page
import com.chalkmate.core.model.PageBackground
import com.chalkmate.core.model.PageId
import com.chalkmate.core.model.RunId
import com.chalkmate.core.network.api.GatewayClient
import com.chalkmate.core.network.api.GatewayErrorKind
import com.chalkmate.core.network.api.GatewaySseEvent
import com.chalkmate.core.network.api.GatewayStreamItem
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Test
import java.io.File
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class GatewayAiProviderTest {
    private val fixturesRoot = File("../../contracts/fixtures/agent-tools").takeIf { it.isDirectory }
        ?: File("../contracts/fixtures/agent-tools")

    @Test
    fun `all valid agent-tools contract fixtures parse cleanly`() {
        val validFiles = File(fixturesRoot, "valid").listFiles { f -> f.extension == "json" }.orEmpty()
            .sortedBy { it.name }
        assertTrue(validFiles.size >= 6, "Expected >= 6 valid fixtures under $fixturesRoot")
        validFiles.forEach { file ->
            val parsed = AgentToolCallParser.parse(file.readText())
            assertTrue(
                parsed.isSuccess,
                "Expected valid fixture ${file.name} to parse, got ${parsed.exceptionOrNull()}",
            )
        }
    }

    @Test
    fun `all invalid agent-tools contract fixtures are strictly rejected`() {
        val invalidFiles = File(fixturesRoot, "invalid").listFiles { f -> f.extension == "json" }.orEmpty()
            .sortedBy { it.name }
        assertTrue(invalidFiles.size >= 7, "Expected >= 7 invalid fixtures under $fixturesRoot")
        invalidFiles.forEach { file ->
            val parsed = AgentToolCallParser.parse(file.readText())
            assertTrue(parsed.isFailure, "Expected invalid fixture ${file.name} to fail")
        }
    }

    @Test
    fun `streams valid SSE run and omits raw image bytes`() = runTest {
        val toolJson = File(fixturesRoot, "valid/add_text.json").readText()
        val fakeGateway = FakeGatewayClient(
            isConfigured = true,
            items = listOf(
                GatewayStreamItem.Event(GatewaySseEvent("run_started", """{"runId":"run_abc1"}""")),
                GatewayStreamItem.Event(GatewaySseEvent("status", """{"message":"Drafting..."}""")),
                GatewayStreamItem.Event(GatewaySseEvent("tool_call", toolJson)),
                GatewayStreamItem.Event(GatewaySseEvent("completed", """{"runId":"run_abc1","summary":"Ready"}""")),
            ),
        )
        val provider = GatewayAiProvider(fakeGateway)
        val events = provider.streamRun(sampleRequest()).toList()

        val sentJson = fakeGateway.sentPayloads.single()
        assertFalse(sentJson.contains("a_secret"))
        assertTrue(sentJson.contains("Water cycle diagram"))

        assertEquals(AiStreamEvent.RunStarted(RunId("run_abc1")), events[0])
        assertEquals(AiStreamEvent.Status("Drafting..."), events[1])
        assertTrue((events[2] as AiStreamEvent.ToolCall).call is AiToolCall.AddText)
        assertEquals(AiStreamEvent.Completed(RunId("run_abc1"), "Ready"), events[3])
    }

    @Test
    fun `fails closed on invalid tool call and maps gateway failures`() = runTest {
        val badToolJson = File(fixturesRoot, "invalid/raw_hex_color.json").readText()
        val invalidGateway = FakeGatewayClient(
            isConfigured = true,
            items = listOf(
                GatewayStreamItem.Event(GatewaySseEvent("run_started", """{"runId":"run_bad1"}""")),
                GatewayStreamItem.Event(GatewaySseEvent("tool_call", badToolJson)),
                GatewayStreamItem.Event(GatewaySseEvent("completed", """{"runId":"run_bad1"}""")),
            ),
        )
        val events = GatewayAiProvider(invalidGateway).streamRun(sampleRequest()).toList()
        assertEquals(2, events.size)
        assertEquals(AiErrorKind.INVALID_RESPONSE, (events.last() as AiStreamEvent.Error).kind)

        val quotaGateway = FakeGatewayClient(
            isConfigured = true,
            items = listOf(GatewayStreamItem.Failure(GatewayErrorKind.QUOTA_EXCEEDED, "Daily budget reached")),
        )
        val errEvents = GatewayAiProvider(quotaGateway).streamRun(sampleRequest()).toList()
        assertEquals(AiErrorKind.QUOTA_EXCEEDED, (errEvents.single() as AiStreamEvent.Error).kind)
    }

    @Test
    fun `streams valid v1_1 multi-page draft and rejects forward or duplicate tempPageId`() = runTest {
        val createJson = File(fixturesRoot, "valid/v1_1_create_page_temp_id.json").readText()
        val textJson = File(fixturesRoot, "valid/v1_1_add_text_temp_page_ref.json").readText()
        val okGateway = FakeGatewayClient(
            isConfigured = true,
            items = listOf(
                GatewayStreamItem.Event(GatewaySseEvent("run_started", """{"runId":"run_v11ok"}""")),
                GatewayStreamItem.Event(GatewaySseEvent("tool_call", createJson)),
                GatewayStreamItem.Event(GatewaySseEvent("tool_call", textJson)),
                GatewayStreamItem.Event(GatewaySseEvent("completed", """{"runId":"run_v11ok"}""")),
            ),
        )
        val okEvents = GatewayAiProvider(okGateway).streamRun(sampleRequest()).toList()
        assertEquals(4, okEvents.size)
        assertTrue(okEvents[2] is AiStreamEvent.ToolCall)

        val forwardGateway = FakeGatewayClient(
            isConfigured = true,
            items = listOf(
                GatewayStreamItem.Event(GatewaySseEvent("run_started", """{"runId":"run_fwd"}""")),
                GatewayStreamItem.Event(GatewaySseEvent("tool_call", textJson)),
                GatewayStreamItem.Event(GatewaySseEvent("tool_call", createJson)),
            ),
        )
        val fwdEvents = GatewayAiProvider(forwardGateway).streamRun(sampleRequest()).toList()
        assertEquals(AiErrorKind.INVALID_RESPONSE, (fwdEvents.last() as AiStreamEvent.Error).kind)

        val duplicateGateway = FakeGatewayClient(
            isConfigured = true,
            items = listOf(
                GatewayStreamItem.Event(GatewaySseEvent("run_started", """{"runId":"run_dup"}""")),
                GatewayStreamItem.Event(GatewaySseEvent("tool_call", createJson)),
                GatewayStreamItem.Event(GatewaySseEvent("tool_call", createJson)),
            ),
        )
        val dupEvents = GatewayAiProvider(duplicateGateway).streamRun(sampleRequest()).toList()
        assertEquals(AiErrorKind.INVALID_RESPONSE, (dupEvents.last() as AiStreamEvent.Error).kind)
    }

    private fun sampleRequest(): AiRunRequest {
        val boardId = BoardId("b_board01")
        val pageId = PageId("p_01page")
        val board = Board(
            id = boardId,
            title = "Science",
            pages = listOf(
                Page(
                    id = pageId,
                    background = PageBackground.PLAIN,
                    elements = listOf(
                        Element.Image(
                            id = ElementId("e_img01"),
                            bounds = Bounds(10.0, 10.0, 100.0, 100.0),
                            assetId = AssetId("a_secret"),
                            alt = "Water cycle diagram",
                        ),
                    ),
                ),
            ),
        )
        return AiRunRequest(boardId, pageId, "Explain the water cycle", board.toAiSnapshot(pageId))
    }

    private class FakeGatewayClient(override val isConfigured: Boolean, private val items: List<GatewayStreamItem>) :
        GatewayClient {
        val sentPayloads = mutableListOf<String>()
        override fun streamAgentRun(requestJson: String): Flow<GatewayStreamItem> {
            sentPayloads.add(requestJson)
            return flowOf(*items.toTypedArray())
        }
    }
}
