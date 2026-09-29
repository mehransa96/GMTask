package com.example.ui.components

import com.example.ai.AiErrors
import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.ai.AiRequestConfig
import com.example.data.AiProviderType
import com.example.ui.AssistantViewModel
import com.example.ui.theme.LowEmerald
import com.example.ui.theme.MediumAmber
import com.example.ui.theme.UrgentRed

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AiSettingsDialog(
    viewModel: AssistantViewModel,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val allSettings by viewModel.allAiSettings.collectAsState()
    val currentConfig by viewModel.aiConfig.collectAsState()

    var selectedProvider by remember { mutableStateOf(currentConfig.provider) }
    var apiKeyInput by remember { mutableStateOf("") }
    var baseUrlInput by remember { mutableStateOf("") }
    var modelInput by remember { mutableStateOf("") }

    var isPasswordVisible by remember { mutableStateOf(false) }
    var isTestingConnection by remember { mutableStateOf(false) }
    var testResultText by remember { mutableStateOf<String?>(null) }
    var testIsSuccess by remember { mutableStateOf(false) }

    // When provider changes or settings update, populate the fields from DataStore
    LaunchedEffect(selectedProvider, allSettings) {
        val stored = allSettings.getSettingsFor(selectedProvider)
        apiKeyInput = stored.apiKey
        baseUrlInput = stored.baseUrl.ifBlank { selectedProvider.defaultBaseUrl }
        modelInput = stored.modelName.ifBlank { selectedProvider.defaultModel }
        testResultText = null
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp,
            modifier = Modifier
                .fillMaxWidth(0.94f)
                .fillMaxHeight(0.88f)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(20.dp)
            ) {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.primaryContainer
                        ) {
                            Icon(
                                imageVector = Icons.Default.Key,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier
                                    .padding(8.dp)
                                    .size(22.dp)
                            )
                        }
                        Column {
                            Text(
                                text = "تنظیمات مدل و API هوش مصنوعی",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "اتصال به Gemini، OpenAI، OpenRouter، Claude یا سرور دلخواه",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                fontSize = 11.sp
                            )
                        }
                    }

                    IconButton(onClick = onDismiss) {
                        Icon(imageVector = Icons.Default.Close, contentDescription = "بستن")
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                Spacer(modifier = Modifier.height(12.dp))

                // Scrollable Content
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    // Provider Selection Tabs
                    Text(
                        text = "انتخاب ارائه‌دهنده هوش مصنوعی (AI Provider):",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold
                    )

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        AiProviderType.values().forEach { provider ->
                            val isSelected = provider == selectedProvider
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = if (isSelected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                                border = BorderStroke(
                                    1.dp,
                                    if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                                ),
                                modifier = Modifier
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable {
                                        selectedProvider = provider
                                        testResultText = null
                                    }
                            ) {
                                Text(
                                    text = provider.displayNameFa,
                                    color = if (isSelected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                    fontSize = 12.sp,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                                )
                            }
                        }
                    }

                    // Provider Information Banner
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f)
                    ) {
                        Row(
                            modifier = Modifier.padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Info,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.secondary,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = when (selectedProvider) {
                                    AiProviderType.GEMINI -> "می‌توانید از کلید رایگان Google AI Studio یا کلید اختصاصی Gemini استفاده کنید."
                                    AiProviderType.OPENAI -> "اتصال رسمی به مدل‌های OpenAI مانند GPT-4o و GPT-4o-mini با کلید API اختصاصی."
                                    AiProviderType.OPENROUTER -> "دسترسی به تمام مدل‌های مطرح جهان از جمله Claude 3.5 Sonnet، DeepSeek R1 و Llama 3.3."
                                    AiProviderType.CLAUDE_COMPATIBLE -> "اتصال مستقیم به سرورهای شرکت Anthropic با فرمت رسمی Messages API."
                                    AiProviderType.CUSTOM_OPENAI -> "اتصال به سرورهای محلی (مثل Ollama/vLLM) یا هر ارائه‌دهنده سازگار با OpenAI API."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                        }
                    }

                    // API Key Input
                    OutlinedTextField(
                        value = apiKeyInput,
                        onValueChange = {
                            apiKeyInput = it
                            testResultText = null
                        },
                        label = { Text("کلید API (API Key)") },
                        placeholder = {
                            Text(
                                when (selectedProvider) {
                                    AiProviderType.GEMINI -> "AIzaSy..."
                                    AiProviderType.OPENAI -> "sk-proj-..."
                                    AiProviderType.OPENROUTER -> "sk-or-v1-..."
                                    AiProviderType.CLAUDE_COMPATIBLE -> "sk-ant-api..."
                                    AiProviderType.CUSTOM_OPENAI -> "کلید اختصاصی..."
                                }
                            )
                        },
                        visualTransformation = if (isPasswordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                        trailingIcon = {
                            IconButton(onClick = { isPasswordVisible = !isPasswordVisible }) {
                                Icon(
                                    imageVector = if (isPasswordVisible) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                    contentDescription = "نمایش کلید"
                                )
                            }
                        },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("input_ai_api_key")
                    )

                    // Model Name Input with Suggestions
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        OutlinedTextField(
                            value = modelInput,
                            onValueChange = {
                                modelInput = it
                                testResultText = null
                            },
                            label = { Text("نام مدل (Model Name)") },
                            placeholder = { Text(selectedProvider.defaultModel) },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("input_ai_model_name")
                        )

                        // Quick Model Chips
                        val modelSuggestions = when (selectedProvider) {
                            AiProviderType.GEMINI -> listOf("gemini-2.5-flash", "gemini-2.5-pro", "gemini-2.0-flash", "gemini-1.5-pro")
                            AiProviderType.OPENAI -> listOf("gpt-4o-mini", "gpt-4o", "o3-mini", "gpt-4-turbo")
                            AiProviderType.OPENROUTER -> listOf("anthropic/claude-3.5-sonnet", "deepseek/deepseek-r1", "meta-llama/llama-3.3-70b-instruct", "google/gemini-2.5-pro")
                            AiProviderType.CLAUDE_COMPATIBLE -> listOf("claude-3-5-sonnet-20241022", "claude-3-5-haiku-20241022", "claude-3-opus-20240229")
                            AiProviderType.CUSTOM_OPENAI -> listOf("custom-model", "qwen2.5-72b", "deepseek-coder", "mistral-large")
                        }

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            modelSuggestions.forEach { suggestion ->
                                SuggestionChip(
                                    onClick = { modelInput = suggestion },
                                    label = { Text(suggestion, fontSize = 10.sp) }
                                )
                            }
                        }
                    }

                    // Base URL (for OpenAI, OpenRouter, Claude, and Custom)
                    if (selectedProvider != AiProviderType.GEMINI) {
                        OutlinedTextField(
                            value = baseUrlInput,
                            onValueChange = {
                                baseUrlInput = it
                                testResultText = null
                            },
                            label = { Text("آدرس سرور پایه (Base URL Endpoint)") },
                            placeholder = { Text(selectedProvider.defaultBaseUrl) },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("input_ai_base_url")
                        )
                    }

                    // Connection Test Button & Result
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "آزمایش اتصال به مدل انتخاب شده",
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold
                                )

                                OutlinedButton(
                                    onClick = {
                                        isTestingConnection = true
                                        testResultText = null
                                        val testConfig = AiRequestConfig(
                                            provider = selectedProvider,
                                            apiKey = apiKeyInput.trim(),
                                            baseUrl = baseUrlInput.trim(),
                                            modelName = modelInput.trim()
                                        )
                                        viewModel.testAiConnection(testConfig) { result ->
                                            isTestingConnection = false
                                            result.onSuccess { msg ->
                                                testIsSuccess = true
                                                testResultText = "اتصال موفق: $msg"
                                            }.onFailure { err ->
                                                testIsSuccess = false
                                                testResultText = AiErrors.userMessage(err)
                                            }
                                        }
                                    },
                                    enabled = !isTestingConnection,
                                    modifier = Modifier.testTag("btn_test_ai_connection")
                                ) {
                                    if (isTestingConnection) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(16.dp),
                                            strokeWidth = 2.dp
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("در حال بررسی...", fontSize = 12.sp)
                                    } else {
                                        Icon(imageVector = Icons.Default.Wifi, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("تست اتصال", fontSize = 12.sp)
                                    }
                                }
                            }

                            AnimatedVisibility(visible = testResultText != null) {
                                testResultText?.let { res ->
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = if (testIsSuccess) LowEmerald.copy(alpha = 0.15f) else UrgentRed.copy(alpha = 0.15f)
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(8.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Icon(
                                                imageVector = if (testIsSuccess) Icons.Outlined.CheckCircle else Icons.Outlined.ErrorOutline,
                                                contentDescription = null,
                                                tint = if (testIsSuccess) LowEmerald else UrgentRed,
                                                modifier = Modifier.size(18.dp)
                                            )
                                            Text(
                                                text = res,
                                                color = if (testIsSuccess) LowEmerald else UrgentRed,
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.Medium
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                Spacer(modifier = Modifier.height(12.dp))

                // Bottom Action Buttons
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = onDismiss,
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("انصراف")
                    }

                    Button(
                        onClick = {
                            val finalBaseUrl = baseUrlInput.trim().ifBlank { selectedProvider.defaultBaseUrl }
                            val finalModel = modelInput.trim().ifBlank { selectedProvider.defaultModel }

                            viewModel.saveProviderSettings(
                                provider = selectedProvider,
                                apiKey = apiKeyInput.trim(),
                                baseUrl = finalBaseUrl,
                                model = finalModel,
                                setAsActive = true
                            )
                            Toast.makeText(context, "تنظیمات ${selectedProvider.displayNameFa} در DataStore ذخیره شد", Toast.LENGTH_SHORT).show()
                            onDismiss()
                        },
                        modifier = Modifier
                            .weight(1.5f)
                            .testTag("btn_save_ai_settings")
                    ) {
                        Icon(imageVector = Icons.Default.Done, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("ذخیره و فعال‌سازی")
                    }
                }
            }
        }
    }
}
