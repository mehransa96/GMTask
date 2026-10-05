package com.example.ui.screens.tasks

import com.example.ui.util.smoothItem
import com.example.calendar.PersianText

import androidx.compose.ui.res.stringResource
import com.example.R

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.TaskEntity
import com.example.ui.TaskListQuery
import com.example.ui.TaskListState
import com.example.ui.TaskSection
import com.example.ui.TaskSectionKind
import com.example.ui.components.TaskItemCard

/** Card callbacks; selection-vs-normal behaviour is decided by the screen. */
@Stable
internal class TaskCardActions(
    val onToggle: (TaskEntity, Boolean) -> Unit,
    val onClick: (TaskEntity) -> Unit,
    val onLongClick: (TaskEntity) -> Unit,
    val onDelete: (TaskEntity) -> Unit,
    val onToggleSubtask: (TaskEntity, Int) -> Unit = { _, _ -> }
)

private val FabClearance = 76.dp

/** Sections (overdue, today, tomorrow, …) as a single-column list or a two-column grid. */
@Composable
internal fun TaskListContent(
    state: TaskListState,
    isTwoColumn: Boolean,
    isFocusMode: Boolean,
    selectedTaskIds: Set<Long>,
    actions: TaskCardActions,
    listState: LazyListState,
    gridState: LazyGridState,
    onLoadMore: () -> Unit,
    onMoveOverdueToToday: () -> Unit
) {
    val isSelectionMode = selectedTaskIds.isNotEmpty()

    @Composable
    fun Card(task: TaskEntity, isGrid: Boolean, modifier: Modifier) {
        TaskItemCard(
            task = task,
            isSelected = task.id in selectedTaskIds,
            isSelectionMode = isSelectionMode,
            isGrid = isGrid,
            modifier = modifier,
            onToggleCompleted = { actions.onToggle(task, it) },
            onClick = { actions.onClick(task) },
            onLongClick = { actions.onLongClick(task) },
            onDelete = { actions.onDelete(task) },
            onToggleSubtask = { line -> actions.onToggleSubtask(task, line) }
        )
    }

    @Composable
    fun Header(section: TaskSection) {
        SectionHeader(
            kind = section.kind,
            title = if (isFocusMode) stringResource(R.string.focus_mode_banner_01) else section.kind.titleFa,
            // The overdue count is the full one, so the action says how many it will move.
            count = if (section.kind == TaskSectionKind.OVERDUE) state.overdueTasks.size else section.tasks.size,
            onMoveToToday = if (section.kind == TaskSectionKind.OVERDUE && !isSelectionMode) onMoveOverdueToToday else null
        )
    }

    if (isTwoColumn) {
        LazyVerticalGrid(
            state = gridState,
            columns = GridCells.Fixed(2),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxSize()
        ) {
            state.sections.forEach { section ->
                item(key = "header_${section.kind}", span = { GridItemSpan(maxLineSpan) }) { Box(smoothItem()) { Header(section) } }
                items(section.tasks, key = { it.id }) { Card(it, isGrid = true, modifier = smoothItem()) }
            }
            item(span = { GridItemSpan(maxLineSpan) }) { PagingFooter(state, onLoadMore, "btn_load_more_grid") }
            item(span = { GridItemSpan(maxLineSpan) }) { Spacer(modifier = Modifier.height(FabClearance)) }
        }
    } else {
        LazyColumn(
            state = listState,
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxSize()
        ) {
            state.sections.forEach { section ->
                item(key = "header_${section.kind}") { Box(smoothItem()) { Header(section) } }
                items(section.tasks, key = { it.id }) { Card(it, isGrid = false, modifier = smoothItem()) }
            }
            item { PagingFooter(state, onLoadMore, "btn_load_more_list") }
            item { Spacer(modifier = Modifier.height(FabClearance)) }
        }
    }
}

/** Section title with its count; the overdue one offers to move everything to today. */
@Composable
private fun SectionHeader(kind: TaskSectionKind, title: String, count: Int, onMoveToToday: (() -> Unit)?) {
    val color = when (kind) {
        TaskSectionKind.OVERDUE -> MaterialTheme.colorScheme.error
        TaskSectionKind.TODAY -> MaterialTheme.colorScheme.primary
        TaskSectionKind.PAST_DONE -> MaterialTheme.colorScheme.onSurfaceVariant
        else -> MaterialTheme.colorScheme.onSurface
    }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 2.dp).testTag("task_section_${kind.name.lowercase()}")
    ) {
        Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = color)
        Spacer(Modifier.width(6.dp))
        Surface(shape = RoundedCornerShape(8.dp), color = color.copy(alpha = 0.12f)) {
            Text(
                PersianText.toPersianDigits(count.toString()),
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = color,
                modifier = Modifier.padding(horizontal = 7.dp, vertical = 1.dp)
            )
        }
        Spacer(Modifier.weight(1f))
        if (onMoveToToday != null) {
            TextButton(onClick = onMoveToToday, modifier = Modifier.height(32.dp).testTag("btn_overdue_to_today")) {
                Text("انتقال همه به امروز", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
            }
        }
    }
}

/** "Loading more" row while pages remain; an "all shown" note once a long list is complete. */
@Composable
private fun PagingFooter(state: TaskListState, onLoadMore: () -> Unit, testTag: String) {
    val total = state.filteredTasks.size
    when {
        state.hasMore -> Surface(
            shape = RoundedCornerShape(12.dp),
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 8.dp)
                .clickable(onClickLabel = stringResource(R.string.task_list_content_01), onClick = onLoadMore)
                .testTag(testTag)
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                CircularProgressIndicator(strokeWidth = 2.dp, color = MaterialTheme.colorScheme.primary, modifier = Modifier.size(15.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = stringResource(R.string.task_list_content_02, state.visibleCount, total),
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }
        total > TaskListQuery.INITIAL_PAGE_SIZE -> Text(
            text = stringResource(R.string.task_list_content_03, total),
            fontSize = 11.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth().padding(vertical = 10.dp)
        )
    }
}
