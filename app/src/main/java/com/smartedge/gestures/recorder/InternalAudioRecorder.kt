package com.smartedge.gestures.recorder

import android.annotation.SuppressLint
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioPlaybackCaptureConfiguration
import android.media.AudioRecord
import android.media.MediaCodec
import android.media.MediaCodecInfo
import android.media.MediaFormat
import android.media.MediaMuxer
import android.media.MediaRecorder
import android.media.projection.MediaProjection
import android.util.Log
import java.io.File
import java.nio.ByteOrder

/**
 * Captures the phone's internal (media) audio with AudioPlaybackCapture (Android 10+), optionally mixed with
 * the microphone, and encodes it to AAC in an .m4a file. The service later merges it with the screen video.
 * Needs the RECORD_AUDIO permission even for internal audio (an Android rule).
 */
@SuppressLint("MissingPermission")
class InternalAudioRecorder(
    private val projection: MediaProjection,
    private val out: File,
    private val media: Boolean,
    private val mic: Boolean,
) {
    private val rate = 44100
    private var thread: Thread? = null
    @Volatile private var running = false
    @Volatile var paused = false
    @Volatile var ok = false
        private set

    private var codec: MediaCodec? = null
    private var muxer: MediaMuxer? = null
    private var track = -1
    private var muxStarted = false
    private var totalFrames = 0L
    private val info = MediaCodec.BufferInfo()

    fun start() {
        running = true
        thread = Thread({ loop() }, "seg-audio").also { it.start() }
    }

    fun stop() {
        running = false
        try { thread?.join(4000) } catch (_: Throwable) {}
    }

    private fun loop() {
        var play: AudioRecord? = null
        var micRec: AudioRecord? = null
        try {
            val stereo = AudioFormat.Builder().setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                .setSampleRate(rate).setChannelMask(AudioFormat.CHANNEL_IN_STEREO).build()
            val minBuf = AudioRecord.getMinBufferSize(rate, AudioFormat.CHANNEL_IN_STEREO, AudioFormat.ENCODING_PCM_16BIT).coerceAtLeast(4096)
            if (media) {
                val cfg = AudioPlaybackCaptureConfiguration.Builder(projection)
                    .addMatchingUsage(AudioAttributes.USAGE_MEDIA)
                    .addMatchingUsage(AudioAttributes.USAGE_GAME)
                    .addMatchingUsage(AudioAttributes.USAGE_UNKNOWN)
                    .build()
                play = AudioRecord.Builder().setAudioFormat(stereo).setBufferSizeInBytes(minBuf * 4)
                    .setAudioPlaybackCaptureConfig(cfg).build()
            }
            if (mic) {
                micRec = AudioRecord(MediaRecorder.AudioSource.MIC, rate, AudioFormat.CHANNEL_IN_MONO,
                    AudioFormat.ENCODING_PCM_16BIT, minBuf * 2)
            }
            if (play == null && micRec == null) return

            val fmt = MediaFormat.createAudioFormat(MediaFormat.MIMETYPE_AUDIO_AAC, rate, 2).apply {
                setInteger(MediaFormat.KEY_AAC_PROFILE, MediaCodecInfo.CodecProfileLevel.AACObjectLC)
                setInteger(MediaFormat.KEY_BIT_RATE, 128_000)
                setInteger(MediaFormat.KEY_MAX_INPUT_SIZE, 16384)
            }
            val c = MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_AUDIO_AAC)
            c.configure(fmt, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE); c.start(); codec = c
            muxer = MediaMuxer(out.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)

            play?.startRecording(); micRec?.startRecording()

            val frames = 1024
            val pcm = ShortArray(frames * 2)
            val mono = ShortArray(frames)
            while (running) {
                java.util.Arrays.fill(pcm, 0.toShort())
                if (play != null) {
                    val n = play.read(pcm, 0, pcm.size)
                    if (n < 0) break
                }
                if (micRec != null) {
                    val n = micRec.read(mono, 0, mono.size)
                    if (n < 0) break
                    for (i in 0 until n) {
                        val v = mono[i].toInt()
                        pcm[2 * i] = (pcm[2 * i] + v).coerceIn(-32768, 32767).toShort()
                        pcm[2 * i + 1] = (pcm[2 * i + 1] + v).coerceIn(-32768, 32767).toShort()
                    }
                }
                if (paused) continue            // keep reading (no buffer overflow) but drop the audio
                feed(pcm, pcm.size)
                drain(false)
            }
            // end of stream
            val idx = c.dequeueInputBuffer(10_000)
            if (idx >= 0) c.queueInputBuffer(idx, 0, 0, totalFrames * 1_000_000L / rate, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
            drain(true)
            ok = muxStarted
        } catch (t: Throwable) {
            Log.e("InternalAudio", "failed", t)
        } finally {
            try { play?.stop() } catch (_: Throwable) {}
            try { micRec?.stop() } catch (_: Throwable) {}
            try { play?.release() } catch (_: Throwable) {}
            try { micRec?.release() } catch (_: Throwable) {}
            try { codec?.stop() } catch (_: Throwable) {}
            try { codec?.release() } catch (_: Throwable) {}
            try { if (muxStarted) muxer?.stop() } catch (_: Throwable) {}
            try { muxer?.release() } catch (_: Throwable) {}
        }
    }

    private fun feed(pcm: ShortArray, len: Int) {
        val c = codec ?: return
        val idx = c.dequeueInputBuffer(20_000)
        if (idx < 0) return
        val bb = c.getInputBuffer(idx) ?: return
        bb.clear(); bb.order(ByteOrder.LITTLE_ENDIAN)
        bb.asShortBuffer().put(pcm, 0, len)
        c.queueInputBuffer(idx, 0, len * 2, totalFrames * 1_000_000L / rate, 0)
        totalFrames += len / 2
    }

    private fun drain(eos: Boolean) {
        val c = codec ?: return
        var spins = 0
        while (true) {
            val i = c.dequeueOutputBuffer(info, if (eos) 10_000 else 0)
            when {
                i == MediaCodec.INFO_TRY_AGAIN_LATER -> { if (!eos || ++spins > 100) return }
                i == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                    track = muxer!!.addTrack(c.outputFormat); muxer!!.start(); muxStarted = true
                }
                i >= 0 -> {
                    val buf = c.getOutputBuffer(i)
                    if ((info.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG) != 0) info.size = 0
                    if (info.size > 0 && muxStarted && buf != null) {
                        buf.position(info.offset); buf.limit(info.offset + info.size)
                        muxer!!.writeSampleData(track, buf, info)
                    }
                    c.releaseOutputBuffer(i, false)
                    if ((info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) return
                }
            }
        }
    }
}
