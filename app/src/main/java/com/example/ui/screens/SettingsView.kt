package com.example.ui.screens

import androidx.compose.foundation.isSystemInDarkTheme
import com.example.ui.screens.settings.ThemeSettingsSection

import com.example.util.UserMessages
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.OutlinedButton
import com.example.util.SessionDiagnostics
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.fragment.app.FragmentActivity
import com.example.calendar.JalaliCalendar
import com.example.calendar.PersianText
import com.example.security.BiometricAuthManager
import com.example.ui.designsystem.SettingsPage
import com.example.ui.designsystem.SettingsTabs
import com.example.ui.SettingsViewModel
import com.example.ui.components.CreatorTagBadge
import com.example.ui.components.FirebaseAuthCard
import com.example.ui.components.FirebaseCloudSyncCard
import com.example.ui.screens.settings.AboutSection
import com.example.ui.screens.settings.AppearanceSettingsSection
import com.example.ui.screens.settings.BackupSettingsSection
import com.example.ui.screens.settings.ExportOptionsDialog
import com.example.ui.screens.settings.ImportChoiceDialog
import com.example.ui.screens.settings.ImportStrategyDialog
import com.example.ui.screens.settings.PasteImportDialog
import com.example.ui.screens.settings.SecuritySettingsSection
import com.example.ui.screens.settings.SoundSettingsSection
import com.example.ui.screens.settings.WidgetInfoSection
import kotlinx.coroutines.launch
import androidx.compose.ui.res.stringResource
import com.example.R

/** Backup flow steps; only one dialog is visible at a time. */
private enum class BackupDialog { NONE, EXPORT_OPTIONS, IMPORT_CHOICE, PASTE }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsView(
    viewModel: SettingsViewModel,
    onBack: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
    initialPage: SettingsPage = SettingsPage.APPEARANCE
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val coroutineScope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    fun toast(message: String) {
        coroutineScope.launch { snackbarHostState.showSnackbar(message) }
    }

    val themeMode by viewModel.themeMode.collectAsState()
    val themePreset by viewModel.themePreset.collectAsState()
    val isDark = themeMode.isDark(systemDark = isSystemInDarkTheme())
    val isTwoColumn by viewModel.isTwoColumnLayout.collectAsState()
    val persianDigits by viewModel.persianDigits.collectAsState()
    val isLockEnabled by viewModel.isBiometricLockEnabled.collectAsState()
    val autoLockTimeoutMinutes by viewModel.autoLockTimeoutMinutes.collectAsState()
    val isSecureScreenEnabled by viewModel.isSecureScreenEnabled.collectAsState()
    val isSoundEnabled by viewModel.isSoundEffectEnabled.collectAsState()
    val fontScale by viewModel.fontScale.collectAsState()
    val syncStatus by viewModel.syncStatus.collectAsState()

    val biometricManager = remember { BiometricAuthManager(context) }
    val biometricCapability = remember { biometricManager.checkCapability() }

    var page by rememberSaveable { mutableStateOf(initialPage) }
    var backupDialog by rememberSaveable { mutableStateOf(BackupDialog.NONE) }
    var exportedJson by remember { mutableStateOf("") }
    var pasteText by rememberSaveable { mutableStateOf("") }
    var pendingImport by remember { mutableStateOf<SettingsViewModel.PendingImport?>(null) }

    val diagnostics = SessionDiagnostics.current
    val reportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("text/plain")
    ) { uri ->
        if (uri != null) coroutineScope.launch {
            val report = diagnostics.report(com.example.BuildConfig.VERSION_CODE, android.os.Build.VERSION.SDK_INT)
            val saved = viewModel.writeTextFile(uri, report)
            toast(if (saved) "گزارش ذخیره شد." else "ذخیرهٔ گزارش ممکن نشد.")
        }
    }

    val exportFileLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) coroutineScope.launch {
            val ok = viewModel.writeTextFile(uri, exportedJson)
            if (!ok) diagnostics.record(SessionDiagnostics.Event.BACKUP_WRITE_FAILED)
            snackbarHostState.showSnackbar(if (ok) "فایل پشتیبان با موفقیت در دستگاه ذخیره شد." else "ذخیره فایل پشتیبان ممکن نشد.")
        }
    }

    val importFileLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) coroutineScope.launch {
            viewModel.readBackupFile(uri)
                .onSuccess { pendingImport = it }
                .onFailure {
                    diagnostics.record(SessionDiagnostics.Event.BACKUP_READ_FAILED)
                    snackbarHostState.showSnackbar(UserMessages.of(it, "خواندن فایل پشتیبان ممکن نشد."))
                }
        }
    }

    fun runImport(replaceExisting: Boolean) {
        val pending = pendingImport ?: return
        pendingImport = null
        coroutineScope.launch {
            viewModel.importTasksFromJson(pending.json, replaceExisting)
                .onSuccess { result ->
                    val what = buildString {
                        append("${result.tasks} وظیفه")
                        if (result.notes > 0) append(" و ${result.notes} یادداشت")
                    }
                    snackbarHostState.showSnackbar(
                        PersianText.toPersianDigits(
                            if (replaceExisting) "اطلاعات قبلی پاک و $what جایگزین شد."
                            else "$what با موفقیت وارد شد."
                        )
                    )
                }
                .onFailure { snackbarHostState.showSnackbar(UserMessages.of(it, "بازیابی اطلاعات ممکن نشد.")) }
        }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(text = stringResource(R.string.settings_view_01), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                        CreatorTagBadge()
                    }
                },
                // Same colour as the page, so no white band sits above the sections.
                colors = androidx.compose.material3.TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                    scrolledContainerColor = MaterialTheme.colorScheme.surfaceContainer
                ),
                navigationIcon = {
                    if (onBack != null) {
                        IconButton(onClick = onBack) {
                            Icon(imageVector = Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.email_auth_dialog_07))
                        }
                    }
                }
            )
        },
        modifier = modifier
    ) { innerPadding ->
        Column(Modifier.fillMaxSize().padding(innerPadding)) {
            SettingsTabs(page, { page = it }, Modifier.padding(horizontal = 16.dp, vertical = 4.dp))
            key(page) {
                Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp)) {
                    when (page) {
                        SettingsPage.APPEARANCE -> {
                            ThemeSettingsSection(
                                mode = themeMode,
                                preset = themePreset,
                                isDark = isDark,
                                onModeChange = viewModel::setThemeMode,
                                onPresetChange = viewModel::setThemePreset
                            )

                            AppearanceSettingsSection(
                                isTwoColumn = isTwoColumn,
                                fontScale = fontScale,
                                onTwoColumnChange = viewModel::setTwoColumnLayout,
                                onFontScaleChange = viewModel::setFontScale,
                                persianDigits = persianDigits,
                                onPersianDigitsChange = viewModel::setPersianDigits
                            )

                            SoundSettingsSection(isSoundEnabled = isSoundEnabled, onSoundChange = viewModel::setSoundEffectEnabled)
                        }
                        SettingsPage.ACCOUNTS -> {
                            Text(stringResource(R.string.settings_view_02), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Spacer(modifier = Modifier.height(8.dp))
                            FirebaseAuthCard()
                            Spacer(modifier = Modifier.height(12.dp))
                            com.example.google.GoogleTasksPanel()
                            Spacer(modifier = Modifier.height(20.dp))
                            FirebaseCloudSyncCard(
                                syncStatus = syncStatus,
                                onSyncNow = viewModel::syncNow,
                                onBackupToCloud = { viewModel.backupToCloud { _, message -> toast(message) } },
                                onRestoreFromCloud = { viewModel.restoreFromCloud { _, message -> toast(message) } },
                                onToggleAutoSync = viewModel::setAutoSyncEnabled
                            )
                            Spacer(modifier = Modifier.height(20.dp))
                        }
                        SettingsPage.DATA -> {
                            BackupSettingsSection(
                                onExport = {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    coroutineScope.launch {
                                        exportedJson = viewModel.exportTasksToJson()
                                        backupDialog = BackupDialog.EXPORT_OPTIONS
                                    }
                                },
                                onImport = {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    backupDialog = BackupDialog.IMPORT_CHOICE
                                }
                            )

                            SecuritySettingsSection(
                                capability = biometricCapability,
                                isLockEnabled = isLockEnabled,
                                autoLockTimeoutMinutes = autoLockTimeoutMinutes,
                                isSecureScreenEnabled = isSecureScreenEnabled,
                                onLockEnabledChange = { enabled ->
                                    viewModel.setBiometricLock(enabled)
                                    toast(if (enabled) "قفل برنامه فعال شد." else "قفل برنامه غیرفعال شد.")
                                },
                                onAutoLockTimeoutChange = viewModel::setAutoLockTimeoutMinutes,
                                onSecureScreenChange = viewModel::setSecureScreenEnabled,
                                onLockNow = {
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    viewModel.lockAppNow()
                                },
                                onTestAuthentication = {
                                    (context as? FragmentActivity)?.let { activity ->
                                        biometricManager.authenticate(
                                            activity = activity,
                                            title = "تست احراز هویت",
                                            subtitle = "برای اطمینان از عملکرد صحیح، احراز هویت کنید",
                                            onSuccess = { toast("احراز هویت با موفقیت انجام شد ✅") },
                                            onError = { error -> toast(error) }
                                        )
                                    }
                                }
                            )

                            WidgetInfoSection()
                            AboutSection()
                            com.example.ui.designsystem.ReleasePanel(com.example.BuildConfig.VERSION_NAME, windows = false)
                            Text(
                                "گزارش این نشست فقط نسخهٔ برنامه، نسخهٔ اندروید و کد رویدادها را دارد. متن یادداشت‌ها و اطلاعات حساب در آن نیست.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            OutlinedButton(onClick = { reportLauncher.launch("gmtask-diagnostics.txt") }) {
                                Text("ذخیرهٔ گزارش عیب‌یابی")
                            }
                            Spacer(modifier = Modifier.height(10.dp))
                        }
                    }
                }
            }
        }
    }

    when (backupDialog) {
        BackupDialog.EXPORT_OPTIONS -> ExportOptionsDialog(
            onSaveToFile = {
                backupDialog = BackupDialog.NONE
                val date = JalaliCalendar.now().formatNumeric(false).replace('/', '_')
                exportFileLauncher.launch("gmtask_backup_$date.json")
            },
            onShare = {
                backupDialog = BackupDialog.NONE
                val sendIntent = Intent(Intent.ACTION_SEND).apply {
                    putExtra(Intent.EXTRA_TEXT, exportedJson)
                    putExtra(Intent.EXTRA_TITLE, "پشتیبان وظایف GMTask")
                    type = "text/plain"
                }
                context.startActivity(Intent.createChooser(sendIntent, "ارسال نسخه پشتیبان"))
            },
            onCopy = {
                backupDialog = BackupDialog.NONE
                val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                clipboard.setPrimaryClip(ClipData.newPlainText("GMTask backup", exportedJson))
                toast("متن پشتیبان کپی شد.")
            },
            onDismiss = { backupDialog = BackupDialog.NONE }
        )
        BackupDialog.IMPORT_CHOICE -> ImportChoiceDialog(
            onPickFile = {
                backupDialog = BackupDialog.NONE
                importFileLauncher.launch(arrayOf("application/json", "text/*", "*/*"))
            },
            onPasteText = {
                pasteText = ""
                backupDialog = BackupDialog.PASTE
            },
            onDismiss = { backupDialog = BackupDialog.NONE }
        )
        BackupDialog.PASTE -> PasteImportDialog(
            text = pasteText,
            onTextChange = { pasteText = it },
            onConfirm = {
                coroutineScope.launch {
                    viewModel.previewBackup(pasteText)
                        .onSuccess {
                            pendingImport = it
                            backupDialog = BackupDialog.NONE
                        }
                        .onFailure { snackbarHostState.showSnackbar(UserMessages.of(it, "متن پشتیبان نامعتبر است.")) }
                }
            },
            onDismiss = { backupDialog = BackupDialog.NONE }
        )
        BackupDialog.NONE -> Unit
    }

    pendingImport?.let { pending ->
        ImportStrategyDialog(
            taskCount = pending.taskCount,
            noteCount = pending.noteCount,
            onMerge = { runImport(replaceExisting = false) },
            onReplace = { runImport(replaceExisting = true) },
            onDismiss = { pendingImport = null }
        )
    }
}
