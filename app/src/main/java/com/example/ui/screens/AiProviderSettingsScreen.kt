package com.example.ui.screens

import com.example.ai.AiEndpoint
import com.example.ai.AiErrors
import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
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
import com.example.ai.AiRequestConfig
import com.example.data.AiProviderType
import com.example.ui.AssistantViewModel
import com.example.ui.components.CreatorTagBadge
import com.example.ui.theme.LowEmerald
import com.example.ui.theme.MediumAmber
import com.example.ui.theme.UrgentRed
import androidx.compose.ui.res.stringResource
import com.example.R

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AiProviderSettingsScreen(
    viewModel: AssistantViewModel,
    modifier: Modifier = Modifier,
    onBack: (() -> Unit)? = null
) {
    val context = LocalContext.current
    val allSettings by viewModel.allAiSettings.collectAsState()
    val activeConfig by viewModel.aiConfig.collectAsState()

    var selectedProvider by remember { mutableStateOf(activeConfig.provider) }
    var apiKeyInput by remember { mutableStateOf("") }
    var baseUrlInput by remember { mutableStateOf("") }
    val baseUrlError = AiEndpoint.baseUrlError(baseUrlInput)
    var modelInput by remember { mutableStateOf("") }

    var isDropdownExpanded by remember { mutableStateOf(false) }
    var isPasswordVisible by remember { mutableStateOf(false) }
    var isTestingConnection by remember { mutableStateOf(false) }
    var testResultText by remember { mutableStateOf<String?>(null) }
    var testIsSuccess by remember { mutableStateOf(false) }

    // Synchronize local form inputs when selected provider or stored DataStore values change
    LaunchedEffect(selectedProvider, allSettings) {
        val stored = allSettings.getSettingsFor(selectedProvider)
        apiKeyInput = stored.apiKey
        baseUrlInput = stored.baseUrl.ifBlank { selectedProvider.defaultBaseUrl }
        modelInput = stored.modelName.ifBlank { selectedProvider.defaultModel }
        testResultText = null
    }

    val isActiveSelected = selectedProvider == allSettings.activeProvider

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        // --- Top Bar ---
        Surface(
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 2.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (onBack != null) {
                        IconButton(
                            onClick = onBack,
                            modifier = Modifier.testTag("btn_back_provider_settings")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = stringResource(R.string.email_auth_dialog_07)
                            )
                        }
                    }

                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.primaryContainer,
                        modifier = Modifier.size(42.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Default.Tune,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }

                    Column {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = stringResource(R.string.ai_provider_settings_screen_01),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            CreatorTagBadge()
                        }
                        Text(
                            text = stringResource(R.string.ai_provider_settings_screen_02),
                            style = MaterialTheme.typography.bodySmall,
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                // Active Provider Status Pill
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = LowEmerald.copy(alpha = 0.15f),
                    border = BorderStroke(1.dp, LowEmerald.copy(alpha = 0.4f))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = LowEmerald,
                            modifier = Modifier.size(7.dp)
                        ) {}
                        Text(
                            text = activeConfig.provider.displayNameFa.substringBefore(" ("),
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = LowEmerald
                        )
                    }
                }
            }
        }

        // --- Scrollable Form Content ---
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Security & Privacy Guarantee Card
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.Top,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Lock,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier
                            .size(20.dp)
                            .padding(top = 2.dp)
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = stringResource(R.string.ai_provider_settings_screen_03),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = stringResource(R.string.ai_provider_settings_screen_04),
                            style = MaterialTheme.typography.bodySmall,
                            fontSize = 11.sp,
                            lineHeight = 16.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            // 1. Dropdown Selector for Provider
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = stringResource(R.string.ai_settings_dialog_03),
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold
                )

                ExposedDropdownMenuBox(
                    expanded = isDropdownExpanded,
                    onExpandedChange = { isDropdownExpanded = !isDropdownExpanded },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    OutlinedTextField(
                        value = selectedProvider.displayNameFa,
                        onValueChange = {},
                        readOnly = true,
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = isDropdownExpanded) },
                        leadingIcon = {
                            Icon(
                                imageVector = when (selectedProvider) {
                                    AiProviderType.GEMINI -> Icons.Default.AutoAwesome
                                    AiProviderType.OPENAI -> Icons.Default.Psychology
                                    AiProviderType.OPENROUTER -> Icons.Default.Hub
                                    AiProviderType.CLAUDE_COMPATIBLE -> Icons.Default.SmartToy
                                    AiProviderType.CUSTOM_OPENAI -> Icons.Default.SettingsEthernet
                                },
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                        },
                        colors = ExposedDropdownMenuDefaults.outlinedTextFieldColors(),
                        modifier = Modifier
                            .menuAnchor()
                            .fillMaxWidth()
                            .testTag("dropdown_ai_provider")
                    )

                    ExposedDropdownMenu(
                        expanded = isDropdownExpanded,
                        onDismissRequest = { isDropdownExpanded = false }
                    ) {
                        AiProviderType.values().forEach { provider ->
                            val isCurrentActive = provider == allSettings.activeProvider
                            val isSelected = provider == selectedProvider

                            DropdownMenuItem(
                                text = {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = provider.displayNameFa,
                                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
                                        )
                                        if (isCurrentActive) {
                                            Surface(
                                                shape = RoundedCornerShape(6.dp),
                                                color = LowEmerald.copy(alpha = 0.2f)
                                            ) {
                                                Text(
                                                    text = stringResource(R.string.ai_provider_settings_screen_05),
                                                    fontSize = 10.sp,
                                                    color = LowEmerald,
                                                    fontWeight = FontWeight.Bold,
                                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                )
                                            }
                                        }
                                    }
                                },
                                leadingIcon = {
                                    Icon(
                                        imageVector = when (provider) {
                                            AiProviderType.GEMINI -> Icons.Default.AutoAwesome
                                            AiProviderType.OPENAI -> Icons.Default.Psychology
                                            AiProviderType.OPENROUTER -> Icons.Default.Hub
                                            AiProviderType.CLAUDE_COMPATIBLE -> Icons.Default.SmartToy
                                            AiProviderType.CUSTOM_OPENAI -> Icons.Default.SettingsEthernet
                                        },
                                        contentDescription = null,
                                        tint = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                },
                                onClick = {
                                    selectedProvider = provider
                                    isDropdownExpanded = false
                                }
                            )
                        }
                    }
                }
            }

            // Provider Description & Capabilities
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.35f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.3f))
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Info,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = when (selectedProvider) {
                            AiProviderType.GEMINI -> stringResource(R.string.ai_provider_settings_screen_15)
                            AiProviderType.OPENAI -> stringResource(R.string.ai_provider_settings_screen_16)
                            AiProviderType.OPENROUTER -> stringResource(R.string.ai_provider_settings_screen_17)
                            AiProviderType.CLAUDE_COMPATIBLE -> stringResource(R.string.ai_provider_settings_screen_18)
                            AiProviderType.CUSTOM_OPENAI -> stringResource(R.string.ai_provider_settings_screen_19)
                        },
                        style = MaterialTheme.typography.bodySmall,
                        fontSize = 11.5.sp,
                        color = MaterialTheme.colorScheme.onSecondaryContainer
                    )
                }
            }

            // 2. API Key Input Field
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stringResource(R.string.ai_provider_settings_screen_06),
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold
                    )

                    if (apiKeyInput.isNotBlank()) {
                        TextButton(
                            onClick = {
                                apiKeyInput = ""
                                testResultText = null
                            },
                            contentPadding = PaddingValues(horizontal = 4.dp, vertical = 0.dp)
                        ) {
                            Icon(imageVector = Icons.Outlined.Delete, contentDescription = null, modifier = Modifier.size(14.dp), tint = UrgentRed)
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(stringResource(R.string.ai_provider_settings_screen_07), fontSize = 11.sp, color = UrgentRed)
                        }
                    }
                }

                OutlinedTextField(
                    value = apiKeyInput,
                    onValueChange = {
                        apiKeyInput = it
                        testResultText = null
                    },
                    placeholder = {
                        Text(
                            when (selectedProvider) {
                                AiProviderType.GEMINI -> stringResource(R.string.ai_provider_settings_screen_20)
                                AiProviderType.OPENAI -> stringResource(R.string.ai_provider_settings_screen_21)
                                AiProviderType.OPENROUTER -> stringResource(R.string.ai_provider_settings_screen_22)
                                AiProviderType.CLAUDE_COMPATIBLE -> stringResource(R.string.ai_provider_settings_screen_23)
                                AiProviderType.CUSTOM_OPENAI -> stringResource(R.string.ai_provider_settings_screen_24)
                            },
                            fontSize = 12.sp
                        )
                    },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Default.Key,
                            contentDescription = null,
                            tint = if (apiKeyInput.isNotBlank()) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline
                        )
                    },
                    trailingIcon = {
                        IconButton(onClick = { isPasswordVisible = !isPasswordVisible }) {
                            Icon(
                                imageVector = if (isPasswordVisible) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                contentDescription = if (isPasswordVisible) stringResource(R.string.ai_provider_settings_screen_25) else stringResource(R.string.ai_provider_settings_screen_26)
                            )
                        }
                    },
                    visualTransformation = if (isPasswordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("input_provider_api_key")
                )
            }

            // 3. Base URL Input Field
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stringResource(R.string.ai_provider_settings_screen_08),
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold
                    )

                    if (baseUrlInput != selectedProvider.defaultBaseUrl) {
                        TextButton(
                            onClick = {
                                baseUrlInput = selectedProvider.defaultBaseUrl
                                testResultText = null
                            },
                            contentPadding = PaddingValues(horizontal = 4.dp, vertical = 0.dp)
                        ) {
                            Icon(imageVector = Icons.Outlined.Restore, contentDescription = null, modifier = Modifier.size(14.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(stringResource(R.string.ai_provider_settings_screen_09), fontSize = 11.sp)
                        }
                    }
                }

                OutlinedTextField(
                    value = baseUrlInput,
                    onValueChange = {
                        baseUrlInput = it
                        testResultText = null
                    },
                    placeholder = { Text(selectedProvider.defaultBaseUrl, fontSize = 12.sp) },
                    isError = baseUrlError != null,
                    supportingText = baseUrlError?.let { error -> { Text(error) } },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Default.Language,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("input_provider_base_url")
                )
            }

            // 4. Model Name Input Field & Quick Chips
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = stringResource(R.string.ai_provider_settings_screen_10),
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold
                )

                OutlinedTextField(
                    value = modelInput,
                    onValueChange = {
                        modelInput = it
                        testResultText = null
                    },
                    placeholder = { Text(selectedProvider.defaultModel, fontSize = 12.sp) },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Default.ModelTraining,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("input_provider_model_name")
                )

                // Quick Model Suggestions Chips
                val modelSuggestions = com.example.ai.AiModels.suggestions(selectedProvider)

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    modelSuggestions.forEach { suggestion ->
                        val isChipSelected = modelInput.trim() == suggestion
                        FilterChip(
                            selected = isChipSelected,
                            onClick = { modelInput = suggestion },
                            label = { Text(suggestion, fontSize = 11.sp) },
                            leadingIcon = if (isChipSelected) {
                                { Icon(imageVector = Icons.Default.Check, contentDescription = null, modifier = Modifier.size(14.dp)) }
                            } else null
                        )
                    }
                }
            }

            // 5. Connectivity Testing Box
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = stringResource(R.string.ai_provider_settings_screen_11),
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = stringResource(R.string.ai_provider_settings_screen_12),
                                style = MaterialTheme.typography.bodySmall,
                                fontSize = 10.5.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        OutlinedButton(
                            onClick = {
                                isTestingConnection = true
                                testResultText = null
                                val testConfig = AiRequestConfig(
                                    provider = selectedProvider,
                                    apiKey = apiKeyInput.trim(),
                                    baseUrl = baseUrlInput.trim().ifBlank { selectedProvider.defaultBaseUrl },
                                    modelName = modelInput.trim().ifBlank { selectedProvider.defaultModel }
                                )
                                viewModel.testAiConnection(testConfig) { result ->
                                    isTestingConnection = false
                                    result.onSuccess { msg ->
                                        testIsSuccess = true
                                        testResultText = "پاسخ موفق: $msg"
                                    }.onFailure { err ->
                                        testIsSuccess = false
                                        testResultText = AiErrors.userMessage(err)
                                    }
                                }
                            },
                            enabled = !isTestingConnection && baseUrlError == null,
                            modifier = Modifier.testTag("btn_test_provider_connection")
                        ) {
                            if (isTestingConnection) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(16.dp),
                                    strokeWidth = 2.dp
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(stringResource(R.string.ai_settings_dialog_08), fontSize = 12.sp)
                            } else {
                                Icon(imageVector = Icons.Default.Wifi, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(stringResource(R.string.ai_provider_settings_screen_13), fontSize = 12.sp)
                            }
                        }
                    }

                    AnimatedVisibility(
                        visible = testResultText != null,
                        enter = fadeIn(),
                        exit = fadeOut()
                    ) {
                        testResultText?.let { res ->
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = if (testIsSuccess) LowEmerald.copy(alpha = 0.15f) else UrgentRed.copy(alpha = 0.15f),
                                border = BorderStroke(1.dp, if (testIsSuccess) LowEmerald.copy(alpha = 0.4f) else UrgentRed.copy(alpha = 0.4f))
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = if (testIsSuccess) Icons.Outlined.CheckCircle else Icons.Outlined.ErrorOutline,
                                        contentDescription = null,
                                        tint = if (testIsSuccess) LowEmerald else UrgentRed,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Text(
                                        text = res,
                                        color = if (testIsSuccess) LowEmerald else UrgentRed,
                                        fontSize = 11.5.sp,
                                        fontWeight = FontWeight.Medium
                                    )
                                }
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // 6. Action Persistence Buttons (Save in DataStore)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Secondary Button: Save for this provider without making it active
                OutlinedButton(
                    onClick = {
                        val finalBaseUrl = baseUrlInput.trim().ifBlank { selectedProvider.defaultBaseUrl }
                        val finalModel = modelInput.trim().ifBlank { selectedProvider.defaultModel }

                        viewModel.saveProviderSettings(
                            provider = selectedProvider,
                            apiKey = apiKeyInput.trim(),
                            baseUrl = finalBaseUrl,
                            model = finalModel,
                            setAsActive = false
                        )
                        Toast.makeText(context, "تنظیمات ${selectedProvider.displayNameFa} ذخیره شد", Toast.LENGTH_SHORT).show()
                    },
                    enabled = baseUrlError == null,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("btn_save_provider_only")
                ) {
                    Text(stringResource(R.string.ai_provider_settings_screen_14), fontSize = 12.sp)
                }

                // Primary Button: Save and Activate this Provider in DataStore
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
                        Toast.makeText(context, "مدل هوش مصنوعی به ${selectedProvider.displayNameFa} تغییر یافت و فعال شد", Toast.LENGTH_SHORT).show()
                    },
                    enabled = baseUrlError == null,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (isActiveSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.primaryContainer,
                        contentColor = if (isActiveSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onPrimaryContainer
                    ),
                    modifier = Modifier
                        .weight(1.3f)
                        .testTag("btn_save_and_activate_provider")
                ) {
                    Icon(
                        imageVector = if (isActiveSelected) Icons.Default.DoneAll else Icons.Default.Check,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        if (isActiveSelected) stringResource(R.string.ai_provider_settings_screen_27) else stringResource(R.string.ai_provider_settings_screen_28),
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}
