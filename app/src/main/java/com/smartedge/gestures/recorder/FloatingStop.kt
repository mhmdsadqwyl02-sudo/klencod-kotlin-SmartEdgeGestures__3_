package com.smartedge.gestures.recorder

import android.content.Context
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.SystemClock
import android.provider.Settings
import android.util.TypedValue
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.view.WindowManager
import android.widget.Chronometer
import android.widget.ImageView
import android.widget.LinearLayout
import com.smartedge.gestures.GestureAccessibilityService
import com.smartedge.gestures.R

/**
 * Small draggable pill shown while recording: [● 00:12] [pause] [stop].
 * Uses the accessibility overlay when the gesture service is running, otherwise the
 * "display over other apps" permission. Without either it simply isn't shown.
 * Note: Android records overlays too, so the pill is visible in the video; drag it aside or trim it later.
 */
class FloatingStop(
    private val ctx: Context,
    private val onStop: () -> Unit,
    private val onPauseToggle: () -> Unit,
) {
    private var wm: WindowManager? = null
    private var root: View? = null
    private var chrono: Chronometer? = null
    private var pauseBtn: ImageView? = null
    private var elapsedWhenPaused = 0L

    fun show(): Boolean {
        if (root != null) return true
        val svc = GestureAccessibilityService.instance
        val host: Context
        val type: Int
        if (svc != null) { host = svc; type = WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY }
        else if (Build.VERSION.SDK_INT >= 23 && Settings.canDrawOverlays(ctx)) {
            host = ctx; type = WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else return false

        fun dp(v: Float) = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v, host.resources.displayMetrics).toInt()
        val manager = host.getSystemService(Context.WINDOW_SERVICE) as WindowManager

        val pill = LinearLayout(host).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(10f), dp(6f), dp(8f), dp(6f))
            background = GradientDrawable().apply {
                setColor(0xEE121827.toInt()); cornerRadius = dp(26f).toFloat(); setStroke(dp(1f), 0x55FFFFFF)
            }
            layoutDirection = View.LAYOUT_DIRECTION_LTR
        }
        val grip = LinearLayout(host).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        grip.addView(View(host).apply {
            background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(0xFFEF4444.toInt()) }
        }, LinearLayout.LayoutParams(dp(10f), dp(10f)))
        val ch = Chronometer(host).apply {
            setTextColor(0xFFFFFFFF.toInt()); setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
            base = SystemClock.elapsedRealtime(); start()
        }
        chrono = ch
        grip.addView(ch, LinearLayout.LayoutParams(-2, -2).apply { marginStart = dp(6f); marginEnd = dp(8f) })
        pill.addView(grip)

        fun circle(res: Int, color: Int, click: () -> Unit) = ImageView(host).apply {
            setImageResource(res); setColorFilter(0xFFFFFFFF.toInt()); setPadding(dp(7f), dp(7f), dp(7f), dp(7f))
            background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(color) }
            setOnClickListener { click() }
        }
        val pb = circle(R.drawable.ic_pause, 0x44FFFFFF) { onPauseToggle() }
        pauseBtn = pb
        pill.addView(pb, LinearLayout.LayoutParams(dp(34f), dp(34f)).apply { marginEnd = dp(6f) })
        pill.addView(circle(R.drawable.ic_stop, 0xFFDC2626.toInt()) { onStop() }, LinearLayout.LayoutParams(dp(34f), dp(34f)))

        val lp = WindowManager.LayoutParams(
            -2, -2, type,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT
        ).apply { gravity = Gravity.TOP or Gravity.START; x = dp(12f); y = dp(96f) }

        // drag by the red dot / timer area
        val slop = ViewConfiguration.get(host).scaledTouchSlop
        var dx = 0f; var dy = 0f; var sx = 0; var sy = 0
        grip.setOnTouchListener { _, e ->
            when (e.actionMasked) {
                MotionEvent.ACTION_DOWN -> { dx = e.rawX; dy = e.rawY; sx = lp.x; sy = lp.y }
                MotionEvent.ACTION_MOVE -> {
                    if (Math.abs(e.rawX - dx) > slop || Math.abs(e.rawY - dy) > slop) {
                        lp.x = sx + (e.rawX - dx).toInt(); lp.y = sy + (e.rawY - dy).toInt()
                        try { manager.updateViewLayout(pill, lp) } catch (_: Throwable) {}
                    }
                }
            }
            true
        }
        return try { manager.addView(pill, lp); wm = manager; root = pill; true } catch (_: Throwable) { false }
    }

    fun setPaused(p: Boolean) {
        val ch = chrono ?: return
        if (p) {
            elapsedWhenPaused = SystemClock.elapsedRealtime() - ch.base
            ch.stop()
        } else {
            ch.base = SystemClock.elapsedRealtime() - elapsedWhenPaused
            ch.start()
        }
        pauseBtn?.setImageResource(if (p) R.drawable.ic_play else R.drawable.ic_pause)
    }

    fun hide() {
        root?.let { try { wm?.removeView(it) } catch (_: Throwable) {} }
        root = null; wm = null; chrono?.stop(); chrono = null
    }
}
