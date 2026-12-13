package com.example.ui.components

import androidx.compose.material.icons.automirrored.filled.Login
import androidx.compose.material.icons.automirrored.filled.Logout
import com.example.util.UserMessages
import com.example.ui.theme.AppTheme
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.AppContainer
import com.example.auth.FirebaseAuthManager
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import androidx.compose.ui.res.stringResource
import com.example.R

@Composable
fun FirebaseAuthCard(
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val authManager = remember { FirebaseAuthManager.getInstance(context) }
    val userState by authManager.userState.collectAsState()

    var showAuthDialog by remember { mutableStateOf(false) }
    var initialTab by remember { mutableStateOf(EmailAuthTab.LOGIN) }
    var isSendingReset by remember { mutableStateOf(false) }
    var showSignOutDialog by remember { mutableStateOf(false) }
    var unsyncedChanges by remember { mutableStateOf<Int?>(null) }
    val dataCleaner = remember { AppContainer.from(context).localDataCleaner }

    LaunchedEffect(showSignOutDialog) {
        if (showSignOutDialog) unsyncedChanges = dataCleaner.unsyncedChangeCount()
    }

    if (showSignOutDialog) {
        SignOutDialog(
            unsyncedChanges = unsyncedChanges,
            onDismiss = { showSignOutDialog = false },
            onConfirm = { clearLocalData ->
                showSignOutDialog = false
                authManager.signOut()
                coroutineScope.launch {
                    if (clearLocalData) {
                        // Finish the wipe even if the user leaves the settings screen meanwhile.
                        withContext(NonCancellable) { dataCleaner.clear() }
                    }
                    Toast.makeText(
                        context,
                        if (clearLocalData) "از حساب خارج شدید و داده‌های این دستگاه پاک شد" else "از حساب کاربری خارج شدید",
                        Toast.LENGTH_SHORT
                    ).show()
                }
            }
        )
    }

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = modifier
            .fillMaxWidth()
            .testTag("firebase_auth_card")
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            // Header Row: Avatar + Name + Status + Action
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(42.dp)
                            .background(
                                color = if (userState.isAuthenticated && !userState.isAnonymous) AppTheme.status.success.copy(alpha = 0.15f)
                                else MaterialTheme.colorScheme.primaryContainer,
                                shape = CircleShape
                            )
                    ) {
                        Icon(
                            imageVector = if (userState.isAuthenticated && !userState.isAnonymous) Icons.Default.VerifiedUser else Icons.Default.AccountCircle,
                            contentDescription = null,
                            tint = if (userState.isAuthenticated && !userState.isAnonymous) AppTheme.status.success else MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(24.dp)
                        )
                    }

                    Spacer(modifier = Modifier.width(12.dp))

                    Column {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = if (userState.isAuthenticated && !userState.isAnonymous) {
                                    userState.displayName.ifBlank { "کاربر فایربیس" }
                                } else if (userState.isAuthenticated) {
                                    "کاربر مهمان"
                                } else {
                                    "حساب کاربری فایربیس"
                                },
                                fontWeight = FontWeight.Bold,
                                fontSize = 15.sp,
                                maxLines = 1
                            )

                            if (userState.isAuthenticated && !userState.isAnonymous) {
                                Spacer(modifier = Modifier.width(6.dp))
                                Surface(
                                    shape = RoundedCornerShape(6.dp),
                                    color = AppTheme.status.success.copy(alpha = 0.12f),
                                    modifier = Modifier.padding(2.dp)
                                ) {
                                    Text(
                                        text = stringResource(R.string.firebase_auth_card_01),
                                        color = AppTheme.status.success,
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                    )
                                }
                            }
                        }

                        Text(
                            text = if (userState.isAuthenticated && userState.email.isNotBlank()) {
                                userState.email
                            } else {
                                userState.authStatusMessage.ifBlank { "عدم ورود با ایمیل" }
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1
                        )
                    }
                }

                // Top right button
                if (userState.isAuthenticated && !userState.isAnonymous) {
                    OutlinedButton(
                        onClick = { showSignOutDialog = true },
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                        modifier = Modifier
                            .heightIn(min = 34.dp)
                            .testTag("sign_out_button")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null, modifier = Modifier.size(14.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(stringResource(R.string.firebase_auth_card_02), fontSize = 11.5.sp)
                    }
                } else {
                    Button(
                        onClick = {
                            initialTab = EmailAuthTab.LOGIN
                            showAuthDialog = true
                        },
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                        modifier = Modifier
                            .heightIn(min = 34.dp)
                            .testTag("open_auth_dialog_button")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.Login, contentDescription = null, modifier = Modifier.size(15.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(stringResource(R.string.firebase_auth_card_03), fontSize = 11.5.sp)
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Body content depending on auth state
            if (userState.isAuthenticated && !userState.isAnonymous) {
                // Actions for logged in user: Reset Password or Re-sync
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    OutlinedButton(
                        onClick = {
                            if (userState.email.isNotBlank()) {
                                isSendingReset = true
                                coroutineScope.launch {
                                    val res = authManager.sendPasswordResetEmail(userState.email)
                                    isSendingReset = false
                                    if (res.isSuccess) {
                                        Toast.makeText(context, "لینک تغییر کلمه عبور به ${userState.email} ارسال شد", Toast.LENGTH_LONG).show()
                                    } else {
                                        Toast.makeText(context, UserMessages.of(res.exceptionOrNull(), "خطا در ارسال ایمیل"), Toast.LENGTH_SHORT).show()
                                    }
                                }
                            }
                        },
                        enabled = !isSendingReset,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        if (isSendingReset) {
                            CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 2.dp)
                        } else {
                            Icon(Icons.Default.LockReset, contentDescription = null, modifier = Modifier.size(15.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(stringResource(R.string.firebase_auth_card_04), fontSize = 11.5.sp)
                        }
                    }
                }
            } else {
                // Banner explaining email login benefit
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.CloudSync,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = stringResource(R.string.firebase_auth_card_05),
                            style = MaterialTheme.typography.bodySmall,
                            fontSize = 11.sp,
                            lineHeight = 16.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    OutlinedButton(
                        onClick = {
                            initialTab = EmailAuthTab.SIGNUP
                            showAuthDialog = true
                        },
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Default.PersonAdd, contentDescription = null, modifier = Modifier.size(15.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(stringResource(R.string.firebase_auth_card_06), fontSize = 11.5.sp)
                    }

                    Button(
                        onClick = {
                            initialTab = EmailAuthTab.LOGIN
                            showAuthDialog = true
                        },
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.AutoMirrored.Filled.Login, contentDescription = null, modifier = Modifier.size(15.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(stringResource(R.string.firebase_auth_card_03), fontSize = 11.5.sp)
                    }
                }
            }
        }
    }

    if (showAuthDialog) {
        EmailAuthDialog(
            isOpen = showAuthDialog,
            onDismiss = { showAuthDialog = false },
            onAuthSuccess = { showAuthDialog = false },
            initialTab = initialTab
        )
    }
}
