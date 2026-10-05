package com.example.ui.screens.calendar

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.calendar.JalaliDate
import com.example.calendar.PersianHolidays
import com.example.calendar.PersianText
import com.example.util.Agenda

/**
 * Every official holiday of a year with its weekday and how far away it is; past ones are muted,
 * the list opens at the next one, and a tap shows that day in the calendar.
 */
@Composable
internal fun YearHolidaysDialog(today: JalaliDate, onOpen: (JalaliDate) -> Unit, onDismiss: () -> Unit) {
    var year by rememberSaveable { mutableIntStateOf(today.year) }
    val holidays = remember(year) { Agenda.yearHolidays(year) }
    val listState = rememberLazyListState()
    LaunchedEffect(year) {
        val next = holidays.indexOfFirst { it.date >= today }
        listState.scrollToItem(if (year == today.year && next > 0) next else 0)
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        modifier = Modifier.testTag("year_holidays_dialog"),
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = { year-- }, enabled = year > today.year - 10) {
                    Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = "سال قبل")
                }
                Text(
                    PersianText.toPersianDigits("تعطیلات رسمی $year"),
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f)
                )
                IconButton(onClick = { year++ }, enabled = year < today.year + 10) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "سال بعد")
                }
            }
        },
        text = {
            Column {
                if (PersianHolidays.isProvisional(year)) {
                    Text(
                        PersianHolidays.PROVISIONAL_NOTE,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(bottom = 8.dp)
                    )
                }
                LazyColumn(state = listState, modifier = Modifier.fillMaxWidth().heightIn(max = 420.dp)) {
                    items(holidays, key = { it.date.formatNumeric(false) }) { holiday ->
                        HolidayRow(holiday, today, onClick = { onOpen(holiday.date) })
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss, modifier = Modifier.testTag("year_holidays_close")) { Text("بستن") } }
    )
}

@Composable
private fun HolidayRow(holiday: Agenda.Holiday, today: JalaliDate, onClick: () -> Unit) {
    val diff = holiday.date.toEpochDay() - today.toEpochDay()
    val past = diff < 0
    val muted = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 8.dp)
            .testTag("year_holiday_${holiday.date.formatNumeric(false)}")
    ) {
        Column(Modifier.width(64.dp)) {
            Text(
                PersianText.toPersianDigits("${holiday.date.day} ${holiday.date.getMonthName()}"),
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = if (past) muted else HolidayColor
            )
            Text(holiday.date.getDayOfWeekName(), style = MaterialTheme.typography.labelSmall, color = muted)
        }
        Text(
            holiday.title,
            style = MaterialTheme.typography.bodyMedium,
            color = if (past) muted else MaterialTheme.colorScheme.onSurface,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        Spacer(Modifier.width(8.dp))
        Text(
            when {
                diff == 0L -> "امروز"
                diff == 1L -> "فردا"
                past -> "گذشته"
                else -> PersianText.toPersianDigits("$diff روز")
            },
            style = MaterialTheme.typography.labelSmall,
            color = if (past) muted else MaterialTheme.colorScheme.primary
        )
    }
}
