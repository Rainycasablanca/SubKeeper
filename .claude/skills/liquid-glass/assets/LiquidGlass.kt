// Liquid Glass for Jetpack Compose: a frosted material and the lens that lifts out of a tab bar.
//
//   val page = rememberGlassPage()
//   Box {
//       Content(Modifier.behindGlass(page))                                      // what the glass sees
//       Bar(Modifier.frostedGlass(page, corner = 31.dp, floating = true))        // the glass; its content lies on it
//   }
//
// Android 13+ gets the whole material, 12 the blur and its tones, older versions a plain plate.
// The numbers and the optics are those of github.com/unzoid/liquid-glass, as github.com/bilalgursen/liquid-glass
// uses them (both MIT, see THIRD-PARTY.md). Lengths are dp, angles and shares plain numbers.
//
// Convert dp to px BEFORE GraphicsLayer.record { }: inside it, toPx() can recurse until the stack is full.
package glass

import android.graphics.BlurMaskFilter
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Paint
import android.graphics.RenderEffect
import android.graphics.RuntimeShader
import android.graphics.Shader
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import kotlin.math.ceil

/** How the glass turns what is behind it into its own tones, and how it is lit. */
class GlassTone(
    /** Brightness: lift + luma × (gain − curve × luma). Colour is kept apart from it and multiplied by [saturation]. */
    val lift: Float, val gain: Float, val curve: Float, val saturation: Float,
    /** The bright line on the rim, the sheen inside it, the dark hairline outside it and how much of that is left at the top. */
    val shine: Float, val sheen: Float, val hairline: Float, val hairlineCap: Float,
    /** The same tones as one matrix, for Android 12: lift, slope, colour. */
    internal val plain: FloatArray, internal val plate: Color, val floatingShadow: Float,
) {
    companion object {
        /** Greys end between 50 % and 99 % brightness; dark labels keep at least 4.3 : 1 over any colour. */
        val Light = GlassTone(0.502f, 0.55f, 0.06f, 1.2f, 0.198f, 0.099f, 0.38f, 0.3f, floatArrayOf(0.514f, 0.476f, 0.77f), Color(0xF2F5F5F7), 0.12f)
        /** Greys end between 12 % and 40 % brightness. White labels keep 5.8 : 1 over them, 3.6 : 1 over pure green: small text there wants 14 % more black. */
        val Dark = GlassTone(0.118f, 0.62f, 0.34f, 1.3f, 0.275f, 0.0825f, 0.46f, 0f, floatArrayOf(0.188f, 0.282f, 0.86f), Color(0xF22A2A2D), 0.18f)
    }
}

/** What lies behind the glass, recorded once on the GPU. */
class GlassPage internal constructor(internal val layer: GraphicsLayer) { internal var at: LayoutCoordinates? = null }

@Composable
fun rememberGlassPage(): GlassPage { val layer = rememberGraphicsLayer(); return remember(layer) { GlassPage(layer) } }

/** Marks the content the glass sees. The glass itself must not be inside it. */
fun Modifier.behindGlass(page: GlassPage): Modifier = onGloballyPositioned { page.at = it }.drawWithContent {
    page.layer.record { this@drawWithContent.drawContent() }
    drawLayer(page.layer)
}

@Composable
fun Modifier.frostedGlass(
    page: GlassPage, corner: Dp = 28.dp, floating: Boolean = false, frost: Dp = 10.dp,
    tone: GlassTone = if (isSystemInDarkTheme()) GlassTone.Dark else GlassTone.Light, api: Int = Build.VERSION.SDK_INT,
): Modifier {
    val layer = rememberGraphicsLayer()
    val path = remember { Path() }
    val made = remember { Made() }
    var offset by remember { mutableStateOf(Offset.Zero) }
    return onGloballyPositioned { me -> page.at?.takeIf { it.isAttached }?.let { offset = it.localPositionOf(me, Offset.Zero) } }.drawWithContent {
        val radius = minOf(corner.toPx(), size.minDimension / 2)
        path.rewind()
        path.addRoundRect(RoundRect(0f, 0f, size.width, size.height, CornerRadius(radius)))
        val spread = frost.toPx()
        val pad = ceil(spread * 2.5f)
        // Effects are immutable and not free: made again only when the glass itself changes, never while the page moves.
        val key = listOf(size, radius, spread, tone, density, floating, api)
        val fresh = made.key != key
        made.key = key
        if (fresh) {
            // Under a small control the shadow is a breath, under a panel soft, under glass that floats wide.
            val wide = ((size.minDimension / density - 64f) / 96f).coerceIn(0f, 1f)
            val sigma = if (floating) 24f else 2.2f + 9.8f * wide
            val alpha = if (floating) tone.floatingShadow else 0.012f + 0.048f * wide
            made.shadow.color = android.graphics.Color.argb((alpha * 255).toInt(), 0, 0, 0)
            made.shadow.maskFilter = BlurMaskFilter((sigma * density - 0.5f) / 0.57735f, BlurMaskFilter.Blur.NORMAL)
        }
        val drop = 8.dp.toPx()
        // (Before Android 9 the GPU ignores the blur and would draw a hard edge.)
        if (api >= 28) drawContext.canvas.nativeCanvas.drawRoundRect(0f, drop, size.width, size.height + drop, radius, radius, made.shadow)

        if (api < 31) {
            drawPath(path, tone.plate)
            drawPath(path, Color.White.copy(alpha = tone.shine), style = Stroke(density))
            drawContent()
            return@drawWithContent
        }
        layer.record(IntSize(ceil(size.width + pad * 2).toInt(), ceil(size.height + pad * 2).toInt())) {
            translate(pad - offset.x, pad - offset.y) { drawLayer(page.layer) }
        }
        if (fresh) {
            // The system takes a radius, not a deviation.
            val blur = maxOf(0.1f, (spread - 0.5f) / 0.57735f)
            val soft = RenderEffect.createBlurEffect(blur, blur, Shader.TileMode.CLAMP)
            layer.renderEffect = (if (api >= 33) RenderEffect.createChainEffect(frosted(size, radius, pad, tone, density), soft)
            else RenderEffect.createColorFilterEffect(ColorMatrixColorFilter(tone.matrix()), soft)).asComposeRenderEffect()
        }
        if (api >= 33) translate(-pad, -pad) { drawLayer(layer) }
        else {
            clipPath(path) { translate(-pad, -pad) { drawLayer(layer) } }
            drawPath(path, Color.White.copy(alpha = tone.shine * 1.5f), style = Stroke(density))
        }
        drawContent()
    }
}

private class Made { var key: Any? = null; val shadow = Paint(Paint.ANTI_ALIAS_FLAG) }

/** out = lift + slope × luma + colour × (c − luma), as a colour matrix. */
private fun GlassTone.matrix(): ColorMatrix {
    val (lift, slope, colour) = plain
    val w = floatArrayOf(0.2126f, 0.7152f, 0.0722f)
    val m = FloatArray(20)
    for (row in 0..2) {
        for (col in 0..2) m[row * 5 + col] = w[col] * (slope - colour) + if (row == col) colour else 0f
        m[row * 5 + 4] = lift * 255f
    }
    m[18] = 1f
    return ColorMatrix(m)
}

@RequiresApi(33)
private fun frosted(size: Size, radius: Float, pad: Float, tone: GlassTone, density: Float): RenderEffect {
    val shader = RuntimeShader(FROSTED)
    shader.setFloatUniform("size", size.width, size.height)
    shader.setFloatUniform("pad", pad)
    shader.setFloatUniform("radius", radius)
    shader.setFloatUniform("dp", density)
    shader.setFloatUniform("tone", tone.lift, tone.gain, tone.curve, tone.saturation)
    shader.setFloatUniform("light", tone.shine, tone.sheen, tone.hairline, tone.hairlineCap)
    return RenderEffect.createRuntimeShaderEffect(shader, "page")
}

private const val FROSTED = """
    uniform shader page;                 // what is behind, already blurred
    uniform float2 size;
    uniform float pad, radius, dp;
    uniform float4 tone;                 // lift, gain, curve, saturation
    uniform float4 light;                // shine, sheen, hairline, what is left of it at the top

    float box(float2 p, float2 h) {
        float2 q = abs(p) - h + radius;
        return length(max(q, 0.0)) + min(max(q.x, q.y), 0.0) - radius;
    }
    half4 main(float2 at) {
        float2 h = size * 0.5;
        float2 p = at - pad - h;
        float d = box(p, h);
        float2 e = float2(0.5 * dp, 0.0);
        float2 n = normalize(float2(box(p + e.xy, h) - box(p - e.xy, h), box(p + e.yx, h) - box(p - e.yx, h)) + 1e-6);

        // The bend: at the very rim the glass shows its own middle, a quarter of its height further in nothing is moved.
        float shorter = min(size.x, size.y);
        float t = clamp(max(-d, 0.0) / min(20.0 * dp, 0.25 * shorter), 0.0, 1.0);
        float pull = 0.5 * min(shorter, 120.0 * dp) * (1.0 - sqrt(t * (2.0 - t)));
        float3 c = page.eval(at - n * pull).rgb;

        // The tones: brightness is squeezed into a narrow band, colour is not, so it stays vivid behind readable text.
        float l = dot(c, float3(0.2126, 0.7152, 0.0722));
        float chroma = max(c.r, max(c.g, c.b)) - min(c.r, min(c.g, c.b));
        c = clamp(tone.x + l * (tone.y - tone.z * l) + (c - l) * tone.w * (1.0 - 0.38 * smoothstep(0.12, 0.72, chroma)), 0.0, 1.0);

        // The light, from straight above: a faint shade inside the lit edge and along the flanks, a sheen, a thin line.
        float depth = max(-d, 0.0) / dp;
        float bright = abs(n.y * n.y * n.y);
        float shade = smoothstep(0.0, 7.0, depth) * (1.0 - smoothstep(7.0, 18.0, depth));
        c *= 1.0 - 0.019 * (max(-n.y, 0.0) * shade + (1.0 - abs(n.y)) * (1.0 - smoothstep(5.0, 17.0, depth)));
        c += (1.0 - c) * light.y * bright * max(1.0 - depth / 6.0, 0.0);
        c = min(c + 0.65 * light.x * bright * (1.0 - smoothstep(0.35, 1.02, depth)), 1.0);

        float cover = 1.0 - smoothstep(-0.8, 0.8, d);
        float line = 0.6 * light.z * mix(light.w, 1.0, 1.0 - abs(n.y)) * (1.0 - smoothstep(0.2, 0.85, max(d, 0.0) / dp));
        return half4(half3(c * cover), cover + line * (1.0 - cover));
    }
"""

/**
 * The lens a selection lifts into while it is held. The bar and the page pass round it, not magnified; the labels are
 * magnified by 1.16, take the accent colour, and curl in at the rim, where the colours part.
 *
 * [ground] paints the page and the bar without its labels, [labels] the labels alone in the accent colour, both in the
 * coordinates of this scope. Both go side by side into one picture, because an effect can read only one. The lens is
 * opaque: draw it over the bar's own labels. Resting pill + 16 dp each way is its size; [lift] runs 0…1. Android 13+.
 */
@RequiresApi(33)
fun DrawScope.drawTabLens(layer: GraphicsLayer, shader: RuntimeShader, topLeft: Offset, size: Size, lift: Float, tone: GlassTone, ground: DrawScope.() -> Unit, labels: DrawScope.() -> Unit) {
    val pad = ceil(24.dp.toPx())
    val apart = ceil(size.width + pad * 2)
    val height = ceil(size.height + pad * 2)
    layer.record(IntSize((apart * 2).toInt(), height.toInt())) {
        clipRect(0f, 0f, apart, height) { translate(pad - topLeft.x, pad - topLeft.y) { ground() } }
        clipRect(apart, 0f, apart * 2, height) { translate(apart + pad - topLeft.x, pad - topLeft.y) { labels() } }
    }
    shader.setFloatUniform("size", size.width, size.height)
    shader.setFloatUniform("pad", pad)
    shader.setFloatUniform("dp", density)
    shader.setFloatUniform("apart", apart)
    shader.setFloatUniform("lift", lift.coerceIn(0.001f, 1f))
    shader.setFloatUniform("zoom", 1f + 0.16f * lift)
    shader.setFloatUniform("light", tone.shine, tone.sheen, tone.hairline, tone.hairlineCap)
    layer.renderEffect = RenderEffect.createRuntimeShaderEffect(shader, "pictures").asComposeRenderEffect()
    translate(topLeft.x - pad, topLeft.y - pad) { drawLayer(layer) }
}

@RequiresApi(33)
@Composable
fun rememberTabLensShader(): RuntimeShader = remember { RuntimeShader(TAB_LENS) }

private const val TAB_LENS = """
    uniform shader pictures;             // left half: the ground; right half: the labels
    uniform float2 size;
    uniform float pad, dp, apart, lift, zoom;
    uniform float4 light;

    float3 capsule(float2 p, float2 h) { // xy: the way out, z: how far out (negative inside)
        float r = min(h.x, h.y);
        float2 v = p - clamp(p, r - h, h - r);
        float l = length(v);
        return float3(l > 1e-4 ? v / l : float2(0.0, -1.0), l - r);
    }
    float curve(float within, float band) {
        float t = clamp(within / max(band, 1e-4), 0.0, 1.0);
        return 1.0 - sqrt(t * (2.0 - t));
    }
    float2 place(float2 p) { return pad + size * 0.5 + p * dp; }
    float3 seen(float2 p, float2 h) {
        float3 f = capsule(p, h);
        if (f.z >= 0.0) return pictures.eval(place(p)).rgb;
        float within = -f.z;
        float tall = 2.0 * min(h.x, h.y);
        float inner = min(60.0, 0.15 * tall) * lift * curve(within, min(0.1 * tall, 20.0) * lift);
        float below = 9.0 * lift * curve(within + inner, 36.0);
        float3 ground = pictures.eval(place(p + f.xy * (below * lift - inner))).rgb;
        float bend = 0.2 * tall * lift * curve(within, 0.16 * tall);
        float curl = 17.5 * lift * curve(within + bend, 11.2);
        float4 label = pictures.eval(place((p - f.xy * (bend + curl)) / zoom) + float2(apart, 0.0));
        return label.rgb + ground * (1.0 - label.a);
    }
    half4 main(float2 at) {
        if (at.x > apart - 1.0) return half4(0.0);
        float2 h = size * 0.5 / dp;
        float2 p = (at - pad) / dp - h;
        float3 f = capsule(p, h);
        float2 n = f.xy;
        float cover = 1.0 - smoothstep(-0.8, 0.8, f.z * dp);

        // Outside: a soft ring of shadow just past the lower edge, and the hairline.
        float drop = capsule(p - float2(0.0, 8.0), h).z;
        float soft = mix(2.0, 6.0, lift);
        float dark = 0.1 * lift * (smoothstep(-soft, soft, drop + 4.0) - smoothstep(-soft, soft, drop));
        dark += 0.6 * light.z * mix(light.w, 1.0, 1.0 - abs(n.y)) * (1.45 + 0.6 * abs(n.y)) * lift * (1.0 - smoothstep(0.2, 0.85, max(f.z, 0.0)));
        if (cover <= 0.0) return half4(0.0, 0.0, 0.0, min(dark, 0.95));

        float3 c = seen(p, h);
        float depth = max(-f.z, 0.0);
        if (depth < 14.0) {
            // The colours part along the rim: seven pictures, each in its share of the spectrum.
            float2 w = float2(-0.2588 * n.x + 0.9659 * n.y, 0.9659 * n.x + 0.2588 * n.y) * (2.0 * min(h.x, h.y) * lift / 57.0);
            float3 a1 = seen(p + w, h), a2 = seen(p + 2.0 * w, h), a3 = seen(p + 3.0 * w, h);
            float3 b1 = seen(p - w, h), b2 = seen(p - 2.0 * w, h), b3 = seen(p - 3.0 * w, h);
            float3 parted = float3((a1.r + 2.0 * a2.r + 3.0 * a3.r) / 6.0,
                (3.0 * c.g + 2.0 * (a1.g + b1.g) + a2.g + b2.g) / 9.0,
                (b1.b + 2.0 * b2.b + 3.0 * b3.b) / 6.0);
            c = mix(c, parted, (1.0 - depth / 14.0) * lift);
        }
        float rimmed = lift * (1.0 - smoothstep(0.16, 0.4, depth / min(h.x, h.y)));
        float bright = abs(n.y * n.y * n.y);
        c += rimmed * (1.0 - c) * light.y * bright * max(1.0 - depth / 6.0, 0.0);
        c = min(c + 0.65 * rimmed * light.x * bright * (1.0 - smoothstep(0.35, 1.02, depth)), 1.0);
        return half4(half3(c * cover), cover + dark * (1.0 - cover));
    }
"""
