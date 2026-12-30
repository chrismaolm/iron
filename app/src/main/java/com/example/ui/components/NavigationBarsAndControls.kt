package com.example.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.DropdownMenu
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
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.i18n.LocalAppStrings
import com.example.ui.theme.AppShapes
import com.example.ui.theme.tnum

/**
 * Main list header with visual anchor title + optional KPI stat + naked icon actions.
 * Expands in-place into a borderless rounded capsule search bar with strictly two-stage Back:
 * 1st back hides the IME while keeping search bar & results open;
 * 2nd back triggers BackHandler to exit search mode and clear query.
 */
@Composable
fun ExpandableSearchHeader(
    title: String,
    statBadge: String?,
    searchQuery: String,
    isSearchExpanded: Boolean,
    onSearchExpandedChange: (Boolean) -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onAddClick: (() -> Unit)? = null,
    onHistoryClick: (() -> Unit)? = null,
    searchEnabled: Boolean = true,
    isInteractive: Boolean = true,
    modifier: Modifier = Modifier,
) {
    val strings = LocalAppStrings.current
    val focusManager = LocalFocusManager.current
    val focusRequester = remember { FocusRequester() }

    fun exitSearch() {
        focusManager.clearFocus()
        onSearchQueryChange("")
        onSearchExpandedChange(false)
    }

    LaunchedEffect(isSearchExpanded) {
        if (isSearchExpanded) {
            focusRequester.requestFocus()
        }
    }

    BackHandler(enabled = isSearchExpanded) {
        exitSearch()
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(horizontal = 16.dp, vertical = 6.dp),
    ) {
        AnimatedContent(
            targetState = isSearchExpanded,
            transitionSpec = { fadeIn(tween(180)) togetherWith fadeOut(tween(160)) },
            label = "expandableHeader",
        ) { expanded ->
            if (!expanded) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Text(
                            text = title,
                            style = MaterialTheme.typography.headlineLarge,
                            color = MaterialTheme.colorScheme.onBackground,
                            maxLines = 1,
                        )
                        if (!statBadge.isNullOrBlank()) {
                            Box(
                                modifier = Modifier
                                    .clip(AppShapes.Pill)
                                    .background(MaterialTheme.colorScheme.primaryContainer, AppShapes.Pill)
                                    .padding(horizontal = 10.dp, vertical = 4.dp),
                            ) {
                                Text(
                                    text = statBadge,
                                    style = MaterialTheme.typography.labelSmall.tnum(),
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    maxLines = 1,
                                )
                            }
                        }
                    }

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (searchEnabled) {
                            FeedbackIconButton(
                                onClick = { onSearchExpandedChange(true) },
                                contentDescription = strings.searchPlaceholder,
                                enabled = isInteractive,
                                modifier = Modifier.testTag("header_search_button"),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Search,
                                    contentDescription = null,
                                    modifier = Modifier.size(23.dp),
                                )
                            }
                        }
                        if (onHistoryClick != null) {
                            FeedbackIconButton(
                                onClick = onHistoryClick,
                                contentDescription = "历史记录",
                                enabled = isInteractive,
                                modifier = Modifier.testTag("header_history_button"),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.History,
                                    contentDescription = null,
                                    modifier = Modifier.size(23.dp),
                                )
                            }
                        }
                        if (onAddClick != null) {
                            FeedbackIconButton(
                                onClick = onAddClick,
                                contentDescription = strings.addWorkout,
                                enabled = isInteractive,
                                modifier = Modifier.testTag("header_add_button"),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Add,
                                    contentDescription = null,
                                    modifier = Modifier.size(25.dp),
                                )
                            }
                        }
                    }
                }
            } else {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .clip(AppShapes.Pill)
                        .background(MaterialTheme.colorScheme.surface, AppShapes.Pill)
                        .padding(horizontal = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    FeedbackIconButton(
                        onClick = { exitSearch() },
                        contentDescription = strings.cancel,
                        visualSize = 36.dp,
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = null,
                            modifier = Modifier.size(20.dp),
                        )
                    }

                    Box(modifier = Modifier.weight(1f)) {
                        if (searchQuery.isEmpty()) {
                            Text(
                                text = strings.searchPlaceholder,
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        BasicTextField(
                            value = searchQuery,
                            onValueChange = onSearchQueryChange,
                            singleLine = true,
                            textStyle = MaterialTheme.typography.bodyLarge.copy(
                                color = MaterialTheme.colorScheme.onSurface,
                            ),
                            cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                            keyboardActions = KeyboardActions(onSearch = { focusManager.clearFocus() }),
                            modifier = Modifier
                                .fillMaxWidth()
                                .focusRequester(focusRequester)
                                .testTag("search_input"),
                        )
                    }

                    if (searchQuery.isNotEmpty()) {
                        FeedbackIconButton(
                            onClick = { onSearchQueryChange("") },
                            contentDescription = strings.cancel,
                            visualSize = 36.dp,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * Pure-text horizontal category filter bar adhering to Dev Standard 8.5:
 * - Zero background pill/box on both selected and unselected items
 * - Selected item scales to 1.3x via graphicsLayer with ExtraBold (800) weight & primary color
 * - Left/right soft alpha fade edge mask via Offscreen DstIn
 * - Transparent >= 48dp hit target, indication = null
 */
@Composable
fun <T> CompactFilterBar(
    items: List<Pair<T, String>>,
    selected: T,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
) {
    val scrollState = rememberScrollState()
    Row(
        modifier = modifier
            .fillMaxWidth()
            .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
            .drawWithContent {
                drawContent()
                val fadePx = 20.dp.toPx()
                val leftAlpha = if (scrollState.canScrollBackward) 0f else 1f
                val rightAlpha = if (scrollState.canScrollForward) 0f else 1f
                drawRect(
                    brush = Brush.horizontalGradient(
                        0f to Color.Black.copy(alpha = leftAlpha),
                        (fadePx / size.width.coerceAtLeast(1f)).coerceIn(0f, 0.25f) to Color.Black,
                        (1f - (fadePx / size.width.coerceAtLeast(1f)).coerceIn(0f, 0.25f)) to Color.Black,
                        1f to Color.Black.copy(alpha = rightAlpha),
                    ),
                    blendMode = BlendMode.DstIn,
                )
            }
            .horizontalScroll(scrollState)
            .padding(horizontal = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(18.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        items.forEach { (item, label) ->
            val isSelected = item == selected
            val scale by animateFloatAsState(
                targetValue = if (isSelected) 1.3f else 1.0f,
                animationSpec = tween(durationMillis = 180),
                label = "filterScale",
            )
            val fg by animateColorAsState(
                targetValue = if (isSelected) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
                animationSpec = tween(180),
                label = "filterFg",
            )
            val interaction = remember { MutableInteractionSource() }

            Box(
                modifier = Modifier
                    .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                    .clickable(
                        interactionSource = interaction,
                        indication = null,
                        role = Role.Tab,
                        onClick = { onSelect(item) },
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontSize = 13.sp,
                        fontWeight = if (isSelected) FontWeight.ExtraBold else FontWeight.Normal,
                    ),
                    color = fg,
                    maxLines = 1,
                    softWrap = false,
                    modifier = Modifier.graphicsLayer {
                        scaleX = scale
                        scaleY = scale
                    },
                )
            }
        }
    }
}

/**
 * Compact sort/range switch tabs (24..28dp visual height, 7dp micro-block radius,
 * selected Bold + 1.5sp larger, indication = null).
 */
@Composable
fun <T> CompactSortTabs(
    items: List<Pair<T, String>>,
    selected: T,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        items.forEach { (item, label) ->
            val isSelected = item == selected
            val bg by animateColorAsState(
                targetValue = if (isSelected) {
                    MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
                } else {
                    Color.Transparent
                },
                animationSpec = tween(160),
                label = "sortBg",
            )
            val fg by animateColorAsState(
                targetValue = if (isSelected) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
                animationSpec = tween(160),
                label = "sortFg",
            )

            Box(
                modifier = Modifier
                    .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        role = Role.Tab,
                        onClick = { onSelect(item) },
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    modifier = Modifier
                        .height(28.dp)
                        .clip(AppShapes.SortTab)
                        .background(bg, AppShapes.SortTab)
                        .padding(horizontal = 10.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelSmall.tnum().copy(
                            fontSize = if (isSelected) 12.5.sp else 11.sp,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                        ),
                        color = fg,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

/**
 * Same-source frosted glass badge for hero/image cards (zero outline, zero shadow).
 */
@Composable
fun CardAdaptiveBadge(
    text: String,
    modifier: Modifier = Modifier,
    leadingIcon: ImageVector? = null,
    tintColor: Color = Color.White,
    scrimBase: Color = Color.Black,
    onClick: (() -> Unit)? = null,
) {
    val bgColor = scrimBase.copy(alpha = 0.42f)
    val content = @Composable {
        Row(
            modifier = Modifier
                .clip(AppShapes.Pill)
                .background(bgColor, AppShapes.Pill)
                .padding(horizontal = 11.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            if (leadingIcon != null) {
                Icon(
                    imageVector = leadingIcon,
                    contentDescription = null,
                    tint = tintColor,
                    modifier = Modifier.size(13.dp),
                )
            }
            Text(
                text = text,
                style = MaterialTheme.typography.labelSmall.tnum().copy(fontSize = 11.sp),
                color = tintColor,
                maxLines = 1,
                softWrap = false,
            )
        }
    }

    if (onClick != null) {
        Box(
            modifier = modifier
                .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                .bouncyClickable(pressedScale = 0.94f, shape = AppShapes.Pill, onClick = onClick),
            contentAlignment = Alignment.Center,
        ) {
            content()
        }
    } else {
        Box(modifier = modifier) { content() }
    }
}

data class OverflowMenuItem(
    val label: String,
    val icon: ImageVector,
    val isDanger: Boolean = false,
    val onClick: () -> Unit,
)

/**
 * 3-dot overflow dropdown menu adhering to Design Standard 8.3:
 * 18dp rounded floating surface, 10dp item feedback, danger action pinned bottom with extra top spacing (zero divider).
 */
@Composable
fun ItemOverflowMenu(
    items: List<OverflowMenuItem>,
    contentDescription: String,
    modifier: Modifier = Modifier,
) {
    var expanded by remember { mutableStateOf(false) }

    Box(modifier = modifier) {
        FeedbackIconButton(
            onClick = { expanded = true },
            contentDescription = contentDescription,
            visualSize = 36.dp,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
        ) {
            Icon(
                imageVector = Icons.Rounded.MoreVert,
                contentDescription = null,
                modifier = Modifier.size(20.dp),
            )
        }

        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
            shape = AppShapes.OverflowMenu,
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
            tonalElevation = 0.dp,
            shadowElevation = 0.dp,
            modifier = Modifier.widthIn(min = 160.dp, max = 216.dp),
        ) {
            val regularItems = items.filter { !it.isDanger }
            val dangerItems = items.filter { it.isDanger }

            Column(modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)) {
                regularItems.forEach { entry ->
                    OverflowRow(entry = entry, onClose = { expanded = false })
                }
                if (dangerItems.isNotEmpty()) {
                    if (regularItems.isNotEmpty()) Spacer(Modifier.height(6.dp))
                    dangerItems.forEach { entry ->
                        OverflowRow(entry = entry, onClose = { expanded = false })
                    }
                }
            }
        }
    }
}

@Composable
private fun OverflowRow(entry: OverflowMenuItem, onClose: () -> Unit) {
    val fg = if (entry.isDanger) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val alpha by animateFloatAsState(if (pressed) 0.72f else 1f, tween(110), label = "overflowAlpha")
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(48.dp)
            .graphicsLayer { this.alpha = alpha }
            .clip(AppShapes.MenuItem)
            .clickable(
                interactionSource = interaction,
                indication = null,
                onClick = {
                    onClose()
                    entry.onClick()
                },
            )
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Icon(
            imageVector = entry.icon,
            contentDescription = null,
            tint = fg,
            modifier = Modifier.size(20.dp),
        )
        Text(
            text = entry.label,
            style = MaterialTheme.typography.titleMedium.copy(fontSize = 14.sp),
            color = fg,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/**
 * Floating island settings group container (zero dividers, zero borders).
 */
@Composable
fun SettingsGroupCard(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(AppShapes.IslandCard)
            .background(MaterialTheme.colorScheme.surface, AppShapes.IslandCard)
            .padding(vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp),
        content = content,
    )
}

/**
 * Android-system-style settings row with dedicated low-saturation domain-tinted icon and zero ripple.
 */
@Composable
fun SettingsRow(
    icon: ImageVector,
    iconBg: Color,
    iconFg: Color,
    title: String,
    value: String? = null,
    showChevron: Boolean = true,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val rowAlpha by animateFloatAsState(if (pressed) 0.78f else 1f, tween(110), label = "settingsRowAlpha")

    Row(
        modifier = modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 56.dp)
            .graphicsLayer { alpha = rowAlpha }
            .clickable(
                interactionSource = interaction,
                indication = null,
                onClick = onClick,
            )
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(AppShapes.IconContainer)
                .background(iconBg, AppShapes.IconContainer),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = iconFg,
                modifier = Modifier.size(20.dp),
            )
        }

        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )

        if (!value.isNullOrBlank()) {
            Text(
                text = value,
                style = MaterialTheme.typography.bodyMedium.tnum(),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                softWrap = false,
            )
        }

        if (showChevron) {
            Icon(
                imageVector = Icons.Rounded.ChevronRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f),
                modifier = Modifier.size(20.dp),
            )
        }
    }
}
