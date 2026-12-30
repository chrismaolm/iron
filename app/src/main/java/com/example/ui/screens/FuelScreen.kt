package com.example.ui.screens

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BakeryDining
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DinnerDining
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Fastfood
import androidx.compose.material.icons.rounded.LunchDining
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.MealItem
import com.example.data.MealType
import com.example.i18n.LocalAppStrings
import com.example.ui.components.CompactFilterBar
import com.example.ui.components.ExpandableSearchHeader
import com.example.ui.components.FeedbackPillButton
import com.example.ui.components.ItemOverflowMenu
import com.example.ui.components.OverflowMenuItem
import com.example.ui.components.bouncyClickable
import com.example.ui.components.rememberCollapsibleHeaderOverscrollController
import com.example.ui.theme.AppShapes
import com.example.ui.theme.tnum
import com.example.ui.viewmodel.IronPulseUiState

@Composable
fun FuelScreen(
    state: IronPulseUiState,
    listState: LazyListState,
    scrollToTopTrigger: Int,
    onSelectMealType: (MealType?) -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onAddMeal: () -> Unit,
    onEditMeal: (MealItem) -> Unit,
    onRecalculateMeal: (MealItem) -> Unit = {},
    onDuplicateMeal: (MealItem) -> Unit,
    onDeleteMeal: (MealItem) -> Unit,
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
            // Dual calorie ring + macro bars island
            item(key = "macro_summary", contentType = "summary") {
                val burnProgress = state.todayBurnedKcal.toFloat() / state.goals.dailyCalorieBurnGoal.coerceAtLeast(1)
                val intakeProgress = state.todayIntakeKcal.toFloat() / state.goals.dailyCalorieIntakeGoal.coerceAtLeast(1)
                val netKnown = state.hasTodayIntakeData && state.hasTodayBurnData
                val net = state.todayIntakeKcal - state.todayBurnedKcal

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(AppShapes.IslandCard)
                        .background(MaterialTheme.colorScheme.surface, AppShapes.IslandCard)
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(18.dp),
                ) {
                    CalorieProgressRing(
                        burnedProgress = burnProgress,
                        intakeProgress = intakeProgress,
                        centerLabel = if (state.hasTodayIntakeData) "${state.todayIntakeKcal}" else "—",
                        centerCaption = strings.kcalUnit,
                        size = 112.dp,
                    )

                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(9.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = strings.netBalance,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Text(
                                text = if (netKnown) "${if (net > 0) "+" else ""}$net ${strings.kcalUnit}" else "—",
                                style = MaterialTheme.typography.titleMedium.tnum().copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                        MacroBar(strings.protein, state.todayProteinGrams, 150, MaterialTheme.colorScheme.primary, state.hasTodayIntakeData)
                        MacroBar(strings.carbs, state.todayCarbsGrams, 240, MaterialTheme.colorScheme.secondary, state.hasTodayIntakeData)
                        MacroBar(strings.fat, state.todayFatGrams, 75, MaterialTheme.colorScheme.onSurface.copy(alpha = 0.65f), state.hasTodayIntakeData)
                    }
                }
            }

            // Compact meal type filter bar
            item(key = "meal_filters", contentType = "filter") {
                CompactFilterBar(
                    items = listOf(
                        null to strings.all,
                        MealType.BREAKFAST to strings.breakfast,
                        MealType.LUNCH to strings.lunch,
                        MealType.DINNER to strings.dinner,
                        MealType.SNACK to strings.snack,
                    ),
                    selected = state.mealTypeFilter,
                    onSelect = onSelectMealType,
                )
            }

            if (state.mealsForDay.isEmpty()) {
                item(key = "empty_meals", contentType = "empty") {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 48.dp),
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
                                imageVector = Icons.Rounded.Restaurant,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.secondary,
                                modifier = Modifier.size(28.dp),
                            )
                        }
                        Text(
                            text = strings.emptyMeals,
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        FeedbackPillButton(
                            onClick = onAddMeal,
                            isPrimary = true,
                            containerColor = MaterialTheme.colorScheme.secondary,
                        ) {
                            Text(strings.addMeal, style = MaterialTheme.typography.labelLarge)
                        }
                    }
                }
            } else {
                items(
                    items = state.mealsForDay,
                    key = { it.id },
                    contentType = { "meal" },
                ) { meal ->
                    MealIslandCard(
                        meal = meal,
                        isCalculating = meal.id in state.calculatingMealIds,
                        onEdit = { onEditMeal(meal) },
                        onRecalculate = { onRecalculateMeal(meal) },
                        onDuplicate = { onDuplicateMeal(meal) },
                        onDelete = { onDeleteMeal(meal) },
                    )
                }
            }
        }

        ExpandableSearchHeader(
            title = strings.fuelTitle,
            statBadge = if (state.hasTodayIntakeData) {
                "${state.todayIntakeKcal}/${state.goals.dailyCalorieIntakeGoal}"
            } else {
                "—/${state.goals.dailyCalorieIntakeGoal}"
            },
            searchQuery = state.mealSearchQuery,
            isSearchExpanded = isSearchExpanded,
            onSearchExpandedChange = { expanded ->
                isSearchExpanded = expanded
                scrollController.setHeaderLockedExpanded(expanded)
            },
            onSearchQueryChange = onSearchQueryChange,
            onAddClick = onAddMeal,
            isInteractive = scrollController.isHeaderInteractive || isSearchExpanded,
            modifier = Modifier
                .align(Alignment.TopCenter)
                .then(scrollController.headerGraphicsModifier()),
        )
    }
}

@Composable
private fun MacroBar(label: String, grams: Int, goal: Int, color: Color, hasData: Boolean) {
    val frac = if (hasData) (grams.toFloat() / goal.coerceAtLeast(1)).coerceIn(0f, 1f) else 0f
    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = if (hasData) "${grams}g" else "—",
                style = MaterialTheme.typography.labelSmall.tnum().copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp)
                .clip(AppShapes.Pill)
                .background(MaterialTheme.colorScheme.surfaceContainer),
        ) {
            if (hasData) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(frac.coerceAtLeast(0.04f))
                        .height(6.dp)
                        .clip(AppShapes.Pill)
                        .background(color),
                )
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun MealIslandCard(
    meal: MealItem,
    isCalculating: Boolean,
    onEdit: () -> Unit,
    onRecalculate: () -> Unit,
    onDuplicate: () -> Unit,
    onDelete: () -> Unit,
) {
    val strings = LocalAppStrings.current
    var showLongPressMenu by remember { mutableStateOf(false) }
    val icon = when (meal.mealType) {
        MealType.BREAKFAST -> Icons.Rounded.BakeryDining
        MealType.LUNCH -> Icons.Rounded.LunchDining
        MealType.DINNER -> Icons.Rounded.DinnerDining
        MealType.SNACK -> Icons.Rounded.Fastfood
    }
    val macroText = when {
        isCalculating -> "助手正在计算营养..."
        meal.proteinGrams != null && meal.carbsGrams != null && meal.fatGrams != null ->
            "P${meal.proteinGrams}g C${meal.carbsGrams}g F${meal.fatGrams}g"
        else -> "暂无法提供数据（长按重算）"
    }

    Box(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(AppShapes.IslandCard)
                .background(MaterialTheme.colorScheme.surface, AppShapes.IslandCard)
                .combinedClickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onEdit,
                    onLongClick = { showLongPressMenu = true },
                )
                .padding(start = 14.dp, end = 4.dp, top = 12.dp, bottom = 12.dp)
                .testTag("meal_card_${meal.id}"),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(AppShapes.IconContainer)
                    .background(MaterialTheme.colorScheme.secondaryContainer),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.secondary,
                    modifier = Modifier.size(20.dp),
                )
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = meal.name,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = strings.mealTypeLabel(meal.mealType),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.secondary,
                    )
                    Text(
                        text = macroText,
                        style = MaterialTheme.typography.labelSmall.tnum(),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            Text(
                text = when {
                    isCalculating -> "..."
                    meal.calories != null -> "${meal.calories}"
                    else -> "—"
                },
                style = MaterialTheme.typography.titleLarge.tnum().copy(fontWeight = FontWeight.Bold),
                color = if (meal.calories != null) {
                    MaterialTheme.colorScheme.onSurface
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
            )

            ItemOverflowMenu(
                contentDescription = strings.edit,
                items = listOf(
                    OverflowMenuItem("助手重新计算", Icons.Rounded.AutoAwesome, onClick = onRecalculate),
                    OverflowMenuItem(strings.edit, Icons.Rounded.Edit, onClick = onEdit),
                    OverflowMenuItem(strings.duplicate, Icons.Rounded.ContentCopy, onClick = onDuplicate),
                    OverflowMenuItem(strings.delete, Icons.Rounded.DeleteOutline, isDanger = true, onClick = onDelete),
                ),
            )
        }

        DropdownMenu(
            expanded = showLongPressMenu,
            onDismissRequest = { showLongPressMenu = false },
            shape = AppShapes.OverflowMenu,
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        ) {
            DropdownMenuItem(
                text = { Text("助手重新计算") },
                leadingIcon = {
                    Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                },
                onClick = {
                    showLongPressMenu = false
                    onRecalculate()
                },
            )
            DropdownMenuItem(
                text = { Text(strings.edit) },
                leadingIcon = { Icon(Icons.Rounded.Edit, contentDescription = null) },
                onClick = {
                    showLongPressMenu = false
                    onEdit()
                },
            )
            DropdownMenuItem(
                text = { Text(strings.duplicate) },
                leadingIcon = { Icon(Icons.Rounded.ContentCopy, contentDescription = null) },
                onClick = {
                    showLongPressMenu = false
                    onDuplicate()
                },
            )
            DropdownMenuItem(
                text = { Text(strings.delete, color = MaterialTheme.colorScheme.error) },
                leadingIcon = {
                    Icon(Icons.Rounded.DeleteOutline, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                },
                onClick = {
                    showLongPressMenu = false
                    onDelete()
                },
            )
        }
    }
}
