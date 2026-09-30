package com.example.ui.components

import com.example.ui.theme.AppTheme
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.res.stringResource
import com.example.R

/**
 * Premium Brand Tag displaying the app creator identity.
 */
@Composable
fun CreatorTagBadge(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.08f),
        border = BorderStroke(0.7.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)),
        modifier = modifier
            .then(
                if (onClick != null) Modifier.clickable { onClick() } else Modifier
            )
            .testTag("tag_created_by_mehran_sabzali")
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(3.dp),
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
        ) {
            Icon(
                imageVector = Icons.Default.Verified,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(11.dp)
            )
            Text(
                text = "Created by Mehran Sabzali",
                style = MaterialTheme.typography.labelSmall,
                fontSize = 9.5.sp,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.primary,
                letterSpacing = 0.1.sp
            )
        }
    }
}

/**
 * Top App Brand Header for GMTask.
 * Displays the clean app title with 'Created by Mehran Sabzali' positioned directly beneath.
 */
@Composable
fun GMTaskBrandHeader(
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    holidayTitle: String? = null,
    isFriday: Boolean = false,
    onBrandClick: (() -> Unit)? = null
) {
    val holidayColor = AppTheme.status.holiday

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
        modifier = modifier
            .fillMaxWidth()
            .clickable(enabled = onBrandClick != null) { onBrandClick?.invoke() }
    ) {
        // App Title Row
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
            modifier = Modifier.testTag("app_brand_header")
        ) {
            // GM Icon Logo
            Surface(
                shape = RoundedCornerShape(6.dp),
                color = MaterialTheme.colorScheme.primary,
                shadowElevation = 1.dp,
                modifier = Modifier.size(18.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text(
                        text = "GM",
                        fontSize = 9.5.sp,
                        fontWeight = FontWeight.Black,
                        color = MaterialTheme.colorScheme.onPrimary
                    )
                }
            }

            Spacer(modifier = Modifier.width(5.dp))

            Text(
                text = "GMTask",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.ExtraBold,
                fontSize = 15.sp,
                letterSpacing = 0.3.sp,
                color = MaterialTheme.colorScheme.onSurface
            )
        }

        // Subtitle text: 'Created by Mehran Sabzali' in small, refined font
        Text(
            text = "Created by Mehran Sabzali",
            style = MaterialTheme.typography.labelSmall,
            fontSize = 10.sp,
            fontWeight = FontWeight.Medium,
            color = MaterialTheme.colorScheme.primary,
            letterSpacing = 0.15.sp,
            maxLines = 1,
            softWrap = false,
            modifier = Modifier
                .padding(top = 1.dp)
                .testTag("brand_created_by_subtitle")
        )

        // Date & Holiday Row
        if (subtitle != null || holidayTitle != null || isFriday) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier.padding(top = 1.5.dp)
            ) {
                if (subtitle != null) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.labelSmall,
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1
                    )
                }

                if (holidayTitle != null) {
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = holidayColor.copy(alpha = 0.12f),
                        border = BorderStroke(0.5.dp, holidayColor.copy(alpha = 0.35f))
                    ) {
                        Text(
                            text = stringResource(R.string.g_m_task_brand_header_02, holidayTitle),
                            fontSize = 8.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = holidayColor,
                            modifier = Modifier.padding(horizontal = 4.dp, vertical = 0.5.dp)
                        )
                    }
                } else if (isFriday) {
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = holidayColor.copy(alpha = 0.12f),
                        border = BorderStroke(0.5.dp, holidayColor.copy(alpha = 0.35f))
                    ) {
                        Text(
                            text = stringResource(R.string.g_m_task_brand_header_01),
                            fontSize = 8.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = holidayColor,
                            modifier = Modifier.padding(horizontal = 4.dp, vertical = 0.5.dp)
                        )
                    }
                }
            }
        }
    }
}
