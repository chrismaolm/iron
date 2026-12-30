package com.example.network

import com.example.data.api.ApiErrorResponse
import com.squareup.moshi.JsonDataException
import com.squareup.moshi.JsonEncodingException
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import okhttp3.OkHttpClient
import retrofit2.HttpException
import java.io.IOException
import java.net.ConnectException
import java.net.Proxy
import java.net.ProxySelector
import java.net.SocketAddress
import java.net.SocketTimeoutException
import java.net.URI
import java.net.UnknownHostException
import java.net.UnknownServiceException
import java.util.concurrent.TimeUnit

/**
 * Structured REST API error carrying HTTP status code and backend error `code`.
 */
class ApiErrorException(
    val httpCode: Int,
    val errorCode: String?,
    override val message: String,
    cause: Throwable? = null,
) : IOException(message, cause) {
    val isUnauthorized: Boolean
        get() = httpCode == 401 || errorCode.equals("UNAUTHORIZED", ignoreCase = true)
}

/**
 * Shared OkHttp client factory & unified error formatter for the whole app.
 * Automatically bypasses phone Wi-Fi proxy/VPN settings for local/LAN hosts
 * while reusing a single connection pool across all API modules.
 */
object AppHttpClient {
    private val lanDirectProxySelector = object : ProxySelector() {
        private val systemDefault = ProxySelector.getDefault()

        override fun select(uri: URI?): List<Proxy> {
            val host = uri?.host.orEmpty()
            if (host.isNotEmpty() && ApiUrl.isLocalOrPrivateHost(host)) {
                return listOf(Proxy.NO_PROXY)
            }
            return systemDefault?.select(uri) ?: listOf(Proxy.NO_PROXY)
        }

        override fun connectFailed(uri: URI?, sa: SocketAddress?, ioe: IOException?) {
            val host = uri?.host.orEmpty()
            if (host.isEmpty() || !ApiUrl.isLocalOrPrivateHost(host)) {
                systemDefault?.connectFailed(uri, sa, ioe)
            }
        }
    }

    val shared: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .proxySelector(lanDirectProxySelector)
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(15, TimeUnit.SECONDS)
            .writeTimeout(15, TimeUnit.SECONDS)
            .retryOnConnectionFailure(true)
            .build()
    }

    fun client(
        connectTimeoutMs: Long = 10_000L,
        readTimeoutMs: Long = 15_000L,
        writeTimeoutMs: Long = 15_000L,
    ): OkHttpClient = shared.newBuilder()
        .connectTimeout(connectTimeoutMs, TimeUnit.MILLISECONDS)
        .readTimeout(readTimeoutMs, TimeUnit.MILLISECONDS)
        .writeTimeout(writeTimeoutMs, TimeUnit.MILLISECONDS)
        .build()

    private val errorAdapter by lazy {
        Moshi.Builder()
            .addLast(KotlinJsonAdapterFactory())
            .build()
            .adapter(ApiErrorResponse::class.java)
    }

    fun parseApiError(httpCode: Int, errorBody: String?): Pair<String?, String?> {
        val raw = errorBody?.trim().orEmpty()
        if (raw.isEmpty()) return null to null
        return runCatching {
            val parsed = errorAdapter.fromJson(raw)
            val code = parsed?.code?.trim()?.takeIf { it.isNotEmpty() }
            val message = parsed?.message?.trim()?.takeIf { it.isNotEmpty() }
            code to message
        }.getOrDefault(null to raw.take(240))
    }

    private fun friendlyMessageForCode(httpCode: Int, errorCode: String?, serverMessage: String?): String {
        if (!serverMessage.isNullOrBlank()) return serverMessage
        return when (errorCode?.uppercase()) {
            "UNAUTHORIZED" -> "登录已过期或凭证无效，请重新登录"
            "INVALID_CREDENTIALS" -> "手机号或密码错误"
            "VERIFICATION_CODE_EXPIRED" -> "验证码已过期，请重新获取"
            "VERIFICATION_CODE_COOLDOWN" -> "验证码发送过于频繁，请 60 秒后再试"
            "USER_NOT_FOUND" -> "用户不存在"
            "PHONE_ALREADY_REGISTERED" -> "该手机号已注册，请直接登录"
            else -> when (httpCode) {
                401 -> "登录已过期或凭证无效 (401)"
                403 -> "没有权限执行该操作 (403)"
                404 -> "接口路径不存在 (404)"
                429 -> "请求过于频繁，请稍后重试 (429)"
                else -> "服务响应异常 (HTTP $httpCode)"
            }
        }
    }

    fun toUserError(fullUrl: String, error: Throwable): IOException = when (error) {
        is ApiErrorException -> error
        is HttpException -> {
            val rawBody = runCatching { error.response()?.errorBody()?.string() }.getOrNull()
            val (code, serverMessage) = parseApiError(error.code(), rawBody)
            val msg = if (error.code() == 404 && serverMessage.isNullOrBlank()) {
                "接口路径不存在 (404)：$fullUrl"
            } else {
                friendlyMessageForCode(error.code(), code, serverMessage)
            }
            ApiErrorException(error.code(), code, msg, error)
        }
        is JsonEncodingException ->
            IOException("已连通 $fullUrl，但返回内容不是有效 JSON：${error.message}", error)
        is JsonDataException ->
            IOException("已连通 $fullUrl，但 JSON 字段不匹配：${error.message}", error)
        is UnknownServiceException ->
            IOException("系统拦截了 HTTP 明文请求 ($fullUrl)：${error.message}", error)
        is ConnectException ->
            IOException("连接被拒绝 ($fullUrl)：请确认后端监听 0.0.0.0 且端口正确（${error.message}）", error)
        is SocketTimeoutException ->
            IOException("连接超时 ($fullUrl)：请检查电脑防火墙是否放行端口、路由器 AP 隔离，或是否使用云端预览模拟器（云端无法访问局域网 IP）", error)
        is UnknownHostException ->
            IOException("无法解析主机地址 ($fullUrl)：${error.message}", error)
        is IOException ->
            IOException("无法连接接口 ($fullUrl) [${error.javaClass.simpleName}: ${error.message}]", error)
        else ->
            IOException("请求异常 ($fullUrl) [${error.javaClass.simpleName}: ${error.message}]", error)
    }
}
