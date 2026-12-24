package com.subkeeper.app.ui.detail

import android.content.Intent
import android.net.Uri
import androidx.activity.BackEventCompat
import androidx.activity.compose.BackHandler
import androidx.activity.compose.PredictiveBackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.subkeeper.app.data.BillingCycle
import com.subkeeper.app.data.BillingUnit
import com.subkeeper.app.data.Rates
import com.subkeeper.app.data.Settings
import com.subkeeper.app.data.Subscription
import com.subkeeper.app.data.SubscriptionStore
import com.subkeeper.app.data.isCard
import com.subkeeper.app.ui.AppTheme
import com.subkeeper.app.ui.Artwork
import com.subkeeper.app.ui.CardArt
import com.subkeeper.app.ui.CardBack
import com.subkeeper.app.ui.FloatingObject
import com.subkeeper.app.ui.Glyphs
import com.subkeeper.app.ui.Hairline
import com.subkeeper.app.ui.IconTile
import com.subkeeper.app.ui.Label
import com.subkeeper.app.ui.LocalReduceMotion
import com.subkeeper.app.ui.Motion
import com.subkeeper.app.ui.Shade
import com.subkeeper.app.ui.TopEdge
import com.subkeeper.app.ui.Type
import com.subkeeper.app.ui.blur
import com.subkeeper.app.ui.glass.CapsuleButton
import com.subkeeper.app.ui.glass.CircleButton
import com.subkeeper.app.ui.glass.GlassStyle
import com.subkeeper.app.ui.glass.LocalBackdrop
import com.subkeeper.app.ui.glass.LocalOverlays
import com.subkeeper.app.ui.glass.glass
import com.subkeeper.app.ui.glass.glassSource
import com.subkeeper.app.ui.glass.rememberBackdrop
import com.subkeeper.app.ui.home.Home
import com.subkeeper.app.ui.home.LocalDeck
import com.subkeeper.app.ui.home.lerp
import com.subkeeper.app.ui.home.roomyLayer
import com.subkeeper.app.ui.home.shiftedBy
import com.subkeeper.app.ui.pressable
import com.subkeeper.app.ui.rememberHaptics
import com.subkeeper.app.ui.tabular
import com.subkeeper.app.ui.tile
import com.subkeeper.app.util.DateText
import com.subkeeper.app.util.L10n.t
import com.subkeeper.app.util.Money
import com.subkeeper.app.util.colorFromHex
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.time.LocalDate
import kotlin.coroutines.cancellation.CancellationException

/** [sourceKey] names the icon or card on the page below that this one grows out of. */
class DetailRequest(
    val id: String, val sourceKey: String,
    /** How far that card had already been pulled up, and how it was leaning. */
    val lift: Float = 0f, val turn: Float = 0f,
)

/** The space the object has to itself. */
private val StageTop = 40.dp
private val StageHeight = 292.dp

/** One subscription up close. The icon or card flies in from where it was tapped, and back again. */
@Composable
fun DetailPage(request: DetailRequest, today: LocalDate, edit: () -> Unit, onCovered: (Boolean) -> Unit, onClosed: () -> Unit) {
    val deck = LocalDeck.current
    val overlays = LocalOverlays.current
    val context = LocalContext.current
    val density = LocalDensity.current
    val haptics = rememberHaptics()
    val reduceMotion = LocalReduceMotion.current
    val palette = AppTheme.palette
    val scope = rememberCoroutineScope()
    @Suppress("UNUSED_VARIABLE") val rates = Rates.revision

    // Stays readable while it flies home, even if it has just been deleted elsewhere.
    val last = remember { arrayOf(SubscriptionStore.get(request.id)) }
    SubscriptionStore.items.firstOrNull { it.id == request.id }?.let { last[0] = it }
    val s = last[0] ?: return LaunchedEffect(Unit) { onClosed() }

    val size = remember(s.icon) {
        if (s.isCard) CardArt.displayWidth(context, s.icon).let { DpSize(it, it / CardArt.ASPECT) } else DpSize(148.dp, 148.dp)
    }
    // 0 where the object came from, 1 where it rests on this page. Sideways and downward travel apart.
    val x = remember { Animatable(0f) }
    val y = remember { Animatable(0f) }
    val angle = remember { Animatable(0f) }
    val squash = remember { Animatable(1f) }
    val shade = remember { Animatable(0f) }
    val haze = remember { Animatable(0f) }
    val bar = remember { Animatable(0f) }
    val rows = remember { List(5) { Animatable(0f) } }
    /** How far the way back has already been taken, with the finger still on the screen. */
    val pull = remember { Animatable(Offset.Zero, Offset.VectorConverter) }
    val pulled by remember { derivedStateOf { (kotlin.math.abs(pull.value.x) / 150f).coerceIn(0f, 1f) } }
    /** Where the object rests. Taken on arrival and again just before leaving. */
    var rest by remember { mutableStateOf<Rect?>(null) }
    val live = remember { arrayOf<Rect?>(null) }
    var isOpen by remember { mutableStateOf(false) }
    var isSettled by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        // Its place on this page is known after the first layout.
        val spot = snapshotFlow { rest }.first { it != null }
        checkNotNull(spot)
        withFrameNanos { }
        deck.hidden += request.sourceKey
        withFrameNanos { }
        isOpen = true
        val downward: FiniteAnimationSpec<Float> = if (s.isCard) Motion.calm() else Motion.flyY()
        launch { x.animateTo(1f, Motion.flyX()) }
        launch { y.animateTo(1f, downward) }
        launch { shade.animateTo(1f, tween(300, easing = Motion.easeOut)) }
        launch { haze.animateTo(1f, tween(800, easing = Motion.easeOut)) }
        launch { bar.animateTo(1f, tween(250, easing = Motion.easeOut)) }
        rows.forEachIndexed { index, row -> launch { delay(120L + index * 45); row.animateTo(1f, Motion.calm()) } }
        if (s.isCard && !reduceMotion) launch { angle.animateTo(360f, Motion.of(0.72f, 0.86f)) }
        delay(720)
        if (!isOpen) return@LaunchedEffect
        isSettled = true
        // The object lands with a soft tap.
        haptics.softTick()
        onCovered(true)
    }

    fun close(then: () -> Unit = {}) {
        if (!isOpen) return
        rest = live[0]
        isOpen = false
        isSettled = false
        onCovered(false)
        scope.launch {
            val leaving = tween<Float>(200, easing = Motion.easeOut)
            launch { x.animateTo(0f, Motion.homeX()) }
            launch { y.animateTo(0f, Motion.homeY()) }
            launch { pull.animateTo(Offset.Zero, tween(Motion.HOME_TIME - 40, easing = Motion.easeOut)) }
            launch { shade.animateTo(0f, tween(300, easing = Motion.easeOut)) }
            launch { haze.animateTo(0f, tween(300, easing = Motion.easeOut)) }
            launch { bar.animateTo(0f, tween(250, easing = Motion.easeOut)) }
            rows.forEach { launch { it.animateTo(0f, leaving) } }
            // A card that was turned over goes home with its face up.
            launch { angle.animateTo(Math.round(angle.value / 360f) * 360f, tween(Motion.HOME_TIME - 60)) }
            delay(Motion.HOME_TIME.toLong())
            withFrameNanos { }
            onClosed()
            then()
        }
    }

    // A second press while it is on its way home would leave the app.
    BackHandler(enabled = !isOpen) { }
    // The way back everyone knows, only that the object itself comes along with the finger.
    PredictiveBackHandler(enabled = isOpen) { events ->
        var from: Float? = null
        try {
            events.collect { event ->
                if (from == null) from = event.touchY
                val side = if (event.swipeEdge == BackEventCompat.EDGE_RIGHT) -1 else 1
                onCovered(false)
                if (!reduceMotion) pull.snapTo(Offset(event.progress * 150 * side, ((event.touchY - from!!) / density.density).coerceIn(-160f, 160f) * event.progress.coerceAtMost(0.5f) * 2))
            }
            close()
        } catch (_: CancellationException) {
            scope.launch { pull.animateTo(Offset.Zero, Motion.flow()); if (isSettled) onCovered(true) }
        }
    }

    /** Just for fun: a card turns over in the air, an app icon bounces. */
    fun tap() {
        if (!isSettled || reduceMotion) return
        haptics.tick()
        scope.launch {
            if (s.isCard) angle.animateTo((Math.round(angle.targetValue / 360f) + 1) * 360f, Motion.of(0.72f, 0.86f))
            else { squash.animateTo(0.9f, tween(100, easing = Motion.easeOut)); squash.animateTo(1f, spring(0.42f, 224f)) }
        }
    }

    val scroll = rememberScrollState()
    val top = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val bottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val backdrop = rememberBackdrop()
    val isScrolled by remember { derivedStateOf { scroll.value > with(density) { (StageTop + (StageHeight - size.height) / 2 - 58.dp).toPx() } } }

    Box(Modifier.fillMaxSize().semantics { paneTitle = s.name }) {
        Box(Modifier.fillMaxSize().glassSource(backdrop)) {
            Box(Modifier.fillMaxSize().graphicsLayer { alpha = shade.value * (1 - pulled * 0.8f) }.background(palette.page))
            Ambience(s) { haze.value * 0.5f * (1 - pulled) }
            Column(Modifier.fillMaxSize().verticalScroll(scroll).padding(top = top), horizontalAlignment = Alignment.CenterHorizontally) {
                Box(Modifier.padding(top = StageTop).fillMaxWidth().height(StageHeight).zIndex(1f), Alignment.Center) {
                    Box(Modifier.size(size).clearAndSetSemantics { }.onGloballyPositioned { spot ->
                        val frame = deck.locate(spot) ?: return@onGloballyPositioned
                        live[0] = frame
                        if (rest == null) rest = frame
                    }) {
                        val spot = rest
                        if (spot != null) {
                            val source = remember(isOpen) { if (reduceMotion) null else deck.frames[request.sourceKey]?.translate(0f, -request.lift) }
                            val start = source ?: Rect(spot.center, spot.width * 0.35f)
                            val startWidth = if (source != null) start.width else spot.width * 0.7f
                            FloatingObject(
                                size, isSettled && pulled == 0f, { y.value }, if (s.isCard) Shade(0.18f, 9.dp, 3.dp) else Shade(0.13f, size.width * 0.11f, size.width * 0.07f),
                                size.width * if (s.isCard) CardArt.CORNER else 0.226f, if (s.isCard) 1f else 0.35f, ::tap,
                                Modifier.graphicsLayer {
                                    val scale = lerp(startWidth / spot.width, 1f, y.value) * squash.value * (1 - 0.16f * pulled)
                                    scaleX = scale; scaleY = scale
                                    translationX = (start.center.x - spot.center.x) * (1 - x.value) + pull.value.x * 0.7f * this.density
                                    translationY = (start.center.y - spot.center.y) * (1 - y.value) + pull.value.y * 0.7f * this.density
                                    rotationZ = request.turn * (1 - y.value)
                                    // Without a place to come from or go home to, it simply appears and fades.
                                    alpha = if (source == null) y.value.coerceIn(0f, 1f) else 1f
                                },
                                { angle.value }, if (s.isCard) ({ CardBack(colorFromHex(s.colorHex), size.width) }) else null,
                            ) { if (s.isCard) CardArt(s.icon, size.width, gray = s.isPaused) else IconTile(s.icon, s.colorHex, size.width, gray = s.isPaused, hasShadow = false) }
                        }
                    }
                }
                Column(
                    Modifier.widthIn(max = Home.maxWidth).fillMaxWidth().padding(start = Home.margin, end = Home.margin, bottom = bottom + 24.dp).graphicsLayer {
                        // Only the object stays in hand; everything around it lets go.
                        alpha = (1 - pulled * 1.4f).coerceIn(0f, 1f)
                        translationX = pull.value.x * 0.2f * this.density
                        blur(pulled * 9 * this.density)
                    },
                ) {
                    Title(s, today, Modifier.rises(rows[0]))
                    Facts(s, today, Modifier.padding(top = 20.dp).rises(rows[1]))
                    if (!s.isPaused) Upcoming(s, today, Modifier.padding(top = 14.dp).rises(rows[2]))
                    if (s.notes.isNotEmpty()) Notes(s.notes, Modifier.padding(top = 14.dp).rises(rows[3]))
                    Row(Modifier.padding(top = 16.dp).rises(rows[4]), Arrangement.spacedBy(12.dp)) {
                        Action(if (s.isPaused) t("恢复", "Resume") else t("暂停", "Pause"), palette.label, Modifier.weight(1f)) { SubscriptionStore.togglePaused(s.id) }
                        Action(t("删除", "Delete"), palette.red, Modifier.weight(1f)) {
                            overlays.ask(t("删除“${s.name}”？", "Delete “${s.name}”?"), t("删除后无法恢复。", "This can't be undone."), t("删除", "Delete")) {
                                deck.frames.remove(request.sourceKey)
                                close { SubscriptionStore.delete(s.id) }
                            }
                        }
                    }
                }
            }
        }
        TopEdge(top + 66.dp, Modifier.glass(backdrop, GlassStyle.edge(palette.page), 0.dp), isScrolled && isOpen)
        CompositionLocalProvider(LocalBackdrop provides backdrop) {
            Row(
                Modifier.align(Alignment.TopCenter).widthIn(max = Home.maxWidth).fillMaxWidth().padding(start = Home.margin, end = Home.margin, top = top + 6.dp)
                    .graphicsLayer { alpha = bar.value * (1 - pulled * 2).coerceIn(0f, 1f) },
                Arrangement.SpaceBetween,
            ) {
                CircleButton(Glyphs.back, t("返回", "Back"), glyph = 18.dp) { close() }
                CapsuleButton(t("编辑", "Edit")) { if (isOpen) edit() }
            }
        }
    }
}

/** Text and tiles come up one after the other, and leave together. */
@Composable
private fun Modifier.rises(progress: Animatable<Float, *>): Modifier {
    val way = with(LocalDensity.current) { 24.dp.toPx() }
    return shiftedBy { Offset(0f, (1 - progress.value) * way) }.roomyLayer {
        alpha = if (progress.value > 0.99f) 1f else progress.value.coerceIn(0f, 1f)
        blur((1 - progress.value) * 6 * density)
    }
}

private val vivid = ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(1.5f) })
private val dull = ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(0f) })

/** The page takes on a breath of the object's own color, like album art does. */
@Composable
private fun Ambience(s: Subscription, strength: () -> Float) {
    val context = LocalContext.current
    val haze = remember(s.icon, s.colorHex) { Artwork.haze(context, s.icon, s.colorHex) }
    Box(Modifier.fillMaxSize().drawBehind {
        val alpha = strength()
        if (alpha > 0.005f) drawImage(
            haze, dstOffset = IntOffset((-0.2f * size.width).toInt(), (-200).dp.roundToPx()), dstSize = IntSize((1.4f * size.width).toInt(), 580.dp.roundToPx()),
            alpha = alpha.coerceIn(0f, 1f), colorFilter = if (s.isPaused) dull else vivid,
        )
    })
}

// region Content

@Composable
private fun Title(s: Subscription, today: LocalDate, modifier: Modifier) {
    val palette = AppTheme.palette
    val price = Money.format(s.price, s.currencyCode)
    val next = s.nextPaymentDate(today)
    val status = when {
        next == null -> t("已暂停，不再计入支出。", " Paused and left out of totals.")
        s.isTrialActive(today) -> t("免费试用到 ${DateText.monthDay(next)}，${DateText.relative(next, today)}开始扣费。", " Free until ${DateText.monthDay(next)}, ${DateText.relative(next, today).lowercase()}.")
        else -> t("${DateText.monthDay(next)}扣费，${DateText.relative(next, today)}。", " Next on ${DateText.monthDay(next)}, ${DateText.relative(next, today).lowercase()}.")
    }
    Column(modifier, Arrangement.spacedBy(5.dp)) {
        Label(s.name, Type.largeName, Modifier.semantics { heading() }, lines = 3)
        Label(
            buildAnnotatedString {
                append(t("${s.cycle.title} $price。", "$price ${s.cycle.title.lowercase()}."))
                withStyle(SpanStyle(if (s.isTrialActive(today)) palette.soon else palette.secondary)) { append(status) }
            },
            Type.headline, lines = 3,
        )
    }
}

@Composable
private fun Facts(s: Subscription, today: LocalDate, modifier: Modifier) {
    val context = LocalContext.current
    val base = Settings.baseCurrency
    val count = s.cycle.occurrenceCount(today, s.start)
    val spent = Money.format(s.totalSpent(today), s.currencyCode)
    val facts = buildList {
        if (s.cycle != BillingCycle(BillingUnit.MONTH) || s.currencyCode != base) add(t("折合每月", "Per month") to Money.format(s.monthlyCost(base), base))
        add(t("折合每年", "Per year") to Money.format(s.yearlyCost(base), base))
        add(t("累计已付", "Paid so far") to if (count > 0) t("$spent，共 $count 期", "$spent in $count payments") else t("还没扣过费", "Nothing yet"))
        add(t("开始于", "Since") to DateText.numeric(s.start))
        add(t("类别", "Category") to s.categoryValue.title)
        if (s.paymentMethod.isNotEmpty()) add(t("付款方式", "Payment method") to s.paymentMethod)
        add(t("提醒", "Reminder") to if (s.reminderEnabled) Settings.reminderDayTitle(s.reminderDaysBefore) else t("已关闭", "Off"))
    }
    Column(modifier.fillMaxWidth().tile()) {
        facts.forEachIndexed { index, (title, value) -> Line(title, value, index == 0) }
        s.url?.let { url ->
            val uri = Uri.parse(url)
            Line(t("管理订阅", "Manage"), uri.host?.removePrefix("www.") ?: url, false, AppTheme.accent, Modifier.pressable(shrink = 0.98f) {
                runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, uri)) }
            })
        }
    }
}

@Composable
private fun Line(title: String, value: String, isFirst: Boolean, color: Color = AppTheme.palette.label, modifier: Modifier = Modifier) {
    if (!isFirst) Hairline()
    Row(modifier.fillMaxWidth().heightIn(min = 52.dp).padding(horizontal = 18.dp).semantics(mergeDescendants = true) { }, Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
        Label(title, Type.body, color = AppTheme.palette.secondary)
        Label(value, Type.bodyMedium.tabular, Modifier.weight(1f), color, align = androidx.compose.ui.text.style.TextAlign.End)
    }
}

@Composable
private fun Upcoming(s: Subscription, today: LocalDate, modifier: Modifier) {
    Column(modifier.fillMaxWidth().tile()) {
        Box(Modifier.height(48.dp).padding(horizontal = 18.dp), Alignment.CenterStart) { Label(t("接下来", "Coming up"), Type.headline, Modifier.semantics { heading() }) }
        for (date in s.upcomingPayments(3, today)) Line(DateText.numeric(date), DateText.relative(date, today), false)
    }
}

@Composable
private fun Notes(text: String, modifier: Modifier) {
    Column(modifier.fillMaxWidth().tile().padding(18.dp), Arrangement.spacedBy(6.dp)) {
        Label(t("备注", "Notes"), Type.headline, Modifier.semantics { heading() })
        Label(text, Type.style(17f, 400, 25f), lines = Int.MAX_VALUE)
    }
}

@Composable
private fun Action(title: String, color: Color, modifier: Modifier, onClick: () -> Unit) {
    Box(modifier.pressable(onClick = onClick).height(54.dp).background(AppTheme.palette.surface, CircleShape), Alignment.Center) { Label(title, Type.headline, color = color) }
}

// endregion
