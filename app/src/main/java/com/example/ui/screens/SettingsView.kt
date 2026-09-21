package com.example.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.security.BiometricAuthManager
import com.example.security.BiometricCapability
import com.example.ui.TaskViewModel

@Composable
fun SettingsView(
    viewModel: TaskViewModel,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val isDarkTheme by viewModel.isDarkTheme.collectAsState()
    val isTwoColumn by viewModel.isTwoColumnLayout.collectAsState()
    val isBiometricEnabled by viewModel.isBiometricLockEnabled.collectAsState()
    val fontScale by viewModel.fontScale.collectAsState()

    val biometricManager = remember { BiometricAuthManager(context) }
    val biometricCap = remember { biometricManager.checkCapability() }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(16.dp)
            .verticalScroll(rememberScrollState())
    ) {
        Text(
            text = "تنظیمات برنامه",
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.primary
        )

        Spacer(modifier = Modifier.height(16.dp))

        // Appearance Section
        Text("ظاهر و نمایش", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        Spacer(modifier = Modifier.height(8.dp))

        Surface(
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 2.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                // Dark mode
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column {
                        Text("حالت تاریک (Dark Mode)", fontWeight = FontWeight.SemiBold)
                        Text("طراحی مناسب برای شب و محیط‌های کم‌نور", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Switch(checked = isDarkTheme, onCheckedChange = { viewModel.setDarkTheme(it) })
                }

                Divider(modifier = Modifier.padding(vertical = 12.dp))

                // Two Column Grid
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column {
                        Text("نمایش دو ستونه وظایف", fontWeight = FontWeight.SemiBold)
                        Text("مناسب برای نمایش مشبک و تبلت‌ها", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Switch(checked = isTwoColumn, onCheckedChange = { viewModel.setTwoColumnLayout(it) })
                }

                Divider(modifier = Modifier.padding(vertical = 12.dp))

                // Font Scale
                Column {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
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
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("قفل بیومتریک / اثر انگشت", fontWeight = FontWeight.SemiBold)
                        Text(
                            text = if (biometricCap == BiometricCapability.NOT_SUPPORTED) "دستگاه شما پشتیبانی نمی‌کند"
                            else "ورود به برنامه با اثر انگشت یا رمز دستگاه",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = isBiometricEnabled,
                        onCheckedChange = { viewModel.setBiometricLock(it) },
                        enabled = biometricCap != BiometricCapability.NOT_SUPPORTED
                    )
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
                    text = "برای دسترسی سریع، انگشت خود را روی صفحه اصلی گوشی نگه داشته و ویجت «تسک‌یار: وظایف مهم امروز» را اضافه کنید. از طریق ویجت می‌توانید تسک‌ها را مستقیماً انجام دهید.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    lineHeight = 20.sp
                )
            }
        }

        Spacer(modifier = Modifier.height(30.dp))
    }
}
