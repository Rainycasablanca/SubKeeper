package com.subkeeper.app.ui.home

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerDefaults
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.subkeeper.app.data.Charge
import com.subkeeper.app.data.Charges
import com.subkeeper.app.data.MonthGrid
import com.subkeeper.app.data.Rates
import com.subkeeper.app.data.Settings
import com.subkeeper.app.data.Subscription
import com.subkeeper.app.ui.AppTheme
import com.subkeeper.app.ui.Glyphs
import com.subkeeper.app.ui.Label
import com.subkeeper.app.ui.Motion
import com.subkeeper.app.ui.Squircle
import com.subkeeper.app.ui.Tile
import com.subkeeper.app.ui.Type
import com.subkeeper.app.ui.glass.CapsuleButton
import com.subkeeper.app.ui.glass.CircleButton
import com.subkeeper.app.ui.glidingTile
import com.subkeeper.app.ui.pressable
import com.subkeeper.app.ui.rememberHaptics
import com.subkeeper.app.ui.squirclePath
import com.subkeeper.app.ui.tabular
import com.subkeeper.app.ui.tile
import com.subkeeper.app.util.DateText
import com.subkeeper.app.util.L10n
import com.subkeeper.app.util.L10n.t
import com.subkeeper.app.util.Money
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.YearMonth
import java.time.temporal.ChronoUnit

/** A hundred years either way. */
private const val MIDDLE = 1200
private val RowHeight = 60.dp

/** The first day worth looking at: the next payment in that month, otherwise its first day. */
private fun firstDay(month: YearMonth, charges: List<Charge>, today: LocalDate): LocalDate =
    charges.firstOrNull { !it.date.isBefore(today) }?.date ?: if (month == YearMonth.from(today)) today else charges.firstOrNull()?.date ?: month.atDay(1)

/** The month as a wall calendar: every logo sits on the day it is billed. */
@Composable
fun CalendarPage(list: List<Subscription>, today: LocalDate, width: Dp, open: (Subscription, String) -> Unit) {
    val palette = AppTheme.palette
    val currency = Settings.baseCurrency
    val haptics = rememberHaptics()
    val scope = rememberCoroutineScope()
    @Suppress("UNUSED_VARIABLE") val rates = Rates.revision
    val start = remember { YearMonth.from(today) }
    val pager = rememberPagerState(MIDDLE) { MIDDLE * 2 }
    val month = start.plusMonths((pager.currentPage - MIDDLE).toLong())
    val charges = remember(list, month, today) { Charges.month(list, month, today) }
    /** Null until a day is tapped. Another month forgets it again. */
    var picked by remember(month) { mutableStateOf<LocalDate?>(null) }
    val selected = picked ?: firstDay(month, charges, today)

    fun show(page: Int) { scope.launch { pager.animateScrollToPage(page, animationSpec = Motion.flow()) } }

    PageScroll {
        Column(Modifier.padding(horizontal = Home.margin)) {
            PageHeader(t("${month.year} 年", "${month.year}"), Modifier.entrance(0)) {
                AnimatedVisibility(month != YearMonth.from(today), enter = fadeIn() + scaleIn(initialScale = 0.8f), exit = fadeOut() + scaleOut(targetScale = 0.8f)) {
                    CapsuleButton(t("今天", "Today")) { show(MIDDLE + ChronoUnit.MONTHS.between(start, YearMonth.from(today)).toInt()) }
                }
                CircleButton(Glyphs.back, t("上个月", "Previous month"), glyph = 18.dp) { show(pager.targetPage - 1) }
                CircleButton(Glyphs.forward, t("下个月", "Next month"), glyph = 18.dp) { show(pager.targetPage + 1) }
            }
            AnimatedContent(
                month, Modifier.entrance(1),
                transitionSpec = {
                    val sign = if (targetState > initialState) 1 else -1
                    (slideInVertically(Motion.flow()) { it * sign / 2 } + fadeIn(tween(220)) togetherWith slideOutVertically(Motion.flow()) { -it * sign / 2 } + fadeOut(tween(160))).using(SizeTransform(clip = false))
                }, label = "month",
            ) { Label(DateText.monthName(it), Type.pageTitle, shrinksTo = 0.7f) }
            val paid = Charges.total(charges.filter { it.date.isBefore(today) }, currency)
            Label(
                buildAnnotatedString {
                    val total = Money.format(Charges.total(charges, currency), currency)
                    append(t("${charges.size} 笔，共 $total。", if (charges.size == 1) "1 payment, $total." else "${charges.size} payments, $total."))
                    if (paid > 0) withStyle(SpanStyle(palette.secondary)) { append(t("已付 ${Money.format(paid, currency)}。", " ${Money.format(paid, currency)} paid.")) }
                },
                Type.headline, Modifier.entrance(2), lines = 2,
            )

            val firstWeekday = MonthGrid.firstDay
            val rows = remember(month, firstWeekday) { MonthGrid(month, firstWeekday).weeks.size }
            val height by animateDpAsState(RowHeight * rows, Motion.flow(), label = "rows")
            Column(Modifier.padding(top = 18.dp).entrance(3).fillMaxWidth().tile().clip(Squircle(Tile.radius)).padding(vertical = 14.dp)) {
                Row(Modifier.padding(horizontal = 10.dp, vertical = 0.dp).padding(bottom = 4.dp).clearAndSetSemantics { }) {
                    val names = if (L10n.isEnglish) listOf("Mo", "Tu", "We", "Th", "Fr", "Sa", "Su") else listOf("一", "二", "三", "四", "五", "六", "日")
                    for (i in 0..6) Label(names[(i + firstWeekday.value - 1) % 7], Type.footnoteBold, Modifier.weight(1f), palette.secondary, align = TextAlign.Center)
                }
                HorizontalPager(
                    pager, Modifier.fillMaxWidth().height(height), beyondViewportPageCount = 1, verticalAlignment = Alignment.Top,
                    flingBehavior = PagerDefaults.flingBehavior(pager, snapAnimationSpec = Motion.flow(), snapPositionalThreshold = 0.33f), key = { it },
                ) { page ->
                    val own = start.plusMonths((page - MIDDLE).toLong())
                    val isShown = page == pager.currentPage
                    val due = remember(list, own, today) { Charges.month(list, own, today) }
                    Month(own, due, today, isShown, if (isShown) selected else firstDay(own, due, today), (width - Home.margin * 2 - 20.dp) / 7) { day ->
                        if (isShown && day != selected) { picked = day; haptics.tick() }
                    }
                }
            }
            DayPanel(charges.filter { it.date == selected }, selected, today, currency, Modifier.padding(top = 24.dp).entrance(4), open)
        }
    }
}

@Composable
private fun Month(month: YearMonth, charges: List<Charge>, today: LocalDate, isShown: Boolean, chosen: LocalDate, cell: Dp, pick: (LocalDate) -> Unit) {
    val palette = AppTheme.palette
    val firstWeekday = MonthGrid.firstDay
    val weeks = remember(month, firstWeekday) { MonthGrid(month, firstWeekday).weeks }
    val byDay = remember(charges) { charges.groupBy { it.date } }
    val place = weeks.indexOfFirst { chosen in it }.coerceAtLeast(0).let { row -> Offset(weeks[row].indexOf(chosen).coerceAtLeast(0).toFloat(), row.toFloat()) }
    val choose by rememberUpdatedState(pick)
    val mark = remember(month) { Animatable(place, Offset.VectorConverter) }
    LaunchedEffect(place) { mark.animateTo(place, Motion.selection()) }
    Column(
        Modifier.padding(horizontal = 10.dp).drawBehind {
            // One mark for the whole month: it slides from day to day.
            val size = Size(minOf(46.dp.toPx(), cell.toPx() - 2.dp.toPx()), RowHeight.toPx() - 2.dp.toPx())
            translate(mark.value.x * cell.toPx() + (cell.toPx() - size.width) / 2, mark.value.y * RowHeight.toPx() + 1.dp.toPx()) {
                drawPath(squirclePath(size, 16.dp.toPx()), palette.label.copy(alpha = 0.075f))
            }
        }.then(if (isShown) Modifier else Modifier.clearAndSetSemantics { }).pointerInput(weeks) {
            detectTapGestures { at -> weeks.getOrNull((at.y / RowHeight.toPx()).toInt())?.getOrNull((at.x / cell.toPx()).toInt())?.let { choose(it) } }
        },
    ) {
        for (week in weeks) Row {
            for (day in week) if (day == null) Box(Modifier.size(cell, RowHeight)) else Day(day, byDay[day].orEmpty(), today, isShown, day == chosen, cell) { choose(day) }
        }
    }
}

@Composable
private fun Day(day: LocalDate, charges: List<Charge>, today: LocalDate, isShown: Boolean, isChosen: Boolean, width: Dp, pick: () -> Unit) {
    val palette = AppTheme.palette
    val isPast = day.isBefore(today)
    Column(
        // The month takes the taps; this is for whoever has the screen read out.
        Modifier.size(width, RowHeight).semantics(mergeDescendants = true) {
            role = Role.Button
            contentDescription = DateText.full(day)
            selected = isChosen
            stateDescription = charges.joinToString { it.subscription.name }
            onClick { pick(); true }
        }.padding(top = 7.dp),
        Arrangement.spacedBy(4.dp), Alignment.CenterHorizontally,
    ) {
        Box(Modifier.widthIn(min = 29.dp).height(22.dp).then(if (day == today) Modifier.background(palette.accent, CircleShape) else Modifier).padding(horizontal = 5.dp).clearAndSetSemantics { }, Alignment.Center) {
            Label("${day.dayOfMonth}", Type.bodyMedium.tabular, color = if (day == today) palette.onAccent else if (isPast) palette.tertiary else palette.label)
        }
        val first = charges.firstOrNull() ?: return@Column
        // Only the next payment of a subscription is the icon that travels between pages.
        val isNext = isShown && !isPast && first.subscription.nextPaymentDate(today) == day
        Box {
            TrackedIcon(first.subscription, if (isNext) HomeTab.CALENDAR.key(first.subscription.id) else "cell|${first.id}", 26.dp, Modifier.graphicsLayer { if (isPast) alpha = 0.4f }, gray = isPast)
            if (charges.size > 1) Box(Modifier.align(Alignment.TopEnd).offset(7.dp, (-5).dp).size(15.dp).background(palette.secondary, CircleShape), Alignment.Center) {
                Label("${charges.size}", Type.style(10f, 700, 12f, 0f), color = palette.surface)
            }
        }
    }
}

@Composable
private fun DayPanel(charges: List<Charge>, day: LocalDate, today: LocalDate, currency: String, modifier: Modifier, open: (Subscription, String) -> Unit) {
    val palette = AppTheme.palette
    Column(modifier, Arrangement.spacedBy(10.dp)) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp), Arrangement.SpaceBetween) {
            val relative = DateText.relative(day, today)
            Label(t("${DateText.monthDay(day)}，$relative", "${DateText.monthDay(day)}, ${relative.lowercase()}"), Type.headline)
            if (charges.isNotEmpty()) Label(Money.format(Charges.total(charges, currency), currency), Type.headline.tabular, color = palette.secondary)
        }
        Box(Modifier.fillMaxWidth().glidingTile()) {
            AnimatedContent(
                day to charges,
                transitionSpec = {
                    (fadeIn(Motion.of(0.36f, 1f)) + slideInVertically(Motion.selection()) { 28 } togetherWith fadeOut(tween(120))).using(SizeTransform(clip = false) { _, _ -> Motion.of(0.1f, 1f) })
                }, contentKey = { it.first }, label = "day",
            ) { (_, due) ->
                Column {
                    if (due.isEmpty()) Box(Modifier.fillMaxWidth().height(68.dp).padding(horizontal = 16.dp), Alignment.CenterStart) {
                        Label(t("这天没有扣费", "Nothing due on this day"), Type.body, color = palette.secondary)
                    }
                    due.forEachIndexed { index, charge ->
                        val key = "day|${charge.id}"
                        val s = charge.subscription
                        Box(Modifier.pressable { open(s, key) }) {
                            SubscriptionRow(s, today, key, index == 0, t("${s.categoryValue.title}，${s.cycle.title}", "${s.categoryValue.title}, ${s.cycle.title.lowercase()}"))
                        }
                    }
                }
            }
        }
    }
}
