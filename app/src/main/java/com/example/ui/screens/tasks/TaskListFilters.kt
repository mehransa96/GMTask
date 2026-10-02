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
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import com.example.R

@Immutable
internal data class CategoryChipItem(val name: String, val icon: ImageVector, val color: Color)

/** "All", the built-in categories, then any custom categories found in the user's tasks. */
@Composable
internal fun rememberCategoryChips(customCategories: List<String>): List<CategoryChipItem> {
    val allColor = MaterialTheme.colorScheme.primary
    return remember(customCategories, allColor) {
        // Only categories that tasks use: six empty built-in chips were noise on a new install.
        val predefined = TaskCategories.ALL_CATEGORIES
            .filter { cat -> customCategories.any { it.equals(cat.titleFa, ignoreCase = true) } }
            .map { CategoryChipItem(it.titleFa, it.icon, it.color) }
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
            }
        },
        singleLine = true,
        shape = RoundedCornerShape(12.dp),
        // heightIn(min) instead of a max height keeps the field usable at large font scales.
        modifier = modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("search_tasks_input")
    )
}



/**
 * The task list's filters in one scrolling row: status and sort as menus, then only the
 * categories that tasks use, then tags. It replaces three stacked rows (status, categories with
 * a sort toggle, tags).
 */
@Composable
internal fun TaskFilterBar(
    status: TaskStatusFilter,
    statusCounts: Map<TaskStatusFilter, Int>,
    onStatusChange: (TaskStatusFilter) -> Unit,
    sortOrder: com.example.data.TaskSortOrder,
    onSortChange: (com.example.data.TaskSortOrder) -> Unit,
    categories: List<CategoryChipItem>,
    selectedCategory: String?,
    onSelectCategory: (String) -> Unit,
    tags: List<Pair<String, Int>>,
    selectedTag: String?,
    onSelectTag: (String?) -> Unit,
    showCategoriesAndTags: Boolean,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        var statusOpen by remember { mutableStateOf(false) }
        Box {
            FilterChip(
                selected = status != TaskStatusFilter.ALL,
                onClick = { statusOpen = true },
                label = {
                    Text(
                        "${status.titleFa} (${PersianText.toPersianDigits((statusCounts[status] ?: 0).toString())})",
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Bold
                    )
                },
                trailingIcon = { Icon(Icons.Default.ArrowDropDown, contentDescription = null, modifier = Modifier.size(16.dp)) },
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.testTag("chip_status_filter")
            )
            DropdownMenu(expanded = statusOpen, onDismissRequest = { statusOpen = false }) {
                TaskStatusFilter.entries.forEach { option ->
                    DropdownMenuItem(
                        text = { Text("${option.titleFa} (${PersianText.toPersianDigits((statusCounts[option] ?: 0).toString())})") },
                        trailingIcon = if (option == status) ({ Icon(Icons.Default.Check, contentDescription = null, tint = MaterialTheme.colorScheme.primary) }) else null,
                        onClick = { statusOpen = false; onStatusChange(option) },
                        modifier = Modifier.testTag("status_option_${option.name.lowercase()}")
                    )
                }
            }
        }

        var sortOpen by remember { mutableStateOf(false) }
        Box {
            FilterChip(
                selected = sortOrder != com.example.data.TaskSortOrder.DEFAULT,
                onClick = { sortOpen = true },
                label = { Text(if (sortOrder == com.example.data.TaskSortOrder.DEFAULT) "مرتب‌سازی" else sortOrder.titleFa, fontSize = 11.5.sp) },
                leadingIcon = { Icon(Icons.Default.Sort, contentDescription = null, modifier = Modifier.size(14.dp)) },
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.testTag("chip_sort")
            )
            DropdownMenu(expanded = sortOpen, onDismissRequest = { sortOpen = false }) {
                com.example.data.TaskSortOrder.entries.forEach { option ->
                    DropdownMenuItem(
                        text = { Text(option.titleFa) },
                        trailingIcon = if (option == sortOrder) ({ Icon(Icons.Default.Check, contentDescription = null, tint = MaterialTheme.colorScheme.primary) }) else null,
                        onClick = { sortOpen = false; onSortChange(option) },
                        modifier = Modifier.testTag("sort_option_${option.name.lowercase()}")
                    )
                }
            }
        }

        if (showCategoriesAndTags && categories.size > 2) {
            VerticalDivider(modifier = Modifier.height(20.dp).padding(horizontal = 2.dp))
            categories.forEach { category ->
                val isSelected = selectedCategory == category.name
                FilterChip(
                    selected = isSelected,
                    onClick = { onSelectCategory(category.name) },
                    label = { Text(category.name, fontSize = 11.5.sp, fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal) },
                    leadingIcon = if (category.name == TaskListQuery.ALL_CATEGORIES) null else {
                        { Box(modifier = Modifier.size(8.dp).background(category.color, CircleShape)) }
                    },
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.testTag("filter_chip_${category.name}")
                )
            }
        }

        if (showCategoriesAndTags && tags.isNotEmpty()) {
            VerticalDivider(modifier = Modifier.height(20.dp).padding(horizontal = 2.dp))
            val selectedKey = selectedTag?.let(com.example.util.Tags::key)
            tags.forEach { (tag, count) ->
                val isSelected = selectedKey == com.example.util.Tags.key(tag)
                FilterChip(
                    selected = isSelected,
                    onClick = { onSelectTag(if (isSelected) null else tag) },
                    label = { Text("#$tag (${PersianText.toPersianDigits(count.toString())})", fontSize = 11.5.sp) },
                    trailingIcon = if (isSelected) ({ Icon(Icons.Default.Close, contentDescription = "حذف فیلتر", modifier = Modifier.size(14.dp)) }) else null,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.testTag("task_tag_filter_$tag")
                )
            }
        }
    }
}
