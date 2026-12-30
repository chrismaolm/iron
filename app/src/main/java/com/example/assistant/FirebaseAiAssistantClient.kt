package com.example.assistant

import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.GenerativeBackend
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import com.example.network.ApiHosts
import com.example.network.ApiPaths
import com.example.network.ApiUrl
import com.example.network.AppHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.io.IOException

/**
 * Secondary Firebase AI Logic provider (App Check attested, keyless).
 * Used automatically as a seamless fallback when LLM_API_KEY is not configured in Secrets.
 */
class FirebaseAiAssistantClient(
    private val primaryTimeoutMs: Long = 25_000L,
    private val fallbackTimeoutMs: Long = 35_000L,
) : AssistantLlmClient {

    override val providerType: LlmProviderType = LlmProviderType.FIREBASE_AI
    override val modelLabel: String = "gemini-4-hydrogen"
    override val isConfigured: Boolean = true

    private val primaryModel by lazy {
        Firebase.ai(backend = GenerativeBackend.googleAI()).generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = generationConfig {
                thinkingConfig = thinkingConfig { thinkingLevel = ThinkingLevel.LOW }
            },
        )
    }

    private val fallbackModel by lazy {
        Firebase.ai(backend = GenerativeBackend.googleAI()).generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = generationConfig {
                thinkingConfig = thinkingConfig { thinkingLevel = ThinkingLevel.MINIMAL }
            },
        )
    }

    override fun streamCompletion(
        systemPrompt: String,
        messages: List<Pair<String, String>>,
    ): Flow<String> = flow {
        val promptContent = content {
            text(systemPrompt)
            messages.forEach { (role, msg) ->
                val tag = if (role.equals("assistant", true) || role.equals("model", true)) "助手" else "用户"
                text("$tag: $msg")
            }
        }

        try {
            withTimeout(primaryTimeoutMs) {
                primaryModel.generateContentStream(promptContent).collect { chunk ->
                    val piece = chunk.text
                    if (!piece.isNullOrEmpty()) emit(piece)
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientFailoverError(e)) throw e
            withTimeout(fallbackTimeoutMs) {
                fallbackModel.generateContentStream(promptContent).collect { chunk ->
                    val piece = chunk.text
                    if (!piece.isNullOrEmpty()) emit(piece)
                }
            }
        }
    }

    private fun isTransientFailoverError(e: Exception): Boolean {
        val msg = e.message.orEmpty().lowercase()
        return msg.contains("timeout") ||
            msg.contains("429") ||
            msg.contains("503") ||
            msg.contains("504") ||
            msg.contains("quota") ||
            msg.contains("unavailable")
    }
}

/**
 * Lightweight open read-only public web search helper (Wikipedia / DuckDuckGo Instant Answer).
 * Always enforces policy timeouts and attaches source citations.
 */
object PublicWebSearchClient {
    suspend fun search(
        query: String,
        policy: AssistantWebPolicy,
    ): Result<Pair<String, List<SourceCitation>>> = withContext(Dispatchers.IO) {
        val clean = query.trim()
        if (clean.isEmpty()) return@withContext Result.failure(IllegalArgumentException("查询词不能为空"))

        val client = AppHttpClient.client(
            connectTimeoutMs = policy.timeoutMs,
            readTimeoutMs = policy.timeoutMs,
        )

        try {
            val url = ApiUrl.join(
                baseUrl = ApiHosts.WEB_SEARCH,
                path = ApiPaths.WEB_SEARCH_QUERY,
                query = mapOf(
                    "q" to clean,
                    "format" to "json",
                    "no_html" to "1",
                    "skip_disambig" to "1",
                ),
            )
            val req = Request.Builder()
                .url(url)
                .header("User-Agent", "IronPulseFitnessAssistant/1.0")
                .build()

            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) {
                    return@withContext Result.failure(IOException("联网检索失败 (HTTP ${resp.code})"))
                }
                val raw = resp.body?.string().orEmpty()
                val json = JSONObject(raw)
                val citations = mutableListOf<SourceCitation>()
                val parts = mutableListOf<String>()

                val abstractText = json.optString("AbstractText", "").trim()
                val abstractUrl = json.optString("AbstractURL", "").trim()
                val heading = json.optString("Heading", clean).trim()
                if (abstractText.isNotBlank()) {
                    parts.add(abstractText)
                    if (abstractUrl.isNotBlank()) {
                        citations.add(SourceCitation(title = heading.ifBlank { clean }, url = abstractUrl, snippet = abstractText.take(120)))
                    }
                }

                val related = json.optJSONArray("RelatedTopics")
                if (related != null) {
                    for (i in 0 until minOf(related.length(), 4)) {
                        val item = related.optJSONObject(i) ?: continue
                        val text = item.optString("Text", "").trim()
                        val firstUrl = item.optString("FirstURL", "").trim()
                        if (text.isNotBlank() && firstUrl.isNotBlank()) {
                            citations.add(SourceCitation(title = text.take(40), url = firstUrl, snippet = text.take(100)))
                            if (parts.size < 3) parts.add(text)
                        }
                    }
                }

                val summary = if (parts.isNotEmpty()) {
                    parts.joinToString("\n")
                } else {
                    "已检索公开信息「$clean」，暂未找到直接摘要结果，建议换个更具体的关键词。"
                }
                Result.success(summary to citations)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(IOException("联网检索暂不可用：${e.message}", e))
        }
    }
}
