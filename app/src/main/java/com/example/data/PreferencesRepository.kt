package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.BuildConfig
import com.example.network.ApiHosts
import com.example.network.ApiUrl
import com.example.i18n.AppLanguage
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.ironPulseDataStore: DataStore<Preferences> by preferencesDataStore(name = "ironpulse_prefs")

data class StoredAssistantPrefs(
    val confirmWrites: Boolean = true,
    val contextWindowMessages: Int = 12,
    val readHistoryEnabled: Boolean = true,
    val webSearchEnabled: Boolean = true,
    val externalLaunchEnabled: Boolean = true,
    val allowlistedSchemesCsv: String = "https,http,tel,geo",
    val llmBaseUrl: String = BuildConfig.DEFAULT_LLM_BASE_URL,
    val llmModel: String = BuildConfig.DEFAULT_LLM_MODEL,
)

data class AppPrefs(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val language: AppLanguage = AppLanguage.ZH,
    val hasSeenGuide: Boolean = false,
    val seededOnce: Boolean = false,
    val goals: UserGoals = UserGoals(),
    val lastSyncEpochMs: Long = 0L,
    val apiBaseUrl: String = ApiHosts.SYNC_API,
    val modongSession: ModongAuthSession = ModongAuthSession(),
    val assistantPrefs: StoredAssistantPrefs = StoredAssistantPrefs(),
    val avatarUri: String = "",
)

class PreferencesRepository(private val context: Context) {
    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val LANGUAGE = stringPreferencesKey("language_code")
        val HAS_SEEN_GUIDE = booleanPreferencesKey("has_seen_guide")
        val SEEDED_ONCE = booleanPreferencesKey("seeded_once")
        val BURN_GOAL = intPreferencesKey("daily_burn_goal")
        val INTAKE_GOAL = intPreferencesKey("daily_intake_goal")
        val TARGET_WEIGHT = doublePreferencesKey("target_weight_kg")
        val DURATION_GOAL = intPreferencesKey("daily_duration_goal")
        val DISTANCE_GOAL = doublePreferencesKey("daily_distance_goal")
        val STEPS_GOAL = intPreferencesKey("daily_steps_goal")
        val TODAY_STEPS = intPreferencesKey("today_steps")
        val VOLUME_GOAL = intPreferencesKey("daily_volume_goal")
        val LAST_SYNC_MS = longPreferencesKey("last_sync_epoch_ms")

        val API_BASE_URL = stringPreferencesKey("modong_api_base_url")
        val API_BASE_URL_CUSTOM = booleanPreferencesKey("modong_api_base_url_custom")
        val MODONG_PHONE = stringPreferencesKey("modong_phone")
        val MODONG_EMAIL = stringPreferencesKey("modong_email")
        val MODONG_NICKNAME = stringPreferencesKey("modong_nickname")
        val MODONG_TOKEN = stringPreferencesKey("modong_token")
        val MODONG_EXPIRES_MS = longPreferencesKey("modong_expires_ms")

        val ASSISTANT_CONFIRM_WRITES = booleanPreferencesKey("assistant_confirm_writes")
        val ASSISTANT_CONTEXT_WINDOW = intPreferencesKey("assistant_context_window")
        val ASSISTANT_READ_HISTORY = booleanPreferencesKey("assistant_read_history")
        val ASSISTANT_WEB_SEARCH = booleanPreferencesKey("assistant_web_search")
        val ASSISTANT_EXT_LAUNCH = booleanPreferencesKey("assistant_ext_launch")
        val ASSISTANT_ALLOW_SCHEMES = stringPreferencesKey("assistant_allow_schemes")
        val LLM_BASE_URL = stringPreferencesKey("llm_base_url")
        val LLM_MODEL = stringPreferencesKey("llm_model")
        val LLM_MODEL_CUSTOM = booleanPreferencesKey("llm_model_custom")
        val AVATAR_URI = stringPreferencesKey("user_avatar_uri")
    }

    val prefsFlow: Flow<AppPrefs> = context.ironPulseDataStore.data.map { prefs ->
        AppPrefs(
            themeMode = ThemeMode.fromRaw(prefs[Keys.THEME_MODE]),
            language = AppLanguage.fromCode(prefs[Keys.LANGUAGE]),
            hasSeenGuide = prefs[Keys.HAS_SEEN_GUIDE] ?: false,
            seededOnce = prefs[Keys.SEEDED_ONCE] ?: false,
            goals = UserGoals(
                dailyCalorieBurnGoal = prefs[Keys.BURN_GOAL] ?: 600,
                dailyCalorieIntakeGoal = prefs[Keys.INTAKE_GOAL] ?: 2200,
                targetWeightKg = prefs[Keys.TARGET_WEIGHT] ?: 70.0,
                dailyDurationGoalMinutes = prefs[Keys.DURATION_GOAL] ?: 45,
                dailyDistanceKmGoal = prefs[Keys.DISTANCE_GOAL] ?: 5.0,
                dailyStepsGoal = prefs[Keys.STEPS_GOAL] ?: 8000,
                todaySteps = prefs[Keys.TODAY_STEPS] ?: 4200,
                dailyVolumeKgGoal = prefs[Keys.VOLUME_GOAL] ?: 4000,
            ),
            lastSyncEpochMs = prefs[Keys.LAST_SYNC_MS] ?: 0L,
            apiBaseUrl = if (prefs[Keys.API_BASE_URL_CUSTOM] == true && !prefs[Keys.API_BASE_URL].isNullOrBlank()) {
                ApiUrl.normalizeBaseUrl(prefs[Keys.API_BASE_URL].orEmpty(), ApiHosts.SYNC_API)
            } else {
                ApiHosts.SYNC_API
            },
            modongSession = ModongAuthSession(
                phone = prefs[Keys.MODONG_PHONE] ?: "",
                email = prefs[Keys.MODONG_EMAIL] ?: "",
                nickname = prefs[Keys.MODONG_NICKNAME] ?: "",
                token = prefs[Keys.MODONG_TOKEN] ?: "",
                expiresAtMs = prefs[Keys.MODONG_EXPIRES_MS] ?: 0L,
            ),
            assistantPrefs = StoredAssistantPrefs(
                confirmWrites = prefs[Keys.ASSISTANT_CONFIRM_WRITES] ?: true,
                contextWindowMessages = (prefs[Keys.ASSISTANT_CONTEXT_WINDOW] ?: 12).coerceIn(4, 30),
                readHistoryEnabled = prefs[Keys.ASSISTANT_READ_HISTORY] ?: true,
                webSearchEnabled = prefs[Keys.ASSISTANT_WEB_SEARCH] ?: true,
                externalLaunchEnabled = prefs[Keys.ASSISTANT_EXT_LAUNCH] ?: true,
                allowlistedSchemesCsv = prefs[Keys.ASSISTANT_ALLOW_SCHEMES] ?: "https,http,tel,geo",
                llmBaseUrl = prefs[Keys.LLM_BASE_URL]?.ifBlank { BuildConfig.DEFAULT_LLM_BASE_URL }
                    ?: BuildConfig.DEFAULT_LLM_BASE_URL,
                llmModel = run {
                    val savedModel = prefs[Keys.LLM_MODEL].orEmpty()
                    val isCustom = prefs[Keys.LLM_MODEL_CUSTOM] == true
                    when {
                        savedModel.isBlank() -> BuildConfig.DEFAULT_LLM_MODEL
                        savedModel == "DeepSeek-V4.1-Flash" && !isCustom -> BuildConfig.DEFAULT_LLM_MODEL
                        else -> savedModel
                    }
                },
            ),
            avatarUri = prefs[Keys.AVATAR_URI].orEmpty(),
        )
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.ironPulseDataStore.edit { it[Keys.THEME_MODE] = mode.name }
    }

    suspend fun setLanguage(language: AppLanguage) {
        context.ironPulseDataStore.edit { it[Keys.LANGUAGE] = language.code }
    }

    suspend fun markGuideSeen() {
        context.ironPulseDataStore.edit { it[Keys.HAS_SEEN_GUIDE] = true }
    }

    suspend fun markSeededOnce() {
        context.ironPulseDataStore.edit { it[Keys.SEEDED_ONCE] = true }
    }

    suspend fun updateGoals(goals: UserGoals) {
        context.ironPulseDataStore.edit {
            it[Keys.BURN_GOAL] = goals.dailyCalorieBurnGoal.coerceIn(100, 5000)
            it[Keys.INTAKE_GOAL] = goals.dailyCalorieIntakeGoal.coerceIn(800, 8000)
            it[Keys.TARGET_WEIGHT] = goals.targetWeightKg.coerceIn(20.0, 400.0)
            it[Keys.DURATION_GOAL] = goals.dailyDurationGoalMinutes.coerceIn(10, 480)
            it[Keys.DISTANCE_GOAL] = goals.dailyDistanceKmGoal.coerceIn(0.5, 100.0)
            it[Keys.STEPS_GOAL] = goals.dailyStepsGoal.coerceIn(1000, 50000)
            it[Keys.TODAY_STEPS] = goals.todaySteps.coerceIn(0, 100000)
            it[Keys.VOLUME_GOAL] = goals.dailyVolumeKgGoal.coerceIn(200, 50000)
        }
    }

    suspend fun updateTodaySteps(steps: Int) {
        context.ironPulseDataStore.edit {
            it[Keys.TODAY_STEPS] = steps.coerceIn(0, 100000)
        }
    }

    suspend fun setLastSyncMs(epochMs: Long) {
        context.ironPulseDataStore.edit { it[Keys.LAST_SYNC_MS] = epochMs }
    }

    suspend fun setApiBaseUrl(url: String) {
        val trimmed = url.trim()
        val defaultUrl = ApiHosts.SYNC_API
        context.ironPulseDataStore.edit {
            if (trimmed.isEmpty() || ApiUrl.normalizeBaseUrl(trimmed, defaultUrl) == defaultUrl) {
                it[Keys.API_BASE_URL] = defaultUrl
                it[Keys.API_BASE_URL_CUSTOM] = false
            } else {
                it[Keys.API_BASE_URL] = ApiUrl.normalizeBaseUrl(trimmed, defaultUrl)
                it[Keys.API_BASE_URL_CUSTOM] = true
            }
        }
    }

    suspend fun saveModongSession(session: ModongAuthSession) {
        context.ironPulseDataStore.edit {
            it[Keys.MODONG_PHONE] = session.phone
            it[Keys.MODONG_EMAIL] = session.email
            it[Keys.MODONG_NICKNAME] = session.nickname
            it[Keys.MODONG_TOKEN] = session.token
            it[Keys.MODONG_EXPIRES_MS] = session.expiresAtMs
        }
    }

    suspend fun clearModongSession() {
        context.ironPulseDataStore.edit {
            it[Keys.MODONG_PHONE] = ""
            it[Keys.MODONG_EMAIL] = ""
            it[Keys.MODONG_NICKNAME] = ""
            it[Keys.MODONG_TOKEN] = ""
            it[Keys.MODONG_EXPIRES_MS] = 0L
        }
    }

    suspend fun updateAssistantPrefs(updated: StoredAssistantPrefs) {
        context.ironPulseDataStore.edit {
            it[Keys.ASSISTANT_CONFIRM_WRITES] = updated.confirmWrites
            it[Keys.ASSISTANT_CONTEXT_WINDOW] = updated.contextWindowMessages.coerceIn(4, 30)
            it[Keys.ASSISTANT_READ_HISTORY] = updated.readHistoryEnabled
            it[Keys.ASSISTANT_WEB_SEARCH] = updated.webSearchEnabled
            it[Keys.ASSISTANT_EXT_LAUNCH] = updated.externalLaunchEnabled
            it[Keys.ASSISTANT_ALLOW_SCHEMES] = updated.allowlistedSchemesCsv
            val trimmedModel = updated.llmModel.trim()
            it[Keys.LLM_BASE_URL] = updated.llmBaseUrl.trim().ifBlank { BuildConfig.DEFAULT_LLM_BASE_URL }
            it[Keys.LLM_MODEL] = trimmedModel.ifBlank { BuildConfig.DEFAULT_LLM_MODEL }
            it[Keys.LLM_MODEL_CUSTOM] = trimmedModel.isNotBlank() && trimmedModel != BuildConfig.DEFAULT_LLM_MODEL
        }
    }

    suspend fun setAvatarUri(uri: String) {
        context.ironPulseDataStore.edit {
            it[Keys.AVATAR_URI] = uri.trim()
        }
    }
}
