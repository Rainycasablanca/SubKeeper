package com.subkeeper.app.ui.glass

import android.graphics.BlurMaskFilter
import android.graphics.Paint
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.graphics.takeOrElse
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerInputScope
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.subkeeper.app.ui.AppTheme
import com.subkeeper.app.ui.Label
import com.subkeeper.app.ui.LocalReduceMotion
import com.subkeeper.app.ui.Symbol
import com.subkeeper.app.ui.Type
import com.subkeeper.app.ui.drawsSoftShadows
import com.subkeeper.app.ui.rememberHaptics
import kotlin.math.abs
import kotlin.math.sign
import kotlin.math.sqrt

/** What floating buttons see behind them. Null where they lie on a plain page: there is nothing to see through. */
val LocalBackdrop = staticCompositionLocalOf<Backdrop?> { null }

/** What glass without a backdrop lies on. The page, unless told otherwise. */
val LocalGround = staticCompositionLocalOf { Color.Unspecified }

/** Soft shadow drawn only outside the shape, for things that are not glass themselves. */
fun Modifier.glassShadow(corner: Dp = Dp.Infinity, softness: Dp = 14.dp, y: Dp = 5.dp, alpha: Float = 0.10f): Modifier =
    if (!drawsSoftShadows) this else drawWithCache {
        val r = minOf(corner.let { if (it == Dp.Infinity) Float.MAX_VALUE else it.toPx() }, size.minDimension / 2)
        val shape = Path().apply { addRoundRect(RoundRect(0f, 0f, size.width, size.height, CornerRadius(r))) }
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.Black.copy(alpha = alpha).toArgb()
            maskFilter = BlurMaskFilter(softness.toPx() * 1.732f, BlurMaskFilter.Blur.NORMAL)
        }
        val drop = y.toPx()
        onDrawBehind {
            clipPath(shape, ClipOp.Difference) {
                drawIntoCanvas { it.nativeCanvas.drawRoundRect(0f, drop, size.width, size.height + drop, r, r, paint) }
            }
        }
    }

/** Glass over whatever is behind it, or the same glass on a plain page. */
@Composable
fun Modifier.floatingGlass(corner: Dp = Dp.Infinity): Modifier {
    val backdrop = LocalBackdrop.current
    return if (backdrop != null) glass(backdrop, GlassStyle.control, corner)
    else glassOn(LocalGround.current.takeOrElse { AppTheme.palette.page }, GlassStyle.control, corner)
}

// region Buttons

/**
 * What a finger does to a piece of glass. It swells, its width and height on springs of their own, so that it wobbles
 * like a drop when it is let go. It lights up where it was touched. And it follows a little way when it is pulled.
 */
private class Touch {
    private val wide = Swing()
    private val tall = Swing()
    private val light = Swing()
    private val pullX = Swing()
    private val pullY = Swing()
    private var isDown = false
    private var toX = 0f
    private var toY = 0f
    var at = Offset.Zero
        private set

    fun begin(at: Offset) { this.at = at; isDown = true; toX = 0f; toY = 0f }
    fun end() { isDown = false; toX = 0f; toY = 0f }

    /** All lengths in dp: how far the finger has come, where it is, and how large the glass is. */
    fun pull(way: Offset, now: Offset, size: Size) {
        val long = maxOf(size.width, size.height)
        // Small glass follows from the point it was pressed at, larger glass only once the finger is past its edge.
        val far = if (long <= 72) way else Offset(now.x - now.x.coerceIn(0f, size.width), now.y - now.y.coerceIn(0f, size.height))
        val limit = if (long <= 72) 4 + 0.15f * long else minOf(10f, 3 + 0.04f * long)
        toX = band(far.x, limit); toY = band(far.y, limit)
    }

    /** A rubber band: a short pull follows almost one to one, a long one never reaches the limit. */
    private fun band(way: Float, limit: Float) = sign(way) * limit * (1 - 1 / (abs(way) * 0.55f / limit + 1))

    fun step(dt: Float): Boolean {
        val down = if (isDown) 1f else 0f
        val a = wide.step(down, 0.37f, 0.42f, dt, 0.004f)
        val b = tall.step(down, 0.52f, 0.40f, dt, 0.004f)
        val c = if (isDown) light.step(1f, 0.24f, 0.8f, dt, 0.004f) else light.step(0f, 0.42f, 1f, dt, 0.004f)
        val d = pullX.step(toX, if (isDown) 0.2f else 0.5f, if (isDown) 1f else 0.58f, dt, 0.02f)
        val e = pullY.step(toY, if (isDown) 0.2f else 0.5f, if (isDown) 1f else 0.58f, dt, 0.02f)
        return a or b or c or d or e
    }

    val glow get() = light.x.coerceIn(0f, 1f)
    val moved get() = Offset(pullX.x, pullY.x)

    /** Six dp at each side at the most, and stretched along a pull, thinner across it. */
    fun scale(size: Size): Pair<Float, Float> {
        val swell = minOf(0.12f, 12 / maxOf(size.width, size.height, 1f))
        val most = if (maxOf(size.width, size.height) <= 72) 0.2f else 0.12f
        val x = 1 + minOf(most, 0.5f * abs(pullX.x) / size.width)
        val y = 1 + minOf(most, 0.5f * abs(pullY.x) / size.height)
        return (1 + swell * wide.x) * x / sqrt(y) to (1 + swell * tall.x) * y / sqrt(x)
    }
}

@Composable
private fun GlassButton(onClick: () -> Unit, enabled: Boolean, description: String?, modifier: Modifier, content: @Composable RowScope.() -> Unit) {
    val touch = remember { Touch() }
    val mover = rememberMover(touch::step)
    val still = LocalReduceMotion.current
    Row(
        modifier
            .pointerInput(enabled, still) {
                if (!enabled) return@pointerInput
                awaitEachGesture {
                    // Only watches. The click itself is the business of the modifier further in.
                    val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                    val area = Size(size.width / density, size.height / density)
                    touch.begin(down.position)
                    mover.wake()
                    try {
                        while (true) {
                            val change = awaitPointerEvent(PointerEventPass.Final).changes.firstOrNull { it.id == down.id } ?: break
                            // Lifted, or a page that scrolls has taken over.
                            if (!change.pressed || change.positionChanged() && change.isConsumed) break
                            if (!still) touch.pull((change.position - down.position) / density, change.position / density, area)
                        }
                    } finally {
                        touch.end()
                        mover.wake()
                    }
                }
            }
            .graphicsLayer {
                mover.follow()
                if (still) return@graphicsLayer
                val (x, y) = touch.scale(Size(size.width / density, size.height / density))
                scaleX = x; scaleY = y
                translationX = touch.moved.x * density; translationY = touch.moved.y * density
            }
            .floatingGlass()
            .drawWithContent {
                mover.follow()
                drawContent()
                if (touch.glow > 0.004f) drawLight(touch.at, touch.glow)
            }
            .clickable(remember { MutableInteractionSource() }, indication = null, enabled = enabled, role = Role.Button, onClick = onClick)
            .then(if (description != null) Modifier.semantics { contentDescription = description } else Modifier),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
        content = content,
    )
}

/** Under a finger all of the glass brightens, what is written on it included, and most of all where it was touched. */
private fun DrawScope.drawLight(at: Offset, strength: Float) {
    val radius = (0.9f * size.maxDimension).coerceIn(36.dp.toPx(), 180.dp.toPx())
    val light = Brush.radialGradient(listOf(Color.White.copy(alpha = 0.20f * strength), Color.White.copy(alpha = 0.09f * strength)), at, radius)
    drawPath(glassPath(Rect(Offset.Zero, size)), light)
}

@Composable
fun CircleButton(icon: ImageVector, label: String, modifier: Modifier = Modifier, size: Dp = 44.dp, glyph: Dp = 21.dp, turn: Float = 0f, tint: Color = AppTheme.palette.label, onClick: () -> Unit) {
    GlassButton(onClick, true, label, modifier.size(size)) { Symbol(icon, tint, glyph, Modifier.rotate(turn)) }
}

/** A capsule with a word on it. [color] defaults to the text color; sheets use the accent. */
@Composable
fun CapsuleButton(title: String, modifier: Modifier = Modifier, label: String? = null, color: Color = AppTheme.palette.label, enabled: Boolean = true, bold: Boolean = false, onClick: () -> Unit) {
    GlassButton(onClick, enabled, label, modifier.height(44.dp)) {
        Label(title, if (bold) Type.calloutBold else Type.calloutMedium, Modifier.padding(horizontal = 16.dp), if (enabled) color else AppTheme.palette.tertiary)
    }
}

// endregion
// region Rows of choices

/** Follows one finger over a row of choices until it is lifted, or until a page that scrolls claims it. Where nothing is to move, the lens stays down. */
private suspend fun PointerInputScope.choose(motion: LensMotion, mover: Mover, still: Boolean, scrolls: Boolean, reach: Dp, onPass: () -> Unit, onChoose: (Int) -> Unit) = awaitEachGesture {
    val down = awaitFirstDown()
    down.consume()
    motion.press(down.position.x / density, down.position.y / density)
    if (!still) mover.wake()
    var at = down.position
    var over = motion.over
    var isLifted = false
    var isMine = !scrolls
    try {
        while (true) {
            val change = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: break
            if (change.isConsumed) break
            at = change.position
            if (!change.pressed) { isLifted = true; change.consume(); break }
            val way = at - down.position
            if (abs(way.x) > viewConfiguration.touchSlop && abs(way.x) > abs(way.y)) isMine = true
            if (!isMine) continue
            motion.move(at.x / density, at.y / density)
            if (motion.over != over) { over = motion.over; onPass() }
            change.consume()
        }
    } finally {
        // Letting go well above or below means "never mind".
        val chooses = isLifted && at.y > -reach.toPx() && at.y < size.height + reach.toPx()
        val target = motion.release(chooses)
        if (still) motion.rest(target)
        mover.wake()
        if (chooses) onChoose(target)
    }
}

/** Where the lens is now, in pixels. */
private fun DrawScope.rectOf(motion: LensMotion) = rectAt(Offset(motion.lensX * density, size.height / 2), Size(motion.lensWidth * density, motion.lensHeight * density))

/** What is written on a row of choices, twice: plain everywhere but under the selection, and in its own colour there. The change of colour is cut to the shape of the glass. */
private fun Modifier.outsideOf(motion: LensMotion, mover: Mover) = drawWithContent {
    mover.follow()
    clipPath(glassPath(rectOf(motion)), ClipOp.Difference) { this@drawWithContent.drawContent() }
}

class GlassTab(val title: String, val icon: ImageVector)

object TabBar {
    val height = 62.dp
    val inset = 4.dp
    /** Room around the picture of the bar, for its shadow. */
    internal val room = 44.dp
}

/**
 * Floating glass tab bar. A press lifts the selection into a clear lens that magnifies what is under it in the accent
 * color. It follows the finger and lands on a tab, while the bar swells and stretches after a finger that leaves it.
 * [fade] is what lies between the page and the bar, beside the glass.
 */
@Composable
fun LiquidTabBar(tabs: List<GlassTab>, selected: Int, backdrop: Backdrop, fade: Backdrop, item: Dp, modifier: Modifier = Modifier, onSelect: (Int) -> Unit) {
    val palette = AppTheme.palette
    val haptics = rememberHaptics()
    val still = LocalReduceMotion.current
    val motion = remember(tabs.size, item) { LensMotion(LensMotion.tabs, tabs.size, item.value, TabBar.inset.value, TabBar.height.value, selected) }
    val mover = rememberMover(motion::step)
    val select by rememberUpdatedState(onSelect)
    val tone = Tone.current
    val bar = rememberGraphicsLayer()
    val bright = rememberGraphicsLayer()
    val lens = rememberLensPainter()
    var offsets by remember { mutableStateOf(listOf(Offset.Zero, Offset.Zero)) }
    LaunchedEffect(selected, motion) { if (still) motion.rest(selected) else motion.select(selected); mover.wake() }

    Box(
        modifier.size(item * tabs.size + TabBar.inset * 2, TabBar.height)
            .onGloballyPositioned { me -> if (canSample) offsets = listOf(backdrop.offsetOf(me), fade.offsetOf(me)) }
            .pointerInput(motion, still) {
                choose(motion, mover, still, scrolls = false, 60.dp, haptics::tick) { select(it) }
            }
            .graphicsLayer {
                mover.follow()
                translationX = motion.barX * density; translationY = motion.barY * density
                scaleX = motion.barScaleX; scaleY = motion.barScaleY
            },
    ) {
        // Kept as a picture, for the lens looks at it as well.
        Box(Modifier.fillMaxSize().drawWithContent {
            val room = TabBar.room.toPx()
            bar.record(IntSize((size.width + room * 2).toInt(), (size.height + room * 2).toInt())) { translate(room, room) { this@drawWithContent.drawContent() } }
            translate(-room, -room) { drawLayer(bar) }
        }.glass(backdrop, GlassStyle.control))
        TabLabels(tabs, item, palette.label, Modifier.outsideOf(motion, mover)) { i ->
            semantics(mergeDescendants = true) {
                role = Role.Tab
                this.selected = i == selected
                contentDescription = tabs[i].title
                onClick { select(i); true }
            }
        }
        val pill = palette.label.copy(alpha = 0.085f)
        TabLabels(tabs, item, palette.accent, Modifier.clearAndSetSemantics { }.drawWithContent {
            mover.follow()
            bright.record { this@drawWithContent.drawContent() }
            val rect = rectOf(motion)
            val shape = glassPath(rect)
            drawPath(shape, pill, 1 - motion.presence)
            flat(shape, bright, 1 - motion.presence)
            val room = TabBar.room.toPx()
            lens.draw(this, tone, rect, motion.rise, motion.presence, LensMotion.tabs.zoom, ground = {
                if (canSample) listOf(backdrop, fade).forEachIndexed { i, source -> translate(-offsets[i].x, -offsets[i].y) { drawLayer(source.layer) } }
                translate(-room, -room) { drawLayer(bar) }
            }, labels = { drawLayer(bright) })
        }) { this }
    }
}

/** The selection's own labels as they are at rest. They give way to those in the lens, or both would show at once. */
private fun DrawScope.flat(shape: Path, labels: GraphicsLayer, presence: Float) {
    if (presence <= 0f) return
    drawContext.canvas.saveLayer(shape.getBounds(), androidx.compose.ui.graphics.Paint().apply { alpha = presence })
    clipPath(shape) { drawLayer(labels) }
    drawContext.canvas.restore()
}

@Composable
private fun TabLabels(tabs: List<GlassTab>, item: Dp, color: Color, modifier: Modifier, tab: Modifier.(Int) -> Modifier) {
    Row(modifier.fillMaxSize().padding(horizontal = TabBar.inset)) {
        tabs.forEachIndexed { i, it ->
            Column(
                Modifier.width(item).fillMaxHeight().tab(i),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(2.dp, Alignment.CenterVertically),
            ) {
                Symbol(it.icon, color, 25.dp)
                Label(it.title, Type.tab, Modifier.padding(horizontal = 2.dp), color, shrinksTo = 0.7f)
            }
        }
    }
}

/** Capsule segmented control. Its selection travels as a lens, which magnifies the words it passes, and lands as a white pill. */
@Composable
fun <T> LiquidSegmented(options: List<T>, selection: T, label: (T) -> String, modifier: Modifier = Modifier, onSelect: (T) -> Unit) {
    val palette = AppTheme.palette
    val haptics = rememberHaptics()
    val still = LocalReduceMotion.current
    val tone = Tone.current
    val ground = LocalGround.current.takeOrElse { palette.surface }
    val select by rememberUpdatedState(onSelect)
    val current by rememberUpdatedState(selection)
    val selected = options.indexOf(selection).coerceAtLeast(0)
    val bright = rememberGraphicsLayer()
    val lens = rememberLensPainter()
    BoxWithConstraints(modifier.fillMaxWidth().height(34.dp)) {
        val item = (maxWidth - 4.dp) / options.size
        val motion = remember(options.size, item) { LensMotion(LensKind(item.value * 0.12f, 11f, 1.12f, 0.45f, 0.75f, pulls = false), options.size, item.value, 2f, 34f, selected) }
        val mover = rememberMover(motion::step)
        LaunchedEffect(selected, motion) { if (still) motion.rest(selected) else motion.select(selected); mover.wake() }

        @Composable
        fun Words(bold: Boolean, modifier: Modifier, each: Modifier.(Int) -> Modifier) = Row(modifier.fillMaxSize().padding(2.dp)) {
            options.forEachIndexed { i, option ->
                Box(Modifier.weight(1f).fillMaxHeight().each(i), Alignment.Center) { Label(label(option), Type.style(14f, if (bold) 600 else 500, 18f)) }
            }
        }
        fun DrawScope.track(area: Size) = drawRoundRect(palette.fill, size = area, cornerRadius = CornerRadius(area.height / 2))

        Words(false, Modifier.drawBehind { track(size) }.pointerInput(motion, still) {
            choose(motion, mover, still, scrolls = true, 40.dp, haptics::tick) {
                if (options[it] != current) haptics.tick()
                select(options[it])
            }
        }.outsideOf(motion, mover)) { i ->
            semantics(mergeDescendants = true) { role = Role.Tab; this.selected = i == selected; onClick { select(options[i]); true } }
        }
        Words(true, Modifier.clearAndSetSemantics { }.drawWithContent {
            mover.follow()
            bright.record { this@drawWithContent.drawContent() }
            val rect = rectOf(motion)
            pill(rect, palette.segment, 1 - motion.presence)
            flat(glassPath(rect), bright, 1 - motion.presence)
            val area = size
            lens.draw(this, tone, rect, motion.rise, motion.presence, 1.12f, ground = {
                drawRect(ground, Offset(-area.width, -area.height), area * 3f)
                track(area)
            }, labels = { drawLayer(bright) })
        }) { this }
    }
}

// endregion
// region Switch

/** Where the thumb of a switch is (0 off, 1 on) and how far it has turned from white into glass. */
private class ThumbMotion(isOn: Boolean) {
    var target = if (isOn) 1f else 0f
    var isHeld = false
    private var raisedFor = 1f
    private val place = Swing(target)
    private val lift = Swing()
    val at get() = place.x
    val rise get() = lift.x.coerceIn(0f, 1f)

    fun hold() { isHeld = true; raisedFor = 0f }

    fun step(dt: Float): Boolean {
        raisedFor += dt
        val a = place.step(target, if (isHeld) 0.2f else 0.4f, 0.8f, dt, 0.002f)
        // Glass while it is held and while it crosses, for long enough to be seen.
        val isUp = isHeld || raisedFor < 0.2f || abs(place.x - target) > 0.06f
        val b = lift.step(if (isUp) 1f else 0f, if (isUp) 0.22f else 0.36f, 1f, dt, 0.004f)
        return a || b || isUp
    }

    fun rest() { place.settle(target); lift.settle(0f); isHeld = false }
}

/** iOS-style switch: the thumb swells into a clear lens while it is held or crosses the track, and settles white. */
@Composable
fun LiquidSwitch(checked: Boolean, label: String, onChange: (Boolean) -> Unit) {
    val palette = AppTheme.palette
    val haptics = rememberHaptics()
    val still = LocalReduceMotion.current
    val tone = Tone.current
    val ground = LocalGround.current.takeOrElse { palette.surface }
    val motion = remember { ThumbMotion(checked) }
    val mover = rememberMover(motion::step)
    val lens = rememberLensPainter()
    val isOn by rememberUpdatedState(checked)
    val change by rememberUpdatedState(onChange)
    fun set(value: Boolean) { if (value != isOn) { haptics.toggle(value); change(value) } }
    LaunchedEffect(checked) { motion.target = if (checked) 1f else 0f; if (still) motion.rest(); mover.wake() }
    Box(
        Modifier.size(64.dp, 28.dp)
            .pointerInput(still) {
                awaitEachGesture {
                    val down = awaitFirstDown()
                    down.consume()
                    val travel = 22 * density
                    val start = motion.target
                    var isDragged = false
                    var isLifted = false
                    if (!still) motion.hold()
                    mover.wake()
                    try {
                        while (true) {
                            val now = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: break
                            if (now.isConsumed) break
                            if (!now.pressed) { isLifted = true; now.consume(); break }
                            val way = now.position - down.position
                            if (abs(way.x) > viewConfiguration.touchSlop && abs(way.x) > abs(way.y)) isDragged = true
                            if (isDragged) { motion.target = (start + way.x / travel).coerceIn(0f, 1f); now.consume(); mover.wake() }
                        }
                    } finally {
                        val next = if (!isLifted) isOn else if (isDragged) motion.target > 0.5f else !isOn
                        motion.isHeld = false
                        motion.target = if (next) 1f else 0f
                        if (still) motion.rest()
                        mover.wake()
                        set(next)
                    }
                }
            }
            .semantics { role = Role.Switch; contentDescription = label; toggleableState = if (checked) ToggleableState.On else ToggleableState.Off; onClick { set(!isOn); true } }
            .drawBehind {
                mover.follow()
                val track = lerp(palette.fill, palette.green, motion.at.coerceIn(0f, 1f))
                val area = size
                fun DrawScope.track() = drawRoundRect(track, size = area, cornerRadius = CornerRadius(area.height / 2))
                track()
                val thumb = Size(38.dp.toPx(), 24.dp.toPx())
                val centre = Offset(2.dp.toPx() + thumb.width / 2 + 22.dp.toPx() * motion.at, size.height / 2)
                val swell = motion.rise
                pill(rectAt(centre, thumb), Color.White, 1 - swell, 3.dp, 0.18f)
                lens.draw(this, tone, rectAt(centre, Size(thumb.width * (1 + 0.42f * swell), thumb.height * (1 + 0.52f * swell))), swell, swell, 1f, ground = {
                    drawRect(ground, Offset(-area.width, -area.height), area * 3f)
                    track()
                }, labels = null)
            },
    )
}

/** An opaque pill with a small shadow, as thumbs are at rest. */
private fun DrawScope.pill(rect: Rect, color: Color, presence: Float, softness: Dp = 4.dp, shade: Float = 0.12f) {
    if (presence <= 0f) return
    val radius = rect.minDimension / 2
    if (drawsSoftShadows) {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.color = Color.Black.copy(alpha = shade * presence).toArgb()
            maskFilter = BlurMaskFilter(radiusOf(softness.toPx()), BlurMaskFilter.Blur.NORMAL)
        }
        val drop = 1.dp.toPx()
        drawIntoCanvas { it.nativeCanvas.drawRoundRect(rect.left, rect.top + drop, rect.right, rect.bottom + drop, radius, radius, paint) }
    }
    drawRoundRect(color, rect.topLeft, rect.size, CornerRadius(radius), alpha = presence)
}

// endregion
