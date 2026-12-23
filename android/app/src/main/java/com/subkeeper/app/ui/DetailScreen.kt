package com.subkeeper.app.ui

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Notes
import androidx.compose.material.icons.filled.Autorenew
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.CreditCard
import androidx.compose.material.icons.filled.CurrencyExchange
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.HourglassBottom
import androidx.compose.material.icons.filled.NorthEast
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.subkeeper.app.ui.glass.GlassTextButton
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
import java.time.Period

@Composable
fun DetailScreen(id: String) {
    val nav = LocalNav.current
    val s = SubscriptionStore.get(id)
    if (s == null) {
        // Deleted elsewhere: leave, but only if this page is still on top (it may already be animating out).
        LaunchedEffect(Unit) { if (nav.currentDestination?.route == "detail/{id}") nav.popBackStack() }
        Box(Modifier.fillMaxSize().background(AppTheme.palette.groupedBackground))
        return
    }
    @Suppress("UNUSED_VARIABLE") val revision = Rates.revision
    val base = Settings.baseCurrency
    var confirmDelete by remember { mutableStateOf(false) }

    val scroll = rememberScrollState()
    GlassPage(
        s.name, collapsed = { scroll.value > 420 },
        leading = { BackButton { nav.popBackStack() } },
        actions = { GlassTextButton(t("编辑", "Edit")) { nav.navigate(Routes.edit(s.id)) } },
    ) { insets ->
        Column(Modifier.fillMaxSize().verticalScroll(scroll).padding(insets).padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(20.dp)) {
            Header(s)
            StatsGrid(s, base)
            if (!s.isPaused) Upcoming(s)
            InfoCard(s, base)
            if (s.notes.isNotEmpty()) {
                CardBox {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.AutoMirrored.Filled.Notes, null, tint = AppTheme.palette.label, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(t("备注", "Notes"), fontSize = 17.sp, fontWeight = FontWeight.SemiBold, color = AppTheme.palette.label)
                    }
                    Gap(8.dp)
                    Text(s.notes, fontSize = 15.sp, color = AppTheme.palette.secondary)
                }
            }
            Column(Modifier.padding(top = 4.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                BigButton(
                    if (s.isPaused) t("恢复订阅", "Resume") else t("暂停订阅", "Pause"),
                    if (s.isPaused) Icons.Filled.PlayArrow else Icons.Filled.Pause, AppTheme.accent, AppTheme.palette.card,
                ) { SubscriptionStore.togglePaused(s.id) }
                BigButton(t("删除订阅", "Delete"), Icons.Filled.Delete, Red, Red.copy(0.1f)) { confirmDelete = true }
            }
        }
    }

    if (confirmDelete) {
        ConfirmDelete(
            t("删除“${s.name}”？", "Delete “${s.name}”?"), t("删除后无法恢复。", "This can't be undone."),
            onConfirm = { confirmDelete = false; nav.popBackStack(); SubscriptionStore.delete(s.id) },
            onDismiss = { confirmDelete = false },
        )
    }
}

@Composable
private fun Header(s: Subscription) {
    val color = colorFromHex(s.colorHex)
    Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(28.dp)).background(AppTheme.palette.card)) {
        Box(Modifier.fillMaxWidth().height(140.dp).background(Brush.verticalGradient(listOf(color.copy(0.22f), Color.Transparent))))
        Column(Modifier.fillMaxWidth().padding(vertical = 24.dp, horizontal = 16.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
            IconTile(s.icon, s.colorHex, 84.dp, desaturate = s.isPaused)
            Text(s.name, fontSize = 22.sp, fontWeight = FontWeight.Bold, color = AppTheme.palette.label, textAlign = TextAlign.Center)
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                val c = s.categoryValue
                Badge(c.title, colorFromHex(c.colorHex), symbolVector(c.symbol))
                if (s.isPaused) Badge(t("已暂停", "Paused"), Color.Gray, Icons.Filled.Pause)
                else if (s.isTrialActive()) Badge(t("试用中", "Trial"), Orange, Icons.Filled.HourglassBottom)
            }
            Row(verticalAlignment = Alignment.Bottom) {
                Text(Money.format(s.price, s.currencyCode), fontSize = 40.sp, fontWeight = FontWeight.Bold, color = AppTheme.palette.label)
                Text(s.cycle.suffix, fontSize = 20.sp, color = AppTheme.palette.secondary, modifier = Modifier.padding(bottom = 6.dp, start = 2.dp))
            }
        }
    }
}

@Composable
private fun StatsGrid(s: Subscription, base: String) {
    val next = s.nextPaymentDate()
    val count = s.cycle.occurrenceCount(LocalDate.now(), s.start)
    val since = if (com.subkeeper.app.util.L10n.isEnglish) "${s.start.month.getDisplayName(java.time.format.TextStyle.SHORT, java.util.Locale.US)} ${s.start.year}" else "${s.start.year}年${s.start.monthValue}月"
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            StatTile(
                if (s.isTrialActive()) t("试用结束", "Trial ends") else t("下次扣费", "Next payment"),
                next?.let { DateText.monthDay(it) } ?: "—", next?.let { DateText.relative(it) } ?: t("已暂停", "Paused"),
                Icons.Filled.CalendarMonth, Blue, Modifier.weight(1f),
            )
            StatTile(
                t("每月折合", "Per month"), Money.format(s.monthlyCost(base), base),
                t("每年 ${Money.format(s.yearlyCost(base), base)}", "${Money.format(s.yearlyCost(base), base)} / year"),
                Icons.Filled.BarChart, Purple, Modifier.weight(1f),
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            StatTile(
                t("累计已付", "Paid so far"), Money.format(s.totalSpent(), s.currencyCode),
                t("共 $count 期", "$count payments"), Icons.Filled.Payments, Green, Modifier.weight(1f),
            )
            StatTile(t("订阅时长", "Subscribed"), duration(s.start), t("始于 ", "Since ") + since, Icons.Filled.Schedule, Orange, Modifier.weight(1f))
        }
    }
}

private fun duration(start: LocalDate): String {
    val today = LocalDate.now()
    if (!start.isBefore(today)) return t("未开始", "Not started")
    val p = Period.between(start, today)
    if (p.years > 0) return t("${p.years} 年 ${p.months} 个月", "${p.years} yr ${p.months} mo")
    if (p.months > 0) return t("${p.months} 个月", "${p.months} mo")
    return t("${maxOf(p.days, 1)} 天", "${maxOf(p.days, 1)} days")
}

@Composable
private fun StatTile(title: String, value: String, detail: String, icon: ImageVector, tint: Color, modifier: Modifier) {
    Column(modifier.clip(RoundedCornerShape(22.dp)).background(AppTheme.palette.card).padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, null, tint = tint, modifier = Modifier.size(14.dp))
            Spacer(Modifier.width(4.dp))
            Text(title, color = tint, fontSize = 12.sp, fontWeight = FontWeight.Medium, maxLines = 1)
        }
        Text(value, fontSize = 20.sp, fontWeight = FontWeight.Bold, color = AppTheme.palette.label, maxLines = 1)
        Text(detail, fontSize = 12.sp, color = AppTheme.palette.secondary, maxLines = 1)
    }
}

@Composable
private fun Upcoming(s: Subscription) {
    val color = colorFromHex(s.colorHex)
    CardBox {
        Text(t("接下来的扣费", "Upcoming payments"), fontSize = 17.sp, fontWeight = FontWeight.SemiBold, color = AppTheme.palette.label)
        Gap(12.dp)
        s.upcomingPayments(5).forEachIndexed { i, date ->
            Row(Modifier.padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(8.dp).clip(CircleShape).background(if (i == 0) color else AppTheme.palette.tertiary))
                Spacer(Modifier.width(8.dp))
                Text(DateText.full(date), fontSize = 15.sp, color = AppTheme.palette.label, modifier = Modifier.weight(1f))
                Text(
                    Money.format(s.price, s.currencyCode), fontSize = 15.sp, fontWeight = FontWeight.SemiBold,
                    color = if (i == 0) AppTheme.palette.label else AppTheme.palette.secondary,
                )
            }
        }
    }
}

@Composable
private fun InfoCard(s: Subscription, base: String) {
    val context = LocalContext.current
    CardBox(padding = PaddingValues(horizontal = 14.dp, vertical = 4.dp)) {
        InfoRow(t("账单周期", "Billing cycle"), s.cycle.title, Icons.Filled.Autorenew)
        Divider(40.dp)
        InfoRow(t("付款方式", "Payment method"), s.paymentMethod.ifEmpty { t("未设置", "Not set") }, Icons.Filled.CreditCard)
        Divider(40.dp)
        InfoRow(
            t("扣费提醒", "Reminder"),
            if (s.reminderEnabled) Settings.reminderDayTitle(s.reminderDaysBefore) else t("已关闭", "Off"),
            Icons.Filled.Notifications,
        )
        if (s.currencyCode != base) {
            Divider(40.dp)
            InfoRow(
                t("约合${Currencies.name(base)}", "About in $base"),
                "${Money.format(s.convertedPrice(base), base)}${s.cycle.suffix}", Icons.Filled.CurrencyExchange,
            )
        }
        s.url?.let { url ->
            Divider(40.dp)
            InfoRow(t("管理订阅", "Manage"), Uri.parse(url).host ?: url, Icons.Filled.Public, external = true) {
                runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }
            }
        }
    }
}

@Composable
private fun InfoRow(title: String, value: String, icon: ImageVector, external: Boolean = false, onClick: (() -> Unit)? = null) {
    Row(
        Modifier.fillMaxWidth().then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier).padding(vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, null, tint = AppTheme.palette.secondary, modifier = Modifier.width(28.dp).size(18.dp))
        Spacer(Modifier.width(12.dp))
        Text(title, fontSize = 15.sp, color = AppTheme.palette.label)
        Spacer(Modifier.width(12.dp).weight(1f))
        Text(value, fontSize = 15.sp, color = AppTheme.palette.secondary, maxLines = 1)
        if (external) Icon(Icons.Filled.NorthEast, null, tint = AppTheme.palette.tertiary, modifier = Modifier.padding(start = 4.dp).size(14.dp))
    }
}

@Composable
private fun BigButton(title: String, icon: ImageVector, color: Color, background: Color, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clip(CircleShape).background(background).clickable(onClick = onClick).padding(vertical = 14.dp),
        horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, null, tint = color, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(8.dp))
        Text(title, color = color, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
    }
}
