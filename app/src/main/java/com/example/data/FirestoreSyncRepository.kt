package com.example.data

import android.content.Context
import android.util.Log
import com.example.R
import com.example.i18n.AppLanguage
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.tasks.await
import org.json.JSONArray
import org.json.JSONObject

enum class OperationType(val value: String) {
    CREATE("create"),
    UPDATE("update"),
    DELETE("delete"),
    LIST("list"),
    GET("get"),
    WRITE("write"),
}

fun handleFirestoreError(exception: Throwable, operationType: OperationType, path: String?): String {
    val causes = generateSequence(exception) { it.cause }
    val rootError = causes.firstOrNull { it is FirebaseFirestoreException }
        ?: causes.firstOrNull { it !is CancellationException }
        ?: exception

    val currentUser = FirebaseAuth.getInstance().currentUser
    val providerInfoList = currentUser?.providerData?.map { provider ->
        JSONObject().apply {
            put("providerId", provider.providerId)
            put("email", provider.email)
        }
    } ?: emptyList()

    val authInfoJson = JSONObject().apply {
        put("userId", currentUser?.uid)
        put("email", currentUser?.email)
        put("emailVerified", currentUser?.isEmailVerified)
        put("tenantId", currentUser?.tenantId)
        put("providerInfo", JSONArray(providerInfoList))
    }

    val errorInfoJson = JSONObject().apply {
        put("error", rootError.message ?: rootError.toString())
        put("operationType", operationType.value)
        put("path", path)
        put("authInfo", authInfoJson)
    }

    val jsonString = errorInfoJson.toString()
    Log.e("FirestoreError", "Firestore Error: $jsonString")
    return jsonString
}

data class RemoteSnapshotBundle(
    val workouts: List<WorkoutItem>,
    val meals: List<MealItem>,
    val weights: List<WeightItem>,
    val ratings: List<DailyRatingItem>,
    val goals: UserGoals?,
    val themeMode: ThemeMode?,
    val language: AppLanguage?,
)

class FirestoreSyncRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth,
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String =
        auth.currentUser?.uid?.takeIf { it.isNotBlank() }
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")

    private fun sanitizeDocId(raw: String): String =
        raw.replace(Regex("[^a-zA-Z0-9_\\-]"), "_").take(120).ifBlank { "item_${System.currentTimeMillis()}" }

    suspend fun upsertWorkout(item: WorkoutItem): Result<Unit> {
        val safeId = sanitizeDocId(item.id)
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "users/$uid/workouts/$safeId"
        return try {
            val docRef = db.collection("users").document(uid).collection("workouts").document(safeId)
            val existing = docRef.get().await()
            if (existing.exists()) {
                docRef.update(item.toFirestoreUpdateMap()).await()
            } else {
                docRef.set(item.toFirestoreCreateMap(uid)).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteWorkout(id: String): Result<Unit> {
        val safeId = sanitizeDocId(id)
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "users/$uid/workouts/$safeId"
        return try {
            db.collection("users").document(uid).collection("workouts").document(safeId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun upsertMeal(item: MealItem): Result<Unit> {
        val safeId = sanitizeDocId(item.id)
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "users/$uid/meals/$safeId"
        return try {
            val docRef = db.collection("users").document(uid).collection("meals").document(safeId)
            val existing = docRef.get().await()
            if (existing.exists()) {
                docRef.update(item.toFirestoreUpdateMap()).await()
            } else {
                docRef.set(item.toFirestoreCreateMap(uid)).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteMeal(id: String): Result<Unit> {
        val safeId = sanitizeDocId(id)
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "users/$uid/meals/$safeId"
        return try {
            db.collection("users").document(uid).collection("meals").document(safeId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun upsertWeight(item: WeightItem): Result<Unit> {
        val safeId = sanitizeDocId(item.id)
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "users/$uid/weights/$safeId"
        return try {
            val docRef = db.collection("users").document(uid).collection("weights").document(safeId)
            val existing = docRef.get().await()
            if (existing.exists()) {
                docRef.update(item.toFirestoreUpdateMap()).await()
            } else {
                docRef.set(item.toFirestoreCreateMap(uid)).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteWeight(id: String): Result<Unit> {
        val safeId = sanitizeDocId(id)
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "users/$uid/weights/$safeId"
        return try {
            db.collection("users").document(uid).collection("weights").document(safeId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun upsertRating(item: DailyRatingItem): Result<Unit> {
        val safeId = sanitizeDocId(item.dateKey)
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "users/$uid/ratings/$safeId"
        return try {
            val docRef = db.collection("users").document(uid).collection("ratings").document(safeId)
            val existing = docRef.get().await()
            if (existing.exists()) {
                docRef.update(item.toFirestoreUpdateMap()).await()
            } else {
                docRef.set(item.toFirestoreCreateMap(uid)).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun upsertSettings(
        goals: UserGoals,
        language: AppLanguage,
        themeMode: ThemeMode,
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "users/$uid/profile/settings"
        return try {
            val docRef = db.collection("users").document(uid).collection("profile").document("settings")
            val existing = docRef.get().await()
            if (existing.exists()) {
                docRef.update(
                    mapOf(
                        "dailyCalorieBurnGoal" to goals.dailyCalorieBurnGoal.coerceIn(100, 5000),
                        "dailyCalorieIntakeGoal" to goals.dailyCalorieIntakeGoal.coerceIn(800, 8000),
                        "targetWeightKg" to goals.targetWeightKg.coerceIn(20.0, 400.0),
                        "preferredLanguage" to language.code,
                        "themeMode" to themeMode.name,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            } else {
                docRef.set(
                    mapOf(
                        "userId" to uid,
                        "dailyCalorieBurnGoal" to goals.dailyCalorieBurnGoal.coerceIn(100, 5000),
                        "dailyCalorieIntakeGoal" to goals.dailyCalorieIntakeGoal.coerceIn(800, 8000),
                        "targetWeightKg" to goals.targetWeightKg.coerceIn(20.0, 400.0),
                        "preferredLanguage" to language.code,
                        "themeMode" to themeMode.name,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun fetchAll(): Result<RemoteSnapshotBundle> {
        val uid = try {
            requireUserId()
        } catch (e: Exception) {
            return Result.failure(e)
        }
        return try {
            val userDoc = db.collection("users").document(uid)
            val est = DocumentSnapshot.ServerTimestampBehavior.ESTIMATE

            val workouts = userDoc.collection("workouts").get().await()
                .toObjects(FirestoreWorkoutDto::class.java, est)
                .map { dto ->
                    WorkoutItem(
                        id = dto.id,
                        title = dto.title,
                        category = WorkoutCategory.fromRaw(dto.category),
                        durationMinutes = dto.durationMinutes.toInt(),
                        caloriesBurned = dto.caloriesBurned?.toInt(),
                        completed = dto.completed,
                        dateKey = dto.dateKey,
                        notes = dto.notes.orEmpty(),
                        updatedAtMs = dto.updatedAt?.toDate()?.time ?: System.currentTimeMillis(),
                    )
                }

            val meals = userDoc.collection("meals").get().await()
                .toObjects(FirestoreMealDto::class.java, est)
                .map { dto ->
                    MealItem(
                        id = dto.id,
                        name = dto.name,
                        mealType = MealType.fromRaw(dto.mealType),
                        calories = dto.calories?.toInt(),
                        proteinGrams = dto.proteinGrams?.toInt(),
                        carbsGrams = dto.carbsGrams?.toInt(),
                        fatGrams = dto.fatGrams?.toInt(),
                        dateKey = dto.dateKey,
                        updatedAtMs = dto.updatedAt?.toDate()?.time ?: System.currentTimeMillis(),
                    )
                }

            val weights = userDoc.collection("weights").get().await()
                .toObjects(FirestoreWeightDto::class.java, est)
                .map { dto ->
                    WeightItem(
                        id = dto.id,
                        weightKg = dto.weightKg,
                        dateKey = dto.dateKey,
                        note = dto.note.orEmpty(),
                        updatedAtMs = dto.updatedAt?.toDate()?.time ?: System.currentTimeMillis(),
                    )
                }

            val ratings = userDoc.collection("ratings").get().await()
                .toObjects(FirestoreRatingDto::class.java, est)
                .map { dto ->
                    DailyRatingItem(
                        dateKey = dto.dateKey,
                        score = dto.score.toInt().coerceIn(1, 10),
                        tags = dto.tags,
                        note = dto.note.orEmpty(),
                        updatedAtMs = dto.updatedAt?.toDate()?.time ?: System.currentTimeMillis(),
                    )
                }

            val settingsSnap = userDoc.collection("profile").document("settings").get().await()
            val settingsData = settingsSnap.data
            val goals = if (settingsData != null) {
                UserGoals(
                    dailyCalorieBurnGoal = (settingsData["dailyCalorieBurnGoal"] as? Number)?.toInt() ?: 600,
                    dailyCalorieIntakeGoal = (settingsData["dailyCalorieIntakeGoal"] as? Number)?.toInt() ?: 2200,
                    targetWeightKg = (settingsData["targetWeightKg"] as? Number)?.toDouble() ?: 70.0,
                )
            } else null
            val themeMode = settingsData?.get("themeMode")?.toString()?.let { ThemeMode.fromRaw(it) }
            val language = settingsData?.get("preferredLanguage")?.toString()?.let { AppLanguage.fromCode(it) }

            Result.success(
                RemoteSnapshotBundle(
                    workouts = workouts,
                    meals = meals,
                    weights = weights,
                    ratings = ratings,
                    goals = goals,
                    themeMode = themeMode,
                    language = language,
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, "users/$uid")
            Result.failure(e)
        }
    }
}
