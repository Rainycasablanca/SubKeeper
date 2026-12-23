package com.subkeeper.app.ui

import android.Manifest
import android.content.Context
import android.content.Intent
import android.os.Build
import android.provider.Settings as SystemSettings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.CurrencyExchange
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.IosShare
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.SwapVert
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.subkeeper.app.BuildConfig
import com.subkeeper.app.data.Currencies
import com.subkeeper.app.data.Rates
import com.subkeeper.app.data.SampleData
import com.subkeeper.app.data.Settings
import com.subkeeper.app.data.Subscription
import com.subkeeper.app.data.SubscriptionStore
import com.subkeeper.app.notify.Reminders
import com.subkeeper.app.util.AppLanguage
import com.subkeeper.app.util.L10n.t
import com.subkeeper.app.util.Money
import com.subkeeper.app.util.colorFromHex
import kotlinx.coroutines.launch
import java.io.File
import java.time.format.DateTimeFormatter

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen() {
    val nav = LocalNav.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val lifecycle = LocalLifecycleOwner.current
    var canNotify by remember { mutableStateOf(Reminders.canNotify(context)) }
    var askedOnce by rememberSaveable { mutableStateOf(false) }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { canNotify = it; askedOnce = true }
    LaunchedEffect(Unit) { lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) { canNotify = Reminders.canNotify(context) } }
    var timePicker by remember { mutableStateOf(false) }
    var confirmSample by remember { mutableStateOf(false) }
    var confirmClear by remember { mutableStateOf(false) }
    val count = SubscriptionStore.items.size

    val scroll = rememberScrollState()
    GlassPage(t("设置", "Settings"), collapsed = { scroll.value > 90 }) { insets ->
        Column(Modifier.fillMaxSize().verticalScroll(scroll).padding(insets)) {
            LargeTitle(t("设置", "Settings"), Modifier.padding(start = 16.dp, end = 16.dp, bottom = 12.dp))
            FormSection(
                t("通用", "General"),
                t("总览和统计中的合计金额会按最新汇率折算为该币种。", "Totals on Overview and Stats are converted into this currency with the latest rates."),
            ) {
                PickerRow(t("语言", "Language"), com.subkeeper.app.util.L10n.preference, AppLanguage.entries, { it.title }) { Settings.updateLanguage(it) }
                PickerRow(t("统计币种", "Display currency"), Settings.baseCurrency, Currencies.codes, { "$it · ${Currencies.name(it)}" }, valueLabel = { it }) {
                    Settings.updateBaseCurrency(it)
                }
                FormRow(onClick = { nav.navigate(Routes.THEME) }) {
                    Text(t("主题色", "Theme color"), fontSize = 17.sp, color = AppTheme.palette.label)
                    Spacer(Modifier.weight(1f))
                    Text(AppTheme.themeName(Settings.themeHex), fontSize = 17.sp, color = AppTheme.palette.secondary)
                    Spacer(Modifier.width(6.dp))
                    Box(Modifier.size(14.dp).clip(CircleShape).background(AppTheme.accent))
                    Icon(Icons.Filled.ChevronRight, null, tint = AppTheme.palette.tertiary)
                }
                FormRow(onClick = { nav.navigate(Routes.CONVERTER) }, divider = false) {
                    Icon(Icons.Filled.CurrencyExchange, null, tint = AppTheme.accent, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(12.dp))
                    Text(t("汇率换算", "Currency converter"), fontSize = 17.sp, color = AppTheme.palette.label, modifier = Modifier.weight(1f))
                    Icon(Icons.Filled.ChevronRight, null, tint = AppTheme.palette.tertiary)
                }
            }
            RatesSection { scope.launch { Rates.refresh() } }
            FormSection(
                t("扣费提醒", "Billing reminders"),
                t("每个订阅可以单独设置是否提醒以及提前几天。提醒会在 App 打开时自动更新。", "Each subscription can set its own reminder. Reminders refresh when the app opens."),
            ) {
                LabeledRow(t("通知权限", "Notifications"), if (canNotify) t("已开启", "On") else if (askedOnce) t("已关闭", "Off") else t("未设置", "Not set"))
                if (!canNotify) {
                    ActionRow(if (askedOnce) t("前往系统设置开启", "Open Settings") else t("开启通知", "Enable notifications")) {
                        if (!askedOnce && Build.VERSION.SDK_INT >= 33) permission.launch(Manifest.permission.POST_NOTIFICATIONS)
                        else context.startActivity(
                            Intent(SystemSettings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(SystemSettings.EXTRA_APP_PACKAGE, context.packageName),
                        )
                    }
                }
                LabeledRow(t("提醒时间", "Reminder time"), "%02d:%02d".format(Settings.reminderMinutes / 60, Settings.reminderMinutes % 60)) { timePicker = true }
                PickerRow(t("新订阅默认提醒", "Default reminder"), Settings.defaultReminderDays, Settings.reminderDayOptions, { Settings.reminderDayTitle(it) }, divider = false) {
                    Settings.updateDefaultReminderDays(it)
                }
            }
            FormSection(t("数据", "Data")) {
                ActionRow(t("导出为 CSV", "Export CSV"), Icons.Filled.IosShare, enabled = count > 0) { exportCsv(context) }
                ActionRow(t("载入示例数据", "Load sample data"), Icons.Filled.AutoAwesome) {
                    if (count == 0) SubscriptionStore.replaceAll(SampleData.make()) else confirmSample = true
                }
                ActionRow(t("清空所有数据", "Delete all data"), Icons.Filled.Delete, Red, enabled = count > 0, divider = false) { confirmClear = true }
            }
            FormSection(t("关于", "About"), t("订阅管家 · 所有数据只保存在这台设备上。", "SubKeeper · All data stays on this device.")) {
                LabeledRow(t("订阅数量", "Subscriptions"), "$count")
                LabeledRow(t("版本", "Version"), BuildConfig.VERSION_NAME, divider = false)
            }
        }
    }

    if (timePicker) {
        val state = rememberTimePickerState(Settings.reminderMinutes / 60, Settings.reminderMinutes % 60, is24Hour = true)
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { timePicker = false },
            containerColor = AppTheme.palette.card,
            confirmButton = { TextButton(onClick = { Settings.updateReminderMinutes(state.hour * 60 + state.minute); Reminders.reschedule(context); timePicker = false }) { Text(t("完成", "Done")) } },
            dismissButton = { TextButton(onClick = { timePicker = false }) { Text(t("取消", "Cancel")) } },
            text = { TimePicker(state) },
        )
    }
    if (confirmSample) {
        ConfirmDelete(t("用示例数据替换当前所有订阅？", "Replace all subscriptions with sample data?"), null, confirm = t("替换", "Replace"),
            onConfirm = { SubscriptionStore.replaceAll(SampleData.make()); confirmSample = false }, onDismiss = { confirmSample = false })
    }
    if (confirmClear) {
        ConfirmDelete(t("清空所有订阅？", "Delete all subscriptions?"), t("此操作无法撤销，建议先导出 CSV 备份。", "This can't be undone. Export a CSV backup first."),
            confirm = t("清空", "Delete"), onConfirm = { SubscriptionStore.replaceAll(emptyList()); confirmClear = false }, onDismiss = { confirmClear = false })
    }
}

@Composable
private fun RatesSection(onRefresh: () -> Unit) {
    FormSection(
        t("汇率", "Exchange rates"),
        t("支持人民币、美元、英镑和欧元。换算使用欧洲央行每个工作日公布的参考汇率。", "Supports CNY, USD, GBP and EUR. Conversion uses the ECB reference rates published each working day."),
    ) {
        LabeledRow(t("汇率来源", "Rate source"), Rates.sourceSummary)
        FormRow(onClick = if (Rates.isRefreshing) null else onRefresh, divider = Rates.lastError != null) {
            if (Rates.isRefreshing) CircularProgressIndicator(Modifier.size(20.dp), color = AppTheme.accent, strokeWidth = 2.dp)
            else {
                Icon(Icons.Filled.Refresh, null, tint = AppTheme.accent, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(12.dp))
                Text(t("更新汇率", "Update rates"), fontSize = 17.sp, color = AppTheme.accent)
            }
        }
        Rates.lastError?.let { Text(it, fontSize = 13.sp, color = AppTheme.palette.secondary, modifier = Modifier.padding(16.dp)) }
    }
}

private fun exportCsv(context: Context) {
    val base = Settings.baseCurrency
    val header = listOf(
        t("名称", "Name"), t("价格", "Price"), t("币种", "Currency"), t("周期", "Cycle"), t("下次扣费", "Next payment"),
        t("每月折合($base)", "Monthly ($base)"), t("类别", "Category"), t("付款方式", "Payment method"), t("状态", "Status"), t("备注", "Notes"),
    )
    val rows = SubscriptionStore.items.sortedBy { it.name }.map { s: Subscription ->
        val status = if (s.isPaused) t("已暂停", "Paused") else if (s.isTrialActive()) t("试用中", "Trial") else t("活跃", "Active")
        listOf(
            s.name, "%.2f".format(java.util.Locale.US, s.price), s.currencyCode, s.cycle.title,
            s.nextPaymentDate()?.format(DateTimeFormatter.ISO_LOCAL_DATE) ?: "",
            "%.2f".format(java.util.Locale.US, s.monthlyCost(base)), s.categoryValue.title, s.paymentMethod, status, s.notes,
        )
    }
    fun esc(f: String) = if (f.any { it == ',' || it == '"' || it == '\n' }) "\"" + f.replace("\"", "\"\"") + "\"" else f
    // The BOM lets Excel detect UTF-8 so Chinese text isn't garbled.
    val text = "\uFEFF" + (listOf(header) + rows).joinToString("\n") { r -> r.joinToString(",") { esc(it) } }
    val dir = File(context.cacheDir, "exports").apply { mkdirs() }
    val file = File(dir, t("订阅清单.csv", "subscriptions.csv")).apply { writeText(text) }
    val uri = FileProvider.getUriForFile(context, "${context.packageName}.files", file)
    val send = Intent(Intent.ACTION_SEND).setType("text/csv").putExtra(Intent.EXTRA_STREAM, uri).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    context.startActivity(Intent.createChooser(send, t("导出为 CSV", "Export CSV")))
}

@Composable
fun ThemeColorScreen() {
    val nav = LocalNav.current
    var custom by remember { mutableStateOf(false) }
    GlassPage(t("主题色", "Theme color"), leading = { BackButton { nav.popBackStack() } }) { insets ->
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(insets).padding(top = 8.dp)) {
            FormSection {
                AppTheme.accentPresets.forEachIndexed { i, preset ->
                    FormRow(onClick = { Settings.updateTheme(preset.hex) }, divider = i < AppTheme.accentPresets.size - 1) {
                        Box(Modifier.size(22.dp).clip(CircleShape).background(colorFromHex(preset.hex)))
                        Spacer(Modifier.width(12.dp))
                        Text(preset.title, fontSize = 17.sp, color = AppTheme.palette.label, modifier = Modifier.weight(1f))
                        if (preset.hex.equals(Settings.themeHex, true)) Icon(Icons.Filled.Check, null, tint = AppTheme.accent)
                    }
                }
            }
            FormSection(footer = t("按钮、总览卡片、日历和图表都会使用这个颜色。", "Used for buttons, the Overview card, the calendar and charts.")) {
                val isDefault = Settings.themeHex.equals(Settings.DEFAULT_ACCENT, true)
                FormRow(onClick = { custom = true }, divider = !isDefault) {
                    Text(t("自定义颜色", "Custom color"), fontSize = 17.sp, color = AppTheme.palette.label, modifier = Modifier.weight(1f))
                    Box(Modifier.size(22.dp).clip(CircleShape).background(AppTheme.accent))
                }
                if (!isDefault) ActionRow(t("恢复默认颜色", "Restore default color"), divider = false) { Settings.updateTheme(Settings.DEFAULT_ACCENT) }
            }
        }
    }
    if (custom) ColorPickerDialog(Settings.themeHex, onDismiss = { custom = false }) { Settings.updateTheme(it); custom = false }
}

@Composable
fun ConverterScreen() {
    val nav = LocalNav.current
    val scope = rememberCoroutineScope()
    @Suppress("UNUSED_VARIABLE") val revision = Rates.revision
    var amountText by rememberSaveable { mutableStateOf("100") }
    var to by rememberSaveable { mutableStateOf(Settings.baseCurrency.takeIf(Currencies::isSupported) ?: "CNY") }
    var from by rememberSaveable { mutableStateOf(if (to == "USD") "EUR" else "USD") }
    val amount = amountText.replace(",", ".").toDoubleOrNull() ?: 0.0
    val unit = Rates.unitRate(from, to)

    GlassPage(t("汇率换算", "Currency Converter"), leading = { BackButton { nav.popBackStack() } }) { insets ->
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(insets).padding(top = 8.dp)) {
            FormSection {
                FieldRow(amountText, t("金额", "Amount"), KeyboardType.Decimal) { amountText = it }
                PickerRow(t("从", "From"), from, Currencies.codes, { "$it · ${Currencies.name(it)}" }) { from = it }
                PickerRow(t("到", "To"), to, Currencies.codes, { "$it · ${Currencies.name(it)}" }) { to = it }
                ActionRow(t("互换币种", "Swap currencies"), Icons.Filled.SwapVert, divider = false) { val f = from; from = to; to = f }
            }
            FormSection(footer = t(
                "换算使用欧洲央行每个工作日公布的参考汇率。结果仅供估算，实际扣款以账单为准。",
                "Conversion uses the European Central Bank's reference rates, published each working day. Results are estimates; your statement is authoritative.",
            )) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(Money.format(Rates.convert(amount, from, to), to), fontSize = 34.sp, fontWeight = FontWeight.Bold, color = AppTheme.palette.label)
                    if (unit != null) Text("1 $from = ${Money.number(unit, 2, 6)} $to", fontSize = 15.sp, color = AppTheme.palette.secondary)
                    Text(Rates.sourceSummary, fontSize = 12.sp, color = AppTheme.palette.secondary)
                }
            }
            FormSection {
                FormRow(onClick = if (Rates.isRefreshing) null else ({ scope.launch { Rates.refresh() } }), divider = Rates.lastError != null) {
                    if (Rates.isRefreshing) CircularProgressIndicator(Modifier.size(20.dp), color = AppTheme.accent, strokeWidth = 2.dp)
                    else Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.Refresh, null, tint = AppTheme.accent, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(12.dp))
                        Text(t("更新汇率", "Update rates"), fontSize = 17.sp, color = AppTheme.accent)
                    }
                }
                Rates.lastError?.let { Text(it, fontSize = 13.sp, color = AppTheme.palette.secondary, modifier = Modifier.padding(16.dp)) }
            }
        }
    }
}
