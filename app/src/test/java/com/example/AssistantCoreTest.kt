package com.example

import com.example.assistant.AssistantAppMeta
import com.example.assistant.AssistantCapability
import com.example.assistant.AssistantConfig
import com.example.assistant.AssistantHandlers
import com.example.assistant.AssistantLaunchPolicy
import com.example.assistant.AssistantOrchestrator
import com.example.assistant.AssistantSettings
import com.example.assistant.AssistantToolScope
import com.example.assistant.AssistantWebPolicy
import com.example.assistant.ExternalLaunchRequest
import com.example.assistant.FuzzyCapabilityMatcher
import com.example.assistant.OpenAiCompatibleAssistantClient
import com.example.assistant.ParsedToolCall
import com.example.assistant.ResponseNormalizer
import com.example.assistant.ScopeDecision
import com.example.assistant.ScopeGuard
import com.example.assistant.SourceCitation
import com.example.assistant.StreamingPrefixGuard
import com.example.assistant.ToolActionType
import com.example.assistant.ToolExecutionResult
import com.example.assistant.ToolProtocolParser
import com.example.assistant.ToolStability
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AssistantCoreTest {

    private fun dummyHandlers() = object : AssistantHandlers {
        override suspend fun executeTool(call: ParsedToolCall, capability: AssistantCapability) =
            ToolExecutionResult(call.id, call.name, true, "ok")
        override suspend fun launchExternal(request: ExternalLaunchRequest) = Result.success("opened")
        override suspend fun webSearch(query: String, policy: AssistantWebPolicy) =
            Result.success("summary" to listOf(SourceCitation("Doc", "https://example.com")))
        override fun buildLiveContextSnapshot() = "snapshot"
    }

    @Test
    fun reuseWithTwoDifferentVirtualManifestsRequiresZeroCoreChanges() {
        val travelConfig = AssistantConfig(
            appMeta = AssistantAppMeta("Wander", "旅途小助", "行程与景点助手", "擅长规划旅行", listOf("查机票")),
            manifest = listOf(
                AssistantCapability("search_flight", "查询航班", "搜索航线与票价", listOf("机票"), "北京到东京"),
                AssistantCapability("open_map", "打开地图", "跳转导航", scope = AssistantToolScope.EXTERNAL_LAUNCH, actionType = ToolActionType.EXTERNAL_LAUNCH),
            ),
            handlers = dummyHandlers(),
        )
        val notesConfig = AssistantConfig(
            appMeta = AssistantAppMeta("Folio", "笔记助手", "快速整理灵感", "擅长总结笔记", listOf("总结周记")),
            manifest = listOf(
                AssistantCapability("create_note", "新建笔记", "创建一条笔记", listOf("记事"), "购物清单", actionType = ToolActionType.WRITE, requiresConfirmation = true),
                AssistantCapability("web_lookup", "百科检索", "联网查资料", scope = AssistantToolScope.WEB, actionType = ToolActionType.WEB_SEARCH),
            ),
            handlers = dummyHandlers(),
        )

        val travelPrompt = AssistantOrchestrator(travelConfig).buildSystemPrompt("东京")
        val notesPrompt = AssistantOrchestrator(notesConfig).buildSystemPrompt("3条待办")

        assertTrue(travelPrompt.contains("search_flight"))
        assertFalse(travelPrompt.contains("create_note"))
        assertTrue(notesPrompt.contains("create_note"))
        assertFalse(notesPrompt.contains("search_flight"))
        assertFalse(travelPrompt.contains("IronPulse"))
        assertFalse(notesPrompt.contains("IronPulse"))
    }

    @Test
    fun antiLeakage_case1_rawJsonToolCall() {
        val raw = """{"tool_calls":[{"name":"add_workout","params":{"title":"卧推","durationMinutes":"45"}}]}"""
        val parsed = ToolProtocolParser.parse(raw)
        assertEquals(1, parsed.toolCalls.size)
        assertEquals("add_workout", parsed.toolCalls[0].name)
        assertEquals("卧推", parsed.toolCalls[0].params["title"])
        assertFalse(ResponseNormalizer.containsProtocolLeak(parsed.visibleText))
    }

    @Test
    fun antiLeakage_case2_fencedCodeBlockToolCall() {
        val raw = """
            ```json
            {"tool_calls":[{"name":"list_meals","params":{"dateKey":"2026-12-29"}}]}
            ```
        """.trimIndent()
        val parsed = ToolProtocolParser.parse(raw)
        assertEquals(1, parsed.toolCalls.size)
        assertEquals("list_meals", parsed.toolCalls[0].name)
        assertFalse(ResponseNormalizer.containsProtocolLeak(parsed.visibleText))
    }

    @Test
    fun antiLeakage_case3_mixedTextAndToolCall() {
        val raw = """好的，我来帮你记录！{"tool_calls":[{"name":"log_weight","params":{"weightKg":"72.1"}}]}"""
        val parsed = ToolProtocolParser.parse(raw)
        assertEquals(1, parsed.toolCalls.size)
        assertTrue(parsed.visibleText.contains("好的，我来帮你记录"))
        assertFalse(ResponseNormalizer.containsProtocolLeak(parsed.visibleText))
    }

    @Test
    fun antiLeakage_case4_truncatedMalformedToolCall() {
        val raw = """正在处理{"tool_calls":[{"name":"get_today_sum"""
        val parsed = ToolProtocolParser.parse(raw)
        assertTrue(parsed.hadMalformedProtocol)
        assertTrue(parsed.toolCalls.isEmpty())
        assertFalse(ResponseNormalizer.containsProtocolLeak(parsed.visibleText))

        val normalized = ResponseNormalizer.normalize(parsed, emptyList(), allowReadOnlyMalformedRetry = true, retryAlreadyAttempted = false)
        assertTrue(normalized.shouldRetryReadOnlyMalformed)
        assertFalse(ResponseNormalizer.containsProtocolLeak(normalized.displayText))
    }

    @Test
    fun antiLeakage_case5_thinkTagsAndWriteNoReplay() {
        val raw = """<think>内部推理 {"tool_calls":[{"name":"delete_workout"}]}</think>已收到你的请求。"""
        val parsed = ToolProtocolParser.parse(raw)
        assertEquals("已收到你的请求。", parsed.visibleText)
        assertFalse(ResponseNormalizer.containsProtocolLeak(parsed.visibleText))

        val writeCap = AssistantCapability("delete_workout", "删除", "删除训练", actionType = ToolActionType.WRITE)
        val writeParse = ToolProtocolParser.parse("""{"tool_calls":[{"name":"delete_workout","params":{"title":"测试"}}]}""")
        val normalized = ResponseNormalizer.normalize(writeParse, listOf(writeCap), allowReadOnlyMalformedRetry = true, retryAlreadyAttempted = false)
        assertFalse(normalized.shouldRetryReadOnlyMalformed)
    }

    @Test
    fun antiLeakage_case6_streamingPrefixGuardSuppressesPartialFragments() {
        val guard = StreamingPrefixGuard()
        assertEquals("", guard.append("{"))
        assertEquals("", guard.append("\"tool"))
        assertEquals("", guard.append("_calls\":[{\"name\":\"get_today_summary\"}]}"))
        assertTrue(guard.isHolding())

        val guard2 = StreamingPrefixGuard()
        assertEquals("我来查一下", guard2.append("我来查一下"))
        val after = guard2.append("{\"tool_calls\":[{\"name\":\"list_meals\"}]}")
        assertFalse(ResponseNormalizer.containsProtocolLeak(after))
        assertEquals("我来查一下", after)
    }

    @Test
    fun scopeGuardEnforcesWebRateLimitExternalAllowlistAndHighRiskBlock() {
        val guard = ScopeGuard()
        val settings = AssistantSettings()
        val webCap = AssistantCapability("web_search", "联网", "检索", scope = AssistantToolScope.WEB, actionType = ToolActionType.WEB_SEARCH)
        val webPolicy = AssistantWebPolicy(enabled = true, maxRequestsPerMinute = 2)

        assertTrue(guard.evaluate(ParsedToolCall("1", "web_search", mapOf("query" to "protein")), webCap, webPolicy, AssistantLaunchPolicy(), settings, 1000L) is ScopeDecision.Allowed)
        assertTrue(guard.evaluate(ParsedToolCall("2", "web_search", mapOf("query" to "creatine")), webCap, webPolicy, AssistantLaunchPolicy(), settings, 2000L) is ScopeDecision.Allowed)
        assertTrue(guard.evaluate(ParsedToolCall("3", "web_search", mapOf("query" to "sleep")), webCap, webPolicy, AssistantLaunchPolicy(), settings, 3000L) is ScopeDecision.Blocked)

        val extCap = AssistantCapability("open_ext", "外部", "打开网页", scope = AssistantToolScope.EXTERNAL_LAUNCH, actionType = ToolActionType.EXTERNAL_LAUNCH)
        assertTrue(guard.evaluate(ParsedToolCall("4", "open_ext", mapOf("uri" to "https://example.com")), extCap, webPolicy, AssistantLaunchPolicy(), settings) is ScopeDecision.RequiresConfirmation)
        assertTrue(guard.evaluate(ParsedToolCall("5", "open_ext", mapOf("uri" to "javascript:alert(1)")), extCap, webPolicy, AssistantLaunchPolicy(), settings) is ScopeDecision.Blocked)

        assertTrue(guard.evaluate(ParsedToolCall("6", "pay_order", mapOf("amount" to "99")), null, webPolicy, AssistantLaunchPolicy(), settings) is ScopeDecision.Blocked)
        assertTrue(guard.evaluate(ParsedToolCall("7", "send_email", mapOf("to" to "a@b.com")), null, webPolicy, AssistantLaunchPolicy(), settings) is ScopeDecision.Blocked)

        val expCap = AssistantCapability("beta_tool", "测试能力", "未稳定", stability = ToolStability.EXPERIMENTAL)
        assertTrue(guard.evaluate(ParsedToolCall("8", "beta_tool", emptyMap()), expCap, webPolicy, AssistantLaunchPolicy(), settings) is ScopeDecision.Blocked)
    }

    @Test
    fun fuzzyCapabilityMatcherRespectsLimitAndReturnsEmptyOnZeroHits() {
        val caps = (1..8).map { i ->
            AssistantCapability("cap_$i", "训练动作 $i", "记录力量组数 $i", listOf("健身$i"))
        }
        assertTrue(FuzzyCapabilityMatcher.match("", caps).isEmpty())
        assertTrue(FuzzyCapabilityMatcher.match("完全不存在的词xyz", caps).isEmpty())
        val hits = FuzzyCapabilityMatcher.match("训练", caps, limit = 5)
        assertEquals(5, hits.size)
    }

    @Test
    fun orchestratorCapsStepsAndMergesCitationsAndDeduplicatesWrites() {
        val config = AssistantConfig(
            appMeta = AssistantAppMeta("Test", "Bot", "Sub", "Prompt", emptyList()),
            manifest = listOf(
                AssistantCapability("write_item", "写入", "新增", actionType = ToolActionType.WRITE),
            ),
            handlers = dummyHandlers(),
        )
        val orch = AssistantOrchestrator(config)
        assertEquals(3, orch.maxSteps())

        val merged = orch.mergeCitations(
            listOf(SourceCitation("A", "https://a.com")),
            listOf(SourceCitation("A dup", "https://a.com"), SourceCitation("B", "https://b.com")),
        )
        assertEquals(2, merged.size)

        val cap = config.manifest.first()
        val call = ParsedToolCall("1", "write_item", mapOf("k" to "v"), idempotencyKey = "write_item:k=v")
        assertFalse(orch.isDuplicateWrite(call, cap))
        orch.markExecuted(call, cap)
        assertTrue(orch.isDuplicateWrite(call, cap))
    }

    @Test
    fun openAiSseParserSuppressesReasoningContentAndExtractsContent() {
        val reasoningOnly = """{"choices":[{"delta":{"reasoning_content":"secret think"}}]}"""
        assertEquals("", OpenAiCompatibleAssistantClient.parseSseDeltaContent(reasoningOnly))

        val normalChunk = """{"choices":[{"delta":{"content":"今天训练很棒！"}}]}"""
        assertEquals("今天训练很棒！", OpenAiCompatibleAssistantClient.parseSseDeltaContent(normalChunk))
    }
}
