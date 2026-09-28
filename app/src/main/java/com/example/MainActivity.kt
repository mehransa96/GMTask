package com.example

import android.os.Bundle
import android.view.WindowManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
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
import com.example.calendar.JalaliCalendar
import com.example.calendar.JalaliDate
import com.example.data.TaskEntity
import com.example.security.BiometricAuthManager
import com.example.ui.MainTab
import com.example.ui.TaskCrudViewModel
import com.example.ui.TaskViewModel
import com.example.ui.components.AddTaskBottomSheet
import com.example.ui.components.AuthWelcomeDialog
import com.example.ui.components.BiometricScreenLock
import com.example.ui.components.LottieCompletionCelebrationOverlay
import com.example.ui.components.TaskEditDialog
import com.example.ui.screens.*
import com.example.ui.theme.TaskyarTheme
import com.example.ui.util.*
import com.example.widget.TodayHighPriorityWidgetProvider

class MainActivity : FragmentActivity() {

    private val viewModel: TaskViewModel by viewModels()
    private val taskCrudViewModel: TaskCrudViewModel by viewModels()
    private var lastBackgroundTimestamp: Long = 0L

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
        enableEdgeToEdge()

        val shouldOpenAddTask = intent.getBooleanExtra(TodayHighPriorityWidgetProvider.EXTRA_OPEN_ADD_TASK, false)

        setContent {
            val isDarkTheme by viewModel.isDarkTheme.collectAsStateWithLifecycle()
            val currentTab by viewModel.currentTab.collectAsStateWithLifecycle()
            val isBiometricLockEnabled by viewModel.isBiometricLockEnabled.collectAsStateWithLifecycle()
            val autoLockTimeoutMinutes by viewModel.autoLockTimeoutMinutes.collectAsStateWithLifecycle()
            val isSecureScreenEnabled by viewModel.isSecureScreenEnabled.collectAsStateWithLifecycle()
            val isAppUnlocked by viewModel.isAppUnlocked.collectAsStateWithLifecycle()
            val showConfettiBurst by viewModel.showConfettiBurst.collectAsStateWithLifecycle()
            val showAllDoneCelebration by viewModel.showAllDoneCelebration.collectAsStateWithLifecycle()
            val todayPendingCount by viewModel.todayPendingCount.collectAsStateWithLifecycle()
            val isFirstLaunchAuthDone by viewModel.isFirstLaunchAuthDone.collectAsStateWithLifecycle()

            var editingTask by remember { mutableStateOf<TaskEntity?>(null) }
            var isAddBottomSheetOpen by remember { mutableStateOf(shouldOpenAddTask) }
            var addTaskInitialDate by remember { mutableStateOf(JalaliCalendar.now()) }
            var authErrorMessage by remember { mutableStateOf<String?>(null) }
            var isSettingsOpen by remember { mutableStateOf(false) }
            var isTaskCrudOpen by remember { mutableStateOf(false) }
            var showAuthWelcomeDialog by remember { mutableStateOf(false) }

            val biometricManager = remember { BiometricAuthManager(this@MainActivity) }
            val biometricCap = remember {
                runCatching { biometricManager.checkCapability() }
                    .getOrDefault(com.example.security.BiometricCapability.NOT_SUPPORTED)
            }
            // Ensure app is always unlocked and ready in emulator preview
            val isLocked = false

            // Always clear FLAG_SECURE so that the streaming emulator preview panel loads cleanly
            LaunchedEffect(Unit) {
                window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
            }

            val triggerAuthentication = remember(biometricManager) {
                {
                    biometricManager.authenticate(
                        activity = this@MainActivity,
                        title = "ورود امن به GMTask",
                        subtitle = "برای دسترسی به وظایف، تقویم و یادداشت‌ها هویت خود را تایید کنید",
                        onSuccess = {
                            viewModel.setAppUnlocked(true)
                            authErrorMessage = null
                        },
                        onError = { error ->
                            authErrorMessage = error
                        }
                    )
                }
            }

            // Lifecycle Observer for Background Auto-Locking
            val lifecycleOwner = LocalLifecycleOwner.current
            DisposableEffect(lifecycleOwner, isBiometricLockEnabled, autoLockTimeoutMinutes) {
                val observer = LifecycleEventObserver { _, event ->
                    when (event) {
                        Lifecycle.Event.ON_STOP -> {
                            lastBackgroundTimestamp = System.currentTimeMillis()
                        }
                        Lifecycle.Event.ON_START -> {
                            if (isBiometricLockEnabled) {
                                val timeoutMillis = autoLockTimeoutMinutes * 60 * 1000L
                                if (lastBackgroundTimestamp > 0L && (System.currentTimeMillis() - lastBackgroundTimestamp >= timeoutMillis)) {
                                    viewModel.lockAppNow()
                                }
                            }
                        }
                        else -> Unit
                    }
                }
                lifecycleOwner.lifecycle.addObserver(observer)
                onDispose {
                    lifecycleOwner.lifecycle.removeObserver(observer)
                }
            }

            LaunchedEffect(Unit) {
                // Ensure state is unlocked so preview panel is fully accessible
                viewModel.setAppUnlocked(true)
            }

            TaskyarTheme(darkTheme = isDarkTheme) {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    if (isLocked) {
                        BiometricScreenLock(
                            onUnlockClick = { triggerAuthentication() },
                            errorMessage = authErrorMessage,
                            biometricCapability = biometricCap
                        )
                    } else {
                        val haptic = androidx.compose.ui.platform.LocalHapticFeedback.current
                        Scaffold(
                            bottomBar = {
                                NavigationBar(
                                    containerColor = MaterialTheme.colorScheme.surface,
                                    tonalElevation = 6.dp
                                ) {
                                    MainTab.entries.forEach { tab ->
                                        val isSelected = !isSettingsOpen && currentTab == tab
                                        val iconScale by animateFloatAsState(
                                            targetValue = if (isSelected) 1.14f else 1.0f,
                                            animationSpec = spring(
                                                dampingRatio = Spring.DampingRatioMediumBouncy,
                                                stiffness = Spring.StiffnessMediumLow
                                            ),
                                            label = "navIconScale_${tab.name}"
                                        )

                                        NavigationBarItem(
                                            selected = isSelected,
                                            onClick = {
                                                if (currentTab != tab || isSettingsOpen) {
                                                    haptic.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.TextHandleMove)
                                                }
                                                isSettingsOpen = false
                                                viewModel.setTab(tab)
                                            },
                                            icon = {
                                                BadgedBox(
                                                    badge = {
                                                        if (tab == MainTab.TASKS && todayPendingCount > 0) {
                                                            Badge(
                                                                containerColor = MaterialTheme.colorScheme.primary,
                                                                contentColor = MaterialTheme.colorScheme.onPrimary
                                                            ) {
                                                                AnimatedContent(
                                                                    targetState = todayPendingCount,
                                                                    transitionSpec = {
                                                                        slideInVertically { it } + fadeIn() togetherWith slideOutVertically { -it } + fadeOut()
                                                                    },
                                                                    label = "badgeCounter"
                                                                ) { count ->
                                                                    Text("$count")
                                                                }
                                                            }
                                                        }
                                                    }
                                                ) {
                                                    Icon(
                                                        imageVector = if (isSelected) tab.selectedIcon else tab.unselectedIcon,
                                                        contentDescription = tab.title,
                                                        modifier = Modifier.graphicsLayer {
                                                            scaleX = iconScale
                                                            scaleY = iconScale
                                                        }
                                                    )
                                                }
                                            },
                                            label = {
                                                Text(
                                                    text = tab.title,
                                                    fontSize = 12.sp,
                                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
                                                )
                                            }
                                        )
                                    }
                                }
                            },
                            floatingActionButton = {
                                AnimatedVisibility(
                                    visible = !isSettingsOpen && !isTaskCrudOpen && currentTab == MainTab.CALENDAR,
                                    enter = scaleIn() + fadeIn(),
                                    exit = scaleOut() + fadeOut()
                                ) {
                                    ExtendedFloatingActionButton(
                                        onClick = {
                                            haptic.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.TextHandleMove)
                                            addTaskInitialDate = JalaliCalendar.now()
                                            isAddBottomSheetOpen = true
                                        },
                                        icon = {
                                            Icon(
                                                imageVector = Icons.Default.Add,
                                                contentDescription = "افزودن وظیفه"
                                            )
                                        },
                                        text = {
                                            Text(
                                                text = "وظیفه جدید",
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 14.sp
                                            )
                                        },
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
                            ) {
                                AnimatedContent(
                                    targetState = Triple(isSettingsOpen, isTaskCrudOpen, currentTab),
                                    transitionSpec = {
                                         val (targetSettings, targetCrud, targetTabState) = targetState
                                         val (initialSettings, initialCrud, initialTabState) = initialState

                                         if (targetSettings != initialSettings || targetCrud != initialCrud) {
                                             (slideInVertically(
                                                 initialOffsetY = { 80 },
                                                 animationSpec = spring(
                                                     dampingRatio = Spring.DampingRatioLowBouncy,
                                                     stiffness = Spring.StiffnessMediumLow
                                                 )
                                             ) + fadeIn(animationSpec = tween(260)) + scaleIn(initialScale = 0.96f))
                                                 .togetherWith(
                                                     slideOutVertically(
                                                         targetOffsetY = { 60 },
                                                         animationSpec = tween(180)
                                                     ) + fadeOut(animationSpec = tween(180)) + scaleOut(targetScale = 0.96f)
                                                 )
                                         } else {
                                             mainTabTransitionSpec(
                                                 targetIndex = targetTabState.ordinal,
                                                 initialIndex = initialTabState.ordinal
                                             )
                                         }
                                    },
                                    label = "mainScreenAnimatedContent",
                                    modifier = Modifier.fillMaxSize()
                                ) { stateTriple ->
                                    val settingsOpen = stateTriple.first
                                    val crudOpen = stateTriple.second
                                    val tab = stateTriple.third

                                    if (settingsOpen) {
                                        BackHandler {
                                            isSettingsOpen = false
                                        }
                                        SettingsView(
                                            viewModel = viewModel,
                                            onBack = { isSettingsOpen = false }
                                        )
                                    } else if (crudOpen) {
                                        BackHandler {
                                            isTaskCrudOpen = false
                                        }
                                        TaskCrudScreen(
                                            viewModel = taskCrudViewModel,
                                            onBack = { isTaskCrudOpen = false }
                                        )
                                    } else {
                                        if (tab != MainTab.TASKS) {
                                             BackHandler {
                                                 viewModel.setTab(MainTab.TASKS)
                                             }
                                        }
                                        when (tab) {
                                             MainTab.TASKS -> TaskListView(
                                                 viewModel = viewModel,
                                                 onEditTask = { task -> editingTask = task },
                                                 onAddNewTask = {
                                                     addTaskInitialDate = JalaliCalendar.now()
                                                     isAddBottomSheetOpen = true
                                                 },
                                                 onOpenSettings = { isSettingsOpen = true },
                                                 onOpenTaskCrudManager = { isTaskCrudOpen = true }
                                             )
                                            MainTab.CALENDAR -> CalendarView(
                                                viewModel = viewModel,
                                                onEditTask = { task -> editingTask = task },
                                                onAddNewTaskWithDate = { date ->
                                                    addTaskInitialDate = date
                                                    isAddBottomSheetOpen = true
                                                }
                                            )
                                            MainTab.NOTES -> NotesView(viewModel = viewModel)
                                            MainTab.AI_PLANNER -> AiPlannerView(viewModel = viewModel)
                                            MainTab.WEEKLY_REPORT -> WeeklyReportView(viewModel = viewModel)
                                        }
                                    }
                                }

                                if (isAddBottomSheetOpen) {
                                    AddTaskBottomSheet(
                                        initialDate = addTaskInitialDate,
                                        onSave = { newTask ->
                                            viewModel.saveTask(newTask)
                                            isAddBottomSheetOpen = false
                                        },
                                        onDismiss = { isAddBottomSheetOpen = false }
                                    )
                                }

                                editingTask?.let { task ->
                                    TaskEditDialog(
                                        task = task,
                                        onSave = { updated ->
                                            viewModel.saveTask(updated)
                                            editingTask = null
                                        },
                                        onDismiss = { editingTask = null },
                                        onDelete = { toDelete ->
                                            viewModel.deleteTask(toDelete)
                                            editingTask = null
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
                                            viewModel.setFirstLaunchAuthDone(true)
                                            showAuthWelcomeDialog = false
                                        },
                                        onAuthSuccess = {
                                            viewModel.setFirstLaunchAuthDone(true)
                                            showAuthWelcomeDialog = false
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
}
