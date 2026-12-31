package com.example.data.db

import androidx.room.*
import com.example.data.model.CourseEntity
import com.example.data.model.EventCategory
import com.example.data.model.EventEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface EventDao {
    @Query("SELECT * FROM events ORDER BY dateMillis ASC, startTime ASC")
    fun getAllEvents(): Flow<List<EventEntity>>

    @Query("SELECT * FROM events WHERE category = :category ORDER BY dateMillis ASC")
    fun getEventsByCategory(category: EventCategory): Flow<List<EventEntity>>

    @Query("SELECT * FROM events WHERE dateMillis >= :startMillis AND dateMillis <= :endMillis ORDER BY dateMillis ASC, startTime ASC")
    fun getEventsInRange(startMillis: Long, endMillis: Long): Flow<List<EventEntity>>

    @Query("SELECT * FROM events WHERE isCompleted = 0 ORDER BY dateMillis ASC LIMIT :limit")
    fun getUpcomingPendingEvents(limit: Int): Flow<List<EventEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertEvent(event: EventEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertEvents(events: List<EventEntity>)

    @Update
    suspend fun updateEvent(event: EventEntity)

    @Query("UPDATE events SET isCompleted = :completed WHERE id = :eventId")
    suspend fun updateCompletionStatus(eventId: Int, completed: Boolean)

    @Delete
    suspend fun deleteEvent(event: EventEntity)

    @Query("DELETE FROM events WHERE id = :eventId")
    suspend fun deleteEventById(eventId: Int)

    @Query("DELETE FROM events")
    suspend fun deleteAllEvents()
}

@Dao
interface CourseDao {
    @Query("SELECT * FROM courses ORDER BY code ASC")
    fun getAllCourses(): Flow<List<CourseEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCourse(course: CourseEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCourses(courses: List<CourseEntity>)

    @Delete
    suspend fun deleteCourse(course: CourseEntity)

    @Query("DELETE FROM courses")
    suspend fun deleteAllCourses()
}
