package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Assessment
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.StatsRange
import com.example.i18n.LocalAppStrings
import com.example.ui.components.CompactSortTabs
import com.example.ui.components.ExpandableSearchHeader
import com.example.ui.components.FeedbackPillButton
import com.example.ui.components.bouncyClickable
import com.example.ui.components.rememberCollapsibleHeaderOverscrollController
import com.example.ui.theme.AppShapes
import com.example.ui.theme.tnum
import com.example.ui.viewmodel.IronPulseUiState
import java.util.Locale

@Composable
fun StatsScreen(
    state: IronPulseUiState,
    listState: LazyListState,
    scrollToTopTrigger: Int,
    onSelectRange: (StatsRange) -> Unit,
    onLogWeight: () -> Unit,
    onOpenWeightHistory: () -> Unit = {},
    onOpenWeeklyReport: () -> Unit,
    onAdjustSteps: (Int) -> Unit = {},
) {
    val strings = LocalAppStrings.current
    val scrollController = rememberCollapsibleHeaderOverscrollController(listState = listState)

    LaunchedEffect(scrollToTopTrigger) {
        if (scrollToTopTrigger > 0) {
            scrollController.resetToExpanded()
            listState.animateScrollToItem(0)
        }
    }

    val latestWeight = state.allWeights.firstOrNull()?.weightKg

    Box(
        modifier = Modifier.fillMaxSize(),
    ) {
        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 600.dp)
                .align(Alignment.TopCenter)
                .then(scrollController.listScrollModifier()),
            contentPadding = PaddingValues(
                top = 104.dp,
                bottom = 112.dp,
                start = 16.dp,
                end = 16.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            // 1. Weekly Report CTA Island (high-contrast dark/crimson anchor card)
            item(key = "weekly_report_cta", contentType = "cta") {
                val report = state.weeklyReport
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(AppShapes.IslandCard)
                        .background(MaterialTheme.colorScheme.primary, AppShapes.IslandCard)
                        .bouncyClickable(pressedScale = 0.98f, shape = AppShapes.IslandCard, onClick = onOpenWeeklyReport)
                        .padding(horizontal = 18.dp, vertical = 16.dp)
                        .testTag("weekly_report_card"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(AppShapes.IconContainer)
                            .background(Color.White.copy(alpha = 0.18f)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Assessment,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.size(24.dp),
                        )
                    }
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(3.dp),
                    ) {
                        Text(
                            text = strings.weeklyReport,
                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onPrimary,
                        )
                        val deltaStr = report?.weightDeltaKg?.let {
                            String.format(Locale.US, "%+.1f kg", it)
                        } ?: "--"
                        val ratingStr = report?.averageSelfRating?.let {
                            String.format(Locale.US, "%.1f/10", it)
                        } ?: "--"
                        Text(
                            text = "$deltaStr  ·  ${report?.totalBurnedKcal ?: 0} ${strings.kcalUnit}  ·  ★ $ratingStr",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.88f),
                            maxLines = 1,
                        )
                    }
                    Icon(
                        imageVector = Icons.Rounded.ChevronRight,
                        contentDescription = strings.viewReport,
                        tint = MaterialTheme.colorScheme.onPrimary,
                    )
                }
            }

            // 1.5 Daily Goals Progress Island (OpenAPI /api/v1/goals/daily)
            item(key = "daily_goals_progress", contentType = "goals") {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(AppShapes.IslandCard)
                        .background(MaterialTheme.colorScheme.surface, AppShapes.IslandCard)
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "今日步数",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(48.dp)
                                    .bouncyClickable(pressedScale = 0.9f, shape = AppShapes.Pill, onClick = { onAdjustSteps(-500) }),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(Icons.Rounded.Remove, contentDescription = "-500 步", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Text(
                                text = "${state.goals.todaySteps} / ${state.goals.dailyStepsGoal}",
                                style = MaterialTheme.typography.titleMedium.tnum().copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.primary,
                            )
                            Box(
                                modifier = Modifier
                                    .size(48.dp)
                                    .bouncyClickable(pressedScale = 0.9f, shape = AppShapes.Pill, onClick = { onAdjustSteps(500) }),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(Icons.Rounded.Add, contentDescription = "+500 步", tint = MaterialTheme.colorScheme.primary)
                            }
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        MiniGoalChip(
                            label = "时长",
                            value = "${state.todayDurationMinutes}/${state.goals.dailyDurationGoalMinutes}m",
                            modifier = Modifier.weight(1f),
                        )
                        MiniGoalChip(
                            label = "距离",
                            value = String.format(Locale.US, "%.1f/%.1fkm", state.todayDistanceKm, state.goals.dailyDistanceKmGoal),
                            modifier = Modifier.weight(1f),
                        )
                        MiniGoalChip(
                            label = "容量",
                            value = "${state.todayVolumeKg.toInt()}/${state.goals.dailyVolumeKgGoal}kg",
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }

            // 2. Time range selector row
            item(key = "range_tabs", contentType = "filter") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = strings.burnVsIntake,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                    CompactSortTabs(
                        items = StatsRange.entries.map { it to it.label },
                        selected = state.statsRange,
                        onSelect = onSelectRange,
                    )
                }
            }

            // 3. Burn vs Intake bar chart island
            item(key = "burn_intake_chart", contentType = "chart") {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(AppShapes.IslandCard)
                        .background(MaterialTheme.colorScheme.surface, AppShapes.IslandCard)
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                        LegendDot(MaterialTheme.colorScheme.secondary, strings.intake)
                        LegendDot(MaterialTheme.colorScheme.primary, strings.burned)
                    }
                    BurnVsIntakeBarChart(points = state.chartPoints)
                }
            }

            // 4. Activity Duration bar chart island
            item(key = "duration_chart", contentType = "chart") {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(AppShapes.IslandCard)
                        .background(MaterialTheme.colorScheme.surface, AppShapes.IslandCard)
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = strings.durationTrend,
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        val totalMins = state.chartPoints.sumOf { it.durationMinutes }
                        Text(
                            text = "$totalMins ${strings.minutesShort}",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                    DurationTrendChart(points = state.chartPoints)
                }
            }

            // 5. Weight Trend curve chart island
            item(key = "weight_chart", contentType = "chart") {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(AppShapes.IslandCard)
                        .background(MaterialTheme.colorScheme.surface, AppShapes.IslandCard)
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = strings.weightTrend,
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = String.format(Locale.US, "%.1f %s", state.goals.targetWeightKg, strings.kgUnit),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.secondary,
                        )
                    }
                    if (state.chartPoints.any { it.weightKg != null }) {
                        WeightTrendLineChart(
                            points = state.chartPoints,
                            targetWeightKg = state.goals.targetWeightKg,
                        )
                    } else {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 24.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            FeedbackPillButton(onClick = onLogWeight, isPrimary = true) {
                                Text(strings.logWeight, style = MaterialTheme.typography.labelLarge)
                            }
                        }
                    }
                }
            }
        }

        ExpandableSearchHeader(
            title = strings.statsTitle,
            statBadge = latestWeight?.let { String.format(Locale.US, "%.1f %s", it, strings.kgUnit) },
            searchQuery = "",
            isSearchExpanded = false,
            onSearchExpandedChange = {},
            onSearchQueryChange = {},
            onAddClick = onLogWeight,
            onHistoryClick = onOpenWeightHistory,
            searchEnabled = false,
            isInteractive = scrollController.isHeaderInteractive,
            modifier = Modifier
                .align(Alignment.TopCenter)
                .then(scrollController.headerGraphicsModifier()),
        )
    }
}

@Composable
private fun MiniGoalChip(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .clip(AppShapes.InnerCard)
            .background(MaterialTheme.colorScheme.surfaceContainerLow)
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
        )
        Text(
            text = value,
            style = MaterialTheme.typography.labelMedium.tnum().copy(fontWeight = FontWeight.SemiBold),
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
        )
    }
}
