package com.example.alarms

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import com.example.data.local.LocalAlarmEntity
import com.example.notifications.CampusNotificationHelper

class AlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val alarmId = intent.getStringExtra("alarm_id") ?: return
        val title = intent.getStringExtra("alarm_title") ?: "Safety Alarm"
        val alarmType = intent.getStringExtra("alarm_type") ?: "Safety Check-In"
        val note = intent.getStringExtra("alarm_note") ?: ""
        val soundId = intent.getStringExtra("sound_id") ?: "shield_pulse"
        val soundUri = intent.getStringExtra("sound_uri")
        val vibrate = intent.getBooleanExtra("vibrate", true)
        val hour = intent.getIntExtra("hour", 21)
        val minute = intent.getIntExtra("minute", 0)
        val repeatDays = intent.getStringExtra("repeat_days") ?: ""

        CampusNotificationHelper.ensureChannels(context)
        CampusNotificationHelper.showAlarmNotification(
            context = context,
            alarmId = alarmId,
            title = "$alarmType: $title",
            body = note.ifBlank { "Scheduled CampusShield safety alarm triggered." },
            soundUri = soundUri
        )

        AlarmSoundPlayer.playPreview(context, soundId, soundUri)

        if (vibrate) {
            try {
                val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    (context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager)?.defaultVibrator
                } else {
                    @Suppress("DEPRECATION")
                    context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
                }
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    vibrator?.vibrate(VibrationEffect.createWaveform(longArrayOf(0, 350, 200, 350), -1))
                } else {
                    @Suppress("DEPRECATION")
                    vibrator?.vibrate(600L)
                }
            } catch (_: Exception) {
            }
        }

        // Reschedule if repeating
        if (repeatDays.isNotBlank()) {
            AlarmScheduler.scheduleAlarm(
                context,
                LocalAlarmEntity(
                    alarmId = alarmId,
                    userId = "",
                    title = title,
                    hour = hour,
                    minute = minute,
                    enabled = true,
                    repeatDaysCsv = repeatDays,
                    soundId = soundId,
                    soundLabel = soundId,
                    soundUri = soundUri,
                    vibrate = vibrate,
                    alarmType = alarmType,
                    note = note
                )
            )
        }
    }
}
