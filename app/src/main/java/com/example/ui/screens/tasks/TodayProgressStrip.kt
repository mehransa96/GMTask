package com.example.ui.screens.tasks

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.calendar.PersianText

/**
 * "امروز ۲ از ۵" with a thin bar, under the search field; hidden on a day without tasks.
 */
@Composable
internal fun TodayProgressStrip(done: Int, total: Int, modifier: Modifier = Modifier) {
    if (total == 0) return
    val progress by animateFloatAsState(done.toFloat() / total, label = "todayProgress")
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 2.dp).testTag("today_progress")
    ) {
        Text(
            text = PersianText.toPersianDigits(if (done == total) "امروز همه $total کار انجام شد" else "امروز $done از $total"),
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            color = if (done == total) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.width(10.dp))
        LinearProgressIndicator(
            progress = { progress },
            color = MaterialTheme.colorScheme.primary,
            trackColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            drawStopIndicator = {},
            gapSize = 0.dp,
            modifier = Modifier.weight(1f).height(4.dp).clip(RoundedCornerShape(2.dp))
        )
    }
}
