package com.subkeeper.app

import androidx.activity.ComponentActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.unit.dp
import com.github.takahirom.roborazzi.captureRoboImage
import com.subkeeper.app.ui.IconTile
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w411dp-h200dp-xxhdpi")
class CardTileTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    @Test fun cards() {
        compose.setContent {
            Row(Modifier.background(Color(0xFFF2F2F7)).padding(16.dp), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                listOf("card:cmb-classic", "card:amex-platinum", "card:pingan-youth", "card:icbc-black", "logo:netflix", "N").forEach {
                    IconTile(it, "#0E8A9E", 50.dp)
                }
            }
        }
        compose.onRoot().captureRoboImage("build/outputs/roborazzi/cards.png")
    }
}
