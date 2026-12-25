package com.subkeeper.app

import androidx.activity.ComponentActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.unit.dp
import com.github.takahirom.roborazzi.RoborazziOptions
import com.github.takahirom.roborazzi.captureRoboImage
import com.subkeeper.app.ui.SubKeeperTheme
import com.subkeeper.app.ui.glass.GlassStyle
import com.subkeeper.app.ui.glass.glass
import com.subkeeper.app.ui.glass.glassOn
import com.subkeeper.app.ui.glass.glassSource
import com.subkeeper.app.ui.glass.rememberBackdrop
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * An effect that is not confined to its glass is worked out for all of the screen. Nothing looks different, but a page
 * takes seven times as long. The pictures are drawn by the processor here, so only the comparison means anything.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w411dp-h891dp-xxhdpi")
class SpeedTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    private fun time(name: String): Double {
        val small = RoborazziOptions(recordOptions = RoborazziOptions.RecordOptions(resizeScale = 0.1))
        compose.waitForIdle()
        return List(6) { val began = System.nanoTime(); compose.onRoot().captureRoboImage("build/outputs/speed/$name.png", small); (System.nanoTime() - began) / 1e6 }.min()
    }

    @Test fun `glass costs no more than its own size`() {
        var hasGlass by mutableStateOf(false)
        compose.setContent {
            SubKeeperTheme {
                val page = rememberBackdrop()
                Box(Modifier.fillMaxSize()) {
                    Box(Modifier.fillMaxSize().glassSource(page).background(Brush.verticalGradient(listOf(Color.White, Color.Blue, Color.Red))))
                    if (hasGlass) repeat(8) { i ->
                        Box(Modifier.offset(20.dp, (60 + i * 90).dp).size(200.dp, 60.dp).glass(page, if (i % 2 == 0) GlassStyle.control else GlassStyle.menu))
                        Box(Modifier.offset(250.dp, (60 + i * 90).dp).size(60.dp).glassOn(Color.White, GlassStyle.control))
                    }
                }
            }
        }
        val plain = time("plain")
        hasGlass = true
        val glass = time("glass")
        println("plain %.0f ms, with sixteen pieces of glass %.0f ms".format(plain, glass))
        assertTrue("plain %.0f ms, with glass %.0f ms".format(plain, glass), glass < plain * 6)
    }
}
