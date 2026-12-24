package com.subkeeper.app.ui.settings

import android.Manifest
import android.content.Context
import android.content.Intent
import android.os.Build
import android.provider.Settings as SystemSettings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.subkeeper.app.BuildConfig
import com.subkeeper.app.R
import com.subkeeper.app.data.Currencies
import com.subkeeper.app.data.SampleData
import com.subkeeper.app.data.Settings
import com.subkeeper.app.data.Subscription
import com.subkeeper.app.data.SubscriptionStore
import com.subkeeper.app.notify.Reminders
import com.subkeeper.app.ui.AppTheme
import com.subkeeper.app.ui.Chevron
import com.subkeeper.app.ui.Choice
import com.subkeeper.app.ui.FormRow
import com.subkeeper.app.ui.FormSection
import com.subkeeper.app.ui.Glyphs
import com.subkeeper.app.ui.Label
import com.subkeeper.app.ui.LocalPages
import com.subkeeper.app.ui.RowTitle
import com.subkeeper.app.ui.SettingIcon
import com.subkeeper.app.ui.SheetPage
import com.subkeeper.app.ui.Squircle
import com.subkeeper.app.ui.Symbol
import com.subkeeper.app.ui.Type
import com.subkeeper.app.ui.add.ColorPanel
import com.subkeeper.app.ui.add.ColorWell
import com.subkeeper.app.ui.add.TimePanel
import com.subkeeper.app.ui.add.ValueCapsule
import com.subkeeper.app.ui.glass.CapsuleButton
import com.subkeeper.app.ui.glass.CircleButton
import com.subkeeper.app.ui.glass.LocalOverlays
import com.subkeeper.app.ui.pressable
import com.subkeeper.app.util.AppLanguage
import com.subkeeper.app.util.L10n
import com.subkeeper.app.util.L10n.t
import com.subkeeper.app.util.colorFromHex
import java.io.File
import java.time.format.DateTimeFormatter
import java.util.Locale

@Composable
fun SettingsPage(close: () -> Unit) {
    val context = LocalContext.current
    val overlays = LocalOverlays.current
    val pages = LocalPages.current
    val palette = AppTheme.palette
    val count = SubscriptionStore.items.count { !it.isPaused }
    val isEmpty = SubscriptionStore.items.isEmpty()
    var canNotify by remember { mutableStateOf(Reminders.canNotify(context)) }
    var hasAsked by rememberSaveable { mutableStateOf(false) }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { canNotify = it; hasAsked = true; Reminders.reschedule(context) }
    LifecycleResumeEffect(Unit) { canNotify = Reminders.canNotify(context); onPauseOrDispose { } }

    SheetPage(t("设置", "Settings"), actions = { CapsuleButton(t("完成", "Done"), color = palette.accent, bold = true, onClick = close) }) { insets ->
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(insets).padding(top = 12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Column(Modifier.widthIn(max = 560.dp)) {
                FormSection { About(count) }
                FormSection(footer = t("合计金额按欧洲央行每个工作日公布的参考汇率折算。", "Totals are converted with the ECB reference rates published each working day.")) {
                    FormRow(isFirst = true) {
                        SettingIcon(Glyphs.globe, Color(0xFF007AFF)); RowTitle(t("语言", "Language"))
                        Choice(t("语言", "Language"), L10n.preference, AppLanguage.entries, { it.title }) { Settings.updateLanguage(it); Reminders.reschedule(context) }
                    }
                    FormRow(inset = 60.dp) {
                        SettingIcon(Glyphs.note, Color(0xFF34C759)); RowTitle(t("统计币种", "Currency"))
                        Choice(t("统计币种", "Currency"), Settings.baseCurrency, Currencies.codes, { "$it  ${Currencies.name(it)}" }, { it }) { Settings.updateBaseCurrency(it) }
                    }
                    FormRow(inset = 60.dp, onClick = { pages.push { ConverterPage() } }) { SettingIcon(Glyphs.swap, Color(0xFFFF9500)); RowTitle(t("汇率换算", "Converter")); Chevron() }
                    FormRow(inset = 60.dp, onClick = { pages.push { ThemeColorPage() } }) {
                        SettingIcon(Glyphs.palette, Color(0xFFAF52DE)); RowTitle(t("主题色", "Theme color"))
                        Box(Modifier.size(18.dp).background(palette.accent, CircleShape))
                        Chevron()
                    }
                }
                FormSection(footer = t("每个订阅都可以单独设置要不要提醒、提前几天。", "Each subscription can have its own reminder.")) {
                    FormRow(isFirst = true) {
                        SettingIcon(Glyphs.bell, Color(0xFFFF3B30)); RowTitle(t("通知", "Notifications"))
                        if (canNotify) Label(t("已开启", "On"), Type.body, color = palette.secondary)
                        else Box(Modifier.pressable {
                            if (!hasAsked && Build.VERSION.SDK_INT >= 33) permission.launch(Manifest.permission.POST_NOTIFICATIONS)
                            else context.startActivity(Intent(SystemSettings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(SystemSettings.EXTRA_APP_PACKAGE, context.packageName))
                        }.heightIn(min = 38.dp), Alignment.Center) { Label(if (hasAsked) t("去系统设置开启", "Open Settings") else t("开启", "Turn on"), Type.body, color = palette.accent) }
                    }
                    val title = t("提醒时间", "Reminder time")
                    fun pickTime() = overlays.panel(title) { done -> TimePanel(title, Settings.reminderMinutes) { Settings.updateReminderMinutes(it); Reminders.reschedule(context); done() } }
                    FormRow(inset = 60.dp, onClick = ::pickTime) {
                        SettingIcon(Glyphs.clock, Color(0xFF5856D6)); RowTitle(title)
                        ValueCapsule("%02d:%02d".format(Settings.reminderMinutes / 60, Settings.reminderMinutes % 60), title, ::pickTime)
                    }
                    FormRow(inset = 60.dp) {
                        SettingIcon(Glyphs.calendar, Color(0xFF30B0C7)); RowTitle(t("默认提前", "Default lead"))
                        Choice(t("默认提前", "Default lead"), Settings.defaultReminderDays, Settings.reminderDayOptions, Settings::reminderDayTitle) { Settings.updateDefaultReminderDays(it) }
                    }
                }
                FormSection {
                    FormRow(isFirst = true, onClick = if (isEmpty) null else ({ exportCsv(context) })) {
                        SettingIcon(Glyphs.share, Color(0xFF8E8E93)); RowTitle(t("导出为 CSV", "Export CSV"), if (isEmpty) palette.tertiary else palette.label)
                    }
                    FormRow(inset = 60.dp, onClick = {
                        if (isEmpty) SubscriptionStore.replaceAll(SampleData.make())
                        else overlays.ask(t("用示例数据替换当前所有订阅？", "Replace all subscriptions with sample data?"), confirm = t("替换", "Replace")) { SubscriptionStore.replaceAll(SampleData.make()) }
                    }) { SettingIcon(Glyphs.sparkles, Color(0xFF32ADE6)); RowTitle(t("载入示例数据", "Load sample data")) }
                    FormRow(inset = 60.dp, onClick = if (isEmpty) null else ({
                        overlays.ask(t("清空所有订阅？", "Delete all subscriptions?"), t("此操作无法撤销，建议先导出 CSV 备份。", "This can't be undone. Export a CSV backup first."), t("清空", "Delete")) {
                            SubscriptionStore.replaceAll(emptyList())
                        }
                    })) { SettingIcon(Glyphs.trash, Color(0xFFFF3B30)); RowTitle(t("清空所有数据", "Delete all data"), if (isEmpty) palette.tertiary else palette.red) }
                }
            }
        }
    }
}

@Composable
private fun About(count: Int) {
    val palette = AppTheme.palette
    Row(Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 16.dp).semantics(mergeDescendants = true) { }, Arrangement.spacedBy(14.dp), Alignment.CenterVertically) {
        Box(Modifier.size(62.dp).background(Brush.verticalGradient(listOf(Color(0xFFFBF8F2), Color(0xFFEBE4D8))), Squircle(14.dp)), Alignment.Center) {
            Image(painterResource(R.drawable.launch_receipt), null, Modifier.size(52.dp))
        }
        Column {
            Label(t("订阅管家", "SubKeeper"), Type.title3)
            Label(t("版本 ${BuildConfig.VERSION_NAME}，$count 个订阅", "Version ${BuildConfig.VERSION_NAME}, $count ${if (count == 1) "subscription" else "subscriptions"}"), Type.subhead, color = palette.secondary)
            Label(t("所有数据只保存在这台设备上", "All data stays on this device"), Type.subhead, color = palette.secondary, shrinksTo = 0.8f)
        }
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
            s.name, "%.2f".format(Locale.US, s.price), s.currencyCode, s.cycle.title,
            s.nextPaymentDate()?.format(DateTimeFormatter.ISO_LOCAL_DATE) ?: "",
            "%.2f".format(Locale.US, s.monthlyCost(base)), s.categoryValue.title, s.paymentMethod, status, s.notes,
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

/** One level below the settings, so it doesn't crowd the main list. */
@Composable
fun ThemeColorPage() {
    val pages = LocalPages.current
    val overlays = LocalOverlays.current
    val palette = AppTheme.palette
    SheetPage(t("主题色", "Theme color"), leading = { CircleButton(Glyphs.back, t("返回", "Back"), glyph = 18.dp) { pages.pop() } }) { insets ->
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(insets).padding(top = 12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Column(Modifier.widthIn(max = 560.dp)) {
                FormSection {
                    AppTheme.accentPresets.forEachIndexed { index, preset ->
                        FormRow(isFirst = index == 0, inset = 52.dp, onClick = { Settings.updateTheme(preset.hex) }) {
                            Box(Modifier.size(22.dp).background(colorFromHex(preset.hex), CircleShape))
                            RowTitle(preset.title)
                            if (preset.hex.equals(Settings.themeHex, true)) Symbol(Glyphs.check, palette.accent, 19.dp)
                        }
                    }
                }
                FormSection(footer = t("按钮、图表和选中的项目都用这个颜色。", "Buttons, charts and selections use this color.")) {
                    FormRow(isFirst = true, onClick = {
                        overlays.panel(t("自定义颜色", "Custom color")) { close -> ColorPanel(Settings.themeHex) { Settings.updateTheme(it); close() } }
                    }) { RowTitle(t("自定义颜色", "Custom color")); ColorWell(colorFromHex(Settings.themeHex)) }
                    if (!Settings.themeHex.equals(Settings.DEFAULT_ACCENT, true)) FormRow(onClick = { Settings.updateTheme(Settings.DEFAULT_ACCENT) }) {
                        RowTitle(t("恢复默认颜色", "Restore default color"), palette.accent)
                    }
                }
            }
        }
    }
}
