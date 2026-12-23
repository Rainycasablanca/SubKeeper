package com.subkeeper.app.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.CreditCard
import androidx.compose.material.icons.filled.HourglassBottom
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.UnfoldMore
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.subkeeper.app.ui.glass.GlassIconButton
import com.subkeeper.app.ui.glass.GlassMenuItem
import com.subkeeper.app.ui.glass.LocalGlassMenu
import com.subkeeper.app.ui.glass.menuAnchor
import com.subkeeper.app.ui.glass.rememberMenuAnchor
import com.subkeeper.app.data.Category
import com.subkeeper.app.data.Currencies
import com.subkeeper.app.data.Rates
import com.subkeeper.app.data.SampleData
import com.subkeeper.app.data.Settings
import com.subkeeper.app.data.Subscription
import com.subkeeper.app.data.SubscriptionStore
import com.subkeeper.app.util.DateText
import com.subkeeper.app.util.L10n.t
import com.subkeeper.app.util.Money
import com.subkeeper.app.util.colorFromHex
import java.time.LocalDate

@Composable
fun DashboardScreen(selectTab: (Tab) -> Unit) {
    val nav = LocalNav.current
    @Suppress("UNUSED_VARIABLE") val revision = Rates.revision
    val base = Settings.baseCurrency
    val all = SubscriptionStore.items
    val active = all.filter { !it.isPaused }
    val today = LocalDate.now()
    val monthlyTotal = active.sumOf { it.monthlyCost(base) }
    val monthEnd = today.withDayOfMonth(1).plusMonths(1)
    val remaining = active.sumOf { it.payments(today, monthEnd).size * it.convertedPrice(base) }
    val upcoming = active.mapNotNull { s -> s.nextPaymentDate(today)?.let { s to it } }
        .filter { !it.second.isAfter(today.plusDays(30)) }.sortedBy { it.second }
    val trials = active.filter { it.isTrialActive(today) && DateText.daysBetween(today, it.start) <= 7 }.sortedBy { it.start }
    val byCategory = active.groupBy { it.categoryValue }.map { (c, l) -> c to l.sumOf { it.monthlyCost(base) } }.sortedByDescending { it.second }

    val scroll = rememberLazyListState()
    GlassPage(
        t("总览", "Overview"),
        collapsed = { scroll.firstVisibleItemIndex > 0 || scroll.firstVisibleItemScrollOffset > 90 },
        actions = { GlassIconButton(Icons.Filled.Add, t("添加订阅", "Add subscription")) { nav.navigate(Routes.ADD) } },
    ) { insets ->
        // Horizontal margins are applied per item so the Upcoming row can scroll to the screen edges.
        val margin = Modifier.padding(horizontal = 16.dp)
        LazyColumn(Modifier.fillMaxSize(), scroll, contentPadding = insets, verticalArrangement = Arrangement.spacedBy(24.dp)) {
            if (all.isEmpty()) {
                item { Column(margin) { LargeTitle(t("总览", "Overview")); EmptyDashboard { nav.navigate(Routes.ADD) } } }
            } else {
                item { Column(margin, verticalArrangement = Arrangement.spacedBy(10.dp)) { LargeTitle(t("总览", "Overview")); Hero(monthlyTotal, remaining, active.size, base) } }
                trials.forEach { s -> item(key = "trial-${s.id}") { Box(margin) { TrialBanner(s) { nav.navigate(Routes.detail(s.id)) } } } }
                if (upcoming.isNotEmpty()) item { UpcomingSection(upcoming, onCalendar = { selectTab(Tab.CALENDAR) }) }
                if (byCategory.isNotEmpty()) item { Box(margin) { Breakdown(byCategory, monthlyTotal, base) { selectTab(Tab.STATS) } } }
                item { Box(margin) { TopSpending(active, base) { selectTab(Tab.SUBSCRIPTIONS) } } }
            }
        }
    }
}

@Composable
private fun Hero(monthlyTotal: Double, remaining: Double, activeCount: Int, base: String) {
    val menu = LocalGlassMenu.current
    val anchor = rememberMenuAnchor()
    val accent = AppTheme.accent
    Box(
        Modifier.fillMaxWidth()
            .shadow(18.dp, RoundedCornerShape(28.dp), ambientColor = accent, spotColor = accent)
            .clip(RoundedCornerShape(28.dp)).background(AppTheme.heroBrush()),
    ) {
        Canvas(Modifier.matchParentSize()) {
            drawCircle(Color.White.copy(alpha = 0.12f), radius = 110.dp.toPx(), center = Offset(size.width / 2 + 140.dp.toPx(), size.height / 2 - 90.dp.toPx()))
            drawCircle(Color.White.copy(alpha = 0.08f), radius = 80.dp.toPx(), center = Offset(size.width / 2 - 150.dp.toPx(), size.height / 2 + 110.dp.toPx()))
        }
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(18.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.CreditCard, null, tint = Color.White.copy(0.85f), modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text(t("每月订阅支出", "Monthly spending"), color = Color.White.copy(0.85f), fontSize = 15.sp, fontWeight = FontWeight.Medium)
                Spacer(Modifier.weight(1f))
                Row(
                    Modifier.menuAnchor(anchor).clip(CircleShape).background(Color.White.copy(0.18f)).clickable {
                        menu.open(anchor.bounds, Currencies.codes.map { code ->
                            GlassMenuItem("$code · ${Currencies.name(code)}", checked = code == base) { Settings.updateBaseCurrency(code) }
                        })
                    }.padding(horizontal = 8.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(base, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    Icon(Icons.Filled.UnfoldMore, null, tint = Color.White, modifier = Modifier.size(12.dp))
                }
            }
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(Money.format(monthlyTotal, base), color = Color.White, fontSize = 44.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                Text(
                    t("平均每天 ${Money.format(monthlyTotal * 12 / 365, base)}", "About ${Money.format(monthlyTotal * 12 / 365, base)} a day"),
                    color = Color.White.copy(0.75f), fontSize = 13.sp,
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                HeroStat(t("年度预计", "Yearly"), Money.format(monthlyTotal * 12, base), Modifier.weight(1f))
                HeroStat(t("本月待付", "This month"), Money.format(remaining, base), Modifier.weight(1f))
                HeroStat(t("活跃订阅", "Active"), t("$activeCount 个", "$activeCount"), Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun HeroStat(title: String, value: String, modifier: Modifier) {
    Column(
        modifier.clip(RoundedCornerShape(14.dp)).background(Color.White.copy(0.14f)).padding(horizontal = 12.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text(title, color = Color.White.copy(0.75f), fontSize = 12.sp, maxLines = 1)
        Text(value, color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
    }
}

@Composable
private fun TrialBanner(s: Subscription, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(AppTheme.palette.card)
            .border(1.dp, Orange.copy(0.35f), RoundedCornerShape(22.dp)).clickable(onClick = onClick).padding(14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(40.dp).clip(RoundedCornerShape(12.dp)).background(Orange), contentAlignment = Alignment.Center) {
            Icon(Icons.Filled.HourglassBottom, null, tint = Color.White)
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(
                t("${s.name} 试用${DateText.relative(s.start)}结束", "${s.name} trial ends ${DateText.relative(s.start).lowercase()}"),
                fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = AppTheme.palette.label,
            )
            Text(
                t("到期后按 ${Money.format(s.price, s.currencyCode)}${s.cycle.suffix} 扣费", "Then ${Money.format(s.price, s.currencyCode)}${s.cycle.suffix}"),
                fontSize = 12.sp, color = AppTheme.palette.secondary,
            )
        }
        Icon(Icons.Filled.ChevronRight, null, tint = AppTheme.palette.tertiary)
    }
}

@Composable
private fun UpcomingSection(items: List<Pair<Subscription, LocalDate>>, onCalendar: () -> Unit) {
    val nav = LocalNav.current
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Box(Modifier.padding(horizontal = 16.dp)) {
            SectionHeader(t("即将扣费", "Upcoming"), t("未来 30 天", "Next 30 days")) { TextAction(t("日历", "Calendar"), onCalendar) }
        }
        Row(Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            items.forEach { (s, date) -> UpcomingCard(s, date) { nav.navigate(Routes.detail(s.id)) } }
        }
    }
}

@Composable
private fun UpcomingCard(s: Subscription, date: LocalDate, onClick: () -> Unit) {
    Column(
        Modifier.width(158.dp).clip(RoundedCornerShape(20.dp)).background(AppTheme.palette.card).clickable(onClick = onClick).padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
            IconTile(s.icon, s.colorHex, 40.dp)
            Spacer(Modifier.weight(1f))
            if (s.isTrialActive()) Badge(t("试用", "Trial"), Orange)
        }
        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
            SingleLine(s.name, size = 15, weight = FontWeight.SemiBold)
            Text(Money.format(s.price, s.currencyCode), fontSize = 17.sp, fontWeight = FontWeight.SemiBold, color = AppTheme.palette.label)
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            Icon(Icons.Filled.Schedule, null, tint = AppTheme.palette.secondary, modifier = Modifier.size(11.dp))
            DueLabel(date)
            Spacer(Modifier.weight(1f))
            Text(DateText.monthDay(date), fontSize = 12.sp, color = AppTheme.palette.secondary)
        }
    }
}

@Composable
private fun Breakdown(items: List<Pair<Category, Double>>, total: Double, base: String, onDetails: () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        SectionHeader(t("支出构成", "By category")) { TextAction(t("详情", "Details"), onDetails) }
        CardBox {
            BoxWithConstraints(Modifier.fillMaxWidth().height(12.dp)) {
                val gap = 3.dp
                val width = maxWidth - gap * (items.size - 1)
                Row(horizontalArrangement = Arrangement.spacedBy(gap)) {
                    items.forEach { (c, amount) ->
                        val w = maxOf(6.dp, width * (amount / maxOf(total, 0.01)).toFloat())
                        Box(Modifier.width(w).height(12.dp).clip(CircleShape).background(colorFromHex(c.colorHex)))
                    }
                }
            }
            Gap(16.dp)
            items.take(4).forEachIndexed { i, (c, amount) ->
                val color = colorFromHex(c.colorHex)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(26.dp).clip(CircleShape).background(color.copy(0.14f)), contentAlignment = Alignment.Center) {
                        SymbolIcon(c.symbol, color, 14.dp)
                    }
                    Spacer(Modifier.width(10.dp))
                    Text(c.title, fontSize = 15.sp, color = AppTheme.palette.label, modifier = Modifier.weight(1f))
                    Text(Money.format(amount, base), fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = AppTheme.palette.label)
                    Text(Money.percent(amount / maxOf(total, 0.01)), fontSize = 12.sp, color = AppTheme.palette.secondary, textAlign = TextAlign.End, modifier = Modifier.width(42.dp))
                }
                if (i < minOf(items.size, 4) - 1) Gap(16.dp)
            }
        }
    }
}

@Composable
private fun TopSpending(active: List<Subscription>, base: String, onAll: () -> Unit) {
    val nav = LocalNav.current
    val top = active.sortedByDescending { it.monthlyCost(base) }.take(3)
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        SectionHeader(t("花费最高", "Top spending")) { TextAction(t("全部", "All"), onAll) }
        CardBox(padding = PaddingValues(horizontal = 14.dp, vertical = 4.dp)) {
            top.forEachIndexed { i, s ->
                Row(
                    Modifier.fillMaxWidth().clickable { nav.navigate(Routes.detail(s.id)) }.padding(vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconTile(s.icon, s.colorHex, 40.dp)
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        SingleLine(s.name, size = 15, weight = FontWeight.SemiBold)
                        Text("${Money.format(s.price, s.currencyCode)}${s.cycle.suffix}", fontSize = 12.sp, color = AppTheme.palette.secondary)
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text(Money.format(s.monthlyCost(base), base), fontSize = 15.sp, fontWeight = FontWeight.Bold, color = AppTheme.palette.label)
                        Text(t("每月折合", "Per month"), fontSize = 11.sp, color = AppTheme.palette.secondary)
                    }
                }
                if (i < top.size - 1) Divider(52.dp)
            }
            if (top.isEmpty()) {
                Text(t("所有订阅都已暂停", "All subscriptions are paused"), fontSize = 15.sp, color = AppTheme.palette.secondary, modifier = Modifier.padding(vertical = 10.dp))
            }
        }
    }
}

@Composable
private fun EmptyDashboard(onAdd: () -> Unit) {
    val accent = AppTheme.accent
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(20.dp)) {
        Box(
            Modifier.padding(top = 40.dp).size(120.dp).shadow(20.dp, CircleShape, ambientColor = accent, spotColor = accent)
                .clip(CircleShape).background(AppTheme.heroBrush()),
            contentAlignment = Alignment.Center,
        ) { Icon(Icons.Filled.CreditCard, null, tint = Color.White, modifier = Modifier.size(52.dp)) }
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(t("开始管理你的订阅", "Start tracking subscriptions"), fontSize = 22.sp, fontWeight = FontWeight.Bold, color = AppTheme.palette.label)
            Text(
                t("记录每一笔自动续费，提前提醒扣费，\n看清每个月钱都花在了哪里。", "Track every renewal, get a reminder before you're charged,\nand see where the money goes each month."),
                fontSize = 15.sp, color = AppTheme.palette.secondary, textAlign = TextAlign.Center,
            )
        }
        Column(Modifier.padding(horizontal = 24.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
            PrimaryButton(t("添加第一个订阅", "Add your first subscription"), Icons.Filled.Add, Modifier.fillMaxWidth(), onAdd)
            TextAction(t("载入示例数据看看效果", "Load sample data")) { SubscriptionStore.replaceAll(SampleData.make()) }
        }
    }
}
