package com.example.ui.components

import com.example.util.UserMessages
import com.example.ui.theme.AppTheme
import android.widget.Toast
import androidx.compose.animation.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.auth.FirebaseAuthManager
import kotlinx.coroutines.launch
import androidx.compose.ui.res.stringResource
import com.example.R

enum class EmailAuthTab {
    LOGIN,
    SIGNUP,
    FORGOT_PASSWORD
}

@Composable
fun EmailAuthDialog(
    isOpen: Boolean,
    onDismiss: () -> Unit,
    onAuthSuccess: () -> Unit,
    initialTab: EmailAuthTab = EmailAuthTab.LOGIN
) {
    if (!isOpen) return

    val context = LocalContext.current
    val focusManager = LocalFocusManager.current
    val coroutineScope = rememberCoroutineScope()
    val authManager = remember { FirebaseAuthManager.getInstance(context) }

    var currentTab by remember { mutableStateOf(initialTab) }
    var nameInput by remember { mutableStateOf("") }
    var emailInput by remember { mutableStateOf("") }
    var passwordInput by remember { mutableStateOf("") }
    var confirmPasswordInput by remember { mutableStateOf("") }

    var isPasswordVisible by remember { mutableStateOf(false) }
    var isConfirmPasswordVisible by remember { mutableStateOf(false) }
    var isLoading by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var successMessage by remember { mutableStateOf<String?>(null) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            dismissOnBackPress = true,
            dismissOnClickOutside = true,
            usePlatformDefaultWidth = false
        )
    ) {
        Surface(
            shape = RoundedCornerShape(26.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
            modifier = Modifier
                .fillMaxWidth(0.92f)
                .wrapContentHeight()
                .padding(16.dp)
                .testTag("email_auth_dialog")
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .padding(22.dp)
                    .verticalScroll(rememberScrollState())
            ) {
                // Header with Icon
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    if (currentTab == EmailAuthTab.FORGOT_PASSWORD) {
                        IconButton(onClick = {
                            errorMessage = null
                            successMessage = null
                            currentTab = EmailAuthTab.LOGIN
                        }) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = stringResource(R.string.email_auth_dialog_07)
                            )
                        }
                    } else {
                        Spacer(modifier = Modifier.size(36.dp))
                    }

                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.primaryContainer,
                        modifier = Modifier.size(46.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = when (currentTab) {
                                    EmailAuthTab.LOGIN -> Icons.Default.Lock
                                    EmailAuthTab.SIGNUP -> Icons.Default.PersonAdd
                                    EmailAuthTab.FORGOT_PASSWORD -> Icons.Default.LockReset
                                },
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(24.dp)
                            )
                        }
                    }

                    IconButton(onClick = onDismiss) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = stringResource(R.string.ai_memory_dialog_15),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                Text(
                    text = when (currentTab) {
                        EmailAuthTab.LOGIN -> stringResource(R.string.email_auth_dialog_09)
                        EmailAuthTab.SIGNUP -> stringResource(R.string.email_auth_dialog_10)
                        EmailAuthTab.FORGOT_PASSWORD -> stringResource(R.string.email_auth_dialog_11)
                    },
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )

                Text(
                    text = when (currentTab) {
                        EmailAuthTab.LOGIN -> stringResource(R.string.email_auth_dialog_12)
                        EmailAuthTab.SIGNUP -> stringResource(R.string.email_auth_dialog_13)
                        EmailAuthTab.FORGOT_PASSWORD -> stringResource(R.string.email_auth_dialog_14)
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(top = 4.dp, bottom = 14.dp)
                )

                // Tab Switcher for LOGIN vs SIGNUP
                if (currentTab != EmailAuthTab.FORGOT_PASSWORD) {
                    TabRow(
                        selectedTabIndex = if (currentTab == EmailAuthTab.LOGIN) 0 else 1,
                        containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                        contentColor = MaterialTheme.colorScheme.primary,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 16.dp)
                    ) {
                        Tab(
                            selected = currentTab == EmailAuthTab.LOGIN,
                            onClick = {
                                errorMessage = null
                                successMessage = null
                                currentTab = EmailAuthTab.LOGIN
                            },
                            text = { Text(stringResource(R.string.auth_welcome_dialog_05), fontWeight = FontWeight.SemiBold) }
                        )
                        Tab(
                            selected = currentTab == EmailAuthTab.SIGNUP,
                            onClick = {
                                errorMessage = null
                                successMessage = null
                                currentTab = EmailAuthTab.SIGNUP
                            },
                            text = { Text(stringResource(R.string.auth_welcome_dialog_06), fontWeight = FontWeight.SemiBold) }
                        )
                    }
                }

                // Error Banner
                AnimatedVisibility(visible = errorMessage != null) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.9f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 12.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.ErrorOutline,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.error,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = errorMessage ?: "",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                fontSize = 12.sp
                            )
                        }
                    }
                }

                // Success Banner
                AnimatedVisibility(visible = successMessage != null) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = AppTheme.status.successContainer,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 12.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.CheckCircle,
                                contentDescription = null,
                                tint = AppTheme.status.success,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = successMessage ?: "",
                                style = MaterialTheme.typography.bodySmall,
                                color = AppTheme.status.onSuccessContainer,
                                fontSize = 12.sp
                            )
                        }
                    }
                }

                // Display Name Field (Only in SIGNUP)
                if (currentTab == EmailAuthTab.SIGNUP) {
                    OutlinedTextField(
                        value = nameInput,
                        onValueChange = { nameInput = it; errorMessage = null },
                        label = { Text(stringResource(R.string.email_auth_dialog_01)) },
                        leadingIcon = { Icon(Icons.Default.Person, contentDescription = null) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Text,
                            imeAction = ImeAction.Next
                        ),
                        keyboardActions = KeyboardActions(
                            onNext = { focusManager.moveFocus(FocusDirection.Down) }
                        ),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 10.dp)
                            .testTag("auth_name_input")
                    )
                }

                // Email Field
                OutlinedTextField(
                    value = emailInput,
                    onValueChange = {
                        emailInput = it
                        errorMessage = null
                    },
                    label = { Text(stringResource(R.string.email_auth_dialog_02)) },
                    placeholder = { Text("example@gmail.com") },
                    leadingIcon = { Icon(Icons.Default.Email, contentDescription = null) },
                    trailingIcon = {
                        if (emailInput.isNotBlank()) {
                            IconButton(onClick = { emailInput = "" }) {
                                Icon(Icons.Default.Clear, contentDescription = stringResource(R.string.email_auth_dialog_08), modifier = Modifier.size(18.dp))
                            }
                        }
                    },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Email,
                        imeAction = if (currentTab == EmailAuthTab.FORGOT_PASSWORD) ImeAction.Done else ImeAction.Next
                    ),
                    keyboardActions = KeyboardActions(
                        onNext = { focusManager.moveFocus(FocusDirection.Down) },
                        onDone = { focusManager.clearFocus() }
                    ),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 10.dp)
                        .testTag("auth_email_input")
                )

                // Password Fields (LOGIN & SIGNUP)
                if (currentTab != EmailAuthTab.FORGOT_PASSWORD) {
                    OutlinedTextField(
                        value = passwordInput,
                        onValueChange = {
                            passwordInput = it
                            errorMessage = null
                        },
                        label = { Text(stringResource(R.string.auth_welcome_dialog_08)) },
                        placeholder = { Text(stringResource(R.string.email_auth_dialog_03)) },
                        leadingIcon = { Icon(Icons.Default.VpnKey, contentDescription = null) },
                        trailingIcon = {
                            IconButton(onClick = { isPasswordVisible = !isPasswordVisible }) {
                                Icon(
                                    imageVector = if (isPasswordVisible) Icons.Default.Visibility else Icons.Default.VisibilityOff,
                                    contentDescription = if (isPasswordVisible) stringResource(R.string.email_auth_dialog_15) else stringResource(R.string.email_auth_dialog_16)
                                )
                            }
                        },
                        visualTransformation = if (isPasswordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Password,
                            imeAction = if (currentTab == EmailAuthTab.SIGNUP) ImeAction.Next else ImeAction.Done
                        ),
                        keyboardActions = KeyboardActions(
                            onNext = { focusManager.moveFocus(FocusDirection.Down) },
                            onDone = { focusManager.clearFocus() }
                        ),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 10.dp)
                            .testTag("auth_password_input")
                    )

                    // Confirm Password Field (Only for SIGNUP)
                    if (currentTab == EmailAuthTab.SIGNUP) {
                        OutlinedTextField(
                            value = confirmPasswordInput,
                            onValueChange = {
                                confirmPasswordInput = it
                                errorMessage = null
                            },
                            label = { Text(stringResource(R.string.email_auth_dialog_04)) },
                            leadingIcon = { Icon(Icons.Default.LockClock, contentDescription = null) },
                            trailingIcon = {
                                IconButton(onClick = { isConfirmPasswordVisible = !isConfirmPasswordVisible }) {
                                    Icon(
                                        imageVector = if (isConfirmPasswordVisible) Icons.Default.Visibility else Icons.Default.VisibilityOff,
                                        contentDescription = null
                                    )
                                }
                            },
                            visualTransformation = if (isConfirmPasswordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(
                                keyboardType = KeyboardType.Password,
                                imeAction = ImeAction.Done
                            ),
                            keyboardActions = KeyboardActions(
                                onDone = { focusManager.clearFocus() }
                            ),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = 6.dp)
                                .testTag("auth_confirm_password_input")
                        )
                    }

                    // Forgot Password link (Only in LOGIN)
                    if (currentTab == EmailAuthTab.LOGIN) {
                        Row(
                            horizontalArrangement = Arrangement.End,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = 10.dp)
                        ) {
                            TextButton(
                                onClick = {
                                    errorMessage = null
                                    successMessage = null
                                    currentTab = EmailAuthTab.FORGOT_PASSWORD
                                },
                                contentPadding = PaddingValues(0.dp)
                            ) {
                                Text(
                                    text = stringResource(R.string.email_auth_dialog_05),
                                    fontSize = 12.sp,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                // Primary Action Button
                Button(
                    onClick = {
                        focusManager.clearFocus()
                        errorMessage = null
                        successMessage = null

                        when (currentTab) {
                            EmailAuthTab.LOGIN -> {
                                val trimmedEmail = emailInput.trim()
                                if (!authManager.isValidEmail(trimmedEmail)) {
                                    errorMessage = "لطفاً نشانی ایمیل معتبری وارد نمایید."
                                    return@Button
                                }
                                val (isValidPass, passErr) = authManager.isValidPassword(passwordInput)
                                if (!isValidPass) {
                                    errorMessage = passErr ?: "کلمه عبور نامعتبر است."
                                    return@Button
                                }

                                isLoading = true
                                coroutineScope.launch {
                                    val result = authManager.signInWithEmail(trimmedEmail, passwordInput)
                                    isLoading = false
                                    if (result.isSuccess) {
                                        Toast.makeText(context, "ورود با موفقیت انجام شد", Toast.LENGTH_SHORT).show()
                                        onAuthSuccess()
                                        onDismiss()
                                    } else {
                                        errorMessage = UserMessages.of(result.exceptionOrNull(), "ورود ناموفق بود.")
                                    }
                                }
                            }

                            EmailAuthTab.SIGNUP -> {
                                val trimmedEmail = emailInput.trim()
                                if (!authManager.isValidEmail(trimmedEmail)) {
                                    errorMessage = "لطفاً نشانی ایمیل معتبری وارد نمایید."
                                    return@Button
                                }
                                val (isValidPass, passErr) = authManager.isValidPassword(passwordInput)
                                if (!isValidPass) {
                                    errorMessage = passErr ?: "کلمه عبور ضعیف است."
                                    return@Button
                                }
                                if (passwordInput != confirmPasswordInput) {
                                    errorMessage = "کلمه عبور با تکرار آن همخوانی ندارد."
                                    return@Button
                                }

                                isLoading = true
                                coroutineScope.launch {
                                    val result = authManager.signUpWithEmail(
                                        email = trimmedEmail,
                                        password = passwordInput,
                                        displayName = nameInput.ifBlank { null }
                                    )
                                    isLoading = false
                                    if (result.isSuccess) {
                                        Toast.makeText(context, "ثبت‌نام با موفقیت انجام شد و وارد شدید", Toast.LENGTH_SHORT).show()
                                        onAuthSuccess()
                                        onDismiss()
                                    } else {
                                        errorMessage = UserMessages.of(result.exceptionOrNull(), "ثبت‌نام ناموفق بود.")
                                    }
                                }
                            }

                            EmailAuthTab.FORGOT_PASSWORD -> {
                                val trimmedEmail = emailInput.trim()
                                if (!authManager.isValidEmail(trimmedEmail)) {
                                    errorMessage = "لطفاً نشانی ایمیل معتبری جهت بازیابی وارد نمایید."
                                    return@Button
                                }

                                isLoading = true
                                coroutineScope.launch {
                                    val result = authManager.sendPasswordResetEmail(trimmedEmail)
                                    isLoading = false
                                    if (result.isSuccess) {
                                        successMessage = "لینک بازیابی رمز به نشانی $trimmedEmail ارسال شد. لطفاً صندوق ورودی خود را بررسی نمایید."
                                    } else {
                                        errorMessage = UserMessages.of(result.exceptionOrNull(), "ارسال لینک بازیابی ناموفق بود.")
                                    }
                                }
                            }
                        }
                    },
                    enabled = !isLoading,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("auth_submit_action_button")
                ) {
                    if (isLoading) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            color = MaterialTheme.colorScheme.onPrimary,
                            strokeWidth = 2.dp
                        )
                    } else {
                        Text(
                            text = when (currentTab) {
                                EmailAuthTab.LOGIN -> stringResource(R.string.email_auth_dialog_17)
                                EmailAuthTab.SIGNUP -> stringResource(R.string.email_auth_dialog_18)
                                EmailAuthTab.FORGOT_PASSWORD -> stringResource(R.string.email_auth_dialog_19)
                            },
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp
                        )
                    }
                }

                // Guest Mode option
                if (currentTab != EmailAuthTab.FORGOT_PASSWORD) {
                    Spacer(modifier = Modifier.height(10.dp))
                    TextButton(
                        onClick = {
                            coroutineScope.launch {
                                authManager.signInAsGuest()
                                Toast.makeText(context, "ورود در حالت مهمان فعال شد", Toast.LENGTH_SHORT).show()
                                onAuthSuccess()
                                onDismiss()
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Default.PersonOutline, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(stringResource(R.string.email_auth_dialog_06), fontSize = 12.sp)
                    }
                }
            }
        }
    }
}
