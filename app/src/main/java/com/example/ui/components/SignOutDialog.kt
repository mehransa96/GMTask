package com.example.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Logout
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.calendar.PersianText

/**
 * Confirms sign-out and offers to remove this account's data from the device.
 *
 * @param unsyncedChanges local changes not yet uploaded (lost if data is cleared), or null
 *   while still counting.
 */
@Composable
fun SignOutDialog(
    unsyncedChanges: Int?,
    onConfirm: (clearLocalData: Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    var clearLocalData by rememberSaveable { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Default.Logout, contentDescription = null) },
        title = { Text("خروج از حساب", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = "داده‌های شما در فضای ابری حساب باقی می‌مانند و با ورود دوباره برمی‌گردند.",
                    style = MaterialTheme.typography.bodyMedium
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .toggleable(value = clearLocalData, role = Role.Checkbox, onValueChange = { clearLocalData = it })
                        .testTag("sign_out_clear_local_toggle")
                ) {
                    Checkbox(checked = clearLocalData, onCheckedChange = null)
                    Text(
                        text = "وظایف، یادداشت‌ها و گفتگوهای دستیار هوشمند از این دستگاه هم پاک شوند",
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
                if (clearLocalData) {
                    Text(
                        text = "تنظیمات برنامه و کلیدهای هوش مصنوعی روی دستگاه می‌مانند.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (unsyncedChanges != null && unsyncedChanges > 0) {
                        Text(
                            text = PersianText.toPersianDigits(
                                "$unsyncedChanges تغییر هنوز در فضای ابری ذخیره نشده است و با پاک‌کردن از بین می‌رود. " +
                                    "برای حفظ آن‌ها ابتدا همگام‌سازی کنید."
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onConfirm(clearLocalData) },
                colors = if (clearLocalData) {
                    ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)
                } else {
                    ButtonDefaults.textButtonColors()
                },
                modifier = Modifier.testTag("sign_out_confirm_button")
            ) {
                Text(if (clearLocalData) "خروج و پاک‌کردن" else "خروج", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("انصراف") }
        }
    )
}
