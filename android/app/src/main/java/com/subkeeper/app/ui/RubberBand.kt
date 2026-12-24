package com.subkeeper.app.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.OverscrollEffect
import androidx.compose.foundation.OverscrollFactory
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.layout.Measurable
import androidx.compose.ui.layout.MeasureResult
import androidx.compose.ui.layout.MeasureScope
import androidx.compose.ui.node.DelegatableNode
import androidx.compose.ui.node.LayoutModifierNode
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Velocity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.sign

/** Pages give at their ends like on iOS: they come along with the finger, ever more reluctantly, and spring back. */
class RubberBandFactory : OverscrollFactory {
    override fun createOverscrollEffect(): OverscrollEffect = RubberBand()
    override fun equals(other: Any?) = other is RubberBandFactory
    override fun hashCode() = 7
}

private class RubberBand : OverscrollEffect {
    /** How far the content has been pulled past its end, in pixels on the screen. */
    private val pull = Animatable(0f)
    private val pullX = Animatable(0f)
    private var size = Size(1f, 1f)
    private val band = Node()

    override val node: DelegatableNode get() = band
    override val isInProgress: Boolean get() = pull.value != 0f || pullX.value != 0f

    /** The further it is out, the less it follows. */
    private fun resist(at: Float, delta: Float, length: Float): Float {
        val give = 1 - (abs(at) / (length * 0.55f)).coerceIn(0f, 1f)
        return at + delta * 0.55f * give * give
    }

    private fun move(value: Animatable<Float, *>, to: Float) {
        band.scope?.launch(start = CoroutineStart.UNDISPATCHED) { value.snapTo(to) }
    }

    override fun applyToScroll(delta: Offset, source: NestedScrollSource, performScroll: (Offset) -> Offset): Offset {
        if (source != NestedScrollSource.UserInput) return performScroll(delta)
        // First back to where the content ends, then on.
        fun release(value: Animatable<Float, *>, d: Float): Float {
            if (value.value == 0f || sign(d) == sign(value.value) || d == 0f) return 0f
            val next = if (abs(d) >= abs(value.value)) 0f else value.value + d
            val used = next - value.value
            move(value, next)
            return used
        }
        val used = Offset(release(pullX, delta.x), release(pull, delta.y))
        val left = delta - used
        val done = performScroll(left)
        val over = left - done
        if (abs(over.y) > 0.5f) move(pull, resist(pull.value, over.y, size.height))
        if (abs(over.x) > 0.5f) move(pullX, resist(pullX.value, over.x, size.width))
        return delta
    }

    override suspend fun applyToFling(velocity: Velocity, performFling: suspend (Velocity) -> Velocity) {
        val wasOut = isInProgress
        val done = if (wasOut) Velocity.Zero else performFling(velocity)
        val left = velocity - done
        val scope = band.scope ?: return
        // What is left of the speed carries it a little past the end.
        if (pull.value != 0f || abs(left.y) > 50) scope.launch { pull.animateTo(0f, Motion.of(0.42f, 1f), left.y * 0.22f) }
        if (pullX.value != 0f || abs(left.x) > 50) scope.launch { pullX.animateTo(0f, Motion.of(0.42f, 1f), left.x * 0.22f) }
    }

    private inner class Node : Modifier.Node(), LayoutModifierNode {
        val scope: CoroutineScope? get() = if (isAttached) coroutineScope else null

        override fun MeasureScope.measure(measurable: Measurable, constraints: Constraints): MeasureResult {
            val placeable = measurable.measure(constraints)
            size = Size(placeable.width.toFloat(), placeable.height.toFloat())
            return layout(placeable.width, placeable.height) {
                placeable.placeWithLayer(0, 0) {
                    translationX = pullX.value
                    translationY = pull.value
                }
            }
        }
    }
}
