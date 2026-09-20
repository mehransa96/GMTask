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
import androidx.activity.viewModels
import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Assessment
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CheckCircleOutline
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.LayoutDirection
import androidx.core.content.ContextCompat
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.calendar.JalaliDate
import com.example.data.TaskEntity
import com.example.data.TaskPriority
import com.example.ui.MainTab
import com.example.ui.TaskViewModel
import com.example.ui.components.TaskEditDialog
import com.example.ui.screens.AiPlannerView
import com.example.ui.screens.CalendarView
import com.example.ui.screens.NotesView
import com.example.ui.screens.SettingsView
import com.example.ui.screens.TaskListView
import com.example.ui.screens.WeeklyReportView
import com.example.ui.theme.AccentOption
import com.example.ui.theme.DataStoreMaterialTheme
import com.example.ui.theme.FontScaleOption
import com.example.ui.theme.ThemeMode
import com.example.ui.util.rememberAppHaptic

class MainActivity : ComponentActivity() {

    private val viewModel: TaskViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        // Setup notification channels and resilient background WorkManager smart reminders
        com.example.alarm.AlarmNotificationHelper.createChannels(this)
        com.example.alarm.AlarmScheduler.setupSmartRemindersWorkManager(this)

        setContent {
            val context = LocalContext.current

            // Reactive settings collected from ViewModel (syncs across devices via Firestore)
            val themeMode by viewModel.themeMode.collectAsState()
            val accentOption by viewModel.accentOption.collectAsState()
            val fontScale by viewModel.fontScale.collectAsState()
            val persianDigits by viewModel.persianDigits.collectAsState()

            // Notification permission request for Android 13+
            val permissionLauncher = rememberLauncherForActivityResult(
                contract = ActivityResultContracts.RequestPermission()
            ) { /* Permission result handled */ }

            LaunchedEffect(Unit) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    if (ContextCompat.checkSelfPermission(
                            context,
                            Manifest.permission.POST_NOTIFICATIONS
                        ) != PackageManager.PERMISSION_GRANTED
                    ) {
                        permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                    }
                }
            }

            DataStoreMaterialTheme(
                preferencesManager = viewModel.settings.preferencesManager,
                fallbackThemeMode = themeMode,
                fallbackAccentOption = accentOption,
                fallbackFontScale = fontScale
            ) {
                // Persian language requires RTL layout
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                    MainScreen(
                        viewModel = viewModel,
                        persianDigits = persianDigits,
                        onThemeModeChange = { viewModel.setThemeMode(it) },
                        onAccentChange = { viewModel.setAccentOption(it) },
                        onFontScaleChange = { viewModel.setFontScale(it) },
                        onPersianDigitsChange = { viewModel.setPersianDigits(it) }
                    )
                }
            }
        }
    }
}

@Composable
fun MainScreen(
    viewModel: TaskViewModel,
    persianDigits: Boolean,
    onThemeModeChange: (ThemeMode) -> Unit,
    onAccentChange: (AccentOption) -> Unit,
    onFontScaleChange: (FontScaleOption) -> Unit,
    onPersianDigitsChange: (Boolean) -> Unit
) {
    val currentTab by viewModel.currentTab.collectAsState()
    val allTasks by viewModel.allTasks.collectAsState()
    val filteredTasks by viewModel.filteredTasks.collectAsState()
    val filter by viewModel.filter.collectAsState()
    val selectedCalendarDate by viewModel.selectedCalendarDate.collectAsState()
    val aiAdvice by viewModel.aiAdvice.collectAsState()
    val isAiLoading by viewModel.isAiLoading.collectAsState()
    val syncMessage by viewModel.syncMessage.collectAsState()
    val syncState by viewModel.syncState.collectAsState()

    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(syncMessage) {
        syncMessage?.let {
            snackbarHostState.showSnackbar(it)
            viewModel.clearSyncMessage()
        }
    }

    // Task Edit / Add Dialog State
    var showEditDialog by remember { mutableStateOf(false) }
    var taskToEdit by remember { mutableStateOf<TaskEntity?>(null) }
    var defaultDateForNewTask by remember { mutableStateOf<JalaliDate?>(null) }
    var defaultPriorityForNewTask by remember { mutableStateOf<TaskPriority?>(null) }

    val haptic = rememberAppHaptic()
    val navController = rememberNavController()
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route ?: MainTab.TASKS.name

    val navigateToTab: (MainTab) -> Unit = { targetTab ->
        if (targetTab == MainTab.CALENDAR) {
            haptic.onOpenCalendar()
        } else {
            haptic.onLightTick()
        }
        viewModel.selectTab(targetTab)
        if (currentRoute != targetTab.name) {
            navController.navigate(targetTab.name) {
                popUpTo(navController.graph.findStartDestination().id) {
                    saveState = true
                }
                launchSingleTop = true
                restoreState = true
            }
        }
    }

    LaunchedEffect(currentTab) {
        if (currentRoute != currentTab.name) {
            navController.navigate(currentTab.name) {
                popUpTo(navController.graph.findStartDestination().id) {
                    saveState = true
                }
                launchSingleTop = true
                restoreState = true
            }
        }
    }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        snackbarHost = { SnackbarHost(snackbarHostState) },
        bottomBar = {
            NavigationBar {
                NavigationBarItem(
                    selected = currentRoute == MainTab.TASKS.name,
                    onClick = { navigateToTab(MainTab.TASKS) },
                    icon = {
                        Icon(
                            imageVector = if (currentRoute == MainTab.TASKS.name) Icons.Default.CheckCircle else Icons.Default.CheckCircleOutline,
                            contentDescription = "وظایف"
                        )
                    },
                    label = { Text("وظایف") },
                    modifier = Modifier.testTag("tab_tasks")
                )

                NavigationBarItem(
                    selected = currentRoute == MainTab.CALENDAR.name,
                    onClick = { navigateToTab(MainTab.CALENDAR) },
                    icon = {
                        Icon(
                            imageVector = Icons.Default.CalendarMonth,
                            contentDescription = "تقویم"
                        )
                    },
                    label = { Text("تقویم شمسی") },
                    modifier = Modifier.testTag("tab_calendar")
                )

                NavigationBarItem(
                    selected = currentRoute == MainTab.NOTES.name,
                    onClick = { navigateToTab(MainTab.NOTES) },
                    icon = {
                        Icon(
                            imageVector = Icons.Default.Description,
                            contentDescription = "یادداشت‌ها"
                        )
                    },
                    label = { Text("یادداشت‌ها") },
                    modifier = Modifier.testTag("tab_notes")
                )

                NavigationBarItem(
                    selected = currentRoute == MainTab.ANALYTICS.name,
                    onClick = { navigateToTab(MainTab.ANALYTICS) },
                    icon = {
                        Icon(
                            imageVector = Icons.Default.Assessment,
                            contentDescription = "گزارش"
                        )
                    },
                    label = { Text("گزارش") },
                    modifier = Modifier.testTag("tab_analytics")
                )

                NavigationBarItem(
                    selected = currentRoute == MainTab.AI_PLANNER.name,
                    onClick = { navigateToTab(MainTab.AI_PLANNER) },
                    icon = {
                        Icon(
                            imageVector = Icons.Default.AutoAwesome,
                            contentDescription = "هوشمند"
                        )
                    },
                    label = { Text("یادآور هوشمند") },
                    modifier = Modifier.testTag("tab_ai")
                )

                NavigationBarItem(
                    selected = currentRoute == MainTab.SETTINGS.name,
                    onClick = { navigateToTab(MainTab.SETTINGS) },
                    icon = {
                        Icon(
                            imageVector = Icons.Default.Settings,
                            contentDescription = "تنظیمات"
                        )
                    },
                    label = { Text("تنظیمات") },
                    modifier = Modifier.testTag("tab_settings")
                )
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            NavHost(
                navController = navController,
                startDestination = MainTab.TASKS.name,
                enterTransition = {
                    slideIntoContainer(
                        towards = AnimatedContentTransitionScope.SlideDirection.Start,
                        animationSpec = tween(durationMillis = 280, easing = FastOutSlowInEasing),
                        initialOffset = { it / 6 }
                    ) + fadeIn(
                        animationSpec = tween(durationMillis = 280, easing = FastOutSlowInEasing),
                        initialAlpha = 0.4f
                    ) + scaleIn(
                        animationSpec = tween(durationMillis = 280, easing = FastOutSlowInEasing),
                        initialScale = 0.98f
                    )
                },
                exitTransition = {
                    slideOutOfContainer(
                        towards = AnimatedContentTransitionScope.SlideDirection.Start,
                        animationSpec = tween(durationMillis = 240, easing = FastOutSlowInEasing),
                        targetOffset = { -it / 6 }
                    ) + fadeOut(
                        animationSpec = tween(durationMillis = 240, easing = FastOutSlowInEasing),
                        targetAlpha = 0f
                    ) + scaleOut(
                        animationSpec = tween(durationMillis = 240, easing = FastOutSlowInEasing),
                        targetScale = 0.98f
                    )
                },
                popEnterTransition = {
                    slideIntoContainer(
                        towards = AnimatedContentTransitionScope.SlideDirection.End,
                        animationSpec = tween(durationMillis = 280, easing = FastOutSlowInEasing),
                        initialOffset = { -it / 6 }
                    ) + fadeIn(
                        animationSpec = tween(durationMillis = 280, easing = FastOutSlowInEasing),
                        initialAlpha = 0.4f
                    ) + scaleIn(
                        animationSpec = tween(durationMillis = 280, easing = FastOutSlowInEasing),
                        initialScale = 0.98f
                    )
                },
                popExitTransition = {
                    slideOutOfContainer(
                        towards = AnimatedContentTransitionScope.SlideDirection.End,
                        animationSpec = tween(durationMillis = 240, easing = FastOutSlowInEasing),
                        targetOffset = { it / 6 }
                    ) + fadeOut(
                        animationSpec = tween(durationMillis = 240, easing = FastOutSlowInEasing),
                        targetAlpha = 0f
                    ) + scaleOut(
                        animationSpec = tween(durationMillis = 240, easing = FastOutSlowInEasing),
                        targetScale = 0.98f
                    )
                }
            ) {
                composable(MainTab.TASKS.name) {
                    TaskListView(
                        tasks = filteredTasks,
                        allTasks = allTasks,
                        allTasksCount = allTasks.size,
                        filter = filter,
                        persianDigits = persianDigits,
                        onFilterChange = { cat, pri, comp, search, timeRange, sortOption ->
                            viewModel.updateFilter(cat, pri, comp, search, timeRange, sortOption)
                        },
                        onResetFilter = { viewModel.resetFilter() },
                        onToggleComplete = { viewModel.toggleTaskCompletion(it) },
                        onEditTask = {
                            taskToEdit = it
                            defaultDateForNewTask = null
                            showEditDialog = true
                        },
                        onDeleteTask = { viewModel.deleteTask(it) },
                        onAddNewTask = {
                            taskToEdit = null
                            defaultDateForNewTask = null
                            defaultPriorityForNewTask = null
                            showEditDialog = true
                        },
                        onAddNewTaskWithPriority = { priority ->
                            taskToEdit = null
                            defaultDateForNewTask = null
                            defaultPriorityForNewTask = priority
                            showEditDialog = true
                        },
                        onAddNewTaskForDate = { date ->
                            taskToEdit = null
                            defaultDateForNewTask = date
                            defaultPriorityForNewTask = null
                            showEditDialog = true
                        }
                    )
                }

                composable(MainTab.CALENDAR.name) {
                    CalendarView(
                        persianDigits = persianDigits,
                        initialDate = selectedCalendarDate
                    )
                }

                composable(MainTab.NOTES.name) {
                    NotesView(
                        viewModel = viewModel
                    )
                }

                composable(MainTab.ANALYTICS.name) {
                    WeeklyReportView(
                        tasks = allTasks,
                        persianDigits = persianDigits
                    )
                }

                composable(MainTab.AI_PLANNER.name) {
                    AiPlannerView(
                        tasks = allTasks,
                        aiAdvice = aiAdvice,
                        isLoading = isAiLoading,
                        onRequestAdvice = { viewModel.requestAiAdvice() }
                    )
                }

                composable(MainTab.SETTINGS.name) {
                    SettingsView(
                        settings = viewModel.settings,
                        tasks = allTasks,
                        syncState = syncState,
                        onThemeModeChange = onThemeModeChange,
                        onAccentChange = onAccentChange,
                        onFontScaleChange = onFontScaleChange,
                        onPersianDigitsChange = onPersianDigitsChange,
                        onRealtimeSyncToggle = { viewModel.setRealtimeSyncEnabled(it) },
                        onSyncIdChange = { viewModel.updateSyncId(it) },
                        onCloudSync = { viewModel.performCloudSync() },
                        onImportEncrypted = { payload, pass, callback ->
                            viewModel.importEncryptedData(payload, pass, callback)
                        }
                    )
                }
            }
        }
    }

    // Dialog for creating / editing tasks
    if (showEditDialog) {
        TaskEditDialog(
            initialTask = taskToEdit,
            defaultJalaliDate = defaultDateForNewTask,
            defaultPriority = defaultPriorityForNewTask,
            onDismiss = { showEditDialog = false },
            onSave = { id, title, description, category, priority, dueDateJalali, dueTime, hasAlarm ->
                viewModel.saveTask(
                    id = id,
                    title = title,
                    description = description,
                    category = category,
                    priority = priority,
                    dueDateJalali = dueDateJalali,
                    dueTime = dueTime,
                    hasAlarm = hasAlarm
                )
            }
        )
    }
}
