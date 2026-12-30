package com.example.assistant

import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.SelectAll
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.AppShapes
import kotlin.math.roundToInt

@Composable
internal fun isReducedMotionEnabled(): Boolean {
    val context = LocalContext.current
    return remember(context) {
        val scale = runCatching {
            Settings.Global.getFloat(
                context.contentResolver,
                Settings.Global.ANIMATOR_DURATION_SCALE,
                1f,
            )
        }.getOrDefault(1f)
        scale == 0f
    }
}

/**
 * Dual-row ultra-slow continuous marquee recommendation strip:
 * - Zero outer frame / border / card box
 * - Proportional speed based on row width (~24 dp/s)
 * - Press-to-pause, tap-to-send
 * - Falls back to static wrapped FlowRow when reduced motion is enabled
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DualRowRecommendationMarquee(
    prompts: List<String>,
    tokens: AssistantThemeTokens,
    onPromptClick: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (prompts.isEmpty()) return
    val reducedMotion = isReducedMotionEnabled()

    val splitIdx = (prompts.size + 1) / 2
    val row1 = prompts.take(splitIdx)
    val row2 = prompts.drop(splitIdx).ifEmpty { row1.reversed() }

    if (reducedMotion) {
        FlowRow(
            modifier = modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            prompts.forEach { text ->
                RecommendationPill(text = text, tokens = tokens, onClick = { onPromptClick(text) })
            }
        }
        return
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
            .drawWithContent {
                drawContent()
                val fade = (24.dp.toPx() / size.width.coerceAtLeast(1f)).coerceIn(0f, 0.2f)
                drawRect(
                    brush = Brush.horizontalGradient(
                        0f to Color.Transparent,
                        fade to Color.Black,
                        (1f - fade) to Color.Black,
                        1f to Color.Transparent,
                    ),
                    blendMode = BlendMode.DstIn,
                )
            },
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        MarqueeTrackRow(items = row1, speedDpPerSec = 22f, initialOffsetFraction = 0f, tokens = tokens, onPromptClick = onPromptClick)
        MarqueeTrackRow(items = row2, speedDpPerSec = 17f, initialOffsetFraction = 0.22f, tokens = tokens, onPromptClick = onPromptClick)
    }
}

@Composable
private fun MarqueeTrackRow(
    items: List<String>,
    speedDpPerSec: Float,
    initialOffsetFraction: Float,
    tokens: AssistantThemeTokens,
    onPromptClick: (String) -> Unit,
) {
    val density = LocalDensity.current
    val speedPxPerSec = with(density) { speedDpPerSec.dp.toPx() }
    var trackWidthPx by remember { mutableIntStateOf(0) }
    var offsetPx by remember { mutableFloatStateOf(0f) }
    var paused by remember { mutableStateOf(false) }

    LaunchedEffect(trackWidthPx, paused) {
        if (trackWidthPx <= 0 || paused) return@LaunchedEffect
        if (offsetPx == 0f && initialOffsetFraction > 0f) {
            offsetPx = trackWidthPx * initialOffsetFraction
        }
        var lastNs = withFrameNanos { it }
        while (!paused) {
            val nowNs = withFrameNanos { it }
            val dtSec = ((nowNs - lastNs).coerceAtMost(64_000_000L)) / 1_000_000_000f
            lastNs = nowNs
            offsetPx += speedPxPerSec * dtSec
            if (offsetPx >= trackWidthPx) offsetPx -= trackWidthPx
        }
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .pointerInput(Unit) {
                detectTapGestures(
                    onPress = {
                        paused = true
                        tryAwaitRelease()
                        paused = false
                    },
                )
            },
    ) {
        Row(
            modifier = Modifier
                .offset { IntOffset(-offsetPx.roundToInt(), 0) }
                .horizontalScroll(rememberScrollState(), enabled = false),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                modifier = Modifier.onSizeChanged { trackWidthPx = it.width },
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                items.forEach { text ->
                    RecommendationPill(text = text, tokens = tokens, onClick = { onPromptClick(text) })
                }
                Spacer(Modifier.size(10.dp))
            }
            // Seamless duplicate track for continuous right-to-left loop
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                items.forEach { text ->
                    RecommendationPill(text = text, tokens = tokens, onClick = { onPromptClick(text) })
                }
                Spacer(Modifier.size(10.dp))
            }
        }
    }
}

@Composable
private fun RecommendationPill(
    text: String,
    tokens: AssistantThemeTokens,
    onClick: () -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    Box(
        modifier = Modifier
            .defaultMinSize(minHeight = 48.dp)
            .clickable(
                interactionSource = interaction,
                indication = null,
                onClick = onClick,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .clip(AppShapes.Pill)
                .background(tokens.surfaceColor.copy(alpha = 0.88f), AppShapes.Pill)
                .padding(horizontal = 14.dp, vertical = 9.dp),
        ) {
            Text(
                text = text,
                style = MaterialTheme.typography.bodyMedium.copy(
                    fontWeight = tokens.bodyWeight,
                    fontSize = 13.sp,
                ),
                color = tokens.inkColor.copy(alpha = 0.86f),
                maxLines = 1,
                softWrap = false,
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun AssistantMessageBubble(
    message: AssistantMessage,
    tokens: AssistantThemeTokens,
    onUndo: (String) -> Unit,
    onRetry: (String) -> Unit,
    onCopyFeedback: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val isUser = message.role == MessageRole.USER
    val clipboard = LocalClipboardManager.current
    val context = LocalContext.current
    var showMenu by remember { mutableStateOf(false) }
    var selectMode by remember(message.id) { mutableStateOf(false) }
    var showDiagnostic by remember(message.id) { mutableStateOf(false) }

    val bubbleBg = when {
        message.isError -> tokens.dangerColor.copy(alpha = 0.12f)
        isUser -> tokens.userBubbleColor
        else -> tokens.assistantBubbleColor
    }
    val textColor = when {
        message.isError -> tokens.dangerColor
        isUser -> Color.White
        else -> tokens.inkColor
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        horizontalAlignment = if (isUser) Alignment.End else Alignment.Start,
    ) {
        Box {
            Box(
                modifier = Modifier
                    .widthIn(max = 310.dp)
                    .clip(
                        RoundedCornerShape(
                            topStart = 18.dp,
                            topEnd = 18.dp,
                            bottomStart = if (isUser) 18.dp else 6.dp,
                            bottomEnd = if (isUser) 6.dp else 18.dp,
                        )
                    )
                    .background(bubbleBg)
                    .combinedClickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = { if (selectMode) selectMode = false },
                        onLongClick = { showMenu = true },
                    )
                    .padding(horizontal = 14.dp, vertical = 10.dp),
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (message.isError) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.ErrorOutline,
                                contentDescription = null,
                                tint = tokens.dangerColor,
                                modifier = Modifier.size(16.dp),
                            )
                            Text(
                                text = "暂时无法完成",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Medium),
                                color = tokens.dangerColor,
                            )
                        }
                    }

                    val bodyStyle = TextStyle(
                        fontFamily = MaterialTheme.typography.bodyMedium.fontFamily,
                        fontSize = 14.5.sp,
                        lineHeight = 21.sp,
                        fontWeight = tokens.bodyWeight,
                        color = textColor,
                    )

                    if (selectMode) {
                        SelectionContainer {
                            Text(text = message.text.ifBlank { if (message.isStreaming) "正在思考..." else "" }, style = bodyStyle)
                        }
                    } else {
                        Text(
                            text = message.text.ifBlank { if (message.isStreaming) "正在思考..." else "" },
                            style = bodyStyle,
                        )
                    }

                    if (message.isStreaming && message.text.isNotEmpty()) {
                        StreamingDots(color = tokens.primaryColor)
                    }

                    // Collapsible diagnostic detail (collapsed by default)
                    if (!message.diagnosticDetail.isNullOrBlank()) {
                        Row(
                            modifier = Modifier
                                .defaultMinSize(minHeight = 32.dp)
                                .clickable(
                                    interactionSource = remember { MutableInteractionSource() },
                                    indication = null,
                                    onClick = { showDiagnostic = !showDiagnostic },
                                ),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Text(
                                text = "诊断详情",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Normal),
                                color = tokens.mutedInkColor,
                            )
                            Icon(
                                imageVector = if (showDiagnostic) Icons.Rounded.KeyboardArrowUp else Icons.Rounded.KeyboardArrowDown,
                                contentDescription = null,
                                tint = tokens.mutedInkColor,
                                modifier = Modifier.size(14.dp),
                            )
                        }
                        if (showDiagnostic) {
                            Text(
                                text = message.diagnosticDetail,
                                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Normal, fontSize = 11.5.sp),
                                color = tokens.mutedInkColor,
                            )
                        }
                    }
                }
            }

            DropdownMenu(
                expanded = showMenu,
                onDismissRequest = { showMenu = false },
                shape = AppShapes.OverflowMenu,
                containerColor = tokens.surfaceColor,
                tonalElevation = 0.dp,
                shadowElevation = 0.dp,
            ) {
                MenuActionRow(icon = Icons.Rounded.ContentCopy, label = "复制", color = tokens.inkColor) {
                    clipboard.setText(AnnotatedString(message.text))
                    onCopyFeedback("已复制文本")
                    showMenu = false
                }
                MenuActionRow(icon = Icons.Rounded.SelectAll, label = "选择文本", color = tokens.inkColor) {
                    selectMode = true
                    showMenu = false
                }
                if (message.isError && !message.retryPrompt.isNullOrBlank()) {
                    MenuActionRow(icon = Icons.Rounded.Refresh, label = "重试", color = tokens.primaryColor) {
                        onRetry(message.retryPrompt)
                        showMenu = false
                    }
                }
            }
        }

        // Source citation pills (from WEB search results retained in second-pass summary)
        if (message.citations.isNotEmpty()) {
            Row(
                modifier = Modifier
                    .padding(top = 6.dp)
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                message.citations.forEach { citation ->
                    Row(
                        modifier = Modifier
                            .defaultMinSize(minHeight = 36.dp)
                            .clip(AppShapes.Pill)
                            .background(tokens.surfaceColor, AppShapes.Pill)
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                                onClick = {
                                    runCatching {
                                        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(citation.url))
                                        context.startActivity(intent)
                                    }
                                },
                            )
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Link,
                            contentDescription = null,
                            tint = tokens.primaryColor,
                            modifier = Modifier.size(13.dp),
                        )
                        Text(
                            text = citation.title.take(22),
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Normal),
                            color = tokens.inkColor,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }

        // One-tap rollback button for reversible writes
        if (!message.undoActionId.isNullOrBlank() && !message.undoLabel.isNullOrBlank()) {
            Row(
                modifier = Modifier
                    .padding(top = 4.dp)
                    .defaultMinSize(minHeight = 40.dp)
                    .clip(AppShapes.Pill)
                    .background(tokens.surfaceColor, AppShapes.Pill)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = { onUndo(message.undoActionId) },
                    )
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.Undo,
                    contentDescription = null,
                    tint = tokens.primaryColor,
                    modifier = Modifier.size(14.dp),
                )
                Text(
                    text = message.undoLabel,
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                    color = tokens.primaryColor,
                )
            }
        }
    }
}

@Composable
private fun MenuActionRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    color: Color,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(46.dp)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick,
            )
            .padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Icon(icon, contentDescription = null, tint = color, modifier = Modifier.size(18.dp))
        Text(label, style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Normal), color = color)
    }
}

@Composable
private fun StreamingDots(color: Color) {
    val transition = rememberInfiniteTransition(label = "streamDots")
    val alpha by transition.animateFloat(
        initialValue = 0.25f,
        targetValue = 0.95f,
        animationSpec = infiniteRepeatable(tween(650, easing = LinearEasing), RepeatMode.Reverse),
        label = "dotAlpha",
    )
    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        repeat(3) { idx ->
            Box(
                modifier = Modifier
                    .size(5.dp)
                    .graphicsLayer { this.alpha = if (idx == 1) 1f - alpha * 0.5f else alpha }
                    .clip(AppShapes.Pill)
                    .background(color),
            )
        }
    }
}

/**
 * Confirmation card for IN_APP write ops and EXTERNAL_LAUNCH requests.
 */
@Composable
fun ConfirmationActionCard(
    pending: PendingConfirmation,
    tokens: AssistantThemeTokens,
    onConfirm: () -> Unit,
    onCancel: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(AppShapes.IslandCard)
            .background(tokens.surfaceColor, AppShapes.IslandCard)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(
                imageVector = if (pending.externalLaunch != null) Icons.Rounded.OpenInNew else Icons.Rounded.AutoAwesome,
                contentDescription = null,
                tint = tokens.primaryColor,
                modifier = Modifier.size(18.dp),
            )
            Text(
                text = pending.title,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold, fontSize = 15.sp),
                color = tokens.inkColor,
            )
        }
        Text(
            text = pending.summary,
            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = tokens.bodyWeight),
            color = tokens.mutedInkColor,
        )
        if (pending.externalLaunch != null) {
            Text(
                text = "目标应用：${pending.externalLaunch.targetAppLabel} · ${pending.externalLaunch.targetUri}",
                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Normal),
                color = tokens.mutedInkColor,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.End),
        ) {
            Box(
                modifier = Modifier
                    .defaultMinSize(minWidth = 68.dp, minHeight = 48.dp)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = onCancel,
                    )
                    .padding(horizontal = 14.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = "取消",
                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Normal),
                    color = tokens.mutedInkColor,
                )
            }
            Box(
                modifier = Modifier
                    .defaultMinSize(minWidth = 84.dp, minHeight = 48.dp)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = onConfirm,
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    modifier = Modifier
                        .clip(AppShapes.Pill)
                        .background(tokens.primaryColor, AppShapes.Pill)
                        .padding(horizontal = 18.dp, vertical = 9.dp),
                ) {
                    Text(
                        text = if (pending.externalLaunch != null) "打开" else "确认执行",
                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                        color = Color.White,
                    )
                }
            }
        }
    }
}

/**
 * Dynamic fuzzy capability suggestion bar: strictly unmounted when matches is empty.
 */
@Composable
fun CapabilitySuggestionBar(
    matches: List<AssistantCapability>,
    tokens: AssistantThemeTokens,
    onSelect: (AssistantCapability) -> Unit,
    modifier: Modifier = Modifier,
) {
    AnimatedVisibility(
        visible = matches.isNotEmpty(),
        enter = expandVertically(tween(120), expandFrom = Alignment.Top) + fadeIn(tween(100)),
        exit = shrinkVertically(tween(100), shrinkTowards = Alignment.Top) + fadeOut(tween(80)),
        modifier = modifier,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 160.dp)
                .clip(AppShapes.IslandCard)
                .background(tokens.surfaceColor, AppShapes.IslandCard)
                .verticalScroll(rememberScrollState())
                .padding(vertical = 4.dp),
        ) {
            matches.take(5).forEach { cap ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 48.dp)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = { onSelect(cap) },
                        )
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = cap.name,
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Normal, fontSize = 14.sp),
                            color = tokens.inkColor,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = cap.hint,
                            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Normal, fontSize = 11.5.sp),
                            color = tokens.mutedInkColor,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Text(
                        text = when (cap.scope) {
                            AssistantToolScope.WEB -> "联网"
                            AssistantToolScope.EXTERNAL_LAUNCH -> "外部"
                            else -> "应用内"
                        },
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Normal),
                        color = tokens.primaryColor,
                        modifier = Modifier.padding(start = 8.dp),
                    )
                }
            }
        }
    }
}

/**
 * Borderless floating input capsule with embedded Send/Stop icon.
 * Zero outer border, zero bottom bar divider. Uses light Normal (400) weight.
 */
@Composable
fun FloatingAssistantInputBar(
    input: String,
    placeholder: String,
    isStreaming: Boolean,
    tokens: AssistantThemeTokens,
    onInputChange: (String) -> Unit,
    onSend: () -> Unit,
    onStop: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(AppShapes.Pill)
            .background(tokens.surfaceColor, AppShapes.Pill)
            .padding(start = 18.dp, end = 6.dp, top = 4.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .weight(1f)
                .defaultMinSize(minHeight = 40.dp),
            contentAlignment = Alignment.CenterStart,
        ) {
            if (input.isEmpty()) {
                Text(
                    text = placeholder,
                    style = MaterialTheme.typography.bodyMedium.copy(
                        fontWeight = tokens.bodyWeight,
                        fontSize = 14.5.sp,
                    ),
                    color = tokens.mutedInkColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            BasicTextField(
                value = input,
                onValueChange = onInputChange,
                maxLines = 4,
                textStyle = MaterialTheme.typography.bodyMedium.copy(
                    color = tokens.inkColor,
                    fontWeight = tokens.bodyWeight,
                    fontSize = 14.5.sp,
                ),
                cursorBrush = SolidColor(tokens.primaryColor),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                keyboardActions = KeyboardActions(onSend = {
                    if (!isStreaming && input.isNotBlank()) onSend()
                }),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("assistant_input"),
            )
        }

        val canSend = input.isNotBlank()
        Box(
            modifier = Modifier
                .size(48.dp)
                .testTag(if (isStreaming) "assistant_stop_button" else "assistant_send_button")
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    enabled = isStreaming || canSend,
                    onClick = { if (isStreaming) onStop() else onSend() },
                ),
            contentAlignment = Alignment.Center,
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(AppShapes.Pill)
                    .background(
                        when {
                            isStreaming -> tokens.dangerColor
                            canSend -> tokens.primaryColor
                            else -> tokens.mutedInkColor.copy(alpha = 0.22f)
                        },
                        AppShapes.Pill,
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = if (isStreaming) Icons.Rounded.Stop else Icons.Rounded.ArrowUpward,
                    contentDescription = if (isStreaming) "停止" else "发送",
                    tint = Color.White,
                    modifier = Modifier.size(19.dp),
                )
            }
        }
    }
}
