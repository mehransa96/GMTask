package com.example.ui.screens

import androidx.compose.foundation.layout.PaddingValues

import androidx.compose.ui.res.stringResource
import com.example.R

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import kotlinx.coroutines.launch
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.dp
import com.example.calendar.JalaliDate
import com.example.calendar.PersianHolidays
import com.example.calendar.PersianText
import com.example.util.Agenda
import com.example.ui.screens.calendar.AGENDA_DAYS
import com.example.ui.screens.calendar.AgendaList
import com.example.ui.screens.calendar.YearHolidaysDialog
import com.example.data.TaskEntity
import com.example.data.TaskRecurrence
import com.example.ui.CalendarViewModel
import com.example.ui.TaskViewModel
import com.example.ui.components.EmptyTasksState
import com.example.ui.components.TaskItemCard
import com.example.ui.screens.calendar.CalendarBrandHeader
import com.example.ui.screens.calendar.DailyNoteSection
import com.example.ui.screens.calendar.DateConverterDialog
import com.example.ui.screens.calendar.summarizeTasksByDay
import com.example.ui.screens.calendar.HolidayBanner
import com.example.ui.screens.calendar.MonthGrid
import com.example.ui.screens.calendar.MonthHolidaysCard
import com.example.ui.screens.calendar.NextHolidayLine
import com.example.ui.screens.calendar.MonthSelector
import com.example.ui.screens.calendar.SelectedDayHeader
import com.example.ui.screens.calendar.WeekdayHeader
import com.example.ui.screens.tasks.RecurringDeleteDialog
import com.example.ui.util.MotionPhysics

/**
 * Jalali month view with official holidays, the selected day's tasks and its daily note.
 * Date selection and the note live in [CalendarViewModel]; task actions use [TaskViewModel].
 */
@Composable
fun CalendarView(
    viewModel: TaskViewModel,
    calendarViewModel: CalendarViewModel,
    onEditTask: (TaskEntity) -> Unit,
    onAddNewTaskWithDate: (JalaliDate) -> Unit,
    modifier: Modifier = Modifier
) {
    val selectedDate by calendarViewModel.selectedDate.collectAsState()
    val selectedDateTasks by calendarViewModel.selectedDateTasks.collectAsState()
    val dailyNote by calendarViewModel.selectedDateNote.collectAsState()
    val allTasks by viewModel.allTasks.collectAsState()
    val today by viewModel.today.collectAsState()
    val haptic = LocalHapticFeedback.current

    // The visible month survives rotation and process recreation.
    var visibleYear by rememberSaveable { mutableIntStateOf(selectedDate.year) }
    var visibleMonth by rememberSaveable { mutableIntStateOf(selectedDate.month) }

    var isEditingNote by rememberSaveable { mutableStateOf(false) }
    // Draft is keyed on the date only, so a sync update of the note does not wipe typing.
    var noteDraft by rememberSaveable(selectedDate.formatNumeric(false)) { mutableStateOf(dailyNote?.content.orEmpty()) }
    var showConverter by rememberSaveable { mutableStateOf(false) }
    var isAgenda by rememberSaveable { mutableStateOf(false) }
    var showYearHolidays by rememberSaveable { mutableStateOf(false) }
    var recurringTaskToDelete by remember { mutableStateOf<TaskEntity?>(null) }
    val snackbarHostState = remember { SnackbarHostState() }
    val coroutineScope = rememberCoroutineScope()

    // Same as the task list: a deleted task can be brought back from the snackbar.
    fun deleteWithUndo(task: TaskEntity) {
        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
        viewModel.deleteTask(task)
        coroutineScope.launch {
            snackbarHostState.currentSnackbarData?.dismiss()
            val result = snackbarHostState.showSnackbar(
                message = "«${task.title}» حذف شد",
                actionLabel = "بازگردانی",
                duration = SnackbarDuration.Short
            )
            if (result == SnackbarResult.ActionPerformed) viewModel.restoreTask(task)
        }
    }

    val monthHolidays = remember(visibleYear, visibleMonth) { PersianHolidays.getMonthHolidays(visibleYear, visibleMonth) }
    val taskSummary = remember(allTasks) { summarizeTasksByDay(allTasks) }
    val monthSummary = remember(allTasks, visibleYear, visibleMonth) { Agenda.monthSummary(allTasks, visibleYear, visibleMonth) }
    val agendaDays = remember(allTasks, today, isAgenda) {
        if (isAgenda) Agenda.build(allTasks, today, AGENDA_DAYS) else emptyList()
    }
    val selectedHoliday = remember(selectedDate) { PersianHolidays.getHoliday(selectedDate.year, selectedDate.month, selectedDate.day) }
    val isSelectedFriday = remember(selectedDate) { PersianHolidays.isFriday(selectedDate.year, selectedDate.month, selectedDate.day) }

    fun selectDate(date: JalaliDate) {
        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        calendarViewModel.setSelectedDate(date)
    }

    fun showMonth(offset: Int) {
        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        val moved = JalaliDate(visibleYear, visibleMonth, 1).plusMonths(offset)
        visibleYear = moved.year
        visibleMonth = moved.month
    }

    Box(modifier = modifier.fillMaxSize()) {
    Column(modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
        Spacer(modifier = Modifier.height(4.dp))
        CalendarBrandHeader(
            isAgenda = isAgenda,
            onToggleAgenda = {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                isAgenda = !isAgenda
            },
            onOpenConverter = { showConverter = true }
        )
        Spacer(modifier = Modifier.height(4.dp))

        if (isAgenda) {
            AgendaList(
                days = agendaDays,
                today = today,
                onToggle = { task, done -> viewModel.toggleTaskCompletion(task, done) },
                onEdit = onEditTask,
                onDelete = { task ->
                    if (task.recurrence != TaskRecurrence.NONE) recurringTaskToDelete = task else deleteWithUndo(task)
                },
                onAddTask = { date ->
                    calendarViewModel.setSelectedDate(date)
                    onAddNewTaskWithDate(date)
                }
            )
        } else {
        MonthSelector(
            year = visibleYear,
            month = visibleMonth,
            holidayCount = monthHolidays.size,
            summary = monthSummary.takeIf { it.total > 0 }?.let {
                PersianText.toPersianDigits("${it.total} وظیفه · ${it.done} انجام‌شده" + if (it.open > 0) " · ${it.open} باز" else "")
            },
            showTodayButton = visibleYear != today.year || visibleMonth != today.month,
            onPreviousMonth = { showMonth(-1) },
            onNextMonth = { showMonth(1) },
            onGoToToday = {
                visibleYear = today.year
                visibleMonth = today.month
                selectDate(today)
            }
        )

        Spacer(modifier = Modifier.height(10.dp))
        WeekdayHeader()
        Spacer(modifier = Modifier.height(6.dp))
        MonthGrid(
            year = visibleYear,
            month = visibleMonth,
            selectedDate = selectedDate,
            today = today,
            taskSummary = taskSummary,
            onSelectDate = ::selectDate,
            // Long press: a new task on that day, without selecting it first.
            onLongPressDate = { date ->
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                calendarViewModel.setSelectedDate(date)
                onAddNewTaskWithDate(date)
            },
            onSwipeMonth = ::showMonth
        )

        // Months with official holidays list them; other months point to the next one.
        if (monthHolidays.isEmpty()) {
            Spacer(modifier = Modifier.height(8.dp))
            NextHolidayLine(today = today, onOpen = { date ->
                visibleYear = date.year
                visibleMonth = date.month
                selectDate(date)
            }, onShowYear = { showYearHolidays = true })
        } else {
            Spacer(modifier = Modifier.height(8.dp))
            MonthHolidaysCard(
                month = visibleMonth,
                holidays = monthHolidays,
                selectedDay = selectedDate.day.takeIf { selectedDate.year == visibleYear && selectedDate.month == visibleMonth },
                onSelectDay = { day -> selectDate(JalaliDate(visibleYear, visibleMonth, day)) },
                onShowYear = { showYearHolidays = true }
            )
        }

        Spacer(modifier = Modifier.height(8.dp))
        SelectedDayHeader(
            date = selectedDate,
            isHoliday = selectedHoliday != null || isSelectedFriday,
            taskCount = selectedDateTasks.size,
            hasNote = !dailyNote?.content.isNullOrBlank(),
            onToggleNote = {
                if (!isEditingNote) noteDraft = dailyNote?.content.orEmpty()
                isEditingNote = !isEditingNote
            },
            onAddTask = { onAddNewTaskWithDate(selectedDate) }
        )
        HolidayBanner(holiday = selectedHoliday, isFriday = isSelectedFriday)
        DailyNoteSection(
            isEditing = isEditingNote,
            draft = noteDraft,
            savedNote = dailyNote?.content,
            onDraftChange = { noteDraft = it },
            onStartEditing = {
                noteDraft = dailyNote?.content.orEmpty()
                isEditingNote = true
            },
            onCancel = { isEditingNote = false },
            onSave = {
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                calendarViewModel.saveDailyNote(selectedDate.formatNumeric(false), noteDraft)
                isEditingNote = false
            }
        )

        Spacer(modifier = Modifier.height(8.dp))
        AnimatedContent(
            targetState = selectedDateTasks.isEmpty() to selectedDate,
            transitionSpec = {
                (fadeIn(tween(200, easing = MotionPhysics.EmphasizedDecelerate)) +
                    slideInVertically(initialOffsetY = { 24 }, animationSpec = spring(dampingRatio = 0.86f, stiffness = 380f)))
                    .togetherWith(fadeOut(tween(120, easing = MotionPhysics.EmphasizedAccelerate)))
            },
            label = "calendarTasks",
            modifier = Modifier.fillMaxSize()
        ) { (isEmpty, _) ->
            if (isEmpty) {
                EmptyTasksState(
                    title = stringResource(R.string.calendar_view_01),
                    subtitle = stringResource(R.string.calendar_view_02)
                )
            } else {
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = PaddingValues(bottom = 24.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    items(selectedDateTasks, key = { it.id }) { task ->
                        TaskItemCard(
                            task = task,
                            onToggleCompleted = { viewModel.toggleTaskCompletion(task, it) },
                            onClick = { onEditTask(task) },
                            onDelete = {
                                if (task.recurrence != TaskRecurrence.NONE) recurringTaskToDelete = task else deleteWithUndo(task)
                            },
                            modifier = Modifier.animateItem()
                        )
                    }
                }
            }
        }
        }
    }

    SnackbarHost(snackbarHostState, modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 8.dp))
    }

    recurringTaskToDelete?.let { target ->
        RecurringDeleteDialog(
            taskTitle = target.title,
            onDeleteOccurrence = {
                deleteWithUndo(target)
                recurringTaskToDelete = null
            },
            onDeleteSeries = {
                viewModel.deleteTaskWithSeriesOption(target, deleteEntireSeries = true)
                recurringTaskToDelete = null
            },
            onDismiss = { recurringTaskToDelete = null }
        )
    }

    if (showYearHolidays) {
        YearHolidaysDialog(
            today = today,
            onOpen = { date ->
                isAgenda = false
                visibleYear = date.year
                visibleMonth = date.month
                selectDate(date)
                showYearHolidays = false
            },
            onDismiss = { showYearHolidays = false }
        )
    }

    if (showConverter) {
        DateConverterDialog(
            initial = selectedDate,
            today = today,
            onShowInCalendar = { date ->
                visibleYear = date.year
                visibleMonth = date.month
                selectDate(date)
                showConverter = false
            },
            onDismiss = { showConverter = false }
        )
    }

}
