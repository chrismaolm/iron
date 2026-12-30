package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Insights
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.example.i18n.LocalAppStrings
import com.example.ui.theme.AppShapes
import com.example.ui.theme.LocalIsDarkTheme

enum class AppTab(val route: String, val icon: ImageVector) {
    HOME("home", Icons.Rounded.LocalFireDepartment),
    FUEL("fuel", Icons.Rounded.Restaurant),
    STATS("stats", Icons.Rounded.Insights),
    COACH("coach", Icons.Rounded.AutoAwesome),
    PROFILE("profile", Icons.Rounded.Person),
}

private val SharedCapsuleEasing = CubicBezierEasing(0.22f, 1f, 0.36f, 1f)

/**
 * Icon-only floating capsule bottom navigation bar (zero text labels):
 * - Single persistent shared capsule slider underneath icons (never destroyed/recreated)
 * - 240ms glide animation via graphicsLayer.translationX
 * - indication = null (zero grey flash residue)
 * - 150ms direct icon color transition
 * - Double-tap active tab triggers immediate scroll-to-top + haptic tick
 */
@Composable
fun FloatingCapsuleNavBar(
    selectedTab: AppTab,
    onSelectTab: (AppTab) -> Unit,
    onDoubleTapActiveTab: (AppTab) -> Unit,
    modifier: Modifier = Modifier,
) {
    val strings = LocalAppStrings.current
    val isDark = LocalIsDarkTheme.current
    val haptic = LocalHapticFeedback.current
    var lastActiveTapMs by remember { mutableLongStateOf(0L) }

    val tabs = AppTab.entries
    val selectedIndex = tabs.indexOf(selectedTab).coerceAtLeast(0)
    val animatedIndex by animateFloatAsState(
        targetValue = selectedIndex.toFloat(),
        animationSpec = tween(durationMillis = 240, easing = SharedCapsuleEasing),
        label = "navSliderIndex",
    )

    val containerBg = if (isDark) {
        MaterialTheme.colorScheme.surface.copy(alpha = 0.92f)
    } else {
        MaterialTheme.colorScheme.surface.copy(alpha = 0.94f)
    }
    val sliderColor = MaterialTheme.colorScheme.primaryContainer
    val selectedIconColor = MaterialTheme.colorScheme.primary
    val unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant

    Box(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 24.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center,
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .widthIn(max = 384.dp)
                .fillMaxWidth()
                .height(60.dp)
                .clip(AppShapes.NavBar)
                .background(containerBg, AppShapes.NavBar)
                .padding(horizontal = 6.dp, vertical = 6.dp),
        ) {
            val density = LocalDensity.current
            val tabWidthDp = maxWidth / tabs.size
            val tabWidthPx = with(density) { tabWidthDp.toPx() }

            // SINGLE PERSISTENT shared capsule pill slider (always rendered, never recreated)
            Box(
                modifier = Modifier
                    .width(tabWidthDp)
                    .fillMaxHeight()
                    .graphicsLayer {
                        translationX = animatedIndex * tabWidthPx
                    }
                    .clip(AppShapes.Pill)
                    .background(sliderColor, AppShapes.Pill),
            )

            Row(modifier = Modifier.fillMaxSize()) {
                tabs.forEach { tab ->
                    val isSelected = tab == selectedTab
                    val iconColor by animateColorAsState(
                        targetValue = if (isSelected) selectedIconColor else unselectedIconColor,
                        animationSpec = tween(durationMillis = 150, easing = FastOutSlowInEasing),
                        label = "navIcon_${tab.name}",
                    )
                    val labelDesc = when (tab) {
                        AppTab.HOME -> strings.navHome
                        AppTab.FUEL -> strings.navFuel
                        AppTab.COACH -> strings.navCoach
                        AppTab.STATS -> strings.navStats
                        AppTab.PROFILE -> strings.navProfile
                    }
                    val interactionSource = remember { MutableInteractionSource() }

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .testTag("nav_tab_${tab.route}")
                            .semantics {
                                contentDescription = labelDesc
                                selected = isSelected
                            }
                            .clickable(
                                interactionSource = interactionSource,
                                indication = null,
                                role = Role.Tab,
                                onClick = {
                                    val now = System.currentTimeMillis()
                                    if (isSelected) {
                                        if (now - lastActiveTapMs <= 340L) {
                                            lastActiveTapMs = 0L
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            onDoubleTapActiveTab(tab)
                                        } else {
                                            lastActiveTapMs = now
                                        }
                                    } else {
                                        lastActiveTapMs = now
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        onSelectTab(tab)
                                    }
                                },
                            ),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = tab.icon,
                            contentDescription = labelDesc,
                            tint = iconColor,
                            modifier = Modifier.size(24.dp),
                        )
                    }
                }
            }
        }
    }
}
