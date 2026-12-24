package com.subkeeper.app.ui.home

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.subkeeper.app.ui.IconTile
import com.subkeeper.app.ui.Label
import com.subkeeper.app.ui.Motion
import com.subkeeper.app.ui.Type
import com.subkeeper.app.ui.blur
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

class ToastMessage(val icon: String, val colorHex: String, val title: String, val text: String)

/** A short confirmation: a black drop falls from the top edge, opens up, and is gone again. */
@Composable
fun Toast(message: ToastMessage?, onDone: () -> Unit) {
    if (message == null) return
    val open = remember(message) { Animatable(0f) }
    val ring = remember(message) { Animatable(0f) }
    val check = remember(message) { Animatable(0f) }
    LaunchedEffect(message) {
        launch { delay(250); ring.animateTo(1f, tween(450, easing = Motion.easeOut)) }
        launch { delay(600); check.animateTo(1f, tween(220, easing = Motion.easeOut)) }
        launch { open.animateTo(1f, Motion.pop()) }
        delay(2300)
        open.animateTo(0f, Motion.flow())
        onDone()
    }
    val top = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    BoxWithConstraints(Modifier.fillMaxWidth(), Alignment.TopCenter) {
        val full = minOf(maxWidth - 28.dp, 372.dp)
        val p = open.value
        Box(
            Modifier.graphicsLayer { translationY = lerp(-140.dp.toPx(), (top + 6.dp).toPx(), p) }
                .size(androidx.compose.ui.unit.lerp(180.dp, full, p), androidx.compose.ui.unit.lerp(36.dp, 80.dp, p).coerceAtLeast(20.dp))
                .clip(CircleShape).background(Color.Black).semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite },
            Alignment.Center,
        ) {
            Row(
                Modifier.requiredWidth(full).padding(horizontal = 18.dp).graphicsLayer {
                    val v = p.coerceIn(0f, 1f)
                    alpha = v
                    val s = 0.6f + 0.4f * p
                    scaleX = s; scaleY = s
                    blur((1 - v) * 8 * density)
                },
                Arrangement.spacedBy(12.dp), Alignment.CenterVertically,
            ) {
                // A card is wider than an app icon and would touch the round end.
                Box(Modifier.width(48.dp), Alignment.Center) { IconTile(message.icon, message.colorHex, if (message.icon.startsWith("card:")) 37.dp else 44.dp) }
                Column(Modifier.weight(1f)) {
                    Label(message.title, Type.footnoteMedium, color = Color.White.copy(alpha = 0.6f))
                    Label(message.text, Type.calloutBold, color = Color.White, shrinksTo = 0.8f)
                }
                Tick({ ring.value }, { check.value })
            }
        }
    }
}

@Composable
private fun Tick(ring: () -> Float, check: () -> Float) {
    val measure = remember { PathMeasure() }
    Canvas(Modifier.size(30.dp)) {
        val green = Color(0xFF30D158)
        val stroke = Stroke(2.6.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
        val inset = stroke.width / 2
        if (ring() > 0) drawArc(green, -90f, 360 * ring(), false, Offset(inset, inset), Size(size.width - inset * 2, size.height - inset * 2), style = stroke)
        val path = Path().apply { moveTo(9.dp.toPx(), 15.5.dp.toPx()); lineTo(13.2.dp.toPx(), 19.7.dp.toPx()); lineTo(21.5.dp.toPx(), 11.dp.toPx()) }
        measure.setPath(path, false)
        if (check() > 0) drawPath(Path().also { measure.getSegment(0f, measure.length * check(), it, true) }, green, style = stroke)
    }
}
