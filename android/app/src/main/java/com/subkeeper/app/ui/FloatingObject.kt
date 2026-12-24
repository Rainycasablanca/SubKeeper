package com.subkeeper.app.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitHorizontalTouchSlopOrCancellation
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.isSupported
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.cos

/** How dark a shadow is, how far it spreads and how far it falls. */
class Shade(val alpha: Float, val softness: Dp, val drop: Dp)

/** Something you could pick up: it leans with the phone and with a finger, and light runs across it. */
@Composable
fun FloatingObject(
    size: DpSize,
    /** Only then it leans. While it travels it has to match what it came from. */
    isActive: Boolean,
    /** 0 while it still lies in its old place, 1 in the air. */
    raised: () -> Float,
    /** Its shadow in the old place, which has to look like the original's. */
    ground: Shade,
    corner: Dp,
    /** How strongly light plays on it. A metal card more than a plastic icon. */
    gloss: Float,
    onTap: () -> Unit,
    modifier: Modifier = Modifier,
    /** How far it has turned over, for things with a back. */
    angle: () -> Float = { 0f },
    back: (@Composable () -> Unit)? = null,
    front: @Composable () -> Unit,
) {
    val tilt = rememberTilt(isActive, sways = true)
    val strength by animateFloatAsState(if (isActive) 1f else 0f, tween(if (isActive) 1200 else 200), label = "strength")
    val drag = remember { Animatable(Offset.Zero, Offset.VectorConverter) }
    val scope = rememberCoroutineScope()
    val active by rememberUpdatedState(isActive)
    // As on iOS: twice the longer side.
    val eye = maxOf(size.width, size.height) * 2
    Box(
        modifier.size(size)
            // The finger holds on to the place, not to the picture that turns away under it. It only takes hold when it
            // sets off sideways; up and down still scrolls the page.
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    val first = awaitHorizontalTouchSlopOrCancellation(down.id) { change, _ -> if (active) change.consume() } ?: return@awaitEachGesture
                    if (!active) return@awaitEachGesture
                    drag(first.id) { change ->
                        val moved = (change.position - down.position) / density
                        change.consume()
                        scope.launch {
                            drag.animateTo(Offset((moved.x / 6).coerceIn(-28f, 28f), (moved.y / 7).coerceIn(-18f, 18f)), Motion.of(0.25f, 0.8f))
                        }
                    }
                    scope.launch { drag.animateTo(Offset.Zero, Motion.of(0.75f, 0.52f)) }
                }
            }
            .tappable(role = null, onClick = onTap),
    ) {
        Box(
            Modifier.fillMaxSize()
                .graphicsLayer {
                    // How the phone is held and how the finger turns it add up, as they would for a real card.
                    rotationY = tilt.x * strength + drag.value.x
                    rotationX = -(tilt.y * strength + drag.value.y)
                    eyeAt(eye)
                }
                .drawWithCache {
                    val low = blurred(ground.softness.toPx())
                    val air = blurred(26.dp.toPx())
                    val r = corner.toPx()
                    onDrawBehind {
                        if (!drawsSoftShadows) return@onDrawBehind
                        val up = raised().coerceIn(0f, 1f)
                        // Edge on, a turning card throws hardly any shadow.
                        val half = size.width.toPx() / 2 * abs(cos(Math.toRadians(angle().toDouble()))).toFloat()
                        val middle = this.size.width / 2 - tilt.x * strength * 0.5f * density
                        drawIntoCanvas { canvas ->
                            fun throwShadow(paint: android.graphics.Paint, alpha: Float, drop: Float) {
                                if (alpha <= 0.002f) return
                                paint.alpha = (alpha * 255).toInt()
                                canvas.nativeCanvas.drawRoundRect(middle - half, drop, middle + half, this.size.height + drop, minOf(r, half), r, paint)
                            }
                            throwShadow(low, ground.alpha * (1 - up), ground.drop.toPx())
                            throwShadow(air, 0.24f * up, 20.dp.toPx())
                        }
                    }
                },
        ) {
            Box(Modifier.fillMaxSize().graphicsLayer { rotationY = angle(); eyeAt(eye) }) {
                fun showsBack(): Boolean = back != null && ((angle() % 360) + 360) % 360 in 90f..270f
                Box(
                    Modifier.fillMaxSize()
                        .graphicsLayer { alpha = if (showsBack()) 0f else 1f; compositingStrategy = CompositingStrategy.Offscreen }
                        .sheen(corner, gloss, { strength }) { Offset(tilt.x * strength + drag.value.x, tilt.y * strength + drag.value.y) },
                ) { front() }
                if (back != null) Box(Modifier.fillMaxSize().graphicsLayer { alpha = if (showsBack()) 1f else 0f; rotationY = 180f }) { back() }
            }
        }
    }
}

private fun blurred(softness: Float) = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
    color = android.graphics.Color.BLACK
    maskFilter = android.graphics.BlurMaskFilter(softness * 1.732f, android.graphics.BlurMaskFilter.Blur.NORMAL)
}

private val rainbow = arrayOf(
    0.36f to Color(1f, 0.35f, 0.62f, 0f), 0.43f to Color(1f, 0.35f, 0.62f, 0.38f), 0.48f to Color(1f, 0.86f, 0.38f, 0.38f),
    0.53f to Color(0.38f, 1f, 0.75f, 0.38f), 0.58f to Color(0.34f, 0.6f, 1f, 0.4f), 0.66f to Color(0.34f, 0.6f, 1f, 0f),
)

/** A faint rainbow and a soft highlight that slide as the object leans. */
private fun Modifier.sheen(corner: Dp, gloss: Float, strength: () -> Float, lean: () -> Offset) = drawWithCache {
    val path = squirclePath(size, corner.toPx())
    val (w, h) = size
    val band = Size(w * 2.2f, h * 2.2f)
    val colors = Brush.linearGradient(*rainbow, start = Offset.Zero, end = Offset(band.width, band.height))
    val glow = Brush.radialGradient(listOf(Color.White.copy(alpha = 0.75f), Color.White.copy(alpha = 0f)), center = Offset(w * 0.8f, w * 0.8f), radius = w * 0.55f)
    val dodge = if (BlendMode.ColorDodge.isSupported()) BlendMode.ColorDodge else BlendMode.Screen
    val soft = if (BlendMode.Softlight.isSupported()) BlendMode.Softlight else BlendMode.Overlay
    onDrawWithContent {
        drawContent()
        val light = gloss * strength()
        if (light <= 0.01f) return@onDrawWithContent
        val (x, y) = lean()
        clipPath(path) {
            translate(-w * 0.6f + w * x * 0.05f, -h * 0.6f + h * y * 0.03f) {
                drawRect(colors, size = band, alpha = (light * (0.12f + minOf(abs(x) / 40, 0.34f))).coerceIn(0f, 1f), blendMode = dodge)
            }
            translate(-w * 0.3f - w * x * 0.035f - w * 0.12f, h / 2 - w * 0.8f + h * y * 0.045f - h * 0.2f) {
                drawRect(glow, size = Size(w * 1.6f, w * 1.6f), alpha = light.coerceIn(0f, 1f), blendMode = soft)
            }
        }
    }
}

/** The back of a card has the card's own color, a magnetic stripe and a strip to sign on. */
@Composable
fun CardBack(color: Color, width: Dp) {
    val height = width / CardArt.ASPECT
    Box(Modifier.size(width, height).drawWithCache {
        val (w, h) = size
        val path = squirclePath(size, w * CardArt.CORNER)
        val light = Brush.linearGradient(listOf(Color.White.copy(alpha = 0.28f), Color.Transparent, Color.Black.copy(alpha = 0.22f)), Offset.Zero, Offset(w, h))
        onDrawBehind {
            clipPath(path) {
                drawRect(color)
                drawRect(light)
                drawRect(Color(0xFF171717), Offset(0f, h * 0.12f), Size(w, h * 0.2f))
                drawRoundRect(Color.White.copy(alpha = 0.88f), Offset(w * 0.07f, h * 0.43f), Size(w * 0.58f, h * 0.15f), CornerRadius(3.dp.toPx()))
                for (i in 0..2) drawCircle(Color.White.copy(alpha = 0.7f), h * 0.018f, Offset(w * (0.71f + i * 0.028f), h * 0.505f))
            }
        }
    })
}
