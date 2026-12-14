package com.example.google

import androidx.room.withTransaction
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
    val calendar by remember { dao.observe(CALENDAR) }.collectAsState(null)
    var requested by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(false) }
    val status by remember { dao.observe(STATUS) }.collectAsState(null)
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    val client = remember(activityContext) { Identity.getAuthorizationClient(activityContext) }
    fun fail() {
        busy = false
        error = "اتصال انجام نشد. اینترنت، سرویس‌های گوگل و مجوز حساب را بررسی کنید."
    }
    fun accept(grant: com.google.android.gms.auth.api.identity.AuthorizationResult) {
        if (!com.example.googlesync.GoogleScopes.allows(grant.grantedScopes, requested)) return fail()
        val token = grant.accessToken
        if (token.isNullOrBlank()) return fail()
        scope.launch {
            try {
                connectTasks(context, token, requested)
                error = null
            } catch (_: Exception) { fail() } finally { busy = false }
        }
    }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) {
        if (it.resultCode != android.app.Activity.RESULT_OK) {
            busy = false
            error = "اتصال لغو شد."
        } else try {
            accept(client.getAuthorizationResultFromIntent(it.data))
        } catch (_: Exception) { fail() }
    }
    AccountPanel(email, error ?: status, busy, calendar = calendar != null, connect = { enabled ->
        requested = enabled
        busy = true
        error = null
        client.authorize(authorization(email, enabled)).addOnSuccessListener { grant ->
            try {
                if (grant.hasResolution()) launcher.launch(IntentSenderRequest.Builder(requireNotNull(grant.pendingIntent)).build())
                else accept(grant)
            } catch (_: Exception) { fail() }
        }.addOnFailureListener { fail() }.addOnCanceledListener { busy = false }
    }, sync = { error = null; syncTasksNow(context) }, disconnect = {
        scope.launch {
            busy = true
            try { disconnectTasks(context); error = null } catch (_: Exception) { fail() } finally { busy = false }
        }
    })
}

@Composable
fun GoogleCalendarDay(date: com.example.calendar.JalaliDate) {
    val context = LocalContext.current.applicationContext
    val db = remember { AppDatabase.getDatabase(context) }
    val dao = db.googleSyncDao()
    val key by remember { dao.observe(CALENDAR) }.collectAsState(null)
    val current = key ?: return
    key(current) {
        val raw by remember { dao.observe(current) }.collectAsState(null)
        val scope = rememberCoroutineScope()
        com.example.ui.designsystem.CalendarPanel(date, raw) { book ->
            val before = raw
            scope.launch {
                try {
                    db.withTransaction {
                        check(dao.state(CALENDAR) == current && dao.state(current) == before)
                        dao.putState(com.example.data.GoogleSyncState(current, book.encode()))
                    }
                    syncTasksNow(context)
                } catch (_: Exception) {
                    android.widget.Toast.makeText(context, "ذخیره انجام نشد. تقویم را بررسی کنید.", android.widget.Toast.LENGTH_LONG).show()
                }
            }
        }
    }
}
