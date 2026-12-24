package com.subkeeper.app.ui

import androidx.activity.compose.BackHandler
import androidx.activity.compose.PredictiveBackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import com.subkeeper.app.ui.glass.GlassStyle
import com.subkeeper.app.ui.glass.LocalBackdrop
import com.subkeeper.app.ui.glass.glass
import com.subkeeper.app.ui.glass.glassSource
import com.subkeeper.app.ui.glass.rememberBackdrop
import com.subkeeper.app.ui.home.lerp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlin.coroutines.cancellation.CancellationException

/**
 * A page that comes up over the home screen like a sheet of paper. It can be pushed down again with a finger, and one
 * opened by a round button grows out of that button and shrinks back into it.
 */
@Stable
class SheetState(private val scope: CoroutineScope) {
    internal class Sheet(val title: String, val source: Rect?, val pages: Pages)

    internal var sheet by mutableStateOf<Sheet?>(null)
        private set
    /** 0 away, 1 up. */
    internal val shown = Animatable(0f)
    /** How far a finger has pushed it down, in pixels. */
    internal val pull = Animatable(0f)
    internal var height = 1f
    private var closing: Job? = null

    val isOpen: Boolean get() = sheet != null
    /** How much of it is in front of the home screen. */
    val presence: Float get() = if (sheet == null) 0f else (shown.value * (1 - pull.value / height)).coerceIn(0f, 1f)

    fun open(title: String, source: Rect? = null, content: @Composable () -> Unit) {
        closing?.cancel()
        sheet = Sheet(title, source, Pages(content))
        scope.launch {
            pull.snapTo(0f)
            shown.snapTo(0f)
            shown.animateTo(1f, if (source != null) Motion.of(0.46f, 0.86f) else Motion.of(0.44f, 0.94f))
        }
    }

    fun close(velocity: Float = 0f) {
        if (sheet == null || closing?.isActive == true) return
        closing = scope.launch {
            val goesBack = sheet?.source != null
            if (goesBack) launch { pull.animateTo(0f, Motion.of(0.4f, 1f)) }
            shown.animateTo(0f, Motion.of(0.40f, 1f, 0.001f), -velocity / height)
            sheet = null
            pull.snapTo(0f)
        }
    }

    internal fun settle(velocity: Float, density: Float) {
        if (pull.value > 130 * density || (velocity > 900 * density && pull.value > 8 * density)) close(velocity)
        else scope.launch { pull.animateTo(0f, Motion.flow(), velocity) }
    }

    internal fun drag(delta: Float) {
        scope.launch(start = CoroutineStart.UNDISPATCHED) { pull.snapTo((pull.value + delta).coerceAtLeast(0f)) }
    }
}

@Composable
fun rememberSheetState(): SheetState {
    val scope = rememberCoroutineScope()
    return remember { SheetState(scope) }
}

private val SheetRadius = 38.dp

@Composable
fun SheetHost(state: SheetState) {
    val sheet = state.sheet ?: return
    val page = AppTheme.palette.page
    val isDark = AppTheme.palette.isDark
    val edge = remember { Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.22f), Color.Transparent), endY = 260f) }
    val top = WindowInsets.statusBars.asPaddingValues().calculateTopPadding() + 10.dp
    val focus = LocalFocusManager.current
    val density = LocalDensity.current
    // A second press while it is on its way down belongs to it, too.
    BackHandler(enabled = state.shown.targetValue < 1f) { }
    PredictiveBackHandler(enabled = state.shown.targetValue == 1f) { events ->
        try {
            events.collect { event -> state.pull.snapTo(event.progress * 90 * density.density) }
            focus.clearFocus()
            state.close()
        } catch (_: CancellationException) { state.settle(0f, density.density) }
    }
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val full = with(density) { Size(minOf(maxWidth, 640.dp).toPx(), (maxHeight - top).toPx()) }
        val origin = with(density) { Offset((maxWidth.toPx() - full.width) / 2, top.toPx()) }
        state.height = full.height
        Box(
            Modifier.fillMaxSize().graphicsLayer { alpha = state.presence }.background(Color.Black.copy(alpha = if (AppTheme.palette.isDark) 0.45f else 0.22f))
                .pointerInput(sheet) { detectTapGestures { state.close() } },
        )
        val connection = remember(sheet) { PushDown(state, density.density) { focus.clearFocus() } }
        val source = sheet.source
        Box(
            Modifier.padding(top = top).align(Alignment.TopCenter).widthIn(max = 640.dp).fillMaxWidth().fillMaxHeight()
                .graphicsLayer {
                    val p = state.shown.value
                    val radius: Float
                    var visible = full.height
                    if (source == null) {
                        translationY = (1 - p) * full.height + state.pull.value
                        radius = SheetRadius.toPx()
                    } else {
                        // Grows from the button's place and size to its own.
                        val shrink = 1 - 0.12f * (state.pull.value / full.height)
                        val scale = lerp(source.width / full.width, shrink, p).coerceAtLeast(0.02f)
                        scaleX = scale; scaleY = scale
                        transformOrigin = TransformOrigin(0f, 0f)
                        translationX = lerp(source.left, origin.x + full.width * (1 - shrink) / 2, p) - origin.x
                        translationY = lerp(source.top, origin.y + state.pull.value, p) - origin.y
                        visible = lerp(source.height, full.height * shrink, p) / scale
                        radius = lerp(source.width / 2, SheetRadius.toPx(), p.coerceIn(0f, 1f)) / scale
                    }
                    shape = SheetShape(visible, radius)
                    clip = true
                    shadowElevation = 0f
                }
                .background(page)
                // In the dark a page lies black on black, so its edge catches a little light.
                .drawWithContent {
                    drawContent()
                    if (isDark) drawRoundRect(edge, style = Stroke(1.dp.toPx()), cornerRadius = CornerRadius(SheetRadius.toPx()), size = Size(size.width, size.height + SheetRadius.toPx()))
                }
                .nestedScroll(connection)
                .pointerInput(sheet) {
                    val tracker = VelocityTracker()
                    detectVerticalDragGestures(
                        onDragStart = { tracker.resetTracking() },
                        onDragEnd = { state.settle(tracker.calculateVelocity().y, density.density) },
                        onDragCancel = { state.settle(0f, density.density) },
                    ) { change, amount ->
                        // Measured on the glass, not on the sheet that moves along with the finger.
                        tracker.addPosition(change.uptimeMillis, Offset(0f, change.position.y + state.pull.value))
                        state.drag(amount)
                    }
                }
                .semantics { paneTitle = sheet.title },
        ) {
            Box(Modifier.fillMaxSize().graphicsLayer { if (source != null) alpha = ((state.shown.value - 0.08f) / 0.35f).coerceIn(0f, 1f) }) {
                PushHost(sheet.pages)
            }
        }
    }
}

/** Round at the top, and at the bottom only while it is smaller than the screen. */
private class SheetShape(private val height: Float, private val radius: Float) : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        val r = CornerRadius(radius)
        val h = minOf(height, size.height)
        val bottom = if (h < size.height - 1) r else CornerRadius.Zero
        return Outline.Rounded(androidx.compose.ui.geometry.RoundRect(Rect(0f, 0f, size.width, h), r, r, bottom, bottom))
    }
}

/** At the top of its content, the finger pushes the sheet itself. */
private class PushDown(private val state: SheetState, private val density: Float, private val onStart: () -> Unit) : NestedScrollConnection {
    /** A finger that has just scrolled up to the top doesn't take the sheet along by accident. */
    private var hasScrolled = false

    override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
        if (state.pull.value <= 0f || available.y >= 0 || source != NestedScrollSource.UserInput) return Offset.Zero
        val used = maxOf(available.y, -state.pull.value)
        state.drag(used)
        return Offset(0f, used)
    }

    override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
        if (source != NestedScrollSource.UserInput) return Offset.Zero
        if (consumed.y != 0f) hasScrolled = true
        if (hasScrolled || available.y <= 0) return Offset.Zero
        if (state.pull.value == 0f) onStart()
        state.drag(available.y)
        return Offset(0f, available.y)
    }

    override suspend fun onPreFling(available: Velocity): Velocity {
        hasScrolled = false
        if (state.pull.value <= 0f) return Velocity.Zero
        state.settle(available.y, density)
        return available
    }
}

// region Pages inside a sheet

@Stable
class Pages internal constructor(first: @Composable () -> Unit) {
    internal class Page(val depth: Int, val content: @Composable () -> Unit)

    internal val stack = mutableStateListOf(Page(0, first))

    fun push(content: @Composable () -> Unit) { stack += Page(stack.size, content) }
    fun pop() { if (stack.size > 1) stack.removeAt(stack.lastIndex) }
}

/** The pages of the sheet this belongs to. */
val LocalPages = androidx.compose.runtime.staticCompositionLocalOf<Pages> { error("not in a sheet") }

@Composable
private fun PushHost(pages: Pages) {
    val saved = rememberSaveableStateHolder()
    CompositionLocalProvider(LocalPages provides pages) {
        AnimatedContent(
            pages.stack.last(),
            transitionSpec = {
                val spec = Motion.of<androidx.compose.ui.unit.IntOffset>(0.46f, 1f)
                val isDeeper = targetState.depth > initialState.depth
                val moves = if (isDeeper) slideInHorizontally(spec) { it } togetherWith slideOutHorizontally(spec) { -it / 3 }
                else slideInHorizontally(spec) { -it / 3 } togetherWith slideOutHorizontally(spec) { it }
                moves.apply { targetContentZIndex = targetState.depth.toFloat() }.using(SizeTransform(clip = true))
            },
            contentKey = { it.depth }, label = "pages",
        ) { shown ->
            if (shown.depth > 0) PredictiveBackHandler(enabled = shown === pages.stack.last()) { events ->
                try { events.collect { }; pages.pop() } catch (_: CancellationException) { }
            }
            saved.SaveableStateProvider(shown.depth) { Box(Modifier.fillMaxSize().background(AppTheme.palette.page)) { shown.content() } }
        }
        LaunchedEffect(pages.stack.size) { for (depth in pages.stack.size..8) saved.removeState(depth) }
    }
}

/**
 * One page of a sheet: its content scrolls underneath floating glass buttons and a small title.
 * [content] gets the padding that keeps its first and last items clear of them. [pinned] is an extra row below the
 * buttons, [pinnedHeight] tall. [footer] floats at the bottom.
 */
@Composable
fun SheetPage(
    title: String,
    leading: @Composable RowScope.() -> Unit = {},
    actions: @Composable RowScope.() -> Unit = {},
    pinnedHeight: Dp = 0.dp,
    pinned: (@Composable () -> Unit)? = null,
    footer: (@Composable () -> Unit)? = null,
    content: @Composable (PaddingValues) -> Unit,
) {
    val backdrop = rememberBackdrop()
    val page = AppTheme.palette.page
    val bottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val header = 64.dp + pinnedHeight
    Box(Modifier.fillMaxSize().imePadding()) {
        Box(Modifier.fillMaxSize().glassSource(backdrop).background(page)) {
            content(PaddingValues(top = header, bottom = bottom + 24.dp + if (footer != null) 78.dp else 0.dp))
        }
        TopEdge(header + 14.dp, Modifier.glass(backdrop, GlassStyle.edge(page), 0.dp))
        CompositionLocalProvider(LocalBackdrop provides backdrop) {
            Column(Modifier.fillMaxWidth().padding(top = 10.dp)) {
                Box(Modifier.fillMaxWidth().height(44.dp).padding(horizontal = 16.dp)) {
                    Label(title, Type.headline, Modifier.align(Alignment.Center).padding(horizontal = 84.dp), align = TextAlign.Center)
                    Row(Modifier.align(Alignment.CenterStart), content = leading)
                    Row(Modifier.align(Alignment.CenterEnd), content = actions)
                }
                pinned?.invoke()
            }
        }
        if (footer != null) Box(
            Modifier.align(Alignment.BottomCenter).fillMaxWidth()
                .background(Brush.verticalGradient(0f to page.copy(alpha = 0f), 0.45f to page.copy(alpha = 0.92f), 1f to page))
                .padding(start = 24.dp, end = 24.dp, top = 36.dp, bottom = bottom + 12.dp),
            Alignment.Center,
        ) { Box(Modifier.widthIn(max = 560.dp)) { footer() } }
    }
}

/** Whatever scrolls up towards the buttons blurs and dissolves, the more the closer it gets. */
@Composable
fun TopEdge(height: Dp, glass: Modifier, isVisible: Boolean = true) {
    val shown by animateFloatAsState(if (isVisible) 1f else 0f, tween(200), label = "edge")
    Box(
        Modifier.fillMaxWidth().height(height)
            .graphicsLayer { alpha = shown; compositingStrategy = CompositingStrategy.Offscreen }
            .drawWithContent {
                drawContent()
                drawRect(Brush.verticalGradient(0f to Color.Black, 0.6f to Color.Black, 1f to Color.Transparent), blendMode = BlendMode.DstIn)
            }
            .then(glass),
    )
}

// endregion
