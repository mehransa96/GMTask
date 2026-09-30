package com.example.ui.screens.tasks

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.RemoveDone
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SmallFloatingActionButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.LowEmerald
import com.example.ui.util.pressScaleEffect
import androidx.compose.ui.res.stringResource
import com.example.R

/** Voice + "new task" buttons. The large button collapses to an icon once the list scrolls. */
@Composable
internal fun TaskListFabs(expanded: Boolean, onVoiceInput: () -> Unit, onAddTask: () -> Unit) {
    Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(10.dp)) {
        SmallFloatingActionButton(
            onClick = onVoiceInput,
            containerColor = MaterialTheme.colorScheme.secondaryContainer,
            contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
            modifier = Modifier.pressScaleEffect(pressedScale = 0.92f).testTag("fab_voice_task")
        ) {
            Icon(imageVector = Icons.Default.Mic, contentDescription = stringResource(R.string.task_list_fabs_02))
        }
        ExtendedFloatingActionButton(
            onClick = onAddTask,
            expanded = expanded,
            icon = { Icon(imageVector = Icons.Default.Add, contentDescription = stringResource(R.string.task_list_fabs_03)) },
            text = { Text(text = stringResource(R.string.add_task_bottom_sheet_01), fontWeight = FontWeight.Bold, fontSize = 14.sp) },
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary,
            modifier = Modifier.pressScaleEffect(pressedScale = 0.92f).testTag("fab_add_task")
        )
    }
}

/** Floating bar with batch actions while tasks are selected. */
@Composable
internal fun BatchActionBar(
    selectedCount: Int,
    onComplete: () -> Unit,
    onMarkPending: () -> Unit,
    onDelete: () -> Unit
) {
    val buttonPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 6.dp,
        shadowElevation = 8.dp,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.padding(horizontal = 16.dp).testTag("batch_action_bar")
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Button(
                onClick = onComplete,
                colors = ButtonDefaults.buttonColors(containerColor = LowEmerald, contentColor = Color.White),
                shape = RoundedCornerShape(12.dp),
                contentPadding = buttonPadding,
                modifier = Modifier.testTag("btn_bottom_batch_complete")
            ) {
                Icon(Icons.Default.DoneAll, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text(stringResource(R.string.task_list_fabs_04, selectedCount), fontSize = 12.sp, fontWeight = FontWeight.Bold)
            }
            OutlinedButton(
                onClick = onMarkPending,
                shape = RoundedCornerShape(12.dp),
                contentPadding = buttonPadding,
                modifier = Modifier.testTag("btn_bottom_batch_pending")
            ) {
                Icon(Icons.Default.RemoveDone, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text(stringResource(R.string.task_list_fabs_01), fontSize = 12.sp)
            }
            Button(
                onClick = onDelete,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.error,
                    contentColor = MaterialTheme.colorScheme.onError
                ),
                shape = RoundedCornerShape(12.dp),
                contentPadding = buttonPadding,
                modifier = Modifier.testTag("btn_bottom_batch_delete")
            ) {
                Icon(Icons.Default.Delete, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text(stringResource(R.string.task_edit_dialog_10), fontSize = 12.sp, fontWeight = FontWeight.Bold)
            }
        }
    }
}
