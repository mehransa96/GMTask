package com.example.ui.screens.tasks

import com.example.calendar.PersianText

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Label
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Sort
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.TaskCategories
import com.example.ui.TaskListQuery
import com.example.ui.TaskStatusFilter
import com.example.ui.theme.CategoryGeneral
import com.example.ui.util.pressScaleEffect
import androidx.compose.ui.res.stringResource
import com.example.R

@Immutable
internal data class CategoryChipItem(val name: String, val icon: ImageVector, val color: Color)

/** "All", the built-in categories, then any custom categories found in the user's tasks. */
@Composable
internal fun rememberCategoryChips(customCategories: List<String>): List<CategoryChipItem> {
    val allColor = MaterialTheme.colorScheme.primary
    return remember(customCategories, allColor) {
        val predefined = TaskCategories.ALL_CATEGORIES.map { CategoryChipItem(it.titleFa, it.icon, it.color) }
        val custom = customCategories
            .filter { name -> predefined.none { it.name.equals(name, ignoreCase = true) } }
            .map { CategoryChipItem(it, Icons.Default.Label, CategoryGeneral) }
        listOf(CategoryChipItem(TaskListQuery.ALL_CATEGORIES, Icons.Default.Apps, allColor)) + predefined + custom
    }
}

@Composable
internal fun TaskSearchField(
    query: String,
    onQueryChange: (String) -> Unit,
    onVoiceInput: () -> Unit,
    modifier: Modifier = Modifier
) {
    OutlinedTextField(
        value = query,
        onValueChange = onQueryChange,
        placeholder = { Text(stringResource(R.string.task_list_filters_01), fontSize = 13.sp) },
        leadingIcon = {
            Icon(
                Icons.Default.Search,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(18.dp)
            )
        },
        trailingIcon = {
            if (query.isNotEmpty()) {
                IconButton(onClick = { onQueryChange("") }) {
                    Icon(Icons.Default.Clear, contentDescription = stringResource(R.string.notes_view_10), modifier = Modifier.size(16.dp))
                }
            } else {
                IconButton(onClick = onVoiceInput, modifier = Modifier.testTag("search_mic_btn")) {
                    Icon(
                        Icons.Default.Mic,
                        contentDescription = stringResource(R.string.task_list_filters_02),
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        },
        singleLine = true,
        shape = RoundedCornerShape(12.dp),
        // heightIn(min) instead of a max height keeps the field usable at large font scales.
        modifier = modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("search_tasks_input")
    )
}

/** همه / در انتظار / انجام‌شده, each with its count. */
@Composable
internal fun TaskStatusFilterRow(
    selected: TaskStatusFilter,
    counts: Map<TaskStatusFilter, Int>,
    onSelect: (TaskStatusFilter) -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        TaskStatusFilter.entries.forEach { status ->
            val isSelected = selected == status
            val weight = if (isSelected) FontWeight.Bold else FontWeight.Normal
            FilterChip(
                selected = isSelected,
                onClick = { onSelect(status) },
                label = {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(text = status.titleFa, fontSize = 11.5.sp, fontWeight = weight)
                        AnimatedContent(
                            targetState = counts[status] ?: 0,
                            transitionSpec = {
                                slideInVertically { it / 2 } + fadeIn() togetherWith slideOutVertically { -it / 2 } + fadeOut()
                            },
                            label = "statusCount_${status.name}"
                        ) { count ->
                            Text(text = "(${PersianText.toPersianDigits(count.toString())})", fontSize = 11.sp, fontWeight = weight)
                        }
                    }
                },
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.weight(1f).pressScaleEffect(0.96f)
            )
        }
    }
}

/** Sort-by-category toggle followed by category chips with today's counts. */
@Composable
internal fun CategoryFilterRow(
    categories: List<CategoryChipItem>,
    selectedCategory: String?,
    todayCounts: Map<String, Int>,
    isSortedByCategory: Boolean,
    onToggleSortByCategory: () -> Unit,
    onSelectCategory: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        FilterChip(
            selected = isSortedByCategory,
            onClick = onToggleSortByCategory,
            label = {
                Text(
                    text = if (isSortedByCategory) stringResource(R.string.task_list_filters_03) else stringResource(R.string.task_list_filters_04),
                    fontSize = 11.5.sp,
                    fontWeight = if (isSortedByCategory) FontWeight.Bold else FontWeight.Normal
                )
            },
            leadingIcon = {
                Icon(
                    imageVector = Icons.Default.Sort,
                    contentDescription = null,
                    modifier = Modifier.size(14.dp),
                    tint = if (isSortedByCategory) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                )
            },
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier.pressScaleEffect(0.96f).testTag("sort_by_category_chip")
        )

        VerticalDivider(modifier = Modifier.height(20.dp).padding(horizontal = 2.dp))

        categories.forEach { category ->
            val isSelected = selectedCategory == category.name
            FilterChip(
                selected = isSelected,
                onClick = { onSelectCategory(category.name) },
                label = {
                    Text(
                        text = "${category.name} (${PersianText.toPersianDigits((todayCounts[category.name] ?: 0).toString())})",
                        fontSize = 11.5.sp,
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
                    )
                },
                leadingIcon = {
                    if (category.name == TaskListQuery.ALL_CATEGORIES) {
                        Icon(
                            imageVector = category.icon,
                            contentDescription = null,
                            modifier = Modifier.size(14.dp),
                            tint = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        Box(modifier = Modifier.size(8.dp).background(category.color, CircleShape))
                    }
                },
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.pressScaleEffect(0.96f).testTag("filter_chip_${category.name}")
            )
        }
    }
}
