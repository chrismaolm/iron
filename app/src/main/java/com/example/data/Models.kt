package com.example.data

import androidx.annotation.DrawableRes
import androidx.annotation.Keep
import androidx.compose.runtime.Immutable
import com.example.R
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

private fun dateKeyFormatter(): SimpleDateFormat =
    SimpleDateFormat("yyyy-MM-dd", Locale.US)

fun todayDateKey(): String = dateKeyFormatter().format(Date())

fun dateKeyDaysAgo(days: Long): String {
    val cal = Calendar.getInstance()
    cal.add(Calendar.DAY_OF_YEAR, -days.toInt())
    return dateKeyFormatter().format(cal.time)
}

fun shiftDateKey(dateKey: String, deltaDays: Long): String {
    val fmt = dateKeyFormatter()
    val parsed = runCatching { fmt.parse(dateKey) }.getOrNull() ?: Date()
    val cal = Calendar.getInstance().apply { time = parsed }
    cal.add(Calendar.DAY_OF_YEAR, deltaDays.toInt())
    val today = Calendar.getInstance()
    val result = if (cal.after(today)) today.time else cal.time
    return fmt.format(result)
}

fun shortDateLabel(dateKey: String): String {
    val parts = dateKey.split("-")
    return if (parts.size == 3) {
        "${parts[1].trimStart('0').ifEmpty { "0" }}/${parts[2].trimStart('0').ifEmpty { "0" }}"
    } else dateKey.takeLast(5)
}

enum class ThemeMode {
    SYSTEM, LIGHT, DARK;

    companion object {
        fun fromRaw(raw: String?): ThemeMode =
            entries.firstOrNull { it.name == raw } ?: SYSTEM
    }
}

enum class WorkoutCategory {
    STRENGTH, CARDIO, HIIT, MOBILITY;

    companion object {
        fun fromRaw(raw: String?): WorkoutCategory =
            entries.firstOrNull { it.name == raw } ?: STRENGTH
    }
}

enum class MealType {
    BREAKFAST, LUNCH, DINNER, SNACK;

    companion object {
        fun fromRaw(raw: String?): MealType =
            entries.firstOrNull { it.name == raw } ?: LUNCH
    }
}

enum class StatsRange(val days: Int, val label: String) {
    WEEK(7, "7D"),
    MONTH(30, "30D"),
    QUARTER(90, "90D"),
}

@Immutable
data class WorkoutItem(
    val id: String,
    val title: String,
    val category: WorkoutCategory,
    val durationMinutes: Int,
    val caloriesBurned: Int?,
    val completed: Boolean,
    val dateKey: String,
    val notes: String = "",
    val sets: Int? = null,
    val reps: Int? = null,
    val weightKg: Double? = null,
    val distanceKm: Double? = null,
    val avgPaceSecPerKm: Int? = null,
    val updatedAtMs: Long = System.currentTimeMillis(),
) {
    val strengthVolumeKg: Double
        get() {
            val s = sets ?: 0
            val r = reps ?: 0
            val w = weightKg ?: 0.0
            return if (s > 0 && r > 0 && w > 0.0) s * r * w else 0.0
        }
}

@Immutable
data class MealItem(
    val id: String,
    val name: String,
    val mealType: MealType,
    val calories: Int?,
    val proteinGrams: Int?,
    val carbsGrams: Int?,
    val fatGrams: Int?,
    val dateKey: String,
    val updatedAtMs: Long = System.currentTimeMillis(),
)

@Immutable
data class WeightItem(
    val id: String,
    val weightKg: Double,
    val dateKey: String,
    val note: String = "",
    val bodyFatPercent: Double? = null,
    val updatedAtMs: Long = System.currentTimeMillis(),
)

@Immutable
data class DailyRatingItem(
    val dateKey: String,
    val score: Int,
    val tags: List<String>,
    val note: String = "",
    val updatedAtMs: Long = System.currentTimeMillis(),
)

@Immutable
data class UserGoals(
    val dailyCalorieBurnGoal: Int = 600,
    val dailyCalorieIntakeGoal: Int = 2200,
    val targetWeightKg: Double = 70.0,
    val dailyDurationGoalMinutes: Int = 45,
    val dailyDistanceKmGoal: Double = 5.0,
    val dailyStepsGoal: Int = 8000,
    val todaySteps: Int = 4200,
    val dailyVolumeKgGoal: Int = 4000,
)

@Immutable
data class AuthUser(
    val uid: String,
    val displayName: String,
    val email: String,
    val photoUrl: String?,
)

@Immutable
data class ModongAuthSession(
    val phone: String = "",
    val email: String = "",
    val nickname: String = "",
    val token: String = "",
    val expiresAtMs: Long = 0L,
) {
    val isLoggedIn: Boolean get() = token.isNotBlank() && phone.isNotBlank()
}

@Immutable
data class PumpQuoteSpec(
    val id: Int,
    @DrawableRes val imageRes: Int,
    val accentHex: Long,
)

val PumpQuoteSpecs = listOf(
    PumpQuoteSpec(id = 0, imageRes = R.drawable.img_pump_iron, accentHex = 0xFF1F1412),
    PumpQuoteSpec(id = 1, imageRes = R.drawable.img_pump_sprinter, accentHex = 0xFF23130E),
    PumpQuoteSpec(id = 2, imageRes = R.drawable.img_pump_boxer, accentHex = 0xFF1C1314),
    PumpQuoteSpec(id = 3, imageRes = R.drawable.img_pump_rings, accentHex = 0xFF1C1611),
)

@Immutable
data class DayMetricPoint(
    val dateKey: String,
    val shortLabel: String,
    val burnedKcal: Int,
    val intakeKcal: Int,
    val durationMinutes: Int,
    val weightKg: Double?,
    val ratingScore: Int?,
)

@Immutable
data class WeeklyReportSummary(
    val startDateKey: String,
    val endDateKey: String,
    val totalBurnedKcal: Int,
    val totalIntakeKcal: Int,
    val totalDurationMinutes: Int,
    val completedWorkouts: Int,
    val totalWorkouts: Int,
    val averageWeightKg: Double?,
    val weightDeltaKg: Double?,
    val averageSelfRating: Double?,
    val dailyRatings: List<Pair<String, Int>>,
    val streakDays: Int,
)

sealed interface SyncStatus {
    data object Idle : SyncStatus
    data object Syncing : SyncStatus
    data class Synced(val epochMs: Long) : SyncStatus
    data class Error(val message: String) : SyncStatus
}

// --- Firestore DTOs (strict 1:1 parity with firestore.rules) ---

@Keep
@IgnoreExtraProperties
data class FirestoreWorkoutDto(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val category: String = WorkoutCategory.STRENGTH.name,
    val durationMinutes: Long = 0L,
    val caloriesBurned: Long? = null,
    val completed: Boolean = false,
    val dateKey: String = todayDateKey(),
    val notes: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class FirestoreMealDto(
    @DocumentId val id: String = "",
    val userId: String = "",
    val name: String = "",
    val mealType: String = MealType.LUNCH.name,
    val calories: Long? = null,
    val proteinGrams: Long? = null,
    val carbsGrams: Long? = null,
    val fatGrams: Long? = null,
    val dateKey: String = todayDateKey(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class FirestoreWeightDto(
    @DocumentId val id: String = "",
    val userId: String = "",
    val weightKg: Double = 70.0,
    val dateKey: String = todayDateKey(),
    val note: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class FirestoreRatingDto(
    @DocumentId val id: String = "",
    val userId: String = "",
    val dateKey: String = todayDateKey(),
    val score: Long = 8L,
    val tags: List<String> = emptyList(),
    val note: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

fun WorkoutItem.toFirestoreCreateMap(uid: String): Map<String, Any> {
    val base = mutableMapOf<String, Any?>(
        "userId" to uid,
        "title" to title.trim().take(100),
        "category" to category.name,
        "durationMinutes" to durationMinutes.coerceIn(0, 600),
        "caloriesBurned" to (caloriesBurned ?: 0).coerceIn(0, 5000),
        "completed" to completed,
        "dateKey" to dateKey,
        "notes" to notes.trim().take(300).ifBlank { null },
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp(),
    )
    @Suppress("UNCHECKED_CAST")
    return base.filterValues { it != null } as Map<String, Any>
}

fun WorkoutItem.toFirestoreUpdateMap(): Map<String, Any> {
    val base = mutableMapOf<String, Any?>(
        "title" to title.trim().take(100),
        "category" to category.name,
        "durationMinutes" to durationMinutes.coerceIn(0, 600),
        "caloriesBurned" to (caloriesBurned ?: 0).coerceIn(0, 5000),
        "completed" to completed,
        "dateKey" to dateKey,
        "notes" to notes.trim().take(300).ifBlank { null },
        "updatedAt" to FieldValue.serverTimestamp(),
    )
    @Suppress("UNCHECKED_CAST")
    return base.filterValues { it != null } as Map<String, Any>
}

fun MealItem.toFirestoreCreateMap(uid: String): Map<String, Any> = mapOf(
    "userId" to uid,
    "name" to name.trim().take(100),
    "mealType" to mealType.name,
    "calories" to (calories ?: 0).coerceIn(0, 6000),
    "proteinGrams" to (proteinGrams ?: 0).coerceIn(0, 500),
    "carbsGrams" to (carbsGrams ?: 0).coerceIn(0, 800),
    "fatGrams" to (fatGrams ?: 0).coerceIn(0, 400),
    "dateKey" to dateKey,
    "createdAt" to FieldValue.serverTimestamp(),
    "updatedAt" to FieldValue.serverTimestamp(),
)

fun MealItem.toFirestoreUpdateMap(): Map<String, Any> = mapOf(
    "name" to name.trim().take(100),
    "mealType" to mealType.name,
    "calories" to (calories ?: 0).coerceIn(0, 6000),
    "proteinGrams" to (proteinGrams ?: 0).coerceIn(0, 500),
    "carbsGrams" to (carbsGrams ?: 0).coerceIn(0, 800),
    "fatGrams" to (fatGrams ?: 0).coerceIn(0, 400),
    "dateKey" to dateKey,
    "updatedAt" to FieldValue.serverTimestamp(),
)

fun WeightItem.toFirestoreCreateMap(uid: String): Map<String, Any> {
    val base = mutableMapOf<String, Any?>(
        "userId" to uid,
        "weightKg" to weightKg.coerceIn(20.0, 400.0),
        "dateKey" to dateKey,
        "note" to note.trim().take(200).ifBlank { null },
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp(),
    )
    @Suppress("UNCHECKED_CAST")
    return base.filterValues { it != null } as Map<String, Any>
}

fun WeightItem.toFirestoreUpdateMap(): Map<String, Any> {
    val base = mutableMapOf<String, Any?>(
        "weightKg" to weightKg.coerceIn(20.0, 400.0),
        "dateKey" to dateKey,
        "note" to note.trim().take(200).ifBlank { null },
        "updatedAt" to FieldValue.serverTimestamp(),
    )
    @Suppress("UNCHECKED_CAST")
    return base.filterValues { it != null } as Map<String, Any>
}

fun DailyRatingItem.toFirestoreCreateMap(uid: String): Map<String, Any> {
    val cleanTags = tags.map { it.trim().take(40) }.filter { it.isNotEmpty() }.take(6)
    val base = mutableMapOf<String, Any?>(
        "userId" to uid,
        "dateKey" to dateKey,
        "score" to score.coerceIn(1, 10),
        "tags" to cleanTags,
        "note" to note.trim().take(300).ifBlank { null },
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp(),
    )
    @Suppress("UNCHECKED_CAST")
    return base.filterValues { it != null } as Map<String, Any>
}

fun DailyRatingItem.toFirestoreUpdateMap(): Map<String, Any> {
    val cleanTags = tags.map { it.trim().take(40) }.filter { it.isNotEmpty() }.take(6)
    val base = mutableMapOf<String, Any?>(
        "dateKey" to dateKey,
        "score" to score.coerceIn(1, 10),
        "tags" to cleanTags,
        "note" to note.trim().take(300).ifBlank { null },
        "updatedAt" to FieldValue.serverTimestamp(),
    )
    @Suppress("UNCHECKED_CAST")
    return base.filterValues { it != null } as Map<String, Any>
}
