package com.example.ui.navigation

import com.example.ui.theme.surfaceDepth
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
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import com.example.ui.theme.AppTheme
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
    val glass = AppTheme.glass
    if (glass.enabled || glass.family.hasDepth) {
        // The floating bar follows the material of the cards and keeps the system insets.
        val shape = if (glass.family.hasDepth) glass.panelShape(26.dp) else RoundedCornerShape(30.dp)
        Box(
            Modifier
                .fillMaxWidth()
                .windowInsetsPadding(WindowInsets.navigationBars)
                .padding(start = 14.dp, end = 14.dp, top = 4.dp, bottom = 10.dp)
        ) {
            val rim = glass.rim
            NavigationBar(
                containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                tonalElevation = 0.dp,
                windowInsets = WindowInsets(0, 0, 0, 0),
                modifier = Modifier
                    .surfaceDepth(glass, shape, emphasized = true)
                    .clip(shape)
                    .then(if (rim != null) Modifier.border(rim, shape) else Modifier)
            ) { TabItems(selectedTab, todayPendingCount, onSelectTab) }
        }
    } else {
        NavigationBar(containerColor = MaterialTheme.colorScheme.surfaceContainerLow, tonalElevation = 0.dp) {
            TabItems(selectedTab, todayPendingCount, onSelectTab)
        }
    }
}

@Composable
private fun androidx.compose.foundation.layout.RowScope.TabItems(
    selectedTab: MainTab?,
    todayPendingCount: Int,
    onSelectTab: (MainTab) -> Unit
) {
    val haptic = LocalHapticFeedback.current
    val scheme = MaterialTheme.colorScheme
    val glass = AppTheme.glass
    // On glass, unselected icons are drawn at the theme's inactive-icon opacity (76% light, 70%
    // dark); their labels stay fully opaque so the text keeps 4.5:1.
    val itemColors = NavigationBarItemDefaults.colors(
        selectedIconColor = scheme.onPrimaryContainer,
        selectedTextColor = scheme.primary,
        indicatorColor = scheme.primaryContainer,
        unselectedIconColor = glass.inactiveIcon(scheme.onSurfaceVariant),
        unselectedTextColor = scheme.onSurfaceVariant
    )
    listOf(MainTab.TASKS, MainTab.CALENDAR, MainTab.NOTES, MainTab.AI_PLANNER).forEach { tab ->
        val isSelected = selectedTab == tab
        val iconScale by animateFloatAsState(
            targetValue = if (isSelected) 1.08f else 1.0f,
            animationSpec = spring(dampingRatio = 0.8f, stiffness = Spring.StiffnessMediumLow),
            label = "navIconScale_${tab.name}"
        )
        NavigationBarItem(
            colors = itemColors,
            selected = isSelected,
            onClick = {
                if (isSelected) return@NavigationBarItem
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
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
                                    Text(PersianText.toPersianDigits(if (count > 99) "99+" else count.toString()))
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
