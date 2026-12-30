package com.example.ui.viewmodel

import android.content.Context
import android.net.Uri
import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.BuildConfig
import com.example.assistant.AssistantConfig
import com.example.assistant.AssistantLlmClient
import com.example.assistant.AssistantMessage
import com.example.assistant.AssistantOrchestrator
import com.example.assistant.AssistantSettings
import com.example.assistant.AssistantToolScope
import com.example.assistant.AuditLogEntry
import com.example.assistant.ExternalLaunchRequest
import com.example.assistant.FirebaseAiAssistantClient
import com.example.assistant.IronPulseAssistantAdapter
import com.example.assistant.MessageRole
import com.example.assistant.NutritionCalorieEstimator
import com.example.assistant.OpenAiCompatibleAssistantClient
import com.example.assistant.ParsedToolCall
import com.example.assistant.PendingConfirmation
import com.example.assistant.ResponseNormalizer
import com.example.assistant.ScopeDecision
import com.example.assistant.SourceCitation
import com.example.assistant.StreamingPrefixGuard
import com.example.assistant.ToolActionType
import com.example.assistant.ToolExecutionResult
import com.example.assistant.ToolProtocolParser
import com.example.assistant.UndoSnapshot
import com.example.data.AssistantMessageEntity
import com.example.data.AuthUser
import com.example.data.DailyRatingItem
import com.example.data.DayMetricPoint
import com.example.data.FitnessRepository
import com.example.data.MealItem
import com.example.data.MealType
import com.example.data.ModongAuthSession
import com.example.data.StatsRange
import com.example.data.StoredAssistantPrefs
import com.example.data.SyncStatus
import com.example.data.ThemeMode
import com.example.data.UserGoals
import com.example.data.WeeklyReportSummary
import com.example.data.WeightItem
import com.example.data.WorkoutCategory
import com.example.data.WorkoutItem
import com.example.data.api.CreateCardioWorkoutRequest
import com.example.data.api.CreateStrengthWorkoutRequest
import com.example.data.api.ExerciseItemDto
import com.example.data.api.ModongApiClient
import com.example.data.api.UpdateDailyGoalsRequest
import com.example.data.api.UpsertWeightRequest
import com.example.network.ApiErrorException
import com.example.network.ApiHosts
import com.example.data.dateKeyDaysAgo
import com.example.data.shiftDateKey
import com.example.data.shortDateLabel
import com.example.data.todayDateKey
import com.example.i18n.AppLanguage
import com.example.i18n.stringsFor
import com.example.ui.components.ToastMessage
import com.example.ui.components.ToastVariant
import com.example.ui.screens.AuthScreenRoute
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.UUID

sealed interface ActiveOverlay {
    data object None : ActiveOverlay
    data class WorkoutEditor(val existing: WorkoutItem? = null) : ActiveOverlay
    data class MealEditor(val existing: MealItem? = null) : ActiveOverlay
    data class WeightEditor(val existing: WeightItem? = null) : ActiveOverlay
    data object RatingEditor : ActiveOverlay
    data object WeeklyReport : ActiveOverlay
    data object ThemePicker : ActiveOverlay
    data object LanguagePicker : ActiveOverlay
    data object GoalsEditor : ActiveOverlay
    data object About : ActiveOverlay
    data object AssistantSettings : ActiveOverlay
    data object LlmSettings : ActiveOverlay
    data object WeightHistory : ActiveOverlay
    data object AuditLogs : ActiveOverlay
    data object GatewayDiagnostics : ActiveOverlay
}

@Immutable
data class AssistantUiState(
    val messages: List<AssistantMessage> = emptyList(),
    val inputText: String = "",
    val isStreaming: Boolean = false,
    val pendingConfirmation: PendingConfirmation? = null,
    val auditLogs: List<AuditLogEntry> = emptyList(),
    val isDeepSeekKeyConfigured: Boolean = false,
    val providerStatusBadge: String = "",
    val llmTestStatus: String? = null,
    val isTestingLlm: Boolean = false,
)

@Immutable
data class AuthFlowUiState(
    val route: AuthScreenRoute = AuthScreenRoute.NONE,
    val isLoading: Boolean = false,
    val errorText: String? = null,
    val infoText: String? = null,
    val apiHealthStatus: String? = null,
    val isCheckingApi: Boolean = false,
)

@Immutable
data class IronPulseUiState(
    val selectedDateKey: String = todayDateKey(),
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val language: AppLanguage = AppLanguage.ZH,
    val hasSeenGuide: Boolean = true,
    val goals: UserGoals = UserGoals(),
    val authUser: AuthUser? = null,
    val modongSession: ModongAuthSession = ModongAuthSession(),
    val avatarUri: String = "",
    val apiBaseUrl: String = ApiHosts.SYNC_API,
    val assistantPrefs: StoredAssistantPrefs = StoredAssistantPrefs(),
    val syncStatus: SyncStatus = SyncStatus.Idle,
    val lastSyncEpochMs: Long = 0L,
    val workoutSearchQuery: String = "",
    val workoutCategoryFilter: WorkoutCategory? = null,
    val mealSearchQuery: String = "",
    val mealTypeFilter: MealType? = null,
    val statsRange: StatsRange = StatsRange.WEEK,
    val workoutsForDay: List<WorkoutItem> = emptyList(),
    val mealsForDay: List<MealItem> = emptyList(),
    val allWeights: List<WeightItem> = emptyList(),
    val todayBurnedKcal: Int = 0,
    val hasTodayBurnData: Boolean = true,
    val todayDurationMinutes: Int = 0,
    val todayDistanceKm: Double = 0.0,
    val todayVolumeKg: Double = 0.0,
    val stepWorkoutMinutes: Int = 0,
    val stepWorkoutCalories: Int = 0,
    val stepWorkoutDistanceKm: Double = 0.0,
    val todayCompletedCount: Int = 0,
    val todayPlannedCount: Int = 0,
    val todayIntakeKcal: Int = 0,
    val hasTodayIntakeData: Boolean = true,
    val todayProteinGrams: Int = 0,
    val todayCarbsGrams: Int = 0,
    val todayFatGrams: Int = 0,
    val calculatingWorkoutIds: Set<String> = emptySet(),
    val calculatingMealIds: Set<String> = emptySet(),
    val todayRating: DailyRatingItem? = null,
    val chartPoints: List<DayMetricPoint> = emptyList(),
    val weeklyReport: WeeklyReportSummary? = null,
    val activeOverlay: ActiveOverlay = ActiveOverlay.None,
    val toasts: List<ToastMessage> = emptyList(),
    val assistant: AssistantUiState = AssistantUiState(),
    val authFlow: AuthFlowUiState = AuthFlowUiState(),
)

private data class FilterState(
    val dateKey: String = todayDateKey(),
    val workoutCategory: WorkoutCategory? = null,
    val mealType: MealType? = null,
    val statsRange: StatsRange = StatsRange.WEEK,
    val activeOverlay: ActiveOverlay = ActiveOverlay.None,
    val syncStatus: SyncStatus = SyncStatus.Idle,
    val toasts: List<ToastMessage> = emptyList(),
)

@OptIn(FlowPreview::class)
class IronPulseViewModel(
    appContext: Context,
    private val repository: FitnessRepository,
    private val onNavigateTabRequest: (String) -> Unit = {},
) : ViewModel() {

    private val _authUser = MutableStateFlow<AuthUser?>(null)
    private val _workoutSearchRaw = MutableStateFlow("")
    private val _mealSearchRaw = MutableStateFlow("")
    private val _filterState = MutableStateFlow(FilterState())

    private val _latestWorkouts = MutableStateFlow<List<WorkoutItem>>(emptyList())
    private val _latestMeals = MutableStateFlow<List<MealItem>>(emptyList())
    private val _latestWeights = MutableStateFlow<List<WeightItem>>(emptyList())
    private val _latestGoals = MutableStateFlow(UserGoals())
    private val _latestAssistantPrefs = MutableStateFlow(StoredAssistantPrefs())
    private val _latestModongSession = MutableStateFlow(ModongAuthSession())

    private val _assistantInput = MutableStateFlow("")
    private val _streamingMessage = MutableStateFlow<AssistantMessage?>(null)
    private val _pendingConfirmation = MutableStateFlow<PendingConfirmation?>(null)
    private val appFilesDir: File = appContext.applicationContext.filesDir
    private val appContentResolver = appContext.applicationContext.contentResolver
    private val _llmTestStatus = MutableStateFlow<String?>(null)
    private val _isTestingLlm = MutableStateFlow(false)
    private val _authFlowState = MutableStateFlow(AuthFlowUiState())
    private val _calculatingWorkoutIds = MutableStateFlow<Set<String>>(emptySet())
    private val _calculatingMealIds = MutableStateFlow<Set<String>>(emptySet())
    private val _latestAvatarUri = MutableStateFlow("")

    private var streamJob: Job? = null
    private val undoSnapshots = mutableMapOf<String, UndoSnapshot>()
    private var lastNavigationCallback: ((String) -> Unit) = onNavigateTabRequest

    private val modongApiClient = ModongApiClient()

    private val deepSeekClient = OpenAiCompatibleAssistantClient(
        baseUrlProvider = { _latestAssistantPrefs.value.llmBaseUrl },
        modelProvider = { _latestAssistantPrefs.value.llmModel },
    )
    private val firebaseAiFallback by lazy { FirebaseAiAssistantClient() }

    val assistantConfig: AssistantConfig = IronPulseAssistantAdapter.createConfig(
        context = appContext.applicationContext,
        repository = repository,
        llmClient = deepSeekClient,
        getCurrentWorkouts = { _latestWorkouts.value },
        getCurrentMeals = { _latestMeals.value },
        getCurrentWeights = { _latestWeights.value },
        getCurrentGoals = { _latestGoals.value },
        isCloudSyncActive = { _latestModongSession.value.isLoggedIn },
        onNavigateTab = { lastNavigationCallback(it) },
    )

    private val orchestrator = AssistantOrchestrator(assistantConfig)

    private var toastIdCounter = 1L

    private val workoutSearchDebounced = _workoutSearchRaw.debounce(200L).distinctUntilChanged()
    private val mealSearchDebounced = _mealSearchRaw.debounce(200L).distinctUntilChanged()

    private val baseDataFlow = combine(
        repository.workoutsFlow,
        repository.mealsFlow,
        repository.weightsFlow,
        repository.ratingsFlow,
        repository.prefsFlow,
    ) { workouts, meals, weights, ratings, prefs ->
        _latestWorkouts.value = workouts
        _latestMeals.value = meals
        _latestWeights.value = weights
        _latestGoals.value = prefs.goals
        _latestAssistantPrefs.value = prefs.assistantPrefs
        _latestModongSession.value = prefs.modongSession
        _latestAvatarUri.value = prefs.avatarUri
        modongApiClient.updateBaseUrl(prefs.apiBaseUrl)
        BaseDataBundle(workouts, meals, weights, ratings, prefs)
    }

    private val queryFlow = combine(
        _workoutSearchRaw,
        workoutSearchDebounced,
        _mealSearchRaw,
        mealSearchDebounced,
    ) { wRaw, wDebounced, mRaw, mDebounced ->
        QueryBundle(wRaw, wDebounced, mRaw, mDebounced)
    }

    private val assistantStateFlow = combine(
        repository.assistantMessagesFlow,
        repository.auditLogsFlow,
        _assistantInput,
        _streamingMessage,
        _pendingConfirmation,
    ) { storedMsgs, auditLogs, input, streaming, pending ->
        val domainMsgs = storedMsgs.map { it.toDomain() }
        val combined = if (streaming != null) domainMsgs + streaming else domainMsgs
        val keyOk = deepSeekClient.isConfigured
        val modelLabel = _latestAssistantPrefs.value.llmModel.ifBlank { BuildConfig.DEFAULT_LLM_MODEL }
        AssistantBundle(
            messages = combined,
            input = input,
            isStreaming = streaming != null,
            pending = pending,
            auditLogs = auditLogs,
            isDeepSeekKeyConfigured = keyOk,
            badge = if (keyOk) "$modelLabel · 已连接" else "待配置 LLM_API_KEY（可在 Secrets 添加）",
        )
    }

    private val calculatingFlow = combine(
        _calculatingWorkoutIds,
        _calculatingMealIds,
    ) { wIds, mIds -> wIds to mIds }

    private val extrasFlow = combine(
        assistantStateFlow,
        _llmTestStatus,
        _isTestingLlm,
        _authFlowState,
        calculatingFlow,
    ) { bundle, llmStatus, isTesting, authFlow, calcPair ->
        ExtrasBundle(
            assistant = AssistantUiState(
                messages = bundle.messages,
                inputText = bundle.input,
                isStreaming = bundle.isStreaming,
                pendingConfirmation = bundle.pending,
                auditLogs = bundle.auditLogs,
                isDeepSeekKeyConfigured = bundle.isDeepSeekKeyConfigured,
                providerStatusBadge = bundle.badge,
                llmTestStatus = llmStatus,
                isTestingLlm = isTesting,
            ),
            authFlow = authFlow,
            calculatingWorkoutIds = calcPair.first,
            calculatingMealIds = calcPair.second,
        )
    }

    val uiState: StateFlow<IronPulseUiState> = combine(
        baseDataFlow,
        queryFlow,
        _filterState,
        _authUser,
        extrasFlow,
    ) { base, queries, filters, user, extras ->
        val dayKey = filters.dateKey
        val dayWorkoutsAll = base.workouts.filter { it.dateKey == dayKey }
        val dayMealsAll = base.meals.filter { it.dateKey == dayKey }

        val wQuery = queries.wDebounced.trim().lowercase()
        val filteredWorkouts = dayWorkoutsAll.filter { w ->
            val catMatch = filters.workoutCategory == null || w.category == filters.workoutCategory
            val qMatch = wQuery.isEmpty() ||
                w.title.lowercase().contains(wQuery) ||
                w.notes.lowercase().contains(wQuery)
            catMatch && qMatch
        }

        val mQuery = queries.mDebounced.trim().lowercase()
        val filteredMeals = dayMealsAll.filter { m ->
            val typeMatch = filters.mealType == null || m.mealType == filters.mealType
            val qMatch = mQuery.isEmpty() || m.name.lowercase().contains(mQuery)
            typeMatch && qMatch
        }

        val isToday = dayKey == todayDateKey()
        val todaySteps = base.prefs.goals.todaySteps
        val stepMin = if (isToday) stepMinutesFor(todaySteps) else 0
        val stepKcal = if (isToday) stepCaloriesFor(todaySteps) else 0
        val stepDist = if (isToday) stepDistanceKmFor(todaySteps) else 0.0

        val completedWorkouts = dayWorkoutsAll.filter { it.completed }
        val burnedToday = completedWorkouts.sumOf { it.caloriesBurned ?: 0 } + stepKcal
        val hasBurnData = completedWorkouts.isEmpty() && stepKcal == 0 ||
            completedWorkouts.any { it.caloriesBurned != null } ||
            stepKcal > 0
        val durationToday = completedWorkouts.sumOf { it.durationMinutes } + stepMin
        val distanceToday = completedWorkouts.sumOf { it.distanceKm ?: 0.0 } + stepDist
        val volumeToday = completedWorkouts.sumOf { it.strengthVolumeKg }

        val intakeToday = dayMealsAll.sumOf { it.calories ?: 0 }
        val hasIntakeData = dayMealsAll.isEmpty() || dayMealsAll.any { it.calories != null }
        val proteinToday = dayMealsAll.sumOf { it.proteinGrams ?: 0 }
        val carbsToday = dayMealsAll.sumOf { it.carbsGrams ?: 0 }
        val fatToday = dayMealsAll.sumOf { it.fatGrams ?: 0 }
        val ratingToday = base.ratings.firstOrNull { it.dateKey == dayKey }

        val chartPoints = buildChartPoints(
            days = filters.statsRange.days,
            workouts = base.workouts,
            meals = base.meals,
            weights = base.weights,
            ratings = base.ratings,
            todaySteps = todaySteps,
        )

        val weeklyReport = buildWeeklyReport(
            workouts = base.workouts,
            meals = base.meals,
            weights = base.weights,
            ratings = base.ratings,
            todaySteps = todaySteps,
        )

        IronPulseUiState(
            selectedDateKey = dayKey,
            themeMode = base.prefs.themeMode,
            language = base.prefs.language,
            hasSeenGuide = base.prefs.hasSeenGuide,
            goals = base.prefs.goals,
            authUser = user,
            modongSession = base.prefs.modongSession,
            avatarUri = base.prefs.avatarUri,
            apiBaseUrl = base.prefs.apiBaseUrl,
            assistantPrefs = base.prefs.assistantPrefs,
            syncStatus = filters.syncStatus,
            lastSyncEpochMs = base.prefs.lastSyncEpochMs,
            workoutSearchQuery = queries.wRaw,
            workoutCategoryFilter = filters.workoutCategory,
            mealSearchQuery = queries.mRaw,
            mealTypeFilter = filters.mealType,
            statsRange = filters.statsRange,
            workoutsForDay = filteredWorkouts,
            mealsForDay = filteredMeals,
            allWeights = base.weights.sortedByDescending { it.dateKey },
            todayBurnedKcal = burnedToday,
            hasTodayBurnData = hasBurnData,
            todayDurationMinutes = durationToday,
            todayDistanceKm = distanceToday,
            todayVolumeKg = volumeToday,
            stepWorkoutMinutes = stepMinutesFor(todaySteps),
            stepWorkoutCalories = stepCaloriesFor(todaySteps),
            stepWorkoutDistanceKm = stepDistanceKmFor(todaySteps),
            todayCompletedCount = completedWorkouts.size + if (isToday && todaySteps > 0) 1 else 0,
            todayPlannedCount = dayWorkoutsAll.size + if (isToday) 1 else 0,
            todayIntakeKcal = intakeToday,
            hasTodayIntakeData = hasIntakeData,
            todayProteinGrams = proteinToday,
            todayCarbsGrams = carbsToday,
            todayFatGrams = fatToday,
            calculatingWorkoutIds = extras.calculatingWorkoutIds,
            calculatingMealIds = extras.calculatingMealIds,
            todayRating = ratingToday,
            chartPoints = chartPoints,
            weeklyReport = weeklyReport,
            activeOverlay = filters.activeOverlay,
            toasts = filters.toasts,
            assistant = extras.assistant,
            authFlow = extras.authFlow,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000L),
        initialValue = IronPulseUiState(),
    )

    init {
        viewModelScope.launch { repository.ensureSeeded() }
    }

    override fun onCleared() {
        super.onCleared()
        streamJob?.cancel()
    }

    fun attachTabNavigator(handler: (String) -> Unit) {
        lastNavigationCallback = handler
    }

    private fun strings() = stringsFor(uiState.value.language)
    private fun isSignedIn() = _authUser.value != null

    fun showToast(
        message: String,
        variant: ToastVariant = ToastVariant.CAPSULE,
        actionLabel: String? = null,
        onAction: (() -> Unit)? = null,
    ) {
        val next = ToastMessage(
            id = toastIdCounter++,
            message = message,
            variant = variant,
            actionLabel = actionLabel,
            onAction = onAction,
        )
        _filterState.update { state -> state.copy(toasts = (state.toasts + next).takeLast(2)) }
    }

    fun dismissToast(id: Long) {
        _filterState.update { state -> state.copy(toasts = state.toasts.filterNot { it.id == id }) }
    }

    fun openOverlay(overlay: ActiveOverlay) {
        _filterState.update { it.copy(activeOverlay = overlay) }
    }

    fun closeOverlay() {
        _filterState.update { it.copy(activeOverlay = ActiveOverlay.None) }
    }

    fun shiftDate(deltaDays: Long) {
        val next = shiftDateKey(_filterState.value.dateKey, deltaDays)
        _filterState.update { it.copy(dateKey = next) }
    }

    fun selectWorkoutCategory(category: WorkoutCategory?) {
        _filterState.update { it.copy(workoutCategory = category) }
    }

    fun updateWorkoutSearch(query: String) {
        _workoutSearchRaw.value = query
    }

    fun selectMealType(type: MealType?) {
        _filterState.update { it.copy(mealType = type) }
    }

    fun updateMealSearch(query: String) {
        _mealSearchRaw.value = query
    }

    fun selectStatsRange(range: StatsRange) {
        _filterState.update { it.copy(statsRange = range) }
    }

    fun dismissGuide() {
        viewModelScope.launch { repository.markGuideSeen() }
    }

    fun adjustTodaySteps(delta: Int) {
        val next = (_latestGoals.value.todaySteps + delta).coerceIn(0, 100000)
        viewModelScope.launch {
            repository.updateTodaySteps(next)
            val token = _latestModongSession.value.token
            if (token.isNotBlank()) {
                modongApiClient.syncDailySteps(token, next)
            }
            showToast("步数已更新：$next", ToastVariant.CAPSULE)
        }
    }

    // --- Workouts / Meals / Weights / Ratings / Goals ---

    fun toggleWorkoutCompleted(item: WorkoutItem) {
        val updated = item.copy(completed = !item.completed, updatedAtMs = System.currentTimeMillis())
        viewModelScope.launch {
            repository.saveWorkout(updated, syncCloud = isSignedIn())
            if (updated.completed) {
                syncCompletedWorkoutToModong(updated)
                showToast(strings().workoutCompletedToast, ToastVariant.SUCCESS)
            }
        }
    }

    fun saveWorkout(
        existingId: String?,
        title: String,
        category: WorkoutCategory,
        durationMinutes: Int,
        notes: String,
    ) {
        if (title.isBlank()) return
        val existing = existingId?.let { id -> _latestWorkouts.value.firstOrNull { it.id == id } }
        val cleanTitle = title.trim()
        val cleanDuration = durationMinutes.coerceIn(0, 600)
        val cleanNotes = notes.trim()
        val detailsChanged = existing == null ||
            existing.title != cleanTitle ||
            existing.category != category ||
            existing.durationMinutes != cleanDuration ||
            existing.notes != cleanNotes

        val item = WorkoutItem(
            id = existingId ?: "w_${UUID.randomUUID().toString().replace("-", "").take(12)}",
            title = cleanTitle,
            category = category,
            durationMinutes = cleanDuration,
            caloriesBurned = if (detailsChanged) null else existing?.caloriesBurned,
            completed = existing?.completed ?: false,
            dateKey = existing?.dateKey ?: _filterState.value.dateKey,
            notes = cleanNotes,
            sets = existing?.sets,
            reps = existing?.reps,
            weightKg = existing?.weightKg,
            distanceKm = existing?.distanceKm,
            avgPaceSecPerKm = existing?.avgPaceSecPerKm,
            updatedAtMs = System.currentTimeMillis(),
        )
        viewModelScope.launch {
            repository.saveWorkout(item, syncCloud = isSignedIn())
            closeOverlay()
            showToast(strings().savedToast, ToastVariant.SUCCESS)
            if (detailsChanged || item.caloriesBurned == null) {
                estimateAndUpdateWorkoutCalories(item)
            }
        }
    }

    fun recalculateWorkoutCalories(item: WorkoutItem) {
        viewModelScope.launch {
            estimateAndUpdateWorkoutCalories(item, showFeedbackOnSuccess = true)
        }
    }

    private suspend fun estimateAndUpdateWorkoutCalories(
        item: WorkoutItem,
        showFeedbackOnSuccess: Boolean = false,
    ) {
        _calculatingWorkoutIds.update { it + item.id }
        try {
            val latestWeight = _latestWeights.value.maxByOrNull { it.dateKey }?.weightKg
            val result = NutritionCalorieEstimator.estimateWorkoutCalories(
                client = deepSeekClient,
                workout = item,
                userWeightKg = latestWeight,
            )
            val current = _latestWorkouts.value.firstOrNull { it.id == item.id } ?: item
            result.fold(
                onSuccess = { kcal ->
                    val updated = current.copy(caloriesBurned = kcal, updatedAtMs = System.currentTimeMillis())
                    repository.saveWorkout(updated, syncCloud = isSignedIn())
                    if (showFeedbackOnSuccess) {
                        showToast("助手已估算消耗：${kcal} kcal", ToastVariant.SUCCESS)
                    }
                },
                onFailure = {
                    val cleared = current.copy(caloriesBurned = null, updatedAtMs = System.currentTimeMillis())
                    repository.saveWorkout(cleared, syncCloud = isSignedIn())
                    showToast("助手暂时无法估算消耗，已留空", ToastVariant.CAPSULE)
                },
            )
        } finally {
            _calculatingWorkoutIds.update { it - item.id }
        }
    }

    fun duplicateWorkout(item: WorkoutItem) {
        val copy = item.copy(
            id = "w_${UUID.randomUUID().toString().replace("-", "").take(12)}",
            completed = false,
            updatedAtMs = System.currentTimeMillis(),
        )
        viewModelScope.launch {
            repository.saveWorkout(copy, syncCloud = isSignedIn())
            showToast(strings().savedToast, ToastVariant.CAPSULE)
        }
    }

    fun deleteWorkout(item: WorkoutItem) {
        viewModelScope.launch {
            repository.deleteWorkout(item.id, syncCloud = isSignedIn())
            showToast(
                message = strings().deletedToast,
                variant = ToastVariant.ACTION,
                actionLabel = strings().undo,
                onAction = { viewModelScope.launch { repository.saveWorkout(item, syncCloud = isSignedIn()) } },
            )
        }
    }

    fun saveMeal(
        existingId: String?,
        name: String,
        mealType: MealType,
    ) {
        if (name.isBlank()) return
        val existing = existingId?.let { id -> _latestMeals.value.firstOrNull { it.id == id } }
        val cleanName = name.trim()
        val detailsChanged = existing == null || existing.name != cleanName || existing.mealType != mealType

        val item = MealItem(
            id = existingId ?: "m_${UUID.randomUUID().toString().replace("-", "").take(12)}",
            name = cleanName,
            mealType = mealType,
            calories = if (detailsChanged) null else existing?.calories,
            proteinGrams = if (detailsChanged) null else existing?.proteinGrams,
            carbsGrams = if (detailsChanged) null else existing?.carbsGrams,
            fatGrams = if (detailsChanged) null else existing?.fatGrams,
            dateKey = existing?.dateKey ?: _filterState.value.dateKey,
            updatedAtMs = System.currentTimeMillis(),
        )
        viewModelScope.launch {
            repository.saveMeal(item, syncCloud = isSignedIn())
            closeOverlay()
            showToast(strings().savedToast, ToastVariant.SUCCESS)
            if (detailsChanged || item.calories == null) {
                estimateAndUpdateMealNutrition(item)
            }
        }
    }

    fun recalculateMealNutrition(item: MealItem) {
        viewModelScope.launch {
            showToast("正在调起助手重新计算...", ToastVariant.CAPSULE)
            estimateAndUpdateMealNutrition(item, showFeedbackOnSuccess = true)
        }
    }

    private suspend fun estimateAndUpdateMealNutrition(
        item: MealItem,
        showFeedbackOnSuccess: Boolean = false,
    ) {
        _calculatingMealIds.update { it + item.id }
        try {
            val result = NutritionCalorieEstimator.estimateMealNutrition(
                client = deepSeekClient,
                mealName = item.name,
                mealTypeLabel = strings().mealTypeLabel(item.mealType),
            )
            val current = _latestMeals.value.firstOrNull { it.id == item.id } ?: item
            result.fold(
                onSuccess = { est ->
                    val updated = current.copy(
                        calories = est.calories,
                        proteinGrams = est.proteinGrams,
                        carbsGrams = est.carbsGrams,
                        fatGrams = est.fatGrams,
                        updatedAtMs = System.currentTimeMillis(),
                    )
                    repository.saveMeal(updated, syncCloud = isSignedIn())
                    if (showFeedbackOnSuccess) {
                        showToast("已更新：${est.calories} kcal", ToastVariant.SUCCESS)
                    }
                },
                onFailure = {
                    val cleared = current.copy(
                        calories = null,
                        proteinGrams = null,
                        carbsGrams = null,
                        fatGrams = null,
                        updatedAtMs = System.currentTimeMillis(),
                    )
                    repository.saveMeal(cleared, syncCloud = isSignedIn())
                    showToast("助手暂时无法估算营养，已留空", ToastVariant.CAPSULE)
                },
            )
        } finally {
            _calculatingMealIds.update { it - item.id }
        }
    }

    fun duplicateMeal(item: MealItem) {
        val copy = item.copy(
            id = "m_${UUID.randomUUID().toString().replace("-", "").take(12)}",
            updatedAtMs = System.currentTimeMillis(),
        )
        viewModelScope.launch {
            repository.saveMeal(copy, syncCloud = isSignedIn())
            showToast(strings().savedToast, ToastVariant.CAPSULE)
        }
    }

    fun deleteMeal(item: MealItem) {
        viewModelScope.launch {
            repository.deleteMeal(item.id, syncCloud = isSignedIn())
            showToast(
                message = strings().deletedToast,
                variant = ToastVariant.ACTION,
                actionLabel = strings().undo,
                onAction = { viewModelScope.launch { repository.saveMeal(item, syncCloud = isSignedIn()) } },
            )
        }
    }

    fun updateAvatarFromUri(uri: Uri) {
        viewModelScope.launch {
            val savedPath = withContext(Dispatchers.IO) {
                runCatching {
                    val target = File(appFilesDir, "user_avatar_${System.currentTimeMillis()}.jpg")
                    appContentResolver.openInputStream(uri)?.use { input ->
                        target.outputStream().use { output -> input.copyTo(output) }
                    } ?: error("无法读取所选图片")
                    val prev = _latestAvatarUri.value
                    if (prev.startsWith(appFilesDir.absolutePath)) {
                        runCatching { File(prev).delete() }
                    }
                    target.absolutePath
                }
            }
            savedPath.fold(
                onSuccess = { path ->
                    repository.setAvatarUri(path)
                    _latestAvatarUri.value = path
                    showToast("头像已更新", ToastVariant.SUCCESS)
                },
                onFailure = {
                    showToast("头像设置失败，请重试", ToastVariant.ERROR)
                },
            )
        }
    }

    fun saveWeight(existingId: String?, weightKg: Double, note: String) {
        val existing = existingId?.let { id -> _latestWeights.value.firstOrNull { it.id == id } }
        val item = WeightItem(
            id = existingId ?: "wt_${UUID.randomUUID().toString().replace("-", "").take(12)}",
            weightKg = weightKg.coerceIn(20.0, 400.0),
            dateKey = _filterState.value.dateKey,
            note = note.trim(),
            bodyFatPercent = existing?.bodyFatPercent,
            updatedAtMs = System.currentTimeMillis(),
        )
        viewModelScope.launch {
            repository.saveWeight(item, syncCloud = isSignedIn())
            val token = _latestModongSession.value.token
            if (token.isNotBlank()) {
                modongApiClient.upsertWeight(
                    token = token,
                    body = UpsertWeightRequest(
                        weight = item.weightKg,
                        bodyFat = item.bodyFatPercent,
                        date = item.dateKey,
                    ),
                )
            }
            closeOverlay()
            showToast(strings().savedToast, ToastVariant.SUCCESS)
        }
    }

    fun deleteWeight(item: WeightItem) {
        viewModelScope.launch {
            repository.deleteWeight(item.id, syncCloud = isSignedIn())
            showToast(
                message = strings().deletedToast,
                variant = ToastVariant.ACTION,
                actionLabel = strings().undo,
                onAction = { viewModelScope.launch { repository.saveWeight(item, syncCloud = isSignedIn()) } },
            )
        }
    }

    fun saveDailyRating(score: Int, tags: List<String>, note: String) {
        val item = DailyRatingItem(
            dateKey = _filterState.value.dateKey,
            score = score.coerceIn(1, 10),
            tags = tags.take(6),
            note = note.trim().take(300),
            updatedAtMs = System.currentTimeMillis(),
        )
        viewModelScope.launch {
            repository.saveRating(item, syncCloud = isSignedIn())
            closeOverlay()
            showToast(strings().savedToast, ToastVariant.SUCCESS)
        }
    }

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch {
            repository.setThemeMode(mode, syncCloud = isSignedIn())
            closeOverlay()
        }
    }

    fun setLanguage(language: AppLanguage) {
        viewModelScope.launch {
            repository.setLanguage(language, syncCloud = isSignedIn())
            closeOverlay()
        }
    }

    fun updateGoals(burnGoal: Int, intakeGoal: Int, targetWeightKg: Double) {
        val prev = _latestGoals.value
        val goals = prev.copy(
            dailyCalorieBurnGoal = burnGoal.coerceIn(100, 5000),
            dailyCalorieIntakeGoal = intakeGoal.coerceIn(800, 8000),
            targetWeightKg = targetWeightKg.coerceIn(20.0, 400.0),
        )
        viewModelScope.launch {
            repository.updateGoals(goals, syncCloud = isSignedIn())
            val token = _latestModongSession.value.token
            if (token.isNotBlank()) {
                modongApiClient.updateDailyGoals(
                    token = token,
                    body = UpdateDailyGoalsRequest(
                        calories = goals.dailyCalorieBurnGoal,
                        duration = goals.dailyDurationGoalMinutes,
                        distance = goals.dailyDistanceKmGoal,
                        steps = goals.dailyStepsGoal,
                        strengthVolume = goals.dailyVolumeKgGoal,
                    ),
                )
            }
            closeOverlay()
            showToast(strings().savedToast, ToastVariant.SUCCESS)
        }
    }

    fun resetSampleData() {
        viewModelScope.launch {
            repository.seedSampleData()
            showToast(strings().resetDoneToast, ToastVariant.CAPSULE)
        }
    }

    fun onAuthSucceeded(user: AuthUser) {
        _authUser.value = user
        closeOverlay()
        _authFlowState.update { it.copy(route = AuthScreenRoute.NONE) }
        triggerCloudSync()
    }

    fun onAuthError(message: String) {
        showToast(message, ToastVariant.ERROR)
    }

    fun triggerCloudSync() {
        val session = _latestModongSession.value
        if (!session.isLoggedIn || session.token.isBlank()) {
            openAuthFlow(AuthScreenRoute.LOGIN)
            return
        }
        viewModelScope.launch {
            _filterState.update { it.copy(syncStatus = SyncStatus.Syncing) }
            val meResult = modongApiClient.me(session.token)
            if (meResult.isSuccess) {
                var activeSession = session
                val userDto = meResult.getOrNull()
                if (userDto != null) {
                    activeSession = activeSession.copy(
                        phone = userDto.phone?.ifBlank { activeSession.phone } ?: activeSession.phone,
                        email = userDto.email?.ifBlank { activeSession.email } ?: activeSession.email,
                        nickname = userDto.nickname?.ifBlank { activeSession.nickname } ?: activeSession.nickname,
                    )
                }
                // Auto-refresh token if expiring within 24 hours (7-day TTL per API doc).
                val remainingMs = activeSession.expiresAtMs - System.currentTimeMillis()
                if (activeSession.expiresAtMs > 0L && remainingMs < 24L * 60L * 60L * 1000L) {
                    modongApiClient.refresh(activeSession.token).getOrNull()?.let { refreshed ->
                        val newToken = refreshed.resolvedToken
                        if (newToken.isNotBlank()) {
                            activeSession = activeSession.copy(
                                token = newToken,
                                expiresAtMs = System.currentTimeMillis() + (refreshed.expiresIn ?: SEVEN_DAYS_SEC) * 1000L,
                            )
                        }
                    }
                }
                repository.saveModongSession(activeSession)

                val token = activeSession.token
                modongApiClient.syncDailySteps(token, _latestGoals.value.todaySteps)
                modongApiClient.getDailyGoals(token, todayDateKey())
                modongApiClient.getWeightHistory(token)
                modongApiClient.statsOverview(token, "7d")

                val ts = System.currentTimeMillis()
                _filterState.update { it.copy(syncStatus = SyncStatus.Synced(ts)) }
                showToast(strings().syncedToast, ToastVariant.SUCCESS)
            } else {
                val err = meResult.exceptionOrNull()
                val msg = err?.localizedMessage ?: "同步失败，请检查服务连接"
                if (err is ApiErrorException && err.isUnauthorized) {
                    repository.clearModongSession()
                    _filterState.update { it.copy(syncStatus = SyncStatus.Error("登录已过期，请重新登录")) }
                    showToast("登录已过期，请重新登录", ToastVariant.ERROR)
                    openAuthFlow(AuthScreenRoute.LOGIN)
                } else {
                    _filterState.update { it.copy(syncStatus = SyncStatus.Error(msg)) }
                    showToast(msg, ToastVariant.ERROR)
                }
            }
        }
    }

    private suspend fun syncCompletedWorkoutToModong(item: WorkoutItem) {
        val token = _latestModongSession.value.token
        if (token.isBlank()) return
        if (item.category == WorkoutCategory.CARDIO) {
            modongApiClient.createCardioWorkout(
                token = token,
                body = CreateCardioWorkoutRequest(
                    mode = "running",
                    date = item.dateKey,
                    distance = (item.distanceKm ?: 0.0).coerceAtLeast(0.0),
                    duration = item.durationMinutes.coerceAtLeast(1),
                ),
            )
        } else {
            val type = if (item.category == WorkoutCategory.MOBILITY) "stretch" else "strength"
            modongApiClient.createStrengthWorkout(
                token = token,
                body = CreateStrengthWorkoutRequest(
                    type = type,
                    date = item.dateKey,
                    exercises = listOf(
                        ExerciseItemDto(
                            name = item.title,
                            sets = item.sets,
                            reps = item.reps,
                            weight = item.weightKg,
                        )
                    ),
                    duration = item.durationMinutes.coerceAtLeast(1),
                    calories = item.caloriesBurned?.takeIf { it > 0 },
                ),
            )
        }
    }

    fun onSignedOut() {
        _authUser.value = null
        _filterState.update { it.copy(syncStatus = SyncStatus.Idle) }
    }

    // --- Assistant actions ---

    fun updateAssistantInput(text: String) {
        _assistantInput.value = text
    }

    fun updateAssistantPrefs(updated: StoredAssistantPrefs) {
        viewModelScope.launch {
            repository.updateAssistantPrefs(updated)
            _latestAssistantPrefs.value = updated
        }
    }

    fun saveLlmEndpoint(baseUrl: String, model: String) {
        val current = _latestAssistantPrefs.value
        val updated = current.copy(
            llmBaseUrl = baseUrl.trim().ifBlank { BuildConfig.DEFAULT_LLM_BASE_URL },
            llmModel = model.trim().ifBlank { BuildConfig.DEFAULT_LLM_MODEL },
        )
        viewModelScope.launch {
            repository.updateAssistantPrefs(updated)
            _latestAssistantPrefs.value = updated
            showToast("已保存大模型入口地址", ToastVariant.SUCCESS)
        }
    }

    fun testLlmConnection() {
        viewModelScope.launch {
            _isTestingLlm.value = true
            _llmTestStatus.value = "正在测试连通性..."
            val result = deepSeekClient.testConnection()
            _isTestingLlm.value = false
            _llmTestStatus.value = result.getOrElse { it.message ?: "连接失败" }
        }
    }

    fun saveApiBaseUrl(url: String) {
        viewModelScope.launch {
            repository.setApiBaseUrl(url)
            modongApiClient.updateBaseUrl(url)
            showToast("已保存 API 服务地址", ToastVariant.SUCCESS)
        }
    }

    fun checkModongApiHealth() {
        viewModelScope.launch {
            _authFlowState.update { it.copy(isCheckingApi = true, apiHealthStatus = "检查中...") }
            val result = modongApiClient.health()
            _authFlowState.update {
                it.copy(
                    isCheckingApi = false,
                    apiHealthStatus = result.fold(
                        onSuccess = { h ->
                            val stateLabel = if (h.ok == false) "异常" else "正常"
                            val svc = h.service ?: "modong-mobile-api"
                            val ver = h.version?.let { "v$it" } ?: "-"
                            "$stateLabel · $svc $ver · 存储=${h.storage ?: "-"} · 验证=${h.verificationChannel ?: "-"}"
                        },
                        onFailure = { e -> e.message ?: "服务不可用" },
                    ),
                )
            }
        }
    }

    fun clearAuditLogs() {
        viewModelScope.launch { repository.clearAuditLogs() }
    }

    fun stopAssistantStreaming() {
        streamJob?.cancel()
        streamJob = null
        val partial = _streamingMessage.value
        _streamingMessage.value = null
        if (partial != null && partial.text.isNotBlank()) {
            viewModelScope.launch {
                repository.saveAssistantMessage(partial.copy(isStreaming = false).toEntity())
            }
        }
    }

    fun clearAssistantHistory() {
        streamJob?.cancel()
        streamJob = null
        _streamingMessage.value = null
        _pendingConfirmation.value = null
        _assistantInput.value = ""
        undoSnapshots.clear()
        orchestrator.resetSessionState()
        viewModelScope.launch {
            repository.clearAssistantMessages()
            showToast("已清空对话记录", ToastVariant.CAPSULE)
        }
    }

    private fun currentAssistantSettings(): AssistantSettings {
        val p = _latestAssistantPrefs.value
        return AssistantSettings(
            confirmWrites = p.confirmWrites,
            contextWindowMessages = p.contextWindowMessages,
            readHistoryEnabled = p.readHistoryEnabled,
            webSearchEnabled = p.webSearchEnabled,
            externalLaunchEnabled = p.externalLaunchEnabled,
            allowlistedSchemes = p.allowlistedSchemesCsv.split(",").map { it.trim().lowercase() }.filter { it.isNotEmpty() }.toSet(),
        )
    }

    private fun activeLlmClient(): AssistantLlmClient {
        return if (deepSeekClient.isConfigured) deepSeekClient else firebaseAiFallback
    }

    fun sendAssistantMessage(rawText: String) {
        val text = rawText.trim()
        if (text.isEmpty() || _streamingMessage.value != null) return
        _assistantInput.value = ""

        streamJob?.cancel()
        streamJob = viewModelScope.launch {
            val userMsg = AssistantMessage(
                id = "msg_u_${UUID.randomUUID().toString().take(8)}",
                role = MessageRole.USER,
                text = text,
                createdAtMs = System.currentTimeMillis(),
            )
            repository.saveAssistantMessage(userMsg.toEntity())

            val historySnapshot = uiState.value.assistant.messages
                .filterNot { it.isStreaming || it.isError }
                .takeLast(currentAssistantSettings().contextWindowMessages)
                .map { (if (it.role == MessageRole.USER) "user" else "assistant") to it.text }

            val conversation = historySnapshot + ("user" to text)
            runAssistantLoop(conversation = conversation, originalPrompt = text, step = 0, retryAttempted = false, citations = emptyList())
        }
    }

    private suspend fun runAssistantLoop(
        conversation: List<Pair<String, String>>,
        originalPrompt: String,
        step: Int,
        retryAttempted: Boolean,
        citations: List<SourceCitation>,
    ) {
        val client = activeLlmClient()
        val settings = currentAssistantSettings()
        val systemPrompt = orchestrator.buildSystemPrompt(assistantConfig.handlers.buildLiveContextSnapshot())
        val streamId = "msg_a_${UUID.randomUUID().toString().take(8)}"
        val prefixGuard = StreamingPrefixGuard(assistantConfig.loopPolicy.streamingBufferPrefixes)

        _streamingMessage.value = AssistantMessage(
            id = streamId,
            role = MessageRole.ASSISTANT,
            text = "",
            createdAtMs = System.currentTimeMillis(),
            isStreaming = true,
            citations = citations,
        )

        try {
            client.streamCompletion(systemPrompt, conversation).collect { chunk ->
                val safeDisplay = prefixGuard.append(chunk)
                _streamingMessage.value = _streamingMessage.value?.copy(text = safeDisplay)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            _streamingMessage.value = null
            val errMsg = AssistantMessage(
                id = streamId,
                role = MessageRole.ASSISTANT,
                text = e.message ?: "请求大模型失败，请检查网络或密钥配置。",
                createdAtMs = System.currentTimeMillis(),
                isError = true,
                diagnosticDetail = "provider=${client.providerType.name} model=${client.modelLabel} step=$step",
                retryPrompt = originalPrompt,
            )
            repository.saveAssistantMessage(errMsg.toEntity())
            return
        }

        val fullRaw = prefixGuard.fullRaw()
        val parsed = ToolProtocolParser.parse(fullRaw)
        val normalized = ResponseNormalizer.normalize(
            parseResult = parsed,
            manifest = assistantConfig.manifest,
            allowReadOnlyMalformedRetry = assistantConfig.loopPolicy.allowReadOnlyMalformedRetry,
            retryAlreadyAttempted = retryAttempted,
        )

        // Max 1 retry for malformed read-only response only (never replays writes/external launch)
        if (normalized.shouldRetryReadOnlyMalformed && step < orchestrator.maxSteps()) {
            _streamingMessage.value = null
            runAssistantLoop(
                conversation = conversation + ("user" to "请用自然语言直接回复刚才的问题，不要输出未闭合或残缺的 JSON。"),
                originalPrompt = originalPrompt,
                step = step + 1,
                retryAttempted = true,
                citations = citations,
            )
            return
        }

        // If no tool calls, finalize clean message immediately
        if (parsed.toolCalls.isEmpty()) {
            _streamingMessage.value = null
            val finalMsg = AssistantMessage(
                id = streamId,
                role = MessageRole.ASSISTANT,
                text = normalized.displayText.ifBlank { "已完成处理。" },
                createdAtMs = System.currentTimeMillis(),
                citations = citations,
                diagnosticDetail = if (normalized.hadRawJsonRemoved || normalized.hadReasoningRemoved) {
                    "已自动净化协议/思考内容 · ${client.modelLabel}"
                } else null,
            )
            repository.saveAssistantMessage(finalMsg.toEntity())
            return
        }

        // Evaluate tool calls through ScopeGuard
        val immediateResults = mutableListOf<ToolExecutionResult>()
        var pendingConfirm: PendingConfirmation? = null
        var accumulatedCitations = citations

        for (call in parsed.toolCalls) {
            val capability = assistantConfig.manifest.firstOrNull { it.id == call.name }
            if (orchestrator.isDuplicateWrite(call, capability)) {
                immediateResults.add(ToolExecutionResult(call.id, call.name, false, "已跳过重复写操作（幂等保护）"))
                continue
            }
            when (val decision = orchestrator.scopeGuard.evaluate(call, capability, assistantConfig.webPolicy, assistantConfig.launchPolicy, settings)) {
                is ScopeDecision.Blocked -> {
                    recordAudit(call.name, capability?.scope?.name ?: "UNKNOWN", "BLOCKED", decision.reason)
                    immediateResults.add(ToolExecutionResult(call.id, call.name, false, decision.reason, blockedReason = decision.reason))
                }
                is ScopeDecision.RequiresConfirmation -> {
                    val ext = if (capability?.scope == AssistantToolScope.EXTERNAL_LAUNCH) {
                        ExternalLaunchRequest(
                            targetUri = call.params["uri"] ?: call.params["url"].orEmpty(),
                            targetAppLabel = call.params["appLabel"] ?: "外部应用",
                            purpose = call.params["purpose"] ?: capability.name,
                            paramsSummary = call.params.entries.joinToString(" · ") { "${it.key}=${it.value}" },
                        )
                    } else null
                    pendingConfirm = PendingConfirmation(
                        id = "conf_${UUID.randomUUID().toString().take(8)}",
                        call = call,
                        title = capability?.name ?: call.name,
                        summary = "${decision.reason}\n参数：${call.params.entries.joinToString("，") { "${it.key}=${it.value}" }}",
                        externalLaunch = ext,
                    )
                    break
                }
                is ScopeDecision.Allowed -> {
                    val res = executeValidatedTool(call, capability!!)
                    immediateResults.add(res)
                    accumulatedCitations = orchestrator.mergeCitations(accumulatedCitations, res.citations)
                }
            }
        }

        _streamingMessage.value = null

        if (pendingConfirm != null) {
            if (normalized.displayText.isNotBlank()) {
                repository.saveAssistantMessage(
                    AssistantMessage(
                        id = streamId,
                        role = MessageRole.ASSISTANT,
                        text = normalized.displayText,
                        createdAtMs = System.currentTimeMillis(),
                        citations = accumulatedCitations,
                    ).toEntity()
                )
            }
            _pendingConfirmation.value = pendingConfirm
            return
        }

        // Persist undo pill if any executed tool was reversible
        val undoSnapshot = immediateResults.firstNotNullOfOrNull { it.undoSnapshot }
        if (undoSnapshot != null) undoSnapshots[undoSnapshot.id] = undoSnapshot

        // Second-pass summary retaining citations (capped at maxSteps = 3)
        if (step + 1 < orchestrator.maxSteps() && immediateResults.isNotEmpty()) {
            val feedback = orchestrator.buildToolFeedbackMessage(immediateResults)
            runAssistantLoop(
                conversation = conversation + ("user" to feedback),
                originalPrompt = originalPrompt,
                step = step + 1,
                retryAttempted = retryAttempted,
                citations = accumulatedCitations,
            )
            // Attach undo button onto the newest assistant message if present
            if (undoSnapshot != null) {
                val latest = uiState.value.assistant.messages.lastOrNull { it.role == MessageRole.ASSISTANT }
                if (latest != null && latest.undoActionId == null) {
                    repository.saveAssistantMessage(
                        latest.copy(undoActionId = undoSnapshot.id, undoLabel = undoSnapshot.label).toEntity()
                    )
                }
            }
        } else {
            val fallbackSummary = immediateResults.joinToString("\n") { it.summary }.ifBlank { normalized.displayText }
            repository.saveAssistantMessage(
                AssistantMessage(
                    id = streamId,
                    role = MessageRole.ASSISTANT,
                    text = fallbackSummary,
                    createdAtMs = System.currentTimeMillis(),
                    citations = accumulatedCitations,
                    undoActionId = undoSnapshot?.id,
                    undoLabel = undoSnapshot?.label,
                ).toEntity()
            )
        }
    }

    private suspend fun executeValidatedTool(
        call: ParsedToolCall,
        capability: com.example.assistant.AssistantCapability,
    ): ToolExecutionResult {
        val result = if (capability.scope == AssistantToolScope.WEB) {
            val query = call.params["query"] ?: call.params["q"] ?: ""
            assistantConfig.handlers.webSearch(query, assistantConfig.webPolicy).fold(
                onSuccess = { (summary, cites) ->
                    ToolExecutionResult(call.id, call.name, true, "已联网检索「$query」", summary, citations = cites)
                },
                onFailure = { e ->
                    ToolExecutionResult(call.id, call.name, false, e.message ?: "联网检索失败")
                },
            )
        } else {
            assistantConfig.handlers.executeTool(call, capability)
        }
        if (result.success) orchestrator.markExecuted(call, capability)
        recordAudit(call.name, capability.scope.name, if (result.success) "SUCCESS" else "FAILED", result.summary)
        return result
    }

    fun confirmPendingAction() {
        val pending = _pendingConfirmation.value ?: return
        _pendingConfirmation.value = null
        val cap = assistantConfig.manifest.firstOrNull { it.id == pending.call.name } ?: return
        viewModelScope.launch {
            val res = if (pending.externalLaunch != null) {
                assistantConfig.handlers.launchExternal(pending.externalLaunch).fold(
                    onSuccess = { ToolExecutionResult(pending.call.id, pending.call.name, true, it) },
                    onFailure = { ToolExecutionResult(pending.call.id, pending.call.name, false, it.message ?: "无法打开外部应用") },
                )
            } else {
                executeValidatedTool(pending.call, cap)
            }
            recordAudit(pending.call.name, cap.scope.name, if (res.success) "SUCCESS" else "FAILED", res.summary)
            res.undoSnapshot?.let { undoSnapshots[it.id] = it }
            repository.saveAssistantMessage(
                AssistantMessage(
                    id = "msg_c_${UUID.randomUUID().toString().take(8)}",
                    role = MessageRole.ASSISTANT,
                    text = res.summary,
                    createdAtMs = System.currentTimeMillis(),
                    isError = !res.success,
                    undoActionId = res.undoSnapshot?.id,
                    undoLabel = res.undoSnapshot?.label,
                ).toEntity()
            )
        }
    }

    fun cancelPendingAction() {
        val pending = _pendingConfirmation.value ?: return
        _pendingConfirmation.value = null
        viewModelScope.launch {
            recordAudit(pending.call.name, "USER", "CANCELLED", "用户取消操作")
            repository.saveAssistantMessage(
                AssistantMessage(
                    id = "msg_cancel_${UUID.randomUUID().toString().take(8)}",
                    role = MessageRole.ASSISTANT,
                    text = "已取消「${pending.title}」。",
                    createdAtMs = System.currentTimeMillis(),
                ).toEntity()
            )
        }
    }

    fun undoAssistantAction(undoId: String) {
        val snap = undoSnapshots.remove(undoId) ?: return
        viewModelScope.launch {
            val res = snap.undoAction()
            showToast(res.getOrElse { it.message ?: "撤回失败" }, if (res.isSuccess) ToastVariant.SUCCESS else ToastVariant.ERROR)
        }
    }

    private suspend fun recordAudit(toolName: String, scope: String, status: String, summary: String) {
        repository.recordAuditLog(
            AuditLogEntry(
                id = "aud_${UUID.randomUUID().toString().take(10)}",
                toolName = toolName,
                scope = scope,
                status = status,
                summary = summary.take(200),
                timestampMs = System.currentTimeMillis(),
            )
        )
    }

    // --- Phone Auth Flow (MODONG REST API v1.2.0) ---

    fun openAuthFlow(route: AuthScreenRoute = AuthScreenRoute.LOGIN) {
        _authFlowState.update { it.copy(route = route, errorText = null, infoText = null) }
    }

    fun closeAuthFlow() {
        _authFlowState.update { it.copy(route = AuthScreenRoute.NONE, errorText = null, infoText = null) }
    }

    fun sendModongCode(phone: String?, email: String?, purpose: String, onSent: (String?) -> Unit) {
        viewModelScope.launch {
            _authFlowState.update { it.copy(isLoading = true, errorText = null, infoText = null) }
            val result = modongApiClient.sendCode(phone, email, purpose)
            _authFlowState.update { state ->
                result.fold(
                    onSuccess = { resp ->
                        onSent(resp.debugCode)
                        val info = buildString {
                            append(resp.message ?: "验证码已发送")
                            if (!resp.maskedEmail.isNullOrBlank()) append(" 至 ${resp.maskedEmail}")
                            if (!resp.debugCode.isNullOrBlank()) append("（预览码：${resp.debugCode}）")
                        }
                        state.copy(isLoading = false, infoText = info)
                    },
                    onFailure = { e -> state.copy(isLoading = false, errorText = e.message) },
                )
            }
        }
    }

    fun loginModongPassword(phone: String, password: String) {
        viewModelScope.launch {
            _authFlowState.update { it.copy(isLoading = true, errorText = null, infoText = null) }
            val result = modongApiClient.loginPassword(phone, password)
            handleModongAuthResult(phone, "", result)
        }
    }

    fun loginModongCode(phone: String, code: String) {
        viewModelScope.launch {
            _authFlowState.update { it.copy(isLoading = true, errorText = null, infoText = null) }
            val result = modongApiClient.loginCode(phone, code)
            handleModongAuthResult(phone, "", result)
        }
    }

    fun registerModong(phone: String, email: String, code: String, password: String, nickname: String) {
        viewModelScope.launch {
            _authFlowState.update { it.copy(isLoading = true, errorText = null, infoText = null) }
            val result = modongApiClient.register(phone, email, code, password, nickname)
            handleModongAuthResult(phone, email, result)
        }
    }

    fun resetModongPassword(phone: String, code: String, newPassword: String) {
        viewModelScope.launch {
            _authFlowState.update { it.copy(isLoading = true, errorText = null, infoText = null) }
            val result = modongApiClient.forgotPassword(phone, null, code, newPassword)
            _authFlowState.update { state ->
                result.fold(
                    onSuccess = {
                        showToast("密码重置成功，请重新登录", ToastVariant.SUCCESS)
                        state.copy(isLoading = false, route = AuthScreenRoute.LOGIN, infoText = "密码已重置，请用新密码登录")
                    },
                    onFailure = { e -> state.copy(isLoading = false, errorText = e.message) },
                )
            }
        }
    }

    fun logoutModong() {
        viewModelScope.launch {
            val token = _latestModongSession.value.token
            if (token.isNotBlank()) modongApiClient.logout(token)
            repository.clearModongSession()
            _filterState.update { it.copy(syncStatus = SyncStatus.Idle) }
            showToast("已退出登录", ToastVariant.CAPSULE)
        }
    }

    private suspend fun handleModongAuthResult(
        fallbackPhone: String,
        fallbackEmail: String,
        result: Result<com.example.data.api.AuthTokenResponse>,
    ) {
        result.fold(
            onSuccess = { resp ->
                val session = ModongAuthSession(
                    phone = resp.user?.phone?.ifBlank { fallbackPhone } ?: fallbackPhone,
                    email = resp.user?.email?.ifBlank { fallbackEmail } ?: fallbackEmail,
                    nickname = resp.user?.nickname.orEmpty(),
                    token = resp.resolvedToken,
                    expiresAtMs = System.currentTimeMillis() + (resp.expiresIn ?: SEVEN_DAYS_SEC) * 1000L,
                )
                repository.saveModongSession(session)
                _authFlowState.update { it.copy(isLoading = false, route = AuthScreenRoute.NONE, errorText = null) }
                showToast("登录成功", ToastVariant.SUCCESS)
            },
            onFailure = { e ->
                _authFlowState.update { it.copy(isLoading = false, errorText = e.message) }
            },
        )
    }

    // --- Chart & Report builders ---

    private fun stepMinutesFor(steps: Int): Int =
        (steps / 100).coerceAtLeast(if (steps > 0) 1 else 0)

    private fun stepCaloriesFor(steps: Int): Int =
        (steps * 0.04).toInt()

    private fun stepDistanceKmFor(steps: Int): Double =
        steps * 0.00075

    private fun buildChartPoints(
        days: Int,
        workouts: List<WorkoutItem>,
        meals: List<MealItem>,
        weights: List<WeightItem>,
        ratings: List<DailyRatingItem>,
        todaySteps: Int,
    ): List<DayMetricPoint> {
        val today = todayDateKey()
        val byWorkoutDay = workouts.groupBy { it.dateKey }
        val byMealDay = meals.groupBy { it.dateKey }
        val byWeightDay = weights.groupBy { it.dateKey }
        val byRatingDay = ratings.associateBy { it.dateKey }

        return ((days - 1) downTo 0).map { offset ->
            val key = dateKeyDaysAgo(offset.toLong())
            val completed = byWorkoutDay[key].orEmpty().filter { it.completed }
            val dayMeals = byMealDay[key].orEmpty()
            val dayWeight = byWeightDay[key]?.maxByOrNull { it.updatedAtMs }?.weightKg
            val extraKcal = if (key == today) stepCaloriesFor(todaySteps) else 0
            val extraMin = if (key == today) stepMinutesFor(todaySteps) else 0
            DayMetricPoint(
                dateKey = key,
                shortLabel = shortDateLabel(key),
                burnedKcal = completed.sumOf { it.caloriesBurned ?: 0 } + extraKcal,
                intakeKcal = dayMeals.sumOf { it.calories ?: 0 },
                durationMinutes = completed.sumOf { it.durationMinutes } + extraMin,
                weightKg = dayWeight,
                ratingScore = byRatingDay[key]?.score,
            )
        }
    }

    private fun buildWeeklyReport(
        workouts: List<WorkoutItem>,
        meals: List<MealItem>,
        weights: List<WeightItem>,
        ratings: List<DailyRatingItem>,
        todaySteps: Int,
    ): WeeklyReportSummary {
        val keys = (6 downTo 0).map { dateKeyDaysAgo(it.toLong()) }
        val keySet = keys.toSet()

        val weekWorkouts = workouts.filter { it.dateKey in keySet }
        val completed = weekWorkouts.filter { it.completed }
        val weekMeals = meals.filter { it.dateKey in keySet }
        val weekWeights = weights.filter { it.dateKey in keySet }.sortedBy { it.dateKey }
        val weekRatings = ratings.filter { it.dateKey in keySet }.sortedBy { it.dateKey }

        val avgWeight = if (weekWeights.isNotEmpty()) weekWeights.map { it.weightKg }.average() else null
        val weightDelta = if (weekWeights.size >= 2) weekWeights.last().weightKg - weekWeights.first().weightKg else null
        val avgRating = if (weekRatings.isNotEmpty()) weekRatings.map { it.score }.average() else null

        var streak = 0
        for (i in 0..30) {
            val k = dateKeyDaysAgo(i.toLong())
            val hasCompleted = workouts.any { it.dateKey == k && it.completed } || (k == todayDateKey() && todaySteps > 0)
            if (hasCompleted) streak++ else break
        }

        return WeeklyReportSummary(
            startDateKey = keys.first(),
            endDateKey = keys.last(),
            totalBurnedKcal = completed.sumOf { it.caloriesBurned ?: 0 } + stepCaloriesFor(todaySteps),
            totalIntakeKcal = weekMeals.sumOf { it.calories ?: 0 },
            totalDurationMinutes = completed.sumOf { it.durationMinutes } + stepMinutesFor(todaySteps),
            completedWorkouts = completed.size,
            totalWorkouts = weekWorkouts.size,
            averageWeightKg = avgWeight,
            weightDeltaKg = weightDelta,
            averageSelfRating = avgRating,
            dailyRatings = keys.map { k ->
                val short = k.takeLast(5).replace("-", "/")
                val score = weekRatings.firstOrNull { it.dateKey == k }?.score ?: 0
                short to score
            },
            streakDays = streak,
        )
    }

    private fun AssistantMessage.toEntity() = AssistantMessageEntity(
        id = id,
        role = role.name,
        text = text,
        createdAtMs = createdAtMs,
        isError = isError,
        citationsJson = encodeCitations(citations),
        diagnosticDetail = diagnosticDetail,
        undoActionId = undoActionId,
        undoLabel = undoLabel,
    )

    private fun AssistantMessageEntity.toDomain() = AssistantMessage(
        id = id,
        role = runCatching { MessageRole.valueOf(role) }.getOrDefault(MessageRole.ASSISTANT),
        text = text,
        createdAtMs = createdAtMs,
        isError = isError,
        citations = decodeCitations(citationsJson),
        diagnosticDetail = diagnosticDetail,
        undoActionId = undoActionId,
        undoLabel = undoLabel,
    )

    private fun encodeCitations(citations: List<SourceCitation>): String {
        if (citations.isEmpty()) return ""
        val arr = JSONArray()
        citations.forEach { c ->
            arr.put(JSONObject().put("title", c.title).put("url", c.url).put("snippet", c.snippet))
        }
        return arr.toString()
    }

    private fun decodeCitations(raw: String): List<SourceCitation> {
        if (raw.isBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            (0 until arr.length()).mapNotNull { i ->
                val o = arr.optJSONObject(i) ?: return@mapNotNull null
                SourceCitation(
                    title = o.optString("title", ""),
                    url = o.optString("url", ""),
                    snippet = o.optString("snippet", ""),
                )
            }
        }.getOrDefault(emptyList())
    }

    private data class BaseDataBundle(
        val workouts: List<WorkoutItem>,
        val meals: List<MealItem>,
        val weights: List<WeightItem>,
        val ratings: List<DailyRatingItem>,
        val prefs: com.example.data.AppPrefs,
    )

    private data class QueryBundle(
        val wRaw: String,
        val wDebounced: String,
        val mRaw: String,
        val mDebounced: String,
    )

    private data class AssistantBundle(
        val messages: List<AssistantMessage>,
        val input: String,
        val isStreaming: Boolean,
        val pending: PendingConfirmation?,
        val auditLogs: List<AuditLogEntry>,
        val isDeepSeekKeyConfigured: Boolean,
        val badge: String,
    )

    private data class ExtrasBundle(
        val assistant: AssistantUiState,
        val authFlow: AuthFlowUiState,
        val calculatingWorkoutIds: Set<String>,
        val calculatingMealIds: Set<String>,
    )

    companion object {
        // Token TTL documented in MODONG API spec: 7 days.
        private const val SEVEN_DAYS_SEC = 7L * 24L * 60L * 60L
    }
}
