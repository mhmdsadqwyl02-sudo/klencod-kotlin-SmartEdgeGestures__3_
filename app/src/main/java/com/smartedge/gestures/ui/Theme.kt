package com.smartedge.gestures.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection

val LocalAr = staticCompositionLocalOf { false }

@Composable
fun tr(ar: String, en: String): String = if (LocalAr.current) ar else en

@Composable
fun SmartEdgeTheme(themeId: String, ar: Boolean, content: @Composable () -> Unit) {
    val p = paletteOf(themeId)
    val scheme = if (p.dark) darkColorScheme(
        primary = p.accent, onPrimary = p.onAccent, secondary = p.gold,
        secondaryContainer = p.accent.copy(alpha = 0.28f), onSecondaryContainer = p.text,
        background = p.bgTop, surface = p.card, surfaceVariant = p.cardAlt,
        onBackground = p.text, onSurface = p.text, onSurfaceVariant = p.muted,
        outline = p.borderA.copy(alpha = 0.35f), outlineVariant = p.borderB.copy(alpha = 0.4f),
    ) else lightColorScheme(
        primary = p.accent, onPrimary = p.onAccent, secondary = p.gold,
        secondaryContainer = p.accent.copy(alpha = 0.25f), onSecondaryContainer = p.text,
        background = p.bgTop, surface = p.card, surfaceVariant = p.cardAlt,
        onBackground = p.text, onSurface = p.text, onSurfaceVariant = p.muted,
        outline = p.borderA.copy(alpha = 0.5f), outlineVariant = p.borderB.copy(alpha = 0.5f),
    )
    CompositionLocalProvider(
        LocalAr provides ar,
        LocalLayoutDirection provides if (ar) LayoutDirection.Rtl else LayoutDirection.Ltr,
        LocalPalette provides p,
    ) {
        MaterialTheme(colorScheme = scheme, content = content)
    }
}
