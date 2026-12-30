package com.example.ui.theme

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import com.example.data.ThemeMode

private val LightColors = lightColorScheme(
    primary = IronRedLight,
    onPrimary = Color.White,
    primaryContainer = IronRedLightContainer,
    onPrimaryContainer = IronOnRedLightContainer,
    secondary = IronOrangeLight,
    onSecondary = Color.White,
    secondaryContainer = IronOrangeLightContainer,
    onSecondaryContainer = IronOnOrangeLightContainer,
    tertiary = IronInkBlack,
    onTertiary = Color.White,
    background = IronCanvasLight,
    onBackground = IronInkBlack,
    surface = IronIslandLight,
    onSurface = IronInkBlack,
    surfaceVariant = IronSurfaceMidLight,
    onSurfaceVariant = IronInkMutedLight,
    surfaceContainerLowest = IronIslandLight,
    surfaceContainerLow = IronSurfaceLowLight,
    surfaceContainer = IronSurfaceMidLight,
    surfaceContainerHigh = IronSurfaceHighLight,
    surfaceContainerHighest = IronSurfaceHighLight,
    error = IronDangerLight,
    onError = Color.White,
    errorContainer = IronDangerBgLight,
    onErrorContainer = IronDangerLight,
)

private val DarkColors = darkColorScheme(
    primary = IronRedDark,
    onPrimary = IronInkBlack,
    primaryContainer = IronRedDarkContainer,
    onPrimaryContainer = IronOnRedDarkContainer,
    secondary = IronOrangeDark,
    onSecondary = IronInkBlack,
    secondaryContainer = IronOrangeDarkContainer,
    onSecondaryContainer = IronOnOrangeDarkContainer,
    tertiary = IronInkWhite,
    onTertiary = IronInkBlack,
    background = IronCanvasDark,
    onBackground = IronInkWhite,
    surface = IronIslandDark,
    onSurface = IronInkWhite,
    surfaceVariant = IronSurfaceMidDark,
    onSurfaceVariant = IronInkMutedDark,
    surfaceContainerLowest = IronIslandDark,
    surfaceContainerLow = IronSurfaceLowDark,
    surfaceContainer = IronSurfaceMidDark,
    surfaceContainerHigh = IronSurfaceHighDark,
    surfaceContainerHighest = IronSurfaceHighDark,
    error = IronDangerDark,
    onError = IronInkBlack,
    errorContainer = IronDangerBgDark,
    onErrorContainer = IronDangerDark,
)

val LocalIsDarkTheme = staticCompositionLocalOf { false }

@Composable
fun shouldUseDarkTheme(themeMode: ThemeMode): Boolean = when (themeMode) {
    ThemeMode.SYSTEM -> isSystemInDarkTheme()
    ThemeMode.LIGHT -> false
    ThemeMode.DARK -> true
}

@Composable
fun IronPulseTheme(
    themeMode: ThemeMode = ThemeMode.SYSTEM,
    content: @Composable () -> Unit,
) {
    val isDark = shouldUseDarkTheme(themeMode)
    val target = if (isDark) DarkColors else LightColors
    val animSpec = tween<Color>(durationMillis = 220)

    val bg by animateColorAsState(target.background, animSpec, label = "bg")
    val surface by animateColorAsState(target.surface, animSpec, label = "surface")
    val surfaceLow by animateColorAsState(target.surfaceContainerLow, animSpec, label = "surfaceLow")
    val surfaceMid by animateColorAsState(target.surfaceContainer, animSpec, label = "surfaceMid")
    val surfaceHigh by animateColorAsState(target.surfaceContainerHigh, animSpec, label = "surfaceHigh")
    val primary by animateColorAsState(target.primary, animSpec, label = "primary")
    val primaryContainer by animateColorAsState(target.primaryContainer, animSpec, label = "primaryContainer")
    val secondary by animateColorAsState(target.secondary, animSpec, label = "secondary")
    val secondaryContainer by animateColorAsState(target.secondaryContainer, animSpec, label = "secondaryContainer")
    val onBg by animateColorAsState(target.onBackground, animSpec, label = "onBg")
    val onSurfaceVar by animateColorAsState(target.onSurfaceVariant, animSpec, label = "onSurfaceVar")

    val animatedScheme: ColorScheme = target.copy(
        background = bg,
        surface = surface,
        surfaceContainerLowest = surface,
        surfaceContainerLow = surfaceLow,
        surfaceContainer = surfaceMid,
        surfaceContainerHigh = surfaceHigh,
        surfaceContainerHighest = surfaceHigh,
        surfaceVariant = surfaceMid,
        primary = primary,
        primaryContainer = primaryContainer,
        secondary = secondary,
        secondaryContainer = secondaryContainer,
        onBackground = onBg,
        onSurface = onBg,
        onSurfaceVariant = onSurfaceVar,
    )

    CompositionLocalProvider(LocalIsDarkTheme provides isDark) {
        MaterialTheme(
            colorScheme = animatedScheme,
            typography = IronPulseTypography,
            shapes = IronPulseShapes,
            content = content,
        )
    }
}
