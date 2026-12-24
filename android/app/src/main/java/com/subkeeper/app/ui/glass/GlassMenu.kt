package com.subkeeper.app.ui.glass

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.subkeeper.app.ui.AppTheme
import com.subkeeper.app.ui.Glyphs
import com.subkeeper.app.ui.Label
import com.subkeeper.app.ui.Motion
import com.subkeeper.app.ui.Squircle
import com.subkeeper.app.ui.Symbol
import com.subkeeper.app.ui.Type
import com.subkeeper.app.ui.blur
import com.subkeeper.app.ui.pressable
import com.subkeeper.app.util.L10n.t
import kotlin.math.roundToInt

class GlassMenuItem(
    val title: String, val icon: ImageVector? = null, val checked: Boolean = false, val destructive: Boolean = false, val onClick: () -> Unit,
)

/** A picture of what a long press picked up, to be shown above everything else. */
class LiftedPiece(internal val layer: GraphicsLayer, internal val corner: Dp)

private class OpenMenu(val anchor: Rect, val items: List<GlassMenuItem>, val lifted: LiftedPiece?)

/** Menus and questions. Both are glass, so they are drawn by the app itself: a dialog window couldn't see what is behind it. */
@Stable
class Overlays internal constructor() {
    internal var root: LayoutCoordinates? = null
    private var menu by mutableStateOf<OpenMenu?>(null)
    internal var isMenuClosing by mutableStateOf(false)
    internal val openMenu: Any? get() = menu
    internal val anchor: Rect get() = menu?.anchor ?: Rect.Zero
    internal val items: List<GlassMenuItem> get() = menu?.items.orEmpty()
    internal val lifted: LiftedPiece? get() = menu?.lifted
    internal var panel by mutableStateOf<Panel?>(null)
    internal var isPanelClosing by mutableStateOf(false)

    internal class Panel(val title: String, val content: @Composable (close: () -> Unit) -> Unit)

    /** Runs once the menu is gone. */
    internal var afterMenu: (() -> Unit)? = null

    fun menu(anchor: Rect, items: List<GlassMenuItem>, lifted: LiftedPiece? = null) { isMenuClosing = false; menu = OpenMenu(anchor, items, lifted) }
    fun closeMenu() { if (menu != null) isMenuClosing = true }
    internal fun clearMenu() {
        menu = null; isMenuClosing = false
        afterMenu?.invoke()
        afterMenu = null
    }

    internal fun choose(item: GlassMenuItem) {
        // What was picked up settles back first. Only then the page may change below it.
        if (lifted != null) afterMenu = item.onClick else item.onClick()
        closeMenu()
    }

    /** Something to fill in or decide, in the middle of the screen. */
    fun panel(title: String, content: @Composable (close: () -> Unit) -> Unit) { isPanelClosing = false; panel = Panel(title, content) }
    fun closePanel() { if (panel != null) isPanelClosing = true }
    internal fun clearPanel() { panel = null; isPanelClosing = false }

    /** Asks before something that can't be undone. */
    fun ask(title: String, message: String? = null, confirm: String, destructive: Boolean = true, onConfirm: () -> Unit) = panel(title) { close ->
        Question(title, message, confirm, destructive, close) { close(); onConfirm() }
    }

    internal fun locate(coordinates: LayoutCoordinates?): Rect {
        val root = root?.takeIf { it.isAttached } ?: return Rect.Zero
        return coordinates?.takeIf { it.isAttached }?.let { root.localBoundingBoxOf(it, clipBounds = false) } ?: Rect.Zero
    }
}

val LocalOverlays = staticCompositionLocalOf<Overlays> { error("no overlay host") }

@Composable
fun OverlayHost(content: @Composable () -> Unit) {
    val state = remember { Overlays() }
    val behindPanel = rememberBackdrop()
    val behindMenu = rememberBackdrop()
    val lift = remember { Animatable(0f) }
    val hasLifted = state.lifted != null && !state.isMenuClosing
    LaunchedEffect(hasLifted) { lift.animateTo(if (hasLifted) 1f else 0f, tween(if (hasLifted) 220 else 160)) }
    CompositionLocalProvider(LocalOverlays provides state) {
        Box(Modifier.fillMaxSize().onGloballyPositioned { state.root = it }) {
            Box(Modifier.fillMaxSize().glassSource(behindMenu)) {
                Box(Modifier.fillMaxSize().glassSource(behindPanel).graphicsLayer { blur(lift.value * 9 * density) }) { content() }
                PanelLayer(state, behindPanel)
            }
            MenuLayer(state, behindMenu, lift)
        }
    }
}

// region Menu

@Composable
private fun MenuLayer(state: Overlays, backdrop: Backdrop, lift: Animatable<Float, *>) {
    val menu = state.openMenu ?: return
    val palette = AppTheme.palette
    val progress = remember(menu) { Animatable(0f) }
    LaunchedEffect(menu, state.isMenuClosing) {
        if (state.isMenuClosing) { progress.animateTo(0f, tween(150)); state.clearMenu() } else progress.animateTo(1f, spring(0.78f, 420f))
    }
    BackHandler { state.closeMenu() }
    Box(Modifier.fillMaxSize().pointerInput(menu) { detectTapGestures { state.closeMenu() } })
    state.lifted?.let { piece ->
        Box(Modifier.fillMaxSize().graphicsLayer { alpha = lift.value }.background(Color.Black.copy(alpha = if (palette.isDark) 0.35f else 0.12f)))
        val anchor = state.anchor
        val density = LocalDensity.current
        with(density) {
            Box(
                Modifier.layout { measurable, constraints ->
                    val p = measurable.measure(Constraints.fixed(anchor.width.roundToInt(), anchor.height.roundToInt()))
                    layout(constraints.maxWidth, constraints.maxHeight) { p.place(anchor.left.roundToInt(), anchor.top.roundToInt()) }
                }
                    .graphicsLayer { val s = 1f + 0.025f * lift.value; scaleX = s; scaleY = s }
                    .glassShadow(piece.corner, 18.dp, 8.dp, 0.16f)
                    .clip(Squircle(piece.corner))
                    .drawWithContent { drawLayer(piece.layer) },
            )
        }
    }

    var origin by remember(menu) { mutableStateOf(TransformOrigin.Center) }
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val limit = maxHeight * 0.55f
        Column(
            Modifier
                .layout { measurable, constraints ->
                    val margin = 12.dp.roundToPx()
                    val gap = 8.dp.roundToPx()
                    val a = state.anchor
                    val p = measurable.measure(Constraints(maxWidth = constraints.maxWidth - margin * 2, maxHeight = limit.roundToPx()))
                    val right = a.center.x > constraints.maxWidth / 2f && state.lifted == null
                    val x = (if (right) a.right.roundToInt() - p.width else a.left.roundToInt()).coerceIn(margin, maxOf(margin, constraints.maxWidth - margin - p.width))
                    val below = a.bottom.roundToInt() + gap
                    val fits = below + p.height + margin * 3 <= constraints.maxHeight
                    val y = if (fits) below else maxOf(margin * 3, a.top.roundToInt() - gap - p.height)
                    origin = TransformOrigin(((a.center.x - x) / p.width).coerceIn(0f, 1f), if (fits) 0f else 1f)
                    layout(constraints.maxWidth, constraints.maxHeight) { p.place(x, y) }
                }
                .graphicsLayer {
                    val v = progress.value
                    scaleX = 0.4f + 0.6f * v; scaleY = 0.4f + 0.6f * v
                    alpha = (v * 1.6f).coerceIn(0f, 1f)
                    transformOrigin = origin
                }
                .glassShadow(26.dp, 24.dp, 10.dp, 0.18f)
                .glass(backdrop, GlassStyle.menu(), 26.dp)
                .clip(Squircle(26.dp))
                .width(250.dp)
                .semantics { paneTitle = t("菜单", "Menu") }
                .verticalScroll(rememberScrollState(), overscrollEffect = null)
                .padding(vertical = 8.dp),
        ) {
            val anyIcon = state.items.any { it.icon != null }
            val anyCheck = state.items.any { it.checked }
            state.items.forEach { item ->
                val source = remember { MutableInteractionSource() }
                val pressed by source.collectIsPressedAsState()
                Row(
                    Modifier.fillMaxWidth().background(if (pressed) palette.label.copy(alpha = 0.07f) else Color.Transparent)
                        .clickable(source, indication = null, role = Role.Button) { state.choose(item) }
                        .semantics { if (anyCheck) selected = item.checked }
                        .heightIn(min = 46.dp).padding(horizontal = 18.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    val color = if (item.destructive) palette.red else palette.label
                    if (anyCheck) Box(Modifier.width(28.dp)) { if (item.checked) Symbol(Glyphs.check, color, 17.dp) }
                    if (anyIcon) Box(Modifier.width(34.dp)) { item.icon?.let { Symbol(it, color, 21.dp) } }
                    Label(item.title, Type.body, color = color)
                }
            }
        }
    }
}

/** Remembers where an element is, so a menu can open from it. */
class MenuAnchor { internal var coordinates: LayoutCoordinates? = null }

@Composable
fun rememberMenuAnchor() = remember { MenuAnchor() }

fun Modifier.menuAnchor(anchor: MenuAnchor) = onGloballyPositioned { anchor.coordinates = it }

fun Overlays.menu(anchor: MenuAnchor, items: List<GlassMenuItem>) = menu(locate(anchor.coordinates), items)

/** Tap to open, press long to pick it up and see what else can be done with it. */
fun Modifier.liftable(corner: Dp, label: String? = null, items: () -> List<GlassMenuItem>, onClick: () -> Unit): Modifier = composed {
    val overlays = LocalOverlays.current
    val layer = rememberGraphicsLayer()
    val anchor = rememberMenuAnchor()
    // Measured outside of what shrinks under the finger.
    menuAnchor(anchor)
        .pressable(label, onLongClick = { overlays.menu(overlays.locate(anchor.coordinates), items(), LiftedPiece(layer, corner)) }, onClick = onClick)
        .drawWithContent {
            layer.record { this@drawWithContent.drawContent() }
            drawLayer(layer)
        }
}

// endregion
// region Panels

@Composable
private fun PanelLayer(state: Overlays, backdrop: Backdrop) {
    val panel = state.panel ?: return
    val progress = remember(panel) { Animatable(0f) }
    LaunchedEffect(panel, state.isPanelClosing) {
        if (state.isPanelClosing) { progress.animateTo(0f, tween(170)); state.clearPanel() } else progress.animateTo(1f, Motion.of(0.36f, 0.82f))
    }
    BackHandler { state.closePanel() }
    Box(
        Modifier.fillMaxSize().pointerInput(panel) { detectTapGestures { state.closePanel() } }
            .graphicsLayer { alpha = progress.value.coerceIn(0f, 1f) }.background(Color.Black.copy(alpha = 0.22f)),
    )
    Box(Modifier.fillMaxSize().padding(24.dp), Alignment.Center) {
        Box(
            Modifier.widthIn(max = 340.dp).fillMaxWidth()
                .graphicsLayer {
                    val v = progress.value
                    val s = if (state.isPanelClosing) 0.96f + 0.04f * v else 1.12f - 0.12f * v
                    scaleX = s; scaleY = s
                    alpha = v.coerceIn(0f, 1f)
                }
                .glassShadow(34.dp, 30.dp, 14.dp, 0.22f)
                .glass(backdrop, GlassStyle.panel(), 34.dp)
                .clip(Squircle(34.dp))
                .pointerInput(Unit) { detectTapGestures { } }
                .semantics { paneTitle = panel.title },
        ) { panel.content { state.closePanel() } }
    }
}

@Composable
private fun Question(title: String, message: String?, confirm: String, destructive: Boolean, cancel: () -> Unit, onConfirm: () -> Unit) {
    val palette = AppTheme.palette
    Column(Modifier.padding(start = 22.dp, end = 22.dp, top = 24.dp, bottom = 18.dp)) {
        Label(title, Type.headline, lines = 4)
        if (message != null) Label(message, Type.subhead, Modifier.padding(top = 6.dp), palette.secondary, lines = 8)
        Row(Modifier.padding(top = 20.dp), Arrangement.spacedBy(10.dp)) {
            PanelButton(t("取消", "Cancel"), Modifier.weight(1f), onClick = cancel)
            PanelButton(confirm, Modifier.weight(1f), if (destructive) palette.red else palette.accent, onConfirm)
        }
    }
}

@Composable
fun PanelButton(title: String, modifier: Modifier = Modifier, color: Color = AppTheme.palette.label, onClick: () -> Unit) {
    Box(modifier.pressable(onClick = onClick).height(48.dp).background(AppTheme.palette.label.copy(alpha = 0.08f), CircleShape), Alignment.Center) {
        Label(title, Type.headline, color = color)
    }
}

// endregion
