package com.example.ui.screens.tasks

import com.example.ui.theme.surfaceDepth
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

/**
 * The "new task" button; it collapses to an icon once the list scrolls. Voice and AI input live
 * in the assistant tab.
 */
@Composable
internal fun TaskListFabs(expanded: Boolean, onAddTask: () -> Unit) {
    val style = com.example.ui.theme.AppTheme.glass
    val shape = if (style.family.hasDepth) style.panelShape(20.dp)
        else androidx.compose.material3.FloatingActionButtonDefaults.extendedFabShape
    Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(10.dp)) {
        ExtendedFloatingActionButton(
            onClick = onAddTask,
            expanded = expanded,
            icon = { Icon(imageVector = Icons.Default.Add, contentDescription = stringResource(R.string.task_list_fabs_03)) },
            text = { Text(text = stringResource(R.string.add_task_bottom_sheet_01), fontWeight = FontWeight.Bold, fontSize = 14.sp) },
            shape = shape,
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary,
            modifier = Modifier.surfaceDepth(style, shape, emphasized = true).pressScaleEffect(pressedScale = 0.92f).testTag("fab_add_task")
        )
    }
}

