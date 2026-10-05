package com.example.ui.screens.calendar

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.outlined.SwapHoriz
import androidx.compose.runtime.remember
import com.example.calendar.DateConverter
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.calendar.JalaliCalendar
import com.example.calendar.PersianText
import com.example.ui.components.CreatorTagBadge
import com.example.ui.util.pressScaleEffect
import androidx.compose.ui.res.stringResource
import com.example.R

@Composable
internal fun CalendarBrandHeader(isAgenda: Boolean, onToggleAgenda: () -> Unit, onOpenConverter: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Surface(shape = RoundedCornerShape(8.dp), color = MaterialTheme.colorScheme.primary, modifier = Modifier.size(22.dp)) {
                Box(contentAlignment = Alignment.Center) {
                    Text("GM", fontSize = 11.sp, fontWeight = FontWeight.Black, color = MaterialTheme.colorScheme.onPrimary)
                }
            }
            // Month grid ⇄ agenda list (the tab itself is already labelled «تقویم»).
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                modifier = Modifier.semantics { heading() }
            ) {
                Row(modifier = Modifier.padding(2.dp)) {
                    ModeSegment("ماه", selected = !isAgenda, tag = "calendar_mode_month") { if (isAgenda) onToggleAgenda() }
                    ModeSegment("برنامه", selected = isAgenda, tag = "calendar_mode_agenda") { if (!isAgenda) onToggleAgenda() }
                }
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            FilledTonalButton(
                onClick = onOpenConverter,
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp),
                modifier = Modifier.heightIn(min = 32.dp).testTag("btn_open_date_converter")
            ) {
                Icon(Icons.Outlined.SwapHoriz, contentDescription = null, modifier = Modifier.size(16.dp))
                Text(" تبدیل تاریخ", fontSize = 12.sp, fontWeight = FontWeight.Bold)
            }
            Spacer(Modifier.width(6.dp))
            CreatorTagBadge()
        }
    }
}

/**
 * Month title with previous/next arrows. In RTL the "previous" arrow sits on the right,
 * so ArrowForward (which points right) means "previous month".
 */
@Composable
internal fun MonthSelector(
    year: Int,
    month: Int,
    holidayCount: Int,
    /** "۱۲ وظیفه · ۵ انجام‌شده", or null for a month without tasks. */
    summary: String?,
    showTodayButton: Boolean,
    onPreviousMonth: () -> Unit,
    onNextMonth: () -> Unit,
    onGoToToday: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 2.dp,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onPreviousMonth, modifier = Modifier.pressScaleEffect(0.92f).testTag("calendar_prev_month")) {
                Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = stringResource(R.string.persian_date_picker_dialog_04))
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = "${JalaliCalendar.monthName(month)} ${PersianText.toPersianDigits(year.toString())}",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.semantics { heading() }
                    )
                    Text(
                        text = remember(year, month) { DateConverter.gregorianSpanOfJalaliMonth(year, month) },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.testTag("calendar_gregorian_span")
                    )
                    if (summary != null) {
                        Text(
                            text = summary,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.testTag("calendar_month_summary")
                        )
                    }
                }
                if (holidayCount > 0) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = HolidayColor.copy(alpha = 0.12f),
                        border = BorderStroke(0.8.dp, HolidayColor.copy(alpha = 0.28f))
                    ) {
                        Text(
                            text = stringResource(R.string.calendar_header_02, PersianText.toPersianDigits(holidayCount.toString())),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = HolidayColor,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }
                if (showTodayButton) {
                    FilledTonalButton(
                        onClick = onGoToToday,
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                        modifier = Modifier.heightIn(min = 32.dp).pressScaleEffect(0.94f)
                    ) {
                        Text(stringResource(R.string.widget_time_all_day), fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
            IconButton(onClick = onNextMonth, modifier = Modifier.pressScaleEffect(0.92f).testTag("calendar_next_month")) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.persian_date_picker_dialog_05))
            }
        }
    }
}

@Composable
private fun ModeSegment(label: String, selected: Boolean, tag: String, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(8.dp),
        color = if (selected) MaterialTheme.colorScheme.primary else androidx.compose.ui.graphics.Color.Transparent,
        modifier = Modifier.heightIn(min = 32.dp).testTag(tag).semantics { this.selected = selected }
    ) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)) {
            Text(
                label,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
