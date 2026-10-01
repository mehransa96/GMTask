package com.example.ui.screens.calendar

import androidx.compose.ui.res.stringResource
import com.example.R

import androidx.compose.foundation.layout.heightIn
import com.example.calendar.MonthLayout
import androidx.compose.runtime.ReadOnlyComposable
import com.example.ui.theme.AppTheme
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.calendar.JalaliCalendar
import com.example.calendar.JalaliDate
import com.example.calendar.PersianHolidays
import com.example.calendar.PersianText
import com.example.ui.util.pressScaleEffect

/** Official red for holidays and Fridays, shared by every calendar element. */
internal val HolidayColor: Color
    @Composable @ReadOnlyComposable get() = AppTheme.status.holiday

private val WeekdayInitials = listOf("ش", "ی", "د", "س", "چ", "پ", "ج")
private const val FRIDAY_INDEX = 6

/** Saturday-first weekday header; Friday (the Iranian weekend) in holiday colour. */
@Composable
internal fun WeekdayHeader() {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp), horizontalArrangement = Arrangement.SpaceAround) {
            WeekdayInitials.forEachIndexed { index, label ->
                Text(
                    text = label,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (index == FRIDAY_INDEX) HolidayColor else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.width(36.dp),
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}

/** Tasks due on one day: [open] still to do out of [total]. */
@androidx.compose.runtime.Immutable
internal data class DayTaskSummary(val open: Int, val total: Int)

/** Groups tasks by due date for the month grid. */
internal fun summarizeTasksByDay(tasks: List<com.example.data.TaskEntity>): Map<String, DayTaskSummary> =
    tasks.groupBy { it.dueDateJalali }.mapValues { (_, day) -> DayTaskSummary(open = day.count { !it.isCompleted }, total = day.size) }

/**
 * Month grid that slides left/right when the visible month changes. Every day shows its
 * Gregorian date, a holiday mark and how many tasks are still open on it.
 */
@Composable
internal fun MonthGrid(
    year: Int,
    month: Int,
    selectedDate: JalaliDate,
    today: JalaliDate,
    taskSummary: Map<String, DayTaskSummary>,
    onSelectDate: (JalaliDate) -> Unit,
    modifier: Modifier = Modifier,
    onLongPressDate: (JalaliDate) -> Unit = {},
    /** +1 for the next month, -1 for the previous one (horizontal swipe on the grid). */
    onSwipeMonth: (Int) -> Unit = {}
) {
    val swipeThreshold = with(androidx.compose.ui.platform.LocalDensity.current) { 64.dp.toPx() }
    AnimatedContent(
        targetState = year to month,
        transitionSpec = {
            val forward = targetState.first * 12 + targetState.second >= initialState.first * 12 + initialState.second
            (slideInHorizontally(
                initialOffsetX = { width -> if (forward) width / 2 else -width / 2 },
                animationSpec = spring(dampingRatio = Spring.DampingRatioLowBouncy, stiffness = Spring.StiffnessMediumLow)
            ) + fadeIn(tween(220))).togetherWith(
                slideOutHorizontally(targetOffsetX = { width -> if (forward) -width / 2 else width / 2 }, animationSpec = tween(180)) +
                    fadeOut(tween(180))
            )
        },
        label = "calendarMonthGrid",
        // Sized by its rows: the old fixed 240dp scrolling grid cut off the sixth week of
        // months that span six weeks, and clipped day numbers at large font sizes.
        modifier = modifier
            .fillMaxWidth()
            .pointerInput(Unit) {
                var drag = 0f
                detectHorizontalDragGestures(
                    onDragStart = { drag = 0f },
                    onHorizontalDrag = { _, delta -> drag += delta },
                    onDragEnd = {
                        // RTL calendar: dragging towards the right turns to the next month, like a Persian book.
                        if (drag > swipeThreshold) onSwipeMonth(1) else if (drag < -swipeThreshold) onSwipeMonth(-1)
                    }
                )
            }
    ) { (gridYear, gridMonth) ->
        Column(modifier = Modifier.fillMaxWidth()) {
            MonthLayout.weeks(gridYear, gridMonth).forEach { week ->
                Row(modifier = Modifier.fillMaxWidth()) {
                    week.forEach { day ->
                        Box(modifier = Modifier.weight(1f)) {
                            if (day == null) {
                                Spacer(modifier = Modifier.height(DAY_CELL_MIN_HEIGHT))
                            } else {
                                val date = JalaliDate(gridYear, gridMonth, day)
                                DayCell(
                                    date = date,
                                    isSelected = date == selectedDate,
                                    isToday = date == today,
                                    tasks = taskSummary[date.formatNumeric(false)],
                                    onClick = { onSelectDate(date) },
                                    onLongClick = { onLongPressDate(date) }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
private fun DayCell(date: JalaliDate, isSelected: Boolean, isToday: Boolean, tasks: DayTaskSummary?, onClick: () -> Unit, onLongClick: () -> Unit) {
    val holiday = remember(date) { PersianHolidays.getHoliday(date.year, date.month, date.day) }
    val gregorianDay = remember(date) { date.toLocalDate().dayOfMonth }
    val hasTasks = tasks != null && tasks.total > 0
    val isFriday = remember(date) { date.dayOfWeek() == FRIDAY_INDEX }
    val colors = MaterialTheme.colorScheme

    val scale by animateFloatAsState(
        targetValue = if (isSelected) 1.08f else 1.0f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium),
        label = "calendarDayScale"
    )
    val background by animateColorAsState(
        targetValue = when {
            isSelected -> colors.primary
            isToday -> colors.primaryContainer.copy(alpha = 0.5f)
            holiday != null -> HolidayColor.copy(alpha = 0.12f)
            isFriday -> HolidayColor.copy(alpha = 0.06f)
            else -> Color.Transparent
        },
        animationSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMedium),
        label = "calendarDayBackground"
    )
    val shape = RoundedCornerShape(10.dp)
    val border = when {
        isToday && !isSelected -> Modifier.border(1.dp, colors.primary.copy(alpha = 0.6f), shape)
        holiday != null && !isSelected -> Modifier.border(1.dp, HolidayColor.copy(alpha = 0.35f), shape)
        else -> Modifier
    }

    // Colour and dots are not enough for TalkBack users, so the cell describes itself in words.
    val description = buildString {
        append(date.getDayOfWeekName()).append(stringResource(R.string.month_grid_01))
        append(PersianText.toPersianDigits(date.day.toString())).append(' ').append(date.getMonthName())
        if (isToday) append(stringResource(R.string.month_grid_02))
        if (holiday != null) append(stringResource(R.string.month_grid_03)).append(holiday.title)
        if (tasks != null && tasks.total > 0) {
            append("، ").append(PersianText.toPersianDigits(tasks.total.toString())).append(" وظیفه")
            if (tasks.open < tasks.total) append("، ").append(PersianText.toPersianDigits(tasks.open.toString())).append(" باز")
        }
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(2.dp)
            .heightIn(min = DAY_CELL_MIN_HEIGHT - 4.dp)
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .clip(shape)
            .background(background)
            .then(border)
            .pressScaleEffect(pressedScale = 0.92f)
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
            // The tag goes inside: a testTag modifier after clearAndSetSemantics is cleared with
            // the rest of the cell's inner semantics, so tests could never find a day.
            .clearAndSetSemantics {
                contentDescription = description
                role = Role.Button
                selected = isSelected
                testTag = "calendar_day_${date.day}"
            },
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
            Text(
                text = PersianText.toPersianDigits(date.day.toString()),
                fontSize = 13.sp,
                fontWeight = if (isSelected || isToday || holiday != null || isFriday) FontWeight.Bold else FontWeight.SemiBold,
                color = when {
                    isSelected -> colors.onPrimary
                    holiday != null || isFriday -> HolidayColor
                    isToday -> colors.primary
                    else -> colors.onSurface
                }
            )
            Text(
                text = PersianText.toPersianDigits(gregorianDay.toString()),
                fontSize = 9.sp,
                lineHeight = 10.sp,
                color = if (isSelected) colors.onPrimary.copy(alpha = 0.8f) else colors.onSurfaceVariant.copy(alpha = 0.75f)
            )
            Row(
                horizontalArrangement = Arrangement.spacedBy(2.dp),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.height(12.dp)
            ) {
                if (holiday != null) Dot(if (isSelected) colors.onPrimary else HolidayColor)
                if (tasks != null && hasTasks) TaskCountBadge(tasks, isSelected)
            }
        }
    }
}

/** Open-task count on a day; a done day shows a muted "✓". */
@Composable
private fun TaskCountBadge(tasks: DayTaskSummary, isSelected: Boolean) {
    val colors = MaterialTheme.colorScheme
    val allDone = tasks.open == 0
    val background = when {
        isSelected -> colors.onPrimary
        allDone -> colors.surfaceVariant
        else -> colors.primary
    }
    val content = when {
        isSelected -> colors.primary
        allDone -> colors.onSurfaceVariant
        else -> colors.onPrimary
    }
    Box(
        modifier = Modifier.heightIn(min = 12.dp).clip(RoundedCornerShape(6.dp)).background(background).padding(horizontal = 3.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = if (allDone) "✓" else PersianText.toPersianDigits(tasks.open.coerceAtMost(99).toString()),
            fontSize = 8.sp,
            lineHeight = 9.sp,
            fontWeight = FontWeight.Bold,
            color = content
        )
    }
}

@Composable
private fun Dot(color: Color) {
    Box(modifier = Modifier.size(4.dp).clip(CircleShape).background(color))
}

private val DAY_CELL_MIN_HEIGHT = 50.dp
