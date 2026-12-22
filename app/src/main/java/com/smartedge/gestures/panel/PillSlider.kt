package com.smartedge.gestures.panel

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.view.MotionEvent
import android.view.View
import androidx.core.content.ContextCompat

/** Vertical glass "pill" slider (brightness / volume), like iOS-style control centres. */
class PillSlider(
    ctx: Context,
    iconRes: Int,
    var level: Float,
    private val onLevel: (Float) -> Unit,
    private val onRelease: () -> Unit = {},
) : View(ctx) {

    private val bg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x66FFFFFF }
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xF5FFFFFF.toInt() }
    private val rim = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE; strokeWidth = 2f; color = 0x99FFFFFF.toInt()
    }
    private val icon = ContextCompat.getDrawable(ctx, iconRes)?.mutate()?.apply { setTint(0xFF8A90A0.toInt()) }
    private val rect = RectF()
    private val clip = Path()

    override fun onDraw(c: Canvas) {
        val w = width.toFloat(); val h = height.toFloat()
        rect.set(1f, 1f, w - 1f, h - 1f)
        val r = w / 2f
        c.drawRoundRect(rect, r, r, bg)
        clip.reset(); clip.addRoundRect(rect, r, r, Path.Direction.CW)
        c.save(); c.clipPath(clip)
        val top = h - h * level.coerceIn(0f, 1f)
        c.drawRect(0f, top, w, h, fill)
        c.restore()
        c.drawRoundRect(rect, r, r, rim)
        icon?.let {
            val s = (w * 0.46f).toInt()
            val cx = (w / 2f).toInt(); val cy = (h - w * 0.55f).toInt()
            it.setBounds(cx - s / 2, cy - s / 2, cx + s / 2, cy + s / 2)
            it.draw(c)
        }
    }

    override fun onTouchEvent(e: MotionEvent): Boolean {
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN -> parent?.requestDisallowInterceptTouchEvent(true)
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> { onRelease(); return true }
        }
        level = (1f - e.y / height).coerceIn(0f, 1f)
        invalidate(); onLevel(level)
        return true
    }
}
