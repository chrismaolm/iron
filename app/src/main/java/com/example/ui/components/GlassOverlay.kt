package com.example.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import com.example.ui.theme.AppShapes
import com.example.ui.theme.LocalIsDarkTheme

/**
 * Titleless, no-close-X frosted glass centered dialog.
 * Background content container blurs on API 31+ (never this container itself).
 */
@Composable
fun GlassDialogOverlay(
    visible: Boolean,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    val isDark = LocalIsDarkTheme.current
    val scrimColor = if (isDark) Color.Black.copy(alpha = 0.48f) else Color.Black.copy(alpha = 0.28f)
    val panelColor = if (isDark) {
        MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.88f)
    } else {
        MaterialTheme.colorScheme.surface.copy(alpha = 0.90f)
    }

    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(tween(220)),
        exit = fadeOut(tween(180)),
        modifier = modifier.fillMaxSize(),
    ) {
        BackHandler(enabled = visible, onBack = onDismiss)
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(scrimColor)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onDismiss,
                )
                .imePadding()
                .padding(horizontal = 24.dp, vertical = 28.dp),
            contentAlignment = Alignment.Center,
        ) {
            Box(
                modifier = Modifier
                    .animateEnterExit(
                        enter = scaleIn(initialScale = 0.93f, animationSpec = tween(240)) + fadeIn(tween(200)),
                        exit = scaleOut(targetScale = 0.95f, animationSpec = tween(180)) + fadeOut(tween(160)),
                    )
                    .wrapContentSize()
                    .widthIn(min = 240.dp, max = 360.dp)
                    .clip(AppShapes.GlassDialog)
                    .background(panelColor, AppShapes.GlassDialog)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = {},
                    ),
            ) {
                Column(
                    modifier = Modifier
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 20.dp, vertical = 20.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                    content = content,
                )
            }
        }
    }
}

/**
 * Titleless, no-close-X frosted glass bottom sheet with swipe-down & tap-outside dismissal.
 */
@Composable
fun GlassBottomSheetOverlay(
    visible: Boolean,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    val isDark = LocalIsDarkTheme.current
    val scrimColor = if (isDark) Color.Black.copy(alpha = 0.48f) else Color.Black.copy(alpha = 0.28f)
    val panelColor = if (isDark) {
        MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.90f)
    } else {
        MaterialTheme.colorScheme.surface.copy(alpha = 0.92f)
    }
    var dragOffset by remember(visible) { mutableFloatStateOf(0f) }

    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(tween(220)),
        exit = fadeOut(tween(180)),
        modifier = modifier.fillMaxSize(),
    ) {
        BackHandler(enabled = visible, onBack = onDismiss)
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(scrimColor)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onDismiss,
                ),
            contentAlignment = Alignment.BottomCenter,
        ) {
            Box(
                modifier = Modifier
                    .animateEnterExit(
                        enter = slideInVertically(tween(260)) { it / 2 } + fadeIn(tween(200)),
                        exit = slideOutVertically(tween(200)) { it / 2 } + fadeOut(tween(160)),
                    )
                    .fillMaxWidth()
                    .widthIn(max = 520.dp)
                    .wrapContentHeight()
                    .graphicsLayer { translationY = dragOffset.coerceAtLeast(0f) }
                    .pointerInput(visible) {
                        detectVerticalDragGestures(
                            onDragEnd = {
                                if (dragOffset > 140f) onDismiss() else dragOffset = 0f
                            },
                            onVerticalDrag = { _, dragAmount ->
                                val next = dragOffset + dragAmount
                                dragOffset = next.coerceAtLeast(0f)
                            },
                        )
                    }
                    .clip(AppShapes.GlassSheet)
                    .background(panelColor, AppShapes.GlassSheet)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = {},
                    ),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .imePadding()
                        .navigationBarsPadding()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 20.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    // Subtle handle indicator
                    Box(
                        modifier = Modifier
                            .align(Alignment.CenterHorizontally)
                            .width(36.dp)
                            .height(4.dp)
                            .clip(AppShapes.Pill)
                            .background(MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.28f)),
                    )
                    content()
                }
            }
        }
    }
}
