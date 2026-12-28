package com.subkeeper.app.ui.glass

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.translate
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
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp
import com.subkeeper.app.ui.AppTheme
import com.subkeeper.app.ui.Glyphs
import com.subkeeper.app.ui.Label
import com.subkeeper.app.ui.LocalReduceMotion
import com.subkeeper.app.ui.Motion
import com.subkeeper.app.ui.Squircle
import com.subkeeper.app.ui.Symbol
import com.subkeeper.app.ui.Type
import com.subkeeper.app.ui.blur
import com.subkeeper.app.ui.pressable
import com.subkeeper.app.util.L10n.t
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.ln
import kotlin.math.roundToInt
import kotlin.math.sqrt

class GlassMenuItem(
    val title: String, val icon: ImageVector? = null, val checked: Boolean = false, val destructive: Boolean = false, val onClick: () -> Unit,
)

/** A picture of what a long press picked up, to be shown above everything else. */
class LiftedPiece(internal val layer: GraphicsLayer, internal val corner: Dp)

/** [motion] outlives the menu when its button is pressed again while it is still on its way back. */
internal class OpenMenu(val anchor: Rect, val items: List<GlassMenuItem>, val source: MenuAnchor?, val motion: MenuMotion = MenuMotion())

/** Menus and questions. Both are glass, so they are drawn by the app itself: a dialog window couldn't see what is behind it. */
@Stable
class Overlays internal constructor() {
    internal var root: LayoutCoordinates? = null
    internal var menu by mutableStateOf<OpenMenu?>(null)
        private set
    internal var isMenuClosing by mutableStateOf(false)
    internal val anchor: Rect get() = menu?.anchor ?: Rect.Zero
    internal val items: List<GlassMenuItem> get() = menu?.items.orEmpty()
    /** What the menu comes out of. It is not there itself for as long as the menu is out. */
    internal val source: MenuAnchor? get() = menu?.source
    /** What was picked up, until it lies in its place again. */
    internal var lifted by mutableStateOf<LiftedPiece?>(null)
        private set
    internal var panel by mutableStateOf<Panel?>(null)
    internal var isPanelClosing by mutableStateOf(false)

    internal class Panel(val title: String, val content: @Composable (close: () -> Unit) -> Unit)

    /** Runs once a picked up piece lies in its place again. */
    private var afterLift: (() -> Unit)? = null

    internal fun menu(anchor: Rect, items: List<GlassMenuItem>, source: MenuAnchor? = null, lifted: LiftedPiece? = null) {
        // Pressed again before the menu is back in its button: it turns round where it is.
        menu?.takeIf { source != null && it.source === source }?.let {
            menu = OpenMenu(it.anchor, items, source, it.motion)
            isMenuClosing = false
            return
        }
        clearMenu()
        source?.isAway = true
        this.lifted = lifted
        menu = OpenMenu(anchor, items, source)
    }

    fun closeMenu() { if (menu != null) isMenuClosing = true }

    /** The piece is back. From now on the page may change below it. */
    internal fun setDown() {
        lifted = null
        afterLift?.also { afterLift = null }?.invoke()
    }

    internal fun clearMenu() {
        menu?.source?.isAway = false
        menu = null; isMenuClosing = false
        setDown()
    }

    internal fun choose(item: GlassMenuItem) {
        if (isMenuClosing) return
        if (lifted != null) afterLift = item.onClick else item.onClick()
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
    LaunchedEffect(hasLifted) {
        lift.animateTo(if (hasLifted) 1f else 0f, tween(if (hasLifted) 220 else 160))
        if (!hasLifted) state.setDown()
    }
    CompositionLocalProvider(LocalOverlays provides state) {
        Box(Modifier.fillMaxSize().onGloballyPositioned { state.root = it }) {
            Box(Modifier.fillMaxSize().glassSource(behindMenu)) {
                Box(Modifier.fillMaxSize().glassSource(behindPanel)) { content() }
                PanelLayer(state, behindPanel)
            }
            MenuLayer(state, behindMenu, lift)
        }
    }
}

// region Menu

private val MenuCorner = 32.dp

/**
 * How a button becomes its menu. Its outline is thrown towards where the menu lies and swells into it: the edge that
 * leads runs on one spring and the size on another, so the body goes a little past its place and comes back. On the way
 * it is round like a pill and takes the menu's own corners last. Closing, all of it runs back on one spring.
 */
internal class MenuMotion {
    /** Where it begins, and where the menu will lie. Known once that has been measured. */
    var from = Rect.Zero
    var to = Rect.Zero
    var opensDown = true
    var leadsLeft = false
    var isClosing = false

    /** What lies on the glass goes by this one: the label, the words, the corners. */
    private val pace = Swing()
    private val lead = Swing()
    private val size = Swing()
    private val side = Swing()
    private val breadth = Swing()
    private var closingFor = 0f

    fun step(dt: Float, density: Float): Boolean {
        if (to == Rect.Zero) return true
        if (isClosing) {
            closingFor = minOf(closingFor + dt, WORDS_GO)
            return listOf(pace, lead, size, side, breadth).fold(false) { moves, swing -> swing.step(0f, 0.42f, 0.9f, dt, 0.004f) || moves }
        }
        closingFor = maxOf(closingFor - dt, 0f)
        val a = pace.step(1f, 0.8f, 0.82f, dt, 0.002f)
        // A long way would carry a long menu off the screen: it never lands more than this far past its place.
        val way = maxOf(1f, abs(to.height - from.height)) / density
        val past = ln(minOf(0.14f, 22 / way))
        val b = lead.step(1f, 0.43f, -past / sqrt(PI.toFloat() * PI.toFloat() + past * past), dt, 0.001f)
        val c = size.step(1f, 0.33f, 1f, dt, 0.001f)
        val d = side.step(1f, 0.54f, 0.72f, dt, 0.001f)
        val e = breadth.step(1f, 0.58f, 0.8f, dt, 0.001f)
        return a || b || c || d || e
    }

    fun rest() { for (swing in listOf(pace, lead, size, side, breadth)) swing.settle(1f) }

    val rect: Rect get() {
        val a = from
        val height = lerp(a.height, to.height, size.x).coerceAtLeast(1f)
        val width = lerp(a.width, to.width, breadth.x).coerceAtLeast(1f)
        val top = if (opensDown) lerp(a.bottom, to.bottom, lead.x) - height else lerp(a.top, to.top, lead.x)
        val left = if (leadsLeft) lerp(a.left, to.left, side.x) else lerp(a.right, to.right, side.x) - width
        return Rect(left, top, left + width, top + height)
    }

    fun corner(own: Float) = rect.minDimension / 2 * (1 - part(0.55f, 0.85f)) + own * part(0.55f, 0.85f)

    /** How far along this is between two points of the way, easing in and out. */
    fun part(from: Float, to: Float): Float { val t = ((pace.x - from) / (to - from)).coerceIn(0f, 1f); return t * t * (3 - 2 * t) }

    /** The words come into focus once the glass has room for them. Closing, they don't wait for it. */
    val words get() = part(0.3f, 0.7f) * (1 - closingFor / WORDS_GO)
}

private const val WORDS_GO = 0.12f

@Composable
private fun MenuLayer(state: Overlays, backdrop: Backdrop, lift: Animatable<Float, *>) {
    val menu = state.menu ?: return
    val palette = AppTheme.palette
    val still = LocalReduceMotion.current
    val density = LocalDensity.current.density
    val motion = menu.motion
    val mover = rememberMover { dt -> motion.step(dt, density).also { goes -> if (!goes && motion.isClosing) state.clearMenu() } }
    LaunchedEffect(motion, state.isMenuClosing) {
        motion.isClosing = state.isMenuClosing
        if (still) { if (state.isMenuClosing) return@LaunchedEffect state.clearMenu() else motion.rest() }
        mover.wake()
    }
    BackHandler(!state.isMenuClosing) { state.closeMenu() }
    if (!state.isMenuClosing) Box(Modifier.fillMaxSize().pointerInput(menu) { detectTapGestures { state.closeMenu() } })
    state.lifted?.let { piece ->
        Box(Modifier.fillMaxSize().graphicsLayer { alpha = lift.value }.background(Color.Black.copy(alpha = if (palette.isDark) 0.40f else 0.19f)))
        val anchor = state.anchor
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

    // From the moment it begins to close, touches reach the page again: the words are laid out where no finger gets to,
    // and still drawn in their place.
    val away = if (state.isMenuClosing) 100_000 else 0
    val painter = rememberGlassPainter()
    val style = GlassStyle.menu
    BoxWithConstraints(
        Modifier.fillMaxSize().drawWithContent {
            mover.follow()
            val rect = motion.rect
            if (motion.to == Rect.Zero) return@drawWithContent
            painter.draw(this, style, listOf(backdrop), listOf(Offset.Zero), rect, motion.corner(MenuCorner.toPx()), motion.part(0f, if (state.source != null) 0.06f else 0.3f))
            painter.inside(this, rect.topLeft) { translate(-rect.left - away, -rect.top) { this@drawWithContent.drawContent() } }
            state.source?.draw(this, state.anchor.topLeft, 1 - motion.part(0f, 0.07f))
        },
    ) {
        val limit = maxHeight * 0.55f
        Column(
            Modifier
                .layout { measurable, constraints ->
                    val margin = 12.dp.roundToPx()
                    val a = state.anchor
                    val p = measurable.measure(Constraints(maxWidth = constraints.maxWidth - margin * 2, maxHeight = limit.roundToPx()))
                    // A button becomes its menu, so that lies over it. A picked up piece stays in sight beside it.
                    val gap = if (state.source == null) 8.dp.roundToPx() else 0
                    val right = a.center.x > constraints.maxWidth / 2f && state.source != null
                    val x = (if (right) a.right.roundToInt() - p.width else a.left.roundToInt()).coerceIn(margin, maxOf(margin, constraints.maxWidth - margin - p.width))
                    val down = if (state.source == null) a.bottom.roundToInt() + gap else a.top.roundToInt()
                    val fits = down + p.height + margin * 3 <= constraints.maxHeight
                    val y = if (fits) down else maxOf(margin * 3, (if (state.source == null) a.top.roundToInt() - gap else a.bottom.roundToInt()) - p.height)
                    motion.to = Rect(x.toFloat(), y.toFloat(), (x + p.width).toFloat(), (y + p.height).toFloat())
                    motion.opensDown = fits
                    motion.leadsLeft = right
                    // Beside a picked up piece there is no button to begin with. There it grows from a small drop.
                    val drop = 44.dp.toPx()
                    motion.from = if (state.source != null) a else motion.to.run { Rect(Offset(left, if (fits) top else bottom - drop), Size(width * 0.45f, drop)) }
                    layout(constraints.maxWidth, constraints.maxHeight) { p.place(x + away, y) }
                }
                .graphicsLayer {
                    mover.follow()
                    val rect = motion.rect
                    val words = motion.words
                    alpha = words
                    // A little too large at first, and it rides on the glass.
                    val zoom = 1 + 0.22f * (1 - motion.part(0.45f, 1f))
                    scaleX = zoom; scaleY = zoom
                    transformOrigin = TransformOrigin(if (motion.leadsLeft) 1f else 0f, if (motion.opensDown) 0f else 1f)
                    translationX = if (motion.leadsLeft) rect.right - motion.to.right else rect.left - motion.to.left
                    translationY = if (motion.opensDown) rect.top - motion.to.top else rect.bottom - motion.to.bottom
                    blur((1 - words) * 8 * this.density)
                }
                .width(250.dp)
                .semantics { paneTitle = t("菜单", "Menu") }
                .verticalScroll(rememberScrollState(), overscrollEffect = null)
                .padding(8.dp),
        ) {
            val anyIcon = state.items.any { it.icon != null }
            val anyCheck = state.items.any { it.checked }
            state.items.forEach { item ->
                val source = remember { MutableInteractionSource() }
                val pressed by source.collectIsPressedAsState()
                Row(
                    Modifier.fillMaxWidth().background(if (pressed) palette.label.copy(alpha = 0.08f) else Color.Transparent, Squircle(MenuCorner - 8.dp))
                        .clickable(source, indication = null, role = Role.Button) {
                            // The menu lies over its button. Someone who taps that twice doesn't mean what has just come up there.
                            if (motion.words > 0.5f) state.choose(item)
                        }
                        .semantics { if (anyCheck) selected = item.checked }
                        .heightIn(min = 44.dp).padding(start = if (anyCheck) 4.dp else 10.dp, end = 10.dp, top = 8.dp, bottom = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    val color = if (item.destructive) palette.red else palette.label
                    if (anyCheck) Box(Modifier.width(28.dp)) { if (item.checked) Symbol(Glyphs.check, color, 16.dp) }
                    if (anyIcon) Box(Modifier.padding(start = 6.dp).width(36.dp)) { item.icon?.let { Symbol(it, color, 21.dp) } }
                    Label(item.title, Type.body, color = color)
                }
            }
        }
    }
}

/** What a menu comes out of: where it is, and a picture of it for as long as the menu is out and it isn't. */
class MenuAnchor internal constructor(private val picture: GraphicsLayer) {
    internal var coordinates: LayoutCoordinates? = null
    internal var isAway by mutableStateOf(false)

    /** Room for a shadow, and for swelling under a finger. */
    private val room = 32.dp

    internal fun record(scope: DrawScope, block: DrawScope.() -> Unit) = with(scope) {
        val room = room.toPx()
        picture.record(IntSize((size.width + room * 2).toInt(), (size.height + room * 2).toInt())) { translate(room, room, block) }
    }

    internal fun draw(scope: DrawScope, at: Offset, presence: Float) = with(scope) {
        if (presence <= 0f) return@with
        val room = room.toPx()
        picture.alpha = presence
        translate(at.x - room, at.y - room) { drawLayer(picture) }
    }
}

@Composable
fun rememberMenuAnchor(): MenuAnchor {
    val picture = rememberGraphicsLayer()
    return remember(picture) { MenuAnchor(picture) }
}

fun Modifier.menuAnchor(anchor: MenuAnchor) = onGloballyPositioned { anchor.coordinates = it }.drawWithContent {
    anchor.record(this) { this@drawWithContent.drawContent() }
    if (!anchor.isAway) anchor.draw(this, Offset.Zero, 1f)
}

fun Overlays.menu(anchor: MenuAnchor, items: List<GlassMenuItem>) = menu(locate(anchor.coordinates), items, anchor)

/** Tap to open, press long to pick it up and see what else can be done with it. */
fun Modifier.liftable(corner: Dp, label: String? = null, items: () -> List<GlassMenuItem>, onClick: () -> Unit): Modifier = composed {
    val overlays = LocalOverlays.current
    val layer = rememberGraphicsLayer()
    val place = remember { arrayOfNulls<LayoutCoordinates>(1) }
    // Measured outside of what shrinks under the finger.
    onGloballyPositioned { place[0] = it }
        .pressable(label, onLongClick = { overlays.menu(overlays.locate(place[0]), items(), lifted = LiftedPiece(layer, corner)) }, onClick = onClick)
        .drawWithContent {
            layer.record { this@drawWithContent.drawContent() }
            drawLayer(layer)
        }
}

// endregion
// region Panels

private val PanelCorner = 38.dp

@Composable
private fun PanelLayer(state: Overlays, backdrop: Backdrop) {
    val panel = state.panel ?: return
    val still = LocalReduceMotion.current
    val size = remember(panel) { Animatable(if (still) 1f else 0.92f) }
    val shown = remember(panel) { Animatable(0f) }
    LaunchedEffect(panel, state.isPanelClosing) {
        if (state.isPanelClosing) {
            // Quicker than it came, and without a bounce.
            if (!still) launch { size.animateTo(0.97f, tween(150, easing = LeaveEasing)) }
            shown.animateTo(0f, tween(150, easing = LeaveEasing))
            state.clearPanel()
        } else {
            launch { size.animateTo(1f, Motion.of(0.39f, 0.6f)) }
            shown.animateTo(1f, tween(200, easing = Motion.easeOut))
        }
    }
    BackHandler { state.closePanel() }
    Box(Modifier.fillMaxSize().pointerInput(panel) { detectTapGestures { state.closePanel() } }.graphicsLayer { alpha = shown.value }.background(Color.Black.copy(alpha = if (AppTheme.palette.isDark) 0.40f else 0.20f)))
    Box(Modifier.fillMaxSize().padding(24.dp), Alignment.Center) {
        Box(
            Modifier.widthIn(max = 340.dp).fillMaxWidth()
                // It only fades and grows about its own middle, so what it shows is what lies behind it at every moment.
                .graphicsLayer { scaleX = size.value; scaleY = size.value; alpha = shown.value; compositingStrategy = CompositingStrategy.ModulateAlpha }
                .glass(backdrop, GlassStyle.panel, PanelCorner)
                .clip(Squircle(PanelCorner))
                .pointerInput(Unit) { detectTapGestures { } }
                .semantics { paneTitle = panel.title },
        ) { panel.content { state.closePanel() } }
    }
}

private val LeaveEasing = CubicBezierEasing(0.23f, 1f, 0.32f, 1f)

/** The words 22 dp in from the edge, the buttons 14: their corners and those of the panel share a centre. */
@Composable
private fun Question(title: String, message: String?, confirm: String, destructive: Boolean, cancel: () -> Unit, onConfirm: () -> Unit) {
    val palette = AppTheme.palette
    Column(Modifier.padding(horizontal = PanelInset).padding(top = 23.dp, bottom = PanelInset)) {
        Label(title, Type.headline, Modifier.padding(horizontal = 8.dp), lines = 4)
        if (message != null) Label(message, Type.subhead, Modifier.padding(start = 8.dp, end = 8.dp, top = 6.dp), palette.secondary, lines = 8)
        Row(Modifier.padding(top = 20.dp), Arrangement.spacedBy(10.dp)) {
            PanelButton(t("取消", "Cancel"), Modifier.weight(1f), onClick = cancel)
            PanelButton(confirm, Modifier.weight(1f), if (destructive) palette.red else palette.accent, onConfirm)
        }
    }
}

/** From the edge of a panel to its buttons. */
val PanelInset = 14.dp

@Composable
fun PanelButton(title: String, modifier: Modifier = Modifier, color: Color = AppTheme.palette.label, onClick: () -> Unit) {
    Box(modifier.pressable(onClick = onClick).height(48.dp).background(AppTheme.palette.label.copy(alpha = 0.08f), CircleShape), Alignment.Center) {
        Label(title, Type.headline, color = color)
    }
}

// endregion
