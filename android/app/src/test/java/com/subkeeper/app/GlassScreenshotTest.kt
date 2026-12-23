package com.subkeeper.app

import androidx.activity.ComponentActivity
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeUp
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

/** The states of the glass that only exist while someone is touching it. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w411dp-h891dp-xxhdpi")
class GlassScreenshotTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    private fun start() {
        Settings.updateLanguage(AppLanguage.ZH_HANS)
        SubscriptionStore.replaceAll(SampleData.make())
        compose.setContent { SubKeeperRoot() }
        compose.waitForIdle()
    }

    private fun shoot(name: String) = compose.onRoot().captureRoboImage("build/outputs/roborazzi/$name.png")

    @Test fun scrolledUnderGlass() {
        start()
        compose.onRoot().performTouchInput { swipeUp(startY = height * 0.7f, endY = height * 0.45f, durationMillis = 600) }
        compose.waitForIdle()
        shoot("glass-1-scrolled")
    }

    @Test fun droplet() {
        start()
        compose.mainClock.autoAdvance = false
        val y = compose.activity.window.decorView.height - 48 * 3f
        compose.onRoot().performTouchInput { down(Offset(width * 0.2f, y)) }
        compose.mainClock.advanceTimeBy(200)
        compose.onRoot().performTouchInput { moveTo(Offset(width * 0.5f, y)) }
        compose.mainClock.advanceTimeBy(600)
        shoot("glass-2-droplet")
    }

    @Test fun menu() {
        start()
        compose.onAllNodesWithText("订阅")[0].performClick()
        compose.waitForIdle()
        compose.onAllNodesWithContentDescription("排序")[0].performClick()
        compose.waitForIdle()
        shoot("glass-3-menu")
    }

    @Test @Config(qualifiers = "+night") fun dark() {
        start()
        shoot("glass-4-dark")
    }
}
