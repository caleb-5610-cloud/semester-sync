package com.example.ui.theme

import androidx.compose.ui.graphics.Color

// Priority Colors
val PriorityHigh = Color(0xFFEF4444)
val PriorityMedium = Color(0xFFF59E0B)
val PriorityLow = Color(0xFF10B981)

// Dark / Light Backgrounds & Surfaces
val DarkBg = Color(0xFF0F172A)
val DarkSurface = Color(0xFF1E293B)
val DarkSurfaceVariant = Color(0xFF334155)

val LightBg = Color(0xFFF8FAFC)
val LightSurface = Color(0xFFFFFFFF)
val LightSurfaceVariant = Color(0xFFF1F5F9)

// Theme Colors Palette
enum class AppThemeColor(val label: String, val primaryLight: Color, val primaryDark: Color, val secondary: Color) {
    BLUE(
        label = "Blue",
        primaryLight = Color(0xFF2563EB),
        primaryDark = Color(0xFF60A5FA),
        secondary = Color(0xFF0EA5E9)
    ),
    GREEN(
        label = "Green",
        primaryLight = Color(0xFF059669),
        primaryDark = Color(0xFF34D399),
        secondary = Color(0xFF10B981)
    ),
    RED(
        label = "Red",
        primaryLight = Color(0xFFDC2626),
        primaryDark = Color(0xFFF87171),
        secondary = Color(0xFFF97316)
    ),
    YELLOW(
        label = "Yellow",
        primaryLight = Color(0xFFD97706),
        primaryDark = Color(0xFFFBBF24),
        secondary = Color(0xFFEAB308)
    ),
    PURPLE(
        label = "Purple",
        primaryLight = Color(0xFF7C3AED),
        primaryDark = Color(0xFFA78BFA),
        secondary = Color(0xFFEC4899)
    )
}

enum class ThemeMode(val label: String) {
    SYSTEM("System"),
    LIGHT("Light"),
    DARK("Dark")
}

