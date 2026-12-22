package com.smartedge.gestures.panel

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.media.AudioManager
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.provider.Settings
import android.view.KeyEvent

object MediaHelper {
    fun listenerEnabled(c: Context): Boolean {
        val list = Settings.Secure.getString(c.contentResolver, "enabled_notification_listeners") ?: return false
        val me = ComponentName(c, MediaListenerService::class.java).flattenToString()
        return list.split(':').any { it.equals(me, ignoreCase = true) }
    }

    /** Needs the notification-access permission; returns null without it. */
    fun controller(c: Context): MediaController? = try {
        val msm = c.getSystemService(Context.MEDIA_SESSION_SERVICE) as MediaSessionManager
        val all = msm.getActiveSessions(ComponentName(c, MediaListenerService::class.java))
        all.firstOrNull { it.playbackState?.state == PlaybackState.STATE_PLAYING } ?: all.firstOrNull()
    } catch (_: Throwable) { null }

    fun title(c: Context): String? = try {
        val m = controller(c)?.metadata
        val t = m?.getString(MediaMetadata.METADATA_KEY_TITLE)
        val a = m?.getString(MediaMetadata.METADATA_KEY_ARTIST)
        when { t.isNullOrBlank() -> null; a.isNullOrBlank() -> t; else -> "$t • $a" }
    } catch (_: Throwable) { null }

    /** Cover art of the current track (needs notification access). Apps expose it under different keys. */
    fun art(c: Context): Bitmap? = try {
        val m = controller(c)?.metadata
        m?.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART)
            ?: m?.getBitmap(MediaMetadata.METADATA_KEY_ART)
            ?: m?.getBitmap(MediaMetadata.METADATA_KEY_DISPLAY_ICON)
            ?: uriBitmap(c, m?.getString(MediaMetadata.METADATA_KEY_ALBUM_ART_URI)
                ?: m?.getString(MediaMetadata.METADATA_KEY_ART_URI)
                ?: m?.getString(MediaMetadata.METADATA_KEY_DISPLAY_ICON_URI))
    } catch (_: Throwable) { null }

    private fun uriBitmap(c: Context, uri: String?): Bitmap? {
        if (uri.isNullOrBlank()) return null
        return try {
            val u = Uri.parse(uri)
            if (u.scheme == "content" || u.scheme == "file")
                c.contentResolver.openInputStream(u)?.use { BitmapFactory.decodeStream(it) } else null
        } catch (_: Throwable) { null }
    }

    /** Opens the app that is playing the music. Returns false when we cannot tell which app it is. */
    fun openPlayer(c: Context): Boolean {
        val ctl = controller(c) ?: return false
        try {
            val pi = ctl.sessionActivity
            if (pi != null) { pi.send(); return true }
        } catch (_: Throwable) { /* fall through to the launch intent */ }
        return try {
            val i = c.packageManager.getLaunchIntentForPackage(ctl.packageName) ?: return false
            c.startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); true
        } catch (_: Throwable) { false }
    }

    fun isPlaying(c: Context): Boolean =
        controller(c)?.playbackState?.state == PlaybackState.STATE_PLAYING ||
            (c.getSystemService(Context.AUDIO_SERVICE) as AudioManager).isMusicActive

    /** Works without any permission: the system routes the key to the active media app. */
    fun key(c: Context, code: Int) {
        try {
            val am = c.getSystemService(Context.AUDIO_SERVICE) as AudioManager
            am.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, code))
            am.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_UP, code))
        } catch (_: Throwable) {}
    }
}
