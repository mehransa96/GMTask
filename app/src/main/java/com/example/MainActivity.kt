package com.example

import android.os.Bundle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.calendar.JalaliCalendar
import com.example.calendar.JalaliDate
import com.example.data.TaskEntity
import com.example.security.BiometricAuthManager
import com.example.ui.MainTab
import com.example.ui.TaskViewModel
import com.example.ui.components.LottieCompletionCelebrationOverlay
import com.example.ui.components.TaskEditDialog
import com.example.ui.screens.*
import com.example.ui.theme.TaskyarTheme
import com.example.widget.TodayHighPriorityWidgetProvider

class MainActivity : FragmentActivity() {

    private val viewModel: TaskViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val shouldOpenAddTask = intent.getBooleanExtra(TodayHighPriorityWidgetProvider.EXTRA_OPEN_ADD_TASK, false)

        setContent {
            val isDarkTheme by viewModel.isDarkTheme.collectAsStateWithLifecycle()
            val currentTab by viewModel.currentTab.collectAsStateWithLifecycle()
            val isBiometricLockEnabled by viewModel.isBiometricLockEnabled.collectAsStateWithLifecycle()
            val isAppUnlocked by viewModel.isAppUnlocked.collectAsStateWithLifecycle()
            val showConfettiBurst by viewModel.showConfettiBurst.collectAsStateWithLifecycle()
            val showAllDoneCelebration by viewModel.showAllDoneCelebration.collectAsStateWithLifecycle()
            val todayPendingCount by viewModel.todayPendingCount.collectAsStateWithLifecycle()

            var editingTask by remember { mutableStateOf<TaskEntity?>(null) }
            var isAddDialogOpen by remember { mutableStateOf(shouldOpenAddTask) }
            var addTaskInitialDate by remember { mutableStateOf(JalaliCalendar.now()) }
            var authErrorMessage by remember { mutableStateOf<String?>(null) }
            var isSettingsOpen by remember { mutableStateOf(false) }

            val isLocked = isBiometricLockEnabled && !isAppUnlocked

            LaunchedEffect(isBiometricLockEnabled) {
                if (isBiometricLockEnabled && !isAppUnlocked) {
                    val biometricManager = BiometricAuthManager(this@MainActivity)
                    biometricManager.authenticate(
                        activity = this@MainActivity,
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

            TaskyarTheme(darkTheme = isDarkTheme) {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    if (isLocked) {
                        // Biometric Lock Screen
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(32.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Fingerprint,
                                contentDescription = "قفل بیومتریک",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(80.dp)
                            )
                            Spacer(modifier = Modifier.height(24.dp))
                            Text(
                                text = "برنامه قفل است",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = authErrorMessage ?: "برای دسترسی به تسک‌یار، هویت خود را تایید کنید",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center
                            )
                            Spacer(modifier = Modifier.height(24.dp))
                            Button(
                                onClick = {
                                    val biometricManager = BiometricAuthManager(this@MainActivity)
                                    biometricManager.authenticate(
                                        activity = this@MainActivity,
                                        onSuccess = {
                                            viewModel.setAppUnlocked(true)
                                            authErrorMessage = null
                                        },
                                        onError = { authErrorMessage = it }
                                    )
                                }
                            ) {
                                Text("احراز هویت مجدد")
                            }
                        }
                    } else {
                        Scaffold(
                            bottomBar = {
                                NavigationBar(
                                    containerColor = MaterialTheme.colorScheme.surface,
                                    tonalElevation = 6.dp
                                ) {
                                    MainTab.entries.forEach { tab ->
                                        val isSelected = !isSettingsOpen && currentTab == tab
                                        NavigationBarItem(
                                            selected = isSelected,
                                            onClick = {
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
                                                                Text("$todayPendingCount")
                                                            }
                                                        }
                                                    }
                                                ) {
                                                    Icon(
                                                        imageVector = if (isSelected) tab.selectedIcon else tab.unselectedIcon,
                                                        contentDescription = tab.title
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
                            contentWindowInsets = WindowInsets.systemBars
                        ) { innerPadding ->
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(innerPadding)
                            ) {
                                if (isSettingsOpen) {
                                    BackHandler {
                                        isSettingsOpen = false
                                    }
                                    SettingsView(
                                        viewModel = viewModel,
                                        onBack = { isSettingsOpen = false }
                                    )
                                } else {
                                    when (currentTab) {
                                        MainTab.TASKS -> TaskListView(
                                            viewModel = viewModel,
                                            onEditTask = { task -> editingTask = task },
                                            onAddNewTask = {
                                                addTaskInitialDate = JalaliCalendar.now()
                                                isAddDialogOpen = true
                                            },
                                            onOpenSettings = { isSettingsOpen = true }
                                        )
                                        MainTab.CALENDAR -> CalendarView(
                                            viewModel = viewModel,
                                            onEditTask = { task -> editingTask = task },
                                            onAddNewTaskWithDate = { date ->
                                                addTaskInitialDate = date
                                                isAddDialogOpen = true
                                            }
                                        )
                                        MainTab.NOTES -> NotesView(viewModel = viewModel)
                                        MainTab.AI_PLANNER -> AiPlannerView(viewModel = viewModel)
                                        MainTab.WEEKLY_REPORT -> WeeklyReportView(viewModel = viewModel)
                                    }
                                }

                                if (isAddDialogOpen) {
                                    TaskEditDialog(
                                        initialDate = addTaskInitialDate,
                                        onSave = { newTask ->
                                            viewModel.saveTask(newTask)
                                            isAddDialogOpen = false
                                        },
                                        onDismiss = { isAddDialogOpen = false }
                                    )
                                }

                                editingTask?.let { task ->
                                    TaskEditDialog(
                                        task = task,
                                        onSave = { updated ->
                                            viewModel.saveTask(updated)
                                            editingTask = null
                                        },
                                        onDismiss = { editingTask = null }
                                    )
                                }

                                // Lottie Celebration Overlays
                                LottieCompletionCelebrationOverlay(
                                    showConfettiBurst = showConfettiBurst,
                                    showAllDoneCelebration = showAllDoneCelebration,
                                    onDismissBurst = { viewModel.dismissConfettiBurst() },
                                    onDismissAllDone = { viewModel.dismissAllDoneCelebration() }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
