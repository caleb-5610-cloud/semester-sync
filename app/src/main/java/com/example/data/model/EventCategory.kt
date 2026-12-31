package com.example.data.model

import androidx.compose.ui.graphics.Color

enum class EventCategory(
    val label: String,
    val hexColor: String,
    val iconName: String
) {
    CLASS("Class Schedule", "#4F46E5", "School"),
    DEADLINE("Deadline & Homework", "#EF4444", "AssignmentTurnedIn"),
    EXAM("Tests & Exams", "#F59E0B", "Quiz"),
    WORK("Work Schedule", "#10B981", "Work"),
    EXTRACURRICULAR("Extra-Curricular", "#8B5CF6", "Groups"),
    STUDY("Study Blocks", "#06B6D4", "MenuBook"),
    SOCIAL("Parties & Social", "#EC4899", "Celebration"),
    HOLIDAY("Holidays & Breaks", "#3B82F6", "BeachAccess");

    fun getColor(): Color {
        return try {
            Color(android.graphics.Color.parseColor(hexColor))
        } catch (e: Exception) {
            Color(0xFF4F46E5)
        }
    }
}
