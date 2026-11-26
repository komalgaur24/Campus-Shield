package com.example.alarms

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.Ringtone
import android.media.RingtoneManager
import android.media.ToneGenerator
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.util.Log

object AlarmSoundPlayer {
    private var activeRingtone: Ringtone? = null
    private var activeToneGenerator: ToneGenerator? = null
    private val mainHandler = Handler(Looper.getMainLooper())
    private var stopRunnable: Runnable? = null

    fun playPreview(context: Context, soundId: String, soundUri: String?) {
        stop()
        try {
            if (!soundUri.isNullOrBlank()) {
                val uri = Uri.parse(soundUri)
                val ringtone = RingtoneManager.getRingtone(context, uri)
                if (ringtone != null) {
                    ringtone.audioAttributes = AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_ALARM)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build()
                    ringtone.play()
                    activeRingtone = ringtone
                    scheduleStop(3500L)
                    return
                }
            }

            if (soundId == "system_default") {
                val defaultUri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
                    ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
                val ringtone = RingtoneManager.getRingtone(context, defaultUri)
                ringtone?.play()
                activeRingtone = ringtone
                scheduleStop(3500L)
                return
            }

            val toneType = when (soundId) {
                "shield_pulse" -> ToneGenerator.TONE_PROP_BEEP2
                "amber_chime" -> ToneGenerator.TONE_PROP_ACK
                "campus_siren" -> ToneGenerator.TONE_SUP_RINGTONE
                "calm_beacon" -> ToneGenerator.TONE_PROP_BEEP
                else -> ToneGenerator.TONE_PROP_BEEP2
            }
            val tg = ToneGenerator(AudioManager.STREAM_ALARM, 85)
            tg.startTone(toneType, 1800)
            activeToneGenerator = tg
            scheduleStop(2000L)
        } catch (e: Exception) {
            Log.w("AlarmSoundPlayer", "Failed to play sound preview: ${e.message}")
        }
    }

    private fun scheduleStop(delayMs: Long) {
        stopRunnable?.let { mainHandler.removeCallbacks(it) }
        val r = Runnable { stop() }
        stopRunnable = r
        mainHandler.postDelayed(r, delayMs)
    }

    fun stop() {
        stopRunnable?.let { mainHandler.removeCallbacks(it) }
        stopRunnable = null
        try {
            activeRingtone?.stop()
        } catch (_: Exception) {
        }
        activeRingtone = null
        try {
            activeToneGenerator?.stopTone()
            activeToneGenerator?.release()
        } catch (_: Exception) {
        }
        activeToneGenerator = null
    }
}
