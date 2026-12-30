package com.example.data.api

import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.PATCH
import retrofit2.http.POST
import retrofit2.http.PUT
import retrofit2.http.Query
import retrofit2.http.Url

/**
 * Retrofit service matching the official MODONG Mobile API integration doc.
 * Every request uses an explicit full URL built via [com.example.network.ApiUrl.join]
 * (base domain from [com.example.network.ApiHosts] + path from [com.example.network.ApiPaths]).
 */
interface ModongApiService {
    // 二、健康检查
    @GET
    suspend fun health(@Url url: String): ApiHealthResponse

    // 四、认证与账号
    @POST
    suspend fun sendCode(
        @Url url: String,
        @Body body: SendCodeRequest,
    ): SendCodeResponse

    @POST
    suspend fun register(
        @Url url: String,
        @Body body: RegisterRequest,
    ): AuthTokenResponse

    @POST
    suspend fun login(
        @Url url: String,
        @Body body: LoginRequest,
    ): AuthTokenResponse

    @POST
    suspend fun forgotPassword(
        @Url url: String,
        @Body body: ForgotPasswordRequest,
    ): ApiMessageResponse

    @GET
    suspend fun me(
        @Url url: String,
        @Header("Authorization") bearer: String,
    ): ApiUserDto

    @POST
    suspend fun refresh(
        @Url url: String,
        @Header("Authorization") bearer: String,
    ): AuthTokenResponse

    @POST
    suspend fun logout(
        @Url url: String,
        @Header("Authorization") bearer: String,
    ): ApiMessageResponse

    // 五、训练计划
    @GET
    suspend fun listTrainingPlans(
        @Url url: String,
        @Header("Authorization") bearer: String,
        @Query("status") status: String? = null,
        @Query("goalType") goalType: String? = null,
    ): List<TrainingPlanDto>

    @GET
    suspend fun getTrainingPlan(
        @Url url: String,
        @Header("Authorization") bearer: String,
    ): TrainingPlanDto

    @POST
    suspend fun createTrainingPlan(
        @Url url: String,
        @Header("Authorization") bearer: String,
        @Body body: CreateTrainingPlanRequest,
    ): TrainingPlanDto

    @PATCH
    suspend fun updateTrainingPlan(
        @Url url: String,
        @Header("Authorization") bearer: String,
        @Body body: UpdateTrainingPlanRequest,
    ): TrainingPlanDto

    @DELETE
    suspend fun deleteTrainingPlan(
        @Url url: String,
        @Header("Authorization") bearer: String,
    ): ApiMessageResponse

    // 六、力量与拉伸记录
    @GET
    suspend fun listStrengthWorkouts(
        @Url url: String,
        @Header("Authorization") bearer: String,
        @Query("type") type: String? = null,
        @Query("startDate") startDate: String? = null,
        @Query("endDate") endDate: String? = null,
    ): List<StrengthWorkoutDto>

    @POST
    suspend fun createStrengthWorkout(
        @Url url: String,
        @Header("Authorization") bearer: String,
        @Body body: CreateStrengthWorkoutRequest,
    ): StrengthWorkoutDto

    @DELETE
    suspend fun deleteStrengthWorkout(
        @Url url: String,
        @Header("Authorization") bearer: String,
    ): ApiMessageResponse

    // 六、有氧训练记录
    @GET
    suspend fun listCardioWorkouts(
        @Url url: String,
        @Header("Authorization") bearer: String,
        @Query("mode") mode: String? = null,
        @Query("startDate") startDate: String? = null,
        @Query("endDate") endDate: String? = null,
    ): List<CardioWorkoutDto>

    @POST
    suspend fun createCardioWorkout(
        @Url url: String,
        @Header("Authorization") bearer: String,
        @Body body: CreateCardioWorkoutRequest,
    ): CardioWorkoutDto

    @DELETE
    suspend fun deleteCardioWorkout(
        @Url url: String,
        @Header("Authorization") bearer: String,
    ): ApiMessageResponse

    // 七、数据统计
    @GET
    suspend fun statsOverview(
        @Url url: String,
        @Header("Authorization") bearer: String,
        @Query("range") range: String = "7d",
    ): StatsOverviewResponse

    // 八、体重数据
    @GET
    suspend fun getWeightHistory(
        @Url url: String,
        @Header("Authorization") bearer: String,
    ): WeightHistoryResponse

    @POST
    suspend fun upsertWeight(
        @Url url: String,
        @Header("Authorization") bearer: String,
        @Body body: UpsertWeightRequest,
    ): WeightRecordDto

    @DELETE
    suspend fun deleteWeight(
        @Url url: String,
        @Header("Authorization") bearer: String,
    ): ApiMessageResponse

    // 九、每日目标
    @GET
    suspend fun getDailyGoals(
        @Url url: String,
        @Header("Authorization") bearer: String,
        @Query("date") date: String? = null,
    ): DailyGoalsDto

    @PUT
    suspend fun updateDailyGoals(
        @Url url: String,
        @Header("Authorization") bearer: String,
        @Body body: UpdateDailyGoalsRequest,
    ): DailyGoalsDto

    @PATCH
    suspend fun updateDailyProgress(
        @Url url: String,
        @Header("Authorization") bearer: String,
        @Body body: DailyStepsProgressRequest,
    ): ApiMessageResponse
}
