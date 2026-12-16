package com.rainclass.pro.core.service

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.media.RingtoneManager
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import com.rainclass.pro.core.model.ClassroomAlertTone
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin

/**
 * Synthesizes clean, pleasant custom quiz alert chimes in pure Kotlin via [AudioTrack]
 * so users can pick distinct alert tones and control exact volume without external assets.
 */
object ClassroomSoundPlayer {

    private const val SAMPLE_RATE = 44_100
    private val playbackScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    fun playAlert(
        context: Context,
        tone: ClassroomAlertTone,
        volume: Float,
        vibrate: Boolean = true,
    ) {
        val clampedVol = volume.coerceIn(0f, 1f)
        if (vibrate) {
            triggerQuizVibration(context)
        }
        if (clampedVol <= 0.01f) return

        playbackScope.launch {
            runCatching {
                when (tone) {
                    ClassroomAlertTone.SYSTEM_DEFAULT -> playSystemNotificationRingtone(context)
                    ClassroomAlertTone.CRYSTAL_CHIME -> playPcmNotes(
                        notes = listOf(
                            NoteSpec(freqHz = 1046.5, durationMs = 170, startDelayMs = 0),
                            NoteSpec(freqHz = 1318.5, durationMs = 190, startDelayMs = 130),
                            NoteSpec(freqHz = 1568.0, durationMs = 340, startDelayMs = 270),
                        ),
                        volume = clampedVol,
                        decayRate = 5.5,
                    )
                    ClassroomAlertTone.PULSE_RADAR -> playPcmNotes(
                        notes = listOf(
                            NoteSpec(freqHz = 880.0, durationMs = 120, startDelayMs = 0),
                            NoteSpec(freqHz = 1174.7, durationMs = 130, startDelayMs = 140),
                            NoteSpec(freqHz = 880.0, durationMs = 120, startDelayMs = 340),
                            NoteSpec(freqHz = 1396.9, durationMs = 240, startDelayMs = 480),
                        ),
                        volume = clampedVol,
                        decayRate = 4.2,
                    )
                    ClassroomAlertTone.SOFT_MARIMBA -> playPcmNotes(
                        notes = listOf(
                            NoteSpec(freqHz = 587.3, durationMs = 220, startDelayMs = 0),
                            NoteSpec(freqHz = 880.0, durationMs = 300, startDelayMs = 190),
                        ),
                        volume = clampedVol * 0.85f,
                        decayRate = 6.8,
                    )
                }
            }
        }
    }

    private fun playSystemNotificationRingtone(context: Context) {
        val uri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION) ?: return
        val ringtone = RingtoneManager.getRingtone(context.applicationContext, uri) ?: return
        ringtone.play()
    }

    private data class NoteSpec(
        val freqHz: Double,
        val durationMs: Int,
        val startDelayMs: Int,
    )

    private fun playPcmNotes(
        notes: List<NoteSpec>,
        volume: Float,
        decayRate: Double,
    ) {
        val totalMs = notes.maxOfOrNull { it.startDelayMs + it.durationMs } ?: return
        val totalSamples = (SAMPLE_RATE * totalMs) / 1000
        if (totalSamples <= 0) return

        val mix = DoubleArray(totalSamples)
        for (note in notes) {
            val startIdx = (SAMPLE_RATE * note.startDelayMs) / 1000
            val lenSamples = (SAMPLE_RATE * note.durationMs) / 1000
            val attackSamples = (SAMPLE_RATE * 10) / 1000
            for (i in 0 until lenSamples) {
                val idx = startIdx + i
                if (idx >= totalSamples) break
                val t = i.toDouble() / SAMPLE_RATE.toDouble()
                val attack = if (i < attackSamples) i.toDouble() / attackSamples.toDouble() else 1.0
                val env = attack * exp(-decayRate * t)
                val fundamental = sin(2.0 * PI * note.freqHz * t)
                val harmonic = 0.28 * sin(2.0 * PI * (note.freqHz * 2.0) * t)
                mix[idx] += (fundamental + harmonic) * env * 0.65
            }
        }

        val pcm = ShortArray(totalSamples) { idx ->
            val scaled = (mix[idx] * volume * Short.MAX_VALUE).coerceIn(
                Short.MIN_VALUE.toDouble(),
                Short.MAX_VALUE.toDouble(),
            )
            scaled.toInt().toShort()
        }

        val attrs = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_NOTIFICATION_EVENT)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()
        val format = AudioFormat.Builder()
            .setSampleRate(SAMPLE_RATE)
            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
            .build()

        val byteCount = pcm.size * 2
        val minBuf = AudioTrack.getMinBufferSize(
            SAMPLE_RATE,
            AudioFormat.CHANNEL_OUT_MONO,
            AudioFormat.ENCODING_PCM_16BIT,
        )
        val track = AudioTrack.Builder()
            .setAudioAttributes(attrs)
            .setAudioFormat(format)
            .setTransferMode(AudioTrack.MODE_STATIC)
            .setBufferSizeInBytes(maxOf(byteCount, minBuf))
            .build()

        try {
            track.write(pcm, 0, pcm.size)
            track.play()
            Thread.sleep(totalMs.toLong() + 120L)
        } finally {
            runCatching { track.stop() }
            runCatching { track.release() }
        }
    }

    @Suppress("DEPRECATION")
    private fun triggerQuizVibration(context: Context) {
        runCatching {
            val pattern = longArrayOf(0, 220, 120, 240, 120, 320)
            val effect = VibrationEffect.createWaveform(pattern, -1)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val vm = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
                vm?.defaultVibrator?.vibrate(effect)
            } else {
                val vibrator = context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
                vibrator?.vibrate(effect)
            }
        }
    }
}
