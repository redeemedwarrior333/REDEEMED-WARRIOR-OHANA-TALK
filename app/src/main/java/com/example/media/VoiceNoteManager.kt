package com.example.media

import android.content.Context
import android.media.MediaPlayer
import android.media.MediaRecorder
import android.os.Build
import android.util.Log
import java.io.File

private const val TAG = "VoiceNoteManager"

class VoiceNoteManager(private val context: Context) {
    private var recorder: MediaRecorder? = null
    private var player: MediaPlayer? = null
    private var currentOutputFile: File? = null
    private var recordStartTimeMs: Long = 0L

    fun startRecording(): Result<File> {
        return try {
            stopRecordingInternal()
            val dir = File(context.cacheDir, "voice_notes").apply { mkdirs() }
            val outFile = File(dir, "ohana_voice_${System.currentTimeMillis()}.m4a")
            val mediaRecorder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                MediaRecorder(context)
            } else {
                @Suppress("DEPRECATION")
                MediaRecorder()
            }
            mediaRecorder.apply {
                setAudioSource(MediaRecorder.AudioSource.MIC)
                setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
                setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
                setAudioEncodingBitRate(96000)
                setAudioSamplingRate(44100)
                setOutputFile(outFile.absolutePath)
                prepare()
                start()
            }
            recorder = mediaRecorder
            currentOutputFile = outFile
            recordStartTimeMs = System.currentTimeMillis()
            Result.success(outFile)
        } catch (e: Exception) {
            Log.e(TAG, "Failed to start voice recording", e)
            stopRecordingInternal()
            Result.failure(e)
        }
    }

    fun stopRecording(): Pair<File?, Long> {
        val elapsedSec = ((System.currentTimeMillis() - recordStartTimeMs) / 1000L).coerceAtLeast(1L)
        val file = currentOutputFile
        stopRecordingInternal()
        return file to elapsedSec
    }

    private fun stopRecordingInternal() {
        try {
            recorder?.apply {
                stop()
                release()
            }
        } catch (_: Exception) {
            try {
                recorder?.release()
            } catch (_: Exception) {
            }
        } finally {
            recorder = null
        }
    }

    fun playAudio(path: String, onComplete: () -> Unit, onError: (String) -> Unit) {
        try {
            stopPlayback()
            val mediaPlayer = MediaPlayer().apply {
                setDataSource(path)
                setOnCompletionListener {
                    stopPlayback()
                    onComplete()
                }
                setOnErrorListener { _, _, _ ->
                    stopPlayback()
                    onError("Unable to play voice note.")
                    true
                }
                prepare()
                start()
            }
            player = mediaPlayer
        } catch (e: Exception) {
            Log.e(TAG, "Failed to play voice note", e)
            onError(e.localizedMessage ?: "Audio playback failed.")
        }
    }

    fun stopPlayback() {
        try {
            player?.apply {
                if (isPlaying) stop()
                release()
            }
        } catch (_: Exception) {
        } finally {
            player = null
        }
    }

    fun release() {
        stopRecordingInternal()
        stopPlayback()
    }
}
