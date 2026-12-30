package com.example.ui.theme

import androidx.compose.ui.graphics.Color

// IronPulse athletic palette: Red / Orange / White / Black
// Light mode: crisp neutral grey canvas (#F3F4F6) + pure white islands (#FFFFFF) + obsidian ink (#141416 <= #1F2937)
// Dark mode: deep obsidian slate (#0E0F12) + elevated charcoal-blue islands (#181A20) + crisp light ink (#F3F4F6)
val IronRedLight = Color(0xFFD32F2F)
val IronRedLightContainer = Color(0xFFFDE8E6)
val IronOnRedLightContainer = Color(0xFF7A1814)

val IronOrangeLight = Color(0xFFE65100)
val IronOrangeLightContainer = Color(0xFFFFF1E6)
val IronOnOrangeLightContainer = Color(0xFF7C2B00)

val IronCanvasLight = Color(0xFFF3F4F6)      // Clean neutral light grey canvas
val IronIslandLight = Color(0xFFFFFFFF)      // Pure white floating islands
val IronSurfaceLowLight = Color(0xFFF9FAFB)
val IronSurfaceMidLight = Color(0xFFEBEEF2)
val IronSurfaceHighLight = Color(0xFFE0E5EB)
val IronInkBlack = Color(0xFF141416)         // Deep obsidian primary text (darker than #1F2937)
val IronInkMutedLight = Color(0xFF4B5563)    // High-contrast secondary text (>= 6:1 on white/canvas)

val IronRedDark = Color(0xFFEF5350)
val IronRedDarkContainer = Color(0xFF3B1D1E)
val IronOnRedDarkContainer = Color(0xFFFFDAD6)

val IronOrangeDark = Color(0xFFFF7A45)
val IronOrangeDarkContainer = Color(0xFF3D2419)
val IronOnOrangeDarkContainer = Color(0xFFFFDBCC)

val IronCanvasDark = Color(0xFF0E0F12)       // Deep obsidian slate canvas
val IronIslandDark = Color(0xFF181A20)       // 1-step elevated charcoal-blue floating islands
val IronSurfaceLowDark = Color(0xFF1D2027)
val IronSurfaceMidDark = Color(0xFF242830)
val IronSurfaceHighDark = Color(0xFF2D323D)
val IronInkWhite = Color(0xFFF3F4F6)
val IronInkMutedDark = Color(0xFFA3AAB5)

val IronDangerLight = Color(0xFFB91C1C)
val IronDangerDark = Color(0xFFF28B82)
val IronDangerBgLight = Color(0x1AB91C1C)
val IronDangerBgDark = Color(0x28F28B82)

val IronSuccessLight = Color(0xFF1E6F3A)
val IronSuccessDark = Color(0xFF81C784)

// Low-saturation same-family tinted icons for Profile / Settings (saturation ~18%-30%, Dev Standard 8.1)
// Grouped cleanly by domain: Account/Sync (cool slate), Training/Assistant (soft crimson-ember), Appearance/Misc (neutral warm slate)
object SettingsIconPalette {
    val SyncBgLight = Color(0xFFE8EEF5)
    val SyncFgLight = Color(0xFF334E68)
    val SyncBgDark = Color(0xFF212B36)
    val SyncFgDark = Color(0xFFA3B8CC)

    val CoachBgLight = Color(0xFFF6E9E8)
    val CoachFgLight = Color(0xFF8B3A3A)
    val CoachBgDark = Color(0xFF332324)
    val CoachFgDark = Color(0xFFD9A0A0)

    val GoalBgLight = Color(0xFFF7EDE6)
    val GoalFgLight = Color(0xFF8C4A27)
    val GoalBgDark = Color(0xFF33261F)
    val GoalFgDark = Color(0xFFD9AD93)

    val RatingBgLight = Color(0xFFF4EAE9)
    val RatingFgLight = Color(0xFF823836)
    val RatingBgDark = Color(0xFF322323)
    val RatingFgDark = Color(0xFFD49B99)

    val ThemeBgLight = Color(0xFFECEEF2)
    val ThemeFgLight = Color(0xFF3E4652)
    val ThemeBgDark = Color(0xFF252A33)
    val ThemeFgDark = Color(0xFFB4BDCB)

    val LanguageBgLight = Color(0xFFEBEFF0)
    val LanguageFgLight = Color(0xFF3B4F54)
    val LanguageBgDark = Color(0xFF222C2F)
    val LanguageFgDark = Color(0xFFA7BFC4)

    val ResetBgLight = Color(0xFFF2ECEB)
    val ResetFgLight = Color(0xFF6E4744)
    val ResetBgDark = Color(0xFF2F2625)
    val ResetFgDark = Color(0xFFCBB0AD)

    val AboutBgLight = Color(0xFFEDEFF2)
    val AboutFgLight = Color(0xFF424A56)
    val AboutBgDark = Color(0xFF262A31)
    val AboutFgDark = Color(0xFFB3BAC6)
}
