package com.subkeeper.app.ui.glass

import android.graphics.ColorMatrixColorFilter
import android.graphics.RenderEffect
import android.graphics.RuntimeShader
import android.graphics.Shader
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import kotlin.math.ceil

/**
 * Liquid Glass for Android.
 *
 * iOS 26 draws its bars and buttons as a material that blurs what is behind it and bends it at the edges like a
 * thick lens. Android has no equivalent, so this builds one: [glassSource] records the content behind the glass into
 * a GPU layer, and [glass] draws that layer again inside its own shape through a blur, a saturation boost and a
 * refraction shader, then adds the tint and the lit rim. Both layers live on the GPU, so the glass follows
 * scrolling without copying any bitmaps.
 *
 * - Android 13+: blur, refraction and colour fringing.
 * - Android 12: blur only (runtime shaders don't exist yet).
 * - Older: a nearly opaque tint, since the system can't blur.
 */
class Backdrop internal constructor(internal val layer: GraphicsLayer) {
    internal var coordinates: LayoutCoordinates? = null
}

private val canSample get() = Build.VERSION.SDK_INT >= 31

@Composable
fun rememberBackdrop(): Backdrop {
    val layer = rememberGraphicsLayer()
    return remember(layer) { Backdrop(layer) }
}

/** Marks the content that glass elements using [backdrop] will see behind them. */
fun Modifier.glassSource(backdrop: Backdrop): Modifier =
    if (!canSample) this
    else this
        .onGloballyPositioned { backdrop.coordinates = it }
        .drawWithContent {
            backdrop.layer.record { this@drawWithContent.drawContent() }
            drawLayer(backdrop.layer)
        }

/** Optical properties of a piece of glass. */
data class GlassStyle(
    val blur: Dp = 3.dp,
    /** How far in from the edge the surface curves. */
    val bevel: Dp = 14.dp,
    /** How far the curved edge shifts the picture behind it. Above [bevel] the edge mirrors what is inside it. */
    val refraction: Dp = 26.dp,
    /** Separation of red and blue at the edge, 0..1. */
    val dispersion: Float = 0.12f,
    /** Magnification of the flat middle. */
    val zoom: Float = 1f,
    val saturation: Float = 1.3f,
    val tint: Color = Color.White.copy(alpha = 0.55f),
    val rim: Float = 1f,
) {
    companion object {
        /** Bars and buttons. */
        @Composable
        fun regular() = GlassStyle(tint = if (isSystemInDarkTheme()) Color(0xFF1C1C1E).copy(alpha = 0.60f) else Color.White.copy(alpha = 0.68f))

        /** Menus: more frost, because text has to stay readable over anything. */
        @Composable
        fun menu() = GlassStyle(
            blur = 14.dp, bevel = 20.dp, refraction = 32.dp,
            tint = if (isSystemInDarkTheme()) Color(0xFF242426).copy(alpha = 0.72f) else Color.White.copy(alpha = 0.70f),
        )

        /** Questions and pickers: calm enough to read and work on. */
        @Composable
        fun panel() = GlassStyle(
            blur = 26.dp, bevel = 18.dp, refraction = 24.dp, dispersion = 0f,
            tint = if (isSystemInDarkTheme()) Color(0xFF242426).copy(alpha = 0.82f) else Color.White.copy(alpha = 0.82f),
        )

        /** The blur under the clock and the buttons at the top. No lens, no rim. */
        fun edge(page: Color) = GlassStyle(blur = 12.dp, refraction = 0.dp, dispersion = 0f, saturation = 1f, tint = page.copy(alpha = 0.72f), rim = 0f)

        /** The clear droplet that rides over the tab bar while it is being dragged. */
        val droplet = GlassStyle(blur = 0.dp, bevel = 14.dp, refraction = 11.dp, dispersion = 0.04f, zoom = 1.14f, saturation = 1.1f, tint = Color.White.copy(alpha = 0.05f))

        /** Coloured glass for the main action on a page. */
        fun tinted(color: Color) = GlassStyle(tint = color.copy(alpha = 0.86f))
    }
}

/**
 * Draws the element as glass over one or more [backdrops] (bottom one first).
 * [corner] defaults to a capsule.
 */
@Composable
fun Modifier.glass(backdrops: List<Backdrop>, style: GlassStyle, corner: Dp = Dp.Infinity): Modifier {
    val dark = isSystemInDarkTheme()
    val layer = rememberGraphicsLayer()
    val effects = remember { EffectCache() }
    val path = remember { Path() }
    var offsets by remember { mutableStateOf(emptyList<Offset>()) }

    return this
        .onGloballyPositioned { me ->
            if (canSample) offsets = backdrops.map { b ->
                b.coordinates?.takeIf { it.isAttached }?.localPositionOf(me, Offset.Zero) ?: Offset.Zero
            }
        }
        .drawWithContent {
            if (size.minDimension > 0f) {
                val radius = minOf(corner.takeIf { it != Dp.Infinity }?.toPx() ?: Float.MAX_VALUE, size.minDimension / 2)
                path.rewind()
                path.addRoundRect(RoundRect(0f, 0f, size.width, size.height, CornerRadius(radius)))
                if (canSample && offsets.size == backdrops.size) {
                    // Record a little beyond the shape so the blur has real pixels to pull in at the edge.
                    val pad = ceil((style.blur * 2).toPx() + 2f)
                    layer.record(IntSize(ceil(size.width + pad * 2).toInt(), ceil(size.height + pad * 2).toInt())) {
                        backdrops.forEachIndexed { i, b -> translate(pad - offsets[i].x, pad - offsets[i].y) { drawLayer(b.layer) } }
                    }
                    layer.renderEffect = effects.get(this, style, size, radius, pad)
                    clipPath(path) { translate(-pad, -pad) { drawLayer(layer) } }
                    drawPath(path, style.tint)
                } else {
                    drawPath(path, style.tint.copy(alpha = maxOf(style.tint.alpha, 0.94f)))
                }
                drawRim(path, style.rim, dark)
            }
            drawContent()
        }
}

@Composable
fun Modifier.glass(backdrop: Backdrop, style: GlassStyle = GlassStyle.regular(), corner: Dp = Dp.Infinity): Modifier =
    glass(remember(backdrop) { listOf(backdrop) }, style, corner)

/** The same drop of glass on a plain page, where there is nothing behind it to bend. */
@Composable
fun Modifier.plate(tint: Color, corner: Dp = Dp.Infinity): Modifier {
    val dark = isSystemInDarkTheme()
    val path = remember { Path() }
    return drawWithContent {
        val radius = minOf(corner.takeIf { it != Dp.Infinity }?.toPx() ?: Float.MAX_VALUE, size.minDimension / 2)
        path.rewind()
        path.addRoundRect(RoundRect(0f, 0f, size.width, size.height, CornerRadius(radius)))
        drawPath(path, tint)
        drawRim(path, if (dark) 0.8f else 0.45f, dark)
        drawContent()
    }
}

/** Light catching the rim: brightest at the top left, a weaker bounce at the bottom right. */
private fun DrawScope.drawRim(path: Path, strength: Float, dark: Boolean) {
    val w = 1.dp.toPx()
    val peak = if (dark) 0.42f else 0.95f
    clipPath(path) {
        // A faint dark edge keeps light glass visible on a light page.
        drawPath(path, Color.Black.copy(alpha = (if (dark) 0.30f else 0.05f) * strength), style = Stroke(w * 2.5f))
        drawPath(
            path,
            Brush.linearGradient(
                0f to Color.White.copy(alpha = peak * strength),
                0.35f to Color.White.copy(alpha = peak * 0.25f * strength),
                0.65f to Color.White.copy(alpha = peak * 0.15f * strength),
                1f to Color.White.copy(alpha = peak * 0.7f * strength),
                start = Offset.Zero, end = Offset(size.width, size.height),
            ),
            style = Stroke(w * 2f), blendMode = if (dark) BlendMode.Plus else BlendMode.SrcOver,
        )
    }
}

/** Render effects are immutable, so rebuild only when the size or style changes. */
private class EffectCache {
    private var key: List<Any?>? = null
    private var effect: androidx.compose.ui.graphics.RenderEffect? = null

    fun get(density: androidx.compose.ui.unit.Density, style: GlassStyle, size: Size, radius: Float, pad: Float): androidx.compose.ui.graphics.RenderEffect? {
        val k = listOf(style, size, radius, pad, density.density)
        if (k != key) {
            key = k
            effect = if (Build.VERSION.SDK_INT >= 31) with(density) {
                var e = GlassEffects.frost(style.blur.toPx(), style.saturation)
                if (Build.VERSION.SDK_INT >= 33) {
                    e = GlassEffects.lens(e, size, radius, pad, style.bevel.toPx(), style.refraction.toPx(), style.dispersion, style.zoom)
                }
                e.asComposeRenderEffect()
            } else null
        }
        return effect
    }
}

private object GlassEffects {
    @RequiresApi(31)
    fun frost(blurPx: Float, saturation: Float): RenderEffect {
        val matrix = android.graphics.ColorMatrix().apply { setSaturation(saturation) }
        val color = ColorMatrixColorFilter(matrix)
        return if (blurPx < 0.5f) RenderEffect.createColorFilterEffect(color)
        else RenderEffect.createColorFilterEffect(color, RenderEffect.createBlurEffect(blurPx, blurPx, Shader.TileMode.CLAMP))
    }

    @RequiresApi(33)
    fun lens(inner: RenderEffect, size: Size, radius: Float, pad: Float, bevel: Float, amount: Float, dispersion: Float, zoom: Float): RenderEffect {
        val shader = RuntimeShader(LENS)
        shader.setFloatUniform("glass", size.width, size.height)
        shader.setFloatUniform("pad", pad)
        shader.setFloatUniform("radius", radius)
        shader.setFloatUniform("bevel", minOf(bevel, size.minDimension / 2))
        shader.setFloatUniform("amount", minOf(amount, size.minDimension * 0.6f))
        shader.setFloatUniform("dispersion", dispersion)
        shader.setFloatUniform("zoom", zoom)
        return RenderEffect.createChainEffect(RenderEffect.createRuntimeShaderEffect(shader, "content"), inner)
    }

    /**
     * A flat slab with a rounded edge. In the flat middle the picture passes straight through; within `bevel` of the
     * edge the surface curves like a quarter circle and pulls the sample point inward, which squeezes and then
     * mirrors the picture there. Red and blue bend by slightly different amounts, as in real glass.
     */
    private const val LENS = """
        uniform shader content;
        uniform float2 glass;
        uniform float pad;
        uniform float radius;
        uniform float bevel;
        uniform float amount;
        uniform float dispersion;
        uniform float zoom;

        float edgeDistance(float2 p, float2 h) {
            float2 q = abs(p) - h + radius;
            return length(max(q, 0.0)) + min(max(q.x, q.y), 0.0) - radius;
        }

        float2 outward(float2 p, float2 h) {
            float2 q = abs(p) - h + radius;
            float2 side = float2(p.x < 0.0 ? -1.0 : 1.0, p.y < 0.0 ? -1.0 : 1.0);
            if (q.x > 0.0 && q.y > 0.0) return side * normalize(q);
            return side * (q.x > q.y ? float2(1.0, 0.0) : float2(0.0, 1.0));
        }

        half4 main(float2 at) {
            float2 h = glass * 0.5;
            float2 p = at - pad - h;
            float d = edgeDistance(p, h);
            float t = clamp(1.0 + d / bevel, 0.0, 1.0);
            at = pad + h + p / zoom;
            if (t <= 0.0) return content.eval(at);
            float bend = 1.0 - sqrt(max(0.0, 1.0 - t * t));
            float2 shift = -outward(p, h) * bend * amount;
            half4 g = content.eval(at + shift);
            if (dispersion <= 0.0) return g;
            half4 r = content.eval(at + shift * (1.0 - dispersion));
            half4 b = content.eval(at + shift * (1.0 + dispersion));
            return half4(r.r, g.g, b.b, g.a);
        }
    """
}
