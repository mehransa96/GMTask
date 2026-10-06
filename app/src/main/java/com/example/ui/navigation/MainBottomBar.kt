package com.example.ui.navigation

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.calendar.PersianText
import com.example.ui.MainTab

/**
 * Bottom navigation. [selectedTab] is null on full screens (settings, task manager), where no
 * tab is highlighted.
 */
@Composable
fun MainBottomBar(
    selectedTab: MainTab?,
    todayPendingCount: Int,
    onSelectTab: (MainTab) -> Unit
) {
    val haptic = LocalHapticFeedback.current
    NavigationBar(containerColor = MaterialTheme.colorScheme.surfaceContainerLow, tonalElevation = 0.dp) {
        MainTab.entries.forEach { tab ->
            val isSelected = selectedTab == tab
            val iconScale by animateFloatAsState(
                targetValue = if (isSelected) 1.08f else 1.0f,
                animationSpec = spring(dampingRatio = 0.8f, stiffness = Spring.StiffnessMediumLow),
                label = "navIconScale_${tab.name}"
            )
            NavigationBarItem(
                selected = isSelected,
                onClick = {
                    if (!isSelected) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onSelectTab(tab)
                },
                icon = {
                    BadgedBox(
                        badge = {
                            if (tab == MainTab.TASKS && todayPendingCount > 0) {
                                Badge(
                                    containerColor = MaterialTheme.colorScheme.primary,
                                    contentColor = MaterialTheme.colorScheme.onPrimary
                                ) {
                                    AnimatedContent(
                                        targetState = todayPendingCount,
                                        transitionSpec = {
                                            (slideInVertically(androidx.compose.animation.core.tween(com.example.ui.util.Motion.MEDIUM, easing = com.example.ui.util.MotionPhysics.EmphasizedDecelerate)) { it / 2 } + fadeIn(androidx.compose.animation.core.tween(com.example.ui.util.Motion.MEDIUM)))
                                                .togetherWith(slideOutVertically(androidx.compose.animation.core.tween(com.example.ui.util.Motion.SHORT)) { -it / 2 } + fadeOut(androidx.compose.animation.core.tween(com.example.ui.util.Motion.SHORT)))
                                        },
                                        label = "badgeCounter"
                                    ) { count ->
                                        Text(PersianText.toPersianDigits(count.toString()))
                                    }
                                }
                            }
                        }
                    ) {
                        Icon(
                            imageVector = if (isSelected) tab.selectedIcon else tab.unselectedIcon,
                            contentDescription = null, // the label below names the tab
                            modifier = Modifier.graphicsLayer {
                                scaleX = iconScale
                                scaleY = iconScale
                            }
                        )
                    }
                },
                label = {
                    Text(
                        text = tab.title,
                        fontSize = 12.sp,
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                        maxLines = 1
                    )
                }
            )
        }
    }
}
