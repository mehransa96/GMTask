package com.example.ui.components

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Label
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.calendar.PersianText
import com.example.util.Tags

/**
 * Tag filter shared by the task list and the notes screen: "all" followed by every tag in use
 * with its count (most used first). Tapping the selected tag clears the filter. Shows nothing
 * when no item has a tag.
 */
@Composable
fun TagFilterRow(
    tags: List<Pair<String, Int>>,
    selected: String?,
    onSelect: (String?) -> Unit,
    modifier: Modifier = Modifier,
    testTagPrefix: String = "tag_filter"
) {
    if (tags.isEmpty()) return
    val selectedKey = selected?.let(Tags::key)
    Row(
        modifier = modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        FilterChip(
            selected = selected == null,
            onClick = { onSelect(null) },
            label = { Text("همه برچسب‌ها", fontSize = 11.5.sp, fontWeight = if (selected == null) FontWeight.Bold else FontWeight.Normal) },
            leadingIcon = { Icon(Icons.AutoMirrored.Outlined.Label, contentDescription = null, modifier = Modifier.size(14.dp)) },
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier.testTag("${testTagPrefix}_all")
        )
        tags.forEach { (tag, count) ->
            val isSelected = selectedKey == Tags.key(tag)
            FilterChip(
                selected = isSelected,
                onClick = { onSelect(if (isSelected) null else tag) },
                label = {
                    Text(
                        "#$tag (${PersianText.toPersianDigits(count.toString())})",
                        fontSize = 11.5.sp,
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                    )
                },
                trailingIcon = if (isSelected) ({ Icon(Icons.Default.Close, contentDescription = "حذف فیلتر", modifier = Modifier.size(14.dp)) }) else null,
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.testTag("${testTagPrefix}_$tag")
            )
        }
    }
}

/**
 * Tag input for the editors: a text field ("کاری، ایده") plus one-tap suggestions from the tags
 * already in use that the item does not carry yet.
 */
@Composable
fun TagInputField(
    value: String,
    onValueChange: (String) -> Unit,
    suggestions: List<String>,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier) {
        OutlinedTextField(
            value = value,
            onValueChange = onValueChange,
            label = { Text("برچسب‌ها") },
            placeholder = { Text("مثلاً: پروژه، فوری", color = MaterialTheme.colorScheme.onSurfaceVariant) },
            leadingIcon = { Icon(Icons.AutoMirrored.Outlined.Label, contentDescription = null, modifier = Modifier.size(18.dp)) },
            singleLine = true,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth().testTag("tag_input")
        )
        val current = Tags.parse(value).map(Tags::key).toSet()
        val remaining = suggestions.filter { Tags.key(it) !in current }.take(12)
        if (remaining.isNotEmpty()) {
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                remaining.forEach { tag ->
                    FilterChip(
                        selected = false,
                        onClick = { onValueChange(Tags.format(Tags.parse(value) + tag)) },
                        label = { Text("+ #$tag", fontSize = 11.sp) },
                        shape = RoundedCornerShape(10.dp)
                    )
                }
            }
        }
    }
}
