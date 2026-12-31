package com.example.util

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import com.example.MainActivity

class PriorityReminderReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val eventId = intent.getIntExtra(EXTRA_EVENT_ID, 0)
        val eventTitle = intent.getStringExtra(EXTRA_EVENT_TITLE) ?: "Upcoming Deadline"
        val courseCode = intent.getStringExtra(EXTRA_COURSE_CODE) ?: ""
        val reminderText = intent.getStringExtra(EXTRA_REMINDER_TEXT) ?: "Deadline reminder"

        showNotification(context, eventId, eventTitle, courseCode, reminderText)
    }

    private fun showNotification(
        context: Context,
        eventId: Int,
        title: String,
        courseCode: String,
        reminderText: String
    ) {
        val notificationManager =
            context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

        val channelId = "priority_schedule_reminders"

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                channelId,
                "Priority Schedule Reminders",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Notifications for priority schedules (3d, 2d, 1d, 12h, 6h, 1h before deadline)"
                enableVibration(true)
            }
            notificationManager.createNotificationChannel(channel)
        }

        val launchIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }

        val pendingIntent = PendingIntent.getActivity(
            context,
            eventId,
            launchIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val courseBadge = if (courseCode.isNotBlank()) "[$courseCode] " else ""

        val notification = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(android.R.drawable.ic_popup_reminder)
            .setContentTitle("🚨 Priority Deadline Alert: $title")
            .setContentText("$courseBadge$reminderText")
            .setStyle(
                NotificationCompat.BigTextStyle()
                    .bigText("$courseBadge$title - $reminderText. Don't forget to submit/complete your schedule item on time!")
            )
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .build()

        val notificationId = eventId * 100 + (System.currentTimeMillis() % 100).toInt()
        notificationManager.notify(notificationId, notification)
    }

    companion object {
        const val EXTRA_EVENT_ID = "extra_event_id"
        const val EXTRA_EVENT_TITLE = "extra_event_title"
        const val EXTRA_COURSE_CODE = "extra_course_code"
        const val EXTRA_REMINDER_TEXT = "extra_reminder_text"
    }
}
