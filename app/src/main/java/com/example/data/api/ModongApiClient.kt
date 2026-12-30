package com.example.data.api

import com.example.network.ApiHosts
import com.example.network.ApiPaths
import com.example.network.ApiUrl
import com.example.network.AppHttpClient
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory

/**
 * MODONG REST API client built on the global [ApiHosts] + [ApiPaths] + [AppHttpClient] layer.
 * Covers all endpoints in the official MODONG Mobile API integration doc.
 */
class ModongApiClient(
    defaultBaseUrl: String = ApiHosts.SYNC_API,
) {
    private val moshi: Moshi = Moshi.Builder()
        .addLast(KotlinJsonAdapterFactory())
        .build()

    // Retrofit requires a valid base URL at creation; every request overrides it via @Url (基础域名 + 接口路径).
    private val safeRetrofitBase: String = ApiHosts.SYNC_API
        .takeIf { it.startsWith("http://") || it.startsWith("https://") }
        ?.let { "$it/" }
        ?: "http://localhost/"

    private val service: ModongApiService = Retrofit.Builder()
        .baseUrl(safeRetrofitBase)
        .client(AppHttpClient.shared)
        .addConverterFactory(MoshiConverterFactory.create(moshi))
        .build()
        .create(ModongApiService::class.java)

    @Volatile
    private var currentBaseUrl: String = ApiUrl.normalizeBaseUrl(defaultBaseUrl, ApiHosts.SYNC_API)

    fun updateBaseUrl(newBaseUrl: String) {
        currentBaseUrl = ApiUrl.normalizeBaseUrl(newBaseUrl, ApiHosts.SYNC_API)
    }

    fun getBaseUrl(): String = currentBaseUrl

    fun buildUrl(path: String): String = ApiUrl.join(currentBaseUrl, path, fallbackBaseUrl = ApiHosts.SYNC_API)

    private fun bearerHeader(token: String): String = "Bearer ${token.trim()}"

    private suspend fun <T> safeCall(
        path: String,
        block: suspend (ModongApiService, String) -> T,
    ): Result<T> {
        val fullUrl = buildUrl(path)
        return try {
            Result.success(block(service, fullUrl))
        } catch (e: Exception) {
            Result.failure(AppHttpClient.toUserError(fullUrl, e))
        }
    }

    // 二、健康检查
    suspend fun health(): Result<ApiHealthResponse> =
        safeCall(ApiPaths.HEALTH) { api, url -> api.health(url) }

    // 四、认证与账号
    suspend fun sendCode(phone: String?, email: String?, purpose: String): Result<SendCodeResponse> =
        safeCall(ApiPaths.AUTH_SEND_CODE) { api, url ->
            api.sendCode(
                url = url,
                body = SendCodeRequest(
                    phone = phone?.trim()?.ifBlank { null },
                    email = email?.trim()?.ifBlank { null },
                    purpose = purpose,
                ),
            )
        }

    suspend fun register(
        phone: String,
        email: String,
        code: String,
        password: String,
        nickname: String?,
    ): Result<AuthTokenResponse> = safeCall(ApiPaths.AUTH_REGISTER) { api, url ->
        api.register(
            url = url,
            body = RegisterRequest(
                phone = phone.trim(),
                email = email.trim(),
                code = code.trim(),
                password = password,
                nickname = nickname?.trim()?.ifBlank { null },
            ),
        )
    }

    suspend fun loginPassword(phone: String, password: String): Result<AuthTokenResponse> =
        safeCall(ApiPaths.AUTH_LOGIN) { api, url ->
            api.login(
                url = url,
                body = LoginRequest(phone = phone.trim(), loginType = "password", password = password),
            )
        }

    suspend fun loginCode(phone: String, code: String): Result<AuthTokenResponse> =
        safeCall(ApiPaths.AUTH_LOGIN) { api, url ->
            api.login(
                url = url,
                body = LoginRequest(phone = phone.trim(), loginType = "code", code = code.trim()),
            )
        }

    suspend fun forgotPassword(
        phone: String?,
        email: String?,
        code: String,
        newPassword: String,
    ): Result<ApiMessageResponse> = safeCall(ApiPaths.AUTH_FORGOT_PASSWORD) { api, url ->
        api.forgotPassword(
            url = url,
            body = ForgotPasswordRequest(
                phone = phone?.trim()?.ifBlank { null },
                email = email?.trim()?.ifBlank { null },
                code = code.trim(),
                newPassword = newPassword,
            ),
        )
    }

    suspend fun me(token: String): Result<ApiUserDto> =
        safeCall(ApiPaths.AUTH_ME) { api, url -> api.me(url, bearerHeader(token)) }

    suspend fun refresh(token: String): Result<AuthTokenResponse> =
        safeCall(ApiPaths.AUTH_REFRESH) { api, url -> api.refresh(url, bearerHeader(token)) }

    suspend fun logout(token: String): Result<ApiMessageResponse> =
        safeCall(ApiPaths.AUTH_LOGOUT) { api, url -> api.logout(url, bearerHeader(token)) }

    // 五、训练计划
    suspend fun listTrainingPlans(
        token: String,
        status: String? = null,
        goalType: String? = null,
    ): Result<List<TrainingPlanDto>> = safeCall(ApiPaths.TRAINING_PLANS) { api, url ->
        api.listTrainingPlans(url, bearerHeader(token), status, goalType)
    }

    suspend fun getTrainingPlan(token: String, id: String): Result<TrainingPlanDto> =
        safeCall(ApiPaths.trainingPlanById(id)) { api, url ->
            api.getTrainingPlan(url, bearerHeader(token))
        }

    suspend fun createTrainingPlan(
        token: String,
        body: CreateTrainingPlanRequest,
    ): Result<TrainingPlanDto> = safeCall(ApiPaths.TRAINING_PLANS) { api, url ->
        api.createTrainingPlan(url, bearerHeader(token), body)
    }

    suspend fun updateTrainingPlan(
        token: String,
        id: String,
        body: UpdateTrainingPlanRequest,
    ): Result<TrainingPlanDto> = safeCall(ApiPaths.trainingPlanById(id)) { api, url ->
        api.updateTrainingPlan(url, bearerHeader(token), body)
    }

    suspend fun deleteTrainingPlan(token: String, id: String): Result<ApiMessageResponse> =
        safeCall(ApiPaths.trainingPlanById(id)) { api, url ->
            api.deleteTrainingPlan(url, bearerHeader(token))
        }

    // 六、力量与拉伸记录
    suspend fun listStrengthWorkouts(
        token: String,
        type: String? = null,
        startDate: String? = null,
        endDate: String? = null,
    ): Result<List<StrengthWorkoutDto>> = safeCall(ApiPaths.WORKOUTS_STRENGTH) { api, url ->
        api.listStrengthWorkouts(url, bearerHeader(token), type, startDate, endDate)
    }

    suspend fun createStrengthWorkout(
        token: String,
        body: CreateStrengthWorkoutRequest,
    ): Result<StrengthWorkoutDto> = safeCall(ApiPaths.WORKOUTS_STRENGTH) { api, url ->
        api.createStrengthWorkout(url, bearerHeader(token), body)
    }

    suspend fun deleteStrengthWorkout(token: String, id: String): Result<ApiMessageResponse> =
        safeCall(ApiPaths.strengthWorkoutById(id)) { api, url ->
            api.deleteStrengthWorkout(url, bearerHeader(token))
        }

    // 六、有氧训练记录
    suspend fun listCardioWorkouts(
        token: String,
        mode: String? = null,
        startDate: String? = null,
        endDate: String? = null,
    ): Result<List<CardioWorkoutDto>> = safeCall(ApiPaths.WORKOUTS_CARDIO) { api, url ->
        api.listCardioWorkouts(url, bearerHeader(token), mode, startDate, endDate)
    }

    suspend fun createCardioWorkout(
        token: String,
        body: CreateCardioWorkoutRequest,
    ): Result<CardioWorkoutDto> = safeCall(ApiPaths.WORKOUTS_CARDIO) { api, url ->
        api.createCardioWorkout(url, bearerHeader(token), body)
    }

    suspend fun deleteCardioWorkout(token: String, id: String): Result<ApiMessageResponse> =
        safeCall(ApiPaths.cardioWorkoutById(id)) { api, url ->
            api.deleteCardioWorkout(url, bearerHeader(token))
        }

    // 七、数据统计
    suspend fun statsOverview(token: String, range: String = "7d"): Result<StatsOverviewResponse> =
        safeCall(ApiPaths.STATS_OVERVIEW) { api, url ->
            api.statsOverview(url, bearerHeader(token), range)
        }

    // 八、体重数据
    suspend fun getWeightHistory(token: String): Result<WeightHistoryResponse> =
        safeCall(ApiPaths.METRICS_WEIGHT) { api, url ->
            api.getWeightHistory(url, bearerHeader(token))
        }

    suspend fun upsertWeight(token: String, body: UpsertWeightRequest): Result<WeightRecordDto> =
        safeCall(ApiPaths.METRICS_WEIGHT) { api, url ->
            api.upsertWeight(url, bearerHeader(token), body)
        }

    suspend fun deleteWeight(token: String, id: String): Result<ApiMessageResponse> =
        safeCall(ApiPaths.weightById(id)) { api, url ->
            api.deleteWeight(url, bearerHeader(token))
        }

    // 九、每日目标
    suspend fun getDailyGoals(token: String, date: String? = null): Result<DailyGoalsDto> =
        safeCall(ApiPaths.GOALS_DAILY) { api, url ->
            api.getDailyGoals(url, bearerHeader(token), date)
        }

    suspend fun updateDailyGoals(
        token: String,
        body: UpdateDailyGoalsRequest,
    ): Result<DailyGoalsDto> = safeCall(ApiPaths.GOALS_DAILY) { api, url ->
        api.updateDailyGoals(url, bearerHeader(token), body)
    }

    suspend fun syncDailySteps(token: String, steps: Int): Result<ApiMessageResponse> =
        safeCall(ApiPaths.GOALS_DAILY_PROGRESS) { api, url ->
            api.updateDailyProgress(url, bearerHeader(token), DailyStepsProgressRequest(steps = steps))
        }
}
