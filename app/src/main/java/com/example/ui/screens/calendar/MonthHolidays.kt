package com.example.ui.screens.calendar

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Celebration
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.remember
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.calendar.JalaliCalendar
import com.example.calendar.MonthHolidayItem
import com.example.calendar.PersianText
import com.example.ui.util.pressScaleEffect
import androidx.compose.ui.res.stringResource
import com.example.R

/** Official holidays of the visible month as tappable chips. */
@Composable
internal fun MonthHolidaysCard(
    month: Int,
    holidays: List<MonthHolidayItem>,
    selectedDay: Int?,
    onSelectDay: (Int) -> Unit,
    onShowYear: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Icon(Icons.Default.Celebration, contentDescription = null, tint = HolidayColor, modifier = Modifier.size(16.dp))
                    Text(
                        text = stringResource(R.string.month_holidays_02, JalaliCalendar.monthName(month)),
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold
                    )
                }
                Text(
                    text = "تعطیلات سال ›",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.clip(RoundedCornerShape(8.dp)).clickable(onClick = onShowYear).padding(horizontal = 6.dp, vertical = 2.dp).testTag("btn_year_holidays")
                )
            }
            Spacer(modifier = Modifier.height(6.dp))
            if (holidays.isEmpty()) {
                Text(
                    text = stringResource(R.string.month_holidays_01),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                    items(holidays, key = { it.day }) { holiday ->
                        HolidayChip(holiday, isSelected = holiday.day == selectedDay, onClick = { onSelectDay(holiday.day) })
                    }
                }
            }
        }
    }
}

@Composable
private fun HolidayChip(holiday: MonthHolidayItem, isSelected: Boolean, onClick: () -> Unit) {
    val background by animateColorAsState(
        targetValue = if (isSelected) HolidayColor else HolidayColor.copy(alpha = 0.08f),
        animationSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMedium),
        label = "holidayChipBackground"
    )
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = background,

        modifier = Modifier.pressScaleEffect(pressedScale = 0.94f).clickable(onClick = onClick).testTag("holiday_chip_${holiday.day}")
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
        ) {
            Text(
                text = PersianText.toPersianDigits(holiday.day.toString()),
                fontSize = 12.sp,
                fontWeight = FontWeight.ExtraBold,
                color = if (isSelected) MaterialTheme.colorScheme.onError else HolidayColor
            )
            Text(text = "•", fontSize = 11.sp, color = if (isSelected) MaterialTheme.colorScheme.onError.copy(alpha = 0.7f) else HolidayColor.copy(alpha = 0.5f))
            Text(
                text = holiday.title,
                fontSize = 11.sp,
                fontWeight = FontWeight.Medium,
                color = if (isSelected) MaterialTheme.colorScheme.onError else MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/** "تعطیلی بعدی: ۲۲ آبان، شهادت حضرت فاطمه زهرا (س)، ۴۴ روز دیگر"; tap to open that day. */
@Composable
internal fun NextHolidayLine(today: com.example.calendar.JalaliDate, onOpen: (com.example.calendar.JalaliDate) -> Unit, onShowYear: () -> Unit) {
    val next = remember(today) { com.example.calendar.PersianHolidays.nextHoliday(today) } ?: return
    val (date, info) = next
    val days = (date.toEpochDay() - today.toEpochDay()).toInt()
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = HolidayColor.copy(alpha = 0.07f),
        onClick = { onOpen(date) },
        modifier = Modifier.fillMaxWidth().testTag("calendar_next_holiday")
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = com.example.calendar.PersianText.toPersianDigits(
                    "تعطیلی بعدی: ${date.day} ${date.getMonthName()}، ${info.title}، ${if (days == 1) "فردا" else "$days روز دیگر"}"
                ),
                style = MaterialTheme.typography.labelMedium,
                color = HolidayColor,
                maxLines = 1,
                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f).padding(start = 12.dp, top = 8.dp, bottom = 8.dp)
            )
            Text(
                text = "همه ›",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.clickable(onClick = onShowYear).padding(horizontal = 12.dp, vertical = 8.dp).testTag("btn_year_holidays")
            )
        }
    }
}
