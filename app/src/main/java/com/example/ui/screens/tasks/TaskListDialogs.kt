package com.example.ui.screens.tasks

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.AccentTeal
import androidx.compose.ui.res.stringResource
import com.example.R

@Composable
internal fun BatchDeleteConfirmDialog(count: Int, onConfirm: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Icon(Icons.Default.Delete, contentDescription = null, tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(28.dp))
        },
        title = { Text(text = stringResource(R.string.task_list_dialogs_01), fontWeight = FontWeight.Bold, textAlign = TextAlign.Center) },
        text = {
            Text(
                text = "آیا از حذف $count وظیفه انتخاب‌شده اطمینان دارید؟ این عملیات غیرقابل بازگشت است.",
                textAlign = TextAlign.Center
            )
        },
        confirmButton = {
            Button(
                onClick = onConfirm,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.error,
                    contentColor = MaterialTheme.colorScheme.onError
                ),
                modifier = Modifier.testTag("btn_confirm_batch_delete")
            ) {
                Text("حذف $count وظیفه", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            OutlinedButton(onClick = onDismiss, modifier = Modifier.testTag("btn_cancel_batch_delete")) {
                Text(stringResource(R.string.add_task_bottom_sheet_18))
            }
        }
    )
}

/** Asks whether to delete one occurrence of a recurring task or the whole series. */
@Composable
internal fun RecurringDeleteDialog(
    taskTitle: String,
    onDeleteOccurrence: () -> Unit,
    onDeleteSeries: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Default.Repeat, contentDescription = null, tint = AccentTeal, modifier = Modifier.size(28.dp)) },
        title = { Text(text = stringResource(R.string.task_list_dialogs_02), fontWeight = FontWeight.Bold, textAlign = TextAlign.Center) },
        text = {
            Text(
                text = "وظیفه «$taskTitle» دارای تکرار خودکار است.\nمایلید فقط همین نوبت حذف شود یا تمام وظایف این سری تکرار؟",
                textAlign = TextAlign.Center,
                style = MaterialTheme.typography.bodyMedium
            )
        },
        confirmButton = {
            Button(
                onClick = onDeleteSeries,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.error,
                    contentColor = MaterialTheme.colorScheme.onError
                ),
                modifier = Modifier.testTag("btn_delete_entire_recurring_series")
            ) {
                Text(stringResource(R.string.task_list_dialogs_03), fontWeight = FontWeight.Bold, fontSize = 12.sp)
            }
        },
        dismissButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                OutlinedButton(onClick = onDismiss) { Text(stringResource(R.string.add_task_bottom_sheet_18), fontSize = 12.sp) }
                Button(
                    onClick = onDeleteOccurrence,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.secondaryContainer,
                        contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                    ),
                    modifier = Modifier.testTag("btn_delete_single_occurrence")
                ) {
                    Text(stringResource(R.string.task_list_dialogs_04), fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
                }
            }
        }
    )
}
