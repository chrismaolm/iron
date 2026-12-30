package com.example.assistant

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import kotlinx.coroutines.flow.Flow

/**
 * Capability execution scope taxonomy.
 * Completely independent of any host app business logic.
 */
enum class AssistantToolScope {
    IN_APP,
    WEB,
    EXTERNAL_LAUNCH,
    HIGH_RISK_BLOCKED,
}

enum class ToolStability { STABLE, EXPERIMENTAL }

enum class ToolActionType { READ, WRITE, NAVIGATE, WEB_SEARCH, EXTERNAL_LAUNCH }

@Immutable
data class AssistantAppMeta(
    val appName: String,
    val assistantName: String,
    val subtitle: String,
    val domainPrompt: String,
    val starterPrompts: List<String>,
)

@Immutable
data class AssistantCapability(
    val id: String,
    val name: String,
    val hint: String,
    val aliases: List<String> = emptyList(),
    val paramExample: String = "",
    val scope: AssistantToolScope = AssistantToolScope.IN_APP,
    val actionType: ToolActionType = ToolActionType.READ,
    val stability: ToolStability = ToolStability.STABLE,
    val requiresConfirmation: Boolean = false,
    val reversible: Boolean = false,
)

@Immutable
data class AssistantWebPolicy(
    val enabled: Boolean = true,
    val readOnlyOnly: Boolean = true,
    val maxRequestsPerMinute: Int = 8,
    val timeoutMs: Long = 10_000L,
    val blockedDomains: Set<String> = emptySet(),
)

@Immutable
data class AssistantLaunchPolicy(
    val enabled: Boolean = true,
    val allowlistedSchemes: Set<String> = setOf("https", "http", "tel", "geo"),
    val allowlistedPackages: Set<String> = emptySet(),
    val alwaysConfirm: Boolean = true,
)

@Immutable
data class AssistantLoopPolicy(
    val maxSteps: Int = 3,
    val allowReadOnlyMalformedRetry: Boolean = true,
    val streamingBufferPrefixes: List<String> = listOf("{", "```", "{\"tool", "{\"action", "<think", "tool_call"),
    val primaryTimeoutMs: Long = 25_000L,
    val fallbackTimeoutMs: Long = 35_000L,
)

@Immutable
data class AssistantThemeTokens(
    val canvasColor: Color,
    val surfaceColor: Color,
    val userBubbleColor: Color,
    val assistantBubbleColor: Color,
    val primaryColor: Color,
    val inkColor: Color,
    val mutedInkColor: Color,
    val dangerColor: Color,
    val successColor: Color,
    val bodyWeight: FontWeight = FontWeight.Normal,
    val headerWeight: FontWeight = FontWeight.Medium,
    val assistantNameWeight: FontWeight = FontWeight.SemiBold,
)

@Immutable
data class SourceCitation(
    val title: String,
    val url: String,
    val snippet: String = "",
)

@Immutable
data class ExternalLaunchRequest(
    val targetUri: String,
    val targetAppLabel: String,
    val purpose: String,
    val paramsSummary: String,
    val packageName: String? = null,
)

@Immutable
data class ParsedToolCall(
    val id: String,
    val name: String,
    val params: Map<String, String>,
    val scope: AssistantToolScope = AssistantToolScope.IN_APP,
    val idempotencyKey: String = "",
)

@Immutable
data class ToolProtocolParseResult(
    val visibleText: String,
    val toolCalls: List<ParsedToolCall>,
    val hadProtocolBlock: Boolean,
    val hadMalformedProtocol: Boolean,
)

@Immutable
data class NormalizedAssistantOutput(
    val displayText: String,
    val hadReasoningRemoved: Boolean,
    val hadRawJsonRemoved: Boolean,
    val shouldRetryReadOnlyMalformed: Boolean,
)

@Immutable
data class PendingConfirmation(
    val id: String,
    val call: ParsedToolCall,
    val title: String,
    val summary: String,
    val externalLaunch: ExternalLaunchRequest? = null,
)

@Immutable
data class UndoSnapshot(
    val id: String,
    val label: String,
    val undoAction: suspend () -> Result<String>,
)

@Immutable
data class ToolExecutionResult(
    val callId: String,
    val toolName: String,
    val success: Boolean,
    val summary: String,
    val dataText: String = "",
    val citations: List<SourceCitation> = emptyList(),
    val undoSnapshot: UndoSnapshot? = null,
    val requiresExternalLaunch: ExternalLaunchRequest? = null,
    val blockedReason: String? = null,
)

enum class MessageRole { USER, ASSISTANT, SYSTEM }

@Immutable
data class AssistantMessage(
    val id: String,
    val role: MessageRole,
    val text: String,
    val createdAtMs: Long,
    val isError: Boolean = false,
    val isStreaming: Boolean = false,
    val citations: List<SourceCitation> = emptyList(),
    val diagnosticDetail: String? = null,
    val undoActionId: String? = null,
    val undoLabel: String? = null,
    val retryPrompt: String? = null,
)

@Immutable
data class AuditLogEntry(
    val id: String,
    val toolName: String,
    val scope: String,
    val status: String,
    val summary: String,
    val timestampMs: Long,
)

@Immutable
data class AssistantSettings(
    val confirmWrites: Boolean = true,
    val contextWindowMessages: Int = 12,
    val readHistoryEnabled: Boolean = true,
    val webSearchEnabled: Boolean = true,
    val externalLaunchEnabled: Boolean = true,
    val allowlistedSchemes: Set<String> = setOf("https", "http", "tel", "geo"),
)

enum class LlmProviderType(val displayLabel: String) {
    DEEPSEEK_OPENAI("Qwen4-35B-A3B"),
    FIREBASE_AI("Firebase AI Logic"),
}

interface AssistantLlmClient {
    val providerType: LlmProviderType
    val modelLabel: String
    val isConfigured: Boolean

    fun streamCompletion(
        systemPrompt: String,
        messages: List<Pair<String, String>>,
    ): Flow<String>
}

interface AssistantHandlers {
    suspend fun executeTool(call: ParsedToolCall, capability: AssistantCapability): ToolExecutionResult
    suspend fun launchExternal(request: ExternalLaunchRequest): Result<String>
    suspend fun webSearch(query: String, policy: AssistantWebPolicy): Result<Pair<String, List<SourceCitation>>>
    fun buildLiveContextSnapshot(): String
}

data class AssistantConfig(
    val appMeta: AssistantAppMeta,
    val manifest: List<AssistantCapability>,
    val webPolicy: AssistantWebPolicy = AssistantWebPolicy(),
    val launchPolicy: AssistantLaunchPolicy = AssistantLaunchPolicy(),
    val loopPolicy: AssistantLoopPolicy = AssistantLoopPolicy(),
    val handlers: AssistantHandlers,
)

sealed interface ScopeDecision {
    data object Allowed : ScopeDecision
    data class RequiresConfirmation(val reason: String) : ScopeDecision
    data class Blocked(val reason: String) : ScopeDecision
}
