package com.example.google

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import com.example.data.AppDatabase
import com.example.ui.designsystem.AccountPanel
import com.google.android.gms.auth.api.identity.Identity
import kotlinx.coroutines.launch

@Composable
fun GoogleTasksPanel() {
    val activityContext = LocalContext.current
    val context = activityContext.applicationContext
    val dao = remember { AppDatabase.getDatabase(context).googleSyncDao() }
    val email by remember { dao.observe(EMAIL) }.collectAsState(null)
    val status by remember { dao.observe(STATUS) }.collectAsState(null)
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    val client = remember(activityContext) { Identity.getAuthorizationClient(activityContext) }
    fun fail() {
        busy = false
        error = "اتصال انجام نشد. اینترنت، سرویس‌های گوگل و مجوز حساب را بررسی کنید."
    }
    fun accept(token: String?) {
        if (token.isNullOrBlank()) return fail()
        scope.launch {
            try {
                connectTasks(context, token)
                error = null
            } catch (_: Exception) { fail() } finally { busy = false }
        }
    }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) {
        if (it.resultCode != android.app.Activity.RESULT_OK) {
            busy = false
            error = "اتصال لغو شد."
        } else try {
            accept(client.getAuthorizationResultFromIntent(it.data).accessToken)
        } catch (_: Exception) { fail() }
    }
    AccountPanel(email, error ?: status, busy, connect = {
        busy = true
        error = null
        client.authorize(authorization(email)).addOnSuccessListener { grant ->
            try {
                if (grant.hasResolution()) launcher.launch(IntentSenderRequest.Builder(requireNotNull(grant.pendingIntent)).build())
                else accept(grant.accessToken)
            } catch (_: Exception) { fail() }
        }.addOnFailureListener { fail() }.addOnCanceledListener { busy = false }
    }, sync = { error = null; syncTasksNow(context) }, disconnect = {
        scope.launch {
            busy = true
            try { disconnectTasks(context); error = null } catch (_: Exception) { fail() } finally { busy = false }
        }
    })
}
