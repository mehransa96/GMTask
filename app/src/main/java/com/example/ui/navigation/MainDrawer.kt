package com.example.ui.navigation

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.navigation.NavHostController
import com.example.ui.MainTab
import kotlinx.coroutines.launch

enum class PreferencesPage(val route: String, val title: String) {
    ACCOUNT("account", "حساب و همگام‌سازی"),
    DATA("backup", "پشتیبان‌گیری و امنیت"),
    ALL(AppRoute.SETTINGS, "تنظیمات")
}

private val OpenMenu = staticCompositionLocalOf<() -> Unit> { {} }

@Composable
internal fun MenuButton() {
    IconButton(onClick = OpenMenu.current, modifier = Modifier.testTag("open_main_menu")) {
        Icon(Icons.Outlined.Menu, contentDescription = "باز کردن منوی اصلی")
    }
}

@Composable
internal fun MainDrawer(
    controller: NavHostController,
    route: String?,
    count: Int,
    content: @Composable () -> Unit
) {
    val drawer = rememberDrawerState(DrawerValue.Closed)
    val scope = rememberCoroutineScope()
    val focus = LocalFocusManager.current
    val colors = MaterialTheme.colorScheme
    fun closeThen(action: () -> Unit) {
        scope.launch {
            drawer.close()
            if (drawer.isClosed) action()
        }
    }
    val open: () -> Unit = remember(scope, drawer, focus) {
        {
            focus.clearFocus()
            scope.launch { drawer.open() }
            Unit
        }
    }
    CompositionLocalProvider(OpenMenu provides open) {
        ModalNavigationDrawer(
            drawerState = drawer,
            gesturesEnabled = drawer.isOpen,
            drawerContent = {
                ModalDrawerSheet(
                    drawerShape = RoundedCornerShape(topEnd = 28.dp, bottomEnd = 28.dp),
                    drawerContainerColor = colors.surface
                ) {
                    Column(Modifier.fillMaxHeight().verticalScroll(rememberScrollState()).padding(12.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(onClick = { closeThen {} }) {
                                Icon(Icons.Outlined.Close, "بستن منو")
                            }
                            Text("GMTask", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                        }
                        Surface(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 16.dp),
                            shape = RoundedCornerShape(20.dp),
                            color = colors.primaryContainer,
                            onClick = { closeThen { controller.navigateToTab(MainTab.TASKS) } }
                        ) {
                            Row(Modifier.padding(18.dp), verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Outlined.CheckCircle, null)
                                Spacer(Modifier.width(12.dp))
                                Text(if (count == 0) "برای امروز کاری نمانده" else
                                    com.example.calendar.PersianText.toPersianDigits("$count کار باقی‌مانده برای امروز"),
                                    style = MaterialTheme.typography.titleSmall)
                            }
                        }
                        NavigationDrawerItem(
                            label = { Text("گزارش عملکرد") },
                            icon = { Icon(Icons.Outlined.BarChart, null) },
                            selected = route == AppRoute.REPORT,
                            modifier = Modifier.testTag("drawer_report"),
                            onClick = { closeThen {
                                controller.navigate(AppRoute.REPORT) { launchSingleTop = true }
                            } }
                        )
                        HorizontalDivider(Modifier.padding(12.dp))
                        PreferencesPage.entries.forEach { page ->
                            val icon = when (page) {
                                PreferencesPage.ACCOUNT -> Icons.Outlined.AccountCircle
                                PreferencesPage.DATA -> Icons.Outlined.Lock
                                PreferencesPage.ALL -> Icons.Outlined.Settings
                            }
                            NavigationDrawerItem(
                                label = { Text(page.title) },
                                icon = { Icon(icon, null) },
                                selected = route == page.route,
                                modifier = Modifier.testTag(if (page == PreferencesPage.ALL) "btn_open_settings" else "drawer_${page.route}"),
                                onClick = { closeThen {
                                    controller.navigate(page.route) { launchSingleTop = true }
                                } }
                            )
                        }
                    }
                }
            }
        ) {
            content()
            BackHandler(drawer.isOpen) { closeThen {} }
        }
    }
}
