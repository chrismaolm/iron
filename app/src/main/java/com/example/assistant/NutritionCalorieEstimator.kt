package com.example.assistant

import com.example.data.WorkoutItem
import com.squareup.moshi.Moshi
import com.squareup.moshi.Types

data class EstimatedMealNutrition(
    val calories: Int,
    val proteinGrams: Int,
    val carbsGrams: Int,
    val fatGrams: Int,
)

/**
 * Uses the configured AI assistant LLM gateway to estimate workout calories burned
 * and meal nutrition (calories, protein, carbs, fat) strictly as JSON.
 * Returns Result.failure whenever the assistant is unconfigured, offline, or returns invalid JSON
 * so callers leave fields null ("暂时不能提供数据").
 */
object NutritionCalorieEstimator {
    private val moshi: Moshi = Moshi.Builder().build()
    private val mapType = Types.newParameterizedType(Map::class.java, String::class.java, Any::class.java)
    private val mapAdapter = moshi.adapter<Map<String, Any?>>(mapType)
    private val jsonObjectRegex = Regex("\\{[^{}]*\\}")

    suspend fun estimateWorkoutCalories(
        client: OpenAiCompatibleAssistantClient,
        workout: WorkoutItem,
        userWeightKg: Double? = null,
    ): Result<Int> {
        val systemPrompt = "你是专业运动生理学热量估算引擎。只输出一行合法 JSON，格式：{\"calories\": 整数}，不要输出任何解释、单位或 Markdown。"
        val weightHint = userWeightKg?.let { "用户体重约 ${String.format("%.1f", it)}kg。" }.orEmpty()
        val extra = buildString {
            if (workout.notes.isNotBlank()) append("备注：${workout.notes}。")
            if (workout.sets != null && workout.reps != null) append("组数：${workout.sets}x${workout.reps}。")
            if (workout.weightKg != null) append("负重：${workout.weightKg}kg。")
            if (workout.distanceKm != null) append("距离：${workout.distanceKm}km。")
        }
        val userPrompt = "请估算本次训练消耗的千卡(kcal)：名称「${workout.title}」，类别 ${workout.category.name}，时长 ${workout.durationMinutes} 分钟。$weightHint$extra"

        return client.completeText(systemPrompt, userPrompt, maxTokens = 80).mapCatching { raw ->
            val obj = extractJsonMap(raw) ?: error("无法解析助手返回的热量 JSON")
            val calories = (obj["calories"] as? Number)?.toInt()
                ?: (obj["calories"] as? String)?.toDoubleOrNull()?.toInt()
                ?: error("缺少 calories 字段")
            require(calories in 1..5000) { "热量数值超出合理范围" }
            calories
        }
    }

    suspend fun estimateMealNutrition(
        client: OpenAiCompatibleAssistantClient,
        mealName: String,
        mealTypeLabel: String,
    ): Result<EstimatedMealNutrition> {
        val systemPrompt = "你是专业营养师热量估算引擎。只输出一行合法 JSON，格式：{\"calories\":整数,\"protein\":整数,\"carbs\":整数,\"fat\":整数}，单位分别为千卡(kcal)和克(g)。不要输出任何解释或 Markdown。"
        val userPrompt = "请估算这顿饮食的营养成分：餐次「$mealTypeLabel」，食物「$mealName」。按普通单人份估算。"

        return client.completeText(systemPrompt, userPrompt, maxTokens = 120).mapCatching { raw ->
            val obj = extractJsonMap(raw) ?: error("无法解析助手返回的营养 JSON")
            val calories = obj.readInt("calories") ?: error("缺少 calories 字段")
            val protein = obj.readInt("protein") ?: error("缺少 protein 字段")
            val carbs = obj.readInt("carbs") ?: error("缺少 carbs 字段")
            val fat = obj.readInt("fat") ?: error("缺少 fat 字段")
            require(calories in 1..6000) { "热量超出合理范围" }
            EstimatedMealNutrition(
                calories = calories,
                proteinGrams = protein.coerceIn(0, 500),
                carbsGrams = carbs.coerceIn(0, 800),
                fatGrams = fat.coerceIn(0, 400),
            )
        }
    }

    internal fun extractJsonMap(raw: String): Map<String, Any?>? {
        val cleaned = raw.trim()
            .removePrefix("```json")
            .removePrefix("```")
            .removeSuffix("```")
            .trim()
        val candidate = runCatching { mapAdapter.fromJson(cleaned) }.getOrNull()
        if (candidate != null) return candidate
        val match = jsonObjectRegex.find(cleaned)?.value ?: return null
        return runCatching { mapAdapter.fromJson(match) }.getOrNull()
    }

    private fun Map<String, Any?>.readInt(key: String): Int? =
        (this[key] as? Number)?.toInt()
            ?: (this[key] as? String)?.trim()?.toDoubleOrNull()?.toInt()
}
