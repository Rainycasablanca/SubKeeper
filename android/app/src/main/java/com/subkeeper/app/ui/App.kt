package com.subkeeper.app.ui

import androidx.compose.animation.AnimatedContentTransitionScope.SlideDirection
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.PieChart
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.ViewAgenda
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.subkeeper.app.ui.glass.GlassMenuHost
import com.subkeeper.app.ui.glass.GlassTab
import com.subkeeper.app.ui.glass.LiquidTabBar
import com.subkeeper.app.ui.glass.TabBarHeight
import com.subkeeper.app.ui.glass.glassSource
import com.subkeeper.app.ui.glass.rememberBackdrop
import com.subkeeper.app.data.Rates
import com.subkeeper.app.util.L10n.t

val LocalNav = staticCompositionLocalOf<NavHostController> { error("no nav") }

/** Four solid squares, like SF Symbols' `square.grid.2x2.fill`; Material's GridView is hollow. */
private val SolidGrid: ImageVector by lazy {
    ImageVector.Builder("SolidGrid", 24.dp, 24.dp, 24f, 24f).apply {
        for ((x, y) in listOf(3f to 3f, 13f to 3f, 3f to 13f, 13f to 13f)) path(fill = SolidColor(Color.Black)) {
            moveTo(x + 1.8f, y); horizontalLineToRelative(4.4f); arcToRelative(1.8f, 1.8f, 0f, false, true, 1.8f, 1.8f)
            verticalLineToRelative(4.4f); arcToRelative(1.8f, 1.8f, 0f, false, true, -1.8f, 1.8f)
            horizontalLineToRelative(-4.4f); arcToRelative(1.8f, 1.8f, 0f, false, true, -1.8f, -1.8f)
            verticalLineToRelative(-4.4f); arcToRelative(1.8f, 1.8f, 0f, false, true, 1.8f, -1.8f); close()
        }
    }.build()
}

enum class Tab(val icon: ImageVector) {
    DASHBOARD(SolidGrid), SUBSCRIPTIONS(Icons.Filled.ViewAgenda),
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
        CompositionLocalProvider(LocalNav provides nav) { GlassMenuHost {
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
        } }
    }
}

@Composable
private fun MainTabs() {
    var tab by rememberSaveable { mutableStateOf(Tab.DASHBOARD) }
    @Suppress("UNUSED_VARIABLE") val revision = Rates.revision
    val backdrop = rememberBackdrop()
    val pages = rememberSaveableStateHolder()
    val margin = maxOf(WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding() + 4.dp, 16.dp)
    val background = AppTheme.palette.groupedBackground
    Box(Modifier.fillMaxSize()) {
        CompositionLocalProvider(LocalTabBarInset provides margin + TabBarHeight) {
            Box(Modifier.fillMaxSize().glassSource(backdrop)) {
                // Keeps each tab's scroll position while another one is showing.
                pages.SaveableStateProvider(tab.name) {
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
        Box(
            Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(margin + TabBarHeight + 28.dp)
                .background(Brush.verticalGradient(0f to background.copy(alpha = 0f), 0.5f to background.copy(alpha = 0.6f), 1f to background.copy(alpha = 0.92f))),
        )
        LiquidTabBar(
            Tab.entries.map { GlassTab(it.title, it.icon) }, tab.ordinal, backdrop,
            Modifier.align(Alignment.BottomCenter).padding(start = 20.dp, end = 20.dp, bottom = margin).widthIn(max = 420.dp),
        ) { tab = Tab.entries[it] }
    }
}
