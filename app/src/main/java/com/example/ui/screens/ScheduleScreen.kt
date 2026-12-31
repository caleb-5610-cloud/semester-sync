package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.EventCategory
import com.example.data.model.EventEntity
import com.example.ui.components.CategoryBadge
import com.example.ui.components.EventItemCard
import com.example.ui.viewmodel.MainUiState
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

data class CalendarDayItem(
    val dayOfMonth: Int,
    val month: Int, // 0-based
    val year: Int,
    val isCurrentMonth: Boolean,
    val dateMillis: Long
)

private fun getStartOfDayMillis(timeMillis: Long): Long {
    val cal = Calendar.getInstance().apply {
        this.timeInMillis = timeMillis
        set(Calendar.HOUR_OF_DAY, 0)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }
    return cal.timeInMillis
}

private fun isSameDay(millis1: Long, millis2: Long): Boolean {
    val cal1 = Calendar.getInstance().apply { timeInMillis = millis1 }
    val cal2 = Calendar.getInstance().apply { timeInMillis = millis2 }
    return cal1.get(Calendar.YEAR) == cal2.get(Calendar.YEAR) &&
           cal1.get(Calendar.DAY_OF_YEAR) == cal2.get(Calendar.DAY_OF_YEAR)
}

private fun generateMonthGridDays(year: Int, month: Int): List<CalendarDayItem> {
    val days = mutableListOf<CalendarDayItem>()

    // First day of target month
    val cal = Calendar.getInstance().apply {
        clear()
        set(Calendar.YEAR, year)
        set(Calendar.MONTH, month)
        set(Calendar.DAY_OF_MONTH, 1)
    }

    val firstDayOfWeek = cal.get(Calendar.DAY_OF_WEEK) - 1 // 0 = Sun, 1 = Mon...
    val daysInMonth = cal.getActualMaximum(Calendar.DAY_OF_MONTH)

    // Previous month padding
    val prevCal = (cal.clone() as Calendar).apply { add(Calendar.MONTH, -1) }
    val prevMonth = prevCal.get(Calendar.MONTH)
    val prevYear = prevCal.get(Calendar.YEAR)
    val daysInPrevMonth = prevCal.getActualMaximum(Calendar.DAY_OF_MONTH)

    for (i in (daysInPrevMonth - firstDayOfWeek + 1)..daysInPrevMonth) {
        val itemCal = Calendar.getInstance().apply {
            clear()
            set(Calendar.YEAR, prevYear)
            set(Calendar.MONTH, prevMonth)
            set(Calendar.DAY_OF_MONTH, i)
        }
        days.add(
            CalendarDayItem(
                dayOfMonth = i,
                month = prevMonth,
                year = prevYear,
                isCurrentMonth = false,
                dateMillis = itemCal.timeInMillis
            )
        )
    }

    // Current month days
    for (i in 1..daysInMonth) {
        val itemCal = Calendar.getInstance().apply {
            clear()
            set(Calendar.YEAR, year)
            set(Calendar.MONTH, month)
            set(Calendar.DAY_OF_MONTH, i)
        }
        days.add(
            CalendarDayItem(
                dayOfMonth = i,
                month = month,
                year = year,
                isCurrentMonth = true,
                dateMillis = itemCal.timeInMillis
            )
        )
    }

    // Next month padding
    val targetTotal = if (days.size <= 35) 35 else 42
    val remaining = targetTotal - days.size

    val nextCal = (cal.clone() as Calendar).apply { add(Calendar.MONTH, 1) }
    val nextMonth = nextCal.get(Calendar.MONTH)
    val nextYear = nextCal.get(Calendar.YEAR)

    for (i in 1..remaining) {
        val itemCal = Calendar.getInstance().apply {
            clear()
            set(Calendar.YEAR, nextYear)
            set(Calendar.MONTH, nextMonth)
            set(Calendar.DAY_OF_MONTH, i)
        }
        days.add(
            CalendarDayItem(
                dayOfMonth = i,
                month = nextMonth,
                year = nextYear,
                isCurrentMonth = false,
                dateMillis = itemCal.timeInMillis
            )
        )
    }

    return days
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ScheduleScreen(
    state: MainUiState,
    onSearchQueryChange: (String) -> Unit,
    onCategoryFilterSelect: (EventCategory?) -> Unit,
    onToggleCompletion: (EventEntity) -> Unit,
    onEditEvent: (EventEntity) -> Unit,
    onDeleteEvent: (EventEntity) -> Unit,
    onAddEvent: (initialDateMillis: Long?) -> Unit,
    onTogglePriorityMode: ((EventEntity) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val todayMillis = remember { getStartOfDayMillis(System.currentTimeMillis()) }
    var selectedDateMillis by remember { mutableStateOf(todayMillis) }

    val todayCal = remember { Calendar.getInstance() }
    var visibleYear by remember { mutableIntStateOf(todayCal.get(Calendar.YEAR)) }
    var visibleMonth by remember { mutableIntStateOf(todayCal.get(Calendar.MONTH)) }

    var isGridView by remember { mutableStateOf(true) }
    var showOnlyPending by remember { mutableStateOf(false) }

    val monthName = remember(visibleYear, visibleMonth) {
        val cal = Calendar.getInstance().apply {
            clear()
            set(Calendar.YEAR, visibleYear)
            set(Calendar.MONTH, visibleMonth)
            set(Calendar.DAY_OF_MONTH, 1)
        }
        val sdf = SimpleDateFormat("MMMM yyyy", Locale.getDefault())
        sdf.format(cal.time)
    }

    val monthDays = remember(visibleYear, visibleMonth) {
        generateMonthGridDays(visibleYear, visibleMonth)
    }

    // Filter events by search query, category, and status
    val filteredEvents = remember(state.events, showOnlyPending) {
        if (showOnlyPending) state.events.filter { !it.isCompleted } else state.events
    }

    // Events for selected date checklist
    val selectedDateEvents = remember(filteredEvents, selectedDateMillis) {
        filteredEvents.filter { isSameDay(it.dateMillis, selectedDateMillis) }
            .sortedWith(compareBy<EventEntity> { it.isCompleted }.thenBy { it.startTime })
    }

    val selectedDateFormatted = remember(selectedDateMillis) {
        val sdf = SimpleDateFormat("EEEE, MMMM d, yyyy", Locale.getDefault())
        sdf.format(Date(selectedDateMillis))
    }

    val completedCount = remember(selectedDateEvents) {
        selectedDateEvents.count { it.isCompleted }
    }

    val totalCount = selectedDateEvents.size

    // Group events for agenda list view
    val groupedEvents = remember(filteredEvents) {
        val sdf = SimpleDateFormat("EEEE, MMMM d, yyyy", Locale.getDefault())
        filteredEvents.groupBy { event ->
            sdf.format(Date(event.dateMillis))
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .testTag("screen_schedule")
    ) {
        // Search & Filter Header
        Surface(
            modifier = Modifier.fillMaxWidth(),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 2.dp
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp)
            ) {
                // Search Input
                OutlinedTextField(
                    value = state.searchQuery,
                    onValueChange = onSearchQueryChange,
                    placeholder = { Text("Search course, exam, notes...", fontSize = 13.sp) },
                    leadingIcon = {
                        Icon(Icons.Default.Search, contentDescription = "Search", modifier = Modifier.size(20.dp))
                    },
                    trailingIcon = {
                        if (state.searchQuery.isNotEmpty()) {
                            IconButton(onClick = { onSearchQueryChange("") }) {
                                Icon(Icons.Default.Clear, contentDescription = "Clear search", modifier = Modifier.size(18.dp))
                            }
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("input_search_schedule"),
                    shape = RoundedCornerShape(24.dp),
                    singleLine = true
                )

                Spacer(modifier = Modifier.height(8.dp))

                // Category Chips Row
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    item {
                        FilterChip(
                            selected = state.selectedCategory == null,
                            onClick = { onCategoryFilterSelect(null) },
                            label = { Text("All Categories", fontSize = 12.sp) },
                            modifier = Modifier.testTag("chip_cat_all")
                        )
                    }
                    items(EventCategory.entries) { cat ->
                        FilterChip(
                            selected = state.selectedCategory == cat,
                            onClick = {
                                if (state.selectedCategory == cat) onCategoryFilterSelect(null)
                                else onCategoryFilterSelect(cat)
                            },
                            label = { Text(cat.label, fontSize = 12.sp) },
                            leadingIcon = {
                                Box(
                                    modifier = Modifier
                                        .size(8.dp)
                                        .clip(CircleShape)
                                        .background(cat.getColor())
                                )
                            },
                            modifier = Modifier.testTag("chip_cat_${cat.name}")
                        )
                    }
                }

                Spacer(modifier = Modifier.height(4.dp))

                // View Mode & Status Filter Switch
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Grid vs List segmented toggle
                    SingleChoiceSegmentedButtonRow {
                        SegmentedButton(
                            selected = isGridView,
                            onClick = { isGridView = true },
                            shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2),
                            icon = { Icon(Icons.Default.CalendarMonth, contentDescription = null, modifier = Modifier.size(16.dp)) },
                            modifier = Modifier.testTag("btn_mode_grid")
                        ) {
                            Text("Grid", fontSize = 12.sp)
                        }
                        SegmentedButton(
                            selected = !isGridView,
                            onClick = { isGridView = false },
                            shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2),
                            icon = { Icon(Icons.Default.FormatListBulleted, contentDescription = null, modifier = Modifier.size(16.dp)) },
                            modifier = Modifier.testTag("btn_mode_list")
                        ) {
                            Text("Agenda", fontSize = 12.sp)
                        }
                    }

                    // Status Switch
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = if (showOnlyPending) "Pending Only" else "All Status",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Switch(
                            checked = showOnlyPending,
                            onCheckedChange = { showOnlyPending = it },
                            modifier = Modifier
                                .scale(0.8f)
                                .testTag("switch_pending_only")
                        )
                    }
                }
            }
        }

        Divider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

        if (isGridView) {
            // GRID CALENDAR VIEW WITH DAY CHECKLIST BELOW
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 12.dp),
                contentPadding = PaddingValues(top = 8.dp, bottom = 88.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Month Header Controls
                item {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                IconButton(
                                    onClick = {
                                        if (visibleMonth == 0) {
                                            visibleMonth = 11
                                            visibleYear -= 1
                                        } else {
                                            visibleMonth -= 1
                                        }
                                    },
                                    modifier = Modifier.testTag("btn_prev_month")
                                ) {
                                    Icon(Icons.Default.ChevronLeft, contentDescription = "Previous Month")
                                }

                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        text = monthName,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 17.sp,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    AssistChip(
                                        onClick = {
                                            val cal = Calendar.getInstance()
                                            visibleYear = cal.get(Calendar.YEAR)
                                            visibleMonth = cal.get(Calendar.MONTH)
                                            selectedDateMillis = todayMillis
                                        },
                                        label = { Text("Today", fontSize = 11.sp, fontWeight = FontWeight.Bold) },
                                        leadingIcon = {
                                            Icon(Icons.Default.Today, contentDescription = null, modifier = Modifier.size(14.dp))
                                        },
                                        modifier = Modifier.testTag("chip_calendar_today")
                                    )
                                }

                                IconButton(
                                    onClick = {
                                        if (visibleMonth == 11) {
                                            visibleMonth = 0
                                            visibleYear += 1
                                        } else {
                                            visibleMonth += 1
                                        }
                                    },
                                    modifier = Modifier.testTag("btn_next_month")
                                ) {
                                    Icon(Icons.Default.ChevronRight, contentDescription = "Next Month")
                                }
                            }

                            Spacer(modifier = Modifier.height(8.dp))

                            // Day of Week Header Row
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceEvenly
                            ) {
                                listOf("SUN", "MON", "TUE", "WED", "THU", "FRI", "SAT").forEach { dayLabel ->
                                    Text(
                                        text = dayLabel,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.primary,
                                        textAlign = TextAlign.Center,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.height(8.dp))

                            // Grid of 35 or 42 Days
                            val rows = monthDays.chunked(7)
                            rows.forEach { weekRow ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceEvenly
                                ) {
                                    weekRow.forEach { dayItem ->
                                        val isSelected = isSameDay(dayItem.dateMillis, selectedDateMillis)
                                        val isToday = isSameDay(dayItem.dateMillis, todayMillis)

                                        // Events on this day
                                        val dayEvents = remember(filteredEvents, dayItem.dateMillis) {
                                            filteredEvents.filter { isSameDay(it.dateMillis, dayItem.dateMillis) }
                                        }
                                        val hasEvents = dayEvents.isNotEmpty()
                                        val isAllCompleted = hasEvents && dayEvents.all { it.isCompleted }

                                        val uniqueCategories = remember(dayEvents) {
                                            dayEvents.map { it.category }.distinct().take(3)
                                        }

                                        val cellBgColor by animateColorAsState(
                                            when {
                                                isSelected -> MaterialTheme.colorScheme.primary
                                                isToday -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f)
                                                else -> Color.Transparent
                                            },
                                            label = "cellBg"
                                        )

                                        val textColor = when {
                                            isSelected -> MaterialTheme.colorScheme.onPrimary
                                            !dayItem.isCurrentMonth -> MaterialTheme.colorScheme.onSurface.copy(alpha = 0.3f)
                                            isToday -> MaterialTheme.colorScheme.primary
                                            else -> MaterialTheme.colorScheme.onSurface
                                        }

                                        Box(
                                            modifier = Modifier
                                                .weight(1f)
                                                .height(46.dp)
                                                .padding(2.dp)
                                                .clip(RoundedCornerShape(10.dp))
                                                .background(cellBgColor)
                                                .border(
                                                    width = if (isToday && !isSelected) 1.5.dp else 0.dp,
                                                    color = if (isToday && !isSelected) MaterialTheme.colorScheme.primary else Color.Transparent,
                                                    shape = RoundedCornerShape(10.dp)
                                                )
                                                .clickable {
                                                    selectedDateMillis = dayItem.dateMillis
                                                    if (!dayItem.isCurrentMonth) {
                                                        visibleMonth = dayItem.month
                                                        visibleYear = dayItem.year
                                                    }
                                                }
                                                .testTag("calendar_day_${dayItem.dayOfMonth}"),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Column(
                                                horizontalAlignment = Alignment.CenterHorizontally,
                                                verticalArrangement = Arrangement.Center
                                            ) {
                                                Text(
                                                    text = dayItem.dayOfMonth.toString(),
                                                    fontSize = 13.sp,
                                                    fontWeight = if (isSelected || isToday) FontWeight.Bold else FontWeight.Normal,
                                                    color = textColor
                                                )

                                                Spacer(modifier = Modifier.height(2.dp))

                                                // Indicators Row below day number
                                                if (hasEvents) {
                                                    Row(
                                                        horizontalArrangement = Arrangement.spacedBy(2.dp),
                                                        verticalAlignment = Alignment.CenterVertically
                                                    ) {
                                                        if (isAllCompleted) {
                                                            Icon(
                                                                imageVector = Icons.Default.Check,
                                                                contentDescription = "Completed",
                                                                modifier = Modifier.size(10.dp),
                                                                tint = if (isSelected) Color.White else MaterialTheme.colorScheme.secondary
                                                            )
                                                        } else {
                                                            uniqueCategories.forEach { cat ->
                                                                Box(
                                                                    modifier = Modifier
                                                                        .size(4.dp)
                                                                        .clip(CircleShape)
                                                                        .background(
                                                                            if (isSelected) Color.White else cat.getColor()
                                                                        )
                                                                )
                                                            }
                                                        }
                                                    }
                                                } else {
                                                    Spacer(modifier = Modifier.height(4.dp))
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // DAY CHECKLIST SECTION BELOW CALENDAR GRID
                item {
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("card_day_checklist_banner"),
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)
                        )
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(
                                            imageVector = Icons.Default.Checklist,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(20.dp)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = selectedDateFormatted,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 15.sp,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                    }

                                    if (totalCount > 0) {
                                        Spacer(modifier = Modifier.height(4.dp))
                                        Text(
                                            text = "$completedCount of $totalCount tasks completed (${if (totalCount > 0) (completedCount * 100 / totalCount) else 0}%)",
                                            fontSize = 12.sp,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }

                                Button(
                                    onClick = { onAddEvent(selectedDateMillis) },
                                    shape = RoundedCornerShape(12.dp),
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                    modifier = Modifier.testTag("btn_add_for_date")
                                ) {
                                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Add Item", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                }
                            }

                            if (totalCount > 0) {
                                Spacer(modifier = Modifier.height(8.dp))
                                LinearProgressIndicator(
                                    progress = { if (totalCount > 0) completedCount.toFloat() / totalCount.toFloat() else 0f },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(6.dp)
                                        .clip(RoundedCornerShape(3.dp)),
                                    color = MaterialTheme.colorScheme.primary,
                                    trackColor = MaterialTheme.colorScheme.surfaceVariant
                                )
                            }
                        }
                    }
                }

                // Checklist Items List
                if (selectedDateEvents.isEmpty()) {
                    item {
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 8.dp),
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(24.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.EventAvailable,
                                    contentDescription = null,
                                    modifier = Modifier.size(44.dp),
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
                                )
                                Spacer(modifier = Modifier.height(8.dp))
                                Text(
                                    text = "No Schedule Checklist Items",
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 14.sp
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = "No classes, exams, or homework due on this date.",
                                    fontSize = 12.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = TextAlign.Center
                                )
                                Spacer(modifier = Modifier.height(12.dp))
                                OutlinedButton(
                                    onClick = { onAddEvent(selectedDateMillis) },
                                    modifier = Modifier.testTag("btn_empty_checklist_add")
                                ) {
                                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Add Task / Class")
                                }
                            }
                        }
                    }
                } else {
                    items(selectedDateEvents, key = { it.id }) { event ->
                        EventItemCard(
                            event = event,
                            onToggleCompletion = onToggleCompletion,
                            onEdit = onEditEvent,
                            onDelete = onDeleteEvent,
                            onTogglePriorityMode = onTogglePriorityMode
                        )
                    }
                }
            }
        } else {
            // AGENDA LIST VIEW
            if (groupedEvents.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(32.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(
                            imageVector = Icons.Default.EventBusy,
                            contentDescription = null,
                            modifier = Modifier.size(56.dp),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = "No Schedule Items Found",
                            fontWeight = FontWeight.Bold,
                            fontSize = 16.sp
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = if (state.searchQuery.isNotBlank() || state.selectedCategory != null)
                                "Try clearing search or filters."
                            else "Tap + button to add your first event.",
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                        Spacer(modifier = Modifier.height(16.dp))
                        Button(
                            onClick = { onAddEvent(null) },
                            modifier = Modifier.testTag("btn_empty_add_event")
                        ) {
                            Icon(Icons.Default.Add, contentDescription = null)
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Add New Event")
                        }
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 16.dp),
                    contentPadding = PaddingValues(top = 12.dp, bottom = 80.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    groupedEvents.forEach { (dateGroupHeader, eventsInGroup) ->
                        item(key = "header_$dateGroupHeader") {
                            Surface(
                                color = MaterialTheme.colorScheme.background,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 4.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.padding(vertical = 4.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.CalendarToday,
                                        contentDescription = null,
                                        modifier = Modifier.size(14.dp),
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = dateGroupHeader,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 13.sp,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                        }

                        items(eventsInGroup, key = { it.id }) { event ->
                            EventItemCard(
                                event = event,
                                onToggleCompletion = onToggleCompletion,
                                onEdit = onEditEvent,
                                onDelete = onDeleteEvent,
                                onTogglePriorityMode = onTogglePriorityMode
                            )
                        }
                    }
                }
            }
        }
    }
}
