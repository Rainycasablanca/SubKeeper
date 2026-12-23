package com.subkeeper.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.subkeeper.app.data.Rates
import com.subkeeper.app.data.Settings
import com.subkeeper.app.data.Subscription
import com.subkeeper.app.data.SubscriptionStore
import com.subkeeper.app.util.DateText
import com.subkeeper.app.util.L10n
import com.subkeeper.app.util.L10n.t
import com.subkeeper.app.util.Money
import com.subkeeper.app.util.colorFromHex
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.format.TextStyle
import java.time.temporal.WeekFields

private data class Payment(val subscription: Subscription, val date: LocalDate)

@Composable
fun CalendarScreen() {
    @Suppress("UNUSED_VARIABLE") val revision = Rates.revision
    val base = Settings.baseCurrency
    val today = LocalDate.now()
    var monthEpoch by rememberSaveable { mutableStateOf(today.withDayOfMonth(1).toEpochDay()) }
    var selectedEpoch by rememberSaveable { mutableStateOf<Long?>(today.toEpochDay()) }
    val month = LocalDate.ofEpochDay(monthEpoch)
    val selected = selectedEpoch?.let { LocalDate.ofEpochDay(it) }

    val payments = SubscriptionStore.items
        .flatMap { s -> s.payments(month, month.plusMonths(1)).map { Payment(s, it) } }
        .sortedWith(compareBy({ it.date }, { it.subscription.name }))
    val byDay = payments.groupBy { it.date }
    val total = payments.sumOf { it.subscription.convertedPrice(base) }
    val dayPayments = selected?.let { byDay[it] }.orEmpty()

    fun shift(by: Long) {
        val next = month.plusMonths(by)
        monthEpoch = next.toEpochDay()
        selectedEpoch = if (next.year == today.year && next.month == today.month) today.toEpochDay() else next.toEpochDay()
    }

    val scroll = rememberScrollState()
    GlassPage(t("付款日历", "Payment calendar"), collapsed = { scroll.value > 90 }) { insets ->
        Column(Modifier.fillMaxSize().verticalScroll(scroll).padding(insets).padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(20.dp)) {
            LargeTitle(t("付款日历", "Payment calendar"), Modifier.padding(bottom = 0.dp))
            Row(Modifier.padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(DateText.monthTitle(month), fontSize = 22.sp, fontWeight = FontWeight.Bold, color = AppTheme.palette.label)
                    Text(
                        t("${payments.size} 笔扣费 · 合计 ${Money.format(total, base)}", "${payments.size} payments · ${Money.format(total, base)}"),
                        fontSize = 15.sp, color = AppTheme.palette.secondary,
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    CardIconButton(Icons.Filled.ChevronLeft, t("上个月", "Previous month")) { shift(-1) }
                    Text(
                        t("今天", "Today"), color = AppTheme.accent, fontSize = 15.sp, fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.clip(CircleShape).background(AppTheme.accent.copy(0.14f))
                            .clickable { monthEpoch = today.withDayOfMonth(1).toEpochDay(); selectedEpoch = today.toEpochDay() }
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                    )
                    CardIconButton(Icons.Filled.ChevronRight, t("下个月", "Next month")) { shift(1) }
                }
            }

            CardBox(padding = PaddingValues(12.dp)) { MonthGrid(month, selected, today, byDay) { selectedEpoch = it.toEpochDay() } }

            if (selected != null) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    SectionHeader(DateText.full(selected), if (dayPayments.isEmpty()) null else t("${dayPayments.size} 笔", "${dayPayments.size}"))
                    if (dayPayments.isEmpty()) {
                        CardBox {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Filled.CheckCircle, null, tint = AppTheme.palette.secondary, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text(t("这一天没有扣费", "No payments on this day"), fontSize = 15.sp, color = AppTheme.palette.secondary)
                            }
                        }
                    } else PaymentList(dayPayments, showsDate = false)
                }
            }
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                SectionHeader(t("本月全部扣费", "This month"), if (payments.isEmpty()) null else t("${payments.size} 笔", "${payments.size}"))
                if (payments.isEmpty()) {
                    CardBox { Text(t("这个月没有需要支付的订阅", "No subscription payments this month"), fontSize = 15.sp, color = AppTheme.palette.secondary) }
                } else PaymentList(payments, showsDate = true)
            }
        }
    }
}

@Composable
private fun MonthGrid(month: LocalDate, selected: LocalDate?, today: LocalDate, byDay: Map<LocalDate, List<Payment>>, onSelect: (LocalDate) -> Unit) {
    val firstDay: DayOfWeek = WeekFields.of(L10n.locale).firstDayOfWeek
    val weekdays = (0 until 7).map { firstDay.plus(it.toLong()) }
    val leading = (month.dayOfWeek.value - firstDay.value + 7) % 7
    val days: List<LocalDate?> = List(leading) { null } + (1..month.lengthOfMonth()).map { month.withDayOfMonth(it) }
    val accent = AppTheme.accent

    Row(Modifier.fillMaxWidth()) {
        weekdays.forEach {
            Text(
                it.getDisplayName(TextStyle.NARROW, L10n.locale), Modifier.weight(1f), fontSize = 12.sp, fontWeight = FontWeight.SemiBold,
                color = AppTheme.palette.secondary, textAlign = androidx.compose.ui.text.style.TextAlign.Center,
            )
        }
    }
    Gap(10.dp)
    days.chunked(7).forEach { week ->
        Row(Modifier.fillMaxWidth().padding(bottom = 6.dp)) {
            (0 until 7).forEach { i ->
                val day = week.getOrNull(i)
                Box(Modifier.weight(1f).height(46.dp), contentAlignment = Alignment.Center) {
                    if (day != null) {
                        val isSelected = day == selected
                        val isToday = day == today
                        Column(
                            Modifier.fillMaxWidth().clip(androidx.compose.foundation.shape.RoundedCornerShape(8.dp)).clickable { onSelect(day) },
                            horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Box(
                                Modifier.size(30.dp).clip(CircleShape)
                                    .then(if (isSelected) Modifier.background(accent) else if (isToday) Modifier.border(1.5.dp, accent, CircleShape) else Modifier),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    "${day.dayOfMonth}", fontSize = 15.sp,
                                    fontWeight = if (isToday || isSelected) FontWeight.Bold else FontWeight.Normal,
                                    color = if (isSelected) Color.White else if (isToday) accent else AppTheme.palette.label,
                                )
                            }
                            Row(Modifier.height(5.dp), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                                byDay[day].orEmpty().take(3).forEach {
                                    Box(Modifier.size(5.dp).clip(CircleShape).background(colorFromHex(it.subscription.colorHex)))
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PaymentList(payments: List<Payment>, showsDate: Boolean) {
    val nav = LocalNav.current
    CardBox(padding = PaddingValues(horizontal = 14.dp, vertical = 4.dp)) {
        payments.forEachIndexed { i, p ->
            val s = p.subscription
            Row(Modifier.fillMaxWidth().clickable { nav.navigate(Routes.detail(s.id)) }.padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                IconTile(s.icon, s.colorHex, 40.dp)
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    SingleLine(s.name, size = 15, weight = FontWeight.SemiBold)
                    Text(
                        if (showsDate) "${DateText.monthDay(p.date)} · ${DateText.relative(p.date)}" else s.categoryValue.title,
                        fontSize = 12.sp, color = AppTheme.palette.secondary,
                    )
                }
                Text(Money.format(s.price, s.currencyCode), fontSize = 15.sp, fontWeight = FontWeight.Bold, color = AppTheme.palette.label)
                Icon(Icons.Filled.ChevronRight, null, tint = AppTheme.palette.tertiary, modifier = Modifier.size(18.dp))
            }
            if (i < payments.size - 1) Divider(52.dp)
        }
    }
}

/** Round button sitting on the page itself, so it is a plain surface rather than glass. */
@Composable
private fun CardIconButton(icon: ImageVector, description: String, onClick: () -> Unit) {
    Box(
        Modifier.size(34.dp).clip(CircleShape).background(AppTheme.palette.card).clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { Icon(icon, description, tint = AppTheme.accent, modifier = Modifier.size(20.dp)) }
}
