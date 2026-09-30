package com.example

import android.content.Intent
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.activity.viewModels
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.calendar.JalaliCalendar
import com.example.calendar.JalaliDate
import com.example.data.TaskEntity
import com.example.security.BiometricAuthManager
import com.example.ui.AppViewModel
import com.example.ui.AssistantViewModel
import com.example.ui.CalendarViewModel
import com.example.ui.NotesViewModel
import com.example.ui.SettingsViewModel
import com.example.ui.TaskCrudViewModel
import com.example.ui.TaskViewModel
import com.example.ui.components.AddTaskBottomSheet
import com.example.ui.components.AuthWelcomeDialog
import com.example.ui.components.BiometricScreenLock
import com.example.ui.components.LottieCompletionCelebrationOverlay
import com.example.ui.components.TaskEditDialog
import com.example.ui.navigation.AppNavHost
import com.example.ui.navigation.AppRoute
import com.example.ui.navigation.AppScreenModels
import com.example.ui.navigation.LaunchAction
import com.example.ui.navigation.MainBottomBar
import com.example.ui.navigation.navigateToTab
import com.example.ui.navigation.tabForRoute
import com.example.ui.theme.TaskyarTheme
import com.example.ui.util.*
import com.example.widget.TodayHighPriorityWidgetProvider
import androidx.compose.ui.res.stringResource

class MainActivity : FragmentActivity() {

    private val appViewModel: AppViewModel by viewModels()
    private val viewModel: TaskViewModel by viewModels()
    private val settingsViewModel: SettingsViewModel by viewModels()
    private val notesViewModel: NotesViewModel by viewModels()
    private val calendarViewModel: CalendarViewModel by viewModels()
    private val assistantViewModel: AssistantViewModel by viewModels()
    private val taskCrudViewModel: TaskCrudViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        // A recreated activity (rotation, process death) already handled its launch intent;
        // reading the extras again used to reopen the task or the add sheet on every rotation.
        if (savedInstanceState == null) handleLaunchIntent(intent)

        setContent {
            val themeMode by appViewModel.themeMode.collectAsStateWithLifecycle()
            val themePreset by appViewModel.themePreset.collectAsStateWithLifecycle()
            val pureBlack by appViewModel.pureBlack.collectAsStateWithLifecycle()
            val isDarkTheme = themeMode.isDark(systemDark = isSystemInDarkTheme())
            val launchAction by appViewModel.launchAction.collectAsStateWithLifecycle()
            val isSecureScreenEnabled by appViewModel.isSecureScreenEnabled.collectAsStateWithLifecycle()
            val isAppUnlocked by appViewModel.isAppUnlocked.collectAsStateWithLifecycle()
            val showConfettiBurst by viewModel.showConfettiBurst.collectAsStateWithLifecycle()
            val showAllDoneCelebration by viewModel.showAllDoneCelebration.collectAsStateWithLifecycle()
            val todayPendingCount by viewModel.todayPendingCount.collectAsStateWithLifecycle()
            val isFirstLaunchAuthDone by appViewModel.isFirstLaunchAuthDone.collectAsStateWithLifecycle()
            val isLockStateResolved by appViewModel.isLockStateResolved.collectAsStateWithLifecycle()
            val hasPendingReminders by appViewModel.hasPendingReminders.collectAsStateWithLifecycle()

            // Kept outside the lock branch so the back stack survives the lock screen.
            val navController = rememberNavController()
            val backStackEntry by navController.currentBackStackEntryAsState()
            val currentRoute = backStackEntry?.destination?.route
            val selectedTab = tabForRoute(currentRoute)
            val screenModels = remember {
                AppScreenModels(viewModel, settingsViewModel, notesViewModel, calendarViewModel, assistantViewModel, taskCrudViewModel)
            }

            // Dialog state is saveable: the open task is stored by id and reloaded after
            // rotation, and the add sheet by its date. Previously both closed on rotation.
            var editingTaskId by rememberSaveable { mutableStateOf<Long?>(null) }
            var editingTask by remember { mutableStateOf<TaskEntity?>(null) }
            var addTaskDate by rememberSaveable { mutableStateOf<String?>(null) }
            var authErrorMessage by remember { mutableStateOf<String?>(null) }
            val taskListState by viewModel.taskListState.collectAsState()
            val taskTagSuggestions = remember(taskListState.tagCounts) { taskListState.tagCounts.map { it.first } }
            var welcomeDismissed by rememberSaveable { mutableStateOf(false) }
            val showAuthWelcomeDialog = !isFirstLaunchAuthDone && !welcomeDismissed

            fun openEditor(task: TaskEntity) {
                editingTask = task
                editingTaskId = task.id
            }
            fun closeEditor() {
                editingTaskId = null
                editingTask = null
            }
            fun openAddTask(date: JalaliDate?) {
                addTaskDate = (date ?: JalaliCalendar.now()).formatNumeric(persianDigits = false)
            }

            LaunchedEffect(editingTaskId) {
                val id = editingTaskId
                if (id != null && editingTask?.id != id) {
                    appViewModel.loadTask(id) { loaded -> if (editingTaskId == id) editingTask = loaded }
                }
            }

            val biometricManager = remember { BiometricAuthManager(this@MainActivity) }
            val biometricCap = remember {
                runCatching { biometricManager.checkCapability() }
                    .getOrDefault(com.example.security.BiometricCapability.NOT_SUPPORTED)
            }
            // The lock only applies when the device can actually authenticate; otherwise the
            // user would be locked out of their own data with no way back in.
            val canAuthenticate = biometricCap == com.example.security.BiometricCapability.AVAILABLE
            // isAppUnlocked already reflects the preference: AppLockController unlocks
            // immediately when the lock is disabled, and starts locked otherwise, so protected
            // content never flashes on cold start.
            val isLocked = !isAppUnlocked && canAuthenticate

            // FLAG_SECURE blocks screenshots, screen recording and the Recents thumbnail.
            // Enabled by the "secure screen" setting and always while the lock screen is showing.
            LaunchedEffect(isSecureScreenEnabled, isLocked) {
                if (isSecureScreenEnabled || isLocked) {
                    window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
                } else {
                    window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
                }
            }

            // Android 13+: reminders need the runtime notification permission.
            val notificationPermissionLauncher = androidx.activity.compose.rememberLauncherForActivityResult(
                androidx.activity.result.contract.ActivityResultContracts.RequestPermission()
            ) { /* The reminder worker re-checks the permission at fire time. */ }
            var askedNotificationPermission by rememberSaveable { mutableStateOf(false) }
            LaunchedEffect(hasPendingReminders) {
                if (hasPendingReminders && !askedNotificationPermission &&
                    android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU &&
                    androidx.core.content.ContextCompat.checkSelfPermission(
                        this@MainActivity, android.Manifest.permission.POST_NOTIFICATIONS
                    ) != android.content.pm.PackageManager.PERMISSION_GRANTED
                ) {
                    askedNotificationPermission = true
                    notificationPermissionLauncher.launch(android.Manifest.permission.POST_NOTIFICATIONS)
                }
            }

            // Opened from a reminder notification or the widget. Applied only once unlocked,
            // then consumed so it is not replayed.
            LaunchedEffect(launchAction, isLockStateResolved, isLocked) {
                val action = launchAction ?: return@LaunchedEffect
                if (!isLockStateResolved || isLocked) return@LaunchedEffect
                when (action) {
                    LaunchAction.AddTask -> openAddTask(null)
                    is LaunchAction.OpenTask -> {
                        // Keep the dialog if that task is already open; otherwise load it.
                        if (editingTask?.id != action.taskId) editingTask = null
                        editingTaskId = action.taskId
                    }
                }
                appViewModel.consumeLaunchAction()
            }

            val triggerAuthentication = remember(biometricManager) {
                {
                    biometricManager.authenticate(
                        activity = this@MainActivity,
                        title = "ورود امن به GMTask",
                        subtitle = "برای دسترسی به وظایف، تقویم و یادداشت‌ها هویت خود را تایید کنید",
                        onSuccess = {
                            appViewModel.onAuthenticated()
                            authErrorMessage = null
                        },
                        onError = { error ->
                            authErrorMessage = error
                        }
                    )
                }
            }

            // Auto-lock and "today" refresh follow the app's foreground/background transitions.
            val lifecycleOwner = LocalLifecycleOwner.current
            DisposableEffect(lifecycleOwner) {
                val observer = LifecycleEventObserver { _, event ->
                    when (event) {
                        Lifecycle.Event.ON_STOP -> appViewModel.onAppBackgrounded()
                        Lifecycle.Event.ON_START -> appViewModel.onAppForegrounded()
                        else -> Unit
                    }
                }
                lifecycleOwner.lifecycle.addObserver(observer)
                onDispose {
                    lifecycleOwner.lifecycle.removeObserver(observer)
                }
            }

            LaunchedEffect(isLocked) {
                if (isLocked) triggerAuthentication()
            }

            TaskyarTheme(darkTheme = isDarkTheme, preset = themePreset, pureBlack = pureBlack) {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    if (!isLockStateResolved) {
                        // Until the lock preference is read, show nothing rather than flash content.
                    } else if (isLocked) {
                        BiometricScreenLock(
                            onUnlockClick = { triggerAuthentication() },
                            errorMessage = authErrorMessage,
                            biometricCapability = biometricCap
                        )
                    } else {
                        val haptic = androidx.compose.ui.platform.LocalHapticFeedback.current
                        Scaffold(
                            bottomBar = {
                                MainBottomBar(
                                    selectedTab = selectedTab,
                                    todayPendingCount = todayPendingCount,
                                    onSelectTab = navController::navigateToTab
                                )
                            },
                            floatingActionButton = {
                                AnimatedVisibility(
                                    visible = currentRoute == AppRoute.CALENDAR,
                                    enter = scaleIn() + fadeIn(),
                                    exit = scaleOut() + fadeOut()
                                ) {
                                    ExtendedFloatingActionButton(
                                        onClick = {
                                            haptic.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.TextHandleMove)
                                            openAddTask(null)
                                        },
                                        icon = { Icon(imageVector = Icons.Default.Add, contentDescription = null) },
                                        text = { Text(text = stringResource(R.string.add_task_bottom_sheet_01), fontWeight = FontWeight.Bold, fontSize = 14.sp) },
                                        containerColor = MaterialTheme.colorScheme.primary,
                                        contentColor = MaterialTheme.colorScheme.onPrimary,
                                        elevation = FloatingActionButtonDefaults.elevation(defaultElevation = 6.dp),
                                        modifier = Modifier
                                            .pressScaleEffect(pressedScale = 0.94f)
                                            .testTag("fab_add_task_calendar")
                                    )
                                }
                            },
                            floatingActionButtonPosition = FabPosition.End,
                            contentWindowInsets = WindowInsets.systemBars
                        ) { innerPadding ->
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(innerPadding)
                                    // Screens have their own Scaffolds/top bars; without this they
                                    // padded for the status bar a second time (empty band on top).
                                    .consumeWindowInsets(innerPadding)
                            ) {
                                AppNavHost(
                                    navController = navController,
                                    models = screenModels,
                                    onEditTask = ::openEditor,
                                    onAddTask = ::openAddTask,
                                    modifier = Modifier.fillMaxSize()
                                )

                                addTaskDate?.let { date ->
                                    AddTaskBottomSheet(
                                        initialDate = JalaliDate.parse(date) ?: JalaliCalendar.now(),
                                        tagSuggestions = taskTagSuggestions,
                                        onSave = { newTask ->
                                            viewModel.saveTask(newTask)
                                            addTaskDate = null
                                        },
                                        onDismiss = { addTaskDate = null }
                                    )
                                }

                                editingTask?.let { task ->
                                    TaskEditDialog(
                                        task = task,
                                        tagSuggestions = taskTagSuggestions,
                                        onSave = { updated ->
                                            viewModel.saveTask(updated)
                                            closeEditor()
                                        },
                                        onDismiss = ::closeEditor,
                                        onDelete = { toDelete ->
                                            viewModel.deleteTask(toDelete)
                                            closeEditor()
                                        }
                                    )
                                }

                                // Lottie Celebration Overlays
                                LottieCompletionCelebrationOverlay(
                                    showConfettiBurst = showConfettiBurst,
                                    showAllDoneCelebration = showAllDoneCelebration,
                                    onDismissBurst = { viewModel.dismissConfettiBurst() },
                                    onDismissAllDone = { viewModel.dismissAllDoneCelebration() }
                                )

                                // First Launch Google & Guest Auth Welcome Dialog
                                if (showAuthWelcomeDialog) {
                                    AuthWelcomeDialog(
                                        isOpen = true,
                                        onDismiss = {
                                            appViewModel.setFirstLaunchAuthDone(true)
                                            welcomeDismissed = true
                                        },
                                        onAuthSuccess = {
                                            appViewModel.setFirstLaunchAuthDone(true)
                                            welcomeDismissed = true
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleLaunchIntent(intent)
    }

    private fun handleLaunchIntent(intent: Intent?) {
        intent ?: return
        LaunchAction.from(
            openAddTask = intent.getBooleanExtra(TodayHighPriorityWidgetProvider.EXTRA_OPEN_ADD_TASK, false),
            openTaskId = intent.getLongExtra(com.example.worker.NotificationWorker.EXTRA_OPEN_TASK_ID, 0L)
        )?.let(appViewModel::onLaunchAction)
    }
}
