package com.example.alarms

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import android.util.Log
import com.example.data.local.LocalAlarmEntity
import java.util.Calendar

object AlarmScheduler {
    private const val TAG = "AlarmScheduler"

    fun scheduleAlarm(context: Context, alarm: LocalAlarmEntity) {
        if (!alarm.enabled) {
            cancelAlarm(context, alarm.alarmId)
            return
        }
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val triggerTimeMs = computeNextTriggerTimeMs(alarm.hour, alarm.minute, alarm.repeatDaysCsv)
        val pendingIntent = buildPendingIntent(context, alarm)

        try {
            val canExact = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                alarmManager.canScheduleExactAlarms()
            } else {
                true
            }
            if (canExact) {
                alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerTimeMs, pendingIntent)
            } else {
                alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerTimeMs, pendingIntent)
            }
            Log.d(TAG, "Scheduled alarm ${alarm.title} (${alarm.alarmId}) for $triggerTimeMs")
        } catch (e: SecurityException) {
            Log.w(TAG, "Exact alarm permission denied, using inexact alarm: ${e.message}")
            alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerTimeMs, pendingIntent)
        }
    }

    fun cancelAlarm(context: Context, alarmId: String) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val intent = Intent(context, AlarmReceiver::class.java).apply {
            action = "com.example.ACTION_SAFETY_ALARM"
        }
        val pi = PendingIntent.getBroadcast(
            context,
            alarmId.hashCode(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        alarmManager.cancel(pi)
    }

    private fun buildPendingIntent(context: Context, alarm: LocalAlarmEntity): PendingIntent {
        val intent = Intent(context, AlarmReceiver::class.java).apply {
            action = "com.example.ACTION_SAFETY_ALARM"
            putExtra("alarm_id", alarm.alarmId)
            putExtra("alarm_title", alarm.title)
            putExtra("alarm_type", alarm.alarmType)
            putExtra("alarm_note", alarm.note)
            putExtra("sound_id", alarm.soundId)
            putExtra("sound_uri", alarm.soundUri)
            putExtra("vibrate", alarm.vibrate)
            putExtra("hour", alarm.hour)
            putExtra("minute", alarm.minute)
            putExtra("repeat_days", alarm.repeatDaysCsv)
        }
        return PendingIntent.getBroadcast(
            context,
            alarm.alarmId.hashCode(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    fun computeNextTriggerTimeMs(hour: Int, minute: Int, repeatDaysCsv: String): Long {
        val now = Calendar.getInstance()
        val target = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, hour)
            set(Calendar.MINUTE, minute)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }

        val days = repeatDaysCsv.split(",").map { it.trim() }.filter { it.isNotEmpty() }
        if (days.isEmpty()) {
            if (target.timeInMillis <= now.timeInMillis) {
                target.add(Calendar.DAY_OF_YEAR, 1)
            }
            return target.timeInMillis
        }

        val allowedDays = days.mapNotNull { dayCodeToCalendarDay(it) }.toSet()
        for (offset in 0..7) {
            val candidate = (target.clone() as Calendar).apply {
                add(Calendar.DAY_OF_YEAR, offset)
            }
            val dow = candidate.get(Calendar.DAY_OF_WEEK)
            if (dow in allowedDays && candidate.timeInMillis > now.timeInMillis) {
                return candidate.timeInMillis
            }
        }
        target.add(Calendar.DAY_OF_YEAR, 1)
        return target.timeInMillis
    }

    private fun dayCodeToCalendarDay(code: String): Int? = when (code.uppercase()) {
        "SUN" -> Calendar.SUNDAY
        "MON" -> Calendar.MONDAY
        "TUE" -> Calendar.TUESDAY
        "WED" -> Calendar.WEDNESDAY
        "THU" -> Calendar.THURSDAY
        "FRI" -> Calendar.FRIDAY
        "SAT" -> Calendar.SATURDAY
        else -> null
    }
}
