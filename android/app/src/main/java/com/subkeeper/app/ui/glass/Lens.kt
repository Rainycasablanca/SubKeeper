package com.subkeeper.app.ui.glass

import android.graphics.BlurMaskFilter
import android.graphics.Paint
import android.graphics.RenderEffect
import android.graphics.RuntimeShader
import androidx.annotation.RequiresApi
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.subkeeper.app.ui.drawsSoftShadows
import kotlin.math.ceil

/**
 * The clear lens a selection lifts into while it is held. Two pictures show in it: the ground (the page and the bar
 * without its labels) passes round it, not magnified, so the bar's own edges bend in at the top and the bottom; the
 * labels, in the accent colour, are magnified and curl in at the rim, where the colours part.
 *
 * Before Android 13 it magnifies without bending. The optics and their figures are those of
 * github.com/unzoid/liquid-glass (MIT, see licenses/LiquidGlass-MIT.txt).
 */
class LensPainter internal constructor(private val layer: GraphicsLayer) {
    private val shadow = Paint(Paint.ANTI_ALIAS_FLAG)
    private var softness = 0f

    /**
     * The lens at [rect], [lift] of the way up and [presence] of it there. [ground] and [labels] draw in the coordinates
     * of [scope]. The lens is opaque: whatever it lies on is drawn anew inside it.
     */
    fun draw(scope: DrawScope, tone: Tone, rect: Rect, lift: Float, presence: Float, zoom: Float, ground: DrawScope.() -> Unit, labels: (DrawScope.() -> Unit)?) = with(scope) {
        if (presence <= 0f || rect.width < 2f || rect.height < 2f) return@with
        if (canBend) bent(tone, rect, lift, presence, zoom, ground, labels) else plain(tone, rect, lift, presence, zoom, ground, labels)
    }

    @RequiresApi(33)
    private fun DrawScope.bent(tone: Tone, rect: Rect, lift: Float, presence: Float, zoom: Float, ground: DrawScope.() -> Unit, labels: (DrawScope.() -> Unit)?) {
        val pad = ceil(24.dp.toPx())
        // An effect can read only one picture. So both lie side by side in it: the ground on the left, the labels on the right.
        val apart = ceil(rect.width + pad * 2)
        val height = ceil(rect.height + pad * 2)
        layer.record(IntSize((apart * 2).toInt(), height.toInt())) {
            clipRect(0f, 0f, apart, height) { translate(pad - rect.left, pad - rect.top) { ground() } }
            // Magnified here already and not by the shader, which would only enlarge finished pixels.
            if (labels != null) clipRect(apart, 0f, apart * 2, height) { translate(apart + pad - rect.left, pad - rect.top) { scale(1 + (zoom - 1) * lift, rect.center) { labels() } } }
        }
        val shader = LensProgram.shader
        shader.setFloatUniform("size", rect.width, rect.height)
        shader.setFloatUniform("pad", pad)
        shader.setFloatUniform("dp", density)
        shader.setFloatUniform("apart", apart)
        shader.setFloatUniform("lift", lift.coerceIn(0.001f, 1f))
        val corner = Corner(rect.size, Float.MAX_VALUE)
        shader.setFloatUniform("corner", corner.x / density, corner.y / density, corner.exponent)
        shader.setFloatUniform("rim", tone.rim)
        layer.renderEffect = RenderEffect.createRuntimeShaderEffect(shader, "pictures").asComposeRenderEffect()
        layer.alpha = presence
        confined(rect, pad, room = pad) { drawLayer(layer) }
    }

    private fun DrawScope.plain(tone: Tone, rect: Rect, lift: Float, presence: Float, zoom: Float, ground: DrawScope.() -> Unit, labels: (DrawScope.() -> Unit)?) {
        val radius = rect.minDimension / 2
        val capsule = glassPath(rect)
        val soft = 5.dp.toPx()
        if (drawsSoftShadows) {
            if (soft != softness) { shadow.maskFilter = BlurMaskFilter(radiusOf(soft), BlurMaskFilter.Blur.NORMAL); softness = soft }
            shadow.color = Color.Black.copy(alpha = 0.14f * presence).toArgb()
            val drop = 4.dp.toPx()
            drawIntoCanvas { it.nativeCanvas.drawRoundRect(rect.left, rect.top + drop, rect.right, rect.bottom + drop, radius, radius, shadow) }
        }
        layer.record(IntSize(ceil(rect.width).toInt(), ceil(rect.height).toInt())) {
            translate(-rect.left, -rect.top) {
                ground()
                if (labels != null) scale(1 + (zoom - 1) * lift, rect.center) { labels() }
            }
        }
        layer.alpha = presence
        clipPath(capsule) { translate(rect.left, rect.top) { drawLayer(layer) } }
        clipPath(capsule) { drawPath(capsule, Color.White.copy(alpha = 0.9f * tone.rim * presence), style = Stroke(1.5f * density)) }
    }
}

@Composable
fun rememberLensPainter(): LensPainter {
    val layer = rememberGraphicsLayer()
    return remember(layer) { LensPainter(layer) }
}

internal fun rectAt(centre: Offset, size: Size) = Rect(centre.x - size.width / 2, centre.y - size.height / 2, centre.x + size.width / 2, centre.y + size.height / 2)

/** One program for all lenses, made when the first is lifted. */
@RequiresApi(33)
private object LensProgram { val shader = RuntimeShader(LENS) }

private const val LENS = """
    uniform shader pictures;
    uniform float2 size;
    uniform float pad;
    uniform float dp;
    uniform float apart;
    uniform float lift;
    uniform float3 corner;
    uniform float rim;
$FIELD
    float curve(float within, float band) {
        float t = clamp(within / max(band, 1e-4), 0.0, 1.0);
        return 1.0 - sqrt(t * (2.0 - t));
    }
    float2 place(float2 p) { return pad + size * 0.5 + p * dp; }

    float3 seen(float2 p, float2 h) {
        float3 f = field(p, h, corner);
        if (f.z >= 0.0) return pictures.eval(place(p)).rgb;
        float within = -f.z;
        float tall = 2.0 * min(h.x, h.y);
        float inner = min(60.0, 0.15 * tall) * lift * curve(within, min(0.1 * tall, 20.0) * lift);
        float below = 9.0 * lift * curve(within + inner, 36.0);
        float3 ground = pictures.eval(place(p + f.xy * (below * lift - inner))).rgb;
        float bend = 0.2 * tall * lift * curve(within, 0.16 * tall);
        float curl = 17.5 * lift * curve(within + bend, 11.2);
        float4 label = pictures.eval(place(p - f.xy * (bend + curl)) + float2(apart, 0.0));
        return label.rgb + ground * (1.0 - label.a);
    }

    half4 main(float2 at) {
        if (at.x > apart - 1.0) return half4(0.0);
        float2 h = size * 0.5 / dp;
        float2 p = (at - pad) / dp - h;
        float3 f = field(p, h, corner);
        float2 n = f.xy;
        float cover = 1.0 - smoothstep(-0.8, 0.8, f.z * dp);

        // Outside: a soft ring of shadow just past the lower edge, and hardly a line.
        float drop = field(p - float2(0.0, 8.0), h, corner).z;
        float soft = mix(2.0, 6.0, lift);
        float dark = 0.1 * lift * (smoothstep(-soft, soft, drop + 4.0) - smoothstep(-soft, soft, drop));
        dark += 0.09 * lift * (1.0 - smoothstep(0.2, 0.85, max(f.z, 0.0)));
        if (cover <= 0.0) return half4(0.0, 0.0, 0.0, min(dark, 0.95));

        float3 c = seen(p, h);
        float depth = max(-f.z, 0.0);
        if (depth < 14.0) {
            // The colours part along the rim: seven pictures, each in its share of the spectrum.
            float2 w = float2(-0.2588 * n.x + 0.9659 * n.y, 0.9659 * n.x + 0.2588 * n.y) * (2.0 * min(h.x, h.y) * lift / 57.0);
            float3 a1 = seen(p + w, h);
            float3 a2 = seen(p + 2.0 * w, h);
            float3 a3 = seen(p + 3.0 * w, h);
            float3 b1 = seen(p - w, h);
            float3 b2 = seen(p - 2.0 * w, h);
            float3 b3 = seen(p - 3.0 * w, h);
            float3 parted = float3((a1.r + 2.0 * a2.r + 3.0 * a3.r) / 6.0,
                (3.0 * c.g + 2.0 * (a1.g + b1.g) + a2.g + b2.g) / 9.0,
                (b1.b + 2.0 * b2.b + 3.0 * b3.b) / 6.0);
            c = mix(c, parted, (1.0 - depth / 14.0) * lift);
        }
        c = mix(c, float3(1.0), lift * rim * (1.0 - depth / 1.45) * (1.0 - smoothstep(0.95, 1.15, depth)));
        return half4(half3(c * cover), cover + dark * (1.0 - cover));
    }
"""
