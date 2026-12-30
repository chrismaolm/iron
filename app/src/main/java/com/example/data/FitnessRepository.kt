package com.example.data

import com.example.assistant.AuditLogEntry
import com.example.i18n.AppLanguage
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

class FitnessRepository(
    private val dao: FitnessDao,
    private val prefs: PreferencesRepository,
    private val cloud: FirestoreSyncRepository,
) {
    val workoutsFlow: Flow<List<WorkoutItem>> =
        dao.observeAllWorkouts().map { list -> list.map { it.toDomain() } }

    val mealsFlow: Flow<List<MealItem>> =
        dao.observeAllMeals().map { list -> list.map { it.toDomain() } }

    val weightsFlow: Flow<List<WeightItem>> =
        dao.observeAllWeights().map { list -> list.map { it.toDomain() } }

    val ratingsFlow: Flow<List<DailyRatingItem>> =
        dao.observeAllRatings().map { list -> list.map { it.toDomain() } }

    val prefsFlow: Flow<AppPrefs> = prefs.prefsFlow

    val assistantMessagesFlow: Flow<List<AssistantMessageEntity>> = dao.observeAssistantMessages()

    val auditLogsFlow: Flow<List<AuditLogEntry>> = dao.observeAuditLogs().map { rows ->
        rows.map { r ->
            AuditLogEntry(
                id = r.id,
                toolName = r.toolName,
                scope = r.scope,
                status = r.status,
                summary = r.summary,
                timestampMs = r.timestampMs,
            )
        }
    }

    suspend fun ensureSeeded() {
        val current = prefs.prefsFlow.first()
        if (!current.seededOnce) {
            seedSampleData()
            prefs.markSeededOnce()
        }
    }

    suspend fun seedSampleData() {
        dao.clearWorkouts()
        dao.clearMeals()
        dao.clearWeights()
        dao.clearRatings()
        dao.upsertWorkouts(SeedDataFactory.sampleWorkouts())
        dao.upsertMeals(SeedDataFactory.sampleMeals())
        dao.upsertWeights(SeedDataFactory.sampleWeights())
        dao.upsertRatings(SeedDataFactory.sampleRatings())
    }

    suspend fun saveWorkout(item: WorkoutItem, syncCloud: Boolean) {
        dao.upsertWorkout(item.toEntity())
        if (syncCloud) {
            cloud.upsertWorkout(item)
        }
    }

    suspend fun deleteWorkout(id: String, syncCloud: Boolean) {
        dao.deleteWorkout(id)
        if (syncCloud) {
            cloud.deleteWorkout(id)
        }
    }

    suspend fun saveMeal(item: MealItem, syncCloud: Boolean) {
        dao.upsertMeal(item.toEntity())
        if (syncCloud) {
            cloud.upsertMeal(item)
        }
    }

    suspend fun deleteMeal(id: String, syncCloud: Boolean) {
        dao.deleteMeal(id)
        if (syncCloud) {
            cloud.deleteMeal(id)
        }
    }

    suspend fun saveWeight(item: WeightItem, syncCloud: Boolean) {
        dao.upsertWeight(item.toEntity())
        if (syncCloud) {
            cloud.upsertWeight(item)
        }
    }

    suspend fun deleteWeight(id: String, syncCloud: Boolean) {
        dao.deleteWeight(id)
        if (syncCloud) {
            cloud.deleteWeight(id)
        }
    }

    suspend fun saveRating(item: DailyRatingItem, syncCloud: Boolean) {
        dao.upsertRating(item.toEntity())
        if (syncCloud) {
            cloud.upsertRating(item)
        }
    }

    suspend fun setThemeMode(mode: ThemeMode, syncCloud: Boolean) {
        prefs.setThemeMode(mode)
        if (syncCloud) {
            val p = prefs.prefsFlow.first()
            cloud.upsertSettings(p.goals, p.language, mode)
        }
    }

    suspend fun setLanguage(language: AppLanguage, syncCloud: Boolean) {
        prefs.setLanguage(language)
        if (syncCloud) {
            val p = prefs.prefsFlow.first()
            cloud.upsertSettings(p.goals, language, p.themeMode)
        }
    }

    suspend fun updateGoals(goals: UserGoals, syncCloud: Boolean) {
        prefs.updateGoals(goals)
        if (syncCloud) {
            val p = prefs.prefsFlow.first()
            cloud.upsertSettings(goals, p.language, p.themeMode)
        }
    }

    suspend fun markGuideSeen() = prefs.markGuideSeen()

    suspend fun updateTodaySteps(steps: Int) = prefs.updateTodaySteps(steps)

    suspend fun setApiBaseUrl(url: String) = prefs.setApiBaseUrl(url)

    suspend fun saveModongSession(session: ModongAuthSession) = prefs.saveModongSession(session)

    suspend fun clearModongSession() = prefs.clearModongSession()

    suspend fun updateAssistantPrefs(updated: StoredAssistantPrefs) = prefs.updateAssistantPrefs(updated)

    suspend fun setAvatarUri(uri: String) = prefs.setAvatarUri(uri)

    suspend fun saveAssistantMessage(entity: AssistantMessageEntity) = dao.upsertAssistantMessage(entity)

    suspend fun clearAssistantMessages() = dao.clearAssistantMessages()

    suspend fun recordAuditLog(entry: AuditLogEntry) = dao.insertAuditLog(
        AssistantAuditEntity(
            id = entry.id,
            toolName = entry.toolName,
            scope = entry.scope,
            status = entry.status,
            summary = entry.summary,
            timestampMs = entry.timestampMs,
        )
    )

    suspend fun clearAuditLogs() = dao.clearAuditLogs()

    suspend fun syncWithCloud(): Result<Long> {
        val remoteResult = cloud.fetchAll()
        if (remoteResult.isFailure) {
            return Result.failure(remoteResult.exceptionOrNull() ?: Exception("Sync failed"))
        }
        val remote = remoteResult.getOrThrow()

        // Push local records that are newer or absent in remote
        val localWorkouts = dao.getAllWorkoutsOnce().map { it.toDomain() }
        val remoteWorkoutsMap = remote.workouts.associateBy { it.id }
        for (w in localWorkouts) {
            val r = remoteWorkoutsMap[w.id]
            if (r == null || w.updatedAtMs > r.updatedAtMs) {
                cloud.upsertWorkout(w)
            }
        }
        // Pull remote records newer than local
        val localWorkoutsMap = localWorkouts.associateBy { it.id }
        val mergedWorkouts = remote.workouts.filter { r ->
            val l = localWorkoutsMap[r.id]
            l == null || r.updatedAtMs > l.updatedAtMs
        }
        if (mergedWorkouts.isNotEmpty()) dao.upsertWorkouts(mergedWorkouts.map { it.toEntity() })

        val localMeals = dao.getAllMealsOnce().map { it.toDomain() }
        val remoteMealsMap = remote.meals.associateBy { it.id }
        for (m in localMeals) {
            val r = remoteMealsMap[m.id]
            if (r == null || m.updatedAtMs > r.updatedAtMs) {
                cloud.upsertMeal(m)
            }
        }
        val localMealsMap = localMeals.associateBy { it.id }
        val mergedMeals = remote.meals.filter { r ->
            val l = localMealsMap[r.id]
            l == null || r.updatedAtMs > l.updatedAtMs
        }
        if (mergedMeals.isNotEmpty()) dao.upsertMeals(mergedMeals.map { it.toEntity() })

        val localWeights = dao.getAllWeightsOnce().map { it.toDomain() }
        val remoteWeightsMap = remote.weights.associateBy { it.id }
        for (wt in localWeights) {
            val r = remoteWeightsMap[wt.id]
            if (r == null || wt.updatedAtMs > r.updatedAtMs) {
                cloud.upsertWeight(wt)
            }
        }
        val localWeightsMap = localWeights.associateBy { it.id }
        val mergedWeights = remote.weights.filter { r ->
            val l = localWeightsMap[r.id]
            l == null || r.updatedAtMs > l.updatedAtMs
        }
        if (mergedWeights.isNotEmpty()) dao.upsertWeights(mergedWeights.map { it.toEntity() })

        val localRatings = dao.getAllRatingsOnce().map { it.toDomain() }
        val remoteRatingsMap = remote.ratings.associateBy { it.dateKey }
        for (rt in localRatings) {
            val r = remoteRatingsMap[rt.dateKey]
            if (r == null || rt.updatedAtMs > r.updatedAtMs) {
                cloud.upsertRating(rt)
            }
        }
        val localRatingsMap = localRatings.associateBy { it.dateKey }
        val mergedRatings = remote.ratings.filter { r ->
            val l = localRatingsMap[r.dateKey]
            l == null || r.updatedAtMs > l.updatedAtMs
        }
        if (mergedRatings.isNotEmpty()) dao.upsertRatings(mergedRatings.map { it.toEntity() })

        val currentPrefs = prefs.prefsFlow.first()
        if (remote.goals == null) {
            cloud.upsertSettings(currentPrefs.goals, currentPrefs.language, currentPrefs.themeMode)
        } else {
            prefs.updateGoals(remote.goals)
        }

        val now = System.currentTimeMillis()
        prefs.setLastSyncMs(now)
        return Result.success(now)
    }
}
