package com.example

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.data.db.AppDatabase
import com.example.data.repository.SemesterRepository
import com.example.ui.components.AddEditEventDialog
import com.example.ui.components.ThemeSelectionDialog
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.ExportScreen
import com.example.ui.screens.ScannerScreen
import com.example.ui.screens.ScheduleScreen
import com.example.ui.theme.SemesterSyncTheme
import com.example.ui.viewmodel.MainViewModel
import com.example.ui.viewmodel.MainViewModelFactory

enum class AppNavTab(val label: String, val icon: ImageVector) {
    SCHEDULE("Calendar", Icons.Default.CalendarMonth),
    DASHBOARD("Dashboard", Icons.Default.Dashboard),
    SCANNER("AI Scanner", Icons.Default.AutoAwesome),
    EXPORT("Export", Icons.Default.FileDownload)
}

@OptIn(ExperimentalMaterial3Api::class)
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val database = AppDatabase.getDatabase(applicationContext)
        val repository = SemesterRepository(database.eventDao(), database.courseDao())
        val factory = MainViewModelFactory(
            repository,
            getSharedPreferences("semestersync_prefs", MODE_PRIVATE)
        )

        setContent {
            val viewModel: MainViewModel = viewModel(factory = factory)
            val state by viewModel.uiState.collectAsStateWithLifecycle()

            SemesterSyncTheme(
                themeMode = state.themeMode,
                appThemeColor = state.appThemeColor
            ) {
                var currentTab by remember { mutableStateOf(AppNavTab.SCHEDULE) }
                var showThemeDialog by remember { mutableStateOf(false) }
                val context = LocalContext.current

                // Request POST_NOTIFICATIONS on Android 13+
                val notificationPermissionLauncher = rememberLauncherForActivityResult(
                    contract = ActivityResultContracts.RequestPermission(),
                    onResult = { /* Permission result handled */ }
                )

                LaunchedEffect(Unit) {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        if (ContextCompat.checkSelfPermission(
                                context,
                                Manifest.permission.POST_NOTIFICATIONS
                            ) != PackageManager.PERMISSION_GRANTED
                        ) {
                            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        }
                    }
                }

                if (showThemeDialog) {
                    ThemeSelectionDialog(
                        currentMode = state.themeMode,
                        currentColor = state.appThemeColor,
                        onModeSelected = { viewModel.setThemeMode(it) },
                        onColorSelected = { viewModel.setAppThemeColor(it) },
                        onDismiss = { showThemeDialog = false }
                    )
                }

                if (state.showAddEditDialog) {
                    AddEditEventDialog(
                        event = state.editingEvent,
                        initialDateMillis = state.initialDialogDateMillis,
                        onDismiss = { viewModel.closeAddEditDialog() },
                        onSave = { title, courseCode, category, location, dateMillis, startTime, endTime, notes, priority, isPriorityMode ->
                            viewModel.saveEvent(
                                context = context,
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
                        }
                    )
                }

                Scaffold(
                    modifier = Modifier.fillMaxSize(),
                    topBar = {
                        CenterAlignedTopAppBar(
                            title = {
                                Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                                    Icon(
                                        imageVector = Icons.Default.School,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(22.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = "SemesterSync",
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 18.sp
                                    )
                                }
                            },
                            actions = {
                                IconButton(
                                    onClick = { showThemeDialog = true },
                                    modifier = Modifier.testTag("btn_top_theme")
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Palette,
                                        contentDescription = "Theme Options",
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                }
                                IconButton(
                                    onClick = { viewModel.openAddEditDialog() },
                                    modifier = Modifier.testTag("btn_top_add")
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.AddCircleOutline,
                                        contentDescription = "Add Event",
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                }
                            },
                            colors = TopAppBarDefaults.centerAlignedTopAppBarColors(
                                containerColor = MaterialTheme.colorScheme.surface
                            )
                        )
                    },
                    bottomBar = {
                        NavigationBar(
                            containerColor = MaterialTheme.colorScheme.surface,
                            tonalElevation = 6.dp
                        ) {
                            AppNavTab.entries.forEach { tab ->
                                NavigationBarItem(
                                    selected = currentTab == tab,
                                    onClick = { currentTab = tab },
                                    icon = {
                                        Icon(
                                            imageVector = tab.icon,
                                            contentDescription = tab.label
                                        )
                                    },
                                    label = {
                                        Text(
                                            text = tab.label,
                                            fontSize = 11.sp,
                                            fontWeight = if (currentTab == tab) FontWeight.Bold else FontWeight.Normal
                                        )
                                    },
                                    modifier = Modifier.testTag("nav_tab_${tab.name.lowercase()}")
                                )
                            }
                        }
                    },
                    floatingActionButton = {
                        if (currentTab == AppNavTab.SCHEDULE || currentTab == AppNavTab.DASHBOARD) {
                            FloatingActionButton(
                                onClick = { viewModel.openAddEditDialog() },
                                containerColor = MaterialTheme.colorScheme.primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.testTag("fab_add_event")
                            ) {
                                Icon(Icons.Default.Add, contentDescription = "Add New Event")
                            }
                        }
                    }
                ) { innerPadding ->
                    val modifier = Modifier.padding(innerPadding)
                    when (currentTab) {
                        AppNavTab.DASHBOARD -> DashboardScreen(
                            state = state,
                            onToggleCompletion = { viewModel.toggleEventCompletion(context, it) },
                            onEditEvent = { viewModel.openAddEditDialog(it) },
                            onDeleteEvent = { viewModel.deleteEvent(context, it) },
                            onNavigateToScanner = { currentTab = AppNavTab.SCANNER },
                            onNavigateToSchedule = { currentTab = AppNavTab.SCHEDULE },
                            onAddEvent = { viewModel.openAddEditDialog() },
                            onLoadSamplePack = { viewModel.loadSampleSemesterPack() },
                            onTogglePriorityMode = { viewModel.togglePriorityMode(context, it) },
                            modifier = modifier
                        )
                        AppNavTab.SCHEDULE -> ScheduleScreen(
                            state = state,
                            onSearchQueryChange = { viewModel.setSearchQuery(it) },
                            onCategoryFilterSelect = { viewModel.setCategoryFilter(it) },
                            onToggleCompletion = { viewModel.toggleEventCompletion(context, it) },
                            onEditEvent = { viewModel.openAddEditDialog(it) },
                            onDeleteEvent = { viewModel.deleteEvent(context, it) },
                            onAddEvent = { initialDate -> viewModel.openAddEditDialog(initialDateMillis = initialDate) },
                            onTogglePriorityMode = { viewModel.togglePriorityMode(context, it) },
                            modifier = modifier
                        )
                        AppNavTab.SCANNER -> ScannerScreen(
                            state = state,
                            onScanText = { viewModel.scanSyllabusText(it) },
                            onScanImage = { viewModel.scanScheduleImage(it) },
                            onToggleCandidate = { viewModel.toggleCandidateSelection(it) },
                            onConfirmCandidates = { viewModel.confirmParsedCandidatesToSchedule() },
                            onClearCandidates = { viewModel.clearCandidates() },
                            onClearError = { viewModel.clearScanError() },
                            modifier = modifier
                        )
                        AppNavTab.EXPORT -> ExportScreen(
                            state = state,
                            onExportCalendar = { viewModel.exportCalendar(context) },
                            onLoadSamplePack = { viewModel.loadSampleSemesterPack() },
                            onClearAllData = { viewModel.clearAllEvents() },
                            onToggleNotifications = { viewModel.toggleNotificationPreference() },
                            modifier = modifier
                        )
                    }
                }
            }
        }
    }
}
