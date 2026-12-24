package com.subkeeper.app.ui

import android.os.Build
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.EnterExitState
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.GraphicsLayerScope
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.AlignmentLine
import androidx.compose.ui.layout.FirstBaseline
import androidx.compose.ui.layout.LastBaseline
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.subkeeper.app.util.Money
import kotlin.math.roundToInt

/** A symbol without a description: the control around it speaks for it. */
@Composable
fun Symbol(vector: ImageVector, tint: Color, size: Dp, modifier: Modifier = Modifier) = Icon(vector, null, modifier.size(size), tint)

/** Softens a layer where the phone can. [radius] in pixels. */
fun GraphicsLayerScope.blur(radius: Float) {
    renderEffect = if (radius > 0.5f && Build.VERSION.SDK_INT >= 31) BlurEffect(radius, radius, TileMode.Decal) else null
}

/** Gives a little under the finger, instead of the ripple Android would draw. */
fun Modifier.pressable(
    label: String? = null, enabled: Boolean = true, shrink: Float = 0.965f, role: Role? = Role.Button,
    onLongClick: (() -> Unit)? = null, onClick: () -> Unit,
): Modifier = composed {
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) shrink else 1f, Motion.press(), label = "press")
    val haptics = LocalHapticFeedback.current
    graphicsLayer { scaleX = scale; scaleY = scale }
        .combinedClickable(
            source, indication = null, enabled = enabled, role = role, hapticFeedbackEnabled = false,
            onLongClick = onLongClick?.let { { haptics.performHapticFeedback(HapticFeedbackType.LongPress); it() } }, onClick = onClick,
        )
        .then(if (label != null) Modifier.semantics { contentDescription = label } else Modifier)
}

/** A tap without any visible reaction, for things that react in their own way. */
fun Modifier.tappable(label: String? = null, enabled: Boolean = true, role: Role? = Role.Button, onClick: () -> Unit) = pressable(label, enabled, 1f, role, onClick = onClick)

private fun GraphicsLayerScope.shrink(scale: Float) {
    scaleX = scale; scaleY = scale
    transformOrigin = TransformOrigin(0f, 0f)
}

/** Shrinks the whole thing when there isn't enough room for it. */
fun Modifier.fitWidth() = layout { measurable, constraints ->
    val placeable = measurable.measure(Constraints(maxHeight = constraints.maxHeight))
    val scale = if (constraints.hasBoundedWidth) minOf(1f, constraints.maxWidth / placeable.width.coerceAtLeast(1).toFloat()) else 1f
    val lines = listOf<AlignmentLine>(FirstBaseline, LastBaseline).filter { placeable[it] != AlignmentLine.Unspecified }.associateWith { (placeable[it] * scale).roundToInt() }
    layout((placeable.width * scale).roundToInt(), (placeable.height * scale).roundToInt(), lines) { placeable.placeWithLayer(0, 0) { shrink(scale) } }
}

/** Lets a line of text get smaller, down to [least], before it is cut off. */
fun Modifier.shrinksToFit(least: Float) = layout { measurable, constraints ->
    val natural = if (constraints.hasBoundedWidth) measurable.maxIntrinsicWidth(constraints.maxHeight) else 0
    if (natural <= constraints.maxWidth) {
        val placeable = measurable.measure(constraints)
        return@layout layout(placeable.width, placeable.height) { placeable.place(0, 0) }
    }
    val scale = maxOf(least, constraints.maxWidth / natural.toFloat())
    val placeable = measurable.measure(Constraints(maxWidth = (constraints.maxWidth / scale).toInt()))
    layout((placeable.width * scale).roundToInt().coerceAtMost(constraints.maxWidth), (placeable.height * scale).roundToInt()) { placeable.placeWithLayer(0, 0) { shrink(scale) } }
}

/** How far away the eye is from something that turns. Android counts this in steps of 72 pixels. */
fun GraphicsLayerScope.eyeAt(distance: Dp) { cameraDistance = distance.toPx() / 72 }

// region Buttons

/** The one thing to do on a page. */
@Composable
fun PrimaryButton(title: String, modifier: Modifier = Modifier, enabled: Boolean = true, onClick: () -> Unit) {
    val palette = AppTheme.palette
    val alpha by animateFloatAsState(if (enabled) 1f else 0.4f, label = "enabled")
    Box(
        modifier.fillMaxWidth().pressable(enabled = enabled, onClick = onClick).graphicsLayer { this.alpha = alpha }.height(54.dp).background(palette.accent, CircleShape),
        Alignment.Center,
    ) { Label(title, Type.headline, color = palette.onAccent) }
}

@Composable
fun FilterChip(title: String, selected: Boolean, onClick: () -> Unit) {
    val palette = AppTheme.palette
    val back by animateColorAsState(if (selected) palette.accent else palette.surface, tween(160), label = "chip")
    val front by animateColorAsState(if (selected) palette.onAccent else palette.label, tween(160), label = "chip")
    Box(
        Modifier.pressable(onClick = onClick).semantics { this.selected = selected }.padding(vertical = 3.dp).height(38.dp).clip(CircleShape).background(back).padding(horizontal = 14.dp),
        Alignment.Center,
    ) { Label(title, Type.subheadMedium, color = front) }
}

// endregion
// region Figures

/** Text whose characters roll to their new value one by one, the way iOS counts. Lines up from the right. */
@Composable
fun RollingText(text: String, value: Double, style: androidx.compose.ui.text.TextStyle, color: Color = AppTheme.palette.label, modifier: Modifier = Modifier) {
    var last by remember { mutableStateOf(value) }
    var up by remember { mutableStateOf(true) }
    if (value != last) { up = value > last; last = value }
    // Places stay for a while after the text got shorter, so the last digits can leave.
    val places = remember { intArrayOf(0) }
    places[0] = maxOf(places[0], text.length)
    // Figures on their way in or out must not move the line they stand on.
    val measurer = rememberTextMeasurer()
    val still = remember(style, measurer) { measurer.measure("0", style) }
    val line = Modifier.layout { measurable, constraints ->
        val placeable = measurable.measure(constraints)
        val lines = mapOf<AlignmentLine, Int>(FirstBaseline to still.firstBaseline.roundToInt(), LastBaseline to still.lastBaseline.roundToInt())
        layout(placeable.width, still.size.height, lines) { placeable.place(0, 0) }
    }
    Row(modifier.then(line).clearAndSetSemantics { contentDescription = text }) {
        for (place in places[0] - 1 downTo 0) key(place) {
            AnimatedContent(
                text.getOrNull(text.length - 1 - place),
                transitionSpec = {
                    val sign = if (up) 1 else -1
                    (slideInVertically(Motion.count()) { (it * 0.55f * sign).toInt() } + fadeIn(tween(260)) togetherWith
                        slideOutVertically(Motion.count()) { (-it * 0.55f * sign).toInt() } + fadeOut(tween(180)))
                        .using(SizeTransform(clip = false) { _, _ -> Motion.of(0.45f, 1f) })
                },
                label = "digit",
            ) { char ->
                val haze by transition.animateFloat({ tween(260) }, label = "haze") { if (it == EnterExitState.Visible) 0f else 6f }
                BasicText(char?.toString() ?: "", Modifier.graphicsLayer { blur(haze * density) }, style, color = { color }, maxLines = 1, softWrap = false)
            }
        }
    }
}

/** The one figure a page is about: large whole units, a small currency sign, quiet cents. */
@Composable
fun AmountDisplay(amount: Double, code: String, size: Float = 70f, modifier: Modifier = Modifier, rolls: Boolean = true) {
    val text = Money.format(amount, code)
    val digits = text.indexOfFirst { it.isDigit() }.coerceAtLeast(0)
    val point = text.lastIndexOf('.').let { if (it < 0) text.length else it }
    val whole = text.substring(digits, point)
    // Long amounts step down as a whole, so the three sizes keep their proportions.
    val scaled = size * if (whole.length > 7) 0.74f else if (whole.length > 5) 0.88f else 1f
    val large = Type.style(scaled, 600, scaled * 1.2f, -0.03f)
    val small = Type.style(scaled * 0.56f, 600, scaled * 0.68f, -0.01f)
    val palette = AppTheme.palette
    Row(modifier.fitWidth().clearAndSetSemantics { contentDescription = text }) {
        Label(text.substring(0, digits), small, Modifier.alignByBaseline().padding(end = (scaled * 0.03f).dp))
        if (rolls) {
            RollingText(whole, amount, large, palette.label, Modifier.alignByBaseline())
            RollingText(text.substring(point), amount, small, palette.tertiary, Modifier.alignByBaseline())
        } else {
            Label(whole, large, Modifier.alignByBaseline())
            Label(text.substring(point), small, Modifier.alignByBaseline(), palette.tertiary)
        }
    }
}

// endregion
