package com.subkeeper.app

import android.view.WindowInsets
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeUp
import com.github.takahirom.roborazzi.captureRoboImage
import com.subkeeper.app.data.SampleData
import com.subkeeper.app.data.Settings
import com.subkeeper.app.data.Subscription
import com.subkeeper.app.data.SubscriptionStore
import com.subkeeper.app.ui.Artwork
import com.subkeeper.app.ui.SubKeeperTheme
import com.subkeeper.app.ui.glass.OverlayHost
import com.subkeeper.app.ui.home.HomeScreen
import com.subkeeper.app.util.AppLanguage
import org.junit.Rule
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Renders the app with sample data. Run `./gradlew recordRoborazziDebug`; images land in app/build/outputs/roborazzi. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w411dp-h891dp-xxhdpi")
abstract class Screens {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    protected fun start(language: AppLanguage = AppLanguage.ZH_HANS, list: List<Subscription> = SampleData.make(), opens: Boolean = false) {
        Artwork.loadsAtOnce = true
        Settings.updateLanguage(language)
        SubscriptionStore.replaceAll(list)
        compose.mainClock.autoAdvance = false
        compose.setContent { SubKeeperTheme { OverlayHost { HomeScreen(opens) { } } } }
        // A real phone has a clock and a gesture bar.
        val density = compose.activity.resources.displayMetrics.density
        val insets = WindowInsets.Builder()
            .setInsets(WindowInsets.Type.statusBars(), android.graphics.Insets.of(0, (36 * density).toInt(), 0, 0))
            .setInsets(WindowInsets.Type.navigationBars(), android.graphics.Insets.of(0, 0, 0, (16 * density).toInt())).build()
        compose.runOnUiThread { compose.activity.window.decorView.dispatchApplyWindowInsets(insets) }
        if (!opens) pass(2600)
    }

    protected fun pass(ms: Long) { compose.mainClock.advanceTimeBy(ms); compose.waitForIdle() }
    protected fun shoot(name: String) = compose.onRoot().captureRoboImage("build/outputs/roborazzi/$name.png")
    protected fun node(label: String, index: Int = 0) = compose.onAllNodes(hasContentDescription(label, substring = true) or hasText(label))[index]
    protected fun tap(label: String, index: Int = 0, then: Long = 1600) {
        node(label, index).performClick()
        pass(then)
    }

    protected fun replace(list: List<Subscription>) { compose.runOnUiThread { SubscriptionStore.replaceAll(list) }; compose.waitForIdle(); pass(2500) }
    protected fun scroll() { compose.onRoot().performTouchInput { swipeUp(height * 0.75f, height * 0.12f, 300) }; pass(1500) }

    protected fun pages(prefix: String, calendar: String, subscriptions: String) {
        shoot("$prefix-1-overview")
        tap(calendar)
        shoot("$prefix-2-calendar")
        tap(subscriptions)
        shoot("$prefix-3-subscriptions")
        scroll()
        shoot("$prefix-4-subscriptions-bottom")
    }

    /** Takes a picture after each of these waits. */
    protected fun film(name: String, vararg steps: Long) { for (step in steps) { pass(step); shoot("%s-%02d-%s".format(film, frame++, name)) } }
    protected var film = ""
    private var frame = 0
}
