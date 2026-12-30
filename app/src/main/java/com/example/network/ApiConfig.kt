package com.example.network

import com.example.BuildConfig
import java.net.URLEncoder

/**
 * Single global registry for all base domains in IronPulse.
 *
 * Usage everywhere in the app:
 *   ApiUrl.join(ApiHosts.SYNC_API, ApiPaths.AUTH_LOGIN)
 *   ApiUrl.join(ApiHosts.LLM_API, ApiPaths.LLM_CHAT_COMPLETIONS)
 *   ApiUrl.join(ApiHosts.WEB_SEARCH, ApiPaths.WEB_SEARCH_QUERY, mapOf("q" to query))
 */
object ApiHosts {
    /** 后端同步服务基础域名（读取 Secrets / .env 中的 SYNC_API_BASE_URL） */
    val SYNC_API: String
        get() = ApiUrl.normalizeBaseUrl(BuildConfig.SYNC_API_BASE_URL)

    /** 大模型网关基础域名（读取 app/build.gradle.kts 中的 DEFAULT_LLM_BASE_URL） */
    val LLM_API: String
        get() = ApiUrl.normalizeBaseUrl(BuildConfig.DEFAULT_LLM_BASE_URL)

    /** 公开联网检索基础域名 */
    const val WEB_SEARCH: String = "https://api.duckduckgo.com"
}

/**
 * Single global registry for all API endpoint paths in IronPulse.
 */
object ApiPaths {
    // --- 墨动空间 REST API ---
    const val HEALTH = "/api/v1/health"
    const val AUTH_SEND_CODE = "/api/v1/auth/send-code"
    const val AUTH_REGISTER = "/api/v1/auth/register"
    const val AUTH_LOGIN = "/api/v1/auth/login"
    const val AUTH_FORGOT_PASSWORD = "/api/v1/auth/forgot-password"
    const val AUTH_ME = "/api/v1/auth/me"
    const val AUTH_REFRESH = "/api/v1/auth/refresh"
    const val AUTH_LOGOUT = "/api/v1/auth/logout"

    const val TRAINING_PLANS = "/api/v1/training-plans"
    const val WORKOUTS_STRENGTH = "/api/v1/workouts/strength-stretch"
    const val WORKOUTS_CARDIO = "/api/v1/workouts/cardio"
    const val STATS_OVERVIEW = "/api/v1/stats/overview"
    const val METRICS_WEIGHT = "/api/v1/metrics/weight"
    const val GOALS_DAILY = "/api/v1/goals/daily"
    const val GOALS_DAILY_PROGRESS = "/api/v1/goals/daily/progress"

    fun trainingPlanById(id: String): String = "$TRAINING_PLANS/${ApiUrl.encodeSegment(id)}"
    fun strengthWorkoutById(id: String): String = "$WORKOUTS_STRENGTH/${ApiUrl.encodeSegment(id)}"
    fun cardioWorkoutById(id: String): String = "$WORKOUTS_CARDIO/${ApiUrl.encodeSegment(id)}"
    fun weightById(id: String): String = "$METRICS_WEIGHT/${ApiUrl.encodeSegment(id)}"

    // --- OpenAI 兼容大模型网关 ---
    const val LLM_CHAT_COMPLETIONS = "/chat/completions"

    // --- 公开联网检索 ---
    const val WEB_SEARCH_QUERY = "/"
}

/**
 * Global URL normalizer and `基础域名 + 接口路径 (+ 查询参数)` joiner.
 */
object ApiUrl {
    private val private172Regex = Regex("^172\\.(1[6-9]|2\\d|3[0-1])\\.")

    fun normalizeBaseUrl(raw: String, fallback: String = ""): String {
        val candidate = raw.trim().ifBlank { fallback.trim() }.trimEnd('/')
        if (candidate.isEmpty()) return ""
        val withScheme = when {
            candidate.startsWith("http://", ignoreCase = true) -> candidate
            candidate.startsWith("https://", ignoreCase = true) -> candidate
            isLocalOrPrivateHost(candidate) -> "http://$candidate"
            else -> "https://$candidate"
        }
        return withScheme.trimEnd('/')
    }

    fun join(
        baseUrl: String,
        path: String,
        query: Map<String, String> = emptyMap(),
        fallbackBaseUrl: String = "",
    ): String {
        val normalizedBase = normalizeBaseUrl(baseUrl, fallbackBaseUrl)
        val cleanPath = path.trim()
        val combined = when {
            cleanPath.isEmpty() -> normalizedBase
            cleanPath == "/" -> "$normalizedBase/"
            else -> {
                val suffix = if (cleanPath.startsWith("/")) cleanPath else "/$cleanPath"
                when {
                    // Prevent duplicating "/api/v1" if baseUrl already includes "/api/v1"
                    suffix.startsWith("/api/v1/", ignoreCase = true) &&
                        normalizedBase.endsWith("/api/v1", ignoreCase = true) ->
                        normalizedBase.dropLast("/api/v1".length) + suffix
                    // Prevent duplicating exact suffix (e.g. "/chat/completions")
                    normalizedBase.endsWith(suffix, ignoreCase = true) -> normalizedBase
                    else -> "$normalizedBase$suffix"
                }
            }
        }
        if (query.isEmpty()) return combined
        val qs = query.entries
            .filter { it.key.isNotBlank() }
            .joinToString("&") { (k, v) -> "${encodeQuery(k)}=${encodeQuery(v)}" }
        return if (qs.isEmpty()) combined else "$combined?$qs"
    }

    fun encodeSegment(segment: String): String =
        URLEncoder.encode(segment.trim(), "UTF-8").replace("+", "%20")

    private fun encodeQuery(value: String): String =
        URLEncoder.encode(value, "UTF-8")

    fun isLocalOrPrivateHost(hostOrAuthority: String): Boolean {
        val clean = hostOrAuthority.trim().lowercase()
            .substringBefore("/")
            .substringBefore(":")
            .removeSurrounding("[", "]")
        return clean == "localhost" ||
            clean.endsWith(".local") ||
            clean.startsWith("192.168.") ||
            clean.startsWith("10.") ||
            clean.startsWith("127.") ||
            private172Regex.containsMatchIn(clean)
    }
}
