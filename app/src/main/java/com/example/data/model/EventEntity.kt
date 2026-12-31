package com.example.data.model

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "events")
data class EventEntity(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val title: String,
    val courseCode: String = "",
    val category: EventCategory,
    val location: String = "",
    val dateMillis: Long,
    val startTime: String = "", // Format HH:mm, e.g. "09:00"
    val endTime: String = "",   // Format HH:mm, e.g. "10:30"
    val isRecurring: Boolean = false,
    val recurringDays: String = "", // e.g. "MON,WED,FRI"
    val notes: String = "",
    val priority: String = "MEDIUM", // "HIGH", "MEDIUM", "LOW"
    val isCompleted: Boolean = false,
    val reminderMinutesBefore: Int = 30,
    val isPriorityMode: Boolean = false
)

@Entity(tableName = "courses")
data class CourseEntity(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val code: String,
    val title: String,
    val professor: String = "",
    val colorHex: String = "#4F46E5",
    val location: String = ""
)
