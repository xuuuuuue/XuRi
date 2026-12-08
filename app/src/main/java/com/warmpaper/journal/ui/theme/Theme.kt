package com.warmpaper.journal.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

object WarmColors {
    val CanvasCream = Color(0xFFFDF8EC)
    val SurfaceBright = Color(0xFFFEF9ED)
    val SurfaceContainerLow = Color(0xFFF8F3E7)
    val SurfaceContainer = Color(0xFFF2EEE2)
    val SurfaceContainerHigh = Color(0xFFEDE8DC)
    val SurfaceContainerHighest = Color(0xFFE7E2D6)
    val SurfaceWhite = Color(0xFFFFFFFF)

    val Primary = Color(0xFF51371C)
    val CoffeePrimary = Color(0xFF6B4E31)
    val CoffeeMuted = Color(0xFFA67444)
    val Secondary = Color(0xFF685C53)
    val TextMain = Color(0xFF262320)
    val TextSecondary = Color(0xFF7D7571)
    val TextPlaceholder = Color(0xFFA8A19B)

    val AmberAccent = Color(0xFFFFB800)
    val AmberGold = Color(0xFFFFC107)
    val AmberSoft = Color(0xFFFFDF9E)

    val PriorityHigh = Color(0xFFFF5C5C)
    val PriorityMid = Color(0xFFFFA502)
    val PriorityLow = Color(0xFF2EB872)
    val GreenCheck = Color(0xFF52CF66)
    val ErrorRed = Color(0xFFBA1A1A)
    val ErrorContainer = Color(0xFFFFDAD6)
    val OutlineVariant = Color(0xFFD3C4B9)
}

private val WarmLightScheme = lightColorScheme(
    primary = WarmColors.Primary,
    onPrimary = Color.White,
    primaryContainer = WarmColors.CoffeePrimary,
    onPrimaryContainer = Color.White,
    secondary = WarmColors.Secondary,
    background = WarmColors.CanvasCream,
    onBackground = Color(0xFF1D1C15),
    surface = WarmColors.SurfaceBright,
    onSurface = Color(0xFF1D1C15),
    surfaceVariant = WarmColors.SurfaceContainerHigh,
    onSurfaceVariant = Color(0xFF4F453C),
    error = WarmColors.ErrorRed,
    errorContainer = WarmColors.ErrorContainer
)

@Composable
fun WarmPaperJournalTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = WarmLightScheme,
        content = content
    )
}
