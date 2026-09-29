package com.example.ui.navigation

import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import com.example.calendar.JalaliDate
import com.example.data.TaskEntity
import com.example.ui.AssistantViewModel
import com.example.ui.CalendarViewModel
import com.example.ui.MainTab
import com.example.ui.NotesViewModel
import com.example.ui.SettingsViewModel
import com.example.ui.TaskCrudViewModel
import com.example.ui.TaskViewModel
import com.example.ui.screens.AiPlannerView
import com.example.ui.screens.CalendarView
import com.example.ui.screens.NotesView
import com.example.ui.screens.SettingsView
import com.example.ui.screens.TaskCrudScreen
import com.example.ui.screens.TaskListView
import com.example.ui.screens.WeeklyReportView
import com.example.ui.util.mainTabTransitionSpec

/** ViewModels shared by the screens; all are activity-scoped. */
class AppScreenModels(
    val tasks: TaskViewModel,
    val settings: SettingsViewModel,
    val notes: NotesViewModel,
    val calendar: CalendarViewModel,
    val assistant: AssistantViewModel,
    val taskManager: TaskCrudViewModel
)

/**
 * The app's navigation graph. The back stack (and each screen's saveable state) survives
 * rotation and process death; previously screens were switched with in-memory booleans that
 * reset on every configuration change.
 */
@Composable
fun AppNavHost(
    navController: NavHostController,
    models: AppScreenModels,
    onEditTask: (TaskEntity) -> Unit,
    onAddTask: (JalaliDate?) -> Unit,
    modifier: Modifier = Modifier
) {
    NavHost(
        navController = navController,
        startDestination = AppRoute.START,
        enterTransition = { transition().targetContentEnter },
        exitTransition = { transition().initialContentExit },
        popEnterTransition = { transition().targetContentEnter },
        popExitTransition = { transition().initialContentExit },
        modifier = modifier
    ) {
        composable(AppRoute.TASKS) {
            TaskListView(
                viewModel = models.tasks,
                onEditTask = onEditTask,
                onAddNewTask = { onAddTask(null) },
                onOpenSettings = { navController.navigate(AppRoute.SETTINGS) { launchSingleTop = true } },
                onOpenTaskCrudManager = { navController.navigate(AppRoute.TASK_MANAGER) { launchSingleTop = true } },
                onOpenAiAssistant = { navController.navigateToTab(MainTab.AI_PLANNER) }
            )
        }
        composable(AppRoute.CALENDAR) {
            CalendarView(
                viewModel = models.tasks,
                calendarViewModel = models.calendar,
                onEditTask = onEditTask,
                onAddNewTaskWithDate = { date -> onAddTask(date) }
            )
        }
        composable(AppRoute.NOTES) { NotesView(viewModel = models.notes) }
        composable(AppRoute.ASSISTANT) {
            AiPlannerView(viewModel = models.tasks, assistantViewModel = models.assistant)
        }
        composable(AppRoute.REPORT) { WeeklyReportView(viewModel = models.tasks) }
        composable(AppRoute.SETTINGS) {
            SettingsView(viewModel = models.settings, onBack = { navController.popBackStack() })
        }
        composable(AppRoute.TASK_MANAGER) {
            TaskCrudScreen(viewModel = models.taskManager, onBack = { navController.popBackStack() })
        }
    }
}

/**
 * Switches bottom-bar tab. Tabs share one back stack rooted at the start destination, so Back
 * from any tab returns to Tasks (as before), and each tab's state is saved and restored.
 */
fun NavHostController.navigateToTab(tab: MainTab) {
    navigate(tab.route) {
        popUpTo(graph.findStartDestination().id) { saveState = true }
        launchSingleTop = true
        restoreState = true
    }
}

/** Horizontal slide between tabs (direction follows tab order); a lift for full screens. */
private fun AnimatedContentTransitionScope<NavBackStackEntry>.transition(): ContentTransform {
    val from = tabForRoute(initialState.destination.route)
    val to = tabForRoute(targetState.destination.route)
    if (from != null && to != null) {
        return mainTabTransitionSpec(targetIndex = to.ordinal, initialIndex = from.ordinal)
    }
    return (
        slideInVertically(
            initialOffsetY = { 80 },
            animationSpec = spring(dampingRatio = Spring.DampingRatioLowBouncy, stiffness = Spring.StiffnessMediumLow)
        ) + fadeIn(animationSpec = tween(260)) + scaleIn(initialScale = 0.96f)
    ).togetherWith(
        slideOutVertically(targetOffsetY = { 60 }, animationSpec = tween(180)) +
            fadeOut(animationSpec = tween(180)) + scaleOut(targetScale = 0.96f)
    )
}
