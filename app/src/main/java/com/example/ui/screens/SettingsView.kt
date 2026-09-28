package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.calendar.JalaliCalendar
import com.example.data.TaskEntity
import com.example.security.BiometricAuthManager
import com.example.security.BiometricCapability
import com.example.ui.TaskViewModel
import com.example.ui.components.CreatorTagBadge
import com.example.ui.components.FirebaseAuthCard
import com.example.ui.components.FirebaseCloudSyncCard
import com.example.ui.util.pressScaleEffect
import com.example.util.TaskBackupManager
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsView(
    viewModel: TaskViewModel,
    onBack: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val haptic = androidx.compose.ui.platform.LocalHapticFeedback.current
    val coroutineScope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    val isDarkTheme by viewModel.isDarkTheme.collectAsState()
    val isTwoColumn by viewModel.isTwoColumnLayout.collectAsState()
    val isBiometricEnabled by viewModel.isBiometricLockEnabled.collectAsState()
    val autoLockTimeoutMinutes by viewModel.autoLockTimeoutMinutes.collectAsState()
    val isSecureScreenEnabled by viewModel.isSecureScreenEnabled.collectAsState()
    val isSoundEnabled by viewModel.isSoundEffectEnabled.collectAsState()
    val fontScale by viewModel.fontScale.collectAsState()
    val syncStatus by viewModel.syncStatus.collectAsState()

    val biometricManager = remember { BiometricAuthManager(context) }
    val biometricCap = remember { biometricManager.checkCapability() }

    // Backup & Restore states
    var exportedJson by remember { mutableStateOf("") }
    var showExportDialog by remember { mutableStateOf(false) }
    var showImportChoiceDialog by remember { mutableStateOf(false) }
    var showPasteImportDialog by remember { mutableStateOf(false) }
    var pasteText by remember { mutableStateOf("") }
    var pendingImportTasks by remember { mutableStateOf<List<TaskEntity>?>(null) }
    var pendingImportJsonString by remember { mutableStateOf("") }

    // Storage Access Framework Export Launcher
    val exportFileLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        uri?.let { destUri ->
            try {
                context.contentResolver.openOutputStream(destUri)?.use { out ->
                    out.write(exportedJson.toByteArray(Charsets.UTF_8))
                }
                coroutineScope.launch {
                    snackbarHostState.showSnackbar("فایل پشتیبان با موفقیت در دستگاه ذخیره شد.")
                }
            } catch (e: Exception) {
                coroutineScope.launch {
                    snackbarHostState.showSnackbar("خطا در ذخیره فایل: ${e.localizedMessage}")
                }
            }
        }
    }

    // Storage Access Framework Import Launcher
    val importFileLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        uri?.let { fileUri ->
            try {
                val content = context.contentResolver.openInputStream(fileUri)?.bufferedReader()?.use { it.readText() }
                if (!content.isNullOrBlank()) {
                    val parsed = TaskBackupManager.parseTasksFromJson(content)
                    if (parsed.isEmpty()) {
                        coroutineScope.launch { snackbarHostState.showSnackbar("هیچ وظیفه‌ای در فایل انتخاب‌شده یافت نشد.") }
                    } else {
                        pendingImportJsonString = content
                        pendingImportTasks = parsed
                    }
                } else {
                    coroutineScope.launch { snackbarHostState.showSnackbar("فایل انتخابی خالی است.") }
                }
            } catch (e: Exception) {
                coroutineScope.launch { snackbarHostState.showSnackbar("خطا در خواندن فایل: ساختار JSON نامعتبر است.") }
            }
        }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "تنظیمات GMTask",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                        CreatorTagBadge()
                    }
                },
                navigationIcon = {
                    if (onBack != null) {
                        IconButton(onClick = onBack) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = "بازگشت"
                            )
                        }
                    }
                }
            )
        },
        modifier = modifier
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp)
        ) {
            // Appearance Section
            Text("ظاهر و قالب", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Spacer(modifier = Modifier.height(8.dp))

            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 2.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("حالت شب (Dark Mode)", fontWeight = FontWeight.SemiBold)
                            Text(
                                text = "تغییر تم برنامه به حالت تیره برای راحتی چشم",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = isDarkTheme,
                            onCheckedChange = {
                                haptic.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.TextHandleMove)
                                viewModel.setDarkTheme(it)
                            }
                        )
                    }

                    HorizontalDivider(modifier = Modifier.padding(vertical = 12.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("چیدمان دو ستونه (Grid)", fontWeight = FontWeight.SemiBold)
                            Text(
                                text = "نمایش لیست وظایف در دو ستون فشرده‌تر",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = isTwoColumn,
                            onCheckedChange = {
                                haptic.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.TextHandleMove)
                                viewModel.setTwoColumnLayout(it)
                            }
                        )
                    }

                    HorizontalDivider(modifier = Modifier.padding(vertical = 12.dp))

                    // Font Scaling
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("اندازه قلم (Font Scale)", fontWeight = FontWeight.SemiBold)
                        Text("${(fontScale * 100).toInt()}٪", fontWeight = FontWeight.Bold)
                    }
                    Slider(
                        value = fontScale,
                        onValueChange = { viewModel.setFontScale(it) },
                        valueRange = 0.85f..1.25f,
                        steps = 3
                    )
                }
            }

            Spacer(modifier = Modifier.height(20.dp))

            // Sensory Feedback Section
            Text("صدا و بازخورد حسی", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Spacer(modifier = Modifier.height(8.dp))

            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 2.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("صدای ملایم تکمیل وظیفه", fontWeight = FontWeight.SemiBold)
                            Text(
                                text = "پخش صدای ظریف و دلنشین هنگام تیک زدن و اتمام هر کار",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = isSoundEnabled,
                            onCheckedChange = {
                                haptic.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.TextHandleMove)
                                viewModel.setSoundEffectEnabled(it)
                            }
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(20.dp))

            // Cloud Synchronization & Backup Section (Firebase Firestore)
            Text(
                "احراز هویت و همگام‌سازی ابری فایربیس",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.height(8.dp))

            FirebaseAuthCard()

            Spacer(modifier = Modifier.height(12.dp))

            FirebaseCloudSyncCard(
                syncStatus = syncStatus,
                onSyncNow = { viewModel.syncNow() },
                onBackupToCloud = {
                    viewModel.backupToCloud { success, msg ->
                        coroutineScope.launch { snackbarHostState.showSnackbar(msg) }
                    }
                },
                onRestoreFromCloud = {
                    viewModel.restoreFromCloud { success, msg ->
                        coroutineScope.launch { snackbarHostState.showSnackbar(msg) }
                    }
                },
                onSetSyncCode = { code ->
                    viewModel.setSyncCode(code)
                    coroutineScope.launch { snackbarHostState.showSnackbar("اتصال به کد همگام‌سازی انجام شد") }
                },
                onToggleAutoSync = { enabled -> viewModel.setAutoSyncEnabled(enabled) }
            )

            Spacer(modifier = Modifier.height(20.dp))

            // Backup and Restore Section (JSON)
            Text("پشتیبان‌گیری و بازیابی محلی (JSON)", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Spacer(modifier = Modifier.height(8.dp))

            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 2.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.CloudSync,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(22.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("مدیریت نسخه پشتیبان (JSON)", fontWeight = FontWeight.Bold)
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "می‌توانید از تمام وظایف خود خروجی JSON بگیرید تا در مکانی امن نگه دارید یا در صورت تعویض دستگاه، مجدداً آن‌ها را بازیابی کنید.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        lineHeight = 20.sp
                    )

                    Spacer(modifier = Modifier.height(16.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        // Export Button
                        FilledTonalButton(
                            onClick = {
                                haptic.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.TextHandleMove)
                                coroutineScope.launch {
                                    val json = viewModel.exportTasksToJson()
                                    exportedJson = json
                                    showExportDialog = true
                                }
                            },
                            modifier = Modifier
                                .weight(1f)
                                .pressScaleEffect(0.95f)
                        ) {
                            Icon(Icons.Default.FileDownload, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("خروجی JSON", fontSize = 13.sp)
                        }

                        // Import Button
                        Button(
                            onClick = {
                                haptic.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.TextHandleMove)
                                showImportChoiceDialog = true
                            },
                            modifier = Modifier
                                .weight(1f)
                                .pressScaleEffect(0.95f)
                        ) {
                            Icon(Icons.Default.FileUpload, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("بازیابی اطلاعات", fontSize = 13.sp)
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(20.dp))

            // Security Section
            Text("امنیت و حریم خصوصی", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Spacer(modifier = Modifier.height(8.dp))

            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 2.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    // Main Biometric Toggle
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f),
                                modifier = Modifier.size(42.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Default.Fingerprint,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(24.dp)
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column {
                                Text("قفل برنامه با اثر انگشت یا رمز دستگاه", fontWeight = FontWeight.SemiBold)
                                Text(
                                    text = when (biometricCap) {
                                        BiometricCapability.NOT_SUPPORTED -> "سخت‌افزار بیومتریک در دستگاه شما شناسایی نشد"
                                        BiometricCapability.NONE_ENROLLED -> "اثر انگشت تعریف نشده؛ قفل با رمز/الگوی دستگاه فعال است"
                                        BiometricCapability.AVAILABLE -> "احراز هویت بیومتریک و رمز هنگام اجرای برنامه"
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Switch(
                            checked = isBiometricEnabled,
                            onCheckedChange = { enabled ->
                                haptic.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.TextHandleMove)
                                viewModel.setBiometricLock(enabled)
                                coroutineScope.launch {
                                    snackbarHostState.showSnackbar(
                                        if (enabled) "قفل بیومتریک و رمز برنامه فعال شد."
                                        else "قفل برنامه غیرفعال شد."
                                    )
                                }
                            },
                            enabled = biometricCap != BiometricCapability.NOT_SUPPORTED
                        )
                    }

                    if (isBiometricEnabled) {
                        HorizontalDivider(modifier = Modifier.padding(vertical = 12.dp))

                        // Auto-lock Timeout Setting
                        Text(
                            text = "زمان قفل خودکار پس از خروج از برنامه:",
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Spacer(modifier = Modifier.height(8.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            val options = listOf(0 to "فوراً", 1 to "۱ دقیقه", 5 to "۵ دقیقه", 15 to "۱۵ دقیقه")
                            options.forEach { (mins, label) ->
                                val isSelected = autoLockTimeoutMinutes == mins
                                FilterChip(
                                    selected = isSelected,
                                    onClick = {
                                        haptic.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.TextHandleMove)
                                        viewModel.setAutoLockTimeoutMinutes(mins)
                                    },
                                    label = { Text(label, fontSize = 11.sp, fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal) },
                                    modifier = Modifier
                                        .weight(1f)
                                        .pressScaleEffect(0.95f)
                                )
                            }
                        }

                        HorizontalDivider(modifier = Modifier.padding(vertical = 12.dp))

                        // Screen Privacy (FLAG_SECURE)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("حفظ حریم خصوصی در پیش‌نمایش برنامه‌ها", fontWeight = FontWeight.Medium, fontSize = 13.sp)
                                Text(
                                    text = "جلوگیری از اسکرین‌شات و مخفی‌سازی اطلاعات وظایف در فهرست برنامه‌های اخیر (FLAG_SECURE)",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    fontSize = 11.sp
                                )
                            }
                            Switch(
                                checked = isSecureScreenEnabled,
                                onCheckedChange = {
                                    haptic.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.TextHandleMove)
                                    viewModel.setSecureScreenEnabled(it)
                                }
                            )
                        }

                        HorizontalDivider(modifier = Modifier.padding(vertical = 12.dp))

                        // Quick Actions: Lock App Now & Sensor Test
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            FilledTonalButton(
                                onClick = {
                                    haptic.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.LongPress)
                                    viewModel.lockAppNow()
                                    coroutineScope.launch {
                                        snackbarHostState.showSnackbar("برنامه قفل شد.")
                                    }
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .pressScaleEffect(0.95f),
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp)
                            ) {
                                Icon(Icons.Default.Lock, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("قفل فوری برنامه", fontSize = 12.sp)
                            }

                            OutlinedButton(
                                onClick = {
                                    (context as? androidx.fragment.app.FragmentActivity)?.let { act ->
                                        biometricManager.authenticate(
                                            activity = act,
                                            title = "تست احراز هویت بیومتریک",
                                            subtitle = "برای اطمینان از عملکرد صحیح حسگر، احراز هویت کنید",
                                            onSuccess = {
                                                coroutineScope.launch {
                                                    snackbarHostState.showSnackbar("احراز هویت بیومتریک با موفقیت انجام شد ✅")
                                                }
                                            },
                                            onError = { err ->
                                                coroutineScope.launch {
                                                    snackbarHostState.showSnackbar(err)
                                                }
                                            }
                                        )
                                    }
                                },
                                modifier = Modifier.weight(1f),
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp)
                            ) {
                                Icon(Icons.Default.Security, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("تست سنسور", fontSize = 12.sp)
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(20.dp))

            // Home Screen Widget Info Card
            Text("ویجت هوم‌اسکرین", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Spacer(modifier = Modifier.height(8.dp))

            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 2.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Widgets, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("ویجت تسک‌های مهم امروز", fontWeight = FontWeight.Bold)
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "برای دسترسی سریع، انگشت خود را روی صفحه اصلی گوشی نگه داشته و ویجت «GMTask: وظایف مهم امروز» را اضافه کنید. از طریق ویجت می‌توانید تسک‌ها را مستقیماً انجام دهید.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        lineHeight = 20.sp
                    )
                }
            }

            Spacer(modifier = Modifier.height(20.dp))

            // About GMTask
            Text("درباره برنامه", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Spacer(modifier = Modifier.height(8.dp))

            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 2.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(38.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(
                                        text = "GM",
                                        fontWeight = FontWeight.Black,
                                        fontSize = 15.sp,
                                        color = MaterialTheme.colorScheme.onPrimary
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.width(10.dp))
                            Column {
                                Text("GMTask", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
                                Text("Mehran.sabzali96@gmail.com", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                            }
                        }

                        CreatorTagBadge()
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = "برنامه مدیریت هوشمند وظایف، برنامه‌ریزی روزانه با هوش مصنوعی، تقویم جلالی، ماتریس آیزنهاور و دستیار اجرایی پیشرفته.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        lineHeight = 20.sp
                    )
                }
            }

            Spacer(modifier = Modifier.height(30.dp))
        }
    }

    // Export Options Dialog
    if (showExportDialog) {
        AlertDialog(
            onDismissRequest = { showExportDialog = false },
            icon = { Icon(Icons.Default.FileDownload, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
            title = { Text("خروجی نسخه پشتیبان (JSON)") },
            text = {
                Column {
                    Text(
                        text = "نسخه پشتیبان از تمام وظایف آماده شد. روش ذخیره یا ارسال را انتخاب کنید:",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Spacer(modifier = Modifier.height(14.dp))

                    // Option 1: Save to file
                    OutlinedButton(
                        onClick = {
                            showExportDialog = false
                            val dateStr = JalaliCalendar.now().formatNumeric(false).replace('/', '_')
                            exportFileLauncher.launch("tasks_backup_$dateStr.json")
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Default.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("ذخیره در حافظه دستگاه (فایل JSON)")
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    // Option 2: Share via apps
                    OutlinedButton(
                        onClick = {
                            showExportDialog = false
                            val sendIntent = Intent().apply {
                                action = Intent.ACTION_SEND
                                putExtra(Intent.EXTRA_TEXT, exportedJson)
                                putExtra(Intent.EXTRA_TITLE, "پشتیبان وظایف")
                                type = "text/plain"
                            }
                            context.startActivity(Intent.createChooser(sendIntent, "ارسال نسخه پشتیبان"))
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("اشتراک‌گذاری (تلگرام، درایو، ایمیل...)")
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    // Option 3: Copy to clipboard
                    OutlinedButton(
                        onClick = {
                            showExportDialog = false
                            val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                            clipboard.setPrimaryClip(ClipData.newPlainText("Tasks Backup JSON", exportedJson))
                            coroutineScope.launch {
                                snackbarHostState.showSnackbar("متن فایل JSON در حافظه موقت (Clipboard) کپی شد.")
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("کپی متن JSON در حافظه موقت")
                    }
                }
            },
            confirmButton = {},
            dismissButton = {
                TextButton(onClick = { showExportDialog = false }) {
                    Text("بستن")
                }
            }
        )
    }

    // Import Choice Dialog
    if (showImportChoiceDialog) {
        AlertDialog(
            onDismissRequest = { showImportChoiceDialog = false },
            icon = { Icon(Icons.Default.FileUpload, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
            title = { Text("بازیابی اطلاعات از فایل پشتیبان") },
            text = {
                Column {
                    Text(
                        text = "نحوه بازیابی اطلاعات را انتخاب کنید:",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Spacer(modifier = Modifier.height(14.dp))

                    // Choice 1: Select JSON file from disk
                    Button(
                        onClick = {
                            showImportChoiceDialog = false
                            importFileLauncher.launch(arrayOf("application/json", "text/*", "*/*"))
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Default.FolderOpen, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("انتخاب فایل JSON از حافظه")
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    // Choice 2: Paste JSON from clipboard
                    OutlinedButton(
                        onClick = {
                            showImportChoiceDialog = false
                            pasteText = ""
                            showPasteImportDialog = true
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Default.ContentPaste, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("الصاق مستقیم متن JSON")
                    }
                }
            },
            confirmButton = {},
            dismissButton = {
                TextButton(onClick = { showImportChoiceDialog = false }) {
                    Text("انصراف")
                }
            }
        )
    }

    // Direct Paste Import Dialog
    if (showPasteImportDialog) {
        AlertDialog(
            onDismissRequest = { showPasteImportDialog = false },
            title = { Text("الصاق متن JSON") },
            text = {
                Column {
                    Text(
                        text = "متن پشتیبان JSON را در کادر زیر قرار دهید:",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedTextField(
                        value = pasteText,
                        onValueChange = { pasteText = it },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(160.dp),
                        placeholder = { Text("{\"version\": 1, \"tasks\": [...]}") }
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        try {
                            val parsed = TaskBackupManager.parseTasksFromJson(pasteText)
                            if (parsed.isEmpty()) {
                                coroutineScope.launch { snackbarHostState.showSnackbar("هیچ وظیفه‌ای در متن واردشده یافت نشد.") }
                            } else {
                                pendingImportJsonString = pasteText
                                pendingImportTasks = parsed
                                showPasteImportDialog = false
                            }
                        } catch (e: Exception) {
                            coroutineScope.launch { snackbarHostState.showSnackbar("فرمت JSON وارد شده نامعتبر است.") }
                        }
                    },
                    enabled = pasteText.isNotBlank()
                ) {
                    Text("بررسی و تایید")
                }
            },
            dismissButton = {
                TextButton(onClick = { showPasteImportDialog = false }) {
                    Text("انصراف")
                }
            }
        )
    }

    // Confirm Import Strategy Dialog
    pendingImportTasks?.let { tasks ->
        AlertDialog(
            onDismissRequest = { pendingImportTasks = null },
            icon = { Icon(Icons.Default.CheckCircle, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
            title = { Text("تایید بازیابی اطلاعات") },
            text = {
                Column {
                    Text(
                        text = "تعداد ${tasks.size} وظیفه در فایل پشتیبان شناسایی شد.",
                        fontWeight = FontWeight.Bold,
                        style = MaterialTheme.typography.bodyLarge
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "مایلید اطلاعات چگونه وارد دیتابیس برنامه شوند؟",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Spacer(modifier = Modifier.height(14.dp))

                    // Option 1: Append / Merge
                    Button(
                        onClick = {
                            coroutineScope.launch {
                                val res = viewModel.importTasksFromJson(pendingImportJsonString, replaceExisting = false)
                                res.onSuccess { count ->
                                    snackbarHostState.showSnackbar("$count وظیفه با موفقیت به لیست وظایف افزوده شد.")
                                }.onFailure { err ->
                                    snackbarHostState.showSnackbar("خطا در بازیابی: ${err.localizedMessage}")
                                }
                                pendingImportTasks = null
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("ادغام و افزودن به وظایف فعلی")
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    // Option 2: Full Replace
                    OutlinedButton(
                        onClick = {
                            coroutineScope.launch {
                                val res = viewModel.importTasksFromJson(pendingImportJsonString, replaceExisting = true)
                                res.onSuccess { count ->
                                    snackbarHostState.showSnackbar("لیست قبلی پاک و $count وظیفه با موفقیت جایگزین شد.")
                                }.onFailure { err ->
                                    snackbarHostState.showSnackbar("خطا در بازیابی: ${err.localizedMessage}")
                                }
                                pendingImportTasks = null
                            }
                        },
                        colors = ButtonDefaults.outlinedButtonColors(
                            contentColor = MaterialTheme.colorScheme.error
                        ),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Default.DeleteSweep, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("جایگزینی کامل (حذف وظایف فعلی)")
                    }
                }
            },
            confirmButton = {},
            dismissButton = {
                TextButton(onClick = { pendingImportTasks = null }) {
                    Text("انصراف")
                }
            }
        )
    }
}
