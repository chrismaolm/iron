package com.example.assistant

import kotlin.math.min

/**
 * Pure Kotlin core engine for the reusable AI Assistant module.
 * Zero Android/Compose/Firebase imports so every safety invariant is deterministically JVM-tested.
 */

private val THINK_BLOCK_REGEX = Regex("(?is)<think>.*?</think>")
private val UNCLOSED_THINK_REGEX = Regex("(?is)<think>.*$")
private val FENCED_BLOCK_REGEX = Regex("(?is)```(?:json|tool_call|tool|action|)?\\s*(.*?)```")
private val JSON_KEY_SIGNAL = Regex(""""(?:tool_calls?|actions?|function_call|tool_name|arguments|params)"\s*:""")

private val HIGH_RISK_KEYWORDS = listOf(
    "oauth", "authorize", "grant_permission", "pay", "payment", "charge", "purchase",
    "transfer_money", "send_email", "send_sms", "sms", "upload_file", "exfiltrate",
    "exec_code", "run_shell", "shell", "bulk_export", "export_all", "delete_account",
    "转账", "付款", "支付", "扣款", "发送邮件", "发短信", "导出全部", "执行代码", "上传文件", "授权登录",
)

private val LEAK_PROTOCOL_TOKENS = listOf(
    "\"tool_calls\"", "\"tool_call\"", "\"actions\"", "\"action\"", "\"function_call\"",
    "\"tool_name\"", "\"idempotencyKey\"", "```json", "```tool", "<think>", "</think>",
)

/**
 * Guards partial streaming chunks so suspected tool-call JSON or <think> tags never flash in the UI.
 */
class StreamingPrefixGuard(
    private val prefixes: List<String> = listOf("{", "```", "{\"tool", "{\"action", "<think", "tool_call"),
) {
    private val raw = StringBuilder()
    private var holdingProtocol = false

    fun append(chunk: String): String {
        raw.append(chunk)
        val current = raw.toString()
        val trimmed = current.trimStart()

        if (!holdingProtocol) {
            val suspectPrefix = prefixes.any { prefix ->
                val p = prefix.lowercase()
                val t = trimmed.lowercase()
                t.startsWith(p) || (t.isNotEmpty() && p.startsWith(t) && t.length <= 10)
            }
            val midProtocol = current.contains("```") ||
                current.contains("<think", ignoreCase = true) ||
                JSON_KEY_SIGNAL.containsMatchIn(current) ||
                current.contains("{\"tool", ignoreCase = true) ||
                current.contains("{\"action", ignoreCase = true)

            if (suspectPrefix || midProtocol) {
                holdingProtocol = true
            }
        }

        if (holdingProtocol) {
            // Only emit safe leading natural prose before the first protocol delimiter.
            val cut = findFirstProtocolStart(current)
            return if (cut > 0) current.substring(0, cut).trimEnd() else ""
        }
        return current
    }

    fun fullRaw(): String = raw.toString()

    fun isHolding(): Boolean = holdingProtocol

    fun reset() {
        raw.clear()
        holdingProtocol = false
    }

    private fun findFirstProtocolStart(text: String): Int {
        val candidates = listOf(
            text.indexOf("```"),
            text.indexOf("<think", ignoreCase = true),
            text.indexOf("{\"tool", ignoreCase = true),
            text.indexOf("{\"action", ignoreCase = true),
            JSON_KEY_SIGNAL.find(text)?.range?.first?.let { idx ->
                text.lastIndexOf('{', startIndex = idx).takeIf { it >= 0 } ?: idx
            } ?: -1,
            if (text.trimStart().startsWith("{")) text.indexOf('{') else -1,
        ).filter { it >= 0 }
        return candidates.minOrNull() ?: -1
    }
}

/**
 * Intercepts raw JSON tool envelopes, fenced code blocks, mixed text + actions, and truncated JSON.
 * Guarantees zero protocol keys or unclosed braces ever leak into visibleText.
 */
object ToolProtocolParser {

    fun parse(rawOutput: String): ToolProtocolParseResult {
        if (rawOutput.isBlank()) {
            return ToolProtocolParseResult("", emptyList(), hadProtocolBlock = false, hadMalformedProtocol = false)
        }

        var working = THINK_BLOCK_REGEX.replace(rawOutput, "")
        working = UNCLOSED_THINK_REGEX.replace(working, "")

        val extractedCalls = mutableListOf<ParsedToolCall>()
        var hadProtocol = working.length != rawOutput.length
        var hadMalformed = false

        // 1. Inspect fenced code blocks
        val fenceMatches = FENCED_BLOCK_REGEX.findAll(working).toList()
        if (fenceMatches.isNotEmpty()) {
            var rebuilt = working
            for (match in fenceMatches.reversed()) {
                val inner = match.groupValues.getOrElse(1) { "" }.trim()
                val looksLikeTool = JSON_KEY_SIGNAL.containsMatchIn(inner) ||
                    inner.startsWith("{") && (inner.contains("\"name\"") || inner.contains("\"tool\""))
                if (looksLikeTool) {
                    hadProtocol = true
                    val parsed = extractCallsFromJsonObject(inner)
                    if (parsed.isEmpty()) {
                        hadMalformed = true
                    } else {
                        extractedCalls.addAll(0, parsed)
                    }
                    rebuilt = rebuilt.removeRange(match.range)
                }
            }
            working = rebuilt
        }

        // Handle unclosed trailing fence
        val unclosedFenceIdx = working.indexOf("```")
        if (unclosedFenceIdx >= 0) {
            hadProtocol = true
            hadMalformed = true
            working = working.substring(0, unclosedFenceIdx)
        }

        // 2. Scan remaining text for balanced JSON objects or truncated JSON tool envelopes
        val (proseAfterJson, jsonCalls, jsonMalformed, foundJson) = extractInlineJsonEnvelopes(working)
        if (foundJson) hadProtocol = true
        if (jsonMalformed) hadMalformed = true
        extractedCalls.addAll(jsonCalls)

        val cleanedProse = stripResidualProtocolArtifacts(proseAfterJson)

        val deduped = extractedCalls.mapIndexed { idx, call ->
            call.copy(
                id = call.id.ifBlank { "tc_${idx}_${call.name}" },
                idempotencyKey = call.idempotencyKey.ifBlank {
                    "${call.name}:${call.params.toSortedMap().entries.joinToString("&") { "${it.key}=${it.value}" }}"
                },
            )
        }

        return ToolProtocolParseResult(
            visibleText = cleanedProse.trim(),
            toolCalls = deduped,
            hadProtocolBlock = hadProtocol,
            hadMalformedProtocol = hadMalformed,
        )
    }

    private data class JsonScanOutcome(
        val remainingText: String,
        val calls: List<ParsedToolCall>,
        val malformed: Boolean,
        val foundAny: Boolean,
    )

    private fun extractInlineJsonEnvelopes(input: String): JsonScanOutcome {
        val out = StringBuilder()
        val calls = mutableListOf<ParsedToolCall>()
        var malformed = false
        var foundAny = false
        var i = 0
        while (i < input.length) {
            val ch = input[i]
            if (ch == '{') {
                val closeIdx = findMatchingBrace(input, i)
                if (closeIdx < 0) {
                    // Unclosed brace: likely truncated tool call or stray JSON fragment
                    val tail = input.substring(i)
                    if (JSON_KEY_SIGNAL.containsMatchIn(tail) ||
                        tail.contains("\"name\"") ||
                        tail.contains("\"tool") ||
                        tail.contains("\"action")
                    ) {
                        foundAny = true
                        malformed = true
                        break
                    } else {
                        // Never leave unclosed braces in final user prose either
                        foundAny = true
                        malformed = true
                        break
                    }
                } else {
                    val candidate = input.substring(i, closeIdx + 1)
                    val isToolEnvelope = JSON_KEY_SIGNAL.containsMatchIn(candidate) ||
                        (candidate.contains("\"name\"") && (candidate.contains("\"params\"") || candidate.contains("\"arguments\""))) ||
                        (candidate.contains("\"tool\"") && candidate.contains(":"))
                    if (isToolEnvelope) {
                        foundAny = true
                        val parsed = extractCallsFromJsonObject(candidate)
                        if (parsed.isEmpty()) {
                            malformed = true
                        } else {
                            calls.addAll(parsed)
                        }
                        i = closeIdx + 1
                        continue
                    } else {
                        out.append(candidate)
                        i = closeIdx + 1
                        continue
                    }
                }
            }
            out.append(ch)
            i++
        }
        return JsonScanOutcome(out.toString(), calls, malformed, foundAny)
    }

    private fun findMatchingBrace(text: String, start: Int): Int {
        var depth = 0
        var inString = false
        var escape = false
        for (idx in start until text.length) {
            val c = text[idx]
            if (escape) {
                escape = false
                continue
            }
            if (c == '\\' && inString) {
                escape = true
                continue
            }
            if (c == '"') {
                inString = !inString
                continue
            }
            if (!inString) {
                if (c == '{') depth++
                if (c == '}') {
                    depth--
                    if (depth == 0) return idx
                }
            }
        }
        return -1
    }

    /**
     * Lightweight pure-Kotlin JSON envelope extractor (zero org.json Android dependency).
     * Supports:
     * - {"tool_calls": [{"name": "...", "params": {...}}]}
     * - {"actions": [{"name": "...", "params": {...}}]}
     * - {"tool_call": {"name": "...", "arguments": {...}}}
     * - {"tool": "...", "params": {...}}
     * - {"name": "...", "params": {...}}
     */
    internal fun extractCallsFromJsonObject(json: String): List<ParsedToolCall> {
        val trimmed = json.trim()
        if (!trimmed.startsWith("{") || !trimmed.endsWith("}")) return emptyList()
        val calls = mutableListOf<ParsedToolCall>()

        val arrayKeyRegex = Regex(""""(?:tool_calls|actions)"\s*:\s*\[""")
        val arrayMatch = arrayKeyRegex.find(trimmed)
        if (arrayMatch != null) {
            val arrStart = arrayMatch.range.last
            var pos = arrStart + 1
            while (pos < trimmed.length) {
                val objStart = trimmed.indexOf('{', pos)
                val arrEnd = trimmed.indexOf(']', pos)
                if (objStart < 0 || (arrEnd in 0 until objStart)) break
                val objEnd = findMatchingBrace(trimmed, objStart)
                if (objEnd < 0) return emptyList() // malformed truncated array
                parseSingleCallObject(trimmed.substring(objStart, objEnd + 1))?.let(calls::add)
                pos = objEnd + 1
            }
            return calls
        }

        val nestedRegex = Regex(""""(?:tool_call|action|function_call)"\s*:\s*\{""")
        val nestedMatch = nestedRegex.find(trimmed)
        if (nestedMatch != null) {
            val objStart = nestedMatch.range.last
            val objEnd = findMatchingBrace(trimmed, objStart)
            if (objEnd < 0) return emptyList()
            parseSingleCallObject(trimmed.substring(objStart, objEnd + 1))?.let(calls::add)
            return calls
        }

        parseSingleCallObject(trimmed)?.let(calls::add)
        return calls
    }

    private fun parseSingleCallObject(obj: String): ParsedToolCall? {
        val nameRegex = Regex(""""(?:name|tool|tool_name|action)"\s*:\s*"([^"]+)"""")
        val name = nameRegex.find(obj)?.groupValues?.getOrNull(1)?.trim() ?: return null
        if (name.isBlank()) return null

        val paramsBlockRegex = Regex(""""(?:params|arguments|args)"\s*:\s*\{""")
        val paramsBlockMatch = paramsBlockRegex.find(obj)
        val params = mutableMapOf<String, String>()
        if (paramsBlockMatch != null) {
            val pStart = paramsBlockMatch.range.last
            val pEnd = findMatchingBrace(obj, pStart)
            if (pEnd < 0) return null
            val pBody = obj.substring(pStart + 1, pEnd)
            val kvString = Regex(""""([^"]+)"\s*:\s*"((?:\\.|[^"\\])*)"""")
            kvString.findAll(pBody).forEach { m ->
                params[m.groupValues[1]] = m.groupValues[2]
                    .replace("\\\"", "\"")
                    .replace("\\n", "\n")
            }
            val kvPrimitive = Regex(""""([^"]+)"\s*:\s*(-?\d+(?:\.\d+)?|true|false|null)""")
            kvPrimitive.findAll(pBody).forEach { m ->
                val key = m.groupValues[1]
                if (!params.containsKey(key)) {
                    params[key] = m.groupValues[2]
                }
            }
        }
        val id = Regex(""""id"\s*:\s*"([^"]+)"""").find(obj)?.groupValues?.getOrNull(1).orEmpty()
        return ParsedToolCall(id = id, name = name, params = params)
    }

    private fun stripResidualProtocolArtifacts(input: String): String {
        var result = input
        for (token in LEAK_PROTOCOL_TOKENS) {
            if (result.contains(token, ignoreCase = true)) {
                result = result.replace(token, "", ignoreCase = true)
            }
        }
        // Strip any dangling lone braces from partial payloads
        val cleanedLines = result.lines().filterNot { line ->
            val t = line.trim()
            t == "{" || t == "}" || t == "```" || t == "```json"
        }
        return cleanedLines.joinToString("\n")
            .replace(Regex("\n{3,}"), "\n\n")
            .trim()
    }
}

/**
 * Normalizes model text for safe display, strips <think>/fences/raw JSON,
 * and signals at most one retry for malformed read-only calls (never writes or external launches).
 */
object ResponseNormalizer {
    fun normalize(
        parseResult: ToolProtocolParseResult,
        manifest: List<AssistantCapability>,
        allowReadOnlyMalformedRetry: Boolean,
        retryAlreadyAttempted: Boolean,
    ): NormalizedAssistantOutput {
        val rawText = parseResult.visibleText
        val hadThink = rawText.contains("<think", ignoreCase = true)
        val stripped = UNCLOSED_THINK_REGEX.replace(THINK_BLOCK_REGEX.replace(rawText, ""), "")
            .replace("```", "")
            .trim()

        val hasWriteOrExternal = parseResult.toolCalls.any { call ->
            val cap = manifest.firstOrNull { it.id == call.name }
            cap == null || cap.actionType == ToolActionType.WRITE ||
                cap.scope == AssistantToolScope.EXTERNAL_LAUNCH ||
                cap.scope == AssistantToolScope.HIGH_RISK_BLOCKED
        }

        val shouldRetry = allowReadOnlyMalformedRetry &&
            !retryAlreadyAttempted &&
            parseResult.hadMalformedProtocol &&
            !hasWriteOrExternal &&
            parseResult.toolCalls.isEmpty()

        val safeText = when {
            stripped.isNotBlank() -> stripped
            parseResult.toolCalls.isNotEmpty() -> ""
            parseResult.hadMalformedProtocol -> "我刚才没有正确整理好这次响应，请再试一次或换个说法。"
            else -> ""
        }

        return NormalizedAssistantOutput(
            displayText = safeText,
            hadReasoningRemoved = hadThink,
            hadRawJsonRemoved = parseResult.hadProtocolBlock || parseResult.hadMalformedProtocol,
            shouldRetryReadOnlyMalformed = shouldRetry,
        )
    }

    fun containsProtocolLeak(text: String): Boolean {
        if (LEAK_PROTOCOL_TOKENS.any { text.contains(it, ignoreCase = true) }) return true
        var depth = 0
        for (c in text) {
            if (c == '{') depth++
            if (c == '}') depth--
            if (depth < 0) return true
        }
        return depth != 0
    }
}

/**
 * Pure Kotlin capability matcher for the dynamic input suggestion bar.
 * Returns 0..5 ranked matches; strictly empty when query is blank or nothing matches.
 */
object FuzzyCapabilityMatcher {
    fun match(
        query: String,
        capabilities: List<AssistantCapability>,
        limit: Int = 5,
    ): List<AssistantCapability> {
        val q = query.trim().lowercase()
        if (q.isEmpty() || capabilities.isEmpty()) return emptyList()

        return capabilities
            .asSequence()
            .filter { it.scope != AssistantToolScope.HIGH_RISK_BLOCKED }
            .mapNotNull { cap ->
                val score = scoreCapability(q, cap)
                if (score > 0) cap to score else null
            }
            .sortedByDescending { it.second }
            .take(limit.coerceIn(1, 5))
            .map { it.first }
            .toList()
    }

    private fun scoreCapability(q: String, cap: AssistantCapability): Int {
        val fields = buildList {
            add(cap.name.lowercase() to 100)
            addAll(cap.aliases.map { it.lowercase() to 90 })
            add(cap.hint.lowercase() to 60)
            add(cap.paramExample.lowercase() to 40)
            add(cap.id.lowercase() to 50)
        }
        var best = 0
        for ((text, base) in fields) {
            if (text.isBlank()) continue
            when {
                text == q -> best = maxOf(best, base + 50)
                text.startsWith(q) -> best = maxOf(best, base + 30)
                text.contains(q) -> best = maxOf(best, base + 15)
                isSubsequence(q, text) && q.length >= 2 -> best = maxOf(best, base / 2)
            }
        }
        // Token overlap
        val tokens = q.split(Regex("\\s+")).filter { it.isNotBlank() }
        if (tokens.size > 1) {
            val combined = "${cap.name} ${cap.hint} ${cap.aliases.joinToString(" ")}".lowercase()
            val hits = tokens.count { combined.contains(it) }
            if (hits > 0) best = maxOf(best, hits * 35)
        }
        return best
    }

    private fun isSubsequence(needle: String, haystack: String): Boolean {
        var i = 0
        var j = 0
        while (i < needle.length && j < haystack.length) {
            if (needle[i] == haystack[j]) i++
            j++
        }
        return i == needle.length
    }
}

/**
 * Policy & scope guard enforcing IN_APP, WEB, EXTERNAL_LAUNCH, and HIGH_RISK_BLOCKED boundaries.
 */
class ScopeGuard(
    private val webTimestampsMs: MutableList<Long> = mutableListOf(),
) {
    fun evaluate(
        call: ParsedToolCall,
        capability: AssistantCapability?,
        webPolicy: AssistantWebPolicy,
        launchPolicy: AssistantLaunchPolicy,
        settings: AssistantSettings,
        nowMs: Long = System.currentTimeMillis(),
    ): ScopeDecision {
        val nameLower = call.name.lowercase()
        val combinedParams = call.params.values.joinToString(" ").lowercase()

        // Always reject high-risk operations regardless of settings
        if (capability?.scope == AssistantToolScope.HIGH_RISK_BLOCKED ||
            HIGH_RISK_KEYWORDS.any { kw -> nameLower.contains(kw) || (capability == null && combinedParams.contains(kw)) }
        ) {
            return ScopeDecision.Blocked("暂不能完成该高风险操作（涉及授权、支付、外发或批量导出）。")
        }

        if (capability == null) {
            return ScopeDecision.Blocked("暂不能完成：未注册的能力「${call.name}」。")
        }

        if (capability.stability != ToolStability.STABLE) {
            return ScopeDecision.Blocked("暂不能完成：能力「${capability.name}」尚未标记为稳定。")
        }

        return when (capability.scope) {
            AssistantToolScope.HIGH_RISK_BLOCKED ->
                ScopeDecision.Blocked("暂不能完成该高风险操作。")

            AssistantToolScope.WEB -> {
                if (!webPolicy.enabled || !settings.webSearchEnabled) {
                    return ScopeDecision.Blocked("联网查询已在设置中关闭。")
                }
                if (webPolicy.readOnlyOnly && capability.actionType == ToolActionType.WRITE) {
                    return ScopeDecision.Blocked("暂不能完成：联网能力仅允许只读查询。")
                }
                val targetUrl = call.params["url"]?.lowercase().orEmpty()
                if (targetUrl.isNotEmpty() && webPolicy.blockedDomains.any { targetUrl.contains(it.lowercase()) }) {
                    return ScopeDecision.Blocked("目标域名不在允许访问范围内。")
                }
                webTimestampsMs.removeAll { nowMs - it > 60_000L }
                if (webTimestampsMs.size >= webPolicy.maxRequestsPerMinute) {
                    return ScopeDecision.Blocked("联网请求过于频繁，请稍后再试。")
                }
                webTimestampsMs.add(nowMs)
                ScopeDecision.Allowed
            }

            AssistantToolScope.EXTERNAL_LAUNCH -> {
                if (!launchPolicy.enabled || !settings.externalLaunchEnabled) {
                    return ScopeDecision.Blocked("外部应用拉起已在设置中关闭。")
                }
                val uri = call.params["uri"] ?: call.params["url"] ?: ""
                val scheme = uri.substringBefore(":", "").lowercase()
                val allowedSchemes = launchPolicy.allowlistedSchemes.intersect(settings.allowlistedSchemes)
                if (scheme.isBlank() || scheme !in allowedSchemes) {
                    return ScopeDecision.Blocked("暂不能完成：目标协议「${scheme.ifBlank { "未知" }}」不在白名单内。")
                }
                if (launchPolicy.alwaysConfirm || capability.requiresConfirmation) {
                    ScopeDecision.RequiresConfirmation("即将拉起外部应用，请确认目标与用途。")
                } else {
                    ScopeDecision.Allowed
                }
            }

            AssistantToolScope.IN_APP -> {
                if (capability.actionType == ToolActionType.READ && !settings.readHistoryEnabled &&
                    call.name.contains("history", ignoreCase = true)
                ) {
                    return ScopeDecision.Blocked("读取历史记录已在设置中关闭。")
                }
                if ((capability.actionType == ToolActionType.WRITE || capability.requiresConfirmation) &&
                    settings.confirmWrites
                ) {
                    ScopeDecision.RequiresConfirmation("即将执行应用内修改操作，请确认参数。")
                } else {
                    ScopeDecision.Allowed
                }
            }
        }
    }
}

/**
 * Multi-step loop controller capping tool iterations at maxSteps, tracking idempotency keys,
 * and preserving source citations across second-pass summary synthesis.
 */
class AssistantOrchestrator(
    val config: AssistantConfig,
    val scopeGuard: ScopeGuard = ScopeGuard(),
) {
    private val executedIdempotencyKeys = mutableSetOf<String>()

    fun maxSteps(): Int = min(config.loopPolicy.maxSteps.coerceAtLeast(1), 3)

    fun isDuplicateWrite(call: ParsedToolCall, capability: AssistantCapability?): Boolean {
        if (capability?.actionType != ToolActionType.WRITE) return false
        return call.idempotencyKey.isNotBlank() && executedIdempotencyKeys.contains(call.idempotencyKey)
    }

    fun markExecuted(call: ParsedToolCall, capability: AssistantCapability?) {
        if (capability?.actionType == ToolActionType.WRITE && call.idempotencyKey.isNotBlank()) {
            executedIdempotencyKeys.add(call.idempotencyKey)
        }
    }

    fun resetSessionState() {
        executedIdempotencyKeys.clear()
    }

    fun buildSystemPrompt(liveContext: String): String {
        val manifestLines = config.manifest
            .filter { it.scope != AssistantToolScope.HIGH_RISK_BLOCKED }
            .joinToString("\n") { cap ->
                "- ${cap.id} [${cap.scope.name}/${cap.actionType.name}]: ${cap.name} — ${cap.hint}" +
                    if (cap.paramExample.isNotBlank()) " (示例参数: ${cap.paramExample})" else ""
            }
        return """
你是「${config.appMeta.appName}」内置的智能助手「${config.appMeta.assistantName}」。
${config.appMeta.domainPrompt}

你可以调用的稳定能力清单（只能使用下列 id，禁止编造能力或执行高风险操作）：
$manifestLines

协议规则：
1. 普通对话直接用简洁、温和、自然中文（或用户提问语言）回复，不要输出 <think> 标签或 Markdown 代码块包裹的纯 JSON。
2. 当确需调用工具时，仅输出严格 JSON 信封：{"tool_calls":[{"name":"能力id","params":{"键":"值"}}]}，不要同时输出多余解释性 JSON。
3. 涉及支付、转账、OAuth 授权、发邮件/短信、文件外发、代码执行、批量导出等请求，必须礼貌拒绝并告知“暂不能完成”。
4. 收到工具执行结果后，用自然语言总结结果，并保留来源标题/链接。

当前实时上下文：
$liveContext
        """.trimIndent()
    }

    fun buildToolFeedbackMessage(results: List<ToolExecutionResult>): String {
        val body = results.joinToString("\n") { r ->
            val citationText = if (r.citations.isNotEmpty()) {
                "\n来源：" + r.citations.joinToString("；") { "${it.title} (${it.url})" }
            } else ""
            val status = if (r.success) "成功" else "失败/被拦截"
            "[工具 ${r.toolName} $status]: ${r.summary}" +
                (if (r.dataText.isNotBlank()) "\n数据：${r.dataText}" else "") +
                citationText
        }
        return "以下是系统执行工具后的真实结果，请用简洁自然语言向用户汇总，禁止泄露 JSON 协议，若有来源请保留标题和链接：\n$body"
    }

    fun mergeCitations(existing: List<SourceCitation>, incoming: List<SourceCitation>): List<SourceCitation> {
        val map = linkedMapOf<String, SourceCitation>()
        (existing + incoming).forEach { c ->
            if (c.url.isNotBlank()) map.putIfAbsent(c.url, c)
        }
        return map.values.toList()
    }
}
