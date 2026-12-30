package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BrightnessAuto
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.DailyRatingItem
import com.example.data.MealItem
import com.example.data.MealType
import com.example.data.ThemeMode
import com.example.data.UserGoals
import com.example.data.WeeklyReportSummary
import com.example.data.WeightItem
import com.example.data.WorkoutCategory
import com.example.data.WorkoutItem
import com.example.i18n.AppLanguage
import com.example.i18n.LocalAppStrings
import com.example.ui.components.CompactFilterBar
import com.example.ui.components.FeedbackPillButton
import com.example.ui.components.GlassBottomSheetOverlay
import com.example.ui.components.GlassDialogOverlay
import com.example.ui.components.bouncyClickable
import com.example.ui.theme.AppShapes
import com.example.ui.viewmodel.ActiveOverlay
import com.example.ui.viewmodel.IronPulseUiState
import java.util.Locale

@Composable
fun OverlayHost(
    state: IronPulseUiState,
    onDismiss: () -> Unit,
    onSaveWorkout: (String?, String, WorkoutCategory, Int, String) -> Unit,
    onSaveMeal: (String?, String, MealType) -> Unit,
    onSaveWeight: (String?, Double, String) -> Unit,
    onAddWeightFromHistory: () -> Unit = {},
    onEditWeightFromHistory: (WeightItem) -> Unit = {},
    onDeleteWeight: (WeightItem) -> Unit = {},
    onSaveRating: (Int, List<String>, String) -> Unit,
    onSelectTheme: (ThemeMode) -> Unit,
    onSelectLanguage: (AppLanguage) -> Unit,
    onSaveGoals: (Int, Int, Double) -> Unit,
    onUpdateAssistantPrefs: (com.example.data.StoredAssistantPrefs) -> Unit,
    onOpenAuditLogs: () -> Unit,
    onOpenLlmSettings: () -> Unit,
    onClearAuditLogs: () -> Unit,
    onSaveLlmEndpoint: (String, String) -> Unit,
    onTestLlmConnection: () -> Unit,
    onSaveApiBaseUrl: (String) -> Unit,
    onCheckApiHealth: () -> Unit,
) {
    val overlay = state.activeOverlay

    // Workout add/edit sheet
    GlassBottomSheetOverlay(
        visible = overlay is ActiveOverlay.WorkoutEditor,
        onDismiss = onDismiss,
    ) {
        val existing = (overlay as? ActiveOverlay.WorkoutEditor)?.existing
        WorkoutEditorContent(
            existing = existing,
            onSave = { title, cat, dur, note ->
                onSaveWorkout(existing?.id, title, cat, dur, note)
            },
            onCancel = onDismiss,
        )
    }

    // Meal add/edit sheet
    GlassBottomSheetOverlay(
        visible = overlay is ActiveOverlay.MealEditor,
        onDismiss = onDismiss,
    ) {
        val existing = (overlay as? ActiveOverlay.MealEditor)?.existing
        MealEditorContent(
            existing = existing,
            onSave = { name, type ->
                onSaveMeal(existing?.id, name, type)
            },
            onCancel = onDismiss,
        )
    }

    // Weight dialog
    GlassDialogOverlay(
        visible = overlay is ActiveOverlay.WeightEditor,
        onDismiss = onDismiss,
    ) {
        val existing = (overlay as? ActiveOverlay.WeightEditor)?.existing
        val latest = state.allWeights.firstOrNull()?.weightKg ?: state.goals.targetWeightKg
        WeightEditorContent(
            existing = existing,
            defaultWeight = latest,
            onSave = { kg, note -> onSaveWeight(existing?.id, kg, note) },
            onCancel = onDismiss,
        )
    }

    // Daily Self-Rating sheet (1-10 + tags + note)
    GlassBottomSheetOverlay(
        visible = overlay is ActiveOverlay.RatingEditor,
        onDismiss = onDismiss,
    ) {
        SelfRatingContent(
            existing = state.todayRating,
            onSave = onSaveRating,
            onCancel = onDismiss,
        )
    }

    // Weekly Report sheet
    GlassBottomSheetOverlay(
        visible = overlay is ActiveOverlay.WeeklyReport,
        onDismiss = onDismiss,
    ) {
        WeeklyReportContent(report = state.weeklyReport)
    }

    // Theme 3-icon segmented capsule picker (Design Standard 3.3: no title, no X!)
    GlassDialogOverlay(
        visible = overlay is ActiveOverlay.ThemePicker,
        onDismiss = onDismiss,
    ) {
        ThemeSegmentedPicker(
            selected = state.themeMode,
            onSelect = onSelectTheme,
        )
    }

    // Language picker dialog
    GlassDialogOverlay(
        visible = overlay is ActiveOverlay.LanguagePicker,
        onDismiss = onDismiss,
    ) {
        LanguagePickerContent(
            selected = state.language,
            onSelect = onSelectLanguage,
        )
    }

    // Daily Goals editor dialog
    GlassDialogOverlay(
        visible = overlay is ActiveOverlay.GoalsEditor,
        onDismiss = onDismiss,
    ) {
        GoalsEditorContent(
            goals = state.goals,
            onSave = onSaveGoals,
            onCancel = onDismiss,
        )
    }

    // Minimal About card
    GlassDialogOverlay(
        visible = overlay is ActiveOverlay.About,
        onDismiss = onDismiss,
    ) {
        val strings = LocalAppStrings.current
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .clip(AppShapes.Fab)
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.LocalFireDepartment,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(30.dp),
                )
            }
            Text(
                text = "IronPulse",
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = strings.versionLabel,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }

    // Assistant Settings sheet
    GlassBottomSheetOverlay(
        visible = overlay is ActiveOverlay.AssistantSettings,
        onDismiss = onDismiss,
    ) {
        AssistantSettingsSheetContent(
            prefs = state.assistantPrefs,
            isDeepSeekKeyConfigured = state.assistant.isDeepSeekKeyConfigured,
            onUpdatePrefs = onUpdateAssistantPrefs,
            onOpenAuditLogs = onOpenAuditLogs,
            onOpenLlmSettings = onOpenLlmSettings,
            onDone = onDismiss,
        )
    }

    // Weight History sheet (triggered from top-bar History button in StatsScreen)
    GlassBottomSheetOverlay(
        visible = overlay is ActiveOverlay.WeightHistory,
        onDismiss = onDismiss,
    ) {
        WeightHistorySheetContent(
            weights = state.allWeights,
            onAddWeight = onAddWeightFromHistory,
            onEditWeight = onEditWeightFromHistory,
            onDeleteWeight = onDeleteWeight,
            onClose = onDismiss,
        )
    }

    // Assistant Audit Logs sheet
    GlassBottomSheetOverlay(
        visible = overlay is ActiveOverlay.AuditLogs,
        onDismiss = onDismiss,
    ) {
        AuditLogsSheetContent(
            logs = state.assistant.auditLogs,
            onClear = onClearAuditLogs,
            onClose = onDismiss,
        )
    }

    // MODONG API Diagnostics sheet
    GlassBottomSheetOverlay(
        visible = overlay is ActiveOverlay.GatewayDiagnostics,
        onDismiss = onDismiss,
    ) {
        GatewayDiagnosticsSheetContent(
            apiBaseUrl = state.apiBaseUrl,
            apiHealthStatus = state.authFlow.apiHealthStatus,
            isCheckingApi = state.authFlow.isCheckingApi,
            onSaveApiBaseUrl = onSaveApiBaseUrl,
            onCheckApiHealth = onCheckApiHealth,
            onClose = onDismiss,
        )
    }

    // Full-screen LLM Settings secondary page
    if (overlay is ActiveOverlay.LlmSettings) {
        LlmSettingsScreen(
            llmBaseUrl = state.assistantPrefs.llmBaseUrl,
            llmModel = state.assistantPrefs.llmModel,
            isDeepSeekKeyConfigured = state.assistant.isDeepSeekKeyConfigured,
            llmTestStatus = state.assistant.llmTestStatus,
            isTestingLlm = state.assistant.isTestingLlm,
            onSaveLlmEndpoint = onSaveLlmEndpoint,
            onTestLlmConnection = onTestLlmConnection,
            onClose = onDismiss,
        )
    }
}

@Composable
private fun glassFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedContainerColor = MaterialTheme.colorScheme.surfaceContainer,
    unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainer,
    focusedBorderColor = Color.Transparent,
    unfocusedBorderColor = Color.Transparent,
    cursorColor = MaterialTheme.colorScheme.primary,
    focusedTextColor = MaterialTheme.colorScheme.onSurface,
    unfocusedTextColor = MaterialTheme.colorScheme.onSurface,
)

@Composable
private fun WorkoutEditorContent(
    existing: WorkoutItem?,
    onSave: (String, WorkoutCategory, Int, String) -> Unit,
    onCancel: () -> Unit,
) {
    val strings = LocalAppStrings.current
    var title by remember(existing) { mutableStateOf(existing?.title.orEmpty()) }
    var category by remember(existing) { mutableStateOf(existing?.category ?: WorkoutCategory.STRENGTH) }
    var duration by remember(existing) { mutableStateOf(existing?.durationMinutes?.toString() ?: "45") }
    var note by remember(existing) { mutableStateOf(existing?.notes.orEmpty()) }

    CompactFilterBar(
        items = WorkoutCategory.entries.map { it to strings.categoryLabel(it) },
        selected = category,
        onSelect = { category = it },
    )

    OutlinedTextField(
        value = title,
        onValueChange = { title = it.take(100) },
        placeholder = { Text(strings.titleHint) },
        singleLine = true,
        shape = AppShapes.InputBox,
        colors = glassFieldColors(),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("workout_title_input"),
    )

    OutlinedTextField(
        value = duration,
        onValueChange = { duration = it.filter { c -> c.isDigit() }.take(3) },
        leadingIcon = {
            Icon(
                imageVector = Icons.Rounded.Timer,
                contentDescription = strings.duration,
                tint = MaterialTheme.colorScheme.secondary,
                modifier = Modifier.size(20.dp),
            )
        },
        placeholder = { Text(strings.durationHint) },
        singleLine = true,
        shape = AppShapes.InputBox,
        colors = glassFieldColors(),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("workout_duration_input"),
    )

    OutlinedTextField(
        value = note,
        onValueChange = { note = it.take(300) },
        placeholder = { Text(strings.noteHint) },
        singleLine = true,
        shape = AppShapes.InputBox,
        colors = glassFieldColors(),
        modifier = Modifier.fillMaxWidth(),
    )

    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Icon(
            imageVector = Icons.Rounded.AutoAwesome,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(15.dp),
        )
        Text(
            text = "保存后由助手自动估算消耗卡路里，若异常将留空",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.End),
    ) {
        FeedbackPillButton(onClick = onCancel) {
            Text(strings.cancel, style = MaterialTheme.typography.labelLarge)
        }
        FeedbackPillButton(
            isPrimary = true,
            enabled = title.isNotBlank(),
            modifier = Modifier.testTag("save_workout_button"),
            onClick = {
                onSave(
                    title,
                    category,
                    duration.toIntOrNull() ?: 30,
                    note,
                )
            },
        ) {
            Text(strings.save, style = MaterialTheme.typography.labelLarge)
        }
    }
}

@Composable
private fun MealEditorContent(
    existing: MealItem?,
    onSave: (String, MealType) -> Unit,
    onCancel: () -> Unit,
) {
    val strings = LocalAppStrings.current
    var name by remember(existing) { mutableStateOf(existing?.name.orEmpty()) }
    var mealType by remember(existing) { mutableStateOf(existing?.mealType ?: MealType.LUNCH) }

    CompactFilterBar(
        items = MealType.entries.map { it to strings.mealTypeLabel(it) },
        selected = mealType,
        onSelect = { mealType = it },
    )

    OutlinedTextField(
        value = name,
        onValueChange = { name = it.take(100) },
        placeholder = { Text(strings.mealNameHint) },
        singleLine = true,
        shape = AppShapes.InputBox,
        colors = glassFieldColors(),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("meal_name_input"),
    )

    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Icon(
            imageVector = Icons.Rounded.AutoAwesome,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.secondary,
            modifier = Modifier.size(15.dp),
        )
        Text(
            text = "保存后由助手自动估算热量、蛋白质、碳水与脂肪，可长按卡片重算",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.End),
    ) {
        FeedbackPillButton(onClick = onCancel) {
            Text(strings.cancel, style = MaterialTheme.typography.labelLarge)
        }
        FeedbackPillButton(
            isPrimary = true,
            containerColor = MaterialTheme.colorScheme.secondary,
            enabled = name.isNotBlank(),
            modifier = Modifier.testTag("save_meal_button"),
            onClick = { onSave(name, mealType) },
        ) {
            Text(strings.save, style = MaterialTheme.typography.labelLarge)
        }
    }
}

@Composable
private fun WeightEditorContent(
    existing: WeightItem?,
    defaultWeight: Double,
    onSave: (Double, String) -> Unit,
    onCancel: () -> Unit,
) {
    val strings = LocalAppStrings.current
    var weightText by remember(existing) {
        mutableStateOf(
            String.format(Locale.US, "%.1f", existing?.weightKg ?: defaultWeight)
        )
    }
    var note by remember(existing) { mutableStateOf(existing?.note.orEmpty()) }

    OutlinedTextField(
        value = weightText,
        onValueChange = { weightText = it.filter { c -> c.isDigit() || c == '.' }.take(6) },
        placeholder = { Text(strings.weightHint) },
        singleLine = true,
        shape = AppShapes.InputBox,
        colors = glassFieldColors(),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        modifier = Modifier.fillMaxWidth().testTag("weight_input"),
    )

    OutlinedTextField(
        value = note,
        onValueChange = { note = it.take(200) },
        placeholder = { Text(strings.noteHint) },
        singleLine = true,
        shape = AppShapes.InputBox,
        colors = glassFieldColors(),
        modifier = Modifier.fillMaxWidth(),
    )

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.End),
    ) {
        FeedbackPillButton(onClick = onCancel) {
            Text(strings.cancel, style = MaterialTheme.typography.labelLarge)
        }
        val parsed = weightText.toDoubleOrNull()
        FeedbackPillButton(
            isPrimary = true,
            enabled = parsed != null && parsed in 20.0..400.0,
            onClick = { onSave(parsed ?: defaultWeight, note) },
        ) {
            Text(strings.save, style = MaterialTheme.typography.labelLarge)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SelfRatingContent(
    existing: DailyRatingItem?,
    onSave: (Int, List<String>, String) -> Unit,
    onCancel: () -> Unit,
) {
    val strings = LocalAppStrings.current
    var score by remember(existing) { mutableIntStateOf(existing?.score ?: 8) }
    val selectedTags = remember(existing) {
        mutableStateListOf<String>().apply { addAll(existing?.tags.orEmpty()) }
    }
    var note by remember(existing) { mutableStateOf(existing?.note.orEmpty()) }

    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(
                imageVector = Icons.Rounded.Star,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(30.dp),
            )
            Text(
                text = "$score / 10",
                style = MaterialTheme.typography.displayMedium.copy(fontWeight = FontWeight.ExtraBold),
                color = MaterialTheme.colorScheme.onSurface,
            )
        }

        // 1..10 compact interactive score selector
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
            verticalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            (1..10).forEach { value ->
                val active = value <= score
                val isSelected = value == score
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .bouncyClickable(
                            pressedScale = 0.88f,
                            shape = CircleShape,
                            backgroundColor = when {
                                isSelected -> MaterialTheme.colorScheme.primary
                                active -> MaterialTheme.colorScheme.primaryContainer
                                else -> MaterialTheme.colorScheme.surfaceContainer
                            },
                            onClick = { score = value },
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = value.toString(),
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = when {
                            isSelected -> MaterialTheme.colorScheme.onPrimary
                            active -> MaterialTheme.colorScheme.onPrimaryContainer
                            else -> MaterialTheme.colorScheme.onSurfaceVariant
                        },
                    )
                }
            }
        }

        // Reflection tags
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            strings.ratingTags.forEach { tag ->
                val picked = tag in selectedTags
                Box(
                    modifier = Modifier
                        .bouncyClickable(
                            pressedScale = 0.94f,
                            shape = AppShapes.FilterChip,
                            backgroundColor = if (picked) {
                                MaterialTheme.colorScheme.secondaryContainer
                            } else {
                                MaterialTheme.colorScheme.surfaceContainer
                            },
                            onClick = {
                                if (picked) selectedTags.remove(tag)
                                else if (selectedTags.size < 6) selectedTags.add(tag)
                            },
                        )
                        .padding(horizontal = 12.dp, vertical = 7.dp),
                ) {
                    Text(
                        text = tag,
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontWeight = if (picked) FontWeight.Bold else FontWeight.Medium,
                        ),
                        color = if (picked) {
                            MaterialTheme.colorScheme.onSecondaryContainer
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                    )
                }
            }
        }

        OutlinedTextField(
            value = note,
            onValueChange = { note = it.take(300) },
            placeholder = { Text(strings.noteHint) },
            singleLine = true,
            shape = AppShapes.InputBox,
            colors = glassFieldColors(),
            modifier = Modifier.fillMaxWidth(),
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.End),
        ) {
            FeedbackPillButton(onClick = onCancel) {
                Text(strings.cancel, style = MaterialTheme.typography.labelLarge)
            }
            FeedbackPillButton(
                isPrimary = true,
                modifier = Modifier.testTag("save_rating_button"),
                onClick = { onSave(score, selectedTags.toList(), note) },
            ) {
                Text(strings.save, style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}

@Composable
private fun WeeklyReportContent(report: WeeklyReportSummary?) {
    val strings = LocalAppStrings.current
    if (report == null) return

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "${report.startDateKey.takeLast(5)} — ${report.endDateKey.takeLast(5)}",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
            )
            Box(
                modifier = Modifier
                    .clip(AppShapes.Pill)
                    .background(MaterialTheme.colorScheme.secondaryContainer)
                    .padding(horizontal = 10.dp, vertical = 4.dp),
            ) {
                Text(
                    text = "${strings.streak} ${report.streakDays}${strings.daysUnit}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            ReportMetricBox(
                label = strings.avgWeight,
                value = report.averageWeightKg?.let { String.format(Locale.US, "%.1f kg", it) } ?: "--",
                modifier = Modifier.weight(1f),
            )
            ReportMetricBox(
                label = strings.weightChange,
                value = report.weightDeltaKg?.let { String.format(Locale.US, "%+.1f kg", it) } ?: "--",
                accent = MaterialTheme.colorScheme.secondary,
                modifier = Modifier.weight(1f),
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            ReportMetricBox(
                label = strings.burned,
                value = "${report.totalBurnedKcal} ${strings.kcalUnit}",
                accent = MaterialTheme.colorScheme.primary,
                modifier = Modifier.weight(1f),
            )
            val pct = if (report.totalWorkouts > 0) (report.completedWorkouts * 100 / report.totalWorkouts) else 0
            ReportMetricBox(
                label = strings.adherence,
                value = "$pct%",
                modifier = Modifier.weight(1f),
            )
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(AppShapes.SubCard)
                .background(MaterialTheme.colorScheme.surfaceContainer)
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = strings.avgRating,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = report.averageSelfRating?.let { String.format(Locale.US, "%.1f / 10", it) } ?: "--",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.primary,
                )
            }
            SelfRatingMiniBars(dailyScores = report.dailyRatings)
        }
    }
}

@Composable
private fun ReportMetricBox(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    accent: Color = MaterialTheme.colorScheme.onSurface,
) {
    Column(
        modifier = modifier
            .clip(AppShapes.InnerCard)
            .background(MaterialTheme.colorScheme.surfaceContainer)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text = value,
            style = MaterialTheme.typography.titleLarge.copy(fontSize = 18.sp, fontWeight = FontWeight.Bold),
            color = accent,
            maxLines = 1,
        )
    }
}

@Composable
private fun ThemeSegmentedPicker(
    selected: ThemeMode,
    onSelect: (ThemeMode) -> Unit,
) {
    val options = listOf(
        ThemeMode.SYSTEM to Icons.Rounded.BrightnessAuto,
        ThemeMode.LIGHT to Icons.Rounded.LightMode,
        ThemeMode.DARK to Icons.Rounded.DarkMode,
    )
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(AppShapes.Pill)
            .background(MaterialTheme.colorScheme.surfaceContainer)
            .padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        options.forEach { (mode, icon) ->
            val isSelected = mode == selected
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .bouncyClickable(
                        pressedScale = 0.94f,
                        shape = AppShapes.Pill,
                        backgroundColor = if (isSelected) MaterialTheme.colorScheme.primary else Color.Transparent,
                        onClick = { onSelect(mode) },
                    )
                    .testTag("theme_option_${mode.name.lowercase()}"),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = mode.name,
                    tint = if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(22.dp),
                )
            }
        }
    }
}

@Composable
private fun LanguagePickerContent(
    selected: AppLanguage,
    onSelect: (AppLanguage) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        AppLanguage.entries.forEach { lang ->
            val active = lang == selected
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 48.dp)
                    .clip(AppShapes.InnerCard)
                    .background(
                        if (active) MaterialTheme.colorScheme.primaryContainer else Color.Transparent
                    )
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = { onSelect(lang) },
                    )
                    .padding(horizontal = 14.dp, vertical = 10.dp)
                    .testTag("lang_option_${lang.code}"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = lang.nativeName,
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                    ),
                    color = if (active) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface,
                )
                if (active) {
                    Icon(
                        imageVector = Icons.Rounded.Check,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun GoalsEditorContent(
    goals: UserGoals,
    onSave: (Int, Int, Double) -> Unit,
    onCancel: () -> Unit,
) {
    val strings = LocalAppStrings.current
    var burn by remember(goals) { mutableStateOf(goals.dailyCalorieBurnGoal.toString()) }
    var intake by remember(goals) { mutableStateOf(goals.dailyCalorieIntakeGoal.toString()) }
    var weight by remember(goals) { mutableStateOf(String.format(Locale.US, "%.1f", goals.targetWeightKg)) }

    OutlinedTextField(
        value = burn,
        onValueChange = { burn = it.filter { c -> c.isDigit() }.take(4) },
        label = { Text(strings.burnGoal) },
        singleLine = true,
        shape = AppShapes.InputBox,
        colors = glassFieldColors(),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        modifier = Modifier.fillMaxWidth(),
    )
    OutlinedTextField(
        value = intake,
        onValueChange = { intake = it.filter { c -> c.isDigit() }.take(4) },
        label = { Text(strings.intakeGoal) },
        singleLine = true,
        shape = AppShapes.InputBox,
        colors = glassFieldColors(),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        modifier = Modifier.fillMaxWidth(),
    )
    OutlinedTextField(
        value = weight,
        onValueChange = { weight = it.filter { c -> c.isDigit() || c == '.' }.take(6) },
        label = { Text(strings.targetWeight) },
        singleLine = true,
        shape = AppShapes.InputBox,
        colors = glassFieldColors(),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        modifier = Modifier.fillMaxWidth(),
    )

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.End),
    ) {
        FeedbackPillButton(onClick = onCancel) {
            Text(strings.cancel, style = MaterialTheme.typography.labelLarge)
        }
        FeedbackPillButton(
            isPrimary = true,
            onClick = {
                onSave(
                    burn.toIntOrNull() ?: goals.dailyCalorieBurnGoal,
                    intake.toIntOrNull() ?: goals.dailyCalorieIntakeGoal,
                    weight.toDoubleOrNull() ?: goals.targetWeightKg,
                )
            },
        ) {
            Text(strings.save, style = MaterialTheme.typography.labelLarge)
        }
    }
}
