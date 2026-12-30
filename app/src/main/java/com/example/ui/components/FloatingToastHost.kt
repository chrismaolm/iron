package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.layout
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.ui.theme.AppShapes
import com.example.ui.theme.IronSuccessDark
import com.example.ui.theme.IronSuccessLight
import com.example.ui.theme.LocalIsDarkTheme
import kotlinx.coroutines.delay
import kotlin.math.abs

enum class ToastVariant { CAPSULE, SUCCESS, ERROR, ACTION }

@Immutable
data class ToastMessage(
    val id: Long,
    val message: String,
    val variant: ToastVariant = ToastVariant.CAPSULE,
    val actionLabel: String? = null,
    val onAction: (() -> Unit)? = null,
)

/**
 * Adaptive-width floating pill toast host (max 85% screen width, zero shadow/outline,
 * max 2 concurrent, swipe up/down to dismiss, 2.2s / 3.6s auto-dismiss).
 */
@Composable
fun FloatingToastHost(
    toasts: List<ToastMessage>,
    onDismiss: (Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    val navBarInsets = WindowInsets.navigationBars
    val imeInsets = WindowInsets.ime
    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .layout { measurable, constraints ->
                val navBottomPx = navBarInsets.getBottom(this)
                val imeBottomPx = imeInsets.getBottom(this)
                val closedBottomPx = navBottomPx + 82.dp.roundToPx()
                val openBottomPx = imeBottomPx + 12.dp.roundToPx()
                val effectiveBottomPx = maxOf(openBottomPx, closedBottomPx)
                val maxContentHeight = (constraints.maxHeight - effectiveBottomPx).coerceAtLeast(0)
                val placeable = measurable.measure(
                    constraints.copy(minHeight = 0, maxHeight = maxContentHeight)
                )
                layout(placeable.width, placeable.height + effectiveBottomPx) {
                    placeable.placeRelative(0, 0)
                }
            }
            .padding(horizontal = 16.dp),
        contentAlignment = Alignment.BottomCenter,
    ) {
        val pillMaxWidth = maxWidth * 0.85f
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            toasts.takeLast(2).forEach { toast ->
                AnimatedVisibility(
                    visible = true,
                    enter = fadeIn() + slideInVertically { it / 2 },
                    exit = fadeOut() + slideOutVertically { it / 2 },
                ) {
                    FloatingToastPill(
                        toast = toast,
                        maxWidth = pillMaxWidth,
                        onDismiss = { onDismiss(toast.id) },
                    )
                }
            }
        }
    }
}

@Composable
private fun FloatingToastPill(
    toast: ToastMessage,
    maxWidth: androidx.compose.ui.unit.Dp,
    onDismiss: () -> Unit,
) {
    val isDark = LocalIsDarkTheme.current
    val durationMs = if (toast.actionLabel != null) 3600L else 2200L
    var dragY by remember(toast.id) { mutableFloatStateOf(0f) }

    LaunchedEffect(toast.id) {
        delay(durationMs)
        onDismiss()
    }

    val bgColor = when (toast.variant) {
        ToastVariant.SUCCESS -> MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.94f)
        ToastVariant.ERROR -> MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.94f)
        else -> if (isDark) {
            MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.92f)
        } else {
            MaterialTheme.colorScheme.surface.copy(alpha = 0.95f)
        }
    }
    val fgColor = when (toast.variant) {
        ToastVariant.SUCCESS -> if (isDark) IronSuccessDark else IronSuccessLight
        ToastVariant.ERROR -> MaterialTheme.colorScheme.error
        else -> MaterialTheme.colorScheme.onSurface
    }
    val icon = when (toast.variant) {
        ToastVariant.SUCCESS -> Icons.Rounded.CheckCircle
        ToastVariant.ERROR -> Icons.Rounded.ErrorOutline
        else -> Icons.Rounded.Info
    }

    Box(
        modifier = Modifier
            .wrapContentWidth(Alignment.CenterHorizontally)
            .widthIn(max = maxWidth)
            .graphicsLayer { translationY = dragY }
            .pointerInput(toast.id) {
                detectVerticalDragGestures(
                    onDragEnd = {
                        if (abs(dragY) > 42f) onDismiss() else dragY = 0f
                    },
                    onVerticalDrag = { _, dragAmount ->
                        dragY += dragAmount
                    },
                )
            }
            .wrapContentWidth(Alignment.CenterHorizontally)
            .clip(AppShapes.Pill)
            .background(bgColor, AppShapes.Pill),
    ) {
        Row(
            modifier = Modifier
                .padding(
                    start = 16.dp,
                    end = if (toast.actionLabel != null) 6.dp else 16.dp,
                    top = 10.dp,
                    bottom = 10.dp,
                ),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = fgColor,
                modifier = Modifier.size(18.dp),
            )
            Text(
                text = toast.message,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (toast.actionLabel != null && toast.onAction != null) {
                Box(
                    modifier = Modifier
                        .defaultMinSize(minWidth = 48.dp, minHeight = 32.dp)
                        .bouncyClickable(
                            pressedScale = 0.94f,
                            shape = AppShapes.Pill,
                            onClick = {
                                toast.onAction.invoke()
                                onDismiss()
                            },
                        )
                        .padding(horizontal = 10.dp, vertical = 4.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = toast.actionLabel,
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}
