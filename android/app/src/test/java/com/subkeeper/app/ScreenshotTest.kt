package com.subkeeper.app

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import com.github.takahirom.roborazzi.captureRoboImage
import com.subkeeper.app.data.SampleData
import com.subkeeper.app.data.Settings
import com.subkeeper.app.data.SubscriptionStore
import com.subkeeper.app.ui.SubKeeperRoot
import com.subkeeper.app.util.AppLanguage
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Renders each tab with sample data. Run `./gradlew recordRoborazziDebug`; images land in app/build/outputs/roborazzi. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w411dp-h891dp-xxhdpi")
class ScreenshotTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    private fun shoot(language: AppLanguage, vararg tabs: Pair<String, String>) {
        Settings.updateLanguage(language)
        SubscriptionStore.replaceAll(SampleData.make())
        compose.setContent { SubKeeperRoot() }
        compose.waitForIdle()
        for ((label, file) in tabs) {
            if (label.isNotEmpty()) compose.onAllNodesWithText(label)[0].performClick()
            compose.waitForIdle()
            compose.onRoot().captureRoboImage("build/outputs/roborazzi/$file.png")
        }
    }

    @Test fun chinese() = shoot(
        AppLanguage.ZH_HANS,
        "" to "zh-1-dashboard", "订阅" to "zh-2-subscriptions", "日历" to "zh-3-calendar", "统计" to "zh-4-stats", "设置" to "zh-5-settings",
    )

    @Test fun addScreen() {
        Settings.updateLanguage(AppLanguage.ZH_HANS)
        SubscriptionStore.replaceAll(SampleData.make())
        compose.setContent { SubKeeperRoot() }
        compose.waitForIdle()
        compose.onAllNodesWithText("Netflix")[0].performClick()
        compose.waitForIdle()
        compose.onRoot().captureRoboImage("build/outputs/roborazzi/zh-6-detail.png")
    }

    @Test fun addAndEdit() {
        Settings.updateLanguage(AppLanguage.ZH_HANS)
        SubscriptionStore.replaceAll(SampleData.make())
        compose.setContent { SubKeeperRoot() }
        compose.waitForIdle()
        compose.onAllNodesWithContentDescription("添加订阅")[0].performClick()
        compose.waitForIdle()
        compose.onRoot().captureRoboImage("build/outputs/roborazzi/zh-7-add.png")
        compose.onAllNodesWithText("Netflix")[0].performClick()
        compose.waitForIdle()
        compose.onRoot().captureRoboImage("build/outputs/roborazzi/zh-8-editor.png")
    }

    @Test fun english() = shoot(AppLanguage.ENGLISH, "" to "en-1-dashboard", "Stats" to "en-4-stats")
}
