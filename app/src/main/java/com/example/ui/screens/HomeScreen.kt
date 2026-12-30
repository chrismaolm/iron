package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DirectionsRun
import androidx.compose.material.icons.rounded.DirectionsWalk
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.FitnessCenter
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.SelfImprovement
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.data.PumpQuoteSpecs
import com.example.data.WorkoutCategory
import com.example.data.WorkoutItem
import com.example.data.dateKeyDaysAgo
import com.example.data.todayDateKey
import com.example.i18n.LocalAppStrings
import com.example.ui.components.CardAdaptiveBadge
import com.example.ui.components.CompactFilterBar
import com.example.ui.components.ExpandableSearchHeader
import com.example.ui.components.FeedbackIconButton
import com.example.ui.components.FeedbackPillButton
import com.example.ui.components.ItemOverflowMenu
import com.example.ui.components.OverflowMenuItem
import com.example.ui.components.bouncyClickable
import com.example.ui.components.rememberCollapsibleHeaderOverscrollController
import com.example.ui.theme.AppShapes
import com.example.ui.theme.tnum
import com.example.ui.viewmodel.IronPulseUiState
import kotlinx.coroutines.launch

@Composable
fun HomeScreen(
    state: IronPulseUiState,
    listState: LazyListState,
    scrollToTopTrigger: Int,
    onShiftDate: (Long) -> Unit,
    onSelectCategory: (WorkoutCategory?) -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onToggleWorkout: (WorkoutItem) -> Unit,
    onAddWorkout: () -> Unit,
    onEditWorkout: (WorkoutItem) -> Unit,
    onDuplicateWorkout: (WorkoutItem) -> Unit,
    onDeleteWorkout: (WorkoutItem) -> Unit,
    onRecalculateWorkout: (WorkoutItem) -> Unit = {},
    onAdjustSteps: (Int) -> Unit = {},
    onOpenRating: () -> Unit,
    onDismissGuide: () -> Unit,
) {
    val strings = LocalAppStrings.current
    var isSearchExpanded by remember { mutableStateOf(false) }
    val scrollController = rememberCollapsibleHeaderOverscrollController(listState = listState)

    LaunchedEffect(isSearchExpanded) {
        scrollController.setHeaderLockedExpanded(isSearchExpanded)
    }

    LaunchedEffect(scrollToTopTrigger) {
        if (scrollToTopTrigger > 0) {
            scrollController.resetToExpanded()
            listState.animateScrollToItem(0)
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                enabled = isSearchExpanded,
                onClick = {
                    isSearchExpanded = false
                    onSearchQueryChange("")
                },
            ),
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
            // 1. First-launch lightweight non-blocking frosted guide pill
            item(key = "guide_tip", contentType = "guide") {
                AnimatedVisibility(
                    visible = !state.hasSeenGuide,
                    enter = fadeIn(tween(220)),
                    exit = fadeOut(tween(180)),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(AppShapes.InnerCard)
                            .background(MaterialTheme.colorScheme.secondaryContainer, AppShapes.InnerCard)
                            .bouncyClickable(pressedScale = 0.98f, shape = AppShapes.InnerCard, onClick = onDismissGuide)
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AutoAwesome,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.size(18.dp),
                        )
                        Text(
                            text = strings.guideHint,
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.weight(1f),
                            maxLines = 2,
                        )
                    }
                }
            }

            // 2. Hero Daily Mental Pre-Workout Card ("精神氮泵")
            item(key = "pump_hero", contentType = "hero") {
                DailyPumpHeroCard()
            }

            // 3. Compact horizontal KPI Row (icon + value only, no text labels)
            item(key = "kpi_strip", contentType = "kpi") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    val burnedText = if (state.hasTodayBurnData) {
                        "${state.todayBurnedKcal}"
                    } else {
                        "—"
                    }
                    MiniKpiIsland(
                        icon = Icons.Rounded.LocalFireDepartment,
                        value = burnedText,
                        contentDescription = strings.burned,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.weight(1f),
                    )
                    MiniKpiIsland(
                        icon = Icons.Rounded.Timer,
                        value = "${state.todayDurationMinutes}${strings.minutesShort}",
                        contentDescription = strings.duration,
                        tint = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.weight(1f),
                    )
                    MiniKpiIsland(
                        icon = Icons.Rounded.Star,
                        value = state.todayRating?.let { "${it.score}/10" } ?: "--",
                        contentDescription = strings.rateToday,
                        tint = MaterialTheme.colorScheme.primary,
                        onClick = onOpenRating,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("home_self_rating_card"),
                    )
                }
            }

            // 4. Date selector + compact category filter bar
            item(key = "filters", contentType = "filter") {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        val dateLabel = when (state.selectedDateKey) {
                            todayDateKey() -> "${strings.todayLabel} · ${state.selectedDateKey.takeLast(5)}"
                            dateKeyDaysAgo(1) -> "${strings.yesterdayLabel} · ${state.selectedDateKey.takeLast(5)}"
                            else -> state.selectedDateKey
                        }
                        Text(
                            text = dateLabel,
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onBackground,
                        )
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            FeedbackIconButton(
                                onClick = { onShiftDate(-1) },
                                contentDescription = "Previous day",
                                visualSize = 36.dp,
                            ) {
                                Icon(Icons.AutoMirrored.Rounded.KeyboardArrowLeft, null, Modifier.size(20.dp))
                            }
                            FeedbackIconButton(
                                onClick = { onShiftDate(1) },
                                contentDescription = "Next day",
                                enabled = state.selectedDateKey != todayDateKey(),
                                visualSize = 36.dp,
                                tint = if (state.selectedDateKey == todayDateKey()) {
                                    MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f)
                                } else {
                                    MaterialTheme.colorScheme.onSurface
                                },
                            ) {
                                Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, null, Modifier.size(20.dp))
                            }
                        }
                    }

                    val filterItems = listOf(
                        null to strings.all,
                        WorkoutCategory.STRENGTH to strings.strength,
                        WorkoutCategory.CARDIO to strings.cardio,
                        WorkoutCategory.HIIT to strings.hiit,
                        WorkoutCategory.MOBILITY to strings.mobility,
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        CompactFilterBar(
                            items = filterItems,
                            selected = state.workoutCategoryFilter,
                            onSelect = onSelectCategory,
                            modifier = Modifier.weight(1f),
                        )
                        FeedbackIconButton(
                            onClick = onAddWorkout,
                            contentDescription = strings.addWorkout,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.testTag("home_category_add_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Add,
                                contentDescription = null,
                                modifier = Modifier.size(26.dp),
                            )
                        }
                    }
                }
            }

            // 4.5 Today's steps as a workout item in Home training list
            val showStepWorkout = state.selectedDateKey == todayDateKey() &&
                (state.workoutCategoryFilter == null || state.workoutCategoryFilter == WorkoutCategory.CARDIO) &&
                (state.workoutSearchQuery.isBlank() ||
                    "今日步数".contains(state.workoutSearchQuery.trim(), ignoreCase = true) ||
                    "步行".contains(state.workoutSearchQuery.trim(), ignoreCase = true) ||
                    "steps".contains(state.workoutSearchQuery.trim(), ignoreCase = true))

            if (showStepWorkout) {
                item(key = "step_workout_today", contentType = "workout_steps") {
                    StepWorkoutCard(
                        steps = state.goals.todaySteps,
                        goalSteps = state.goals.dailyStepsGoal,
                        estimatedMinutes = state.stepWorkoutMinutes,
                        estimatedCalories = state.stepWorkoutCalories,
                        onAdjustSteps = onAdjustSteps,
                    )
                }
            }

            // 5. Workout plan cards or scrollable empty state
            if (state.workoutsForDay.isEmpty() && !showStepWorkout) {
                item(key = "empty_workouts", contentType = "empty") {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 44.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(64.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.surface),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.FitnessCenter,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(28.dp),
                            )
                        }
                        Text(
                            text = strings.emptyWorkouts,
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        FeedbackPillButton(onClick = onAddWorkout, isPrimary = true) {
                            Text(strings.addWorkout, style = MaterialTheme.typography.labelLarge)
                        }
                    }
                }
            } else {
                items(
                    items = state.workoutsForDay,
                    key = { it.id },
                    contentType = { "workout" },
                ) { workout ->
                    WorkoutIslandCard(
                        workout = workout,
                        isCalculating = workout.id in state.calculatingWorkoutIds,
                        onToggle = { onToggleWorkout(workout) },
                        onEdit = { onEditWorkout(workout) },
                        onRecalculate = { onRecalculateWorkout(workout) },
                        onDuplicate = { onDuplicateWorkout(workout) },
                        onDelete = { onDeleteWorkout(workout) },
                    )
                }
            }
        }

        // Floating top bar with smooth graphicsLayer hide/reveal (no + button here)
        ExpandableSearchHeader(
            title = strings.homeTitle,
            statBadge = "${state.todayCompletedCount}/${state.todayPlannedCount}",
            searchQuery = state.workoutSearchQuery,
            isSearchExpanded = isSearchExpanded,
            onSearchExpandedChange = { expanded ->
                isSearchExpanded = expanded
                scrollController.setHeaderLockedExpanded(expanded)
            },
            onSearchQueryChange = onSearchQueryChange,
            onAddClick = null,
            isInteractive = scrollController.isHeaderInteractive || isSearchExpanded,
            modifier = Modifier
                .align(Alignment.TopCenter)
                .then(scrollController.headerGraphicsModifier()),
        )
    }
}

@Composable
private fun DailyPumpHeroCard() {
    val strings = LocalAppStrings.current
    val scope = rememberCoroutineScope()
    val pagerState = rememberPagerState(initialPage = 0, pageCount = { PumpQuoteSpecs.size })
    val isPreview = LocalInspectionMode.current

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        HorizontalPager(
            state = pagerState,
            modifier = Modifier
                .fillMaxWidth()
                .clip(AppShapes.HeroCard),
            pageSpacing = 12.dp,
        ) { page ->
            val spec = PumpQuoteSpecs[page]
            val quoteText = strings.pumpQuotes[page]
            val previewPainter = if (isPreview) painterResource(spec.imageRes) else null

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(4f / 3f)
                    .clip(AppShapes.HeroCard)
                    .background(Color(spec.accentHex))
                    .bouncyClickable(
                        pressedScale = 0.985f,
                        shape = AppShapes.HeroCard,
                        onClick = {
                            scope.launch {
                                val next = (pagerState.currentPage + 1) % PumpQuoteSpecs.size
                                pagerState.animateScrollToPage(next)
                            }
                        },
                    )
                    .testTag("pump_hero_card"),
            ) {
                AsyncImage(
                    model = spec.imageRes,
                    contentDescription = quoteText.badge,
                    placeholder = previewPainter,
                    error = previewPainter,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )

                // Dark bottom vignette scrim so quote text always pops crisp white
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                colorStops = arrayOf(
                                    0f to Color.Black.copy(alpha = 0.14f),
                                    0.45f to Color.Black.copy(alpha = 0.10f),
                                    0.78f to Color.Black.copy(alpha = 0.68f),
                                    1f to Color.Black.copy(alpha = 0.90f),
                                )
                            )
                        ),
                )

                // Top-left adaptive frosted badge
                CardAdaptiveBadge(
                    text = quoteText.badge,
                    leadingIcon = Icons.Rounded.Bolt,
                    tintColor = Color.White,
                    scrimBase = Color(spec.accentHex),
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(14.dp),
                )

                // Top-right page index frosted pill
                CardAdaptiveBadge(
                    text = "${page + 1}/${PumpQuoteSpecs.size}",
                    tintColor = Color.White,
                    scrimBase = Color(spec.accentHex),
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(14.dp),
                )

                // Quote text anchored cleanly bottom-left
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp, vertical = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = quoteText.quote,
                        style = MaterialTheme.typography.titleLarge.copy(
                            fontSize = 19.sp,
                            lineHeight = 26.sp,
                            fontWeight = FontWeight.Bold,
                        ),
                        color = Color.White,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(width = 18.dp, height = 3.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.secondary),
                        )
                        Text(
                            text = quoteText.author,
                            style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 1.2.sp),
                            color = Color.White.copy(alpha = 0.78f),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MiniKpiIsland(
    icon: ImageVector,
    value: String,
    contentDescription: String,
    tint: Color,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
) {
    val cardMod = modifier
        .clip(AppShapes.SubCard)
        .background(MaterialTheme.colorScheme.surface, AppShapes.SubCard)
        .then(
            if (onClick != null) {
                Modifier.bouncyClickable(pressedScale = 0.97f, shape = AppShapes.SubCard, onClick = onClick)
            } else Modifier
        )
        .padding(horizontal = 12.dp, vertical = 14.dp)

    Row(
        modifier = cardMod,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = tint,
            modifier = Modifier.size(18.dp),
        )
        Text(
            text = value,
            style = MaterialTheme.typography.titleMedium.tnum().copy(fontWeight = FontWeight.Bold),
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
        )
    }
}

@Composable
private fun StepWorkoutCard(
    steps: Int,
    goalSteps: Int,
    estimatedMinutes: Int,
    estimatedCalories: Int,
    onAdjustSteps: (Int) -> Unit,
) {
    val strings = LocalAppStrings.current
    val reachedGoal = steps >= goalSteps && goalSteps > 0
    val badgeBg = if (reachedGoal) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.secondaryContainer
    val badgeFg = if (reachedGoal) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.secondary

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(AppShapes.IslandCard)
            .background(MaterialTheme.colorScheme.surface, AppShapes.IslandCard)
            .padding(start = 14.dp, end = 4.dp, top = 12.dp, bottom = 12.dp)
            .testTag("home_step_workout_card"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(
            modifier = Modifier
                .size(32.dp)
                .clip(CircleShape)
                .background(badgeBg),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = if (reachedGoal) Icons.Rounded.Check else Icons.Rounded.DirectionsWalk,
                contentDescription = "今日步数",
                tint = badgeFg,
                modifier = Modifier.size(17.dp),
            )
        }

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                text = "今日步数 · $steps / $goalSteps",
                style = MaterialTheme.typography.titleMedium.tnum(),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = strings.cardio,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                )
                Text(
                    text = "$estimatedMinutes${strings.minutesShort}",
                    style = MaterialTheme.typography.labelSmall.tnum(),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = "$estimatedCalories ${strings.kcalUnit}",
                    style = MaterialTheme.typography.labelSmall.tnum(),
                    color = MaterialTheme.colorScheme.secondary,
                )
            }
        }

        Row(verticalAlignment = Alignment.CenterVertically) {
            FeedbackIconButton(
                onClick = { onAdjustSteps(-500) },
                contentDescription = "-500 步",
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.testTag("home_steps_minus"),
            ) {
                Icon(Icons.Rounded.Remove, contentDescription = null, modifier = Modifier.size(18.dp))
            }
            FeedbackIconButton(
                onClick = { onAdjustSteps(500) },
                contentDescription = "+500 步",
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.testTag("home_steps_plus"),
            ) {
                Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
            }
        }
    }
}

@Composable
private fun WorkoutIslandCard(
    workout: WorkoutItem,
    isCalculating: Boolean,
    onToggle: () -> Unit,
    onEdit: () -> Unit,
    onRecalculate: () -> Unit,
    onDuplicate: () -> Unit,
    onDelete: () -> Unit,
) {
    val strings = LocalAppStrings.current
    val categoryIcon = when (workout.category) {
        WorkoutCategory.STRENGTH -> Icons.Rounded.FitnessCenter
        WorkoutCategory.CARDIO -> Icons.Rounded.DirectionsRun
        WorkoutCategory.HIIT -> Icons.Rounded.Bolt
        WorkoutCategory.MOBILITY -> Icons.Rounded.SelfImprovement
    }
    val checkBg = if (workout.completed) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainer

    val calorieText = when {
        isCalculating -> "计算中..."
        workout.caloriesBurned != null -> "${workout.caloriesBurned} ${strings.kcalUnit}"
        else -> "—"
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(AppShapes.IslandCard)
            .background(MaterialTheme.colorScheme.surface, AppShapes.IslandCard)
            .bouncyClickable(pressedScale = 0.985f, shape = AppShapes.IslandCard, onClick = onToggle)
            .padding(start = 14.dp, end = 4.dp, top = 12.dp, bottom = 12.dp)
            .testTag("workout_card_${workout.id}"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // Check circle
        Box(
            modifier = Modifier
                .size(32.dp)
                .clip(CircleShape)
                .background(checkBg),
            contentAlignment = Alignment.Center,
        ) {
            if (workout.completed) {
                Icon(
                    imageVector = Icons.Rounded.Check,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.size(18.dp),
                )
            } else {
                Icon(
                    imageVector = categoryIcon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(16.dp),
                )
            }
        }

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                text = workout.title,
                style = MaterialTheme.typography.titleMedium.copy(
                    textDecoration = if (workout.completed) TextDecoration.LineThrough else TextDecoration.None,
                ),
                color = if (workout.completed) {
                    MaterialTheme.colorScheme.onSurfaceVariant
                } else {
                    MaterialTheme.colorScheme.onSurface
                },
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = strings.categoryLabel(workout.category),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                )
                Text(
                    text = "${workout.durationMinutes}${strings.minutesShort}",
                    style = MaterialTheme.typography.labelSmall.tnum(),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = calorieText,
                    style = MaterialTheme.typography.labelSmall.tnum(),
                    color = if (workout.caloriesBurned != null || isCalculating) {
                        MaterialTheme.colorScheme.secondary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f)
                    },
                )
            }
        }

        ItemOverflowMenu(
            contentDescription = strings.edit,
            items = listOf(
                OverflowMenuItem("助手重算消耗", Icons.Rounded.AutoAwesome, onClick = onRecalculate),
                OverflowMenuItem(strings.edit, Icons.Rounded.Edit, onClick = onEdit),
                OverflowMenuItem(strings.duplicate, Icons.Rounded.ContentCopy, onClick = onDuplicate),
                OverflowMenuItem(strings.delete, Icons.Rounded.DeleteOutline, isDanger = true, onClick = onDelete),
            ),
        )
    }
}
