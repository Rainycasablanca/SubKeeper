package com.subkeeper.app

import android.graphics.BitmapFactory
import androidx.activity.ComponentActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.unit.dp
import com.github.takahirom.roborazzi.captureRoboImage
import com.subkeeper.app.ui.eyeAt
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/** Things have to lean the same way as on iOS: a positive turn moves the right side, or the top, away from the eye. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w300dp-h300dp-mdpi")
class TurnTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    private fun extent(x: Float, y: Float, across: Boolean): Pair<Int, Int> {
        compose.setContent {
            Box(Modifier.fillMaxSize().background(Color.White), Alignment.Center) {
                Box(Modifier.size(160.dp).graphicsLayer { rotationY = x; rotationX = y; eyeAt(320.dp) }.background(Color.Black))
            }
        }
        val file = File("build/outputs/roborazzi/turn.png")
        compose.onRoot().captureRoboImage(file)
        val image = BitmapFactory.decodeFile(file.path)
        fun dark(px: Int, py: Int) = (image.getPixel(px, py) and 0xFF) < 128
        val (w, h) = image.width to image.height
        val lines = if (across) (0 until w).map { px -> (0 until h).count { dark(px, it) } } else (0 until h).map { py -> (0 until w).count { dark(it, py) } }
        val used = lines.filter { it > 0 }
        return used[4] to used[used.size - 5]
    }

    @Test fun rightSideGoesAway() { val (left, right) = extent(30f, 0f, true); assertTrue("left $left right $right", left > right) }
    @Test fun topGoesAway() { val (top, bottom) = extent(0f, 30f, false); assertTrue("top $top bottom $bottom", top < bottom) }
}
