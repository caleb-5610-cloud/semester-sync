package com.example.ui.viewmodel

import android.content.Context
import android.content.SharedPreferences
import android.graphics.Bitmap
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.api.ClaudeParserService
import com.example.data.api.ParsedEventCandidate
import com.example.data.model.CourseEntity
import com.example.data.model.EventCategory
import com.example.data.model.EventEntity
import com.example.data.repository.SemesterRepository
import com.example.util.ICSExportUtility
import com.example.util.PriorityReminderScheduler
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch

import com.example.ui.theme.AppThemeColor
import com.example.ui.theme.ThemeMode

data class MainUiState(
    val events: List<EventEntity> = emptyList(),
    val courses: List<CourseEntity> = emptyList(),
    val upcomingPendingEvents: List<EventEntity> = emptyList(),
    val selectedCategory: EventCategory? = null,
    val searchQuery: String = "",
    val isScanning: Boolean = false,
    val parseError: String? = null,
    val parsedCandidates: List<ParsedEventCandidate> = emptyList(),
    val showAddEditDialog: Boolean = false,
    val editingEvent: EventEntity? = null,
    val initialDialogDateMillis: Long? = null,
    val userNotificationEnabled: Boolean = true,
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val appThemeColor: AppThemeColor = AppThemeColor.BLUE
)

private data class FilterState(
    val category: EventCategory?,
    val query: String,
    val notificationEnabled: Boolean
)

private data class DialogAndAiState(
    val showDialog: Boolean,
    val editingEvent: EventEntity?,
    val initialDateMillis: Long?,
    val isScanning: Boolean,
    val parseError: String?,
    val candidates: List<ParsedEventCandidate>
)

class MainViewModel(
    private val repository: SemesterRepository,
    private val preferences: SharedPreferences
) : ViewModel() {

    private val _selectedCategory = MutableStateFlow<EventCategory?>(null)
    private val _searchQuery = MutableStateFlow("")
    private val _isScanning = MutableStateFlow(false)
    private val _parseError = MutableStateFlow<String?>(null)
    private val _parsedCandidates = MutableStateFlow<List<ParsedEventCandidate>>(emptyList())
    private val _showAddEditDialog = MutableStateFlow(false)
    private val _editingEvent = MutableStateFlow<EventEntity?>(null)
    private val _initialDialogDateMillis = MutableStateFlow<Long?>(null)
    private val _userNotificationEnabled = MutableStateFlow(true)
    private val _themeMode = MutableStateFlow(ThemeMode.SYSTEM)
    private val _appThemeColor = MutableStateFlow(AppThemeColor.BLUE)

    private val _themeState = combine(_themeMode, _appThemeColor) { mode, color ->
        Pair(mode, color)
    }

    private val _filterFlow = combine(
        _selectedCategory,
        _searchQuery,
        _userNotificationEnabled
    ) { cat, q, notif ->
        FilterState(cat, q, notif)
    }

    private val _dialogFlow = combine(
        _showAddEditDialog,
        _editingEvent,
        _initialDialogDateMillis
    ) { show, editing, initialDate ->
        Triple(show, editing, initialDate)
    }

    private val _aiFlow = combine(
        _isScanning,
        _parseError,
        _parsedCandidates
    ) { scanning, error, candidates ->
        Triple(scanning, error, candidates)
    }

    private val _dialogAndAiFlow = combine(_dialogFlow, _aiFlow) { dialog, ai ->
        DialogAndAiState(
            showDialog = dialog.first,
            editingEvent = dialog.second,
            initialDateMillis = dialog.third,
            isScanning = ai.first,
            parseError = ai.second,
            candidates = ai.third
        )
    }

    private val _controlsFlow = combine(
        _filterFlow,
        _dialogAndAiFlow,
        _themeState
    ) { filter, dialogAndAi, theme ->
        Triple(filter, dialogAndAi, theme)
    }

    val uiState: StateFlow<MainUiState> = combine(
        repository.allEvents,
        repository.allCourses,
        repository.upcomingPendingEvents,
        _controlsFlow
    ) { events, courses, upcoming, controls ->
        val filter = controls.first
        val dialogAndAi = controls.second
        val theme = controls.third

        var filteredEvents = events
        if (filter.category != null) {
            filteredEvents = filteredEvents.filter { it.category == filter.category }
        }
        if (filter.query.isNotBlank()) {
            val q = filter.query.lowercase().trim()
            filteredEvents = filteredEvents.filter {
                it.title.lowercase().contains(q) ||
                it.courseCode.lowercase().contains(q) ||
                it.location.lowercase().contains(q) ||
                it.notes.lowercase().contains(q)
            }
        }

        MainUiState(
            events = filteredEvents,
            courses = courses,
            upcomingPendingEvents = upcoming,
            selectedCategory = filter.category,
            searchQuery = filter.query,
            isScanning = dialogAndAi.isScanning,
            parseError = dialogAndAi.parseError,
            parsedCandidates = dialogAndAi.candidates,
            showAddEditDialog = dialogAndAi.showDialog,
            editingEvent = dialogAndAi.editingEvent,
            initialDialogDateMillis = dialogAndAi.initialDateMillis,
            userNotificationEnabled = filter.notificationEnabled,
            themeMode = theme.first,
            appThemeColor = theme.second
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = MainUiState()
    )

    init {
        // Load the sample pack on first launch only, so it does not return after the user clears their events
        if (!preferences.getBoolean(KEY_SAMPLES_OFFERED, false)) {
            viewModelScope.launch {
                if (repository.allEvents.first().isEmpty()) {
                    repository.populateSampleSemesterPack()
                }
                preferences.edit().putBoolean(KEY_SAMPLES_OFFERED, true).apply()
            }
        }
    }

    fun setCategoryFilter(category: EventCategory?) {
        _selectedCategory.value = category
    }

    fun setSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun toggleEventCompletion(context: Context, event: EventEntity) {
        viewModelScope.launch {
            val newCompleted = !event.isCompleted
            repository.toggleEventCompletion(event.id, newCompleted)
            if (event.isPriorityMode) {
                if (newCompleted) {
                    PriorityReminderScheduler.cancelPriorityReminders(context, event.id)
                } else {
                    PriorityReminderScheduler.schedulePriorityReminders(context, event.copy(isCompleted = false))
                }
            }
        }
    }

    fun togglePriorityMode(context: Context, event: EventEntity) {
        viewModelScope.launch {
            val newPriorityMode = !event.isPriorityMode
            val updated = event.copy(isPriorityMode = newPriorityMode)
            repository.updateEvent(updated)
            if (newPriorityMode && !updated.isCompleted) {
                PriorityReminderScheduler.schedulePriorityReminders(context, updated)
            } else {
                PriorityReminderScheduler.cancelPriorityReminders(context, updated.id)
            }
        }
    }

    fun deleteEvent(context: Context, event: EventEntity) {
        viewModelScope.launch {
            PriorityReminderScheduler.cancelPriorityReminders(context, event.id)
            repository.deleteEvent(event)
        }
    }

    fun openAddEditDialog(event: EventEntity? = null, initialDateMillis: Long? = null) {
        _editingEvent.value = event
        _initialDialogDateMillis.value = initialDateMillis
        _showAddEditDialog.value = true
    }

    fun closeAddEditDialog() {
        _showAddEditDialog.value = false
        _editingEvent.value = null
        _initialDialogDateMillis.value = null
    }

    fun saveEvent(
        context: Context,
        title: String,
        courseCode: String,
        category: EventCategory,
        location: String,
        dateMillis: Long,
        startTime: String,
        endTime: String,
        notes: String,
        priority: String,
        isPriorityMode: Boolean = false
    ) {
        viewModelScope.launch {
            val current = _editingEvent.value
            if (current != null) {
                val updated = current.copy(
                    title = title,
                    courseCode = courseCode,
                    category = category,
                    location = location,
                    dateMillis = dateMillis,
                    startTime = startTime,
                    endTime = endTime,
                    notes = notes,
                    priority = priority,
                    isPriorityMode = isPriorityMode
                )
                repository.updateEvent(updated)
                if (isPriorityMode && !updated.isCompleted) {
                    PriorityReminderScheduler.schedulePriorityReminders(context, updated)
                } else {
                    PriorityReminderScheduler.cancelPriorityReminders(context, updated.id)
                }
            } else {
                val newEvent = EventEntity(
                    title = title,
                    courseCode = courseCode,
                    category = category,
                    location = location,
                    dateMillis = dateMillis,
                    startTime = startTime,
                    endTime = endTime,
                    notes = notes,
                    priority = priority,
                    isPriorityMode = isPriorityMode
                )
                val newId = repository.insertEvent(newEvent)
                val savedEvent = newEvent.copy(id = newId.toInt())
                if (isPriorityMode) {
                    PriorityReminderScheduler.schedulePriorityReminders(context, savedEvent)
                }
            }
            closeAddEditDialog()
        }
    }

    fun scanSyllabusText(text: String) {
        if (text.isBlank()) return
        viewModelScope.launch {
            _isScanning.value = true
            _parseError.value = null
            _parsedCandidates.value = emptyList()

            try {
                val result = ClaudeParserService.parseSyllabusText(text)
                if (result.isEmpty()) {
                    _parseError.value = "No academic events or dates were detected in the text. Try pasting a full course outline."
                } else {
                    _parsedCandidates.value = result
                }
            } catch (e: Exception) {
                _parseError.value = "Scanning failed: ${e.localizedMessage ?: "Unknown error"}"
            } finally {
                _isScanning.value = false
            }
        }
    }

    fun scanScheduleImage(bitmap: Bitmap) {
        viewModelScope.launch {
            _isScanning.value = true
            _parseError.value = null
            _parsedCandidates.value = emptyList()

            try {
                val result = ClaudeParserService.parseScheduleImage(bitmap)
                if (result.isEmpty()) {
                    _parseError.value = "No events were found in the image. Please make sure the text is readable."
                } else {
                    _parsedCandidates.value = result
                }
            } catch (e: Exception) {
                _parseError.value = "Image scan failed: ${e.localizedMessage ?: "Unknown error"}"
            } finally {
                _isScanning.value = false
            }
        }
    }

    fun toggleCandidateSelection(index: Int) {
        val current = _parsedCandidates.value.toMutableList()
        if (index in current.indices) {
            val item = current[index]
            current[index] = item.copy(isSelected = !item.isSelected)
            _parsedCandidates.value = current
        }
    }

    fun confirmParsedCandidatesToSchedule() {
        val selected = _parsedCandidates.value.filter { it.isSelected }
        if (selected.isEmpty()) return

        viewModelScope.launch {
            val entities = selected.map { it.toEntity() }
            repository.insertEvents(entities)
            _parsedCandidates.value = emptyList()
            _parseError.value = null
        }
    }

    fun clearScanError() {
        _parseError.value = null
    }

    fun clearCandidates() {
        _parsedCandidates.value = emptyList()
        _parseError.value = null
    }

    fun loadSampleSemesterPack() {
        viewModelScope.launch {
            repository.populateSampleSemesterPack()
        }
    }

    fun clearAllEvents() {
        viewModelScope.launch {
            repository.clearAllData()
        }
    }

    fun exportCalendar(context: Context) {
        val currentEvents = uiState.value.events
        ICSExportUtility.shareICSFile(context, currentEvents)
    }

    fun toggleNotificationPreference() {
        _userNotificationEnabled.value = !_userNotificationEnabled.value
    }

    fun setThemeMode(mode: ThemeMode) {
        _themeMode.value = mode
    }

    fun setAppThemeColor(color: AppThemeColor) {
        _appThemeColor.value = color
    }

    private companion object {
        const val KEY_SAMPLES_OFFERED = "samples_offered"
    }
}

class MainViewModelFactory(
    private val repository: SemesterRepository,
    private val preferences: SharedPreferences
) : ViewModelProvider.Factory {
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(MainViewModel::class.java)) {
            @Suppress("UNCHECKED_CAST")
            return MainViewModel(repository, preferences) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class")
    }
}
