package com.smartedge.gestures.recorder

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.hardware.display.DisplayManager
import android.hardware.display.VirtualDisplay
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMuxer
import android.media.MediaRecorder
import android.media.projection.MediaProjection
import android.media.projection.MediaProjectionManager
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.ParcelFileDescriptor
import android.provider.MediaStore
import android.util.DisplayMetrics
import android.util.Log
import android.view.WindowManager
import androidx.core.app.NotificationCompat
import com.smartedge.gestures.Haptics
import com.smartedge.gestures.R
import com.smartedge.gestures.data.SettingsStore
import java.io.File
import java.nio.ByteBuffer

/**
 * Foreground service that owns the MediaProjection session. It is started ONLY after the user accepted the
 * system consent dialog (see RecordSetupActivity).
 *
 * Audio modes (EXTRA_AUDIO): none | mic | media | media_mic.
 *  - none / mic : MediaRecorder writes the final file directly.
 *  - media / media_mic (Android 10+): video goes to a temp file, internal audio (optionally mixed with the
 *    mic) is captured by [InternalAudioRecorder] to a temp .m4a, and both are merged on stop.
 */
class ScreenRecorderService : Service() {

    companion object {
        const val ACTION_START = "com.smartedge.gestures.REC_START"
        const val ACTION_STOP = "com.smartedge.gestures.REC_STOP"
        const val ACTION_PAUSE = "com.smartedge.gestures.REC_PAUSE"
        const val ACTION_RESUME = "com.smartedge.gestures.REC_RESUME"

        const val EXTRA_RESULT_CODE = "resultCode"
        const val EXTRA_DATA = "data"
        const val EXTRA_AUDIO = "audio"       // none | mic | media | media_mic
        const val EXTRA_HEIGHT = "height"     // target height in px (0 = native)
        const val EXTRA_FPS = "fps"
        const val EXTRA_BITRATE = "bitrate"

        private const val CHANNEL = "recording"
        private const val NOTIF_ID = 4711
        private const val TAG = "ScreenRecorder"

        @Volatile var isRecording = false
            private set
    }

    private var projection: MediaProjection? = null
    private var recorder: MediaRecorder? = null
    private var display: VirtualDisplay? = null
    private var pfd: ParcelFileDescriptor? = null
    private var outUri: Uri? = null
    private var outFile: File? = null
    private var tempVideo: File? = null
    private var tempAudio: File? = null
    private var audioRec: InternalAudioRecorder? = null
    private var floating: FloatingStop? = null
    private var paused = false
    private var fgType = 0
    private val ui = Handler(Looper.getMainLooper())

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_START -> start(intent)
            ACTION_STOP -> stopAndSave()
            ACTION_PAUSE -> pause()
            ACTION_RESUME -> resume()
        }
        return START_NOT_STICKY
    }

    private fun hasMic() = checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED

    private fun start(i: Intent) {
        if (isRecording) return
        var audio = i.getStringExtra(EXTRA_AUDIO) ?: "none"
        if (audio != "none" && !hasMic()) audio = "none"                    // every mode needs RECORD_AUDIO
        if ((audio == "media" || audio == "media_mic") && Build.VERSION.SDK_INT < 29) audio = if (audio == "media_mic") "mic" else "none"
        val useMic = (audio == "mic" || audio == "media_mic")
        val internalAudio = (audio == "media" || audio == "media_mic")

        fgType = if (Build.VERSION.SDK_INT >= 30 && useMic)
            ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION or ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE
        else if (Build.VERSION.SDK_INT >= 29) ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION else 0
        showNotification()

        try {
            val mpm = getSystemService(Context.MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
            val data = i.getParcelableExtra<Intent>(EXTRA_DATA) ?: return fail("no consent data")
            val proj = mpm.getMediaProjection(i.getIntExtra(EXTRA_RESULT_CODE, 0), data)
            projection = proj
            // Android 14+ requires a callback before createVirtualDisplay
            proj.registerCallback(object : MediaProjection.Callback() {
                override fun onStop() { ui.post { stopAndSave() } }
            }, ui)

            val metrics = DisplayMetrics()
            @Suppress("DEPRECATION")
            (getSystemService(WINDOW_SERVICE) as WindowManager).defaultDisplay.getRealMetrics(metrics)
            val targetH = i.getIntExtra(EXTRA_HEIGHT, 0).takeIf { it > 0 } ?: metrics.heightPixels
            val scale = targetH.toFloat() / metrics.heightPixels
            val w = ((metrics.widthPixels * scale).toInt() / 2) * 2
            val h = (targetH / 2) * 2

            val r = if (Build.VERSION.SDK_INT >= 31) MediaRecorder(this) else @Suppress("DEPRECATION") MediaRecorder()
            if (useMic && !internalAudio) r.setAudioSource(MediaRecorder.AudioSource.MIC)
            r.setVideoSource(MediaRecorder.VideoSource.SURFACE)
            r.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
            r.setVideoEncoder(MediaRecorder.VideoEncoder.H264)
            if (useMic && !internalAudio) r.setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
            r.setVideoSize(w, h)
            r.setVideoFrameRate(i.getIntExtra(EXTRA_FPS, 30))
            r.setVideoEncodingBitRate(i.getIntExtra(EXTRA_BITRATE, 8_000_000))

            val stamp = System.currentTimeMillis()
            if (internalAudio) {
                tempVideo = File(cacheDir, "v_$stamp.mp4").also { r.setOutputFile(it.absolutePath) }
                tempAudio = File(cacheDir, "a_$stamp.m4a")
            } else {
                openOutput(r, stamp)
            }
            r.prepare()

            display = proj.createVirtualDisplay(
                "SmartEdgeRec", w, h, metrics.densityDpi,
                DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR, r.surface, null, null
            )
            r.start()
            recorder = r
            if (internalAudio) {
                audioRec = InternalAudioRecorder(proj, tempAudio!!, media = true, mic = useMic).also { it.start() }
            }
            isRecording = true
            val cfg = SettingsStore.load(this).rec
            if (cfg.vibStart) Haptics.buzz(this, 40)
            if (cfg.floatStop) {
                floating = FloatingStop(this, onStop = { stopAndSave() }, onPauseToggle = { if (paused) resume() else pause() })
                if (floating?.show() != true) floating = null
            }
        } catch (t: Throwable) {          // never crash; also release everything
            Log.e(TAG, "start failed", t)
            fail(t.message ?: "error")
        }
    }

    /** API 29+: MediaStore (no permission). Older: app-specific external dir (no permission). */
    private fun openOutput(r: MediaRecorder, stamp: Long) {
        val name = "SmartEdge_$stamp.mp4"
        if (Build.VERSION.SDK_INT >= 29) {
            outUri = newMediaStoreEntry(name)
            pfd = contentResolver.openFileDescriptor(outUri!!, "w")
            r.setOutputFile(pfd!!.fileDescriptor)
        } else {
            val dir = getExternalFilesDir(Environment.DIRECTORY_MOVIES) ?: filesDir
            dir.mkdirs()
            outFile = File(dir, name)
            r.setOutputFile(outFile!!.absolutePath)
        }
    }

    private fun newMediaStoreEntry(name: String): Uri? {
        val v = ContentValues().apply {
            put(MediaStore.Video.Media.DISPLAY_NAME, name)
            put(MediaStore.Video.Media.MIME_TYPE, "video/mp4")
            put(MediaStore.Video.Media.RELATIVE_PATH, Environment.DIRECTORY_MOVIES + "/SmartEdge")
            put(MediaStore.Video.Media.IS_PENDING, 1)
        }
        return contentResolver.insert(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, v)
    }

    private fun pause() {
        if (isRecording && !paused) {
            try { recorder?.pause() } catch (_: Throwable) {}
            audioRec?.paused = true
            paused = true; floating?.setPaused(true); showNotification()
        }
    }

    private fun resume() {
        if (isRecording && paused) {
            try { recorder?.resume() } catch (_: Throwable) {}
            audioRec?.paused = false
            paused = false; floating?.setPaused(false); showNotification()
        }
    }

    private fun stopAndSave() {
        if (!isRecording) { stopSelf(); return }
        isRecording = false
        floating?.hide(); floating = null
        val cfg = SettingsStore.load(this).rec
        if (cfg.vibStop) Haptics.buzz(this, 40)

        // finish on a worker thread: stopping encoders and merging can take a moment
        val ar = audioRec; val rec = recorder; val tv = tempVideo; val ta = tempAudio
        val disp = display; val proj = projection; val fd = pfd
        val uri0 = outUri; val file0 = outFile
        audioRec = null; recorder = null; display = null; projection = null; pfd = null
        Thread {
            var uri = uri0
            var path: String? = file0?.absolutePath
            try { ar?.stop() } catch (_: Throwable) {}
            try { rec?.stop() } catch (t: Throwable) { Log.w(TAG, "stop: ${t.message}") }
            try { disp?.release() } catch (_: Throwable) {}
            try { rec?.release() } catch (_: Throwable) {}
            try { proj?.stop() } catch (_: Throwable) {}
            try { fd?.close() } catch (_: Throwable) {}

            if (tv != null) {                                   // media-audio mode: merge video + audio
                try {
                    val name = "SmartEdge_${System.currentTimeMillis()}.mp4"
                    val audioOk = ar?.ok == true && ta != null && ta.exists() && ta.length() > 0
                    if (Build.VERSION.SDK_INT >= 29) {
                        uri = newMediaStoreEntry(name)
                        contentResolver.openFileDescriptor(uri!!, "w")!!.use { out ->
                            if (audioOk) merge(tv, ta!!, out) else tv.inputStream().use { i -> java.io.FileOutputStream(out.fileDescriptor).use { o -> i.copyTo(o) } }
                        }
                    } else {
                        val dir = getExternalFilesDir(Environment.DIRECTORY_MOVIES) ?: filesDir
                        dir.mkdirs(); val f = File(dir, name); path = f.absolutePath
                        tv.copyTo(f, overwrite = true)
                    }
                } catch (t: Throwable) {
                    Log.e(TAG, "merge failed", t)
                    uri?.let { try { contentResolver.delete(it, null, null) } catch (_: Throwable) {} }
                    uri = null
                } finally {
                    tv.delete(); ta?.delete()
                }
            }
            if (Build.VERSION.SDK_INT >= 29 && uri != null) {
                try {
                    contentResolver.update(uri!!, ContentValues().apply { put(MediaStore.Video.Media.IS_PENDING, 0) }, null, null)
                } catch (_: Throwable) {}
            }
            ui.post {
                sendBroadcast(Intent(Recordings.ACTION_SAVED).setPackage(packageName)
                    .putExtra("uri", uri?.toString() ?: path))
                stopForeground(true)
                stopSelf()
            }
        }.start()
    }

    /** Copies the video track and the audio track into one MP4. */
    private fun merge(video: File, audio: File, out: ParcelFileDescriptor) {
        val muxer = MediaMuxer(out.fileDescriptor, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
        val vx = MediaExtractor().apply { setDataSource(video.absolutePath) }
        val ax = MediaExtractor().apply { setDataSource(audio.absolutePath) }
        try {
            val vi = firstTrack(vx, "video/"); val ai = firstTrack(ax, "audio/")
            vx.selectTrack(vi); ax.selectTrack(ai)
            val vt = muxer.addTrack(vx.getTrackFormat(vi))
            val at = muxer.addTrack(ax.getTrackFormat(ai))
            muxer.start()
            copyTrack(vx, muxer, vt)
            copyTrack(ax, muxer, at)
            muxer.stop()
        } finally {
            try { vx.release() } catch (_: Throwable) {}
            try { ax.release() } catch (_: Throwable) {}
            try { muxer.release() } catch (_: Throwable) {}
        }
    }

    private fun firstTrack(ex: MediaExtractor, prefix: String): Int {
        for (i in 0 until ex.trackCount) {
            if (ex.getTrackFormat(i).getString(MediaFormat.KEY_MIME)?.startsWith(prefix) == true) return i
        }
        throw IllegalStateException("no $prefix track")
    }

    private fun copyTrack(ex: MediaExtractor, muxer: MediaMuxer, track: Int) {
        val buf = ByteBuffer.allocate(1 shl 20)
        val info = MediaCodec.BufferInfo()
        while (true) {
            buf.clear()
            val n = ex.readSampleData(buf, 0)
            if (n < 0) break
            val flags = if ((ex.sampleFlags and MediaExtractor.SAMPLE_FLAG_SYNC) != 0) MediaCodec.BUFFER_FLAG_KEY_FRAME else 0
            info.set(0, n, ex.sampleTime, flags)
            muxer.writeSampleData(track, buf, info)
            ex.advance()
        }
    }

    private fun fail(msg: String) {
        Log.e(TAG, msg)
        isRecording = false
        floating?.hide(); floating = null
        try { audioRec?.stop() } catch (_: Throwable) {}
        try { display?.release() } catch (_: Throwable) {}
        try { recorder?.release() } catch (_: Throwable) {}
        try { projection?.stop() } catch (_: Throwable) {}
        try { pfd?.close() } catch (_: Throwable) {}
        outUri?.let { try { contentResolver.delete(it, null, null) } catch (_: Throwable) {} }
        tempVideo?.delete(); tempAudio?.delete()
        display = null; recorder = null; projection = null; pfd = null; audioRec = null
        stopForeground(true)
        stopSelf()
    }

    override fun onDestroy() {
        floating?.hide()
        if (isRecording) { isRecording = false; try { recorder?.release() } catch (_: Throwable) {}; try { projection?.stop() } catch (_: Throwable) {} }
        super.onDestroy()
    }

    private fun showNotification() {
        val nm = getSystemService(NOTIFICATION_SERVICE) as NotificationManager
        if (Build.VERSION.SDK_INT >= 26) {
            nm.createNotificationChannel(NotificationChannel(CHANNEL, getString(R.string.notif_channel), NotificationManager.IMPORTANCE_LOW))
        }
        fun act(a: String, code: Int): PendingIntent =
            PendingIntent.getService(this, code, Intent(this, ScreenRecorderService::class.java).setAction(a), PendingIntent.FLAG_IMMUTABLE)
        val b = NotificationCompat.Builder(this, CHANNEL)
            .setSmallIcon(R.drawable.ic_recdot)
            .setContentTitle(getString(R.string.notif_recording))
            .setContentText(getString(if (paused) R.string.notif_paused else R.string.notif_tap_hint))
            .setColor(0xFFE5484D.toInt())
            .setColorized(true)
            .setOngoing(true)
            .setUsesChronometer(!paused)
            .setWhen(System.currentTimeMillis())
            .setCategory(Notification.CATEGORY_SERVICE)
            .addAction(R.drawable.ic_stop, getString(R.string.notif_stop), act(ACTION_STOP, 1))
            .addAction(
                if (paused) R.drawable.ic_play else R.drawable.ic_pause,
                getString(if (paused) R.string.notif_resume else R.string.notif_pause),
                act(if (paused) ACTION_RESUME else ACTION_PAUSE, 2)
            )
        val n = b.build()
        if (Build.VERSION.SDK_INT >= 29 && fgType != 0) startForeground(NOTIF_ID, n, fgType) else startForeground(NOTIF_ID, n)
    }
}
