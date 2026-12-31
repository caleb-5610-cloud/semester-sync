package com.example.data.repository

import com.example.data.db.CourseDao
import com.example.data.db.EventDao
import com.example.data.model.CourseEntity
import com.example.data.model.EventCategory
import com.example.data.model.EventEntity
import kotlinx.coroutines.flow.Flow
import java.util.Calendar

class SemesterRepository(
    private val eventDao: EventDao,
    private val courseDao: CourseDao
) {
    val allEvents: Flow<List<EventEntity>> = eventDao.getAllEvents()
    val allCourses: Flow<List<CourseEntity>> = courseDao.getAllCourses()
    val upcomingPendingEvents: Flow<List<EventEntity>> = eventDao.getUpcomingPendingEvents(10)

    fun getEventsByCategory(category: EventCategory): Flow<List<EventEntity>> {
        return eventDao.getEventsByCategory(category)
    }

    suspend fun insertEvent(event: EventEntity): Long = eventDao.insertEvent(event)

    suspend fun insertEvents(events: List<EventEntity>) = eventDao.insertEvents(events)

    suspend fun updateEvent(event: EventEntity) = eventDao.updateEvent(event)

    suspend fun toggleEventCompletion(eventId: Int, isCompleted: Boolean) {
        eventDao.updateCompletionStatus(eventId, isCompleted)
    }

    suspend fun deleteEvent(event: EventEntity) = eventDao.deleteEvent(event)

    suspend fun deleteEventById(eventId: Int) = eventDao.deleteEventById(eventId)

    suspend fun clearAllData() {
        eventDao.deleteAllEvents()
        courseDao.deleteAllCourses()
    }

    suspend fun populateSampleSemesterPack() {
        clearAllData()

        val courses = listOf(
            CourseEntity(code = "CS 101", title = "Intro to Computer Science", professor = "Dr. Alan Turing", colorHex = "#4F46E5", location = "Turing Hall 101"),
            CourseEntity(code = "MATH 201", title = "Linear Algebra & Calculus", professor = "Dr. Hypatia", colorHex = "#0284C7", location = "Science Bldg 302"),
            CourseEntity(code = "ENG 105", title = "Academic Composition & Rhetoric", professor = "Prof. Maya Angelou", colorHex = "#9333EA", location = "Humanities 210"),
            CourseEntity(code = "PHYS 110", title = "General Physics I", professor = "Dr. Richard Feynman", colorHex = "#D97706", location = "Physics Lab 104")
        )
        courseDao.insertCourses(courses)

        val cal = Calendar.getInstance()
        // Round to start of today
        cal.set(Calendar.HOUR_OF_DAY, 0)
        cal.set(Calendar.MINUTE, 0)
        cal.set(Calendar.SECOND, 0)
        cal.set(Calendar.MILLISECOND, 0)

        val todayMillis = cal.timeInMillis

        fun dayMillis(offsetDays: Int): Long {
            val c = cal.clone() as Calendar
            c.add(Calendar.DAY_OF_YEAR, offsetDays)
            return c.timeInMillis
        }

        val sampleEvents = listOf(
            // Today
            EventEntity(
                title = "CS 101 Lecture: Algorithms & Big-O",
                courseCode = "CS 101",
                category = EventCategory.CLASS,
                location = "Turing Hall 101",
                dateMillis = todayMillis,
                startTime = "09:00",
                endTime = "10:30",
                notes = "Bring laptop with Python environment installed.",
                priority = "MEDIUM"
            ),
            EventEntity(
                title = "Campus Welcome BBQ & Freshers Fair",
                courseCode = "CAMPUS",
                category = EventCategory.SOCIAL,
                location = "Student Union Plaza",
                dateMillis = todayMillis,
                startTime = "12:00",
                endTime = "14:00",
                notes = "Free food, club signups, and welcome merchandise!",
                priority = "LOW"
            ),
            EventEntity(
                title = "ENG 105 Writing Workshop",
                courseCode = "ENG 105",
                category = EventCategory.CLASS,
                location = "Humanities 210",
                dateMillis = todayMillis,
                startTime = "14:30",
                endTime = "16:00",
                notes = "Discussion on thesis statement formulation.",
                priority = "MEDIUM"
            ),
            EventEntity(
                title = "Library Focused Study Session",
                courseCode = "CS 101",
                category = EventCategory.STUDY,
                location = "Main Library 3rd Floor",
                dateMillis = todayMillis,
                startTime = "17:00",
                endTime = "19:00",
                notes = "Review recursion and sorting algorithms.",
                priority = "HIGH"
            ),

            // Tomorrow
            EventEntity(
                title = "MATH 201 Vectors & Matrices Lecture",
                courseCode = "MATH 201",
                category = EventCategory.CLASS,
                location = "Science Bldg 302",
                dateMillis = dayMillis(1),
                startTime = "10:00",
                endTime = "11:30",
                notes = "Chapter 2 matrix transformations.",
                priority = "MEDIUM"
            ),
            EventEntity(
                title = "Part-Time Job Shift @ Campus Cafe",
                courseCode = "WORK",
                category = EventCategory.WORK,
                location = "Campus Bookstore & Cafe",
                dateMillis = dayMillis(1),
                startTime = "13:00",
                endTime = "17:00",
                notes = "Shift supervisor covering barista desk.",
                priority = "HIGH"
            ),
            EventEntity(
                title = "ACM Robotics Club Kickoff Meeting",
                courseCode = "CLUB",
                category = EventCategory.EXTRACURRICULAR,
                location = "Innovation Lab B2",
                dateMillis = dayMillis(1),
                startTime = "18:00",
                endTime = "19:30",
                notes = "Officer elections and hackathon planning.",
                priority = "LOW"
            ),

            // +3 Days
            EventEntity(
                title = "PHYS 110 Mechanics Quiz 1",
                courseCode = "PHYS 110",
                category = EventCategory.EXAM,
                location = "Physics Hall A",
                dateMillis = dayMillis(3),
                startTime = "11:00",
                endTime = "12:00",
                notes = "30-min closed book quiz on kinematics and Newton's laws.",
                priority = "HIGH"
            ),
            EventEntity(
                title = "CS 101 Problem Set #1 Due",
                courseCode = "CS 101",
                category = EventCategory.DEADLINE,
                location = "Canvas / Gradescope",
                dateMillis = dayMillis(3),
                startTime = "23:59",
                endTime = "23:59",
                notes = "Submit Python script files and writeup PDF.",
                priority = "HIGH",
                isPriorityMode = true
            ),

            // +5 Days
            EventEntity(
                title = "Friday Night Semester Kickoff Party",
                courseCode = "SOCIAL",
                category = EventCategory.SOCIAL,
                location = "Quad Lawn / Student Center",
                dateMillis = dayMillis(5),
                startTime = "20:00",
                endTime = "23:30",
                notes = "DJ performance, games, and photo booth.",
                priority = "LOW"
            ),

            // +7 Days
            EventEntity(
                title = "Labor Day Academic Holiday (No Classes)",
                courseCode = "HOLIDAY",
                category = EventCategory.HOLIDAY,
                location = "Campus Wide",
                dateMillis = dayMillis(7),
                startTime = "00:00",
                endTime = "23:59",
                notes = "University offices and academic buildings closed.",
                priority = "LOW"
            ),

            // +14 Days
            EventEntity(
                title = "MATH 201 Midterm Examination 1",
                courseCode = "MATH 201",
                category = EventCategory.EXAM,
                location = "Auditorium West",
                dateMillis = dayMillis(14),
                startTime = "10:00",
                endTime = "12:00",
                notes = "25% of total course grade. Scientific calculator allowed.",
                priority = "HIGH"
            )
        )

        eventDao.insertEvents(sampleEvents)
    }
}
