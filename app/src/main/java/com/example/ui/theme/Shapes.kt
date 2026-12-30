package com.example.ui.theme

import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Shapes
import androidx.compose.ui.unit.dp

object AppShapes {
    val Pill = CircleShape
    val IslandCard = RoundedCornerShape(24.dp)
    val SubCard = RoundedCornerShape(20.dp)
    val HeroCard = RoundedCornerShape(24.dp)
    val InnerCard = RoundedCornerShape(16.dp)
    val FilterChip = RoundedCornerShape(9.dp)
    val SortTab = RoundedCornerShape(7.dp)
    val OverflowMenu = RoundedCornerShape(18.dp)
    val MenuItem = RoundedCornerShape(10.dp)
    val InputBox = RoundedCornerShape(16.dp)
    val GlassDialog = RoundedCornerShape(28.dp)
    val GlassSheet = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    val NavBar = CircleShape
    val Fab = RoundedCornerShape(18.dp)
    val IconContainer = RoundedCornerShape(12.dp)
}

val IronPulseShapes = Shapes(
    small = AppShapes.FilterChip,
    medium = AppShapes.SubCard,
    large = AppShapes.IslandCard,
    extraLarge = AppShapes.GlassDialog,
)
