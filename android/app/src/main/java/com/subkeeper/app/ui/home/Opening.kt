package com.subkeeper.app.ui.home

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.subkeeper.app.R
import com.subkeeper.app.data.Charges
import com.subkeeper.app.data.Subscription
import com.subkeeper.app.ui.AppTheme
import com.subkeeper.app.ui.Glyphs
import com.subkeeper.app.ui.IconTile
import com.subkeeper.app.ui.Label
import com.subkeeper.app.ui.LocalReduceMotion
import com.subkeeper.app.ui.Motion
import com.subkeeper.app.ui.PrimaryButton
import com.subkeeper.app.ui.Type
import com.subkeeper.app.ui.blur
import com.subkeeper.app.ui.glass.CircleButton
import com.subkeeper.app.ui.rememberHaptics
import com.subkeeper.app.ui.rememberTilt
import com.subkeeper.app.util.L10n.t
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import java.time.LocalDate
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

private class Piece(val subscription: Subscription, val size: Dp, val angle: Float, val radius: Float, val key: String)

/**
 * Shown once per cold launch. It starts as an exact copy of the system's launch screen, the receipt hops, the logos of
 * your own subscriptions burst out of it, and each one flies to its place on the page.
 */
@Composable
fun Opening(list: List<Subscription>, today: LocalDate, bounds: Rect, isLaunchScreenGone: () -> Boolean, onReveal: () -> Unit, onFinish: () -> Unit) {
    val deck = LocalDeck.current
    val reduceMotion = LocalReduceMotion.current
    val haptics = rememberHaptics()
    var stage by remember { mutableIntStateOf(0) }
    val slots = remember { HashMap<String, Rect?>() }
    val pieces = remember { if (reduceMotion) emptyList() else makePieces(list, today) }
    val squash = remember { Animatable(1f) }
    val hop = remember { Animatable(0f) }
    val gone = remember { Animatable(0f) }

    LaunchedEffect(Unit) {
        deck.hidden = pieces.map { it.key }.toSet()
        // The system's launch screen hands over first. A slow phone that is already busy animating would keep it waiting
        // for too long, and the window would get stuck halfway.
        withTimeoutOrNull(1500) { snapshotFlow { isLaunchScreenGone() }.first { it } }
        if (reduceMotion) {
            onReveal()
            gone.animateTo(1f, tween(300))
            onFinish()
            return@LaunchedEffect
        }
        withFrameNanos { }
        delay(100)
        launch {
            squash.animateTo(0.88f, tween(140)); squash.animateTo(1.08f, tween(180)); squash.animateTo(1f, tween(200))
        }
        launch { delay(140); hop.animateTo(-46f, tween(240, easing = CubicBezierEasing(0.2f, 0.6f, 0.4f, 1f))) }
        delay(340)
        launch { gone.animateTo(1f, tween(280, easing = Motion.easeOut)) }
        haptics.bump()
        stage = 1
        delay(if (pieces.isEmpty()) 120 else 1000)
        for (piece in pieces) slots[piece.key] = deck.frames[piece.key]?.takeIf { bounds.contains(it.center) }
        deck.hidden = pieces.filter { slots[it.key] != null }.map { it.key }.toSet()
        stage = 2
        onReveal()
        delay(if (pieces.isEmpty()) 100 else 1250)
        deck.hidden -= pieces.map { it.key }.toSet()
        onFinish()
    }

    var middle by remember { mutableStateOf(Offset.Zero) }
    Box(Modifier.fillMaxSize().onGloballyPositioned { middle = Offset(it.size.width / 2f, it.size.height * 0.46f) }.clearAndSetSemantics { }) {
        if (middle != Offset.Zero) pieces.forEachIndexed { index, piece -> key(piece.key) { FlyingPiece(piece, index, stage, middle, slots[piece.key]) } }
        if (gone.value < 1f) Image(
            painterResource(R.drawable.launch_receipt), null,
            Modifier.align(Alignment.Center).size(135.dp, 155.dp).graphicsLayer {
                transformOrigin = TransformOrigin(0.5f, 1f)
                val shrink = 1 - 0.7f * gone.value
                scaleX = (2 - squash.value) * shrink; scaleY = squash.value * shrink
                // Shrinks towards its middle, although it is squashed from the ground up.
                translationY = hop.value.dp.toPx() - (1 - shrink) * size.height / 2
                alpha = 1 - gone.value
                blur(gone.value * 14 * density)
            },
        )
    }
}

/** The next payments form the inner circle; a few of the others drift around them. */
private fun makePieces(list: List<Subscription>, today: LocalDate): List<Piece> {
    val ordered = (Charges.near(list, today) + Charges.later(list, today)).map { it.subscription }.distinctBy { it.id }
    fun circle(items: List<Subscription>, size: Dp, radius: Float, turn: Float) = items.mapIndexed { index, item ->
        Piece(item, size, (index * 2 * PI / items.size).toFloat() + turn, radius, HomeTab.OVERVIEW.key(item.id))
    }
    val inner = ordered.take(4)
    return circle(inner, 76.dp, if (inner.size > 1) 74f else 0f, 0.4f) + circle(ordered.drop(4).take(7), 54.dp, 164f, 0f)
}

@Composable
private fun FlyingPiece(piece: Piece, index: Int, stage: Int, middle: Offset, slot: Rect?) {
    val x = remember { Animatable(0f) }
    val y = remember { Animatable(0f) }
    val scale = remember { Animatable(0.05f) }
    val turn = remember { Animatable(-70f - index * 6) }
    val seen = remember { Animatable(0f) }
    val density = LocalDensity.current.density
    val size = piece.size.value * density
    val out = Offset(cos(piece.angle) * piece.radius * 0.92f, sin(piece.angle) * piece.radius * 1.14f) * density

    LaunchedEffect(stage) {
        suspend fun CoroutineScope.go(to: Offset, grown: Float, visible: Float, wait: Long, sideways: FiniteAnimationSpec<Float>, downward: FiniteAnimationSpec<Float>) {
            delay(wait)
            launch { x.animateTo(to.x, sideways) }
            launch { y.animateTo(to.y, downward) }
            launch { scale.animateTo(grown, downward) }
            launch { turn.animateTo(0f, downward) }
            launch { seen.animateTo(visible, if (stage == 1) tween(220) else downward) }
        }
        if (stage == 1) go(out, 1f, 1f, index * 34L, Motion.of(0.8f, 0.73f), Motion.of(0.8f, 0.73f))
        if (stage == 2) {
            if (slot != null) go(slot.center - middle, slot.width / size, 1f, index * 45L, Motion.of(0.57f, 0.87f), Motion.of(0.61f, 0.75f))
            // Pieces without a place on the page drift past the viewer.
            else go(out + Offset(cos(piece.angle) * 260, sin(piece.angle) * 300) * density, 2.4f, 0f, 0, tween(500, easing = Motion.easeIn), tween(500, easing = Motion.easeIn))
        }
    }
    IconTile(
        piece.subscription.icon, piece.subscription.colorHex, piece.size,
        Modifier.graphicsLayer {
            translationX = middle.x + x.value - size / 2
            translationY = middle.y + y.value - size / 2
            scaleX = scale.value; scaleY = scale.value
            rotationZ = turn.value
            alpha = seen.value.coerceIn(0f, 1f)
            blur((1 - seen.value.coerceIn(0f, 1f)) * 14 * density)
        },
    )
}

// region Empty

@Composable
fun EmptyHome(openSettings: () -> Unit, modifier: Modifier = Modifier, add: (Rect?) -> Unit) {
    val deck = LocalDeck.current
    var button by remember { mutableStateOf<Rect?>(null) }
    val top = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    Box(modifier.fillMaxSize(), Alignment.TopCenter) {
        CircleButton(Glyphs.gear, t("设置", "Settings"), Modifier.align(Alignment.TopEnd).padding(top = top + 6.dp, end = Home.margin), glyph = 22.dp, onClick = openSettings)
        Column(Modifier.widthIn(max = Home.maxWidth).fillMaxSize().systemBarsPadding().padding(horizontal = 24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Spacer(Modifier.height(50.dp).weight(1f))
            LogoCloud(Modifier.fillMaxWidth().height(380.dp))
            Label(t("所有订阅，一眼看清", "Every subscription, at a glance"), Type.title, Modifier.entrance(2), lines = 2, align = TextAlign.Center)
            Label(
                t("添加第一个，看看这个月还要付多少。", "Add your first one to see what's still due this month."), Type.body, Modifier.padding(top = 8.dp).entrance(3),
                AppTheme.palette.secondary, lines = 3, align = TextAlign.Center,
            )
            Spacer(Modifier.weight(1f))
            PrimaryButton(
                t("添加订阅", "Add subscription"),
                Modifier.padding(bottom = 16.dp).entrance(4).onGloballyPositioned { button = deck.locate(it) },
            ) { add(button) }
        }
    }
}

private class Logo(val icon: String, val angle: Float, val radius: Float, val size: Float)

private val logos = listOf(
    Logo("logo:netflix", 0.5f, 74f, 76f), Logo("logo:icloud", 2.1f, 74f, 76f), Logo("logo:spotify", 3.7f, 74f, 76f), Logo("logo:chatgpt", 5.3f, 74f, 76f),
    Logo("logo:youtube", 0f, 156f, 54f), Logo("logo:disneyplus", 1.05f, 156f, 54f), Logo("logo:bilibili", 2.1f, 156f, 54f),
    Logo("logo:applemusic", 3.15f, 156f, 54f), Logo("logo:notion", 4.2f, 156f, 54f), Logo("logo:claude", 5.25f, 156f, 54f),
)

/** Well-known logos burst out of the middle and stay afloat. Tilting the phone moves the near ones more than the far ones. */
@Composable
private fun LogoCloud(modifier: Modifier) {
    val deck = LocalDeck.current
    val reduceMotion = LocalReduceMotion.current
    val tilt = rememberTilt(deck.isRevealed)
    var time by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(deck.isRevealed) {
        if (reduceMotion || !deck.isRevealed) return@LaunchedEffect
        val began = withFrameNanos { it }
        while (true) withFrameNanos { time = (it - began) / 1e9f }
    }
    Box(modifier.clearAndSetSemantics { }, Alignment.Center) {
        logos.forEachIndexed { index, logo ->
            val out = remember { Animatable(if (reduceMotion) 1f else 0f) }
            LaunchedEffect(deck.isRevealed) {
                if (!deck.isRevealed) return@LaunchedEffect
                delay(index * 34L)
                out.animateTo(1f, Motion.of(0.8f, 0.73f))
            }
            IconTile(logo.icon, "#8E8E93", logo.size.dp, Modifier.graphicsLayer {
                val p = out.value
                val depth = logo.size / 76
                val bob = if (reduceMotion) 0f else sin(time * 0.9f + index * 1.7f) * 4
                translationX = (cos(logo.angle) * logo.radius * 0.94f * p + tilt.x * 1.3f * depth) * density
                translationY = (sin(logo.angle) * logo.radius * p + bob + tilt.y * 1.3f * depth) * density
                rotationZ = -70 * (1 - p)
                val s = lerp(0.05f, 1f, p)
                scaleX = s; scaleY = s
                alpha = (p * 2).coerceIn(0f, 1f)
                blur((1 - p) * 12 * density)
            })
        }
    }
}

// endregion
