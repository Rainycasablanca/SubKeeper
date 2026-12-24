package com.subkeeper.app.ui.home

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.animate
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.GraphicsLayerScope
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.node.DrawModifierNode
import androidx.compose.ui.node.GlobalPositionAwareModifierNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.node.invalidateDraw
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.offset
import com.subkeeper.app.data.Subscription
import com.subkeeper.app.ui.Glyphs
import com.subkeeper.app.ui.IconTile
import com.subkeeper.app.ui.LocalReduceMotion
import com.subkeeper.app.ui.Motion
import com.subkeeper.app.ui.blur
import com.subkeeper.app.util.L10n.t
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

enum class HomeTab(val icon: ImageVector) {
    OVERVIEW(Glyphs.bars), CALENDAR(Glyphs.calendar), SUBSCRIPTIONS(Glyphs.stack);

    val title: String
        get() = when (this) {
            OVERVIEW -> t("总览", "Overview")
            CALENDAR -> t("日历", "Calendar")
            SUBSCRIPTIONS -> t("订阅", "Subscriptions")
        }

    fun key(id: String) = "$ordinal|$id"
}

/** Knows where every icon is, so one and the same icon can travel from page to page. */
@Stable
class Deck {
    class Flight(val id: String, val icon: String, val colorHex: String, val from: Rect, val to: Rect, val delay: Long)

    /** The home screen. All places are measured in it. */
    var root: LayoutCoordinates? = null
    /** Where each icon rests. Not observed: it changes on every scroll. */
    val frames = HashMap<String, Rect>()
    private val owners = HashMap<String, Any>()
    private var landing: Job? = null

    var hidden by mutableStateOf(emptySet<String>())
    var flights by mutableStateOf(emptyList<Flight>())
        private set
    /** The card that is currently pulled out of the wallet. */
    var lifted by mutableStateOf<String?>(null)
    var justAdded by mutableStateOf<String?>(null)
    /** Fades out before it is deleted. */
    var leaving by mutableStateOf<String?>(null)
    /** The amount the overview showed last, so coming back to it doesn't count up again. */
    var lastAmount: Double? = null
    /** False until the opening has handed over to the page. */
    var isRevealed by mutableStateOf(false)
    /** The detail page hides everything behind it. Nothing there needs to move. */
    var isCovered by mutableStateOf(false)
    /** Goes up when the current page should return to its top. */
    var topCalls by mutableIntStateOf(0)

    fun locate(coordinates: LayoutCoordinates): Rect? {
        val root = root?.takeIf { it.isAttached } ?: return null
        return if (coordinates.isAttached) root.localBoundingBoxOf(coordinates, clipBounds = false) else null
    }

    internal fun report(key: String, owner: Any, coordinates: LayoutCoordinates) {
        frames[key] = locate(coordinates) ?: return
        owners[key] = owner
    }

    /** Something paused or deleted has no place to come home to. Its successor may have reported already. */
    internal fun forget(key: String, owner: Any) {
        if (owners[key] !== owner) return
        owners.remove(key)
        frames.remove(key)
    }

    /** Notes where everything is and hides it on the page to come. Call before the page changes. */
    fun prepare(from: HomeTab, to: HomeTab, list: List<Subscription>, bounds: Rect): Map<String, Rect> {
        landing?.cancel()
        flights = emptyList()
        frames.keys.removeAll { it.startsWith("${to.ordinal}|") }
        val origins = list.mapNotNull { s -> frames[from.key(s.id)]?.takeIf { bounds.contains(it.center) }?.let { s.id to it } }.toMap()
        hidden = origins.keys.map(to::key).toSet()
        return origins
    }

    /** Sends every icon that is visible on both pages to its new place. */
    fun launch(origins: Map<String, Rect>, from: HomeTab, to: HomeTab, list: List<Subscription>, bounds: Rect, scope: CoroutineScope) {
        val next = mutableListOf<Flight>()
        for (s in list) {
            val start = origins[s.id] ?: continue
            val end = frames[to.key(s.id)]?.takeIf { bounds.contains(it.center) } ?: continue
            next += Flight(s.id, s.icon, s.colorHex, start, end, next.size * 28L)
        }
        flights = next
        // The page that is fading out keeps its gaps too, or every icon would be seen twice.
        val travelling = next.flatMap { listOf(from.key(it.id), to.key(it.id)) }.toSet()
        hidden = travelling
        landing = scope.launch {
            delay(900L + next.size * 28L)
            hidden = hidden - travelling
            flights = emptyList()
        }
    }
}

val LocalDeck = staticCompositionLocalOf { Deck() }

// region Tracking

private data class TrackedElement(val deck: Deck, val key: String) : ModifierNodeElement<TrackedNode>() {
    override fun create() = TrackedNode(deck, key)
    override fun update(node: TrackedNode) = node.change(deck, key)
}

/** Reports where an element is, for as long as it is there. */
private class TrackedNode(var deck: Deck, var key: String) : Modifier.Node(), GlobalPositionAwareModifierNode {
    private var last: LayoutCoordinates? = null

    fun change(deck: Deck, key: String) {
        if (deck === this.deck && key == this.key) return
        this.deck.forget(this.key, this)
        this.deck = deck
        this.key = key
        last?.let { deck.report(key, this, it) }
    }

    override fun onGloballyPositioned(coordinates: LayoutCoordinates) {
        last = coordinates
        deck.report(key, this, coordinates)
    }

    override fun onDetach() {
        deck.forget(key, this)
        last = null
    }
}

fun Modifier.tracked(deck: Deck, key: String): Modifier = then(TrackedElement(deck, key))

/** An icon that reports where it is and steps aside while its double is travelling. */
@Composable
fun TrackedIcon(subscription: Subscription, key: String, size: Dp, modifier: Modifier = Modifier, gray: Boolean = false) {
    val deck = LocalDeck.current
    IconTile(
        subscription.icon, subscription.colorHex, size,
        modifier.tracked(deck, key).graphicsLayer { alpha = if (key in deck.hidden) 0f else 1f }, gray,
    )
}

// endregion
// region Moving without disturbing the layout

/** Draws the element somewhere else. Its place in the layout, and in [Deck.frames], stays where it will end up. */
fun Modifier.shiftedBy(offset: () -> Offset): Modifier = drawWithContent {
    val (x, y) = offset()
    if (x == 0f && y == 0f) drawContent() else translate(x, y) { this@drawWithContent.drawContent() }
}

/** True once a page has brought in its blocks. Whatever turns up later is simply there. */
val LocalPageIsSettled = staticCompositionLocalOf { { false } }

/**
 * Gives a layer more room than the layout knows of. While something fades, everything outside of its layer is cut off:
 * soft shadows, or a card that has been pulled up.
 */
fun Modifier.roomyLayer(edge: Dp = 24.dp, top: Dp = edge, block: GraphicsLayerScope.() -> Unit) = layout { measurable, constraints ->
    val (e, t) = edge.roundToPx() to top.roundToPx()
    val placeable = measurable.measure(constraints.offset(e * 2, e + t))
    layout(placeable.width - e * 2, placeable.height - e - t) { placeable.place(-e, -t) }
}.graphicsLayer(block).padding(start = edge, end = edge, top = top, bottom = edge)

/** Blocks of a page rise into focus one after the other. */
@Composable
fun Modifier.entrance(index: Int, roomAbove: Dp = 24.dp): Modifier {
    val deck = LocalDeck.current
    val reduceMotion = LocalReduceMotion.current
    val isSettled = LocalPageIsSettled.current
    val progress = remember { Animatable(if (isSettled()) 1f else 0f) }
    LaunchedEffect(deck.isRevealed) {
        if (!deck.isRevealed || progress.value == 1f) return@LaunchedEffect
        delay(index * 40L)
        progress.animateTo(1f, Motion.calm())
    }
    val rise = with(LocalDensity.current) { if (reduceMotion) 0f else 26.dp.toPx() }
    return shiftedBy { Offset(0f, (1 - progress.value) * rise) }.roomyLayer(top = roomAbove) {
        // The last hundredth would take as long as all the rest.
        alpha = if (progress.value > 0.99f) 1f else progress.value.coerceIn(0f, 1f)
        if (!reduceMotion) blur((1 - progress.value) * 8 * density)
    }
}

/** Remembers where things stood on a page, so that they glide to their new place when the order changes. */
@Stable
class Places(private val scope: CoroutineScope) {
    internal var page: LayoutCoordinates? = null
    private class Place(var at: Offset) {
        /** How far it still is from where the layout has already put it. */
        var shift by mutableStateOf(Offset.Zero)
        var job: Job? = null
    }
    private val places = HashMap<Any, Place>()

    /** Notes where something is now. True if it has to be drawn elsewhere for a while. */
    internal fun put(key: Any, coordinates: LayoutCoordinates): Boolean {
        val page = page?.takeIf { it.isAttached } ?: return false
        if (!coordinates.isAttached) return false
        val now = page.localPositionOf(coordinates, Offset.Zero)
        val place = places[key]
        if (place == null) { places[key] = Place(now); return false }
        val jump = place.at - now
        if (jump.getDistance() < 1f) return false
        place.at = now
        place.shift += jump
        place.job?.cancel()
        place.job = scope.launch { animate(Offset.VectorConverter, place.shift, Offset.Zero, animationSpec = Motion.calm()) { value, _ -> place.shift = value } }
        return true
    }

    fun shift(key: Any): Offset = places[key]?.shift ?: Offset.Zero

    /** Drops everything that isn't on the page any more. */
    fun keepOnly(keys: Set<Any>) { places.keys.retainAll(keys) }
}

fun Modifier.placesOf(places: Places): Modifier = onPlaced { places.page = it }

/** Glides to wherever the layout puts it next. Things are recognized by [key], even when they move to another group. */
fun Modifier.glides(places: Places, key: Any): Modifier = then(GlideElement(places, key, true))

/** Only takes note of the place, for a tile that does the gliding itself. */
fun Modifier.noted(places: Places, key: Any): Modifier = then(GlideElement(places, key, false))

private data class GlideElement(val places: Places, val key: Any, val moves: Boolean) : ModifierNodeElement<GlideNode>() {
    override fun create() = GlideNode(places, key, moves)
    override fun update(node: GlideNode) { node.places = places; node.key = key; node.moves = moves }
}

private class GlideNode(var places: Places, var key: Any, var moves: Boolean) : Modifier.Node(), DrawModifierNode, GlobalPositionAwareModifierNode {
    override fun onGloballyPositioned(coordinates: LayoutCoordinates) {
        // Drawn again in this very frame, or it would show up at its new place for a moment.
        if (places.put(key, coordinates)) invalidateDraw()
    }

    override fun ContentDrawScope.draw() {
        val (x, y) = if (moves) places.shift(key) else Offset.Zero
        if (x == 0f && y == 0f) drawContent() else translate(x, y) { this@draw.drawContent() }
    }
}

// endregion
// region Flights

/** Icons on their way. Sideways and downward motion ride different springs, which bends the path. */
@Composable
fun FlightLayer(deck: Deck) {
    Box(Modifier.fillMaxSize()) {
        deck.flights.forEach { flight -> key(flight) { FlyingIcon(flight) } }
    }
}

@Composable
private fun FlyingIcon(flight: Deck.Flight) {
    val x = remember { Animatable(0f) }
    val y = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        delay(flight.delay)
        launch { x.animateTo(1f, Motion.flyX()) }
        launch { y.animateTo(1f, Motion.flyY()) }
    }
    val (from, to) = flight.from to flight.to
    IconTile(
        flight.icon, flight.colorHex, with(LocalDensity.current) { to.width.toDp() },
        Modifier.graphicsLayer {
            val scale = lerp(from.width / maxOf(to.width, 1f), 1f, y.value)
            scaleX = scale; scaleY = scale
            translationX = lerp(from.center.x, to.center.x, x.value) - to.width / 2
            translationY = lerp(from.center.y, to.center.y, y.value) - to.height / 2
        },
    )
}

/** Goes past its ends, as a spring does. */
fun lerp(from: Float, to: Float, at: Float) = from + (to - from) * at

// endregion
