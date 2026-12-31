package com.fchat.mobile.data

import android.content.Context
import android.hardware.Camera
import android.media.MediaRecorder
import android.os.Build
import android.view.Surface
import java.io.File

/** Records voice messages and round video notes with the device microphone and camera. */
internal class ChatRecorder(private val context: Context) {
    private var recorder: MediaRecorder? = null
    private var camera: Camera? = null
    private var file: File? = null
    private var startedAt = 0L
    private var accumulated = 0L

    val isRecording: Boolean get() = recorder != null
    var paused: Boolean = false
        private set

    val mimeType: String get() = "audio/mp4"

    fun startVoice(): Boolean {
        release()
        return try {
            val out = File(context.cacheDir, "voice_${System.currentTimeMillis()}.m4a")
            val r = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) MediaRecorder(context) else @Suppress("DEPRECATION") MediaRecorder()
            r.setAudioSource(MediaRecorder.AudioSource.MIC)
            r.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
            r.setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
            r.setAudioEncodingBitRate(64000)
            r.setAudioSamplingRate(44100)
            r.setOutputFile(out.absolutePath)
            r.prepare()
            r.start()
            recorder = r
            file = out
            startedAt = System.currentTimeMillis()
            accumulated = 0L
            paused = false
            true
        } catch (_: Exception) {
            release()
            false
        }
    }

    fun startVideoNote(surface: Surface?): Boolean {
        release()
        if (surface == null) return false
        return try {
            val out = File(context.cacheDir, "note_${System.currentTimeMillis()}.mp4")
            @Suppress("DEPRECATION")
            val cam = Camera.open(1)
            cam.setDisplayOrientation(90)
            cam.unlock()
            val r = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) MediaRecorder(context) else @Suppress("DEPRECATION") MediaRecorder()
            r.setCamera(cam)
            r.setPreviewDisplay(surface)
            r.setVideoSource(MediaRecorder.VideoSource.CAMERA)
            r.setAudioSource(MediaRecorder.AudioSource.MIC)
            r.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
            r.setVideoEncoder(MediaRecorder.VideoEncoder.H264)
            r.setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
            r.setVideoSize(480, 480)
            r.setVideoFrameRate(24)
            r.setVideoEncodingBitRate(700000)
            r.setOutputFile(out.absolutePath)
            r.prepare()
            r.start()
            camera = cam
            recorder = r
            file = out
            startedAt = System.currentTimeMillis()
            accumulated = 0L
            paused = false
            true
        } catch (_: Exception) {
            release()
            false
        }
    }

    fun pause() {
        val r = recorder ?: return
        if (paused) return
        runCatching { r.pause() }
        paused = true
        accumulated += System.currentTimeMillis() - startedAt
    }

    fun resume() {
        val r = recorder ?: return
        if (!paused) return
        runCatching { r.resume() }
        paused = false
        startedAt = System.currentTimeMillis()
    }

    fun elapsedMs(): Long = accumulated + if (recorder != null && !paused) System.currentTimeMillis() - startedAt else 0L

    /** Stops recording and returns the recorded bytes (or null on failure). */
    fun stop(): ByteArray? {
        val r = recorder
        val out = file
        return try {
            if (r != null) runCatching { r.stop() }
            r?.runCatching { release() }
            recorder = null
            releaseCamera()
            val bytes = out?.takeIf { it.exists() && it.length() > 0 }?.readBytes()
            out?.delete()
            file = null
            bytes
        } catch (_: Exception) {
            release()
            null
        }
    }

    fun cancel() {
        val r = recorder
        runCatching { if (r != null) { r.reset(); r.release() } }
        recorder = null
        releaseCamera()
        file?.delete()
        file = null
    }

    private fun releaseCamera() {
        val cam = camera
        camera = null
        if (cam != null) {
            runCatching { cam.lock() }
            runCatching { cam.release() }
        }
    }

    private fun release() {
        val r = recorder
        recorder = null
        runCatching { r?.reset() }
        runCatching { r?.release() }
        releaseCamera()
        file?.delete()
        file = null
        paused = false
    }
}
