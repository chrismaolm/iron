package com.example.data.api

import com.squareup.moshi.JsonClass

// --- 二、健康检查 GET /api/v1/health ---
@JsonClass(generateAdapter = true)
data class ApiHealthResponse(
    val ok: Boolean? = null,
    val service: String? = null,
    val version: String? = null,
    val storage: String? = null,
    val verificationChannel: String? = null,
    val timestamp: String? = null,
    val status: String? = null,
    val message: String? = null,
)

// --- 四、认证与账号 ---
@JsonClass(generateAdapter = true)
data class SendCodeRequest(
    val phone: String? = null,
    val email: String? = null,
    val purpose: String, // "login" | "register" | "reset_password"
)

@JsonClass(generateAdapter = true)
data class SendCodeResponse(
    val message: String? = null,
    val maskedEmail: String? = null,
    val debugCode: String? = null,
    val cooldownSeconds: Int? = null,
)

@JsonClass(generateAdapter = true)
data class RegisterRequest(
    val phone: String,
    val email: String,
    val code: String,
    val password: String,
    val nickname: String? = null,
)

@JsonClass(generateAdapter = true)
data class LoginRequest(
    val phone: String,
    val loginType: String, // "password" | "code"
    val password: String? = null,
    val code: String? = null,
)

@JsonClass(generateAdapter = true)
data class ForgotPasswordRequest(
    val phone: String? = null,
    val email: String? = null,
    val code: String,
    val newPassword: String,
)

@JsonClass(generateAdapter = true)
data class ApiUserDto(
    val id: String? = null,
    val phone: String? = null,
    val email: String? = null,
    val nickname: String? = null,
)

@JsonClass(generateAdapter = true)
data class AuthTokenResponse(
    val token: String? = null,
    val accessToken: String? = null,
    val expiresIn: Long? = null,
    val user: ApiUserDto? = null,
    val message: String? = null,
) {
    val resolvedToken: String get() = token?.takeIf { it.isNotBlank() } ?: accessToken.orEmpty()
}

@JsonClass(generateAdapter = true)
data class ApiMessageResponse(
    val ok: Boolean? = null,
    val message: String? = null,
    val success: Boolean? = null,
)

@JsonClass(generateAdapter = true)
data class ApiErrorResponse(
    val code: String? = null,
    val message: String? = null,
)

// --- 五、训练计划 ---
@JsonClass(generateAdapter = true)
data class ExerciseItemDto(
    val name: String,
    val sets: Int? = null,
    val reps: Int? = null,
    val weight: Double? = null,
)

@JsonClass(generateAdapter = true)
data class TrainingPlanDto(
    val id: String? = null,
    val title: String,
    val goalType: String? = null, // e.g. "strength"
    val status: String? = null, // e.g. "active"
    val frequency: Int? = null,
    val items: List<ExerciseItemDto> = emptyList(),
    val createdAt: String? = null,
    val updatedAt: String? = null,
)

@JsonClass(generateAdapter = true)
data class CreateTrainingPlanRequest(
    val title: String,
    val goalType: String,
    val frequency: Int,
    val items: List<ExerciseItemDto> = emptyList(),
)

@JsonClass(generateAdapter = true)
data class UpdateTrainingPlanRequest(
    val title: String? = null,
    val status: String? = null,
    val goalType: String? = null,
    val frequency: Int? = null,
    val items: List<ExerciseItemDto>? = null,
)

// --- 六、力量与拉伸记录 ---
@JsonClass(generateAdapter = true)
data class StrengthWorkoutDto(
    val id: String? = null,
    val type: String? = null, // "strength" | "stretch"
    val date: String? = null, // YYYY-MM-DD
    val exercises: List<ExerciseItemDto> = emptyList(),
    val duration: Int? = null,
    val calories: Int? = null,
    val totalVolume: Double? = null,
    val createdAt: String? = null,
)

@JsonClass(generateAdapter = true)
data class CreateStrengthWorkoutRequest(
    val type: String, // "strength" | "stretch"
    val date: String, // YYYY-MM-DD
    val exercises: List<ExerciseItemDto> = emptyList(),
    val duration: Int,
    val calories: Int? = null,
)

// --- 六、有氧训练记录 ---
@JsonClass(generateAdapter = true)
data class CardioWorkoutDto(
    val id: String? = null,
    val mode: String? = null, // "running" | "cycling" | "swimming" ...
    val date: String? = null, // YYYY-MM-DD
    val distance: Double? = null,
    val duration: Int? = null,
    val calories: Int? = null,
    val paceMinPerKm: Double? = null,
    val createdAt: String? = null,
)

@JsonClass(generateAdapter = true)
data class CreateCardioWorkoutRequest(
    val mode: String,
    val date: String, // YYYY-MM-DD
    val distance: Double,
    val duration: Int,
)

// --- 七、数据统计 ---
@JsonClass(generateAdapter = true)
data class StatsTrendPointDto(
    val date: String? = null,
    val workouts: Int? = null,
    val duration: Int? = null,
    val calories: Int? = null,
    val weight: Double? = null,
)

@JsonClass(generateAdapter = true)
data class StatsOverviewResponse(
    val totalWorkouts: Int? = null,
    val totalDuration: Int? = null,
    val totalCalories: Int? = null,
    val currentStreak: Int? = null,
    val weightChange: Double? = null,
    val trends: List<StatsTrendPointDto> = emptyList(),
)

// --- 八、体重数据 ---
@JsonClass(generateAdapter = true)
data class WeightRecordDto(
    val id: String? = null,
    val weight: Double,
    val bodyFat: Double? = null,
    val date: String, // YYYY-MM-DD
    val note: String? = null,
    val createdAt: String? = null,
)

@JsonClass(generateAdapter = true)
data class WeightHistoryResponse(
    val records: List<WeightRecordDto> = emptyList(),
    val latest: WeightRecordDto? = null,
    val deltaKg: Double? = null,
)

@JsonClass(generateAdapter = true)
data class UpsertWeightRequest(
    val weight: Double,
    val bodyFat: Double? = null,
    val date: String, // YYYY-MM-DD
)

// --- 九、每日目标 ---
@JsonClass(generateAdapter = true)
data class DailyGoalsDto(
    val date: String? = null,
    val calories: Int? = null,
    val duration: Int? = null,
    val distance: Double? = null,
    val steps: Int? = null,
    val strengthVolume: Int? = null,
    val actualSteps: Int? = null,
    val actualCalories: Int? = null,
    val actualDuration: Int? = null,
    val actualDistance: Double? = null,
    val actualStrengthVolume: Double? = null,
)

@JsonClass(generateAdapter = true)
data class UpdateDailyGoalsRequest(
    val calories: Int,
    val duration: Int,
    val distance: Double,
    val steps: Int,
    val strengthVolume: Int,
)

@JsonClass(generateAdapter = true)
data class DailyStepsProgressRequest(
    val steps: Int,
)
