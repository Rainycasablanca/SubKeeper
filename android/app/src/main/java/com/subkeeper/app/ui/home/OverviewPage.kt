package com.subkeeper.app.ui.home

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitHorizontalTouchSlopOrCancellation
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.horizontalDrag
import androidx.compose.foundation.gestures.snapping.SnapPosition
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.subkeeper.app.data.Charge
import com.subkeeper.app.data.Charges
import com.subkeeper.app.data.Currencies
import com.subkeeper.app.data.Rates
import com.subkeeper.app.data.Settings
import com.subkeeper.app.data.Subscription
import com.subkeeper.app.data.YearPlan
import com.subkeeper.app.ui.AmountDisplay
import com.subkeeper.app.ui.AppTheme
import com.subkeeper.app.ui.Glyphs
import com.subkeeper.app.ui.Label
import com.subkeeper.app.ui.Motion
import com.subkeeper.app.ui.RollingText
import com.subkeeper.app.ui.Symbol
import com.subkeeper.app.ui.Tilt
import com.subkeeper.app.ui.Type
import com.subkeeper.app.ui.eyeAt
import com.subkeeper.app.ui.glass.CapsuleButton
import com.subkeeper.app.ui.glass.CircleButton
import com.subkeeper.app.ui.glass.GlassMenuItem
import com.subkeeper.app.ui.glass.LocalOverlays
import com.subkeeper.app.ui.glass.menu
import com.subkeeper.app.ui.glass.menuAnchor
import com.subkeeper.app.ui.glass.rememberMenuAnchor
import com.subkeeper.app.ui.pressable
import com.subkeeper.app.ui.rememberHaptics
import com.subkeeper.app.ui.rememberTilt
import com.subkeeper.app.ui.tabular
import com.subkeeper.app.ui.tile
import com.subkeeper.app.util.DateText
import com.subkeeper.app.util.L10n.t
import com.subkeeper.app.util.Money
import kotlinx.coroutines.delay
import java.time.LocalDate
import java.time.YearMonth
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.pow

/** What is still due this month, what comes next, and how the year is spread out. */
@Composable
fun OverviewPage(list: List<Subscription>, today: LocalDate, width: Dp, openSettings: () -> Unit, open: (Subscription, String) -> Unit) {
    val deck = LocalDeck.current
    val overlays = LocalOverlays.current
    val currency = Settings.baseCurrency
    val rates = Rates.revision
    val month = remember(list, today, rates) { Charges.month(list, YearMonth.from(today), today) }
    val ahead = month.filter { !it.date.isBefore(today) }
    val amount = Charges.total(ahead.ifEmpty { month }, currency)
    /** Everything in the next 30 days. If nothing is, the payments after that. */
    val shelf = remember(list, today) { Charges.near(list, today).ifEmpty { Charges.later(list, today) }.take(20) }

    // The first time it counts up from zero. Later the page arrives with the figure in place.
    var shown by remember { mutableDoubleStateOf(deck.lastAmount ?: 0.0) }
    LaunchedEffect(deck.isRevealed, amount) {
        if (!deck.isRevealed) return@LaunchedEffect
        // Right after adding, the number waits until the sheet is out of the way.
        if (deck.lastAmount == null) delay(100) else if (deck.justAdded != null) delay(500)
        shown = amount
        deck.lastAmount = amount
    }

    PageScroll {
        Column(Modifier.padding(horizontal = Home.margin)) {
            PageHeader(DateText.today(today), Modifier.entrance(0)) {
                val anchor = rememberMenuAnchor()
                CapsuleButton(currency, Modifier.menuAnchor(anchor), label = t("统计币种 $currency", "Display currency $currency")) {
                    overlays.menu(anchor, Currencies.codes.map { code -> GlassMenuItem("$code  ${Currencies.name(code)}", checked = code == currency) { Settings.updateBaseCurrency(code) } })
                }
                CircleButton(Glyphs.gear, t("设置", "Settings"), glyph = 22.dp, onClick = openSettings)
            }
            Column(Modifier.padding(top = 16.dp).entrance(1)) {
                Label(if (ahead.isEmpty()) t("本月付清了", "All paid this month") else t("本月还要付", "Still to pay this month"), Type.title, shrinksTo = 0.8f)
                AmountDisplay(shown, currency, 70f)
            }
            Label(sentence(ahead, shelf.firstOrNull(), today), Type.headline.copy(lineHeight = Type.style(17f, 600, 26f).lineHeight), Modifier.padding(top = 2.dp).entrance(2), lines = 5)
        }
        Shelf(shelf, today, width, Modifier.padding(top = 14.dp).entrance(3), open)
        Year(list, today, currency, Modifier.padding(horizontal = Home.margin).entrance(4))
    }
}

/** Black for the fact, gray for what follows from it. */
@Composable
private fun sentence(ahead: List<Charge>, next: Charge?, today: LocalDate) = buildAnnotatedString {
    val quiet = SpanStyle(color = AppTheme.palette.secondary)
    val first = ahead.firstOrNull() ?: next
    if (first == null) { append(t("没有要扣的费用。", "Nothing coming up.")); return@buildAnnotatedString }
    // A name like Claude Pro stays on one line.
    fun whole(name: String) = name.replace(' ', '\u00A0')
    val whenText = DateText.relative(first.date, today)
    val name = whole(first.subscription.name)
    if (ahead.isEmpty()) {
        append(t("下一笔是 $name。", "Next is $name."))
        withStyle(quiet) { append(t("${DateText.monthDay(first.date)}，$whenText。", " ${DateText.monthDay(first.date)}, ${whenText.lowercase()}.")) }
        return@buildAnnotatedString
    }
    val names = ahead.drop(1).filter { it.subscription.id != first.subscription.id }.map { whole(it.subscription.name) }.distinct()
    append(t("接下来 ${ahead.size} 笔。", if (ahead.size == 1) "One payment to go." else "${ahead.size} payments to go."))
    withStyle(quiet) {
        append(t("${whenText}是 $name", " $name ${whenText.lowercase()}"))
        if (names.isEmpty()) append(t("。", "."))
        else {
            val listed = names.take(3).joinToString(t("、", ", ")) + if (names.size > 3) t("等", " and more") else ""
            // Two short lines read well. A long name fills the first one by itself.
            val turn = if (name.sumOf { (if (it.code > 0x2E80) 2 else 1).toInt() } <= 16) "\n" else ""
            append(t("，${turn}月底前还有 $listed。", ", then $listed."))
        }
    }
}

// region Shelf

private val Gap = 14.dp

/** The next payments, each shown like a product: name and date above, the thing itself below. */
@Composable
private fun Shelf(charges: List<Charge>, today: LocalDate, width: Dp, modifier: Modifier, open: (Subscription, String) -> Unit) {
    val deck = LocalDeck.current
    val scroll = rememberLazyListState()
    val tilt = rememberTilt(deck.isRevealed && !deck.isCovered)
    val popped = remember { Animatable(1f) }
    // One or two payments fill the row. With more, the edge of the third shows that there is something to swipe to.
    val tileWidth = when (charges.size) {
        0, 1 -> width - Home.margin * 2
        2 -> (width - Home.margin * 2 - Gap) / 2
        else -> minOf((width - Home.margin - Gap * 2 - 28.dp) / 2, 184.dp)
    }
    // The tile of the subscription that was just added, as soon as there is one.
    val arrival = deck.justAdded?.let { id -> charges.firstOrNull { it.subscription.id == id }?.id }
    LaunchedEffect(arrival) {
        // Brings it into view and gives it a small bounce. First the sheet has to be out of the way.
        val index = charges.indexOfFirst { it.id == arrival }
        if (index < 0) return@LaunchedEffect
        delay(560)
        scroll.animateScrollToItem(maxOf(index - 1, 0))
        delay(120)
        popped.animateTo(1.05f, tween(170, easing = Motion.easeOut))
        popped.animateTo(1f, Motion.pop())
    }
    LazyRow(
        modifier.fillMaxWidth(), scroll, PaddingValues(horizontal = Home.margin, vertical = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(Gap), flingBehavior = rememberSnapFlingBehavior(scroll, SnapPosition.Start),
    ) {
        itemsIndexed(charges, key = { _, charge -> charge.id }) { index, charge ->
            // A weekly payment appears several times; only the first one is the icon that travels.
            val isFirst = charges.indexOfFirst { it.subscription.id == charge.subscription.id } == index
            val key = if (isFirst) HomeTab.OVERVIEW.key(charge.subscription.id) else "shelf|${charge.id}"
            ShelfTile(
                charge, today, key, tileWidth, tilt,
                Modifier.graphicsLayer {
                    // Turns away and steps back where it leaves the screen.
                    val phase = phaseOf(scroll, index)
                    rotationY = phase * -16
                    eyeAt(204.dp * 2)
                    val scale = (1 - abs(phase) * 0.07f) * if (charge.id == arrival) popped.value else 1f
                    scaleX = scale; scaleY = scale
                },
            ) { open(charge.subscription, key) }
        }
    }
}

/** 0 for a tile in full view, 1 when it has left on the right, -1 on the left. */
private fun phaseOf(state: LazyListState, index: Int): Float {
    val info = state.layoutInfo
    val item = info.visibleItemsInfo.firstOrNull { it.index == index } ?: return 0f
    if (item.size <= 0) return 0f
    val over = item.offset + item.size - info.viewportEndOffset
    val under = info.viewportStartOffset - item.offset
    return if (over > 0) (over.toFloat() / item.size).coerceAtMost(1f) else if (under > 0) -(under.toFloat() / item.size).coerceAtMost(1f) else 0f
}

@Composable
private fun ShelfTile(charge: Charge, today: LocalDate, key: String, width: Dp, tilt: Tilt, modifier: Modifier, open: () -> Unit) {
    val palette = AppTheme.palette
    val subscription = charge.subscription
    val price = if (charge.endsTrial(today)) t("试用到期", "trial ends") else Money.format(subscription.price, subscription.currencyCode)
    val day = DateText.near(charge.date, today)
    Column(
        modifier.pressable("${subscription.name}, ${DateText.full(charge.date)}, $price", onClick = open)
            .size(width, 204.dp).tile().padding(start = 18.dp, end = 18.dp, top = 18.dp, bottom = 22.dp),
    ) {
        Column(Modifier.clearAndSetSemantics { }) {
            Label(subscription.name, Type.headline, shrinksTo = 0.8f)
            Label(t("$day，$price", "$day, $price"), Type.subhead, Modifier.padding(top = 2.dp), if (charge.endsTrial(today)) palette.soon else palette.secondary, shrinksTo = 0.8f)
        }
        Spacer(Modifier.weight(1f))
        TrackedIcon(
            subscription, key, 84.dp,
            Modifier.align(Alignment.CenterHorizontally).graphicsLayer {
                rotationY = tilt.x * 0.5f
                rotationX = -tilt.y * 0.5f
                eyeAt(84.dp * 2)
            },
        )
    }
}

// endregion
// region Year

@Composable
private fun Year(list: List<Subscription>, today: LocalDate, currency: String, modifier: Modifier) {
    val palette = AppTheme.palette
    val overlays = LocalOverlays.current
    val rates = Rates.revision
    var page by remember { mutableIntStateOf(0) }
    val plan = remember(list, page, currency, today, rates) { YearPlan(list, page, currency, today) }
    val titles = listOf(t("未来 12 个月", "Next 12 months"), t("过去 12 个月", "Past 12 months"))
    Column(modifier.fillMaxWidth().tile().padding(start = 18.dp, end = 18.dp, top = 18.dp)) {
        key(page) { YearBars(plan, currency) }
        val anchor = rememberMenuAnchor()
        Row(
            Modifier.fillMaxWidth().padding(top = 4.dp).pressable(titles[-page], shrink = 0.98f) {
                overlays.menu(anchor, titles.mapIndexed { index, title -> GlassMenuItem(title, checked = index == -page) { page = -index } })
            }.height(46.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(Modifier.menuAnchor(anchor).height(38.dp), Arrangement.spacedBy(4.dp), Alignment.CenterVertically) {
                Label(titles[-page], Type.subhead, color = palette.secondary)
                Symbol(Glyphs.upDown, palette.secondary, 13.dp)
            }
            Spacer(Modifier.weight(1f))
            Label(Money.whole(plan.total, currency), Type.subhead.tabular, color = palette.secondary)
        }
    }
}

private val BarHeight = 92.dp

/** Twelve capsules. A finger sliding across them swells the ones it passes, like the Dock on a Mac. */
@Composable
private fun YearBars(plan: YearPlan, currency: String) {
    val deck = LocalDeck.current
    val palette = AppTheme.palette
    val haptics = rememberHaptics()
    var selected by remember { mutableIntStateOf(plan.peak) }
    /** Where the finger is, in bars from the left. */
    var finger by remember { mutableStateOf<Float?>(null) }
    var hasGrown by remember { mutableStateOf(false) }
    LaunchedEffect(deck.isRevealed) { if (deck.isRevealed) { delay(260); hasGrown = true } }
    val month = plan.months[selected]
    val widest = maxOf(plan.months.maxOf { it.total }, 1.0)
    val whole = Money.whole(month.total, currency)

    fun pick(x: Float) {
        val next = x.toInt().coerceIn(0, plan.months.size - 1)
        if (next != selected) { selected = next; haptics.tick() }
    }
    Column(Modifier.clearAndSetSemantics {
        contentDescription = t("每月支出", "Spending by month")
        stateDescription = "${DateText.monthTitle(month.month)}, ${Money.format(month.total, currency)}"
    }) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Label(DateText.monthName(month.month), Type.headline)
            Spacer(Modifier.weight(1f))
            RollingText(whole, month.total, Type.headline.tabular)
        }
        Row(
            Modifier.padding(top = 16.dp).fillMaxWidth()
                .pointerInput(plan) { detectTapGestures { pick(it.x / size.width * plan.months.size) } }
                // Only a finger that sets off sideways picks months. Up and down still scrolls the page.
                .pointerInput(plan) {
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        val first = awaitHorizontalTouchSlopOrCancellation(down.id) { change, _ -> change.consume() } ?: return@awaitEachGesture
                        fun follow(x: Float) {
                            val at = x / size.width * plan.months.size
                            finger = at - 0.5f
                            pick(at)
                        }
                        follow(first.position.x)
                        horizontalDrag(first.id) { it.consume(); follow(it.position.x) }
                        finger = null
                    }
                },
        ) {
            plan.months.forEachIndexed { index, item ->
                val full = if (item.total <= 0) 8f else 16 + (BarHeight.value - 16) * (item.total / widest).pow(0.72).toFloat()
                val grown = remember { Animatable(0f) }
                LaunchedEffect(hasGrown, full) {
                    if (!hasGrown) return@LaunchedEffect
                    if (grown.value == 0f) delay(index * 35L)
                    grown.animateTo(full, Motion.of(0.46f, 0.62f))
                }
                val swell by animateFloatAsState(finger?.let { 1 + 0.42f * exp(-(index - it).pow(2) / 1.3f) } ?: 1f, Motion.press(), label = "swell")
                val chosen by animateFloatAsState(if (index == selected) 1f else 0f, tween(200), label = "chosen")
                Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(
                        Modifier.size(16.dp, BarHeight)
                            .graphicsLayer { scaleX = swell; scaleY = swell; transformOrigin = TransformOrigin(0.5f, 1f) }
                            .drawBehind {
                                // Stands on the ground and grows upwards.
                                val h = grown.value.coerceAtLeast(0f) * density
                                if (h > 0) drawRoundRect(lerp(palette.fill, palette.accent, chosen), Offset(0f, size.height - h), Size(size.width, h), CornerRadius(minOf(size.width, h) / 2))
                            },
                    )
                    Label("${item.month.monthValue}", Type.captionMedium.tabular, Modifier.padding(top = 8.dp), lerp(palette.secondary, palette.label, chosen))
                }
            }
        }
    }
}

// endregion
