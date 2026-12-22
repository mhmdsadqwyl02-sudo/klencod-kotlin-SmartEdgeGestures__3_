package com.smartedge.gestures.panel

import android.content.Context
import android.graphics.Color
import android.graphics.Outline
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.media.AudioManager
import android.os.Build
import android.provider.Settings
import android.util.TypedValue
import android.view.Gravity
import android.view.KeyEvent
import android.view.View
import android.view.ViewGroup
import android.view.ViewOutlineProvider
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import com.smartedge.gestures.GestureAccessibilityService
import com.smartedge.gestures.R
import com.smartedge.gestures.data.LauncherCfg
import com.smartedge.gestures.data.TILE_IDS

/**
 * Quick launcher: a frosted-glass sheet drawn as an accessibility overlay.
 * Layout: [brightness pill][volume pill][now-playing card] + round glass buttons.
 * Plain Views, because a Service has no lifecycle owner for Compose.
 */
class QuickPanel(private val svc: GestureAccessibilityService, private val wm: WindowManager) {

    private var root: FrameLayout? = null
    private val tiles = LinkedHashMap<String, ImageView>()
    private var playBtn: ImageView? = null
    private var titleView: TextView? = null
    private var artView: ImageView? = null
    val isShown: Boolean get() = root != null

    private fun dp(v: Float) = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v, svc.resources.displayMetrics).toInt()

    fun dismiss() {
        root?.let { try { wm.removeView(it) } catch (_: Throwable) {} }
        root = null; tiles.clear(); playBtn = null; titleView = null; artView = null
    }

    fun show(cfg: LauncherCfg, ar: Boolean, active: Set<String>) {
        if (root != null) return
        val ids = cfg.order.filter { it in cfg.enabled && it in TILE_IDS }.take(cfg.cols * cfg.rows)
        val scale = cfg.scale / 100f
        val screenW = svc.resources.displayMetrics.widthPixels
        val cardW = (dp(330f) * scale).toInt().coerceAtMost(screenW - dp(16f))

        val card = LinearLayout(svc).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(14f), dp(14f), dp(14f), dp(12f))
            background = GradientDrawable().apply {
                setColor(0xB8EAEEF7.toInt()); cornerRadius = dp(30f).toFloat(); setStroke(dp(1.2f), 0xAAFFFFFF.toInt())
            }
            alpha = cfg.opacity / 100f
            layoutDirection = View.LAYOUT_DIRECTION_LTR   // same visual order in both languages
            isClickable = true
        }

        // ---- row 1: sliders + media card
        val am = svc.getSystemService(Context.AUDIO_SERVICE) as AudioManager
        val maxVol = am.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
        val curBr = try { Settings.System.getInt(svc.contentResolver, Settings.System.SCREEN_BRIGHTNESS) } catch (_: Throwable) { 128 }
        val pillW = dp(60f); val rowH = dp(124f)
        val row1 = LinearLayout(svc).apply { orientation = LinearLayout.HORIZONTAL }
        row1.addView(
            PillSlider(svc, R.drawable.ic_sun, curBr / 255f, { l ->
                if (Settings.System.canWrite(svc)) try {
                    Settings.System.putInt(svc.contentResolver, Settings.System.SCREEN_BRIGHTNESS_MODE, Settings.System.SCREEN_BRIGHTNESS_MODE_MANUAL)
                    Settings.System.putInt(svc.contentResolver, Settings.System.SCREEN_BRIGHTNESS, (l * 255).toInt().coerceAtLeast(1))
                } catch (_: Throwable) {}
            }, { if (!Settings.System.canWrite(svc)) { dismiss(); svc.openWriteSettings() } }),
            LinearLayout.LayoutParams(pillW, rowH)
        )
        row1.addView(
            PillSlider(svc, R.drawable.ic_vol, am.getStreamVolume(AudioManager.STREAM_MUSIC).toFloat() / maxVol, { l ->
                try { am.setStreamVolume(AudioManager.STREAM_MUSIC, Math.round(l * maxVol), 0) } catch (_: Throwable) {}
            }),
            LinearLayout.LayoutParams(pillW, rowH).apply { marginStart = dp(10f) }
        )
        row1.addView(mediaCard(), LinearLayout.LayoutParams(0, rowH, 1f).apply { marginStart = dp(10f) })
        card.addView(row1)

        // ---- grid of round glass buttons
        val cell = (cardW - dp(28f)) / cfg.cols
        var i = 0
        while (i < ids.size) {
            val row = LinearLayout(svc).apply { orientation = LinearLayout.HORIZONTAL }
            for (c in 0 until cfg.cols) {
                val id = ids.getOrNull(i + c)
                val holder = FrameLayout(svc)
                if (id != null) {
                    val b = tileButton(id, id in active)
                    tiles[id] = b
                    holder.addView(b, FrameLayout.LayoutParams(dp(52f), dp(52f), Gravity.CENTER))
                }
                row.addView(holder, LinearLayout.LayoutParams(cell, dp(64f)))
            }
            card.addView(row, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                topMargin = if (i == 0) dp(10f) else 0
            })
            i += cfg.cols
        }

        val r = FrameLayout(svc).apply {
            setBackgroundColor(0x33000000)
            setOnClickListener { dismiss() }
            addView(card, FrameLayout.LayoutParams(cardW, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.CENTER).apply {
                topMargin = dp(80f)
            })
        }
        var flags = WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS or
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
        if (Build.VERSION.SDK_INT >= 31) flags = flags or WindowManager.LayoutParams.FLAG_BLUR_BEHIND
        val lp = WindowManager.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY, flags, PixelFormat.TRANSLUCENT
        )
        if (Build.VERSION.SDK_INT >= 31) lp.blurBehindRadius = 40
        try { wm.addView(r, lp); root = r } catch (_: Throwable) { root = null; return }
        refreshMedia()
    }

    // ------------------------------------------------------------------ tiles

    private fun tileButton(id: String, active: Boolean): ImageView {
        val res = svc.resources.getIdentifier("ic_tile_$id", "drawable", svc.packageName)
        return ImageView(svc).apply {
            if (res != 0) setImageResource(res)
            setPadding(dp(14f), dp(14f), dp(14f), dp(14f))
            setOnClickListener { svc.runTile(id) }
            style(this, id, active)
        }
    }

    private fun style(v: ImageView, id: String, active: Boolean) {
        var bg = 0x4DFFFFFF; var ic = Color.WHITE; var stroke = 0x99FFFFFF.toInt()
        if (active) when (id) {
            "wifi", "sound", "bluetooth" -> { bg = 0xFF2F7BFF.toInt(); stroke = 0xFF2F7BFF.toInt() }
            "data" -> { bg = 0xFF22C55E.toInt(); stroke = 0xFF22C55E.toInt() }
            "rotate" -> { bg = 0xFFFFFFFF.toInt(); ic = 0xFFE5484D.toInt() }
            "flashlight" -> { bg = 0xFFFFFFFF.toInt(); ic = 0xFF3A4152.toInt() }
        }
        v.setColorFilter(ic)
        v.background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(bg); setStroke(dp(1.2f), stroke) }
    }

    fun refresh(active: Set<String>) {
        tiles.forEach { (id, v) -> style(v, id, id in active) }
        refreshMedia()
    }

    // ------------------------------------------------------------------ media card

    private fun mediaCard(): View {
        val c = LinearLayout(svc).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(10f), dp(10f), dp(10f), dp(8f))
            background = GradientDrawable().apply { setColor(0x59FFFFFF); cornerRadius = dp(22f).toFloat(); setStroke(dp(1f), 0x99FFFFFF.toInt()) }
        }
        val top = LinearLayout(svc).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        val art = ImageView(svc).apply {
            setImageResource(R.drawable.ic_note); setColorFilter(Color.WHITE); setPadding(dp(8f), dp(8f), dp(8f), dp(8f))
            scaleType = ImageView.ScaleType.CENTER_CROP
            background = GradientDrawable().apply { setColor(0x66FFFFFF); cornerRadius = dp(10f).toFloat() }
            val r = dp(10f).toFloat()
            outlineProvider = object : ViewOutlineProvider() {
                override fun getOutline(v: View, o: Outline) { o.setRoundRect(0, 0, v.width, v.height, r) }
            }
            clipToOutline = true
            setOnClickListener { svc.openMusicApp() }      // open the app that is playing
        }
        artView = art
        top.addView(art, LinearLayout.LayoutParams(dp(36f), dp(36f)))
        titleView = TextView(svc).apply {
            text = "Now Playing"; setTextColor(0xFF4B5263.toInt()); setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f)
            maxLines = 2; ellipsize = android.text.TextUtils.TruncateAt.END
        }
        top.addView(titleView, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { marginStart = dp(8f) })
        c.addView(top)

        val ctl = LinearLayout(svc).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER }
        fun btn(res: Int, key: Int): ImageView = ImageView(svc).apply {
            setImageResource(res); setColorFilter(Color.WHITE); setPadding(dp(6f), dp(6f), dp(6f), dp(6f))
            background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(0x66FFFFFF); setStroke(dp(1f), 0x99FFFFFF.toInt()) }
            setOnClickListener {
                MediaHelper.key(svc, key)
                postDelayed({ refreshMedia() }, 350)
            }
        }
        ctl.addView(btn(R.drawable.ic_prev, KeyEvent.KEYCODE_MEDIA_PREVIOUS), LinearLayout.LayoutParams(dp(34f), dp(34f)))
        playBtn = btn(R.drawable.ic_play, KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE)
        ctl.addView(playBtn, LinearLayout.LayoutParams(dp(38f), dp(38f)).apply { marginStart = dp(10f); marginEnd = dp(10f) })
        ctl.addView(btn(R.drawable.ic_next, KeyEvent.KEYCODE_MEDIA_NEXT), LinearLayout.LayoutParams(dp(34f), dp(34f)))
        c.addView(ctl, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f))
        return c
    }

    private fun refreshMedia() {
        artView?.let { v ->
            val bmp = MediaHelper.art(svc)
            if (bmp != null) { v.clearColorFilter(); v.setPadding(0, 0, 0, 0); v.setImageBitmap(bmp) }
            else { v.setImageResource(R.drawable.ic_note); v.setColorFilter(Color.WHITE); v.setPadding(dp(8f), dp(8f), dp(8f), dp(8f)) }
        }
        titleView?.text = MediaHelper.title(svc) ?: "Now Playing"
        playBtn?.setImageResource(if (MediaHelper.isPlaying(svc)) R.drawable.ic_pause else R.drawable.ic_play)
    }
}
