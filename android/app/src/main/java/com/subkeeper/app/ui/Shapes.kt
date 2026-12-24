package com.subkeeper.app.ui

import android.graphics.BlurMaskFilter
import android.graphics.Paint
import android.os.Build
import androidx.compose.animation.core.Animatable
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.tan

/** How much earlier than a circle an Apple corner begins to bend. */
private const val SMOOTHING = 0.6f

/** A rectangle with Apple's continuous corners: each one eases into its bend, so there is no seam where the edge ends. */
fun squirclePath(size: Size, topLeft: Float, topRight: Float = topLeft, bottomRight: Float = topLeft, bottomLeft: Float = topLeft): Path {
    val path = Path()
    val limit = minOf(size.width, size.height) / 2
    val (w, h) = size

    /** One corner, walked clockwise. [turn] 0 is the top right one, every further step a quarter turn on. */
    fun corner(radius: Float, turn: Int, first: Boolean) {
        val x = if (turn == 0 || turn == 1) w else 0f
        val y = if (turn == 1 || turn == 2) h else 0f
        // Maps a point given for the top right corner (measured left and down from it) to this corner.
        fun at(left: Float, down: Float): Offset = when (turn) {
            0 -> Offset(x - left, y + down)
            1 -> Offset(x - down, y - left)
            2 -> Offset(x + left, y - down)
            else -> Offset(x + down, y + left)
        }
        val r = minOf(radius, limit)
        if (r < 0.01f) {
            val p = at(0f, 0f)
            if (first) path.moveTo(p.x, p.y) else path.lineTo(p.x, p.y)
            return
        }
        val smooth = minOf(SMOOTHING, limit / r - 1)
        val reach = (1 + smooth) * r
        val arc = 90f * (1 - smooth)
        fun rad(degrees: Float) = degrees * PI.toFloat() / 180
        val chord = sin(rad(arc / 2)) * r * 1.4142135f
        val c = r * tan(rad((90 - arc) / 4)) * cos(rad(45 * smooth))
        val d = c * tan(rad(45 * smooth))
        val b = (reach - chord - c - d) / 3
        val a = 2 * b
        val start = at(reach, 0f)
        if (first) path.moveTo(start.x, start.y) else path.lineTo(start.x, start.y)
        val in1 = at(reach - a, 0f); val in2 = at(reach - a - b, 0f); val in3 = at(reach - a - b - c, d)
        path.cubicTo(in1.x, in1.y, in2.x, in2.y, in3.x, in3.y)
        val center = at(r, r)
        path.arcTo(Rect(center, r), -45f - arc / 2 + 90 * turn, arc, false)
        val out1 = at(0f, reach - a - b); val out2 = at(0f, reach - a); val out3 = at(0f, reach)
        path.cubicTo(out1.x, out1.y, out2.x, out2.y, out3.x, out3.y)
    }
    corner(topRight, 0, true)
    corner(bottomRight, 1, false)
    corner(bottomLeft, 2, false)
    corner(topLeft, 3, false)
    path.close()
    return path
}

class Squircle(private val top: Dp, private val bottom: Dp = top) : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline = with(density) {
        Outline.Generic(squirclePath(size, top.toPx(), top.toPx(), bottom.toPx(), bottom.toPx()))
    }
}

/** iOS gives the softness of a shadow as the spread of its blur, Android as a radius that is 1.7 times as large. */
private fun shadowPaint(alpha: Float, softness: Float) = Paint(Paint.ANTI_ALIAS_FLAG).apply {
    color = Color.Black.copy(alpha = alpha).toArgb()
    if (softness > 0) maskFilter = BlurMaskFilter(softness * 1.732f, BlurMaskFilter.Blur.NORMAL)
}

/** Older phones can't blur a shape while drawing on the GPU. They go without this shadow. */
val drawsSoftShadows = Build.VERSION.SDK_INT >= 28

/** A shadow you feel more than see. Only for things that aren't see-through. */
fun Modifier.softShadow(corner: Dp, alpha: Float, softness: Dp, y: Dp): Modifier = if (!drawsSoftShadows) this else drawWithCache {
    val paint = shadowPaint(alpha, softness.toPx())
    val r = minOf(corner.toPx(), size.minDimension / 2)
    val dy = y.toPx()
    onDrawBehind { drawIntoCanvas { it.nativeCanvas.drawRoundRect(0f, dy, size.width, size.height + dy, r, r, paint) } }
}

object Tile {
    val radius = 28.dp
}

/** A tile: plain white, large corners, hardly any shadow. */
@Composable
fun Modifier.tile(radius: Dp = Tile.radius): Modifier {
    val surface = AppTheme.palette.surface
    return drawTile(surface, radius, { it.height }) { 0f }
}

/** A tile that takes its time when its content grows, shrinks or moves on. [shift] says how far it still has to go. */
@Composable
fun Modifier.glidingTile(shift: () -> Float = { 0f }): Modifier {
    val surface = AppTheme.palette.surface
    val scope = rememberCoroutineScope()
    val height = remember { Animatable(-1f) }
    return this
        .onSizeChanged { size ->
            val target = size.height.toFloat()
            if (height.targetValue != target) scope.launch(start = CoroutineStart.UNDISPATCHED) {
                if (height.value < 0) height.snapTo(target) else height.animateTo(target, Motion.calm())
            }
        }
        .drawTile(surface, Tile.radius, { if (height.value < 0) it.height else height.value }, shift)
}

private fun Modifier.drawTile(surface: Color, radius: Dp, height: (Size) -> Float, shift: () -> Float) = drawWithCache {
    val paint = shadowPaint(0.045f, 10.dp.toPx())
    val r = radius.toPx()
    val drop = 6.dp.toPx()
    var path: Path? = null
    var made = -1f
    onDrawBehind {
        val h = height(size)
        if (h != made) { path = squirclePath(Size(size.width, h), r); made = h }
        val corner = minOf(r, h / 2, size.width / 2)
        translate(0f, shift()) {
            if (drawsSoftShadows) drawIntoCanvas { it.nativeCanvas.drawRoundRect(0f, drop, size.width, h + drop, corner, corner, paint) }
            drawPath(path!!, surface)
        }
    }
}

/** A row inside a tile brings its own share of the white, so that a long press lifts a whole piece. */
@Composable
fun Modifier.tileRow(isFirst: Boolean, isLast: Boolean): Modifier {
    val surface = AppTheme.palette.surface
    return drawWithCache {
        val r = Tile.radius.toPx()
        val path = squirclePath(size, if (isFirst) r else 0f, if (isFirst) r else 0f, if (isLast) r else 0f, if (isLast) r else 0f)
        onDrawBehind { drawPath(path, surface) }
    }
}
