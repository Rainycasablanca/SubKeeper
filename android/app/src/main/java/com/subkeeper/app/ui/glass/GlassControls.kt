package com.subkeeper.app.ui.glass

import android.graphics.BlurMaskFilter
import android.graphics.Paint
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.subkeeper.app.ui.AppTheme
import com.subkeeper.app.ui.Label
import com.subkeeper.app.ui.Motion
import com.subkeeper.app.ui.Symbol
import com.subkeeper.app.ui.Type
import com.subkeeper.app.ui.drawsSoftShadows
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt

/** What floating buttons see behind them. Null where they lie on a plain page: there is nothing to see through. */
val LocalBackdrop = staticCompositionLocalOf<Backdrop?> { null }

/** Soft shadow drawn only outside the shape, so it never muddies the see-through glass. */
fun Modifier.glassShadow(corner: Dp = Dp.Infinity, softness: Dp = 14.dp, y: Dp = 5.dp, alpha: Float = 0.10f): Modifier =
    if (!drawsSoftShadows) this else drawWithCache {
        val r = minOf(if (corner == Dp.Infinity) Float.MAX_VALUE else corner.toPx(), size.minDimension / 2)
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

/** Glass over whatever is behind it, or a bright drop of it on a plain page. */
@Composable
fun Modifier.floatingGlass(corner: Dp = Dp.Infinity, tint: Color? = null, glow: Float = 0f): Modifier {
    val backdrop = LocalBackdrop.current
    val base = if (tint != null) GlassStyle.tinted(tint) else GlassStyle.regular()
    val style = if (glow > 0) base.copy(tint = lerp(base.tint, Color.White.copy(alpha = base.tint.alpha), 0.35f * glow.coerceIn(0f, 1f))) else base
    return glassShadow(corner).then(if (backdrop != null) Modifier.glass(backdrop, style, corner) else Modifier.plate(style.tint, corner))
}

// region Buttons

/** A glass button that swells under the finger and springs back. */
@Composable
private fun GlassButton(
    onClick: () -> Unit, enabled: Boolean, description: String?, tint: Color?, modifier: Modifier, content: @Composable RowScope.() -> Unit,
) {
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val press by animateFloatAsState(if (pressed) 1f else 0f, spring(0.5f, 420f), label = "press")
    Row(
        modifier
            .graphicsLayer { val s = 1f + 0.12f * press; scaleX = s; scaleY = s }
            .floatingGlass(tint = tint, glow = press)
            .clickable(source, indication = null, enabled = enabled, role = Role.Button, onClick = onClick)
            .then(if (description != null) Modifier.semantics { contentDescription = description } else Modifier),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
        content = content,
    )
}

@Composable
fun CircleButton(icon: ImageVector, label: String, modifier: Modifier = Modifier, size: Dp = 44.dp, glyph: Dp = 21.dp, turn: Float = 0f, tint: Color = AppTheme.palette.label, onClick: () -> Unit) {
    GlassButton(onClick, true, label, null, modifier.size(size)) { Symbol(icon, tint, glyph, Modifier.rotate(turn)) }
}

/** A capsule with a word on it. [color] defaults to the text color; sheets use the accent. */
@Composable
fun CapsuleButton(title: String, modifier: Modifier = Modifier, label: String? = null, color: Color = AppTheme.palette.label, enabled: Boolean = true, bold: Boolean = false, onClick: () -> Unit) {
    GlassButton(onClick, enabled, label, null, modifier.height(44.dp)) {
        Label(title, if (bold) Type.calloutBold else Type.calloutMedium, Modifier.padding(horizontal = 16.dp), if (enabled) color else AppTheme.palette.tertiary)
    }
}

// endregion
// region Tab bar

class GlassTab(val title: String, val icon: ImageVector)

object TabBar {
    val height = 62.dp
    val inset = 4.dp
}

/**
 * Floating glass tab bar. Tap a tab, or hold and drag: the selection lifts into a clear droplet that magnifies and
 * bends the icons under it, follows the finger, and settles on the nearest tab when released.
 */
@Composable
fun LiquidTabBar(tabs: List<GlassTab>, selected: Int, backdrop: Backdrop, item: Dp, modifier: Modifier = Modifier, onSelect: (Int) -> Unit) {
    val scope = rememberCoroutineScope()
    val haptics = LocalHapticFeedback.current
    val position = remember { Animatable(selected.toFloat()) }
    val lift = remember { Animatable(0f) }
    var held by remember { mutableStateOf(false) }
    val select by rememberUpdatedState(onSelect)
    val current by rememberUpdatedState(selected)
    val bar = rememberBackdrop()
    val inset = TabBar.inset

    LaunchedEffect(selected) { if (!held) position.animateTo(selected.toFloat(), Motion.selection()) }

    BoxWithConstraints(
        modifier.size(item * tabs.size + inset * 2, TabBar.height).pointerInput(tabs.size) {
            val step = (size.width - inset.toPx() * 2) / tabs.size
            fun at(x: Float) = ((x - inset.toPx()) / step - 0.5f).coerceIn(0f, tabs.size - 1f)
            awaitEachGesture {
                val down = awaitFirstDown()
                down.consume()
                held = true
                // A quick tap only slides the selection over. The droplet is for a finger that stays.
                val rising = scope.launch { delay(90); lift.animateTo(1f, spring(0.62f, 700f)) }
                scope.launch { position.animateTo(at(down.position.x), Motion.selection()) }
                var place = down.position
                var dragging = false
                var over = at(place.x).roundToInt()
                var released = false
                try {
                    while (true) {
                        val change = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: break
                        if (abs(change.position.x - down.position.x) > viewConfiguration.touchSlop) dragging = true
                        if (dragging) {
                            val now = at(change.position.x)
                            if (now.roundToInt() != over) {
                                over = now.roundToInt()
                                haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
                            }
                            scope.launch { position.animateTo(now, spring(0.85f, 1400f)) }
                        }
                        place = change.position
                        change.consume()
                        if (!change.pressed) { released = true; break }
                    }
                } finally {
                    held = false
                    rising.cancel()
                    // Letting go well above or below the bar means "never mind".
                    val stays = !released || place.y < -60.dp.toPx() || place.y > 130.dp.toPx()
                    val target = if (stays) current else at(place.x).roundToInt()
                    if (!stays) select(target)
                    scope.launch { position.animateTo(target.toFloat(), Motion.selection()) }
                    scope.launch { delay(120); lift.animateTo(0f, spring(0.8f, 320f)) }
                }
            }
        },
    ) {
        val palette = AppTheme.palette
        val fill = palette.label.copy(alpha = 0.085f)

        /** Places a pill centred on the current position, swollen and stretched by how it moves. */
        fun Modifier.pill(growX: Dp, growY: Dp, stretches: Float) = this.layout { measurable, box ->
            val l = lift.value.coerceIn(0f, 1.2f)
            val stretch = minOf(abs(position.velocity) * 2.4f, 16f).dp * stretches * maxOf(l, 0.8f)
            val w = (item + growX * l + stretch).roundToPx()
            val h = (TabBar.height - inset * 2 + growY * l - stretch * 0.45f).roundToPx()
            val placeable = measurable.measure(Constraints.fixed(w, h))
            val cx = (inset + item * (position.value + 0.5f)).toPx()
            // Report the bar's own size: a child larger than its parent would be re-centred and end up too high.
            layout(box.maxWidth, box.maxHeight) { placeable.place((cx - w / 2f).roundToInt(), ((TabBar.height.toPx() - h) / 2f).roundToInt()) }
        }

        Box(Modifier.fillMaxSize().glassShadow(softness = 16.dp, y = 6.dp, alpha = 0.12f).glassSource(bar)) {
            Box(Modifier.fillMaxSize().glass(backdrop))
            Box(Modifier.pill(0.dp, 0.dp, 1f).graphicsLayer { alpha = 1f - lift.value.coerceIn(0f, 1f) }.background(fill, CircleShape))
            Row(Modifier.fillMaxSize().padding(horizontal = inset)) {
                tabs.forEachIndexed { i, tab ->
                    Column(
                        Modifier.width(item).fillMaxHeight().semantics(mergeDescendants = true) {
                            role = Role.Tab
                            this.selected = i == selected
                            contentDescription = tab.title
                            onClick { select(i); true }
                        },
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(2.dp, Alignment.CenterVertically),
                    ) {
                        val near = (1f - abs(position.value - i)).coerceIn(0f, 1f)
                        val color = lerp(palette.label, palette.accent, near)
                        Symbol(tab.icon, color, 25.dp)
                        Label(tab.title, Type.tab, Modifier.padding(horizontal = 2.dp), color, shrinksTo = 0.7f)
                    }
                }
            }
        }

        Box(
            Modifier.pill(18.dp, 20.dp, 1f)
                .graphicsLayer { alpha = lift.value.coerceIn(0f, 1f); compositingStrategy = CompositingStrategy.ModulateAlpha }
                .glassShadow(softness = 8.dp, y = 4.dp, alpha = 0.14f)
                .glass(remember(backdrop, bar) { listOf(backdrop, bar) }, GlassStyle.droplet),
        )
    }
}

// endregion
// region Switch and segmented control

/** iOS-style switch: the thumb swells into a droplet while it is pressed. */
@Composable
fun LiquidSwitch(checked: Boolean, label: String, onChange: (Boolean) -> Unit) {
    val palette = AppTheme.palette
    val haptics = LocalHapticFeedback.current
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val on by animateFloatAsState(if (checked) 1f else 0f, spring(0.75f, 500f), label = "switch")
    val press by animateFloatAsState(if (pressed) 1f else 0f, spring(0.6f, 500f), label = "thumb")
    val track = lerp(palette.fill, palette.green, on.coerceIn(0f, 1f))
    Box(
        Modifier.size(64.dp, 28.dp).background(track, CircleShape)
            .clickable(source, indication = null, role = Role.Switch) {
                haptics.performHapticFeedback(if (checked) HapticFeedbackType.ToggleOff else HapticFeedbackType.ToggleOn)
                onChange(!checked)
            }
            .semantics { contentDescription = label; toggleableState = if (checked) ToggleableState.On else ToggleableState.Off },
    ) {
        Box(
            Modifier.padding(2.dp).size(38.dp, 24.dp)
                .graphicsLayer { translationX = 22.dp.toPx() * on; scaleX = 1f + 0.18f * press; scaleY = 1f + 0.35f * press }
                .glassShadow(softness = 3.dp, y = 1.dp, alpha = 0.16f)
                .background(Color.White, CircleShape),
        )
    }
}

/** Capsule segmented control whose thumb slides between options. */
@Composable
fun <T> LiquidSegmented(options: List<T>, selection: T, label: (T) -> String, modifier: Modifier = Modifier, onSelect: (T) -> Unit) {
    val palette = AppTheme.palette
    val haptics = LocalHapticFeedback.current
    val index by animateFloatAsState(options.indexOf(selection).toFloat(), Motion.selection(), label = "segment")
    BoxWithConstraints(modifier.fillMaxWidth().height(34.dp).background(palette.fill, CircleShape).padding(2.dp)) {
        val item = maxWidth / options.size
        Box(
            Modifier.width(item).fillMaxHeight().graphicsLayer { translationX = item.toPx() * index }
                .glassShadow(softness = 4.dp, y = 1.dp, alpha = 0.10f).background(palette.segment, CircleShape),
        )
        Row(Modifier.fillMaxSize()) {
            options.forEach { option ->
                Box(
                    Modifier.weight(1f).fillMaxHeight()
                        .clickable(remember { MutableInteractionSource() }, indication = null, role = Role.Tab) {
                            if (option != selection) haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
                            onSelect(option)
                        }
                        .semantics { selected = option == selection },
                    contentAlignment = Alignment.Center,
                ) { Label(label(option), if (option == selection) Type.style(14f, 600, 18f) else Type.style(14f, 500, 18f)) }
            }
        }
    }
}

// endregion
