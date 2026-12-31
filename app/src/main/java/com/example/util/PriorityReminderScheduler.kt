package com.example.util

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import com.example.data.model.EventEntity
import java.util.Calendar

object PriorityReminderScheduler {

    data class ReminderCheckpoint(
        val index: Int,
        val label: String,
        val offsetMillis: Long
    )

    // Checkpoints:
    // Everyday from 3 days before (3 days, 2 days, 1 day)
    // plus 12 hours, 6 hours, 1 hour before scheduled deadline
    private val CHECKPOINTS = listOf(
        ReminderCheckpoint(0, "3 days before deadline", 3 * 24 * 60 * 60 * 1000L),
        ReminderCheckpoint(1, "2 days before deadline", 2 * 24 * 60 * 60 * 1000L),
        ReminderCheckpoint(2, "1 day before deadline", 1 * 24 * 60 * 60 * 1000L),
        ReminderCheckpoint(3, "12 hours before deadline", 12 * 60 * 60 * 1000L),
        ReminderCheckpoint(4, "6 hours before deadline", 6 * 60 * 60 * 1000L),
        ReminderCheckpoint(5, "1 hour before deadline", 1 * 60 * 60 * 1000L)
    )

    fun calculateDeadlineMillis(event: EventEntity): Long {
        val cal = Calendar.getInstance().apply {
            timeInMillis = event.dateMillis
        }

        var hour = 23
        var min = 59

        if (event.startTime.isNotBlank()) {
            val parts = event.startTime.trim().split(":")
            if (parts.isNotEmpty()) {
                val parsedHour = parts[0].toIntOrNull()
                if (parsedHour != null) hour = parsedHour
            }
            if (parts.size > 1) {
                val cleanMin = parts[1].replace(Regex("[^0-9]"), "")
                val parsedMin = cleanMin.toIntOrNull()
                if (parsedMin != null) min = parsedMin
            }
        }

        cal.set(Calendar.HOUR_OF_DAY, hour)
        cal.set(Calendar.MINUTE, min)
        cal.set(Calendar.SECOND, 0)
        cal.set(Calendar.MILLISECOND, 0)

        return cal.timeInMillis
    }

    fun schedulePriorityReminders(context: Context, event: EventEntity) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val deadlineMillis = calculateDeadlineMillis(event)
        val now = System.currentTimeMillis()

        CHECKPOINTS.forEach { cp ->
            val triggerTime = deadlineMillis - cp.offsetMillis
            val requestCode = generateRequestCode(event.id, cp.index)

            val intent = Intent(context, PriorityReminderReceiver::class.java).apply {
                putExtra(PriorityReminderReceiver.EXTRA_EVENT_ID, event.id)
                putExtra(PriorityReminderReceiver.EXTRA_EVENT_TITLE, event.title)
                putExtra(PriorityReminderReceiver.EXTRA_COURSE_CODE, event.courseCode)
                putExtra(PriorityReminderReceiver.EXTRA_REMINDER_TEXT, cp.label)
            }

            val pendingIntent = PendingIntent.getBroadcast(
                context,
                requestCode,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

            if (triggerTime > now) {
                try {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                        if (alarmManager.canScheduleExactAlarms()) {
                            alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerTime, pendingIntent)
                        } else {
                            alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerTime, pendingIntent)
                        }
                    } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                        alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerTime, pendingIntent)
                    } else {
                        alarmManager.set(AlarmManager.RTC_WAKEUP, triggerTime, pendingIntent)
                    }
                } catch (e: Exception) {
                    e.printStackTrace()
                }
            } else {
                alarmManager.cancel(pendingIntent)
            }
        }
    }

    fun cancelPriorityReminders(context: Context, eventId: Int) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return

        CHECKPOINTS.forEach { cp ->
            val requestCode = generateRequestCode(eventId, cp.index)
            val intent = Intent(context, PriorityReminderReceiver::class.java)
            val pendingIntent = PendingIntent.getBroadcast(
                context,
                requestCode,
                intent,
                PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
            )
            if (pendingIntent != null) {
                alarmManager.cancel(pendingIntent)
                pendingIntent.cancel()
            }
        }
    }

    private fun generateRequestCode(eventId: Int, checkpointIndex: Int): Int {
        return eventId * 10 + checkpointIndex
    }
}
