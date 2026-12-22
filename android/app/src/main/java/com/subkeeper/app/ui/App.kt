package com.subkeeper.app.ui

import androidx.compose.animation.AnimatedContentTransitionScope.SlideDirection
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.PieChart
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.ViewAgenda
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.sp
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.subkeeper.app.data.Rates
import com.subkeeper.app.util.L10n.t

val LocalNav = staticCompositionLocalOf<NavHostController> { error("no nav") }

enum class Tab(val icon: ImageVector) {
    DASHBOARD(Icons.Filled.GridView), SUBSCRIPTIONS(Icons.Filled.ViewAgenda),
    CALENDAR(Icons.Filled.CalendarMonth), STATS(Icons.Filled.PieChart), SETTINGS(Icons.Filled.Settings);

    val title: String
        get() = when (this) {
            DASHBOARD -> t("总览", "Overview")
            SUBSCRIPTIONS -> t("订阅", "Subscriptions")
            CALENDAR -> t("日历", "Calendar")
            STATS -> t("统计", "Stats")
            SETTINGS -> t("设置", "Settings")
        }
}

object Routes {
    const val MAIN = "main"
    const val ADD = "add"
    const val NEW = "new"
    const val ICON = "icon"
    const val THEME = "theme"
    const val CONVERTER = "converter"
    fun detail(id: String) = "detail/$id"
    fun edit(id: String) = "edit/$id"
}

@Composable
fun SubKeeperRoot() {
    SubKeeperTheme {
        val nav = rememberNavController()
        CompositionLocalProvider(LocalNav provides nav) {
            NavHost(
                nav, Routes.MAIN,
                enterTransition = { slideIntoContainer(SlideDirection.Start, tween(280)) },
                exitTransition = { fadeOut(tween(200)) },
                popEnterTransition = { fadeIn(tween(200)) },
                popExitTransition = { slideOutOfContainer(SlideDirection.End, tween(280)) },
            ) {
                composable(Routes.MAIN) { MainTabs() }
                composable("detail/{id}") { DetailScreen(it.arguments?.getString("id") ?: "") }
                composable("edit/{id}") { EditorScreen(existingId = it.arguments?.getString("id")) }
                composable(Routes.ADD) { AddScreen() }
                composable(Routes.NEW) { EditorScreen(existingId = null) }
                composable(Routes.ICON) { IconPickerScreen() }
                composable(Routes.THEME) { ThemeColorScreen() }
                composable(Routes.CONVERTER) { ConverterScreen() }
            }
        }
    }
}

@Composable
private fun MainTabs() {
    var tab by rememberSaveable { mutableStateOf(Tab.DASHBOARD) }
    @Suppress("UNUSED_VARIABLE") val revision = Rates.revision
    Scaffold(
        containerColor = AppTheme.palette.groupedBackground,
        bottomBar = {
            NavigationBar(containerColor = AppTheme.palette.card) {
                Tab.entries.forEach { item ->
                    NavigationBarItem(
                        selected = tab == item,
                        onClick = { tab = item },
                        icon = { Icon(item.icon, null) },
                        label = { Text(item.title, fontSize = 11.sp, maxLines = 1) },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = AppTheme.accent, selectedTextColor = AppTheme.accent,
                            indicatorColor = AppTheme.accent.copy(alpha = 0.14f),
                            unselectedIconColor = AppTheme.palette.secondary, unselectedTextColor = AppTheme.palette.secondary,
                        ),
                    )
                }
            }
        },
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(bottom = padding.calculateBottomPadding())) {
            when (tab) {
                Tab.DASHBOARD -> DashboardScreen { tab = it }
                Tab.SUBSCRIPTIONS -> ListScreen()
                Tab.CALENDAR -> CalendarScreen()
                Tab.STATS -> StatsScreen()
                Tab.SETTINGS -> SettingsScreen()
            }
        }
    }
}
