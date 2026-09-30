package com.example.ui.screens.calendar

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Event
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.calendar.DateConverter
import com.example.calendar.JalaliCalendar
import com.example.calendar.JalaliDate
import com.example.calendar.PersianHolidays
import com.example.calendar.PersianText

/**
 * Two-way date converter: Jalali → Gregorian and Gregorian → Jalali. Starts on [initial] and
 * converts as the user types; "show in calendar" jumps the month grid to the converted day.
 */
@Composable
internal fun DateConverterDialog(
    initial: JalaliDate,
    today: JalaliDate,
    onShowInCalendar: (JalaliDate) -> Unit,
    onDismiss: () -> Unit
) {
    val clipboard = LocalClipboardManager.current
    var fromJalali by rememberSaveable { mutableStateOf(true) }
    val initialGregorian = remember(initial) { initial.toLocalDate() }
    var year by rememberSaveable { mutableStateOf(initial.year.toString()) }
    var month by rememberSaveable { mutableStateOf(initial.month.toString()) }
    var day by rememberSaveable { mutableStateOf(initial.day.toString()) }

    val result = remember(fromJalali, year, month, day) {
        if (fromJalali) DateConverter.fromJalali(year, month, day) else DateConverter.fromGregorian(year, month, day)
    }
    val converted = (result as? DateConverter.Result.Success)?.value

    // Switching direction keeps the same day: the fields take the other calendar's numbers.
    fun switchTo(jalaliInput: Boolean) {
        if (jalaliInput == fromJalali) return
        val source = converted
        if (source != null) {
            if (jalaliInput) {
                year = source.jalali.year.toString(); month = source.jalali.month.toString(); day = source.jalali.day.toString()
            } else {
                year = source.gregorian.year.toString(); month = source.gregorian.monthValue.toString(); day = source.gregorian.dayOfMonth.toString()
            }
        } else if (!jalaliInput) {
            year = initialGregorian.year.toString(); month = initialGregorian.monthValue.toString(); day = initialGregorian.dayOfMonth.toString()
        } else {
            year = initial.year.toString(); month = initial.month.toString(); day = initial.day.toString()
        }
        fromJalali = jalaliInput
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        modifier = Modifier.testTag("date_converter_dialog"),
        title = { Text("تبدیل تاریخ", fontWeight = FontWeight.Bold) },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    SegmentedButton(
                        selected = fromJalali,
                        onClick = { switchTo(true) },
                        shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2),
                        modifier = Modifier.testTag("converter_mode_j2g"),
                        label = { Text("شمسی به میلادی", maxLines = 1) }
                    )
                    SegmentedButton(
                        selected = !fromJalali,
                        onClick = { switchTo(false) },
                        shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2),
                        modifier = Modifier.testTag("converter_mode_g2j"),
                        label = { Text("میلادی به شمسی", maxLines = 1) }
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    DateField("سال", year, { year = it }, "converter_year", Modifier.weight(1.3f))
                    DateField("ماه", month, { month = it }, "converter_month", Modifier.weight(1f))
                    DateField("روز", day, { day = it }, "converter_day", Modifier.weight(1f))
                }
                if (!fromJalali) {
                    val m = PersianText.toLatinDigits(month).toIntOrNull()
                    if (m != null && m in 1..12) {
                        Text(
                            "ماه ${PersianText.toPersianDigits(m.toString())}: ${DateConverter.gregorianMonthNameFa(m)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                when (result) {
                    is DateConverter.Result.Error -> Text(
                        result.messageFa,
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.testTag("converter_error")
                    )
                    is DateConverter.Result.Success -> ConversionResult(
                        value = result.value,
                        fromJalali = fromJalali,
                        today = today,
                        onCopy = { text -> clipboard.setText(AnnotatedString(text)) }
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = { converted?.let { onShowInCalendar(it.jalali) } },
                enabled = converted != null,
                modifier = Modifier.testTag("btn_converter_show")
            ) {
                Icon(Icons.Outlined.Event, contentDescription = null, modifier = Modifier.size(18.dp))
                Text("  نمایش در تقویم")
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("بستن") } }
    )
}

@Composable
private fun DateField(label: String, value: String, onChange: (String) -> Unit, tag: String, modifier: Modifier) {
    OutlinedTextField(
        value = value,
        onValueChange = { raw -> onChange(raw.filter { it.isDigit() }.take(5)) },
        label = { Text(label) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        modifier = modifier.testTag(tag)
    )
}

@Composable
private fun ConversionResult(
    value: DateConverter.Converted,
    fromJalali: Boolean,
    today: JalaliDate,
    onCopy: (String) -> Unit
) {
    val jalali = value.jalali
    val jalaliText = "${jalali.getDayOfWeekName()} ${PersianText.toPersianDigits(jalali.day.toString())} " +
        "${JalaliCalendar.monthName(jalali.month)} ${PersianText.toPersianDigits(jalali.year.toString())}"
    val gregorianText = DateConverter.formatGregorianFa(value.gregorian)
    val main = if (fromJalali) gregorianText else jalaliText
    val secondary = if (fromJalali) DateConverter.formatGregorianEn(value.gregorian) else jalali.formatNumeric(persianDigits = true)
    val holiday = remember(jalali) { PersianHolidays.getHoliday(jalali.year, jalali.month, jalali.day) }
    val copyText = if (fromJalali) value.gregorian.toString() else jalali.formatNumeric(persianDigits = false)

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
        modifier = Modifier.fillMaxWidth().testTag("converter_result")
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(main, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text(secondary, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                IconButton(onClick = { onCopy(copyText) }, modifier = Modifier.testTag("btn_converter_copy")) {
                    Icon(Icons.Outlined.ContentCopy, contentDescription = "کپی تاریخ")
                }
            }
            if (fromJalali) {
                Text("روز هفته: ${jalali.getDayOfWeekName()}", style = MaterialTheme.typography.bodySmall)
            }
            Text(DateConverter.relativeToToday(jalali, today), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
            if (holiday != null) {
                Text("تعطیل رسمی: ${holiday.title}", style = MaterialTheme.typography.bodySmall, color = HolidayColor, fontWeight = FontWeight.SemiBold)
            } else if (jalali.dayOfWeek() == 6) {
                Text("جمعه (تعطیل هفتگی)", style = MaterialTheme.typography.bodySmall, color = HolidayColor)
            }
        }
    }
}
