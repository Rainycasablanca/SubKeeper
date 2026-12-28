// How the selection of a glass bar moves: numbers in, numbers out, all in dp. Drive it with rememberMover().
package glass

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import kotlinx.coroutines.channels.Channel
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.sign
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.tanh

/** A value on a spring of its own. It is moved on by hand, so that many of them can share one loop and one frame. */
class Swing(var x: Float = 0f) {
    var v = 0f
        private set

    /** [response] is the time of one swing in seconds, the way iOS counts it. True while it still moves. */
    fun step(target: Float, response: Float, damping: Float, dt: Float, rest: Float = 0.0005f): Boolean {
        val w = 2 * PI.toFloat() / response
        val d = x - target
        if (damping >= 0.9995f) {
            val b = v + w * d
            val e = exp(-w * dt)
            x = target + (d + b * dt) * e
            v = (v - w * b * dt) * e
        } else {
            val turn = w * sqrt(1 - damping * damping)
            val b = (v + damping * w * d) / turn
            val e = exp(-damping * w * dt)
            val c = cos(turn * dt)
            val s = sin(turn * dt)
            val swing = (d * c + b * s) * e
            x = target + swing
            v = e * turn * (b * c - d * s) - damping * w * swing
        }
        if (abs(x - target) >= rest || abs(v) >= rest * 20) return true
        settle(target)
        return false
    }

    fun settle(at: Float) { x = at; v = 0f }

    /** A shove, in units per second. */
    fun kick(speed: Float) { v += speed }
}

/** Calls what it was made for on every frame while something moves, and not at all while nothing does. */
class Mover internal constructor() {
    internal val calls = Channel<Unit>(Channel.CONFLATED)
    private var frame by mutableLongStateOf(0L)

    /** Read this while drawing or placing whatever moves. */
    fun follow() { frame }
    fun wake() { calls.trySend(Unit) }
    internal fun moved() { frame++ }
}

@Composable
fun rememberMover(step: (Float) -> Boolean): Mover {
    val mover = remember { Mover() }
    val move by rememberUpdatedState(step)
    LaunchedEffect(mover) {
        for (call in mover.calls) {
            var last = withFrameNanos { it }
            do {
                val now = withFrameNanos { it }
                // After a hitch things go on from where they were instead of jumping ahead.
                val goes = move(((now - last) / 1e9f).coerceIn(0f, 0.034f))
                last = now
                mover.moved()
            } while (goes)
        }
    }
    return mover
}

/** How the lens of a row of choices behaves. Lengths are in dp. */
class LensKind(
    /** How much wider and taller than the resting pill the lens is. */
    val wider: Float, val taller: Float, val zoom: Float,
    /** Landing on a choice. */
    val response: Float, val damping: Float,
    /** The bar under it swells, and stretches after a finger that leaves it. */
    val pulls: Boolean,
)

/**
 * A row of choices whose selection lifts into a lens under a finger, follows it, thins and lengthens as it speeds up and
 * lands on a choice, while the bar swells under the press and stretches after a finger that leaves it. No drawing here:
 * numbers in, numbers out, all in dp from the bar's top left corner.
 *
 * The laws and their figures are those of github.com/unzoid/liquid-glass (MIT, see THIRD-PARTY.md).
 */
class LensMotion(private val kind: LensKind, private val count: Int, private val item: Float, private val inset: Float, private val height: Float, selected: Int) {
    var index = selected
        private set
    private val width = item * count + inset * 2
    private val pill = height - inset * 2

    private val place = Swing(centre(selected))
    private val lift = Swing()
    private val clear = Swing()
    private val grow = Swing(1f)
    private val pullX = Swing()
    private val pullY = Swing()
    private val strain = Swing()
    private val flex = Flex()

    private var goal = place.x
    private var isFollowing = false
    private var isRaised = false
    private var raisedFor = 0f
    private var isLowering = false
    /** Let go away from its place: the lens stays up until it is nearly there. */
    private var isArriving = false

    private class Hold(val index: Int, val x: Float, val y: Float) { var over = index; var isDragged = false }
    private var hold: Hold? = null
    val isHeld get() = hold != null
    /** The choice under the finger, or the chosen one. */
    val over get() = hold?.over ?: index

    // What is on the screen now.
    val barX get() = pullX.x * barScaleX
    val barY get() = pullY.x * barScaleY
    val barScaleX get() = maxOf(0.01f, grow.x + strain.x)
    val barScaleY get() = maxOf(0.01f, grow.x - strain.x)
    val lensX get() = place.x + flex.drift.x * flex.width.x
    val lensWidth get() = (item + kind.wider * lift.x) * flex.width.x
    val lensHeight get() = (pill + kind.taller * lift.x) * flex.height.x
    /** How much of the glass there is, and how far it is up. */
    val presence get() = clear.x.coerceIn(0f, 1f)
    val rise get() = lift.x.coerceIn(0f, 1f)

    fun centre(i: Int) = inset + item * (i + 0.5f)
    private fun choiceAt(x: Float) = ((x - inset) / item).let { if (it < 0 || it >= count) -1 else it.toInt() }
    private fun nearest(x: Float) = ((x - inset) / item).toInt().coerceIn(0, count - 1)

    private var to = FloatArray(4).also { it[0] = 1f } // scale, pull x, pull y, strain

    fun press(x: Float, y: Float) {
        val i = nearest(x)
        isArriving = false; isLowering = false
        hold = Hold(i, x, y)
        pullTo(x, y)
        goal = centre(i); isFollowing = false
        isRaised = true; raisedFor = 0f
    }

    fun move(x: Float, y: Float) {
        val hold = hold ?: return
        val way = x - hold.x
        hold.over = choiceAt(x).takeIf { it >= 0 } ?: nearest(x)
        pullTo(x, y)
        if (way == 0f && !hold.isDragged) return
        hold.isDragged = true
        goal = (centre(hold.index) + way).coerceIn(item / 2, maxOf(item / 2, width - item / 2)); isFollowing = true
    }

    /** Lets go: the selection lands on what is under the finger, or goes back if [chooses] is false. */
    fun release(chooses: Boolean): Int {
        val hold = hold ?: return index
        this.hold = null
        to = floatArrayOf(1f, 0f, 0f, 0f)
        if (chooses) index = hold.over
        goal = centre(index); isFollowing = false
        isArriving = abs(place.x - goal) >= NEAR
        isLowering = !isArriving
        return index
    }

    /** Chosen from outside: the pill slides there and stays a pill. */
    fun select(i: Int) {
        if (hold != null || i == index) return
        index = i
        goal = centre(i); isFollowing = false
    }

    /** Puts everything where it rests. */
    fun rest(i: Int) {
        index = i; hold = null; goal = centre(i)
        place.settle(goal); lift.settle(0f); clear.settle(0f); grow.settle(1f); pullX.settle(0f); pullY.settle(0f); strain.settle(0f)
        to = floatArrayOf(1f, 0f, 0f, 0f)
        isRaised = false; isLowering = false; isArriving = false
        flex.reset()
    }

    /** Long bars swell less and tall ones are heavier. */
    private val mass = ((minOf(width, height) - 44) / 116).coerceIn(0f, 1f)

    private fun pullTo(x: Float, y: Float) {
        val hold = hold ?: return
        if (!kind.pulls) return
        // Within the bar only a quarter of the way counts, past its edge all of it.
        fun along(now: Float, start: Float, length: Float): Float {
            val way = now - start
            val inside = now.coerceIn(0f, length) - start.coerceIn(0f, length)
            return sign(way) * minOf(PULL / length, (abs(way) - 0.75f * abs(inside)) / (6000 + 18000 * mass))
        }
        val dx = along(x, hold.x, width)
        val dy = along(y, hold.y, height)
        to = floatArrayOf(1 + (16 - 12 * mass) / width, dx * width, dy * height, abs(dx) - abs(dy))
    }

    /** Moves everything on by [dt] seconds. True while anything still moves. */
    fun step(dt: Float): Boolean {
        val a = if (isFollowing) place.step(goal, 0.2f, 0.85f, dt, TINY) else place.step(goal, kind.response, kind.damping, dt, TINY)
        if (isArriving && abs(place.x - goal) < NEAR) { isArriving = false; isLowering = true }
        raisedFor += dt
        if (isLowering && raisedFor >= HANG) { isRaised = false; isLowering = false }
        val b = lift.step(if (isRaised) 1f else 0f, 0.25f, 1f, dt)
        val c = clear.step(if (isRaised) 1f else 0f, if (isRaised) 0.25f else 0.4f, 1f, dt, 0.004f)
        val response = if (hold != null) 0.314f else 0.36f
        val damping = if (hold != null) 0.625f else 0.6f
        val d = grow.step(to[0], response, damping, dt, TINY / width)
        val e = pullX.step(to[1], response, damping, dt, TINY)
        val f = pullY.step(to[2], response, damping, dt, TINY)
        val g = strain.step(to[3], response, damping, dt, TINY / width)
        // It goes on until the lens has its own shape back: let go of sooner, it would snap to it.
        val bends = if (isRaised || b || c || flex.isBent) flex.step(dt, pullX.x + place.x, item + if (isRaised) kind.wider else 0f, pill + if (isRaised) kind.taller else 0f) else { flex.reset(); false }
        return a || b || c || d || e || f || g || bends || isArriving || isLowering || hold != null
    }

    /** The lens gives way to its own speed: speeding up it lengthens and thins, slowing down it gathers. */
    private class Flex {
        val width = Swing(1f)
        val height = Swing(1f)
        val drift = Swing()
        var isBent = false
            private set
        private var at = Float.NaN
        private var speed = 0f
        private var change = 0f
        private var isSampled = false
        private var since = 0f
        private var toWidth = 1f
        private var toHeight = 1f
        private var toDrift = 0f
        private var response = 0.444f
        private var damping = 0.56f

        fun reset() {
            width.settle(1f); height.settle(1f); drift.settle(0f)
            at = Float.NaN; speed = 0f; change = 0f; since = 0f; isSampled = false; isBent = false
            toWidth = 1f; toHeight = 1f; toDrift = 0f
        }

        fun step(dt: Float, x: Float, w: Float, h: Float): Boolean {
            since += dt
            val drawn = x + drift.x * width.x
            if (at.isNaN() || since > 0.05f) {
                at = drawn; speed = 0f; change = 0f; since = 0f; isSampled = false
            } else if (since >= 0.4f / 120) {
                val next = at + 0.3f * (drawn - at)
                val weight = if (isSampled) 0.3f else 1f
                val now = speed + weight * ((next - at) / since - speed)
                change += weight * ((abs(now) - abs(speed)) / since - change)
                speed = now; at = next; isSampled = true; since = 0f
            }
            val a = width.step(toWidth, response, damping, dt, TINY / w)
            val b = height.step(toHeight, response, damping, dt, TINY / h)
            val c = drift.step(toDrift, response, damping, dt, TINY)
            val t = ((minOf(w, h) - 37) / 33).coerceIn(0f, 1f)
            val room = 10 + 90 * t
            val low = 0.9f - 0.15f * t
            val high = 1.1f + 0.05f * t
            val push = if (abs(change) < 0.001f) 0f else change / (2000 + 500 * t)
            val widest = minOf(high, 1 + room / w)
            val thinnest = maxOf(low, 1 - room / h)
            toWidth = soft(1 + push * (widest - 1), maxOf(low, 1 - room / w), widest)
            toHeight = soft(1 + push * (thinnest - 1), thinnest, minOf(high, 1 + room / h))
            toDrift = (1 - toWidth) * w / 2 * if (speed < -0.001f) -1 else 1
            response = 0.444f + 0.056f * t
            damping = 0.56f + 0.34f * t
            isBent = a || b || c || abs(toWidth - width.x) > 1e-3f || abs(toHeight - height.x) > 1e-3f
            return isBent
        }

        /** Past [low] and [high] a value goes on only a little further, and ever less. */
        private fun soft(x: Float, low: Float, high: Float): Float {
            val edge = x.coerceIn(low, high)
            val tail = (high - low) / 3
            return if (tail > 0) edge + tail * tanh(0.55f * (x - edge) / tail) else edge
        }
    }

    companion object {
        /** Up for this long at the least, however short the press. */
        private const val HANG = 0.22f
        /** Let go, the lens stays up until it is this near its place. */
        private const val NEAR = 8f
        /** The furthest a pull takes the bar. */
        private const val PULL = 32f
        private const val TINY = 0.02f

        val tabs = LensKind(16f, 16f, 1.16f, 0.4f, 0.85f, pulls = true)
    }
}
