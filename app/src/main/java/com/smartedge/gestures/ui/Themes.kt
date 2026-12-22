package com.smartedge.gestures.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

enum class Frame { SIMPLE, DOUBLE, ORNATE, JEWEL }

/** One of the seven app themes (colours sampled from the design images). */
@Immutable
class AppPalette(
    val id: String, val ar: String, val en: String, val dark: Boolean,
    val bgTop: Color, val bgBottom: Color, val glow: Color,
    val card: Color, val cardAlt: Color,
    val borderA: Color, val borderB: Color, val borderWidth: Float, val frame: Frame,
    val title: Color, val text: Color, val muted: Color, val accent: Color, val gold: Color,
    val onAccent: Color, val pattern: Boolean,
)

private val DarkOn = Color(0xFF21190A)

val PALETTES = listOf(
    AppPalette("emerald", "الزمردي", "Emerald", true,
        Color(0xFF16392A), Color(0xFF071A15), Color(0x3326A069), Color(0xFF234338), Color(0xFF1B3830),
        Color(0xFFD8BE72), Color(0xFF8E7B3C), 1.2f, Frame.SIMPLE,
        Color(0xFFE9CF7A), Color(0xFFF3F0E3), Color(0xFFA9C0B2), Color(0xFFF3EBD0), Color(0xFFE9CF7A), DarkOn, false),
    AppPalette("blackgold", "أسود وذهبي", "Black & gold", true,
        Color(0xFF18160F), Color(0xFF0A0A08), Color(0x33C9A24B), Color(0xFF1E1D19), Color(0xFF151412),
        Color(0xFFE6C875), Color(0xFF8A6D2F), 1.6f, Frame.DOUBLE,
        Color(0xFFE3B95A), Color(0xFFF5EFE0), Color(0xFFB5A98A), Color(0xFFE3B95A), Color(0xFFE3B95A), DarkOn, false),
    AppPalette("midnight", "أزرق ليلي", "Midnight", true,
        Color(0xFF14264A), Color(0xFF0A1630), Color(0x442F7BFF), Color(0xFF253447), Color(0xFF1B2A3D),
        Color(0xFFC3CEDE), Color(0xFF6E7F99), 1.1f, Frame.SIMPLE,
        Color(0xFFE8D6A6), Color(0xFFF2F6FF), Color(0xFF9FB0CB), Color(0xFF4A90FF), Color(0xFFE8D6A6), Color.White, false),
    AppPalette("cream", "كريمي", "Cream", false,
        Color(0xFFF8F5EE), Color(0xFFEADFD2), Color(0x33FFFFFF), Color(0xFFFBF5EF), Color(0xFFF4E9DE),
        Color(0xFFD9A383), Color(0xFFB9704A), 1.8f, Frame.SIMPLE,
        Color(0xFFB8714F), Color(0xFF5B3A2E), Color(0xFF9A7B6B), Color(0xFFC98A67), Color(0xFFB8714F), Color.White, false),
    AppPalette("purple", "بنفسجي ملكي", "Royal purple", true,
        Color(0xFF241545), Color(0xFF0F0B1C), Color(0x44A78BFA), Color(0xFF2B1E44), Color(0xFF1F1533),
        Color(0xFFE9D08E), Color(0xFF9C7D3A), 1.5f, Frame.ORNATE,
        Color(0xFFE7C97B), Color(0xFFF3EDFA), Color(0xFFB3A4CC), Color(0xFFE7C97B), Color(0xFFE7C97B), DarkOn, true),
    AppPalette("burgundy", "خمري", "Burgundy", true,
        Color(0xFF4A1616), Color(0xFF1C090B), Color(0x44E0525C), Color(0xFF4A1219), Color(0xFF330B12),
        Color(0xFFF0CF8E), Color(0xFF9B6B2E), 1.4f, Frame.SIMPLE,
        Color(0xFFEBC875), Color(0xFFFBEFE6), Color(0xFFC9A39A), Color(0xFFEBC875), Color(0xFFEBC875), DarkOn, false),
    AppPalette("royal", "فاخر مزخرف", "Luxury ornate", true,
        Color(0xFF262622), Color(0xFF0C0C0A), Color(0x44E9D3A0), Color(0xFF2A2924), Color(0xFF1A1917),
        Color(0xFFF1DDA2), Color(0xFF9A7B35), 2.4f, Frame.JEWEL,
        Color(0xFFEBD7A0), Color(0xFFF8F1E2), Color(0xFFBBAE92), Color(0xFFEBD7A0), Color(0xFFEBD7A0), DarkOn, true),
)

fun paletteOf(id: String): AppPalette = PALETTES.firstOrNull { it.id == id } ?: PALETTES[2]

val LocalPalette = staticCompositionLocalOf { PALETTES[2] }

/** Full-screen background: gradient + soft glow + (for ornate themes) a faint arabesque lattice. */
fun Modifier.appBackground(p: AppPalette): Modifier = drawBehind {
    drawRect(Brush.verticalGradient(listOf(p.bgTop, p.bgBottom)))
    drawRect(Brush.radialGradient(listOf(p.glow, Color.Transparent), center = Offset(size.width * 0.5f, 0f), radius = size.width * 0.95f))
    if (p.pattern) {
        val step = 44.dp.toPx()
        val c = p.borderA.copy(alpha = 0.07f)
        var x = -size.height
        while (x < size.width) {
            drawLine(c, Offset(x, 0f), Offset(x + size.height, size.height), 1f)
            drawLine(c, Offset(x + size.height, 0f), Offset(x, size.height), 1f)
            x += step
        }
        corner(p, 0f, 0f, 1f, 1f); corner(p, size.width, 0f, -1f, 1f)
    }
}

/** A small swirl in a screen corner (sx/sy = direction towards the inside). */
private fun DrawScope.corner(p: AppPalette, ox: Float, oy: Float, sx: Float, sy: Float) {
    val b = Brush.linearGradient(listOf(p.borderA.copy(alpha = 0.55f), p.borderB.copy(alpha = 0.2f)))
    val r = 54.dp.toPx()
    for (k in 1..3) {
        val rr = r * k / 3f
        val left = if (sx > 0) ox - rr else ox - rr
        drawArc(b, if (sx > 0) 0f else 90f, 90f, false, Offset(left, oy - rr), Size(rr * 2, rr * 2), style = Stroke(1.2f))
    }
}

private fun DrawScope.diamond(cx: Float, cy: Float, r: Float, c: Color) {
    val path = Path().apply { moveTo(cx, cy - r); lineTo(cx + r, cy); lineTo(cx, cy + r); lineTo(cx - r, cy); close() }
    drawPath(path, c)
}

/** Card / tile surface with the theme's border style. */
fun Modifier.themedFrame(p: AppPalette, radius: Dp = 22.dp): Modifier = drawBehind {
    val r = radius.toPx(); val w = p.borderWidth.dp.toPx()
    drawRoundRect(Brush.verticalGradient(listOf(p.card, p.cardAlt)), cornerRadius = CornerRadius(r))
    val bb = Brush.linearGradient(listOf(p.borderA, p.borderB, p.borderA), Offset.Zero, Offset(size.width, size.height))
    drawRoundRect(bb, Offset(w / 2, w / 2), Size(size.width - w, size.height - w), CornerRadius(r), style = Stroke(w))
    if (p.frame != Frame.SIMPLE) {
        val inset = 5.dp.toPx()
        drawRoundRect(bb, Offset(inset, inset), Size(size.width - 2 * inset, size.height - 2 * inset),
            CornerRadius((r - inset).coerceAtLeast(0f)), alpha = 0.55f, style = Stroke(1.dp.toPx()))
    }
    if (p.frame == Frame.ORNATE || p.frame == Frame.JEWEL) {
        val ins = 9.dp.toPx(); val ar = 11.dp.toPx(); val st = Stroke(1.dp.toPx())
        drawArc(bb, 180f, 90f, false, Offset(ins, ins), Size(ar * 2, ar * 2), style = st)
        drawArc(bb, 270f, 90f, false, Offset(size.width - ins - ar * 2, ins), Size(ar * 2, ar * 2), style = st)
        drawArc(bb, 0f, 90f, false, Offset(size.width - ins - ar * 2, size.height - ins - ar * 2), Size(ar * 2, ar * 2), style = st)
        drawArc(bb, 90f, 90f, false, Offset(ins, size.height - ins - ar * 2), Size(ar * 2, ar * 2), style = st)
    }
    if (p.frame == Frame.JEWEL) {
        val d = 4.5.dp.toPx(); val c = Color(0xFFFFF3CF)
        diamond(size.width / 2, w / 2, d, c); diamond(size.width / 2, size.height - w / 2, d, c)
        diamond(w / 2, size.height / 2, d, c); diamond(size.width - w / 2, size.height / 2, d, c)
    }
}

@Composable
fun ThemedBox(
    modifier: Modifier = Modifier, radius: Dp = 22.dp, onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val p = LocalPalette.current
    val m = modifier.clip(RoundedCornerShape(radius)).themedFrame(p, radius)
    CompositionLocalProvider(LocalContentColor provides p.text) {
        Column(if (onClick != null) m.clickable(onClick = onClick) else m, content = content)
    }
}
