package com.example.data.db

import androidx.room.TypeConverter
import com.example.data.model.EventCategory

class Converters {
    @TypeConverter
    fun fromCategory(category: EventCategory): String {
        return category.name
    }

    @TypeConverter
    fun toCategory(value: String): EventCategory {
        return try {
            EventCategory.valueOf(value)
        } catch (e: Exception) {
            EventCategory.CLASS
        }
    }
}
