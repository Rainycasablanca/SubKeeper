package com.subkeeper.app.ui.glass

import android.graphics.BlurMaskFilter
import android.graphics.Paint
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectTapGestures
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.subkeeper.app.ui.AppTheme
import com.subkeeper.app.ui.Green
import com.subkeeper.app.ui.Red
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt

/** The content behind the bar buttons of the current page. */
val LocalBackdrop = staticCompositionLocalOf<Backdrop?> { null }

/** Soft shadow drawn only outside the shape, so it never muddies the see-through glass. */
fun Modifier.glassShadow(corner: Dp = Dp.Infinity, blur: Dp = 14.dp, y: Dp = 4.dp, alpha: Float = 0.12f): Modifier = drawBehind {
    val r = minOf(corner.takeIf { it != Dp.Infinity }?.toPx() ?: Float.MAX_VALUE, size.minDimension / 2)
    val shape = Path().apply { addRoundRect(RoundRect(0f, 0f, size.width, size.height, CornerRadius(r))) }
    clipPath(shape, ClipOp.Difference) {
        drawIntoCanvas { canvas ->
            val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.Black.copy(alpha = alpha).toArgb()
                maskFilter = BlurMaskFilter(blur.toPx(), BlurMaskFilter.Blur.NORMAL)
            }
            canvas.nativeCanvas.drawRoundRect(0f, y.toPx(), size.width, size.height + y.toPx(), r, r, paint)
        }
    }
}

// region Buttons

/** A glass button that swells under the finger and springs back. */
@Composable
private fun GlassButton(
    onClick: () -> Unit, enabled: Boolean, description: String?, style: GlassStyle, modifier: Modifier,
    content: @Composable RowScope.() -> Unit,
) {
    val backdrop = LocalBackdrop.current ?: rememberBackdrop()
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val press by animateFloatAsState(if (pressed) 1f else 0f, spring(Spring.DampingRatioMediumBouncy, Spring.StiffnessMediumLow), label = "press")
    Row(
        modifier
            .graphicsLayer { val s = 1f + 0.14f * press; scaleX = s; scaleY = s }
            .glassShadow()
            .glass(backdrop, style.copy(tint = lerp(style.tint, Color.White.copy(alpha = style.tint.alpha), 0.35f * press.coerceIn(0f, 1f))))
            .clickable(source, indication = null, enabled = enabled, role = Role.Button, onClick = onClick)
            .then(if (description != null) Modifier.semantics { contentDescription = description } else Modifier),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
        content = content,
    )
}

@Composable
fun GlassIconButton(icon: ImageVector, description: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    GlassButton(onClick, true, description, GlassStyle.regular(), modifier.size(44.dp)) {
        Icon(icon, null, tint = AppTheme.accent, modifier = Modifier.size(24.dp))
    }
}

/** [prominent] fills the glass with the accent colour, for the page's main action. */
@Composable
fun GlassTextButton(title: String, prominent: Boolean = false, enabled: Boolean = true, onClick: () -> Unit) {
    val style = if (prominent && enabled) GlassStyle.tinted(AppTheme.accent) else GlassStyle.regular()
    GlassButton(onClick, enabled, null, style, Modifier.height(44.dp)) {
        Text(
            title, Modifier.padding(horizontal = 16.dp), fontSize = 17.sp, maxLines = 1,
            fontWeight = if (prominent) FontWeight.SemiBold else FontWeight.Medium,
            color = if (!enabled) AppTheme.palette.tertiary else if (prominent) Color.White else AppTheme.accent,
        )
    }
}

// endregion
// region Tab bar

data class GlassTab(val title: String, val icon: ImageVector)

val TabBarHeight = 64.dp

/**
 * Floating glass tab bar. Tap a tab, or hold and drag: the selection lifts into a clear droplet that magnifies and
 * bends the icons under it, follows the finger, and settles on the nearest tab when released.
 */
@Composable
fun LiquidTabBar(tabs: List<GlassTab>, selected: Int, backdrop: Backdrop, modifier: Modifier = Modifier, onSelect: (Int) -> Unit) {
    val scope = rememberCoroutineScope()
    val haptics = LocalHapticFeedback.current
    val position = remember { Animatable(selected.toFloat()) }
    val lift = remember { Animatable(0f) }
    var held by remember { mutableStateOf(false) }
    val select by rememberUpdatedState(onSelect)
    val current by rememberUpdatedState(selected)
    val bar = rememberBackdrop()
    val inset = 4.dp

    LaunchedEffect(selected) { if (!held) position.animateTo(selected.toFloat(), spring(0.78f, 380f)) }

    BoxWithConstraints(
        modifier.fillMaxWidth().height(TabBarHeight).pointerInput(tabs.size) {
            val item = (size.width - inset.toPx() * 2) / tabs.size
            fun at(x: Float) = ((x - inset.toPx()) / item - 0.5f).coerceIn(0f, tabs.size - 1f)
            awaitEachGesture {
                val down = awaitFirstDown()
                down.consume()
                held = true
                scope.launch { lift.animateTo(1f, spring(0.62f, 700f)) }
                scope.launch { position.animateTo(at(down.position.x), spring(0.8f, 420f)) }
                var x = down.position.x
                var dragging = false
                var over = at(x).roundToInt()
                var released = false
                try {
                    while (true) {
                        val change = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: break
                        if (abs(change.position.x - down.position.x) > viewConfiguration.touchSlop) dragging = true
                        if (dragging) {
                            x = change.position.x
                            val now = at(x)
                            if (now.roundToInt() != over) {
                                over = now.roundToInt()
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            }
                            scope.launch { position.animateTo(now, spring(0.85f, 1400f)) }
                        }
                        change.consume()
                        if (!change.pressed) { released = true; break }
                    }
                } finally {
                    held = false
                    val target = if (released) at(x).roundToInt() else current
                    if (released) select(target)
                    scope.launch { position.animateTo(target.toFloat(), spring(0.72f, 420f)) }
                    scope.launch { delay(140); lift.animateTo(0f, spring(0.8f, 320f)) }
                }
            }
        },
    ) {
        val item = (maxWidth - inset * 2) / tabs.size
        val label = AppTheme.palette.label
        val accent = AppTheme.accent
        val fill = AppTheme.palette.fill

        /** Places a pill centred on the current position, swollen and stretched by how it moves. */
        fun Modifier.pill(growX: Dp, growY: Dp) = this.layout { measurable, box ->
            val l = lift.value.coerceIn(0f, 1.2f)
            val stretch = minOf(abs(position.velocity) * 1.4f, 14f).dp * l
            val w = (item + growX * l + stretch).roundToPx()
            val h = (TabBarHeight - inset * 2 + growY * l - stretch * 0.5f).roundToPx()
            val placeable = measurable.measure(Constraints.fixed(w, h))
            val cx = (inset + item * (position.value + 0.5f)).toPx()
            // Report the bar's own size: a child larger than its parent would be re-centred and end up too high.
            layout(box.maxWidth, box.maxHeight) { placeable.place((cx - w / 2f).roundToInt(), ((TabBarHeight.toPx() - h) / 2f).roundToInt()) }
        }

        Box(Modifier.fillMaxSize().glassShadow(blur = 18.dp, y = 6.dp, alpha = 0.16f).glassSource(bar)) {
            Box(Modifier.fillMaxSize().glass(backdrop))
            Box(Modifier.pill(0.dp, 0.dp).graphicsLayer { alpha = 1f - lift.value.coerceIn(0f, 1f) }.background(fill, CircleShape))
            Row(Modifier.fillMaxSize().padding(horizontal = inset)) {
                tabs.forEachIndexed { i, tab ->
                    Column(
                        Modifier.weight(1f).fillMaxHeight().semantics(mergeDescendants = true) {
                            role = Role.Tab
                            this.selected = i == selected
                            onClick { select(i); true }
                        },
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(2.dp, Alignment.CenterVertically),
                    ) {
                        val near = (1f - abs(position.value - i)).coerceIn(0f, 1f)
                        val color = lerp(label, accent, near)
                        Icon(tab.icon, null, tint = color, modifier = Modifier.size(26.dp))
                        BasicText(
                            tab.title, Modifier.padding(horizontal = 2.dp), maxLines = 1, softWrap = false,
                            style = TextStyle(color = color, fontWeight = FontWeight.SemiBold),
                            autoSize = TextAutoSize.StepBased(minFontSize = 7.sp, maxFontSize = 10.5.sp, stepSize = 0.25.sp),
                        )
                    }
                }
            }
        }

        Box(
            Modifier.pill(18.dp, 20.dp)
                .graphicsLayer { alpha = lift.value.coerceIn(0f, 1f); compositingStrategy = CompositingStrategy.ModulateAlpha }
                .glassShadow(blur = 10.dp, y = 4.dp, alpha = 0.16f)
                .glass(remember(backdrop, bar) { listOf(backdrop, bar) }, GlassStyle.droplet),
        )
    }
}

// endregion
// region Menus

class GlassMenuItem(
    val title: String, val icon: ImageVector? = null, val checked: Boolean = false, val destructive: Boolean = false, val onClick: () -> Unit,
)

private class OpenMenu(val anchor: Rect, val items: List<GlassMenuItem>)

class GlassMenuState internal constructor() {
    private var current by mutableStateOf<OpenMenu?>(null)
    internal val menu: Any? get() = current
    internal val anchor: Rect get() = current?.anchor ?: Rect.Zero
    internal val items: List<GlassMenuItem> get() = current?.items.orEmpty()
    internal var closing by mutableStateOf(false)

    fun open(anchor: Rect, items: List<GlassMenuItem>) { closing = false; current = OpenMenu(anchor, items) }
    fun close() { if (current != null) closing = true }
    internal fun clear() { current = null; closing = false }
}

val LocalGlassMenu = staticCompositionLocalOf<GlassMenuState> { error("no menu host") }

/**
 * Hosts menus in the same window as the app. A normal dropdown lives in its own window and could not see, or bend,
 * what is behind it.
 */
@Composable
fun GlassMenuHost(content: @Composable () -> Unit) {
    val state = remember { GlassMenuState() }
    val backdrop = rememberBackdrop()
    CompositionLocalProvider(LocalGlassMenu provides state) {
        BoxWithConstraints(Modifier.fillMaxSize()) {
            Box(Modifier.fillMaxSize().glassSource(backdrop)) { content() }
            val menu = state.menu ?: return@BoxWithConstraints
            val progress = remember(menu) { Animatable(0f) }
            LaunchedEffect(menu, state.closing) {
                if (state.closing) { progress.animateTo(0f, tween(150)); state.clear() }
                else progress.animateTo(1f, spring(0.78f, 420f))
            }
            BackHandler { state.close() }
            Box(Modifier.fillMaxSize().pointerInput(menu) { detectTapGestures { state.close() } })

            val limit = maxHeight * 0.55f
            var origin by remember(menu) { mutableStateOf(TransformOrigin.Center) }
            Column(
                Modifier
                    .layout { measurable, constraints ->
                        val margin = 12.dp.roundToPx()
                        val gap = 8.dp.roundToPx()
                        val a = state.anchor
                        val p = measurable.measure(Constraints(maxWidth = constraints.maxWidth - margin * 2, maxHeight = limit.roundToPx()))
                        val right = a.center.x > constraints.maxWidth / 2f
                        val x = (if (right) a.right.roundToInt() - p.width else a.left.roundToInt())
                            .coerceIn(margin, maxOf(margin, constraints.maxWidth - margin - p.width))
                        val below = a.bottom.roundToInt() + gap
                        val fits = below + p.height + margin * 3 <= constraints.maxHeight
                        val y = if (fits) below else maxOf(margin * 3, a.top.roundToInt() - gap - p.height)
                        origin = TransformOrigin(((a.center.x - x) / p.width).coerceIn(0f, 1f), if (fits) 0f else 1f)
                        layout(constraints.maxWidth, constraints.maxHeight) { p.place(x, y) }
                    }
                    .graphicsLayer {
                        val v = progress.value
                        scaleX = 0.5f + 0.5f * v; scaleY = 0.5f + 0.5f * v
                        alpha = (v * 1.6f).coerceIn(0f, 1f)
                        transformOrigin = origin
                    }
                    .glassShadow(28.dp, blur = 28.dp, y = 10.dp, alpha = 0.22f)
                    .glass(backdrop, GlassStyle.menu(), 28.dp)
                    .clip(RoundedCornerShape(28.dp))
                    .width(250.dp)
                    .verticalScroll(rememberScrollState())
                    .padding(vertical = 8.dp),
            ) {
                val anyIcon = state.items.any { it.icon != null }
                val anyCheck = state.items.any { it.checked }
                state.items.forEach { item ->
                    Row(
                        Modifier.fillMaxWidth().clickable { state.close(); item.onClick() }.heightIn(min = 46.dp).padding(horizontal = 18.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        val color = if (item.destructive) Red else AppTheme.palette.label
                        if (anyCheck) {
                            Box(Modifier.width(28.dp)) { if (item.checked) Icon(Icons.Filled.Check, null, tint = color, modifier = Modifier.size(18.dp)) }
                        }
                        if (anyIcon) {
                            Box(Modifier.width(32.dp)) { item.icon?.let { Icon(it, null, tint = color, modifier = Modifier.size(20.dp)) } }
                        }
                        Text(item.title, color = color, fontSize = 17.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }
    }
}

/** Remembers where an element is so a menu can open from it: `val anchor = rememberMenuAnchor()`. */
class MenuAnchor { internal var coordinates: LayoutCoordinates? = null
    val bounds: Rect get() = coordinates?.takeIf { it.isAttached }?.boundsInRoot() ?: Rect.Zero
}

@Composable
fun rememberMenuAnchor() = remember { MenuAnchor() }

fun Modifier.menuAnchor(anchor: MenuAnchor) = onGloballyPositioned { anchor.coordinates = it }

// endregion
// region Switch and segmented control

/** iOS-style switch: the thumb swells into a droplet while it is pressed. */
@Composable
fun LiquidSwitch(checked: Boolean, onChange: (Boolean) -> Unit) {
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val on by animateFloatAsState(if (checked) 1f else 0f, spring(0.75f, 500f), label = "switch")
    val press by animateFloatAsState(if (pressed) 1f else 0f, spring(0.6f, 500f), label = "thumb")
    val track = lerp(AppTheme.palette.fill, Green, on.coerceIn(0f, 1f))
    Box(
        Modifier.size(64.dp, 28.dp).background(track, CircleShape)
            .clickable(source, indication = null, role = Role.Switch) { onChange(!checked) }
            .semantics { selected = checked },
    ) {
        Box(
            Modifier.padding(2.dp).size(38.dp, 24.dp)
                .graphicsLayer { translationX = 22.dp.toPx() * on; scaleX = 1f + 0.18f * press; scaleY = 1f + 0.35f * press }
                .glassShadow(blur = 4.dp, y = 1.dp, alpha = 0.2f)
                .background(Color.White, CircleShape),
        )
    }
}

/** Capsule segmented control whose thumb slides between options. */
@Composable
fun <T> LiquidSegmented(options: List<T>, selection: T, label: (T) -> String, modifier: Modifier = Modifier, onSelect: (T) -> Unit) {
    val index by animateFloatAsState(options.indexOf(selection).toFloat(), spring(0.78f, 420f), label = "segment")
    BoxWithConstraints(modifier.fillMaxWidth().height(36.dp).background(AppTheme.palette.fill, CircleShape).padding(2.dp)) {
        val item = maxWidth / options.size
        Box(
            Modifier.width(item).fillMaxHeight().graphicsLayer { translationX = item.toPx() * index }
                .glassShadow(blur = 6.dp, y = 2.dp, alpha = 0.12f).background(AppTheme.palette.segment, CircleShape),
        )
        Row(Modifier.fillMaxSize()) {
            options.forEach { option ->
                Box(
                    Modifier.weight(1f).fillMaxHeight().clickable(remember { MutableInteractionSource() }, indication = null, role = Role.Tab) { onSelect(option) },
                    contentAlignment = Alignment.Center,
                ) {
                    Text(label(option), fontSize = 14.sp, fontWeight = if (option == selection) FontWeight.SemiBold else FontWeight.Medium, color = AppTheme.palette.label)
                }
            }
        }
    }
}

// endregion
