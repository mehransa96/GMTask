package com.example.desktop.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.desktop.dastyar.DastyarState
import com.example.desktop.dastyar.HotkeyAction
import com.example.desktop.dastyar.SpeechModels
import com.example.desktop.dastyar.VoiceText
import com.example.desktop.dastyar.VoiceTyping
import com.example.desktop.dastyar.WindowsBridge
import java.io.File

/** «تایپ با گفتار»: offline Persian dictation into any program, its models and settings. */
@Composable
internal fun VoiceTab(d: DastyarState) {
    val v = d.voice
    LaunchedEffect(Unit) { v.refreshDevices() }
    val hotkey = d.hotkeyLabel(HotkeyAction.DICTATION)
    val ready = v.activeDir != null

    SectionCard("تایپ با گفتار") {
        Text(
            "در هر برنامه‌ای (ورد، مرورگر، تلگرام…) مکان‌نما را بگذارید، $hotkey را بزنید و فارسی حرف بزنید؛ متن همان‌جا تایپ می‌شود. " +
                "دوباره $hotkey یعنی توقف. تشخیص گفتار کاملاً آفلاین و روی همین رایانه انجام می‌شود.",
            style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(12.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Switch(v.enabled, { v.chooseEnabled(it) })
            Spacer(Modifier.width(12.dp))
            Text("تایپ با گفتار با میان‌بر $hotkey فعال باشد")
        }
        if (!WindowsBridge.isWindows) {
            Text("تایپ در برنامه‌های دیگر فقط در ویندوز کار می‌کند؛ «آزمایش» همه‌جا در دسترس است.", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.labelMedium)
        }
        if (!ready) {
            Spacer(Modifier.height(8.dp))
            Text("ابتدا یکی از مدل‌های زیر را دانلود کنید.", color = MaterialTheme.colorScheme.error)
        }
        Spacer(Modifier.height(12.dp))
        StatusRow(v)
        Spacer(Modifier.height(12.dp))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            val testing = v.isActive && v.mode == VoiceTyping.Mode.TEST
            Button(
                onClick = { v.toggle(VoiceTyping.Mode.TEST) },
                enabled = ready && (!v.isActive || testing) && v.status != VoiceTyping.Status.STOPPING,
                colors = if (testing) ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error) else ButtonDefaults.buttonColors()
            ) {
                Icon(if (testing) Icons.Outlined.Stop else Icons.Outlined.Mic, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text(if (testing) "توقف آزمایش" else "آزمایش در همین صفحه")
            }
            if (v.isActive && v.mode == VoiceTyping.Mode.TYPE) OutlinedButton(onClick = { v.stop() }) { Text("توقف تایپ با گفتار") }
            TextButton(onClick = { v.testText = "" }, enabled = v.testText.isNotEmpty()) { Text("پاک کردن") }
            TextButton(onClick = { WindowsBridge.setClipboardText(v.testText); d.notify("کپی شد") }, enabled = v.testText.isNotEmpty()) { Text("کپی متن") }
        }
        Spacer(Modifier.height(8.dp))
        OutlinedTextField(
            v.testText, { v.testText = it }, modifier = Modifier.fillMaxWidth().heightIn(min = 120.dp),
            placeholder = { Text("متن آزمایش اینجا نوشته می‌شود…") }
        )
    }

    SectionCard("مدل تشخیص گفتار") {
        Text(
            "مدل‌های «شنوا» (مجوز Apache-2.0) یک بار از اینترنت دریافت و در پوشه داده GMTask نگه داشته می‌شوند. هر مدل بعد از دانلود با SHA-256 بررسی می‌شود.",
            style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(8.dp))
        SpeechModels.CATALOG.forEach { m ->
            val installed = v.isInstalled(m)
            val selected = v.customDir == null && v.modelId == m.id
            val dl = v.download
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)
                    .border(1.dp, if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(12.dp))
                    .padding(12.dp)
            ) {
                RadioButton(selected = selected, onClick = { v.chooseCustomDir(null); v.chooseModel(m) }, enabled = installed)
                Spacer(Modifier.width(8.dp))
                Column(Modifier.weight(1f)) {
                    Text("${m.name} — ${m.mode}", fontWeight = FontWeight.Medium)
                    Text("${m.sizeLabel} · ${m.wer}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(m.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    if (dl != null && dl.model == m) {
                        Spacer(Modifier.height(6.dp))
                        Text(
                            if (dl.percent >= 0) "در حال دریافت ${dl.file}… ${fa(dl.percent)}٪" else "در حال دریافت ${dl.file}…",
                            style = MaterialTheme.typography.labelMedium
                        )
                        if (dl.percent >= 0) LinearProgressIndicator(progress = { dl.percent / 100f }, modifier = Modifier.fillMaxWidth())
                        else LinearProgressIndicator(Modifier.fillMaxWidth())
                    }
                }
                Spacer(Modifier.width(8.dp))
                when {
                    dl != null && dl.model == m -> TextButton(onClick = { v.cancelDownload() }) { Text("لغو") }
                    installed -> TextButton(onClick = { v.removeModel(m) }, enabled = !v.isActive) { Text("حذف") }
                    else -> OutlinedButton(onClick = { v.installModel(m) }, enabled = dl == null) { Text("دانلود") }
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        Text(
            v.customDir?.let { "مدل در حال استفاده از پوشه دلخواه: $it" } ?: "اگر مدل را جای دیگری دارید (پوشه‌ای با model.onnx و tokens.txt)، می‌توانید همان را انتخاب کنید.",
            style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            TextButton(onClick = { chooseModelFolder()?.let { dir -> v.chooseCustomDir(dir)?.let(d.notify) } }) { Text("انتخاب پوشه مدل") }
            if (v.customDir != null) TextButton(onClick = { v.chooseCustomDir(null) }) { Text("استفاده از مدل‌های بالا") }
        }
    }

    SectionCard("میکروفون") {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("دستگاه ورودی:", style = MaterialTheme.typography.labelLarge)
            TextButton(onClick = { v.refreshDevices() }) { Text("به‌روزرسانی فهرست") }
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(selected = v.microphone == null, onClick = { v.chooseMicrophone(null) }, label = { Text("پیش‌فرض ویندوز") })
            v.devices.forEach { name -> FilterChip(selected = v.microphone == name, onClick = { v.chooseMicrophone(name) }, label = { Text(name) }) }
        }
        if (v.microphone != null && v.microphone !in v.devices && v.devices.isNotEmpty()) {
            Text("میکروفون انتخاب‌شده الان وصل نیست؛ از پیش‌فرض ویندوز استفاده می‌شود.", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.error)
        }
    }

    SectionCard("تنظیمات تشخیص و تایپ") {
        CheckRow(v.incremental, { v.chooseIncremental(it) }, "تایپ هم‌زمان با حرف زدن (کلمه‌ها پس از ثابت شدن تایپ می‌شوند)")
        CheckRow(v.punctuation, { v.choosePunctuation(it) }, "فرمان‌های گفتاری نشانه‌گذاری («نقطه»، «ویرگول»، «علامت سوال»، «خط جدید»…)")
        CheckRow(v.persianDigits, { v.choosePersianDigits(it) }, "اعداد گفته‌شده با رقم فارسی نوشته شوند (۲۵ به جای «بیست و پنج»)")
        CheckRow(v.showOverlay, { v.chooseShowOverlay(it) }, "نوار کوچک «در حال شنیدن» هنگام تایپ با گفتار نمایش داده شود")
        Spacer(Modifier.height(8.dp))
        VoiceSlider("پایداری کلمه‌ها (بیشتر = خطای کمتر، تأخیر بیشتر)", v.stability, 1..4) { v.chooseStability(it) }
        VoiceSlider("فاصله به‌روزرسانی (میلی‌ثانیه)", v.intervalMs, 400..2000, steps = 15) { v.chooseInterval(it / 100 * 100) }
        VoiceSlider("رشته‌های پردازش (CPU)", v.threads, 1..8) { v.chooseThreads(it) }
    }

    SectionCard("فرمان‌های گفتاری") {
        val rows = listOf(
            "نقطه" to ".", "ویرگول / کاما" to "،", "علامت سوال" to "؟", "علامت تعجب" to "!", "دو نقطه" to ":", "نقطه ویرگول" to "؛",
            "خط جدید / سر خط" to "Enter", "پرانتز باز / باز کردن پرانتز" to "(", "پرانتز بسته / بستن پرانتز" to ")", "خط تیره" to "-"
        )
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            rows.forEach { (say, sym) -> MetaChip("«$say» ← $sym") }
        }
        Spacer(Modifier.height(8.dp))
        Text(
            "عددها: «بیست و پنج» ← ${VoiceText.toPersianDigits("25")}، «سه هزار و دویست» ← ${VoiceText.toPersianDigits("3200")}. " +
                "اگر هنگام صحبت پنجره دیگری را جلو بیاورید، تایپ صبر می‌کند تا به پنجره اول برگردید.",
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun StatusRow(v: VoiceTyping) {
    val (label, color) = when (v.status) {
        VoiceTyping.Status.IDLE -> "آماده" to MaterialTheme.colorScheme.onSurfaceVariant
        VoiceTyping.Status.STARTING -> "در حال بارگذاری مدل…" to MaterialTheme.colorScheme.tertiary
        VoiceTyping.Status.LISTENING -> (if (v.paused) "منتظر بازگشت به پنجره اول" else "در حال شنیدن") to MaterialTheme.colorScheme.error
        VoiceTyping.Status.STOPPING -> "در حال پایان…" to MaterialTheme.colorScheme.tertiary
    }
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(10.dp).clip(CircleShape).background(color))
        Spacer(Modifier.width(8.dp))
        Text(label, fontWeight = FontWeight.Medium)
        Spacer(Modifier.width(16.dp))
        if (v.isActive) LevelMeter(v.level, Modifier.width(160.dp))
    }
    if (v.isActive && v.partial.isNotEmpty()) {
        Text(v.partial, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, modifier = Modifier.padding(top = 4.dp))
    }
}

@Composable
private fun LevelMeter(level: Float, modifier: Modifier = Modifier) {
    // RMS of speech is roughly 0.01–0.3; a square root spreads it over the bar.
    val f = Math.sqrt((level / 0.3f).coerceIn(0f, 1f).toDouble()).toFloat()
    Box(modifier.height(8.dp).clip(RoundedCornerShape(4.dp)).background(MaterialTheme.colorScheme.surfaceVariant)) {
        Box(Modifier.fillMaxHeight().fillMaxWidth(f).background(MaterialTheme.colorScheme.primary))
    }
}

@Composable
private fun CheckRow(checked: Boolean, onChange: (Boolean) -> Unit, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Checkbox(checked, onChange)
        Text(label)
    }
}

@Composable
private fun VoiceSlider(label: String, value: Int, range: IntRange, steps: Int = range.last - range.first - 1, onChange: (Int) -> Unit) {
    Column(Modifier.padding(vertical = 4.dp).widthIn(max = 520.dp)) {
        Text("$label: ${fa(value)}", style = MaterialTheme.typography.labelLarge)
        Slider(value.toFloat(), { onChange(Math.round(it)) }, valueRange = range.first.toFloat()..range.last.toFloat(), steps = steps.coerceAtLeast(0))
    }
}

/** The always-on-top «در حال شنیدن» strip shown while dictating into another program. */
@Composable
fun DictationOverlay(v: VoiceTyping) {
    Box(Modifier.fillMaxSize().padding(4.dp)) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxSize()
                // Opaque even with Liquid Glass themes: the strip floats over other programs.
                .background(MaterialTheme.colorScheme.surface.copy(alpha = 1f), RoundedCornerShape(16.dp))
                .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(16.dp))
                .padding(horizontal = 14.dp, vertical = 10.dp)
        ) {
            Box(
                Modifier.size(36.dp).clip(CircleShape).background(if (v.paused) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.error),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Outlined.Mic, contentDescription = null, tint = MaterialTheme.colorScheme.onError, modifier = Modifier.size(20.dp))
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    when {
                        v.status == VoiceTyping.Status.STARTING -> "در حال بارگذاری مدل…"
                        v.paused -> "پنجره عوض شد؛ برای ادامه تایپ برگردید"
                        else -> "در حال شنیدن…"
                    },
                    fontWeight = FontWeight.Medium, style = MaterialTheme.typography.bodyMedium
                )
                Spacer(Modifier.height(4.dp))
                if (v.partial.isNotEmpty()) Text(v.partial, maxLines = 1, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                else LevelMeter(v.level, Modifier.fillMaxWidth())
            }
            Spacer(Modifier.width(8.dp))
            TextButton(onClick = { v.stop() }) { Text("توقف") }
        }
    }
}

private fun chooseModelFolder(): File? {
    val chooser = javax.swing.JFileChooser().apply { fileSelectionMode = javax.swing.JFileChooser.DIRECTORIES_ONLY; dialogTitle = "پوشه مدل (model.onnx و tokens.txt)" }
    return if (chooser.showOpenDialog(null) == javax.swing.JFileChooser.APPROVE_OPTION) chooser.selectedFile else null
}
