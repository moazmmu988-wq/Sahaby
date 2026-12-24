package com.moaz.sahaby

import android.content.Context
import android.media.MediaPlayer
import android.media.MediaRecorder
import android.os.Build
import android.util.Base64
import java.io.File

class VoiceRecorder(private val ctx: Context) {
    private var recorder: MediaRecorder? = null
    private var outFile: File? = null

    @Suppress("DEPRECATION")
    fun start(): Boolean {
        return try {
            val f = File(ctx.cacheDir, "voice_" + System.currentTimeMillis() + ".m4a")
            val r: MediaRecorder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                MediaRecorder(ctx)
            } else {
                MediaRecorder()
            }
            r.setAudioSource(MediaRecorder.AudioSource.MIC)
            r.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
            r.setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
            r.setAudioSamplingRate(22050)
            r.setAudioEncodingBitRate(32000)
            r.setMaxDuration(30000)
            r.setOutputFile(f.absolutePath)
            r.prepare()
            r.start()
            recorder = r
            outFile = f
            true
        } catch (e: Exception) {
            releaseQuiet()
            false
        }
    }

    fun stop(): File? {
        val r = recorder
        val f = outFile
        if (r != null) {
            try {
                r.stop()
            } catch (e: Exception) {
            }
            try {
                r.release()
            } catch (e: Exception) {
            }
        }
        recorder = null
        outFile = null
        if (f == null || !f.exists() || f.length() < 1000L) {
            if (f != null) f.delete()
            return null
        }
        return f
    }

    private fun releaseQuiet() {
        try {
            recorder?.release()
        } catch (e: Exception) {
        }
        recorder = null
        outFile = null
    }
}

class VoicePlayer(private val ctx: Context) {
    private var player: MediaPlayer? = null
    private var current: File? = null

    fun play(base64Data: String, onDone: () -> Unit) {
        stop()
        try {
            val bytes = Base64.decode(base64Data, Base64.NO_WRAP)
            val f = File(ctx.cacheDir, "play_" + System.currentTimeMillis() + ".m4a")
            f.writeBytes(bytes)
            val mp = MediaPlayer()
            mp.setDataSource(f.absolutePath)
            mp.setOnCompletionListener {
                stop()
                onDone()
            }
            mp.prepare()
            mp.start()
            player = mp
            current = f
        } catch (e: Exception) {
            onDone()
        }
    }

    fun stop() {
        try {
            player?.stop()
        } catch (e: Exception) {
        }
        try {
            player?.release()
        } catch (e: Exception) {
        }
        player = null
        current?.delete()
        current = null
    }
}
