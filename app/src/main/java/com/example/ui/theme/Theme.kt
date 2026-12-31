package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

@Composable
fun SemesterSyncTheme(
    themeMode: ThemeMode = ThemeMode.SYSTEM,
    appThemeColor: AppThemeColor = AppThemeColor.BLUE,
    content: @Composable () -> Unit
) {
    val isDark = when (themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }

    val colorScheme = if (isDark) {
        darkColorScheme(
            primary = appThemeColor.primaryDark,
            secondary = appThemeColor.secondary,
            tertiary = appThemeColor.primaryLight,
            background = DarkBg,
            surface = DarkSurface,
            surfaceVariant = DarkSurfaceVariant,
            primaryContainer = appThemeColor.primaryDark.copy(alpha = 0.2f),
            onPrimaryContainer = appThemeColor.primaryDark,
            onPrimary = Color.Black,
            onSecondary = Color.White,
            onBackground = Color(0xFFF8FAFC),
            onSurface = Color(0xFFF8FAFC)
        )
    } else {
        lightColorScheme(
            primary = appThemeColor.primaryLight,
            secondary = appThemeColor.secondary,
            tertiary = appThemeColor.primaryDark,
            background = LightBg,
            surface = LightSurface,
            surfaceVariant = LightSurfaceVariant,
            primaryContainer = appThemeColor.primaryLight.copy(alpha = 0.12f),
            onPrimaryContainer = appThemeColor.primaryLight,
            onPrimary = Color.White,
            onSecondary = Color.White,
            onBackground = Color(0xFF0F172A),
            onSurface = Color(0xFF0F172A)
        )
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        content = content
    )
}

