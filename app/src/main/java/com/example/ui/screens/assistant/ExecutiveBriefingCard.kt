package com.example.ui.screens.assistant

import com.example.calendar.PersianText

import androidx.compose.ui.res.stringResource
import com.example.R

import android.app.TimePickerDialog
import android.widget.Toast
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ai.AiTaskSuggestion
import com.example.ai.AssistantChatMessage
import com.example.ai.ChatRole
import com.example.ai.GeminiAiAssistant
import com.example.calendar.JalaliCalendar
import com.example.calendar.JalaliDate
import com.example.data.RecentVoiceCommand
import com.example.data.TaskEntity
import com.example.data.TaskPriority
import com.example.data.AiProviderType
import com.example.ui.AssistantViewModel
import com.example.ui.TaskViewModel
import com.example.ui.components.*
import com.example.ui.theme.*
import com.example.ui.util.*
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import com.example.ui.screens.SecretaryTab

/**
 * Top Executive Briefing Card summarizing current day status and encouragement.
 */
@Composable
internal fun ExecutiveBriefingCard(
    briefing: com.example.ai.ExecutiveBriefing,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = briefing.greeting,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.weight(1f).padding(end = 8.dp)
                )
                Text(
                    text = PersianText.toPersianDigits(briefing.productivityScoreText),
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                    maxLines = 1
                )
            }

            Spacer(modifier = Modifier.height(4.dp))

            // Motivational quote / nudge
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Default.Lightbulb,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = briefing.motivationalQuote,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    lineHeight = 18.sp
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Stat pills
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                StatBadge(
                    label = stringResource(R.string.task_crud_screen_10),
                    count = briefing.pendingCount,
                    containerColor = MaterialTheme.colorScheme.surface,
                    modifier = Modifier.weight(1f)
                )
                StatBadge(
                    label = stringResource(R.string.executive_briefing_card_01),
                    count = briefing.highPriorityCount,
                    containerColor = if (briefing.highPriorityCount > 0) UrgentRed.copy(alpha = 0.15f) else MaterialTheme.colorScheme.surface,
                    textColor = if (briefing.highPriorityCount > 0) UrgentRed else MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f)
                )
                StatBadge(
                    label = stringResource(R.string.heatmap_cards_12),
                    count = briefing.completedCount,
                    containerColor = if (briefing.completedCount > 0) LowEmerald.copy(alpha = 0.15f) else MaterialTheme.colorScheme.surface,
                    textColor = if (briefing.completedCount > 0) LowEmerald else MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f)
                )
                if (briefing.overdueCount > 0) {
                    StatBadge(
                        label = stringResource(R.string.task_crud_screen_12),
                        count = briefing.overdueCount,
                        containerColor = HighOrange.copy(alpha = 0.15f),
                        textColor = HighOrange,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}

@Composable
private fun StatBadge(
    label: String,
    count: Int,
    containerColor: Color,
    textColor: Color = MaterialTheme.colorScheme.onSurface,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = containerColor,
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(vertical = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = PersianText.toPersianDigits(count.toString()),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = textColor
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                fontSize = 9.sp,
                color = textColor.copy(alpha = 0.8f)
            )
        }
    }
}
