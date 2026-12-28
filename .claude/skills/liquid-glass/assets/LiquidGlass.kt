// Liquid Glass for Jetpack Compose, fitted to screenshots of iOS 26. One file, no dependencies but Compose.
//
//   val page = rememberBackdrop()
//   Box {
//       Feed(Modifier.glassSource(page))                                          // what the glass sees
//       Bar(Modifier.align(Alignment.BottomCenter).glass(page, GlassStyle.control))  // the glass, a capsule by default
//       Menu(Modifier.glass(page, GlassStyle.menu, 32.dp))
//   }
//
// The lens that lifts out of a tab bar is LensPainter; how it moves is in LensMotion.kt.
// Convert dp to px BEFORE GraphicsLayer.record { }: inside it, toPx() can recurse until the stack is full.
// Draw a layer that has an effect only through confined(): an effect has no end of its own and would cover the screen.
package glass

import android.graphics.BlurMaskFilter
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.LinearGradient
import android.graphics.Paint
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.ShaderBrush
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
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.ln
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Liquid Glass for Android.
 *
 * iOS 26 draws its bars and buttons as a material that softens what is behind it, bends it at the rim and catches the
 * light there. Android has no equivalent, so this builds one: [glassSource] records the content behind the glass into a
 * GPU layer, and [glass] draws that layer again inside its own shape, through a blur and a shader. Both layers live on
 * the GPU, so the glass follows scrolling without copying any bitmaps.
 *
 * - Android 13+: the whole material.
 * - Android 12: the blur and its tones, without the bend (runtime shaders don't exist yet).
 * - Older: a plain plate, since the system can't blur.
 *
 * How strong everything is was measured on screenshots of this app on iOS 26, where the system draws the glass. The bend
 * follows github.com/unzoid/liquid-glass (MIT, see THIRD-PARTY.md).
 */
class Backdrop internal constructor(internal val layer: GraphicsLayer) {
    internal var coordinates: LayoutCoordinates? = null

    /** Where [me] begins in the picture. */
    internal fun offsetOf(me: LayoutCoordinates): Offset = coordinates?.takeIf { it.isAttached }?.localPositionOf(me, Offset.Zero) ?: Offset.Zero
}

internal val canSample get() = Build.VERSION.SDK_INT >= 31
internal val canBend get() = Build.VERSION.SDK_INT >= 33

@Composable
fun rememberBackdrop(): Backdrop {
    val layer = rememberGraphicsLayer()
    return remember(layer) { Backdrop(layer) }
}

/** Marks the content that glass elements using [backdrop] will see behind them. The glass itself must not be part of it. */
fun Modifier.glassSource(backdrop: Backdrop): Modifier =
    if (!canSample) this
    else this
        .onGloballyPositioned { backdrop.coordinates = it }
        .drawWithContent {
            backdrop.layer.record { this@drawWithContent.drawContent() }
            drawLayer(backdrop.layer)
        }

// region Material

/**
 * How glass turns what is behind it into its own tones. Brightness is squeezed into a narrow band while colour is kept,
 * so text stays readable on it and the page behind it stays recognizable.
 */
class Tone private constructor(
    /** Brightness becomes lift + luma × (gain − curve × luma). */
    val lift: Float, val gain: Float, val curve: Float, val saturation: Float,
    /** How much of white there is on the outermost point of the rim. */
    val rim: Float,
) {
    /** What the glass looks like on a page of a single colour. */
    fun over(page: Color): Color {
        val luma = 0.2126f * page.red + 0.7152f * page.green + 0.0722f * page.blue
        val light = lift + luma * (gain - curve * luma)
        val rgb = listOf(page.red, page.green, page.blue)
        // The stronger a colour, the less of it.
        val strong = ((rgb.max() - rgb.min() - 0.12f) / 0.6f).coerceIn(0f, 1f).let { it * it * (3 - 2 * it) }
        val parts = rgb.map { (it - luma) * saturation * (1 - 0.38f * strong) }
        val room = minOf(1f, (1 - light) / parts.max().coerceAtLeast(1e-4f), light / -parts.min().coerceAtMost(-1e-4f)) * 0.3f + 0.7f
        fun part(i: Int) = (light + parts[i] * room).coerceIn(0f, 1f)
        return Color(part(0), part(1), part(2))
    }

    companion object {
        /** iOS: page 245 becomes 251, gray 230 becomes 248, an orange icon (218, 116, 93) a pale peach (255, 233, 218), a light blue page (194, 223, 254) an icy (229, 248, 255). */
        val light = Tone(0.875f, 0.085f, -0.027f, 0.90f, 1f)
        /** iOS: black becomes 19, gray 81 becomes 55. */
        val dark = Tone(0.0745f, 0.47f, 0.14f, 0.63f, 0.134f)
        /** Menus are hardly brighter than the page: 245 becomes 243, a gray card at 166 becomes 231. Their rim sets them off. */
        val lightMenu = Tone(0.80f, 0.16f, 0f, 0.80f, 1f)
        val darkMenu = Tone(0.125f, 0.17f, 0f, 0.63f, 0.134f)

        val current: Tone @Composable get() = if (isSystemInDarkTheme()) dark else light
    }
}

/** The shadow under a piece of glass: how far down, how soft (a deviation) and how strong. */
class Cast(val y: Dp, val softness: Dp, val alpha: Float) {
    companion object {
        val none = Cast(0.dp, 1.dp, 0f)
        /** Wide and faint, under everything that floats. */
        val floating = Cast(8.dp, 17.dp, 0.07f)
        /** Under menus and panels, which stand highest. */
        val raised = Cast(12.dp, 26.dp, 0.14f)
    }
}

class GlassStyle(
    val tone: Tone,
    val cast: Cast,
    /** How far the blur reaches, as a deviation. */
    val frost: Dp,
    /** Laid over what shows through: the more there is to read on the glass, the calmer it has to be. */
    val veil: Color = Color.Transparent,
    /** A haze has no rim: it neither bends nor catches light. */
    val hasRim: Boolean = true,
) {
    companion object {
        private val lightControl = GlassStyle(Tone.light, Cast.floating, 2.1.dp)
        private val darkControl = GlassStyle(Tone.dark, Cast.floating, 2.1.dp)
        private val lightMenu = GlassStyle(Tone.lightMenu, Cast.raised, 5.dp)
        private val darkMenu = GlassStyle(Tone.darkMenu, Cast.raised, 5.dp)
        private val lightPanel = GlassStyle(Tone.light, Cast.raised, 12.dp, Color.White.copy(alpha = 0.30f))
        private val darkPanel = GlassStyle(Tone.darkMenu, Cast.raised, 12.dp, Color(0xFF1C1C1E).copy(alpha = 0.50f))

        /** The tab bar, round buttons, capsules. */
        val control: GlassStyle @Composable get() = if (isSystemInDarkTheme()) darkControl else lightControl
        /** Menus. */
        val menu: GlassStyle @Composable get() = if (isSystemInDarkTheme()) darkMenu else lightMenu
        /** Questions and pickers: calm enough to read and work on. */
        val panel: GlassStyle @Composable get() = if (isSystemInDarkTheme()) darkPanel else lightPanel

        /** The blur under the clock and the buttons at the top. */
        @Composable
        fun haze(page: Color) = remember(page) { GlassStyle(Tone.light, Cast.none, 12.dp, page.copy(alpha = 0.72f), hasRim = false) }
    }
}

// endregion
// region Shape

/**
 * Apple's corners. A corner of [radius] begins to bend earlier than a circle would, by how much depends on the room its
 * sides leave: [x] and [y] say how far it reaches along them, [exponent] how it bends, 2 being a circle. Fitted to the
 * outlines of a menu and of a capsule on iOS 26.
 */
internal class Corner(size: Size, radius: Float) {
    val x: Float
    val y: Float
    val exponent: Float

    init {
        val r = minOf(radius, size.minDimension / 2).coerceAtLeast(0.01f)
        val short = minOf(1.45f * r, size.minDimension / 2)
        val long = minOf(1.45f * r, 1.24f * short, size.maxDimension / 2)
        x = if (size.width >= size.height) long else short
        y = if (size.width >= size.height) short else long
        // The middle of the corner stays where that of a circle would be.
        exponent = (-ln(2f) / ln(1 - 0.29289f * r / sqrt(x * y)))
    }

    /** The whole outline, beginning at [at]. */
    fun path(size: Size, at: Offset = Offset.Zero) = Path().apply {
        val steps = 20
        // One quarter: from the side at the right to the side at the top, measured from the middle of the corner.
        val bend = List(steps + 1) { i ->
            val angle = i * PI.toFloat() / 2 / steps
            Offset(x * cos(angle).coerceAtLeast(0f).pow(2 / exponent), y * sin(angle).coerceAtLeast(0f).pow(2 / exponent))
        }
        val right = at.x + size.width - x; val left = at.x + x; val top = at.y + y; val bottom = at.y + size.height - y
        bend.forEachIndexed { i, p -> if (i == 0) moveTo(right + p.x, top - p.y) else lineTo(right + p.x, top - p.y) }
        for (p in bend.asReversed()) lineTo(left - p.x, top - p.y)
        for (p in bend) lineTo(left - p.x, bottom + p.y)
        for (p in bend.asReversed()) lineTo(right + p.x, bottom + p.y)
        close()
    }
}

/** The outline of glass at [rect]. [corner] defaults to a capsule. */
internal fun glassPath(rect: Rect, corner: Float = Float.MAX_VALUE) = Corner(rect.size, corner).path(rect.size, rect.topLeft)

/** The way out at a point (xy) and how far out it is (z, negative inside), all in the unit of the sizes given. */
internal const val FIELD = """
    float3 field(float2 p, float2 h, float3 corner) {
        float2 side = float2(p.x < 0.0 ? -1.0 : 1.0, p.y < 0.0 ? -1.0 : 1.0);
        float2 q = abs(p) - h + corner.xy;
        if (q.x <= 0.0 || q.y <= 0.0) {
            float2 d = abs(p) - h;
            return d.x > d.y ? float3(side.x, 0.0, d.x) : float3(0.0, side.y, d.y);
        }
        float2 m = q / corner.xy;
        float e = pow(pow(m.x, corner.z) + pow(m.y, corner.z), 1.0 / corner.z);
        float2 slope = pow(m / e, float2(corner.z - 1.0)) / corner.xy;
        float steep = length(slope);
        return float3(side * slope / steep, (e - 1.0) / steep);
    }
"""

// endregion
// region Painting

/** Draws one piece of glass, wherever and in whatever size it is asked for. Keeps what is costly to make until it has to change. */
class GlassPainter internal constructor(private val layer: GraphicsLayer) {
    private var made: Any? = null
    private val shadow = Paint(Paint.ANTI_ALIAS_FLAG)
    private var outline = Path()

    /**
     * Glass at [rect] over [sources], the lowest first. [offsets] say where this scope begins in each of them.
     * [corner] is limited to a capsule. [presence] fades all of it.
     */
    fun draw(scope: DrawScope, style: GlassStyle, sources: List<Backdrop>, offsets: List<Offset>, rect: Rect, corner: Float, presence: Float = 1f) = with(scope) {
        if (rect.width < 1f || rect.height < 1f || presence <= 0f) return@with
        val radius = minOf(corner, rect.minDimension / 2)
        val sees = canSample && sources.isNotEmpty() && offsets.size == sources.size
        val softness = style.frost.toPx()
        // Room for the blur to gather from, or it would run out of picture at the edge.
        val pad = if (sees) ceil(softness * 2.5f) else ceil(2 * density)
        val isNew = renew(listOf(rect.size, radius, style, density, sees))
        if (isNew) outline = Corner(rect.size, radius).path(rect.size)
        if (style.cast.alpha > 0f) cast(style.cast, rect, radius, presence, isNew)
        when {
            !sees -> plate(style, null, rect, presence)
            !style.hasRim || canBend -> {
                picture(sources, offsets, rect, pad)
                if (isNew) {
                    val blur = softened(softness)
                    layer.renderEffect = (if (style.hasRim) RenderEffect.createChainEffect(RenderEffect.createRuntimeShaderEffect(lens(style, rect.size, radius, pad, density), "page"), blur) else blur).asComposeRenderEffect()
                }
                layer.alpha = presence
                if (style.hasRim) confined(rect, pad) { drawLayer(layer) }
                else translate(rect.left, rect.top) {
                    clipPath(outline) { translate(-pad, -pad) { drawLayer(layer) } }
                    drawPath(outline, style.veil, presence)
                }
            }
            else -> {
                picture(sources, offsets, rect, pad)
                if (isNew) layer.renderEffect = RenderEffect.createColorFilterEffect(ColorMatrixColorFilter(style.tone.colorMatrix()), softened(softness)).asComposeRenderEffect()
                layer.alpha = presence
                translate(rect.left, rect.top) {
                    clipPath(outline) { translate(-pad, -pad) { drawLayer(layer) } }
                    drawPath(outline, style.veil, presence)
                    rim(style.tone, presence)
                }
            }
        }
    }

    /** The same glass on a page of a single colour, where there is nothing behind it to bend. */
    fun drawOn(scope: DrawScope, style: GlassStyle, page: Color, rect: Rect, corner: Float) = with(scope) {
        if (rect.width < 1f || rect.height < 1f) return@with
        val radius = minOf(corner, rect.minDimension / 2)
        val isNew = renew(listOf(rect.size, radius, style, density, page))
        if (isNew) outline = Corner(rect.size, radius).path(rect.size)
        if (style.cast.alpha > 0f) cast(style.cast, rect, radius, 1f, isNew)
        if (!canBend) return@with plate(style, page, rect, 1f)
        val pad = ceil(2 * density)
        val colour = page.toArgb()
        val shader = lens(style, rect.size, radius, pad, density)
        shader.setInputShader("page", LinearGradient(0f, 0f, 1f, 0f, colour, colour, Shader.TileMode.CLAMP))
        confined(rect, pad) { drawRect(ShaderBrush(shader), size = Size(rect.width + pad * 2, rect.height + pad * 2)) }
    }

    /** Whatever is drawn in the shape last drawn, such as the light of a press. */
    fun inside(scope: DrawScope, at: Offset, block: DrawScope.() -> Unit) = with(scope) { translate(at.x, at.y) { clipPath(outline, block = block) } }

    private fun renew(key: Any): Boolean = (made != key).also { made = key }

    private fun DrawScope.picture(sources: List<Backdrop>, offsets: List<Offset>, rect: Rect, pad: Float) =
        layer.record(IntSize(ceil(rect.width + pad * 2).toInt(), ceil(rect.height + pad * 2).toInt())) {
            sources.forEachIndexed { i, source -> translate(pad - offsets[i].x - rect.left, pad - offsets[i].y - rect.top) { drawLayer(source.layer) } }
        }

    private fun DrawScope.cast(cast: Cast, rect: Rect, radius: Float, presence: Float, isNew: Boolean) {
        if (Build.VERSION.SDK_INT < 28) return
        if (isNew) shadow.maskFilter = BlurMaskFilter(radiusOf(cast.softness.toPx()), BlurMaskFilter.Blur.NORMAL)
        shadow.color = Color.Black.copy(alpha = cast.alpha * presence.coerceIn(0f, 1f)).toArgb()
        val drop = cast.y.toPx()
        drawIntoCanvas { it.nativeCanvas.drawRoundRect(rect.left, rect.top + drop, rect.right, rect.bottom + drop, radius, radius, shadow) }
    }

    /** No blur: a solid plate. See-through without a blur, words would lie on words. */
    private fun DrawScope.plate(style: GlassStyle, page: Color?, rect: Rect, presence: Float) = translate(rect.left, rect.top) {
        if (style.hasRim) {
            drawPath(outline, page?.let { style.tone.over(it) } ?: if (style.tone.lift < 0.5f) Color(0xFF242426) else Color(0xFFFAFAFB), presence)
            rim(style.tone, presence)
        } else drawPath(outline, style.veil.copy(alpha = 0.94f), presence)
    }

    private fun DrawScope.rim(tone: Tone, presence: Float) = clipPath(outline) {
        drawPath(outline, Color.White.copy(alpha = (0.9f * tone.rim * presence).coerceIn(0f, 1f)), style = Stroke(1.5f * density))
    }
}

@Composable
fun rememberGlassPainter(): GlassPainter {
    val layer = rememberGraphicsLayer()
    return remember(layer) { GlassPainter(layer) }
}

/** Android's blurs take a radius, not a deviation. */
internal fun radiusOf(deviation: Float) = maxOf(0.1f, (deviation - 0.5f) / 0.57735f)

@RequiresApi(31)
private fun softened(deviation: Float): RenderEffect = radiusOf(deviation).let { RenderEffect.createBlurEffect(it, it, Shader.TileMode.CLAMP) }

/** The same tones as one colour matrix, for Android 12. */
private fun Tone.colorMatrix(): ColorMatrix {
    val slope = gain - curve
    val colour = saturation * 0.8f
    val luma = floatArrayOf(0.2126f, 0.7152f, 0.0722f)
    return ColorMatrix(FloatArray(20) { i ->
        val row = i / 5
        when (val column = i % 5) {
            4 -> if (row < 3) lift * 255 else 0f
            3 -> if (row == 3) 1f else 0f
            else -> if (row == 3) 0f else luma[column] * (slope - colour) + if (row == column) colour else 0f
        }
    })
}

/** One program for all glass. An effect or a drawing keeps the values it was made with, so set them right before. */
@RequiresApi(33)
private object GlassProgram { val shader = RuntimeShader(GLASS) }

@RequiresApi(33)
private fun lens(style: GlassStyle, size: Size, radius: Float, pad: Float, density: Float) = GlassProgram.shader.apply {
    val tone = style.tone
    val corner = Corner(size, radius)
    setFloatUniform("size", size.width, size.height)
    setFloatUniform("pad", pad)
    setFloatUniform("corner", corner.x, corner.y, corner.exponent)
    setFloatUniform("dp", density)
    setFloatUniform("tone", tone.lift, tone.gain, tone.curve, tone.saturation)
    setFloatUniform("rim", tone.rim)
    setFloatUniform("veil", style.veil.red, style.veil.green, style.veil.blue, style.veil.alpha)
}

private const val GLASS = """
    uniform shader page;
    uniform float2 size;
    uniform float pad;
    uniform float3 corner;
    uniform float dp;
    uniform float4 tone;
    uniform float rim;
    uniform float4 veil;
$FIELD
    half4 main(float2 at) {
        float2 h = size * 0.5;
        float3 f = field(at - pad - h, h, corner);

        // The bend. At the very rim the glass shows what lies far inside it, a quarter of its height further in nothing has moved.
        float within = max(-f.z, 0.0);
        float shorter = min(size.x, size.y);
        float t = clamp(within / min(20.0 * dp, 0.25 * shorter), 0.0, 1.0);
        float pull = min(0.71 * shorter, 60.0 * dp) * (1.0 - sqrt(t * (2.0 - t)));
        float3 c = page.eval(at - f.xy * pull).rgb;

        // The tones. Where there is no room for all of a colour some of it is cut off, as on iOS, and the rest gets paler.
        float l = dot(c, float3(0.2126, 0.7152, 0.0722));
        float chroma = max(c.r, max(c.g, c.b)) - min(c.r, min(c.g, c.b));
        float lit = tone.x + l * (tone.y - tone.z * l);
        float3 hue = (c - l) * tone.w * (1.0 - 0.38 * smoothstep(0.12, 0.72, chroma));
        float room = min(1.0, min((1.0 - lit) / max(max(hue.r, max(hue.g, hue.b)), 1e-4), lit / max(-min(hue.r, min(hue.g, hue.b)), 1e-4)));
        c = mix(clamp(lit + hue * mix(1.0, room, 0.3), 0.0, 1.0), veil.rgb, veil.a);

        // The light on the rim: a line of white, all the way round.
        float depth = within / dp;
        c = mix(c, float3(1.0), rim * (1.0 - depth / 1.45) * (1.0 - smoothstep(0.95, 1.15, depth)));

        float cover = 1.0 - smoothstep(-0.7, 0.7, f.z);
        return half4(half3(c * cover), cover);
    }
"""

// endregion
// region Modifiers

/** Draws the element as glass over one or more [backdrops] (bottom one first). [corner] defaults to a capsule. */
@Composable
fun Modifier.glass(backdrops: List<Backdrop>, style: GlassStyle, corner: Dp = Dp.Infinity): Modifier {
    val painter = rememberGlassPainter()
    var offsets by remember { mutableStateOf(emptyList<Offset>()) }
    return onGloballyPositioned { me -> if (canSample) offsets = backdrops.map { it.offsetOf(me) } }.drawWithContent {
        painter.draw(this, style, backdrops, offsets, Rect(Offset.Zero, size), corner.inPixels(this))
        drawContent()
    }
}

@Composable
fun Modifier.glass(backdrop: Backdrop, style: GlassStyle, corner: Dp = Dp.Infinity): Modifier = glass(remember(backdrop) { listOf(backdrop) }, style, corner)

/** The same drop of glass on a plain [page]. */
@Composable
fun Modifier.glassOn(page: Color, style: GlassStyle, corner: Dp = Dp.Infinity): Modifier {
    val painter = rememberGlassPainter()
    return drawWithContent {
        painter.drawOn(this, style, page, Rect(Offset.Zero, size), corner.inPixels(this))
        drawContent()
    }
}

/**
 * Draws a picture that begins [pad] outside of [rect], but only [room] of it around [rect]. An effect has no end of its
 * own: not confined, every piece of glass would be worked out for all of the screen, which takes many times as long.
 */
internal inline fun DrawScope.confined(rect: Rect, pad: Float, room: Float = 2f, block: DrawScope.() -> Unit) =
    clipRect(rect.left - room, rect.top - room, rect.right + room, rect.bottom + room) { translate(rect.left - pad, rect.top - pad, block) }

internal fun Dp.inPixels(scope: DrawScope) = if (this == Dp.Infinity) Float.MAX_VALUE else with(scope) { toPx() }

// endregion

// region Lens

/**
 * The clear lens a selection lifts into while it is held. Two pictures show in it: the ground (the page and the bar
 * without its labels) passes round it, not magnified, so the bar's own edges bend in at the top and the bottom; the
 * labels, in the accent colour, are magnified and curl in at the rim, where the colours part.
 *
 * Before Android 13 it magnifies without bending. The optics and their figures are those of
 * github.com/unzoid/liquid-glass (MIT, see THIRD-PARTY.md).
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
        if (Build.VERSION.SDK_INT >= 28) {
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

// endregion
