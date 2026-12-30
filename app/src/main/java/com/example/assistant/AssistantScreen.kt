package com.example.assistant

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.components.jellyOverscroll
import com.example.ui.theme.AppShapes

/**
 * Reusable in-app AI Assistant screen driven purely by injected AssistantAppMeta & AssistantThemeTokens.
 * - Empty state: NO top-left redundant title or dot; centered icon + assistant name + 1-line subtitle + dual-row slow marquee
 * - Active chat state: compact sticky centered header (icon + name + clear history with confirm dialog)
 * - Strictly NO settings button inside chat screen (settings live in Profile/Settings)
 * - Borderless floating input bar docks flush to the IME top edge with zero gap; suggestion bar renders directly below it
 */
@Composable
fun AssistantScreen(
    appMeta: AssistantAppMeta,
    capabilities: List<AssistantCapability>,
    messages: List<AssistantMessage>,
    inputText: String,
    isStreaming: Boolean,
    pendingConfirmation: PendingConfirmation?,
    providerStatusBadge: String,
    isKeyMissing: Boolean,
    tokens: AssistantThemeTokens,
    scrollToTopTrigger: Int,
    onInputChange: (String) -> Unit,
    onSend: (String) -> Unit,
    onStop: () -> Unit,
    onConfirmAction: () -> Unit,
    onCancelAction: () -> Unit,
    onUndo: (String) -> Unit,
    onClearHistory: () -> Unit,
    onCopyFeedback: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val focusManager = LocalFocusManager.current
    val listState = rememberLazyListState()
    var showClearConfirm by remember { mutableStateOf(false) }

    val matchedCapabilities = remember(inputText, capabilities) {
        FuzzyCapabilityMatcher.match(inputText, capabilities, limit = 5)
    }

    val density = LocalDensity.current
    val navBarInsets = WindowInsets.navigationBars
    val imeInsets = WindowInsets.ime
    val isImeOpen by remember(navBarInsets, imeInsets, density) {
        derivedStateOf { imeInsets.getBottom(density) > navBarInsets.getBottom(density) }
    }

    LaunchedEffect(scrollToTopTrigger) {
        if (scrollToTopTrigger > 0 && messages.isNotEmpty()) {
            listState.animateScrollToItem(0)
        }
    }

    LaunchedEffect(messages.size, messages.lastOrNull()?.text?.length, isImeOpen) {
        if (messages.isNotEmpty()) {
            listState.scrollToItem(messages.lastIndex)
        }
    }

    val isEmptyState = messages.isEmpty() && pendingConfirmation == null

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(tokens.canvasColor)
            .pointerInput(Unit) {
                detectTapGestures(onTap = { focusManager.clearFocus() })
            }
            .statusBarsPadding(),
    ) {
        // Active chat header only (empty state omits top-left title/dot completely)
        if (!isEmptyState) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .padding(horizontal = 12.dp),
            ) {
                Row(
                    modifier = Modifier.align(Alignment.Center),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(7.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(26.dp)
                            .clip(AppShapes.IconContainer)
                            .background(tokens.primaryColor.copy(alpha = 0.14f)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AutoAwesome,
                            contentDescription = null,
                            tint = tokens.primaryColor,
                            modifier = Modifier.size(15.dp),
                        )
                    }
                    Text(
                        text = appMeta.assistantName,
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontWeight = tokens.assistantNameWeight,
                            fontSize = 15.5.sp,
                        ),
                        color = tokens.inkColor,
                        maxLines = 1,
                    )
                }

                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .align(Alignment.CenterEnd)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = { showClearConfirm = true },
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.DeleteOutline,
                        contentDescription = "清空对话",
                        tint = tokens.mutedInkColor,
                        modifier = Modifier.size(21.dp),
                    )
                }
            }
        }

        // Main conversation or empty state body
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
        ) {
            if (isEmptyState) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(top = 36.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    Box(
                        modifier = Modifier
                            .size(56.dp)
                            .clip(AppShapes.IslandCard)
                            .background(tokens.primaryColor.copy(alpha = 0.12f)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AutoAwesome,
                            contentDescription = appMeta.assistantName,
                            tint = tokens.primaryColor,
                            modifier = Modifier.size(28.dp),
                        )
                    }
                    Spacer(Modifier.height(14.dp))
                    Text(
                        text = appMeta.assistantName,
                        style = MaterialTheme.typography.titleLarge.copy(
                            fontWeight = tokens.assistantNameWeight,
                            fontSize = 20.sp,
                        ),
                        color = tokens.inkColor,
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = appMeta.subtitle,
                        style = MaterialTheme.typography.bodyMedium.copy(
                            fontWeight = tokens.bodyWeight,
                            fontSize = 13.5.sp,
                        ),
                        color = tokens.mutedInkColor,
                        textAlign = TextAlign.Center,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 32.dp),
                    )
                    Spacer(Modifier.height(12.dp))
                    Row(
                        modifier = Modifier
                            .clip(AppShapes.Pill)
                            .background(
                                if (isKeyMissing) tokens.dangerColor.copy(alpha = 0.1f)
                                else tokens.surfaceColor,
                                AppShapes.Pill,
                            )
                            .padding(horizontal = 12.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Info,
                            contentDescription = null,
                            tint = if (isKeyMissing) tokens.dangerColor else tokens.primaryColor,
                            modifier = Modifier.size(13.dp),
                        )
                        Text(
                            text = providerStatusBadge,
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Normal),
                            color = if (isKeyMissing) tokens.dangerColor else tokens.mutedInkColor,
                            maxLines = 1,
                        )
                    }

                    Spacer(Modifier.height(28.dp))
                    DualRowRecommendationMarquee(
                        prompts = appMeta.starterPrompts,
                        tokens = tokens,
                        onPromptClick = { onSend(it) },
                    )
                }
            } else {
                LazyColumn(
                    state = listState,
                    modifier = Modifier
                        .fillMaxSize()
                        .jellyOverscroll(),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    items(messages, key = { it.id }) { message ->
                        AssistantMessageBubble(
                            message = message,
                            tokens = tokens,
                            onUndo = onUndo,
                            onRetry = onSend,
                            onCopyFeedback = onCopyFeedback,
                        )
                    }
                    if (pendingConfirmation != null) {
                        item(key = "pending_confirm_${pendingConfirmation.id}") {
                            ConfirmationActionCard(
                                pending = pendingConfirmation,
                                tokens = tokens,
                                onConfirm = onConfirmAction,
                                onCancel = onCancelAction,
                            )
                        }
                    }
                }
            }
        }

        // Frame-synced docked composer + fuzzy capability suggestion bar BELOW the input bar.
        // When IME is closed: rests 84.dp above system nav bar (clearing the floating capsule nav bar).
        // When IME opens: locks pixel-for-pixel to WindowInsets.ime with zero floating gap.
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .imeDockedBottomInset(
                    navBarInsets = navBarInsets,
                    imeInsets = imeInsets,
                    closedExtraBottom = 84.dp,
                )
                .background(if (isImeOpen) tokens.canvasColor else Color.Transparent)
                .padding(
                    start = 14.dp,
                    end = 14.dp,
                    top = if (isImeOpen) 4.dp else 4.dp,
                    bottom = if (isImeOpen) 2.dp else 0.dp,
                ),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            FloatingAssistantInputBar(
                input = inputText,
                placeholder = "问训练、记饮食、查体脂或联网搜索...",
                isStreaming = isStreaming,
                tokens = tokens,
                onInputChange = onInputChange,
                onSend = {
                    focusManager.clearFocus()
                    onSend(inputText)
                },
                onStop = onStop,
            )
            CapabilitySuggestionBar(
                matches = matchedCapabilities,
                tokens = tokens,
                onSelect = { cap ->
                    onInputChange(cap.paramExample.ifBlank { cap.name })
                },
            )
        }
    }

    if (showClearConfirm) {
        AlertDialog(
            onDismissRequest = { showClearConfirm = false },
            containerColor = tokens.surfaceColor,
            title = {
                Text(
                    text = "清空全部对话？",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = tokens.inkColor,
                )
            },
            text = {
                Text(
                    text = "清空后将移除当前会话记录、流式状态与撤回记录，并回到初始推荐页。",
                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = tokens.bodyWeight),
                    color = tokens.mutedInkColor,
                )
            },
            confirmButton = {
                Text(
                    text = "清空",
                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = tokens.dangerColor,
                    modifier = Modifier
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = {
                                showClearConfirm = false
                                onClearHistory()
                            },
                        )
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                )
            },
            dismissButton = {
                Text(
                    text = "取消",
                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Normal),
                    color = tokens.mutedInkColor,
                    modifier = Modifier
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = { showClearConfirm = false },
                        )
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                )
            },
        )
    }
}

/**
 * Single-frame keyboard docking modifier.
 * Reads WindowInsets in the layout phase (zero recomposition lag) and chooses
 * max(imeBottom, navBarBottom + closedExtraBottom) so there is zero double-padding
 * and zero floating gap above the keyboard top edge.
 */
private fun Modifier.imeDockedBottomInset(
    navBarInsets: WindowInsets,
    imeInsets: WindowInsets,
    closedExtraBottom: Dp,
): Modifier = this.layout { measurable, constraints ->
    val navBottomPx = navBarInsets.getBottom(this)
    val imeBottomPx = imeInsets.getBottom(this)
    val closedBottomPx = navBottomPx + closedExtraBottom.roundToPx()
    val effectiveBottomPx = maxOf(imeBottomPx, closedBottomPx)
    val availableForContent = (constraints.maxHeight - effectiveBottomPx).coerceAtLeast(0)
    val placeable = measurable.measure(
        constraints.copy(minHeight = 0, maxHeight = availableForContent)
    )
    layout(placeable.width, placeable.height + effectiveBottomPx) {
        placeable.placeRelative(0, 0)
    }
}
