package com.example.ui.designsystem

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.calendar.JalaliDate
import com.example.calendar.PersianText
import com.example.googlesync.CalendarBook
import com.example.googlesync.CalendarEntry
import java.time.LocalDate
import com.example.util.TaskTimeInput

@Composable
fun CalendarPanel(date: JalaliDate, raw: String?, onSave: (CalendarBook) -> Unit) {
    val book = remember(raw) { runCatching { CalendarBook.decode(raw) }.getOrNull() }
    if (book == null) {
        Text("خواندن تقویم ممکن نشد.")
        return
    }
    val day = date.toLocalDate()
    val events = book.entries.filter { day in it.first..it.last }.sortedBy { it.time }
    val today = LocalDate.now()
    val inside = day in today.minusDays(30)..today.plusDays(180)
    var expanded by remember(day) { mutableStateOf(false) }
    var editing by remember(day) { mutableStateOf<CalendarEntry?>(null) }
    var time by remember(day) { mutableStateOf("") }
    var title by remember(day) { mutableStateOf("") }
    TextButton(onClick = { expanded = !expanded }, modifier = Modifier.heightIn(min = 48.dp)) {
        Text(if (expanded) "بستن تقویم گوگل" else PersianText.toPersianDigits("تقویم گوگل  ·  ${events.size} رویداد"))
    }
    if (!expanded) return
    Column(Modifier.fillMaxWidth().heightIn(max = 255.dp).verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(PersianText.toPersianDigits(date.formatDetailed()), style = MaterialTheme.typography.titleMedium)
        if (!inside) Text("بازهٔ تقویم گوگل از ۳۰ روز قبل تا ۱۸۰ روز بعد است.")
        if (inside) {
            OutlinedTextField(title, { title = it.take(512) }, singleLine = true, modifier = Modifier.fillMaxWidth(),
                label = { Text(if (editing == null) "عنوان رویداد جدید" else "عنوان رویداد") })
            val parsed = TaskTimeInput.parse(if (editing == null) time else "")
            if (editing == null) {
                OutlinedTextField(time, { time = it.take(8) }, singleLine = true, modifier = Modifier.fillMaxWidth(),
                    isError = parsed == TaskTimeInput.Result.Invalid, label = { Text("ساعت شروع، نمونه ۹:۳۰") })
                Text("بدون ساعت، تمام‌روز است. با ساعت، یک ساعت طول می‌کشد.", style = MaterialTheme.typography.bodySmall)
            }
            Row {
                Button(enabled = parsed != TaskTimeInput.Result.Invalid && title.isNotBlank() && (editing == null || editing in book.entries), onClick = {
                    val hhmm = (parsed as? TaskTimeInput.Result.Valid)?.hhmm.orEmpty()
                    val updated = runCatching { book.edit(day, editing, title, hhmm) }.getOrNull()
                    if (updated == null) return@Button
                    onSave(updated)
                    time = ""
                    title = ""
                    editing = null
                }) { Text("ذخیره برای همگام‌سازی") }
                if (editing != null) TextButton(onClick = { title = ""; editing = null }) { Text("لغو") }
            }
        }
        for (item in events) {
            HorizontalDivider()
            Text(PersianText.toPersianDigits(item.time.ifEmpty { "تمام روز" }) + "  ·  " + item.title.ifBlank { item.pending ?: "بدون عنوان" })
            if (item.conflict) {
                Text("تغییر محلی ارسال نشد: " + item.pending, color = MaterialTheme.colorScheme.error)
                TextButton(onClick = { onSave(book.resolve(item, true)) }) {
                    Text(if (item.editable) "ارسال عنوان من" else "ساخت رویداد مستقل")
                }
                TextButton(onClick = { onSave(book.resolve(item, false)) }) { Text("صرف‌نظر از تغییر من") }
            } else {
                if (item.pending != null) Text("در صف ارسال: " + item.pending)
                if (item.editable && inside) TextButton(onClick = {
                    editing = item
                    title = item.pending ?: item.title
                }) { Text("ویرایش عنوان") }
            }
        }
    }
}
