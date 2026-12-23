package com.subkeeper.app.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PieChart
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.subkeeper.app.ui.glass.LiquidSegmented
import com.subkeeper.app.data.Category
import com.subkeeper.app.data.Currencies
import com.subkeeper.app.data.Rates
import com.subkeeper.app.data.Settings
import com.subkeeper.app.data.Subscription
import com.subkeeper.app.data.SubscriptionStore
import com.subkeeper.app.util.DateText
import com.subkeeper.app.util.L10n.t
import com.subkeeper.app.util.Money
import com.subkeeper.app.util.colorFromHex
import java.time.LocalDate
import kotlin.math.atan2
import kotlin.math.roundToInt

private enum class Period { MONTH, YEAR;
    val title get() = if (this == MONTH) t("每月", "Monthly") else t("每年", "Yearly")
}

@Composable
fun StatsScreen() {
    @Suppress("UNUSED_VARIABLE") val revision = Rates.revision
    val base = Settings.baseCurrency
    var period by rememberSaveable { mutableStateOf(Period.MONTH) }
    var highlighted by rememberSaveable { mutableStateOf<String?>(null) }
    val all = SubscriptionStore.items
    val active = all.filter { !it.isPaused }
    fun cost(s: Subscription) = if (period == Period.MONTH) s.monthlyCost(base) else s.yearlyCost(base)
    val total = active.sumOf(::cost)
    val byCategory = active.groupBy { it.categoryValue }.map { (c, l) -> c to l.sumOf(::cost) }.sortedByDescending { it.second }
    val multiplier = if (period == Period.MONTH) 1.0 else 12.0
    val byCurrency = active.groupBy { it.currencyCode }
        .map { (code, l) -> Triple(code, l.sumOf { it.price * it.cycle.monthlyFactor } * multiplier, l.size) }
        .sortedByDescending { it.second }
    val thisMonth = LocalDate.now().withDayOfMonth(1)
    val history = (-5..0).map { offset ->
        val m = thisMonth.plusMonths(offset.toLong())
        m to all.sumOf { s -> s.cycle.occurrences(m, m.plusMonths(1), s.start).size * s.convertedPrice(base) }
    }

    val scroll = rememberScrollState()
    GlassPage(t("统计", "Stats"), collapsed = { scroll.value > 90 }) { insets ->
        Column(Modifier.fillMaxSize().verticalScroll(scroll).padding(insets).padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(20.dp)) {
            LargeTitle(t("统计", "Stats"))
            if (active.isEmpty()) {
                EmptyMessage(Icons.Filled.PieChart, t("暂无统计数据", "No stats yet"), t("添加订阅后，这里会显示支出分布和趋势", "Add a subscription to see spending and trends"))
                return@Column
            }
            LiquidSegmented(Period.entries, period, { it.title }) { period = it }
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                SummaryTile(t("${period.title}总支出", "${period.title} total"), Money.format(total, base), Indigo, Modifier.weight(1f))
                SummaryTile(t("平均每个订阅", "Average per subscription"), Money.format(total / maxOf(active.size, 1), base), Pink, Modifier.weight(1f))
            }
            CategorySection(byCategory, total, base, period, highlighted) { highlighted = it }
            HistorySection(history, base)
            if (byCurrency.size > 1) CurrencySection(byCurrency)
            Ranking(active.sortedByDescending(::cost), ::cost, base)
        }
    }
}

@Composable
private fun SummaryTile(title: String, value: String, tint: Color, modifier: Modifier) {
    Column(modifier.clip(RoundedCornerShape(22.dp)).background(AppTheme.palette.card).padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(7.dp).clip(CircleShape).background(tint))
            Spacer(Modifier.width(5.dp))
            Text(title, fontSize = 12.sp, fontWeight = FontWeight.Medium, color = AppTheme.palette.secondary, maxLines = 1)
        }
        Text(value, fontSize = 22.sp, fontWeight = FontWeight.Bold, color = AppTheme.palette.label, maxLines = 1)
    }
}

@Composable
private fun CategorySection(items: List<Pair<Category, Double>>, total: Double, base: String, period: Period, highlighted: String?, onHighlight: (String?) -> Unit) {
    val current = items.firstOrNull { it.first.raw == highlighted }
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        SectionHeader(t("按类别", "By category"))
        CardBox {
            Box(Modifier.fillMaxWidth().height(220.dp), contentAlignment = Alignment.Center) {
                Canvas(
                    Modifier.size(220.dp).pointerInput(items) {
                        detectTapGestures { pos ->
                            val c = Offset(size.width / 2f, size.height / 2f)
                            val angle = ((Math.toDegrees(atan2((pos.y - c.y).toDouble(), (pos.x - c.x).toDouble())) + 90 + 360) % 360)
                            var cumulative = 0.0
                            val hit = items.firstOrNull { cumulative += it.second / maxOf(total, 0.01) * 360; angle <= cumulative }
                            onHighlight(if (hit?.first?.raw == highlighted) null else hit?.first?.raw)
                        }
                    },
                ) {
                    val stroke = size.minDimension * 0.17f
                    val inset = stroke / 2
                    var start = -90f
                    items.forEach { (c, amount) ->
                        val sweep = (amount / maxOf(total, 0.01) * 360).toFloat()
                        val alpha = if (current == null || current.first == c) 1f else 0.3f
                        drawArc(
                            colorFromHex(c.colorHex).copy(alpha = alpha), start + 0.75f, maxOf(sweep - 1.5f, 0.5f), useCenter = false,
                            topLeft = Offset(inset, inset), size = Size(size.width - stroke, size.height - stroke), style = Stroke(stroke),
                        )
                        start += sweep
                    }
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    if (current != null) {
                        Text(current.first.title, fontSize = 12.sp, fontWeight = FontWeight.Medium, color = colorFromHex(current.first.colorHex))
                        Text(Money.format(current.second, base), fontSize = 20.sp, fontWeight = FontWeight.Bold, color = AppTheme.palette.label)
                        Text(Money.percent(current.second / maxOf(total, 0.01)), fontSize = 12.sp, color = AppTheme.palette.secondary)
                    } else {
                        Text(t("${period.title}合计", "${period.title} total"), fontSize = 12.sp, color = AppTheme.palette.secondary)
                        Text(Money.format(total, base), fontSize = 20.sp, fontWeight = FontWeight.Bold, color = AppTheme.palette.label)
                    }
                }
            }
            Gap(20.dp)
            items.forEach { (c, amount) ->
                Row(
                    Modifier.fillMaxWidth().alpha(if (current == null || current.first == c) 1f else 0.45f)
                        .clickable { onHighlight(if (highlighted == c.raw) null else c.raw) }.padding(vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(Modifier.size(10.dp).clip(RoundedCornerShape(3.dp)).background(colorFromHex(c.colorHex)))
                    Spacer(Modifier.width(10.dp))
                    Text(c.title, fontSize = 15.sp, color = AppTheme.palette.label, modifier = Modifier.weight(1f))
                    Text(Money.format(amount, base), fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = AppTheme.palette.label)
                    Text(Money.percent(amount / maxOf(total, 0.01)), fontSize = 12.sp, color = AppTheme.palette.secondary, textAlign = TextAlign.End, modifier = Modifier.width(42.dp))
                }
            }
        }
    }
}

@Composable
private fun HistorySection(history: List<Pair<LocalDate, Double>>, base: String) {
    val maxValue = maxOf(history.maxOf { it.second }, 0.01)
    val accent = AppTheme.accent
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        SectionHeader(t("近 6 个月实际扣费", "Last 6 months"), t("按${Currencies.name(base)}折算", "In $base"))
        CardBox {
            Row(Modifier.fillMaxWidth().height(180.dp), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.Bottom) {
                history.forEachIndexed { i, (month, amount) ->
                    Column(Modifier.weight(1f).fillMaxHeight(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Bottom) {
                        if (amount > 0) Text(amount.roundToInt().toString(), fontSize = 10.sp, color = AppTheme.palette.secondary, maxLines = 1)
                        Gap(4.dp)
                        BoxWithConstraints(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.BottomCenter) {
                            val h = maxHeight * (amount / maxValue).toFloat()
                            Box(
                                Modifier.fillMaxWidth().height(maxOf(h, 2.dp)).clip(RoundedCornerShape(6.dp))
                                    .then(if (i == history.size - 1) Modifier.background(AppTheme.heroBrush()) else Modifier.background(accent.copy(0.35f))),
                            )
                        }
                        Gap(6.dp)
                        Text(DateText.shortMonth(month), fontSize = 11.sp, color = AppTheme.palette.secondary, maxLines = 1)
                    }
                }
            }
        }
    }
}

@Composable
private fun CurrencySection(items: List<Triple<String, Double, Int>>) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        SectionHeader(t("按币种", "By currency"))
        CardBox(padding = PaddingValues(14.dp)) {
            items.forEachIndexed { i, (code, amount, count) ->
                Row(Modifier.padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.width(44.dp).height(28.dp).clip(RoundedCornerShape(8.dp)).background(AppTheme.accent.copy(0.12f)), contentAlignment = Alignment.Center) {
                        Text(code, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = AppTheme.palette.label)
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(Currencies.name(code), fontSize = 15.sp, color = AppTheme.palette.label)
                        Text(t("$count 个订阅", "$count subscriptions"), fontSize = 12.sp, color = AppTheme.palette.secondary)
                    }
                    Text(Money.format(amount, code), fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = AppTheme.palette.label)
                }
                if (i < items.size - 1) Divider(56.dp)
            }
            Text(
                t("跨币种合计按欧洲央行参考汇率估算，实际扣款以账单为准。", "Cross-currency totals use ECB reference rates. Your statement is authoritative."),
                fontSize = 11.sp, color = AppTheme.palette.tertiary, modifier = Modifier.padding(top = 8.dp),
            )
        }
    }
}

@Composable
private fun Ranking(ranked: List<Subscription>, cost: (Subscription) -> Double, base: String) {
    val nav = LocalNav.current
    val maxCost = ranked.firstOrNull()?.let(cost) ?: 1.0
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        SectionHeader(t("订阅排行", "Ranking"))
        CardBox {
            ranked.forEachIndexed { i, s ->
                Row(Modifier.fillMaxWidth().clickable { nav.navigate(Routes.detail(s.id)) }.padding(vertical = 7.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        Modifier.size(22.dp).clip(CircleShape).background(if (i < 3) AppTheme.accent else AppTheme.palette.fill),
                        contentAlignment = Alignment.Center,
                    ) { Text("${i + 1}", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = if (i < 3) Color.White else AppTheme.palette.secondary) }
                    Spacer(Modifier.width(12.dp))
                    IconTile(s.icon, s.colorHex, 34.dp)
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                        Row {
                            SingleLine(s.name, Modifier.weight(1f), size = 15, weight = FontWeight.SemiBold)
                            Text(Money.format(cost(s), base), fontSize = 15.sp, fontWeight = FontWeight.Bold, color = AppTheme.palette.label)
                        }
                        BoxWithConstraints(Modifier.fillMaxWidth().height(5.dp).clip(CircleShape).background(AppTheme.palette.fill)) {
                            Box(Modifier.width(maxOf(4.dp, maxWidth * (cost(s) / maxOf(maxCost, 0.01)).toFloat())).height(5.dp).clip(CircleShape).background(colorFromHex(s.colorHex)))
                        }
                    }
                }
            }
        }
    }
}
