package com.subkeeper.app.ui

import android.provider.Settings
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.subkeeper.app.R
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** Opening animation, as on iOS: the receipt from the launch screen hops once, then the splash fades away. */
@Composable
fun SplashOverlay(onFinish: () -> Unit) {
    val context = LocalContext.current
    val reduceMotion = remember {
        Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
    }
    val offsetY = remember { Animatable(0f) }
    val scaleX = remember { Animatable(1f) }
    val scaleY = remember { Animatable(1f) }
    val rotation = remember { Animatable(0f) }
    val leave = remember { Animatable(0f) }
    val density = LocalDensity.current

    LaunchedEffect(Unit) {
        delay(150)
        if (!reduceMotion) coroutineScope {
            launch { // crouch, rise, fall, settle
                delay(120)
                offsetY.animateTo(-44f, tween(260, easing = FastOutSlowInEasing))
                offsetY.animateTo(0f, tween(220, easing = FastOutSlowInEasing))
            }
            launch {
                scaleY.animateTo(0.9f, tween(120)); scaleY.animateTo(1.06f, tween(200)); scaleY.animateTo(1f, tween(160))
                scaleY.animateTo(0.92f, tween(100)); scaleY.animateTo(1f, spring(Spring.DampingRatioMediumBouncy))
            }
            launch {
                scaleX.animateTo(1.07f, tween(120)); scaleX.animateTo(0.96f, tween(200)); scaleX.animateTo(1f, tween(160))
                scaleX.animateTo(1.06f, tween(100)); scaleX.animateTo(1f, spring(Spring.DampingRatioMediumBouncy))
            }
            launch {
                delay(120)
                rotation.animateTo(-5f, tween(260, easing = FastOutSlowInEasing))
                rotation.animateTo(0f, tween(220, easing = FastOutSlowInEasing))
            }
        } else delay(250)
        leave.animateTo(1f, tween(350, easing = LinearEasing))
        onFinish()
    }

    Box(
        Modifier.fillMaxSize().graphicsLayer { alpha = 1f - leave.value }.background(Color(0xFF0C4C5C)),
        contentAlignment = Alignment.Center,
    ) {
        Image(
            painterResource(R.drawable.launch_receipt), null,
            modifier = Modifier.size(150.dp, 172.dp).graphicsLayer {
                val grow = 1f + 0.15f * leave.value
                translationY = with(density) { offsetY.value.dp.toPx() }
                this.scaleX = scaleX.value * grow
                this.scaleY = scaleY.value * grow
                rotationZ = rotation.value
                transformOrigin = TransformOrigin(0.5f, 1f)
            },
        )
    }
}
