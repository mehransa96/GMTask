package com.example.desktop.ui

import androidx.compose.ui.draw.clip
import com.example.ui.theme.glassStyleFor
import com.example.ui.theme.glassBackdrop
import com.example.ui.theme.asGlass
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.FileOpen
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import com.example.util.TaskBackupManager
import com.example.util.BoundedRead
import com.example.calendar.JalaliCalendar
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.example.desktop.AppState
import com.example.desktop.defaultDataDir
import com.example.desktop.sync.FirebaseConfig
import com.example.desktop.sync.SyncPhase
import com.example.ui.designsystem.AccountPanel
import com.example.ui.designsystem.SettingsPage
import com.example.ui.designsystem.SettingsTabs
import com.example.ui.theme.ThemeMode
import com.example.ui.theme.ThemePalettes
import com.example.ui.theme.ThemePreset
import com.example.ui.theme.toColorScheme
import java.awt.FileDialog
import java.awt.Frame
import java.io.File

val PRESET_NAMES = mapOf(
    ThemePreset.SAPPHIRE to "یاقوت کبود", ThemePreset.TURQUOISE to "فیروزه‌ای", ThemePreset.EMERALD to "زمرد",
    ThemePreset.AMETHYST to "ارغوانی", ThemePreset.SUNSET to "غروب", ThemePreset.ROSE to "گل سرخ",
    ThemePreset.AMOLED_OCEAN to "اقیانوس مشکی", ThemePreset.AMOLED_SAGE to "یشم مشکی",
    ThemePreset.AMOLED_LAVENDER to "یاس مشکی",
    ThemePreset.DESERT to "کویر", ThemePreset.GRAPHITE to "گرافیت",
    ThemePreset.GLASS_SKY to "آسمان", ThemePreset.GLASS_AURORA to "شفق", ThemePreset.GLASS_LAGOON to "تالاب",
    ThemePreset.GLASS_CORAL to "مرجان", ThemePreset.GLASS_MIST to "مه"
)

@Composable
fun SettingsScreen(state: AppState) {
    Column(Modifier.fillMaxSize()) {
        ScreenHeader("تنظیمات", "ظاهر، حساب‌ها و داده‌های برنامه")
        SettingsTabs(
            state.settingsPage,
            { state.settingsPage = it },
            Modifier.padding(horizontal = 28.dp).widthIn(max = 440.dp)
        )
        key(state.settingsPage) {
            Column(
                Modifier.fillMaxSize().verticalScroll(rememberScrollState())
                    .padding(horizontal = 28.dp, vertical = 16.dp).widthIn(max = 980.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                when (state.settingsPage) {
                    SettingsPage.APPEARANCE -> AppearanceCard(state)
                    SettingsPage.ACCOUNTS -> {
                        val google by state.googleTasks.state.collectAsState()
                        AccountPanel(
                            google.email, google.status, google.busy,
                            connect = { state.googleTasks.connect() },
                            sync = { state.googleTasks.syncNow() },
                            disconnect = { state.googleTasks.disconnect() },
                            canConnect = state.googleTasks.configured, desktop = true
                        )
                        SyncCard(state)
                    }
                    SettingsPage.DATA -> {
                        DataCard(state)
                        ShortcutCard()
                    }
                }
            }
        }
    }
}

@Composable
private fun ShortcutCard() {
    SectionCard("میان‌برهای صفحه‌کلید") {
        listOf(
            "Ctrl+N" to "وظیفه جدید",
            "Ctrl+F" to "جستجو",
            "F5 یا Ctrl+R" to "همگام‌سازی",
            "Ctrl+1 … Ctrl+6" to "رفتن به بخش‌ها",
            "Ctrl+S / Ctrl+Enter" to "ذخیره در ویرایشگر",
            "Esc" to "بستن ویرایشگر",
            "Ctrl+Alt+L / Q / J / V / F / Space" to "میان‌برهای سراسری «دستیار»، قابل تغییر در همان بخش"
        ).forEach { (keys, action) ->
            Row(Modifier.padding(vertical = 3.dp)) {
                Text(keys, style = MaterialTheme.typography.labelLarge, modifier = Modifier.width(240.dp))
                Text(action, style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
}

@Composable
private fun AppearanceCard(state: AppState) {
    val dark = state.themeMode.isDark(androidx.compose.foundation.isSystemInDarkTheme())
    BoxWithConstraints {
        val columns = if (maxWidth < 580.dp) 2 else 4
        SectionCard("پوسته و رنگ‌بندی") {
            FieldLabel("حالت نمایش")
            val modes = listOf(ThemeMode.SYSTEM to "سیستم", ThemeMode.LIGHT to "روشن", ThemeMode.DARK to "تیره")
            SingleChoiceSegmentedButtonRow(Modifier.widthIn(max = 420.dp).fillMaxWidth()) {
                modes.forEachIndexed { i, (m, label) ->
                    SegmentedButton(selected = state.themeMode == m, onClick = { state.chooseMode(m) }, shape = SegmentedButtonDefaults.itemShape(i, modes.size)) { Text(label) }
                }
            }
            Spacer(Modifier.height(16.dp))
            FieldLabel("ارقام")
            val digitModes = listOf(false to "انگلیسی (123)", true to "فارسی (۱۲۳)")
            SingleChoiceSegmentedButtonRow(Modifier.widthIn(max = 420.dp).fillMaxWidth()) {
                digitModes.forEachIndexed { i, (on, label) ->
                    SegmentedButton(selected = state.persianDigits == on, onClick = { state.choosePersianDigits(on) }, shape = SegmentedButtonDefaults.itemShape(i, digitModes.size)) { Text(label) }
                }
            }
            Spacer(Modifier.height(16.dp))
            FieldLabel("شیشه مایع")
            Text(
                "سطح‌های نیمه‌شفاف با لبه‌های نورانی روی پس‌زمینه‌ای رنگی",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(bottom = 8.dp)
            )
            ThemePalettes.glass.chunked(columns).forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.padding(bottom = 12.dp)) {
                    row.forEach { p -> PresetTile(p, selected = state.themePreset == p, dark = dark, onClick = { state.choosePreset(p) }, modifier = Modifier.weight(1f)) }
                    repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
                }
            }
            Spacer(Modifier.height(4.dp))
            FieldLabel("رنگ‌بندی آماده")
            ThemePalettes.classic.chunked(columns).forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.padding(bottom = 12.dp)) {
                    row.forEach { p -> PresetTile(p, selected = state.themePreset == p, dark = dark, onClick = { state.choosePreset(p) }, modifier = Modifier.weight(1f)) }
                }
            }
        }
    }
}

@Composable
private fun PresetTile(preset: ThemePreset, selected: Boolean, dark: Boolean, onClick: () -> Unit, modifier: Modifier) {
    val palette = ThemePalettes.of(preset)
    val spec = ThemePalettes.glassSpecOf(preset)
    val s = remember(preset, dark) {
        when {
            spec != null -> (if (dark) palette.dark else palette.light).asGlass(spec, dark).toColorScheme(dark)
            dark -> palette.dark.pureBlack().toColorScheme(dark)
            else -> palette.light.toColorScheme(dark)
        }
    }
    val glass = remember(preset, dark) { glassStyleFor(preset, dark) }
    Column(
        modifier = modifier
            .border(if (selected) 2.dp else 1.dp, if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(10.dp)
    ) {
        Box {
            Column(Modifier.fillMaxWidth().height(84.dp).clip(RoundedCornerShape(10.dp)).glassBackdrop(glass).background(s.background, RoundedCornerShape(10.dp)).padding(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Box(Modifier.fillMaxWidth().height(10.dp).background(s.surfaceContainerHigh, RoundedCornerShape(5.dp)))
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().background(s.surfaceContainerLow, RoundedCornerShape(6.dp)).then(glass.rim?.let { Modifier.border(it, RoundedCornerShape(6.dp)) } ?: Modifier).padding(6.dp)) {
                    Box(Modifier.size(10.dp).background(s.primary, CircleShape))
                    Spacer(Modifier.width(6.dp))
                    Box(Modifier.weight(1f).height(5.dp).background(s.onSurfaceVariant.copy(alpha = 0.5f), RoundedCornerShape(3.dp)))
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.width(34.dp).height(14.dp).background(s.primary, RoundedCornerShape(7.dp)))
                    Spacer(Modifier.weight(1f))
                    Box(Modifier.size(11.dp).background(s.secondary, CircleShape))
                    Spacer(Modifier.width(4.dp))
                    Box(Modifier.size(11.dp).background(s.tertiary, CircleShape))
                }
            }
            if (selected) {
                Box(Modifier.padding(6.dp).size(22.dp).background(MaterialTheme.colorScheme.primary, CircleShape), contentAlignment = Alignment.Center) {
                    Icon(Icons.Outlined.Check, contentDescription = null, tint = MaterialTheme.colorScheme.onPrimary, modifier = Modifier.size(14.dp))
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        Text(PRESET_NAMES[preset].orEmpty(), style = MaterialTheme.typography.labelLarge, fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium, color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface)
    }
}

@Composable
private fun SyncCard(state: AppState) {
    val status by state.sync.status.collectAsState()
    var apiKey by remember { mutableStateOf(state.sync.config()?.apiKey.orEmpty()) }
    var projectId by remember { mutableStateOf(state.sync.config()?.projectId.orEmpty()) }
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var wipeOnSignOut by remember { mutableStateOf(false) }
    var info by remember { mutableStateOf<String?>(null) }
    // Pending sign-out confirmation: the number of changes not yet uploaded.
    var signOutUnsynced by remember { mutableStateOf<Int?>(null) }

    SectionCard("همگام‌سازی با گوشی (Firebase)") {
        Text(
            "نسخه ویندوز و اندروید از طریق حساب ابری شما در Firebase همگام می‌شوند. با یک ایمیل در هر دو وارد شوید و هر وقت خواستید «همگام‌سازی» را بزنید.\nبرای انتقال یادداشت به Google Keep، متن آن را کپی و در Keep جای‌گذاری کنید. تغییرات بعدی خودکار منتقل نمی‌شوند.",
            style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(16.dp))
        FieldLabel(com.example.calendar.PersianText.toPersianDigits("1. اتصال به پروژه Firebase"))
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
            OutlinedButton(onClick = {
                pickFile()?.let { file ->
                    runCatching { FirebaseConfig.fromGoogleServicesJson(file.readText()) }
                        .onSuccess { cfg -> apiKey = cfg.apiKey; projectId = cfg.projectId; state.sync.saveConfig(cfg.apiKey, cfg.projectId); info = "تنظیمات از فایل خوانده شد." }
                        .onFailure { info = "این فایل google-services.json معتبر نیست." }
                }
            }) {
                Icon(Icons.Outlined.FileOpen, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("خواندن از google-services.json")
            }
            Text("یا دستی وارد کنید:", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(apiKey, { apiKey = it }, label = { Text("Web API Key") }, singleLine = true, modifier = Modifier.weight(1f))
            OutlinedTextField(projectId, { projectId = it }, label = { Text("Project ID") }, singleLine = true, modifier = Modifier.weight(1f))
            Button(onClick = { state.sync.saveConfig(apiKey, projectId); info = "ذخیره شد." }, enabled = apiKey.isNotBlank() && projectId.isNotBlank()) { Text("ذخیره") }
        }
        Spacer(Modifier.height(20.dp))
        FieldLabel(com.example.calendar.PersianText.toPersianDigits("2. حساب کاربری"))
        if (status.accountEmail != null) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("وارد شده با " + status.accountEmail, style = MaterialTheme.typography.bodyLarge)
                    Text(syncStatusLine(status), style = MaterialTheme.typography.bodySmall, color = if (status.phase == SyncPhase.ERROR) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Button(onClick = { state.syncNow() }, enabled = status.phase != SyncPhase.SYNCING) { Text("همگام‌سازی اکنون") }
            }
            Spacer(Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Checkbox(checked = wipeOnSignOut, onCheckedChange = { wipeOnSignOut = it })
                Text("هنگام خروج، داده‌های این کامپیوتر هم پاک شود", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                TextButton(onClick = { state.io { signOutUnsynced = state.sync.unsyncedChangeCount() } }) { Text("خروج از حساب", color = MaterialTheme.colorScheme.error) }
            }
        } else {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(email, { email = it }, label = { Text("ایمیل") }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email), modifier = Modifier.weight(1f))
                OutlinedTextField(password, { password = it }, label = { Text("رمز عبور") }, singleLine = true, visualTransformation = PasswordVisualTransformation(), modifier = Modifier.weight(1f))
            }
            val otherOwner = remember(email) { if (email.contains('@')) state.sync.otherAccountDataOwner(email) else null }
            otherOwner?.let { owner ->
                Spacer(Modifier.height(6.dp))
                Text(
                    "داده‌های فعلی این کامپیوتر متعلق به حساب $owner است. با ورود به حساب دیگر، آن‌ها از این کامپیوتر برداشته می‌شوند (نسخه ابری آن حساب باقی می‌ماند) و اطلاعات حساب جدید دریافت می‌شود.",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error
                )
            }
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                // The password is dropped from memory as soon as the attempt succeeds.
                Button(enabled = status.configured && email.isNotBlank() && password.isNotBlank(), onClick = {
                    state.io { state.sync.signIn(email, password, createAccount = false).onSuccess { password = ""; state.sync.syncNow() } }
                }) { Text("ورود و همگام‌سازی") }
                OutlinedButton(enabled = status.configured && email.isNotBlank() && password.length >= 6, onClick = {
                    state.io { state.sync.signIn(email, password, createAccount = true).onSuccess { password = ""; state.sync.syncNow() } }
                }) { Text("ساخت حساب جدید") }
                TextButton(enabled = status.configured && email.isNotBlank(), onClick = {
                    state.io { info = if (state.sync.sendPasswordReset(email).isSuccess) "لینک بازیابی رمز به ایمیل شما ارسال شد." else "ارسال ایمیل بازیابی ممکن نشد." }
                }) { Text("فراموشی رمز") }
            }
            if (status.phase == SyncPhase.ERROR && status.message.isNotBlank()) {
                Spacer(Modifier.height(6.dp))
                Text(status.message, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
            }
        }
        info?.let {
            Spacer(Modifier.height(8.dp))
            Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
        }
    }

    signOutUnsynced?.let { unsynced ->
        AlertDialog(
            onDismissRequest = { signOutUnsynced = null },
            title = { Text("خروج از حساب") },
            text = {
                Column {
                    if (unsynced > 0) {
                        Text(
                            fa("$unsynced تغییر هنوز به فضای ابری ارسال نشده است. پیش از خروج «همگام‌سازی» را بزنید؛ وگرنه این تغییرات فقط روی همین کامپیوتر می‌مانند") +
                                if (wipeOnSignOut) " و با پاک‌شدن داده‌ها از بین می‌روند." else ".",
                            color = MaterialTheme.colorScheme.error
                        )
                        Spacer(Modifier.height(8.dp))
                    }
                    Text(if (wipeOnSignOut) "وظایف و یادداشت‌های این کامپیوتر پاک می‌شوند؛ نسخه ابری حساب دست نمی‌خورد." else "داده‌های این کامپیوتر باقی می‌مانند.")
                }
            },
            confirmButton = {
                TextButton(onClick = { signOutUnsynced = null; state.io { state.sync.signOut(wipeOnSignOut) } }) {
                    Text("خروج", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                if (unsynced > 0) TextButton(onClick = { signOutUnsynced = null; state.syncNow() }) { Text("اول همگام‌سازی کن") }
                else TextButton(onClick = { signOutUnsynced = null }) { Text("انصراف") }
            }
        )
    }
}

private fun pickFile(): File? = chooseFile("انتخاب google-services.json", FileDialog.LOAD, "*.json")

@Composable
private fun DataCard(state: AppState) {
    var info by remember { mutableStateOf<String?>(null) }
    var pendingReplace by remember { mutableStateOf<File?>(null) }

    fun import(file: File, replace: Boolean) = state.io {
        info = runCatching {
            val bytes = file.inputStream().use { BoundedRead.readAtMost(it, TaskBackupManager.MAX_BACKUP_BYTES) }
                ?: throw IllegalArgumentException("فایل پشتیبان بیش از حد بزرگ است.")
            state.repository.importBackup(bytes.decodeToString(), replace)
        }.fold(
            onSuccess = { r -> fa("${r.tasks} وظیفه و ${r.notes} یادداشت بازیابی شد" + if (replace) "؛ اطلاعات قبلی جایگزین شد." else ".") },
            onFailure = { e -> (e as? IllegalArgumentException)?.message ?: "بازیابی ممکن نشد؛ فایل پشتیبان معتبر نیست." }
        )
    }

    SectionCard("داده‌ها و پشتیبان‌گیری") {
        Text("محل ذخیره: " + defaultDataDir().absolutePath, style = MaterialTheme.typography.bodyMedium)
        Text(
            "فایل پشتیبان همان قالب نسخه اندروید است؛ می‌توانید آن را بین گوشی و کامپیوتر جابه‌جا کنید.",
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = {
                chooseFile("ذخیره فایل پشتیبان", FileDialog.SAVE, "GMTask-backup-${JalaliCalendar.now().formatNumeric(false).replace('/', '-')}.json")?.let { target ->
                    val file = if (target.name.endsWith(".json", ignoreCase = true)) target else File(target.parentFile, target.name + ".json")
                    state.io {
                        info = runCatching { file.writeText(state.repository.exportBackup()) }
                            .fold({ "پشتیبان ذخیره شد: ${file.name}" }, { "ذخیره فایل پشتیبان ممکن نشد." })
                    }
                }
            }) { Text("گرفتن پشتیبان") }
            OutlinedButton(onClick = { chooseFile("انتخاب فایل پشتیبان", FileDialog.LOAD, "*.json")?.let { import(it, replace = false) } }) {
                Text("بازیابی (ادغام با داده‌های فعلی)")
            }
            TextButton(onClick = { pendingReplace = chooseFile("انتخاب فایل پشتیبان", FileDialog.LOAD, "*.json") }) {
                Text("بازیابی و جایگزینی", color = MaterialTheme.colorScheme.error)
            }
        }
        info?.let {
            Spacer(Modifier.height(8.dp))
            Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
        }
    }

    pendingReplace?.let { file ->
        AlertDialog(
            onDismissRequest = { pendingReplace = null },
            title = { Text("جایگزینی همه داده‌ها؟") },
            text = { Text("همه وظایف و یادداشت‌های فعلی این کامپیوتر حذف و با محتوای «${file.name}» جایگزین می‌شوند. اگر وارد حساب هستید، این حذف در همگام‌سازی بعدی به گوشی هم می‌رسد.") },
            confirmButton = { TextButton(onClick = { pendingReplace = null; import(file, replace = true) }) { Text("جایگزین کن", color = MaterialTheme.colorScheme.error) } },
            dismissButton = { TextButton(onClick = { pendingReplace = null }) { Text("انصراف") } }
        )
    }
}

private fun chooseFile(title: String, mode: Int, name: String): File? {
    val dialog = FileDialog(null as Frame?, title, mode)
    dialog.file = name
    dialog.isVisible = true
    return dialog.files.firstOrNull()
}
