package com.subkeeper.app.ui.home

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.subkeeper.app.data.AllContents
import com.subkeeper.app.data.AllSort
import com.subkeeper.app.data.Currencies
import com.subkeeper.app.data.Rates
import com.subkeeper.app.data.Settings
import com.subkeeper.app.data.Subscription
import com.subkeeper.app.ui.AppTheme
import com.subkeeper.app.ui.CardArt
import com.subkeeper.app.ui.Glyphs
import com.subkeeper.app.ui.Hairline
import com.subkeeper.app.ui.Label
import com.subkeeper.app.ui.LocalReduceMotion
import com.subkeeper.app.ui.Motion
import com.subkeeper.app.ui.SearchField
import com.subkeeper.app.ui.Symbol
import com.subkeeper.app.ui.Type
import com.subkeeper.app.ui.glass.CircleButton
import com.subkeeper.app.ui.glass.GlassMenuItem
import com.subkeeper.app.ui.glass.LocalOverlays
import com.subkeeper.app.ui.glass.liftable
import com.subkeeper.app.ui.glass.menu
import com.subkeeper.app.ui.glass.menuAnchor
import com.subkeeper.app.ui.glass.rememberMenuAnchor
import com.subkeeper.app.ui.glidingTile
import com.subkeeper.app.ui.rememberTilt
import com.subkeeper.app.ui.tabular
import com.subkeeper.app.ui.tile
import com.subkeeper.app.ui.tileRow
import com.subkeeper.app.util.DateText
import com.subkeeper.app.util.L10n.t
import com.subkeeper.app.util.Money
import kotlinx.coroutines.delay
import java.time.LocalDate

/** Everything you pay for: real cards in a wallet, the rest in plain lists. */
@Composable
fun SubscriptionsPage(
    list: List<Subscription>, today: LocalDate, width: Dp, open: (Subscription, String) -> Unit,
    /** The card and how far it leans in the wallet. */
    openCard: (Subscription, Float) -> Unit,
    onTogglePause: (Subscription) -> Unit, onDelete: (Subscription) -> Unit,
) {
    val overlays = LocalOverlays.current
    val focus = LocalFocusManager.current
    val deck = LocalDeck.current
    val currency = Settings.baseCurrency
    val sort = Settings.allSort
    val rates = Rates.revision
    var search by remember { mutableStateOf("") }
    var isSearching by remember { mutableStateOf(false) }
    val field = remember { FocusRequester() }
    val scope = rememberCoroutineScope()
    val places = remember { Places(scope) }
    val active = list.filter { !it.isPaused }
    val monthly = active.sumOf { it.monthlyCost(currency) }
    val contents = remember(list, sort, search, currency, today, rates) { AllContents(list, sort, search, currency, today) }
    SideEffect { places.keepOnly((contents.cards.map { it.id } + contents.groups.flatMap { g -> g.items.map { it.id } + "head ${g.title}" + "tile ${g.title}" } + "split").toSet()) }

    fun actions(s: Subscription) = listOf(
        GlassMenuItem(if (s.isPaused) t("恢复", "Resume") else t("暂停", "Pause"), if (s.isPaused) Glyphs.play else Glyphs.pause) { onTogglePause(s) },
        GlassMenuItem(t("删除", "Delete"), Glyphs.trash, destructive = true) { onDelete(s) },
    )

    PageScroll {
        Column(Modifier.padding(horizontal = Home.margin).placesOf(places)) {
            AnimatedContent(isSearching, Modifier.entrance(0), transitionSpec = { fadeIn(tween(200)) togetherWith fadeOut(tween(120)) }, label = "search") { searching ->
                if (searching) {
                    Row(Modifier.height(44.dp), Arrangement.spacedBy(10.dp), Alignment.CenterVertically) {
                        SearchField(search, t("搜索订阅", "Search"), Modifier.weight(1f).focusRequester(field)) { search = it }
                        CircleButton(Glyphs.close, t("取消搜索", "Cancel search")) { isSearching = false; search = ""; focus.clearFocus() }
                    }
                    LaunchedEffect(Unit) { field.requestFocus() }
                } else {
                    val yearly = Money.whole(monthly * 12, currency)
                    PageHeader(t("一年约 $yearly", "About $yearly a year")) {
                        CircleButton(Glyphs.search, t("搜索", "Search")) { isSearching = true }
                        val anchor = rememberMenuAnchor()
                        CircleButton(Glyphs.sort, t("排序", "Sort"), Modifier.menuAnchor(anchor)) {
                            overlays.menu(anchor, AllSort.entries.map { GlassMenuItem(it.title, checked = it == sort) { Settings.updateAllSort(it) } })
                        }
                    }
                }
            }
            Label(t("${active.size} 个订阅", if (active.size == 1) "1 subscription" else "${active.size} subscriptions"), Type.pageTitle, Modifier.entrance(1).semantics { heading() }, shrinksTo = 0.7f)
            Label(t("平均每月 ${Money.format(monthly, currency)}。", "${Money.format(monthly, currency)} a month on average."), Type.headline, Modifier.entrance(2), lines = 2)

            if (contents.cards.isNotEmpty()) key("wallet") {
                WalletView(contents.cards, currency, width - Home.margin * 2, Modifier.padding(top = 16.dp).entrance(3, roomAbove = Wallet.lift + 24.dp), places, openCard, ::actions)
            }
            if (contents.isEmpty) Column(Modifier.fillMaxWidth().padding(top = 72.dp), Arrangement.spacedBy(8.dp), Alignment.CenterHorizontally) {
                Symbol(Glyphs.search, AppTheme.palette.tertiary, 44.dp)
                Label(t("没有找到“$search”", "No results for “$search”"), Type.title3, Modifier.padding(top = 8.dp), lines = 2, align = TextAlign.Center)
                Label(t("换个词再试试。", "Try another word."), Type.body, color = AppTheme.palette.secondary)
            }
            contents.groups.forEachIndexed { index, group ->
                key(group.title) {
                    Section(group, currency, places, Modifier.padding(top = 26.dp).entrance(4 + index)) {
                        group.items.forEachIndexed { at, s ->
                            key(s.id) {
                                val gone by animateFloatAsState(if (deck.leaving == s.id) 0f else 1f, tween(180), label = "leaving")
                                Box(
                                    Modifier.graphicsLayer { alpha = gone }.glides(places, s.id)
                                        .liftable(24.dp, items = { actions(s) }) { open(s, HomeTab.SUBSCRIPTIONS.key(s.id)) }
                                        .tileRow(at == 0, at == group.items.lastIndex),
                                ) { SubscriptionRow(s, today, HomeTab.SUBSCRIPTIONS.key(s.id), at == 0, scheduleOf(s, today)) }
                            }
                        }
                    }
                }
            }
            if (search.isEmpty()) CurrencySplit(active, Modifier.padding(top = 26.dp).entrance(5 + contents.groups.size).glides(places, "split"))
        }
    }
}

private fun scheduleOf(s: Subscription, today: LocalDate): String {
    val next = s.nextPaymentDate(today) ?: return s.cycle.title
    val day = DateText.monthDay(next)
    return if (s.isTrialActive(today)) t("试用到 $day", "Trial until $day") else t("${s.cycle.title}，$day", "${s.cycle.title}, $day")
}

@Composable
private fun Section(group: AllContents.Group, currency: String, places: Places, modifier: Modifier, rows: @Composable () -> Unit) {
    val palette = AppTheme.palette
    Column(modifier, Arrangement.spacedBy(10.dp)) {
        // Heading, tile and rows each find their own way when the order changes.
        Row(Modifier.fillMaxWidth().glides(places, "head ${group.title}").padding(horizontal = 4.dp).semantics(mergeDescendants = true) { heading() }, Arrangement.spacedBy(8.dp)) {
            Label(group.title, Type.headline, Modifier.alignByBaseline())
            Label(group.share, Type.subhead, Modifier.alignByBaseline().weight(1f), palette.secondary)
            if (group.amount != null) {
                val amount = Money.format(group.amount, currency)
                Label(t("每月 $amount", "$amount / mo"), Type.callout.tabular, Modifier.alignByBaseline(), palette.secondary)
            }
        }
        Column(Modifier.fillMaxWidth().noted(places, "tile ${group.title}").glidingTile { places.shift("tile ${group.title}").y }) { rows() }
    }
}

/** Only worth showing to someone who really pays in more than one currency. */
@Composable
private fun CurrencySplit(active: List<Subscription>, modifier: Modifier) {
    val groups = active.groupBy { it.currencyCode }.toSortedMap()
    if (groups.size < 2) return
    Column(modifier, Arrangement.spacedBy(10.dp)) {
        Label(t("按扣费币种", "By billing currency"), Type.headline, Modifier.padding(horizontal = 4.dp).semantics { heading() })
        Column(Modifier.fillMaxWidth().tile()) {
            groups.entries.forEachIndexed { index, (code, items) ->
                if (index > 0) Hairline()
                Row(Modifier.fillMaxWidth().height(52.dp).padding(horizontal = 18.dp), Arrangement.spacedBy(8.dp), Alignment.CenterVertically) {
                    Label(Currencies.name(code), Type.body)
                    Label(t("${items.size} 个", "${items.size}"), Type.body, Modifier.weight(1f), AppTheme.palette.secondary)
                    val amount = Money.format(items.sumOf { it.price * it.cycle.monthlyFactor }, code)
                    Label(t("每月 $amount", "$amount / mo"), Type.body.tabular)
                }
            }
        }
    }
}

// region Wallet

/** Where each card stands in the wallet. */
object Wallet {
    /** Small enough that the issuers' own pictures stay sharp. */
    val cardWidth = 196.dp
    /** How far a card slides up before it leaves. Far enough to be clear of the cards in front of it. */
    val lift = 146.dp
    /** How much of each card shows above the list. The rest stands behind it. */
    val peek = 78.dp

    fun key(id: String) = "wallet|$id"

    /** -1 for the first card, 1 for the last, 0 for a single one. */
    private fun place(index: Int, count: Int) = if (count < 2) 0f else index / (count - 1f) * 2 - 1

    fun turn(index: Int, count: Int) = place(index, count) * minOf(5f, 2.5f * (count - 1))

    fun slide(index: Int, count: Int, width: Dp): Dp = minOf((width - cardWidth) / 2 - 10.dp, 46.dp * maxOf(count - 1, 0)) * place(index, count)

    /** The outer cards sit a little lower, as in a hand of cards. */
    fun drop(index: Int, count: Int): Dp = 4.dp + 5.dp * place(index, count) * place(index, count)
}

/** Real cards tucked in behind the list of their fees, fanned out a little. Tapping a line pulls its card out. */
@Composable
private fun WalletView(
    cards: List<Subscription>, currency: String, width: Dp, modifier: Modifier, places: Places,
    openCard: (Subscription, Float) -> Unit, actions: (Subscription) -> List<GlassMenuItem>,
) {
    val deck = LocalDeck.current
    // All cards are level while one is out: it takes off and lands exactly where it stands in the wallet.
    val tilt = rememberTilt(deck.lifted == null && !deck.isCovered)
    Column(modifier.width(width)) {
        Box(Modifier.fillMaxWidth().height(Wallet.peek), Alignment.TopCenter) {
            cards.forEachIndexed { index, card ->
                key(card.id) { WalletCard(card, index, cards.size, width, { tilt.x }, { tilt.y }, actions) { openCard(card, Wallet.turn(index, cards.size)) } }
            }
        }
        Fees(cards, currency, places, actions) { index -> openCard(cards[index], Wallet.turn(index, cards.size)) }
    }
}

@Composable
private fun WalletCard(card: Subscription, index: Int, count: Int, width: Dp, leanX: () -> Float, leanY: () -> Float, actions: (Subscription) -> List<GlassMenuItem>, onClick: () -> Unit) {
    val deck = LocalDeck.current
    val reduceMotion = LocalReduceMotion.current
    // The others make room when a card joins them or leaves.
    val turn by animateFloatAsState(Wallet.turn(index, count), Motion.calm(), label = "turn")
    val slide by animateDpAsState(Wallet.slide(index, count, width), Motion.calm(), label = "slide")
    val drop by animateDpAsState(Wallet.drop(index, count), Motion.calm(), label = "drop")
    val depth = (index + 1f) / count
    val risen = remember { Animatable(if (reduceMotion) 1f else 0f) }
    LaunchedEffect(Unit) { delay(140L + index * 60); risen.animateTo(1f, Motion.pop()) }
    val isLifted = deck.lifted == card.id
    val isLevel = deck.lifted != null
    val lift by animateFloatAsState(if (isLifted) 1f else 0f, if (isLifted) Motion.rise() else Motion.flow(), label = "lift")
    val gone by animateFloatAsState(if (deck.leaving == card.id) 0f else 1f, tween(180), label = "leaving")
    val key = Wallet.key(card.id)
    Box(
        Modifier.clearAndSetSemantics { }.offset { IntOffset(slide.roundToPx(), drop.roundToPx()) }
            // Moved only while drawing: whoever asks where the card is gets its place in the wallet.
            .drawWithContent {
                if (key in deck.hidden) return@drawWithContent
                val lean = if (isLevel) 0f else 1f
                translate(
                    leanX() * 0.55f * depth * lean * density,
                    (leanY() * 0.35f * depth * lean + (1 - risen.value) * 66 - lift * Wallet.lift.value) * density,
                ) { rotate(turn + leanX() * 0.10f * depth * lean) { this@drawWithContent.drawContent() } }
            }
            .tracked(deck, key)
            .graphicsLayer { alpha = gone }
            .liftable(Wallet.cardWidth * CardArt.CORNER, items = { actions(card) }, onClick = onClick),
    ) { CardArt(card.icon, Wallet.cardWidth, shade = 0.18f, softness = 9.dp, drop = 3.dp) }
}

@Composable
private fun Fees(cards: List<Subscription>, currency: String, places: Places, actions: (Subscription) -> List<GlassMenuItem>, openCard: (Int) -> Unit) {
    val deck = LocalDeck.current
    val palette = AppTheme.palette
    Column(Modifier.fillMaxWidth().glidingTile()) {
        Row(Modifier.fillMaxWidth().height(54.dp).padding(horizontal = 18.dp).semantics(mergeDescendants = true) { heading() }, Arrangement.SpaceBetween, Alignment.CenterVertically) {
            Label(t("信用卡", "Credit cards"), Type.headline)
            val yearly = Money.whole(cards.sumOf { it.yearlyCost(currency) }, currency)
            Label(t("每年 $yearly", "$yearly a year"), Type.callout.tabular, color = palette.secondary)
        }
        cards.forEachIndexed { index, card ->
            key(card.id) {
                val gone by animateFloatAsState(if (deck.leaving == card.id) 0f else 1f, tween(180), label = "leaving")
                Column(
                    Modifier.graphicsLayer { alpha = gone }.glides(places, card.id).liftable(24.dp, items = { actions(card) }) { openCard(index) }.tileRow(false, index == cards.lastIndex),
                ) {
                    Hairline()
                    Row(Modifier.fillMaxWidth().heightIn(min = 64.dp).padding(horizontal = 18.dp), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Label(card.name, Type.bodyMedium)
                            val day = card.nextPaymentDate()?.let { DateText.monthDay(it) } ?: ""
                            Label(t("${card.cycle.title}，$day", "${card.cycle.title}, $day"), Type.subhead, Modifier, palette.secondary)
                        }
                        Label(Money.format(card.price, card.currencyCode), Type.bodyMedium.tabular)
                    }
                }
            }
        }
    }
}

// endregion

/** One subscription in a list: its icon, its name and what it costs. */
@Composable
fun SubscriptionRow(s: Subscription, today: LocalDate, key: String, isFirst: Boolean, detail: String) {
    val palette = AppTheme.palette
    val color = if (s.isPaused) palette.secondary else palette.label
    Column {
        if (!isFirst) Hairline(72.dp, 16.dp)
        Row(Modifier.fillMaxWidth().heightIn(min = 68.dp).padding(horizontal = 16.dp), Arrangement.spacedBy(14.dp), Alignment.CenterVertically) {
            TrackedIcon(s, key, 42.dp, gray = s.isPaused)
            Column(Modifier.weight(1f)) {
                Label(s.name, Type.bodyMedium, color = color)
                Label(detail, Type.subhead, Modifier, if (s.isTrialActive(today)) palette.soon else palette.secondary)
            }
            Label(Money.format(s.price, s.currencyCode), Type.bodyMedium.tabular, color = color)
        }
    }
}
