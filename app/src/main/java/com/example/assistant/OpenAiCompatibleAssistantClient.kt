package com.example.assistant

import com.example.BuildConfig
import com.example.network.ApiHosts
import com.example.network.ApiPaths
import com.example.network.ApiUrl
import com.example.network.AppHttpClient
import com.squareup.moshi.Moshi
import com.squareup.moshi.Types
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.IOException

/**
 * OpenAI-compatible streaming client for the user's Qwen4-35B-A3B gateway
 * (default: https://developer.amd.com.cn/radeon/api/v1, model: Qwen4-35B-A3B).
 * Reads the secret API key exclusively from BuildConfig.LLM_API_KEY (configured in AI Studio Secrets).
 */
class OpenAiCompatibleAssistantClient(
    private val baseUrlProvider: () -> String = { ApiHosts.LLM_API },
    private val modelProvider: () -> String = { BuildConfig.DEFAULT_LLM_MODEL },
    private val apiKeyProvider: () -> String = { readConfiguredApiKey() },
    private val connectTimeoutMs: Long = 15_000L,
    private val readTimeoutMs: Long = 45_000L,
) : AssistantLlmClient {

    override val providerType: LlmProviderType = LlmProviderType.DEEPSEEK_OPENAI

    override val modelLabel: String
        get() = modelProvider().ifBlank { BuildConfig.DEFAULT_LLM_MODEL }

    override val isConfigured: Boolean
        get() {
            val key = apiKeyProvider().trim()
            return key.isNotEmpty() &&
                !key.startsWith("YOUR_") &&
                !key.startsWith("MY_")
        }

    private val client: OkHttpClient = AppHttpClient.client(
        connectTimeoutMs = connectTimeoutMs,
        readTimeoutMs = readTimeoutMs,
        writeTimeoutMs = 20_000L,
    )

    private fun resolvedEndpointUrl(): String =
        resolveEndpointUrl(baseUrlProvider(), ApiPaths.LLM_CHAT_COMPLETIONS)

    override fun streamCompletion(
        systemPrompt: String,
        messages: List<Pair<String, String>>,
    ): Flow<String> = flow {
        val apiKey = apiKeyProvider().trim()
        if (!isConfigured) {
            throw IOException("尚未配置 LLM_API_KEY。请在 AI Studio 的 Secrets 面板中填入您的大模型 API 密钥。")
        }

        val jsonMessages = buildList {
            add(mapOf("role" to "system", "content" to systemPrompt))
            messages.forEach { (role, content) ->
                val mappedRole = when (role.lowercase()) {
                    "user" -> "user"
                    "assistant", "model" -> "assistant"
                    else -> "user"
                }
                add(mapOf("role" to mappedRole, "content" to content))
            }
        }

        val payload = mapAdapter.toJson(
            mapOf(
                "model" to modelLabel,
                "messages" to jsonMessages,
                "stream" to true,
                "temperature" to 0.4,
            )
        )

        val request = Request.Builder()
            .url(resolvedEndpointUrl())
            .header("Authorization", "Bearer $apiKey")
            .header("Content-Type", "application/json")
            .header("Accept", "text/event-stream, application/json")
            .post(payload.toRequestBody("application/json; charset=utf-8".toMediaType()))
            .build()

        client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) {
                val errBody = runCatching { response.body?.string()?.take(260) }.getOrNull().orEmpty()
                val msg = when (response.code) {
                    401, 403 -> "大模型密钥无效或未授权 (HTTP ${response.code})，请检查 Secrets 面板中的 LLM_API_KEY。"
                    404 -> "请求接口路径错误 (HTTP 404)：${resolvedEndpointUrl()}"
                    429 -> "大模型请求过于频繁或额度受限 (HTTP 429)，请稍后再试。"
                    in 500..599 -> "大模型服务暂时不可用 (HTTP ${response.code})，请稍后重试。"
                    else -> "大模型请求失败 (HTTP ${response.code})：${errBody.ifBlank { response.message }}"
                }
                throw IOException(msg)
            }

            val body = response.body ?: throw IOException("大模型返回为空。")
            val contentType = response.header("Content-Type").orEmpty().lowercase()

            if (contentType.contains("text/event-stream")) {
                val source = body.source()
                var emittedAny = false
                while (!source.exhausted()) {
                    val line = source.readUtf8Line() ?: break
                    val trimmed = line.trim()
                    if (trimmed.isEmpty() || !trimmed.startsWith("data:")) continue
                    val data = trimmed.removePrefix("data:").trim()
                    if (data == "[DONE]") break
                    val piece = parseSseDeltaContent(data)
                    if (piece.isNotEmpty()) {
                        emittedAny = true
                        emit(piece)
                    }
                }
                if (!emittedAny) {
                    throw IOException("模型未返回有效文本内容。")
                }
            } else {
                // Non-streaming JSON response fallback
                val raw = body.string()
                val text = parseNonStreamingContent(raw)
                if (text.isBlank()) {
                    throw IOException("模型响应解析为空。")
                }
                emit(text)
            }
        }
    }.flowOn(Dispatchers.IO)

    /**
     * Lightweight real connectivity check hitting the configured model with max_tokens=8.
     */
    suspend fun testConnection(): Result<String> {
        return kotlinx.coroutines.withContext(Dispatchers.IO) {
            if (!isConfigured) {
                return@withContext Result.failure(
                    IOException("未检测到有效的 LLM_API_KEY，请在 Secrets 面板配置后再测试。")
                )
            }
            val apiKey = apiKeyProvider().trim()
            val payload = mapAdapter.toJson(
                mapOf(
                    "model" to modelLabel,
                    "messages" to listOf(mapOf("role" to "user", "content" to "回复OK")),
                    "stream" to false,
                    "max_tokens" to 16,
                )
            )

            val request = Request.Builder()
                .url(resolvedEndpointUrl())
                .header("Authorization", "Bearer $apiKey")
                .header("Content-Type", "application/json")
                .post(payload.toRequestBody("application/json; charset=utf-8".toMediaType()))
                .build()

            try {
                client.newCall(request).execute().use { response ->
                    if (!response.isSuccessful) {
                        return@withContext Result.failure(
                            IOException("连通失败 (HTTP ${response.code}): ${response.message}")
                        )
                    }
                    val raw = response.body?.string().orEmpty()
                    val reply = parseNonStreamingContent(raw).ifBlank { "连接成功" }
                    Result.success("连通正常 · $modelLabel · ${reply.take(24)}")
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Result.failure(AppHttpClient.toUserError(resolvedEndpointUrl(), e))
            }
        }
    }

    /**
     * Non-streaming single-shot completion used for silent background calorie & macro estimation.
     * Never throws; returns Result.failure when unconfigured, offline, or HTTP fails.
     */
    suspend fun completeText(
        systemPrompt: String,
        userPrompt: String,
        maxTokens: Int = 200,
        temperature: Double = 0.1,
    ): Result<String> = kotlinx.coroutines.withContext(Dispatchers.IO) {
        if (!isConfigured) {
            return@withContext Result.failure(IOException("助手未配置 API Key"))
        }
        val apiKey = apiKeyProvider().trim()
        val payload = mapAdapter.toJson(
            mapOf(
                "model" to modelLabel,
                "messages" to listOf(
                    mapOf("role" to "system", "content" to systemPrompt),
                    mapOf("role" to "user", "content" to userPrompt),
                ),
                "stream" to false,
                "max_tokens" to maxTokens,
                "temperature" to temperature,
            )
        )
        val request = Request.Builder()
            .url(resolvedEndpointUrl())
            .header("Authorization", "Bearer $apiKey")
            .header("Content-Type", "application/json")
            .post(payload.toRequestBody("application/json; charset=utf-8".toMediaType()))
            .build()

        try {
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    return@withContext Result.failure(
                        IOException("助手请求失败 (HTTP ${response.code})")
                    )
                }
                val raw = response.body?.string().orEmpty()
                val text = parseNonStreamingContent(raw)
                if (text.isBlank()) {
                    Result.failure(IOException("助手返回内容为空"))
                } else {
                    Result.success(text)
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(AppHttpClient.toUserError(resolvedEndpointUrl(), e))
        }
    }

    companion object {
        private val moshi: Moshi = Moshi.Builder().build()
        private val mapType = Types.newParameterizedType(Map::class.java, String::class.java, Any::class.java)
        private val mapAdapter = moshi.adapter<Map<String, Any?>>(mapType)

        internal fun resolveEndpointUrl(
            rawBaseUrl: String,
            path: String = ApiPaths.LLM_CHAT_COMPLETIONS,
        ): String = ApiUrl.join(
            baseUrl = rawBaseUrl,
            path = path,
            fallbackBaseUrl = ApiHosts.LLM_API,
        )

        internal fun readConfiguredApiKey(): String = BuildConfig.LLM_API_KEY

        internal fun parseSseDeltaContent(jsonLine: String): String {
            return runCatching {
                val root = mapAdapter.fromJson(jsonLine) ?: return@runCatching ""
                val choices = root["choices"] as? List<*> ?: return@runCatching ""
                val first = choices.firstOrNull() as? Map<*, *> ?: return@runCatching ""
                val delta = (first["delta"] as? Map<*, *>) ?: (first["message"] as? Map<*, *>) ?: return@runCatching ""
                // Deliberately ignore delta["reasoning_content"] so <think> tokens never leak into UI.
                (delta["content"] as? String).orEmpty()
            }.getOrDefault("")
        }

        internal fun parseNonStreamingContent(rawJson: String): String {
            return runCatching {
                val root = mapAdapter.fromJson(rawJson) ?: return@runCatching ""
                val choices = root["choices"] as? List<*> ?: return@runCatching ""
                val first = choices.firstOrNull() as? Map<*, *> ?: return@runCatching ""
                val msg = first["message"] as? Map<*, *> ?: return@runCatching ""
                (msg["content"] as? String)?.trim().orEmpty()
            }.getOrDefault("")
        }
    }
}
