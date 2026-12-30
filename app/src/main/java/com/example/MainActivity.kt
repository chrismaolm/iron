package com.example

import android.graphics.Color as AndroidColor
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.assistant.AssistantScreen
import com.example.assistant.AssistantThemeTokens
import com.example.data.FirestoreSyncRepository
import com.example.data.FitnessRepository
import com.example.data.IronPulseDatabase
import com.example.data.PreferencesRepository
import com.example.i18n.LocalAppStrings
import com.example.i18n.stringsFor
import com.example.ui.components.AppTab
import com.example.ui.components.FloatingCapsuleNavBar
import com.example.ui.components.FloatingToastHost
import com.example.ui.screens.AuthFlowHost
import com.example.ui.screens.AuthScreenRoute
import com.example.ui.screens.FuelScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.OverlayHost
import com.example.ui.screens.ProfileScreen
import com.example.ui.screens.StatsScreen
import com.example.ui.theme.IronPulseTheme
import com.example.ui.theme.IronSuccessDark
import com.example.ui.theme.IronSuccessLight
import com.example.ui.theme.shouldUseDarkTheme
import com.example.ui.viewmodel.ActiveOverlay
import com.example.ui.viewmodel.IronPulseViewModel

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // MUST initialize Firebase App Check before any Compose UI, ViewModel, or Firebase AI call.
        configureAppCheck(this, intent)
        enableEdgeToEdge()
        setContent {
            val viewModel: IronPulseViewModel = viewModel(
                factory = viewModelFactory {
                    initializer {
                        val app = checkNotNull(this[APPLICATION_KEY])
                        val db = IronPulseDatabase.getInstance(app)
                        val prefs = PreferencesRepository(app)
                        val cloud = FirestoreSyncRepository(app)
                        val repo = FitnessRepository(db.fitnessDao(), prefs, cloud)
                        IronPulseViewModel(app, repo)
                    }
                }
            )
            IronPulseApp(
                viewModel = viewModel,
                onThemeResolved = { isDark ->
                    enableEdgeToEdge(
                        statusBarStyle = if (isDark) {
                            SystemBarStyle.dark(AndroidColor.TRANSPARENT)
                        } else {
                            SystemBarStyle.light(AndroidColor.TRANSPARENT, AndroidColor.TRANSPARENT)
                        },
                        navigationBarStyle = if (isDark) {
                            SystemBarStyle.dark(AndroidColor.TRANSPARENT)
                        } else {
                            SystemBarStyle.light(AndroidColor.TRANSPARENT, AndroidColor.TRANSPARENT)
                        },
                    )
                },
            )
        }
    }
}

@Composable
private fun IronPulseApp(
    viewModel: IronPulseViewModel,
    onThemeResolved: (Boolean) -> Unit,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val isDark = shouldUseDarkTheme(state.themeMode)
    val strings = remember(state.language) { stringsFor(state.language) }

    LaunchedEffect(isDark) {
        onThemeResolved(isDark)
    }

    var selectedTabName by rememberSaveable { mutableStateOf(AppTab.HOME.name) }
    val selectedTab = remember(selectedTabName) { AppTab.valueOf(selectedTabName) }

    LaunchedEffect(viewModel) {
        viewModel.attachTabNavigator { target ->
            selectedTabName = when (target) {
                "fuel" -> AppTab.FUEL.name
                "stats" -> AppTab.STATS.name
                "coach" -> AppTab.COACH.name
                "profile" -> AppTab.PROFILE.name
                else -> AppTab.HOME.name
            }
        }
    }

    val homeListState = rememberLazyListState()
    val fuelListState = rememberLazyListState()
    val statsListState = rememberLazyListState()
    val profileListState = rememberLazyListState()

    var homeScrollTrigger by remember { mutableIntStateOf(0) }
    var fuelScrollTrigger by remember { mutableIntStateOf(0) }
    var coachScrollTrigger by remember { mutableIntStateOf(0) }
    var statsScrollTrigger by remember { mutableIntStateOf(0) }
    var profileScrollTrigger by remember { mutableIntStateOf(0) }

    val hasOverlay = state.activeOverlay != ActiveOverlay.None
    val contentBlurModifier = if (hasOverlay && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        Modifier.blur(14.dp)
    } else {
        Modifier
    }

    IronPulseTheme(themeMode = state.themeMode) {
        CompositionLocalProvider(LocalAppStrings provides strings) {
            val scheme = MaterialTheme.colorScheme
            val assistantTokens = remember(scheme, isDark) {
                AssistantThemeTokens(
                    canvasColor = scheme.background,
                    surfaceColor = scheme.surface,
                    userBubbleColor = scheme.primary,
                    assistantBubbleColor = scheme.surface,
                    primaryColor = scheme.primary,
                    inkColor = scheme.onBackground,
                    mutedInkColor = scheme.onSurfaceVariant,
                    dangerColor = scheme.error,
                    successColor = if (isDark) IronSuccessDark else IronSuccessLight,
                )
            }

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(scheme.background),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .then(contentBlurModifier),
                ) {
                    Crossfade(
                        targetState = selectedTab,
                        animationSpec = tween(180),
                        label = "tabCrossfade",
                    ) { tab ->
                        when (tab) {
                            AppTab.HOME -> HomeScreen(
                                state = state,
                                listState = homeListState,
                                scrollToTopTrigger = homeScrollTrigger,
                                onShiftDate = viewModel::shiftDate,
                                onSelectCategory = viewModel::selectWorkoutCategory,
                                onSearchQueryChange = viewModel::updateWorkoutSearch,
                                onToggleWorkout = viewModel::toggleWorkoutCompleted,
                                onAddWorkout = { viewModel.openOverlay(ActiveOverlay.WorkoutEditor()) },
                                onEditWorkout = { viewModel.openOverlay(ActiveOverlay.WorkoutEditor(it)) },
                                onDuplicateWorkout = viewModel::duplicateWorkout,
                                onDeleteWorkout = viewModel::deleteWorkout,
                                onRecalculateWorkout = viewModel::recalculateWorkoutCalories,
                                onAdjustSteps = viewModel::adjustTodaySteps,
                                onOpenRating = { viewModel.openOverlay(ActiveOverlay.RatingEditor) },
                                onDismissGuide = viewModel::dismissGuide,
                            )

                            AppTab.FUEL -> FuelScreen(
                                state = state,
                                listState = fuelListState,
                                scrollToTopTrigger = fuelScrollTrigger,
                                onSelectMealType = viewModel::selectMealType,
                                onSearchQueryChange = viewModel::updateMealSearch,
                                onAddMeal = { viewModel.openOverlay(ActiveOverlay.MealEditor()) },
                                onEditMeal = { viewModel.openOverlay(ActiveOverlay.MealEditor(it)) },
                                onRecalculateMeal = viewModel::recalculateMealNutrition,
                                onDuplicateMeal = viewModel::duplicateMeal,
                                onDeleteMeal = viewModel::deleteMeal,
                            )

                            AppTab.STATS -> StatsScreen(
                                state = state,
                                listState = statsListState,
                                scrollToTopTrigger = statsScrollTrigger,
                                onSelectRange = viewModel::selectStatsRange,
                                onLogWeight = { viewModel.openOverlay(ActiveOverlay.WeightEditor()) },
                                onOpenWeightHistory = { viewModel.openOverlay(ActiveOverlay.WeightHistory) },
                                onOpenWeeklyReport = { viewModel.openOverlay(ActiveOverlay.WeeklyReport) },
                                onAdjustSteps = viewModel::adjustTodaySteps,
                            )

                            AppTab.COACH -> AssistantScreen(
                                appMeta = viewModel.assistantConfig.appMeta,
                                capabilities = viewModel.assistantConfig.manifest,
                                messages = state.assistant.messages,
                                inputText = state.assistant.inputText,
                                isStreaming = state.assistant.isStreaming,
                                pendingConfirmation = state.assistant.pendingConfirmation,
                                providerStatusBadge = state.assistant.providerStatusBadge,
                                isKeyMissing = !state.assistant.isDeepSeekKeyConfigured,
                                tokens = assistantTokens,
                                scrollToTopTrigger = coachScrollTrigger,
                                onInputChange = viewModel::updateAssistantInput,
                                onSend = viewModel::sendAssistantMessage,
                                onStop = viewModel::stopAssistantStreaming,
                                onConfirmAction = viewModel::confirmPendingAction,
                                onCancelAction = viewModel::cancelPendingAction,
                                onUndo = viewModel::undoAssistantAction,
                                onClearHistory = viewModel::clearAssistantHistory,
                                onCopyFeedback = { viewModel.showToast(it) },
                            )

                            AppTab.PROFILE -> ProfileScreen(
                                state = state,
                                listState = profileListState,
                                scrollToTopTrigger = profileScrollTrigger,
                                onSignInClick = { viewModel.openAuthFlow(AuthScreenRoute.LOGIN) },
                                onSignOutClick = viewModel::logoutModong,
                                onSyncClick = viewModel::triggerCloudSync,
                                onOpenThemePicker = { viewModel.openOverlay(ActiveOverlay.ThemePicker) },
                                onOpenLanguagePicker = { viewModel.openOverlay(ActiveOverlay.LanguagePicker) },
                                onOpenGoalsEditor = { viewModel.openOverlay(ActiveOverlay.GoalsEditor) },
                                onOpenRating = { viewModel.openOverlay(ActiveOverlay.RatingEditor) },
                                onOpenAssistantSettings = { viewModel.openOverlay(ActiveOverlay.AssistantSettings) },
                                onOpenLlmSettings = { viewModel.openOverlay(ActiveOverlay.LlmSettings) },
                                onOpenGatewayDiagnostics = { viewModel.openOverlay(ActiveOverlay.GatewayDiagnostics) },
                                onOpenAuditLogs = { viewModel.openOverlay(ActiveOverlay.AuditLogs) },
                                onAvatarPicked = viewModel::updateAvatarFromUri,
                                onOpenAbout = { viewModel.openOverlay(ActiveOverlay.About) },
                            )
                        }
                    }

                    val navBottomInsets = WindowInsets.navigationBars
                    val imeBottomInsets = WindowInsets.ime
                    val density = LocalDensity.current
                    FloatingCapsuleNavBar(
                        selectedTab = selectedTab,
                        onSelectTab = { selectedTabName = it.name },
                        onDoubleTapActiveTab = { tab ->
                            when (tab) {
                                AppTab.HOME -> homeScrollTrigger++
                                AppTab.FUEL -> fuelScrollTrigger++
                                AppTab.STATS -> statsScrollTrigger++
                                AppTab.COACH -> coachScrollTrigger++
                                AppTab.PROFILE -> profileScrollTrigger++
                            }
                        },
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .graphicsLayer {
                                val imePx = imeBottomInsets.getBottom(density)
                                val navPx = navBottomInsets.getBottom(density)
                                val threshold = (navPx + 24.dp.toPx()).coerceAtLeast(1f)
                                alpha = (1f - imePx / threshold).coerceIn(0f, 1f)
                                translationY = (imePx * 0.35f).coerceAtMost(80.dp.toPx())
                            },
                    )
                }

                // Foreground frosted glass overlays (never blurred!)
                OverlayHost(
                    state = state,
                    onDismiss = viewModel::closeOverlay,
                    onSaveWorkout = viewModel::saveWorkout,
                    onSaveMeal = viewModel::saveMeal,
                    onSaveWeight = viewModel::saveWeight,
                    onAddWeightFromHistory = { viewModel.openOverlay(ActiveOverlay.WeightEditor()) },
                    onEditWeightFromHistory = { viewModel.openOverlay(ActiveOverlay.WeightEditor(it)) },
                    onDeleteWeight = viewModel::deleteWeight,
                    onSaveRating = viewModel::saveDailyRating,
                    onSelectTheme = viewModel::setThemeMode,
                    onSelectLanguage = viewModel::setLanguage,
                    onSaveGoals = viewModel::updateGoals,
                    onUpdateAssistantPrefs = viewModel::updateAssistantPrefs,
                    onOpenAuditLogs = { viewModel.openOverlay(ActiveOverlay.AuditLogs) },
                    onOpenLlmSettings = { viewModel.openOverlay(ActiveOverlay.LlmSettings) },
                    onClearAuditLogs = viewModel::clearAuditLogs,
                    onSaveLlmEndpoint = viewModel::saveLlmEndpoint,
                    onTestLlmConnection = viewModel::testLlmConnection,
                    onSaveApiBaseUrl = viewModel::saveApiBaseUrl,
                    onCheckApiHealth = viewModel::checkModongApiHealth,
                )

                // Full-screen Phone Auth flow overlay (MODONG REST API v1.2.0)
                AuthFlowHost(
                    route = state.authFlow.route,
                    isLoading = state.authFlow.isLoading,
                    errorText = state.authFlow.errorText,
                    infoText = state.authFlow.infoText,
                    onNavigate = { viewModel.openAuthFlow(it) },
                    onClose = viewModel::closeAuthFlow,
                    onSendCode = viewModel::sendModongCode,
                    onLoginPassword = viewModel::loginModongPassword,
                    onLoginCode = viewModel::loginModongCode,
                    onRegister = viewModel::registerModong,
                    onResetPassword = viewModel::resetModongPassword,
                )

                FloatingToastHost(
                    toasts = state.toasts,
                    onDismiss = viewModel::dismissToast,
                    modifier = Modifier.align(Alignment.BottomCenter),
                )
            }
        }
    }
}
