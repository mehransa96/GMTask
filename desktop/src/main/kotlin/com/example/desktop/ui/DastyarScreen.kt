package com.example.desktop.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.draganddrop.dragAndDropTarget
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.UploadFile
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.draganddrop.DragAndDropEvent
import androidx.compose.ui.draganddrop.DragAndDropTarget
import androidx.compose.ui.draganddrop.awtTransferable
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.desktop.AppState
import com.example.desktop.dastyar.DastyarState
import com.example.desktop.dastyar.DastyarTab
import com.example.desktop.dastyar.FileOp
import com.example.desktop.dastyar.HotkeyAction
import com.example.desktop.dastyar.ImageBaz
import com.example.desktop.dastyar.KeyboardLayout
import com.example.desktop.dastyar.QrCodes
import com.example.desktop.dastyar.SmartText
import com.example.desktop.dastyar.ToolResult
import com.example.desktop.dastyar.WindowsBridge
import kotlinx.coroutines.launch
import java.awt.FileDialog
import java.awt.Frame
import java.awt.datatransfer.DataFlavor
import java.io.File

/** «دستیار»: the text, AI, file and image tools brought over from Dastyar Farsi (Windows app only). */
@Composable
fun DastyarScreen(state: AppState) {
    val d = state.dastyar
    Column(Modifier.fillMaxSize()) {
        ScreenHeader("دستیار", "ابزار متن، هوش‌یار، تایپ با گفتار، فایل‌باز و تصویرباز؛ با میان‌برهای سراسری در همه برنامه‌های ویندوز")
        Row(Modifier.padding(horizontal = 28.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            DastyarTab.entries.forEach { t -> FilterChip(selected = d.tab == t, onClick = { d.tab = t }, label = { Text(t.title) }) }
        }
        Spacer(Modifier.height(12.dp))
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(start = 28.dp, end = 28.dp, bottom = 28.dp).widthIn(max = 1000.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            when (d.tab) {
                DastyarTab.TEXT -> TextToolsTab(d)
                DastyarTab.SMART -> SmartTab(d)
                DastyarTab.VOICE -> VoiceTab(d)
                DastyarTab.FILES -> FilesTab(d)
                DastyarTab.IMAGES -> ImagesTab(d)
                DastyarTab.SETTINGS -> DastyarSettingsTab(d)
            }
        }
    }
}

// ------------------------------------------------------------------------------------ text --

@Composable
private fun TextToolsTab(d: DastyarState) {
    var text by remember { mutableStateOf("") }
    SectionCard("اصلاح زبان متن و اعداد") {
        Text(
            "متنی که با زبان اشتباه صفحه‌کلید تایپ شده (مثل «sghl» به جای «سلام») را اینجا بچسبانید، یا در هر برنامه‌ای انتخابش کنید و ${d.hotkeyLabel(HotkeyAction.LAYOUT_FIX)} را بزنید.",
            style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(12.dp))
        OutlinedTextField(text, { text = it }, modifier = Modifier.fillMaxWidth().heightIn(min = 140.dp), placeholder = { Text("متن را اینجا بنویسید یا بچسبانید…") })
        Spacer(Modifier.height(12.dp))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = { text = KeyboardLayout.fix(text, d.keyboardVariant) }, enabled = text.isNotBlank()) { Text("اصلاح زبان متن") }
            OutlinedButton(onClick = { text = com.example.calendar.PersianText.toPersianDigits(text) }, enabled = text.isNotBlank()) { Text("ارقام فارسی") }
            OutlinedButton(onClick = { text = com.example.calendar.PersianText.toLatinDigits(text) }, enabled = text.isNotBlank()) { Text("ارقام انگلیسی") }
            OutlinedButton(onClick = { d.qrText = text }, enabled = text.isNotBlank() && QrCodes.fits(text)) { Text("ساخت QR") }
            OutlinedButton(onClick = { WindowsBridge.setClipboardText(text); d.notify("کپی شد") }, enabled = text.isNotEmpty()) { Text("کپی") }
            TextButton(onClick = { text = WindowsBridge.clipboardText().orEmpty() }) { Text("چسباندن از کلیپ‌بورد") }
        }
        Spacer(Modifier.height(16.dp))
        FieldLabel("چیدمان صفحه‌کلید فارسی")
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            KeyboardLayout.Variant.entries.forEach { v -> FilterChip(selected = d.keyboardVariant == v, onClick = { d.chooseKeyboardVariant(v) }, label = { Text(v.title) }) }
        }
    }
}

// ----------------------------------------------------------------------------------- smart --

@Composable
private fun SmartTab(d: DastyarState) {
    var key by remember { mutableStateOf("") }
    var model by remember { mutableStateOf(d.aiModel) }
    var extra by remember { mutableStateOf("") }
    SectionCard("هوش‌یار متن") {
        Text(
            "اصلاح نگارش، رسمی‌نویسی، خلاصه، ترجمه و نوشتن پاسخ با Claude. در هر برنامه‌ای متن را انتخاب کنید و ${d.hotkeyLabel(HotkeyAction.SMART)} را بزنید تا اینجا بیاید.",
            style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(12.dp))
        OutlinedTextField(d.smartInput, { d.smartInput = it }, label = { Text("متن") }, modifier = Modifier.fillMaxWidth().heightIn(min = 120.dp))
        Spacer(Modifier.height(8.dp))
        OutlinedTextField(extra, { extra = it }, label = { Text("درخواست تکمیلی (اختیاری)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        Spacer(Modifier.height(12.dp))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            SmartText.Mode.entries.forEach { m ->
                OutlinedButton(onClick = { d.runSmart(m, extra) }, enabled = !d.smartBusy && d.smartInput.isNotBlank() && d.hasApiKey) { Text(m.title) }
            }
        }
        if (d.smartBusy) { Spacer(Modifier.height(12.dp)); LinearProgressIndicator(Modifier.fillMaxWidth()) }
        if (d.smartResult.isNotEmpty()) {
            Spacer(Modifier.height(16.dp))
            FieldLabel("نتیجه")
            OutlinedTextField(d.smartResult, { d.smartResult = it }, modifier = Modifier.fillMaxWidth().heightIn(min = 120.dp))
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = { WindowsBridge.setClipboardText(d.smartResult); d.notify("نتیجه کپی شد") }) { Text("کپی نتیجه") }
                if (d.canReplaceInSource) OutlinedButton(onClick = { d.replaceInSource() }) { Text("جایگزینی در برنامه مبدأ") }
                TextButton(onClick = { d.smartInput = d.smartResult; d.smartResult = "" }) { Text("ادامه روی نتیجه") }
            }
        }
    }
    SectionCard("اتصال به Claude") {
        Text(
            if (d.hasApiKey) "کلید API ذخیره شده است (رمزگذاری‌شده برای همین حساب ویندوز)." else "کلید API شخصی Anthropic را وارد کنید؛ فقط روی همین رایانه و رمزگذاری‌شده ذخیره می‌شود.",
            style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(8.dp))
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(key, { key = it }, label = { Text("کلید API") }, singleLine = true, visualTransformation = PasswordVisualTransformation(), modifier = Modifier.weight(1f))
            Button(onClick = { d.saveApiKey(key); key = "" }, enabled = key.isNotBlank()) { Text("ذخیره") }
            if (d.hasApiKey) TextButton(onClick = { d.saveApiKey("") }) { Text("حذف کلید") }
        }
        Spacer(Modifier.height(8.dp))
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(model, { model = it }, label = { Text("مدل") }, singleLine = true, modifier = Modifier.weight(1f))
            OutlinedButton(onClick = { d.chooseAiModel(model) }, enabled = model.trim() != d.aiModel) { Text("ذخیره مدل") }
        }
    }
}

// ----------------------------------------------------------------------------------- files --

@OptIn(ExperimentalComposeUiApi::class)
@Composable
private fun DropZone(d: DastyarState, hint: String) {
    var hover by remember { mutableStateOf(false) }
    val target = remember(d) {
        object : DragAndDropTarget {
            override fun onEntered(event: DragAndDropEvent) { hover = true }
            override fun onExited(event: DragAndDropEvent) { hover = false }
            override fun onEnded(event: DragAndDropEvent) { hover = false }
            override fun onDrop(event: DragAndDropEvent): Boolean {
                hover = false
                @Suppress("UNCHECKED_CAST")
                val files = runCatching { event.awtTransferable.getTransferData(DataFlavor.javaFileListFlavor) as List<File> }.getOrNull() ?: return false
                d.addFiles(files)
                return true
            }
        }
    }
    val border = if (hover) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.fillMaxWidth()
            .border(2.dp, border, RoundedCornerShape(14.dp))
            .background(if (hover) MaterialTheme.colorScheme.primary.copy(alpha = 0.06f) else MaterialTheme.colorScheme.surfaceContainer, RoundedCornerShape(14.dp))
            .dragAndDropTarget(shouldStartDragAndDrop = { true }, target = target)
            .clickable { d.addFiles(chooseFiles()) }
            .padding(24.dp)
    ) {
        Icon(Icons.Outlined.UploadFile, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(32.dp))
        Spacer(Modifier.height(8.dp))
        Text(if (d.files.isEmpty()) hint else "${fa(d.files.size)} فایل انتخاب شده", textAlign = TextAlign.Center)
        Text("یا برای انتخاب فایل کلیک کنید", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
    if (d.files.isNotEmpty()) {
        Spacer(Modifier.height(8.dp))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            d.files.take(30).forEach { f -> MetaChip(f.name) }
            if (d.files.size > 30) MetaChip("+${fa(d.files.size - 30)}")
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            TextButton(onClick = { d.files.clear() }) { Text("پاک کردن فهرست") }
            TextButton(onClick = { WindowsBridge.setClipboardText(d.files.joinToString("\r\n") { it.absolutePath }); d.notify("مسیرها کپی شد") }) { Text("کپی مسیرها") }
        }
    }
}

@Composable
private fun FilesTab(d: DastyarState) {
    SectionCard("فایل‌باز") {
        DropZone(d, "فایل‌ها را بکشید و اینجا رها کنید (${d.hotkeyLabel(HotkeyAction.FILEBOX)} فایل‌های کپی‌شده در Explorer را هم می‌آورد)")
        Spacer(Modifier.height(16.dp))
        val ops = FileOp.entries.filter { it.appliesTo(d.files) }
        if (d.files.isNotEmpty() && ops.isEmpty()) Text("برای این نوع فایل کاری تعریف نشده است.", color = MaterialTheme.colorScheme.onSurfaceVariant)
        if (FileOp.SPEECH_TEXT in ops && d.voice.activeDir == null) {
            Text(
                "برای «متن گفتار» ابتدا مدل تشخیص گفتار را از زبانه «تایپ با گفتار» دانلود کنید.",
                style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(bottom = 4.dp)
            )
        }
        ops.groupBy { it.group }.forEach { (group, list) ->
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(vertical = 4.dp)) {
                Text(group, style = MaterialTheme.typography.labelLarge, modifier = Modifier.width(72.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    list.forEach { op ->
                        val needsModel = op == FileOp.SPEECH_TEXT || op == FileOp.SPEECH_SRT
                        OutlinedButton(
                            onClick = { d.runFileOp(op) },
                            enabled = !d.busy && (!op.needsFfmpeg || d.ffmpegInstalled) && (!needsModel || d.voice.activeDir != null)
                        ) { Text(op.title) }
                    }
                }
            }
        }
        if (d.files.isNotEmpty()) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(vertical = 4.dp)) {
                Text("گوشی", style = MaterialTheme.typography.labelLarge, modifier = Modifier.width(72.dp))
                if (d.shareUrl == null) OutlinedButton(onClick = { d.startShare() }) { Text("ارسال به گوشی با QR") }
                else OutlinedButton(onClick = { d.stopShare() }) { Text("توقف ارسال") }
            }
        }
        d.shareUrl?.let { url ->
            Spacer(Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                QrImage(url, 180)
                Column {
                    Text("گوشی و رایانه باید به یک Wi‑Fi وصل باشند. QR را با دوربین گوشی بخوانید.", style = MaterialTheme.typography.bodyMedium)
                    Spacer(Modifier.height(6.dp))
                    Text(url, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
        Progress(d)
    }
    SectionCard("تنظیمات تبدیل") {
        val o = d.fileOptions
        LabeledSlider("کیفیت تصویر", o.imageQuality, 30..100) { d.fileOptions = o.copy(imageQuality = it) }
        NumberField("عرض دلخواه تصویر (پیکسل)", o.imageWidth) { d.fileOptions = d.fileOptions.copy(imageWidth = it.coerceIn(16, 10000)) }
        LabeledSlider("کیفیت ویدئو", o.videoQuality, 0..100) { d.fileOptions = o.copy(videoQuality = it) }
        LabeledSlider("کاهش حجم ویدئو (٪؛ صفر یعنی بر اساس کیفیت)", o.videoReduction, 0..90) { d.fileOptions = o.copy(videoReduction = it) }
        FieldLabel("بیشترین ارتفاع ویدئو")
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(0 to "بدون تغییر", 1080 to "1080p", 720 to "720p", 480 to "480p").forEach { (h, label) ->
                FilterChip(selected = o.videoMaxHeight == h, onClick = { d.fileOptions = o.copy(videoMaxHeight = h) }, label = { Text(label) })
            }
        }
    }
    FfmpegCard(d)
    Results(d.results)
}

@Composable
private fun FfmpegCard(d: DastyarState) {
    SectionCard("موتور صوت و ویدئو (FFmpeg)") {
        val installing = d.ffmpegInstalling
        when {
            d.ffmpegInstalled -> Text("FFmpeg آماده است؛ تبدیل ویدئو، صدا و WebP فعال است.", style = MaterialTheme.typography.bodyMedium)
            installing != null -> {
                Text(if (installing >= 0) "در حال دریافت FFmpeg… ${fa(installing)}٪" else "در حال دریافت FFmpeg…")
                Spacer(Modifier.height(8.dp))
                if (installing >= 0) LinearProgressIndicator(progress = { installing / 100f }, modifier = Modifier.fillMaxWidth()) else LinearProgressIndicator(Modifier.fillMaxWidth())
            }
            else -> {
                Text("برای تبدیل ویدئو و صدا و ساخت WebP، FFmpeg لازم است (حدود ۸۰ مگابایت، یک بار).", style = MaterialTheme.typography.bodyMedium)
                Spacer(Modifier.height(8.dp))
                Button(onClick = { d.installFfmpeg() }, enabled = WindowsBridge.isWindows) { Text("نصب FFmpeg") }
            }
        }
    }
}

@Composable
private fun Progress(d: DastyarState) {
    val p = d.progress ?: return
    Spacer(Modifier.height(12.dp))
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(p, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
        TextButton(onClick = { d.cancel() }) { Text("لغو") }
    }
    LinearProgressIndicator(Modifier.fillMaxWidth())
}

@Composable
private fun Results(results: List<ToolResult>) {
    if (results.isEmpty()) return
    SectionCard("نتیجه آخرین پردازش") {
        results.forEach { r ->
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                Icon(
                    if (r.error == null) Icons.Outlined.CheckCircle else Icons.Outlined.ErrorOutline, contentDescription = null,
                    tint = if (r.error == null) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error, modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.width(8.dp))
                Column(Modifier.weight(1f)) {
                    Text(r.source.name, fontWeight = FontWeight.Medium)
                    Text(
                        r.error ?: r.outputs.joinToString("، ") { it.name }.ifEmpty { "انجام شد" },
                        style = MaterialTheme.typography.labelMedium,
                        color = if (r.error == null) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.error,
                        maxLines = 2
                    )
                }
                r.outputs.firstOrNull()?.let { out ->
                    TextButton(onClick = { reveal(out) }) { Icon(Icons.Outlined.FolderOpen, null, Modifier.size(16.dp)); Spacer(Modifier.width(4.dp)); Text("پوشه") }
                    TextButton(onClick = { WindowsBridge.setClipboardText(r.outputs.joinToString("\r\n") { it.absolutePath }) }) {
                        Icon(Icons.Outlined.ContentCopy, null, Modifier.size(16.dp)); Spacer(Modifier.width(4.dp)); Text("مسیر")
                    }
                }
            }
        }
    }
}

// ---------------------------------------------------------------------------------- images --

@Composable
private fun ImagesTab(d: DastyarState) {
    val scope = rememberCoroutineScope()
    SectionCard("تصویرباز") {
        DropZone(d, "تصاویر را بکشید و اینجا رها کنید، یا تصویر کپی‌شده را با ${d.hotkeyLabel(HotkeyAction.CLIPBOARD_IMAGE)} پردازش کنید")
        Spacer(Modifier.height(16.dp))
        FieldLabel("نوع خروجی")
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ImageBaz.Mode.entries.forEach { m -> FilterChip(selected = d.imageMode == m, onClick = { d.chooseImageMode(m) }, label = { Text(m.title) }) }
        }
        Text(d.imageMode.hint, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 4.dp))
        Spacer(Modifier.height(12.dp))
        var widths by remember { mutableStateOf(d.imageWidths.joinToString("، ")) }
        OutlinedTextField(widths, { widths = it; d.chooseImageWidths(it) }, label = { Text("عرض‌های WebP (پیکسل، با ویرگول)") }, singleLine = true, modifier = Modifier.widthIn(max = 420.dp))
        LabeledSlider("کیفیت WebP", d.imageQuality, 30..100) { d.chooseImageQuality(it) }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Checkbox(d.imageCopyLargest, { d.chooseImageCopyLargest(it) })
            Text("پس از پردازش تصویر کلیپ‌بورد، بزرگ‌ترین خروجی کپی شود")
        }
        Spacer(Modifier.height(8.dp))
        val hasImages = d.files.any { com.example.desktop.dastyar.FileKinds.of(it) == com.example.desktop.dastyar.FileKind.IMAGE }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = { d.runImageBaz() }, enabled = !d.busy && hasImages) { Text("پردازش تصاویر") }
            OutlinedButton(onClick = { scope.launch { d.processClipboardImage() } }, enabled = !d.busy) { Text("تصویر کلیپ‌بورد") }
            TextButton(onClick = { d.imageOutputDir.mkdirs(); openFolder(d.imageOutputDir) }) { Text("باز کردن پوشه خروجی") }
        }
        if (!d.ffmpegInstalled && d.imageMode != ImageBaz.Mode.ICON) {
            Text("ساخت WebP به FFmpeg نیاز دارد؛ از زبانه «فایل‌باز» نصبش کنید.", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(top = 8.dp))
        }
        Progress(d)
    }
    Results(d.results)
}

// -------------------------------------------------------------------------------- settings --

@Composable
private fun DastyarSettingsTab(d: DastyarState) {
    SectionCard("میان‌برهای سراسری") {
        if (!WindowsBridge.isWindows) {
            Text("میان‌برهای سراسری فقط در ویندوز کار می‌کنند.", color = MaterialTheme.colorScheme.error)
            Spacer(Modifier.height(8.dp))
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Switch(d.hotkeysEnabled, { d.chooseHotkeysEnabled(it) })
            Spacer(Modifier.width(12.dp))
            Text("میان‌برها در همه برنامه‌ها فعال باشند (حتی وقتی GMTask در پس‌زمینه است)")
        }
        Spacer(Modifier.height(12.dp))
        HotkeyAction.entries.forEach { a -> HotkeyRow(d, a) }
        Text("ترکیب باید دست‌کم Ctrl، Alt یا Win داشته باشد، مثل Ctrl+Alt+L. خالی گذاشتن، آن میان‌بر را خاموش می‌کند.", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
    SectionCard("منوی کلیک‌راست ویندوز") {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Switch(d.explorerMenu, { d.chooseExplorerMenu(it) }, enabled = com.example.desktop.dastyar.ExplorerMenu.isAvailable)
            Spacer(Modifier.width(12.dp))
            Text("گزینه «${com.example.desktop.dastyar.ExplorerMenu.TITLE}» در منوی کلیک‌راست فایل‌ها")
        }
        Text(
            when {
                !WindowsBridge.isWindows -> "فقط در ویندوز."
                !com.example.desktop.dastyar.ExplorerMenu.isAvailable -> "فقط در نسخه نصب‌شده GMTask (فایل MSI یا EXE) در دسترس است."
                else -> "فایل‌های انتخاب‌شده در Explorer با یک کلیک به «فایل‌باز» می‌آیند. پیش از حذف GMTask این گزینه را خاموش کنید تا در منو باقی نماند."
            },
            style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
    SectionCard("محل ذخیره خروجی‌ها") {
        Text(
            d.outputDir?.let { "همه خروجی‌ها در: ${it.path}" } ?: "خروجی فایل‌باز کنار فایل اصلی ذخیره می‌شود و خروجی تصویرباز در Documents\\GMTask\\images.",
            style = MaterialTheme.typography.bodyMedium
        )
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = { chooseFolder()?.let { d.chooseOutputDir(it) } }) { Text("انتخاب پوشه") }
            if (d.outputDir != null) TextButton(onClick = { d.chooseOutputDir(null) }) { Text("کنار فایل اصلی") }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Checkbox(d.timestampNames, { d.chooseTimestampNames(it) })
            Text("زمان ساخت به نام فایل‌های خروجی اضافه شود")
        }
    }
}

@Composable
private fun HotkeyRow(d: DastyarState, a: HotkeyAction) {
    var text by remember(d.hotkeys) { mutableStateOf(d.hotkeys[a]?.toString().orEmpty()) }
    var error by remember { mutableStateOf<String?>(null) }
    val refused = a in d.hotkeyErrors
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(vertical = 4.dp)) {
        Text(a.title, modifier = Modifier.width(260.dp))
        val message = error ?: if (refused) "برنامه دیگری این ترکیب را گرفته است" else null
        OutlinedTextField(
            text, { text = it; error = null }, singleLine = true, modifier = Modifier.width(220.dp),
            isError = message != null,
            supportingText = if (message != null) { { Text(message) } } else null
        )
        Spacer(Modifier.width(8.dp))
        TextButton(onClick = { error = d.chooseHotkey(a, text) }, enabled = text != d.hotkeys[a]?.toString().orEmpty()) { Text("ذخیره") }
        TextButton(onClick = { text = a.default; error = d.chooseHotkey(a, a.default) }) { Text("پیش‌فرض") }
    }
}

// ---------------------------------------------------------------------------------- shared --

@Composable
fun QrImage(text: String, size: Int) {
    val bitmap = remember(text) { runCatching { QrCodes.image(text, size * 2).toComposeImageBitmap() }.getOrNull() }
    if (bitmap == null) {
        Text("متن برای QR بیش از حد طولانی است", color = MaterialTheme.colorScheme.error)
        return
    }
    Image(bitmap, contentDescription = "QR", modifier = Modifier.size(size.dp).background(androidx.compose.ui.graphics.Color.White, RoundedCornerShape(8.dp)).padding(6.dp))
}

/** Content of the always-on-top QR window (Ctrl+Alt+Q). */
@Composable
fun QrWindowContent(d: DastyarState, text: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surface).padding(20.dp)) {
        QrImage(text, 300)
        Spacer(Modifier.height(12.dp))
        Text(text.take(160) + if (text.length > 160) "…" else "", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 3)
        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = { runCatching { WindowsBridge.setClipboardImage(QrCodes.image(text, 600)) }; d.notify("تصویر QR کپی شد") }) { Text("کپی تصویر") }
            OutlinedButton(onClick = { saveQr(text) }) { Text("ذخیره PNG") }
            TextButton(onClick = { d.qrText = null }) { Text("بستن") }
        }
    }
}

@Composable
private fun LabeledSlider(label: String, value: Int, range: IntRange, onChange: (Int) -> Unit) {
    Column(Modifier.padding(vertical = 4.dp).widthIn(max = 520.dp)) {
        Text("$label: ${fa(value)}", style = MaterialTheme.typography.labelLarge)
        Slider(value.toFloat(), { onChange(it.toInt()) }, valueRange = range.first.toFloat()..range.last.toFloat())
    }
}

@Composable
private fun NumberField(label: String, value: Int, onChange: (Int) -> Unit) {
    var text by remember { mutableStateOf(value.toString()) }
    OutlinedTextField(
        text, { t -> text = t; com.example.calendar.PersianText.toLatinDigits(t).toIntOrNull()?.let(onChange) },
        label = { Text(label) }, singleLine = true, modifier = Modifier.widthIn(max = 260.dp).padding(vertical = 4.dp)
    )
}

private fun chooseFiles(): List<File> {
    val dialog = FileDialog(null as Frame?, "انتخاب فایل‌ها", FileDialog.LOAD)
    dialog.isMultipleMode = true
    dialog.isVisible = true
    return dialog.files?.toList().orEmpty()
}

private fun chooseFolder(): File? {
    val chooser = javax.swing.JFileChooser().apply { fileSelectionMode = javax.swing.JFileChooser.DIRECTORIES_ONLY; dialogTitle = "انتخاب پوشه خروجی" }
    return if (chooser.showOpenDialog(null) == javax.swing.JFileChooser.APPROVE_OPTION) chooser.selectedFile else null
}

private fun saveQr(text: String) {
    val dialog = FileDialog(null as Frame?, "ذخیره QR", FileDialog.SAVE)
    dialog.file = "qr.png"
    dialog.isVisible = true
    val name = dialog.file ?: return
    val f = File(dialog.directory, if (name.endsWith(".png", true)) name else "$name.png")
    runCatching { javax.imageio.ImageIO.write(QrCodes.image(text, 800), "png", f) }
}

private fun openFolder(dir: File) {
    runCatching { java.awt.Desktop.getDesktop().open(dir) }
}

/** Shows [file] selected in Explorer (or opens its folder elsewhere). */
private fun reveal(file: File) {
    if (WindowsBridge.isWindows) runCatching { ProcessBuilder("explorer.exe", "/select,", file.absolutePath).start() }
    else openFolder(if (file.isDirectory) file else file.absoluteFile.parentFile)
}
