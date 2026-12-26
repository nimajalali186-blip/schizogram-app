package com.schizogram.messenger.media

import android.content.Context
import android.media.MediaPlayer
import android.media.MediaRecorder
import android.os.Build
import android.util.Base64
import java.io.File

class VoiceRecorderPlayer(private val context: Context) {
    private var recorder: MediaRecorder? = null
    private var recordFile: File? = null
    private var recordStartMs: Long = 0L

    private var player: MediaPlayer? = null
    var currentlyPlayingId: String? = null
        private set

    fun startRecording(): Boolean {
        return try {
            stopRecording(cancel = true)
            val f = File(context.cacheDir, "voice_${System.currentTimeMillis()}.m4a")
            val r = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                MediaRecorder(context)
            } else {
                @Suppress("DEPRECATION")
                MediaRecorder()
            }
            r.setAudioSource(MediaRecorder.AudioSource.MIC)
            r.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
            r.setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
            r.setAudioEncodingBitRate(64000)
            r.setAudioSamplingRate(22050)
            r.setOutputFile(f.absolutePath)
            r.prepare()
            r.start()
            recorder = r
            recordFile = f
            recordStartMs = System.currentTimeMillis()
            true
        } catch (_: Exception) {
            stopRecording(cancel = true)
            false
        }
    }

    fun stopRecording(cancel: Boolean = false): Pair<String, Int>? {
        val r = recorder ?: return null
        val f = recordFile
        recorder = null
        recordFile = null
        val sec = (((System.currentTimeMillis() - recordStartMs) / 1000L).toInt()).coerceAtLeast(1)
        return try {
            r.stop()
            r.release()
            if (cancel || f == null || !f.exists()) {
                f?.delete()
                null
            } else {
                val b64 = Base64.encodeToString(f.readBytes(), Base64.NO_WRAP)
                f.delete()
                b64 to sec
            }
        } catch (_: Exception) {
            try { r.release() } catch (_: Exception) {}
            f?.delete()
            null
        }
    }

    fun togglePlay(msgId: String, base64Audio: String, onFinished: () -> Unit): Boolean {
        if (currentlyPlayingId == msgId) {
            stopPlayback()
            onFinished()
            return false
        }
        stopPlayback()
        if (base64Audio.isBlank()) {
            onFinished()
            return false
        }
        return try {
            val bytes = Base64.decode(base64Audio, Base64.NO_WRAP)
            val tmp = File(context.cacheDir, "play_$msgId.m4a")
            tmp.writeBytes(bytes)
            val mp = MediaPlayer().apply {
                setDataSource(tmp.absolutePath)
                prepare()
                setOnCompletionListener {
                    stopPlayback()
                    onFinished()
                }
                start()
            }
            player = mp
            currentlyPlayingId = msgId
            true
        } catch (_: Exception) {
            stopPlayback()
            onFinished()
            false
        }
    }

    fun stopPlayback() {
        try {
            player?.stop()
            player?.release()
        } catch (_: Exception) {}
        player = null
        currentlyPlayingId = null
    }
}
