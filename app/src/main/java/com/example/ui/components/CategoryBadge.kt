package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.EventCategory

@Composable
fun CategoryBadge(
    category: EventCategory,
    modifier: Modifier = Modifier
) {
    val icon: ImageVector = when (category) {
        EventCategory.CLASS -> Icons.Default.School
        EventCategory.DEADLINE -> Icons.Default.AssignmentTurnedIn
        EventCategory.EXAM -> Icons.Default.Quiz
        EventCategory.WORK -> Icons.Default.Work
        EventCategory.EXTRACURRICULAR -> Icons.Default.Groups
        EventCategory.STUDY -> Icons.Default.MenuBook
        EventCategory.SOCIAL -> Icons.Default.Celebration
        EventCategory.HOLIDAY -> Icons.Default.BeachAccess
    }

    val catColor = category.getColor()

    Row(
        modifier = modifier
            .clip(RoundedCornerShape(20.dp))
            .background(catColor.copy(alpha = 0.15f))
            .padding(horizontal = 8.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = category.label,
            tint = catColor,
            modifier = Modifier.size(14.dp)
        )
        Spacer(modifier = Modifier.width(4.dp))
        Text(
            text = category.label,
            color = catColor,
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold
        )
    }
}
