package com.example.util

import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import com.example.data.model.EventEntity
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone

object ICSExportUtility {

    fun generateICSContent(events: List<EventEntity>): String {
        val sb = StringBuilder()
        sb.append("BEGIN:VCALENDAR\r\n")
        sb.append("VERSION:2.0\r\n")
        sb.append("PRODID:-//SemesterSync App//Academic Schedule Export//EN\r\n")
        sb.append("CALSCALE:GREGORIAN\r\n")
        sb.append("METHOD:PUBLISH\r\n")
        sb.append("X-WR-CALNAME:SemesterSync Schedule\r\n")

        val utcFormat = SimpleDateFormat("yyyyMMdd'T'HHmmss'Z'", Locale.US).apply {
            timeZone = TimeZone.getTimeZone("UTC")
        }

        val dateOnlyFormat = SimpleDateFormat("yyyy-MM-dd", Locale.US)

        for (event in events) {
            sb.append("BEGIN:VEVENT\r\n")
            sb.append("UID:semestersync-${event.id}-${event.dateMillis}@app.com\r\n")
            sb.append("SUMMARY:${escapeICS(event.title + if (event.courseCode.isNotBlank()) " [${event.courseCode}]" else "")}\r\n")
            
            val desc = buildString {
                if (event.courseCode.isNotBlank()) append("Course: ${event.courseCode}\n")
                append("Category: ${event.category.label}\n")
                if (event.priority.isNotBlank()) append("Priority: ${event.priority}\n")
                if (event.notes.isNotBlank()) append("Notes: ${event.notes}\n")
            }
            sb.append("DESCRIPTION:${escapeICS(desc)}\r\n")

            if (event.location.isNotBlank()) {
                sb.append("LOCATION:${escapeICS(event.location)}\r\n")
            }

            sb.append("CATEGORIES:${event.category.name}\r\n")

            // Calculate DTSTART & DTEND
            val cal = Calendar.getInstance().apply {
                timeInMillis = event.dateMillis
            }

            val startHours = parseHour(event.startTime, 9)
            val startMins = parseMin(event.startTime, 0)
            val endHours = parseHour(event.endTime, startHours + 1)
            val endMins = parseMin(event.endTime, startMins)

            val startCal = (cal.clone() as Calendar).apply {
                set(Calendar.HOUR_OF_DAY, startHours)
                set(Calendar.MINUTE, startMins)
                set(Calendar.SECOND, 0)
            }

            val endCal = (cal.clone() as Calendar).apply {
                set(Calendar.HOUR_OF_DAY, endHours)
                set(Calendar.MINUTE, endMins)
                set(Calendar.SECOND, 0)
            }

            sb.append("DTSTART:${utcFormat.format(startCal.time)}\r\n")
            sb.append("DTEND:${utcFormat.format(endCal.time)}\r\n")
            sb.append("DTSTAMP:${utcFormat.format(Date())}\r\n")
            sb.append("END:VEVENT\r\n")
        }

        sb.append("END:VCALENDAR\r\n")
        return sb.toString()
    }

    private fun escapeICS(text: String): String {
        return text.replace("\\", "\\\\")
            .replace(";", "\\;")
            .replace(",", "\\,")
            .replace("\n", "\\n")
    }

    private fun parseHour(timeStr: String, defaultHour: Int): Int {
        if (timeStr.isBlank()) return defaultHour
        val trimmed = timeStr.trim().lowercase(Locale.US)
        val isPm = trimmed.contains("pm")
        val isAm = trimmed.contains("am")
        val cleanStr = trimmed.replace("am", "").replace("pm", "").trim()
        val parts = cleanStr.split(":")
        return try {
            var hour = parts[0].trim().toInt()
            if (isPm && hour < 12) hour += 12
            if (isAm && hour == 12) hour = 0
            hour
        } catch (_: Exception) {
            defaultHour
        }
    }

    private fun parseMin(timeStr: String, defaultMin: Int): Int {
        if (timeStr.isBlank()) return defaultMin
        val trimmed = timeStr.trim().lowercase(Locale.US)
        val cleanStr = trimmed.replace("am", "").replace("pm", "").trim()
        val parts = cleanStr.split(":")
        return try {
            if (parts.size > 1) parts[1].trim().toInt() else defaultMin
        } catch (_: Exception) {
            defaultMin
        }
    }

    fun shareICSFile(context: Context, events: List<EventEntity>): Boolean {
        val content = generateICSContent(events)
        try {
            val exportDir = File(context.cacheDir, "exports")
            if (!exportDir.exists()) exportDir.mkdirs()
            val file = File(exportDir, "semester_schedule.ics")
            FileOutputStream(file).use { out ->
                out.write(content.toByteArray())
            }

            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                file
            )

            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "text/calendar"
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_SUBJECT, "SemesterSync Academic Calendar Export")
                putExtra(Intent.EXTRA_TEXT, "Here is your exported semester schedule ICS file! Import it directly into Google Calendar, Apple Calendar, or Outlook.")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }

            context.startActivity(Intent.createChooser(intent, "Share Semester Schedule (.ics)"))
            return true
        } catch (e: Exception) {
            e.printStackTrace()
            return false
        }
    }
}
