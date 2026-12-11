package com.example.desktop.ui

import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.calendar.JalaliDate
import com.example.calendar.PersianText
import com.example.data.TaskCategories
import com.example.data.TaskEntity
import com.example.data.TaskPriority

fun fa(n: Int): String = PersianText.toPersianDigits(n.toString())
fun fa(s: String): String = PersianText.toPersianDigits(s)

/** "امروز", "فردا", "دیروز" or the full Jalali date. */
fun relativeDateLabel(date: JalaliDate?, today: JalaliDate): String = when (date) {
    null -> ""
    today -> "امروز"
    today.plusDays(1) -> "فردا"
    today.plusDays(-1) -> "دیروز"
    else -> fa(date.formatDetailed())
}

/**
 * Priority in the theme's own colours (as on Android): urgent in error red, high in the accent,
 * medium in the muted accent, low in outline grey — one accent family per screen.
 */
@Composable
@ReadOnlyComposable
fun priorityColor(p: TaskPriority): Color = when (p) {
    TaskPriority.URGENT -> MaterialTheme.colorScheme.error
    TaskPriority.HIGH -> MaterialTheme.colorScheme.primary
    TaskPriority.MEDIUM -> MaterialTheme.colorScheme.secondary
    TaskPriority.LOW -> MaterialTheme.colorScheme.outline
}

/** Categories share the accent; per-category rainbow colours were dropped for a calmer list. */
@Composable
@ReadOnlyComposable
@Suppress("UnusedReceiverParameter")
fun TaskEntity.categoryColor(): Color = MaterialTheme.colorScheme.primary

fun isOverdue(task: TaskEntity, today: JalaliDate): Boolean {
    if (task.isCompleted) return false
    val due = JalaliDate.parse(task.dueDateJalali) ?: return false
    return due.toEpochDay() < today.toEpochDay()
}

@Composable
fun PriorityBadge(priority: TaskPriority, modifier: Modifier = Modifier) {
    val color = priorityColor(priority)
    Text(
        priority.titleFa,
        style = MaterialTheme.typography.labelSmall,
        color = color,
        modifier = modifier
            .background(color.copy(alpha = 0.12f), RoundedCornerShape(6.dp))
            .padding(horizontal = 8.dp, vertical = 2.dp)
    )
}

@Composable
fun MetaChip(text: String, icon: ImageVector? = null, color: Color = MaterialTheme.colorScheme.onSurfaceVariant) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        modifier = Modifier
            .background(MaterialTheme.colorScheme.surfaceContainerHigh, RoundedCornerShape(6.dp))
            .padding(horizontal = 8.dp, vertical = 2.dp)
    ) {
        if (icon != null) Icon(icon, contentDescription = null, tint = color, modifier = Modifier.size(14.dp))
        Text(text, style = MaterialTheme.typography.labelSmall, color = color)
    }
}

@Composable
fun ColorDot(color: Color, size: Int = 10) {
    Box(Modifier.size(size.dp).background(color, CircleShape))
}

/** A titled surface card used across desktop screens. */
@Composable
fun SectionCard(title: String? = null, modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        // Flat quiet surface, no outline: cards read by tone, not by borders.
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        // Liquid Glass presets light the rim; opaque presets have none.
        border = com.example.ui.theme.LocalGlassStyle.current.rim,
        modifier = modifier
    ) {
        Column(Modifier.padding(20.dp)) {
            if (title != null) {
                Text(title, style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(12.dp))
            }
            content()
        }
    }
}

@Composable
fun EmptyState(icon: ImageVector, title: String, subtitle: String, modifier: Modifier = Modifier) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
        modifier = modifier.fillMaxSize().padding(32.dp)
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.size(72.dp).background(MaterialTheme.colorScheme.primaryContainer, CircleShape)
        ) {
            Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.onPrimaryContainer, modifier = Modifier.size(36.dp))
        }
        Spacer(Modifier.height(16.dp))
        Text(title, style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
        Spacer(Modifier.height(6.dp))
        Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
    }
}

@Composable
fun ScreenHeader(title: String, subtitle: String? = null, actions: @Composable () -> Unit = {}) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().padding(horizontal = 28.dp, vertical = 20.dp)) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            if (subtitle != null) Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) { actions() }
    }
}
