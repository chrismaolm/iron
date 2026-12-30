package com.example

import com.example.assistant.OpenAiCompatibleAssistantClient
import com.example.data.api.ApiHealthResponse
import com.example.data.api.DailyStepsProgressRequest
import com.example.data.api.StatsOverviewResponse
import com.example.data.api.WeightHistoryResponse
import com.example.network.ApiHosts
import com.example.network.ApiPaths
import com.example.network.ApiUrl
import com.example.network.AppHttpClient
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ApiConfigTest {

    private val moshi = Moshi.Builder().addLast(KotlinJsonAdapterFactory()).build()

    @Test
    fun joinCombinesBaseDomainAndEndpointPathWithoutDoubleSlash() {
        assertEquals(
            "http://192.168.2.196:3000/api/v1/auth/login",
            ApiUrl.join("http://192.168.2.196:3000/", ApiPaths.AUTH_LOGIN),
        )
        assertEquals(
            "http://192.168.2.196:3000/api/v1/auth/send-code",
            ApiUrl.join("http://192.168.2.196:3000/api/v1", ApiPaths.AUTH_SEND_CODE),
        )
        assertEquals(
            "http://192.168.2.196:3000/api/v1/health",
            ApiUrl.join("http://192.168.2.196:3000", "api/v1/health"),
        )
        assertEquals(
            "http://192.168.2.196:3000/api/v1/health",
            ApiUrl.join("http://192.168.2.196:3000/api/v1", ApiPaths.HEALTH),
        )
    }

    @Test
    fun normalizeBaseUrlInfersSchemeForLanAndPublicHosts() {
        assertEquals("http://192.168.2.196:3000", ApiUrl.normalizeBaseUrl("192.168.2.196:3000/"))
        assertEquals("http://172.16.0.5:8080", ApiUrl.normalizeBaseUrl("172.16.0.5:8080"))
        assertEquals("https://api.example.com", ApiUrl.normalizeBaseUrl("api.example.com/"))
        assertEquals("http://fallback:9000", ApiUrl.normalizeBaseUrl("   ", "http://fallback:9000/"))
        assertTrue(ApiUrl.isLocalOrPrivateHost("192.168.2.196"))
        assertTrue(ApiUrl.isLocalOrPrivateHost("172.20.10.2:3000"))
        assertTrue(ApiUrl.isLocalOrPrivateHost("localhost"))
        assertFalse(ApiUrl.isLocalOrPrivateHost("developer.amd.com.cn"))
    }

    @Test
    fun joinPreservesSubpathEncodesSegmentsAndQueryParams() {
        assertEquals(
            "http://192.168.2.196:3000/proxy/api/v1/training-plans/plan%201",
            ApiUrl.join("http://192.168.2.196:3000/proxy/", ApiPaths.trainingPlanById("plan 1")),
        )
        assertEquals(
            "https://api.duckduckgo.com/?q=bench+press&format=json",
            ApiUrl.join(
                ApiHosts.WEB_SEARCH,
                ApiPaths.WEB_SEARCH_QUERY,
                linkedMapOf("q" to "bench press", "format" to "json"),
            ),
        )
    }

    @Test
    fun llmAndSyncHostsJoinCleanlyFromBuildConfig() {
        assertEquals(
            "${ApiUrl.normalizeBaseUrl(BuildConfig.SYNC_API_BASE_URL)}/api/v1/health",
            ApiUrl.join(ApiHosts.SYNC_API, ApiPaths.HEALTH),
        )
        assertEquals(
            "https://developer.amd.com.cn/radeon/api/v1/chat/completions",
            OpenAiCompatibleAssistantClient.resolveEndpointUrl("https://developer.amd.com.cn/radeon/api/v1/"),
        )
        assertEquals(
            "https://developer.amd.com.cn/radeon/api/v1/chat/completions",
            OpenAiCompatibleAssistantClient.resolveEndpointUrl("https://developer.amd.com.cn/radeon/api/v1/chat/completions"),
        )
        assertEquals(
            "http://192.168.2.196:8000/v1/chat/completions",
            OpenAiCompatibleAssistantClient.resolveEndpointUrl("192.168.2.196:8000/v1"),
        )
    }

    @Test
    fun parsesModongSpecResponsesAndErrorFormat() {
        val healthJson = """
            {
              "ok": true,
              "service": "modong-mobile-api",
              "version": "1.1.0",
              "storage": "mysql",
              "verificationChannel": "email",
              "timestamp": "2026-12-30T06:00:30.018Z"
            }
        """.trimIndent()
        val health = moshi.adapter(ApiHealthResponse::class.java).fromJson(healthJson)!!
        assertEquals(true, health.ok)
        assertEquals("modong-mobile-api", health.service)
        assertEquals("1.1.0", health.version)
        assertEquals("mysql", health.storage)
        assertEquals("email", health.verificationChannel)

        val statsJson = """
            {
              "totalWorkouts": 15,
              "totalDuration": 720,
              "totalCalories": 4500,
              "currentStreak": 5,
              "weightChange": -2.5,
              "trends": []
            }
        """.trimIndent()
        val stats = moshi.adapter(StatsOverviewResponse::class.java).fromJson(statsJson)!!
        assertEquals(15, stats.totalWorkouts)
        assertEquals(720, stats.totalDuration)
        assertEquals(4500, stats.totalCalories)
        assertEquals(5, stats.currentStreak)
        assertEquals(-2.5, stats.weightChange!!, 0.001)

        val weightJson = """
            {
              "records": [{"weight": 70.5, "bodyFat": 18.5, "date": "2026-12-30"}],
              "latest": {"weight": 70.5, "bodyFat": 18.5, "date": "2026-12-30"},
              "deltaKg": -2.5
            }
        """.trimIndent()
        val weight = moshi.adapter(WeightHistoryResponse::class.java).fromJson(weightJson)!!
        assertEquals(1, weight.records.size)
        assertEquals(70.5, weight.latest!!.weight, 0.001)
        assertEquals(-2.5, weight.deltaKg!!, 0.001)

        val stepsJson = moshi.adapter(DailyStepsProgressRequest::class.java)
            .toJson(DailyStepsProgressRequest(steps = 8500))
        assertEquals("""{"steps":8500}""", stepsJson)

        val (code, message) = AppHttpClient.parseApiError(
            401,
            """{"code":"INVALID_CREDENTIALS","message":"手机号或密码错误"}""",
        )
        assertEquals("INVALID_CREDENTIALS", code)
        assertEquals("手机号或密码错误", message)
    }
}
