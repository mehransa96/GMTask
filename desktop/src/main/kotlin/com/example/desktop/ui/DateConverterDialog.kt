package com.example.desktop.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.calendar.DateConverter
import com.example.calendar.JalaliCalendar
import com.example.calendar.JalaliDate
import com.example.calendar.PersianHolidays
import com.example.calendar.PersianText
import com.example.ui.theme.AppTheme

/** Jalali ⇄ Gregorian converter for the calendar screen (same rules as the Android app). */
@Composable
fun DateConverterDialog(initial: JalaliDate, today: JalaliDate, onShowInCalendar: (JalaliDate) -> Unit, onDismiss: () -> Unit) {
    val clipboard = LocalClipboardManager.current
    var fromJalali by remember { mutableStateOf(true) }
    var year by remember { mutableStateOf(initial.year.toString()) }
    var month by remember { mutableStateOf(initial.month.toString()) }
    var day by remember { mutableStateOf(initial.day.toString()) }
    val result = remember(fromJalali, year, month, day) {
        if (fromJalali) DateConverter.fromJalali(year, month, day) else DateConverter.fromGregorian(year, month, day)
    }
    val converted = (result as? DateConverter.Result.Success)?.value

    fun switchTo(jalaliInput: Boolean) {
        if (jalaliInput == fromJalali) return
        val source = converted ?: DateConverter.Converted(initial, initial.toLocalDate())
        if (jalaliInput) {
            year = "${source.jalali.year}"; month = "${source.jalali.month}"; day = "${source.jalali.day}"
        } else {
            year = "${source.gregorian.year}"; month = "${source.gregorian.monthValue}"; day = "${source.gregorian.dayOfMonth}"
        }
        fromJalali = jalaliInput
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("تبدیل تاریخ", fontWeight = FontWeight.Bold) },
        text = {
            Column(Modifier.width(420.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                    SegmentedButton(fromJalali, { switchTo(true) }, SegmentedButtonDefaults.itemShape(0, 2)) { Text("شمسی به میلادی") }
                    SegmentedButton(!fromJalali, { switchTo(false) }, SegmentedButtonDefaults.itemShape(1, 2)) { Text("میلادی به شمسی") }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(Triple("سال", year) { v: String -> year = v }, Triple("ماه", month) { v: String -> month = v }, Triple("روز", day) { v: String -> day = v })
                        .forEach { (label, value, set) ->
                            OutlinedTextField(
                                value = value,
                                onValueChange = { raw -> set(raw.filter { it.isDigit() }.take(5)) },
                                label = { Text(label) },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                        }
                }
                when (result) {
                    is DateConverter.Result.Error -> Text(result.messageFa, color = MaterialTheme.colorScheme.error)
                    is DateConverter.Result.Success -> {
                        val v = result.value
                        val j = v.jalali
                        val jalaliText = "${j.getDayOfWeekName()} ${PersianText.toPersianDigits(j.day.toString())} ${JalaliCalendar.monthName(j.month)} ${PersianText.toPersianDigits(j.year.toString())}"
                        val holiday = PersianHolidays.getHoliday(j.year, j.month, j.day)
                        Surface(shape = RoundedCornerShape(14.dp), color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f), modifier = Modifier.fillMaxWidth()) {
                            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(if (fromJalali) DateConverter.formatGregorianFa(v.gregorian) else jalaliText, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                Text(if (fromJalali) DateConverter.formatGregorianEn(v.gregorian) else j.formatNumeric(persianDigits = true), style = MaterialTheme.typography.bodySmall)
                                if (fromJalali) Text("روز هفته: ${j.getDayOfWeekName()}", style = MaterialTheme.typography.bodySmall)
                                Text(DateConverter.relativeToToday(j, today), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                                if (holiday != null) Text("تعطیل رسمی: ${holiday.title}", style = MaterialTheme.typography.bodySmall, color = AppTheme.status.holiday)
                                TextButton(onClick = {
                                    clipboard.setText(AnnotatedString(if (fromJalali) v.gregorian.toString() else j.formatNumeric(false)))
                                }) { Text("کپی نتیجه") }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = { converted?.let { onShowInCalendar(it.jalali) } }, enabled = converted != null) { Text("نمایش در تقویم") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("بستن") } }
    )
}
