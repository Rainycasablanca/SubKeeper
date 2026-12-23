package com.subkeeper.app.ui

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.UnfoldMore
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.subkeeper.app.ui.glass.GlassMenuItem
import com.subkeeper.app.ui.glass.GlassTextButton
import com.subkeeper.app.ui.glass.LiquidSegmented
import com.subkeeper.app.ui.glass.LocalGlassMenu
import com.subkeeper.app.ui.glass.menuAnchor
import com.subkeeper.app.ui.glass.rememberMenuAnchor
import com.subkeeper.app.data.BillingCycle
import com.subkeeper.app.data.BillingUnit
import com.subkeeper.app.data.Category
import com.subkeeper.app.data.Currencies
import com.subkeeper.app.data.ServiceTemplate
import com.subkeeper.app.data.Settings
import com.subkeeper.app.data.Subscription
import com.subkeeper.app.data.SubscriptionStore
import com.subkeeper.app.data.Templates
import com.subkeeper.app.util.DateText
import com.subkeeper.app.util.L10n.t
import com.subkeeper.app.util.Money
import com.subkeeper.app.util.colorFromHex
import com.subkeeper.app.util.toHex
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

/** Editable copy of a subscription used by the editor. */
class Draft(val existingId: String?) {
    var name by mutableStateOf("")
    var priceText by mutableStateOf("")
    var currency by mutableStateOf(Settings.baseCurrency)
    var unit by mutableStateOf(BillingUnit.MONTH)
    var count by mutableIntStateOf(1)
    var startDate by mutableStateOf(LocalDate.now())
    var category by mutableStateOf(Category.OTHER)
    var icon by mutableStateOf("creditcard.fill")
    var colorHex by mutableStateOf("#6366F1")
    var paymentMethod by mutableStateOf("")
    var notes by mutableStateOf("")
    var url by mutableStateOf("")
    var isPaused by mutableStateOf(false)
    var isTrial by mutableStateOf(false)
    var reminderEnabled by mutableStateOf(true)
    var reminderDays by mutableIntStateOf(Settings.defaultReminderDays)

    val cycle get() = BillingCycle(unit, count)
    val price: Double? get() = priceText.replace(",", ".").trim().toDoubleOrNull()
    val trimmedName get() = name.trim()
    val isValid get() = (price ?: -1.0) >= 0 && trimmedName.isNotEmpty()
    val nextPayment: LocalDate get() = cycle.nextDate(LocalDate.now(), startDate)

    fun toSubscription(base: Subscription?): Subscription = (base ?: Subscription()).copy(
        name = trimmedName, price = price ?: 0.0, currencyCode = currency, cycleUnit = unit.raw, cycleCount = count,
        startDate = startDate.toString(), category = category.raw, icon = icon, colorHex = colorHex,
        paymentMethod = paymentMethod.trim(), notes = notes.trim(), urlString = url.trim(),
        isPaused = isPaused, isTrial = isTrial, reminderEnabled = reminderEnabled, reminderDaysBefore = reminderDays,
    )

    companion object {
        private fun priceString(p: Double) = if (Math.rint(p) == p) p.toLong().toString() else "%.2f".format(java.util.Locale.US, p)

        fun from(template: ServiceTemplate) = Draft(null).apply {
            name = template.name; priceText = priceString(template.price); currency = template.currency
            unit = BillingUnit.from(template.unit); count = template.count; category = template.categoryValue
            icon = template.icon; colorHex = template.color; url = template.url
        }

        fun from(s: Subscription) = Draft(s.id).apply {
            name = s.name; priceText = priceString(s.price); currency = s.currencyCode; unit = s.cycle.unit; count = s.cycleCount
            startDate = s.start; category = s.categoryValue; icon = s.icon; colorHex = s.colorHex; paymentMethod = s.paymentMethod
            notes = s.notes; url = s.urlString; isPaused = s.isPaused; isTrial = s.isTrial; reminderEnabled = s.reminderEnabled
            reminderDays = s.reminderDaysBefore
        }
    }
}

/** Keeps the draft alive while the editor pushes the icon picker. */
object EditorSession {
    var draft: Draft? = null
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditorScreen(existingId: String?) {
    val nav = LocalNav.current
    val existing = existingId?.let { SubscriptionStore.get(it) }
    val draft = EditorSession.draft?.takeIf { it.existingId == existingId }
        ?: (existing?.let { Draft.from(it) } ?: Draft(null)).also { EditorSession.draft = it }
    var datePicker by remember { mutableStateOf(false) }
    var colorPicker by remember { mutableStateOf(false) }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {}

    fun save() {
        SubscriptionStore.upsert(draft.toSubscription(existing))
        EditorSession.draft = null
        if (draft.reminderEnabled && !draft.isPaused && Build.VERSION.SDK_INT >= 33) {
            permission.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
        if (existing != null) nav.popBackStack() else nav.popBackStack(Routes.MAIN, inclusive = false)
    }

    val close = { EditorSession.draft = null; nav.popBackStack(); Unit }
    GlassPage(
        if (existing == null) t("新增订阅", "New subscription") else t("编辑订阅", "Edit subscription"),
        leading = { if (existing != null) GlassTextButton(t("取消", "Cancel"), onClick = close) else BackButton(close) },
        actions = { GlassTextButton(t("保存", "Save"), prominent = true, enabled = draft.isValid, onClick = ::save) },
    ) { insets ->
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(insets).padding(top = 8.dp)) {
            Preview(draft)
            FormSection(t("基本信息", "Details")) {
                FieldRow(draft.name, t("名称，例如 Netflix", "Name, e.g. Netflix")) { draft.name = it }
                FieldRow(draft.priceText, t("价格", "Price"), KeyboardType.Decimal) { draft.priceText = it }
                PickerRow(t("币种", "Currency"), draft.currency, Currencies.codes, { "$it · ${Currencies.name(it)}" }) { draft.currency = it }
                PickerRow(t("类别", "Category"), draft.category, Category.entries, { it.title }, divider = false) { draft.category = it }
            }
            FormSection(
                t("账单周期", "Billing cycle"),
                if (!draft.isPaused) t(
                    "下次扣费：${DateText.full(draft.nextPayment)}（${DateText.relative(draft.nextPayment)}）",
                    "Next payment: ${DateText.full(draft.nextPayment)} (${DateText.relative(draft.nextPayment)})",
                ) else null,
            ) {
                Box(Modifier.padding(horizontal = 16.dp, vertical = 10.dp)) {
                    LiquidSegmented(BillingUnit.entries, draft.unit, { it.shortName }) { draft.unit = it }
                }
                Divider(16.dp, 16.dp)
                FormRow {
                    Text(t("扣费频率", "Frequency"), fontSize = 17.sp, color = AppTheme.palette.label)
                    Spacer(Modifier.weight(1f))
                    Text(draft.cycle.title, fontSize = 17.sp, color = AppTheme.palette.secondary)
                    Spacer(Modifier.width(10.dp))
                    Stepper(draft.count, 1..36) { draft.count = it }
                }
                ToggleRow(t("免费试用中", "Free trial"), draft.isTrial) { draft.isTrial = it }
                LabeledRow(
                    if (draft.isTrial) t("试用结束日", "Trial ends") else t("首次扣费日", "First payment"),
                    DateText.full(draft.startDate), divider = false,
                ) { datePicker = true }
            }
            FormSection(t("外观", "Appearance")) {
                FormRow(onClick = { nav.navigate(Routes.ICON) }) {
                    Text(t("图标", "Icon"), fontSize = 17.sp, color = AppTheme.palette.label)
                    Spacer(Modifier.weight(1f))
                    IconTile(draft.icon, draft.colorHex, 30.dp)
                    Icon(Icons.Filled.ChevronRight, null, tint = AppTheme.palette.tertiary)
                }
                Row(Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 10.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    AppTheme.swatches.forEach { hex ->
                        Box(
                            Modifier.size(30.dp).clip(CircleShape).background(colorFromHex(hex)).clickable { draft.colorHex = hex },
                            contentAlignment = Alignment.Center,
                        ) { if (hex.equals(draft.colorHex, true)) Icon(Icons.Filled.Check, null, tint = Color.White, modifier = Modifier.size(16.dp)) }
                    }
                }
                Divider(16.dp, 16.dp)
                FormRow(onClick = { colorPicker = true }, divider = false) {
                    Text(t("自定义颜色", "Custom color"), fontSize = 17.sp, color = AppTheme.palette.label)
                    Spacer(Modifier.weight(1f))
                    Box(Modifier.size(26.dp).clip(CircleShape).background(Brush.sweepGradient(listOf(Color.Red, Color.Yellow, Color.Green, Color.Cyan, Color.Blue, Color.Magenta, Color.Red))))
                }
            }
            FormSection(t("提醒", "Reminder")) {
                ToggleRow(t("扣费前提醒我", "Remind me before billing"), draft.reminderEnabled, divider = draft.reminderEnabled) { draft.reminderEnabled = it }
                if (draft.reminderEnabled) {
                    PickerRow(t("提醒时间", "When"), draft.reminderDays, Settings.reminderDayOptions, { Settings.reminderDayTitle(it) }, divider = false) { draft.reminderDays = it }
                }
            }
            FormSection(t("更多", "More")) {
                PaymentMethodRow(draft)
                FieldRow(draft.url, t("管理/取消订阅的网址", "Manage or cancel URL"), KeyboardType.Uri) { draft.url = it }
                FieldRow(draft.notes, t("备注", "Notes"), singleLine = false, divider = false) { draft.notes = it }
            }
            if (existing != null) {
                FormSection(footer = t("暂停后不再计入支出统计，也不会发送提醒。", "Paused subscriptions are left out of totals and reminders.")) {
                    ToggleRow(t("暂停这个订阅", "Pause this subscription"), draft.isPaused, divider = false) { draft.isPaused = it }
                }
            }
        }
    }

    if (datePicker) {
        val state = rememberDatePickerState(initialSelectedDateMillis = draft.startDate.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli())
        DatePickerDialog(
            onDismissRequest = { datePicker = false },
            confirmButton = {
                TextButton(onClick = {
                    state.selectedDateMillis?.let { draft.startDate = Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate() }
                    datePicker = false
                }) { Text(t("完成", "Done")) }
            },
            dismissButton = { TextButton(onClick = { datePicker = false }) { Text(t("取消", "Cancel")) } },
        ) { DatePicker(state) }
    }
    if (colorPicker) {
        ColorPickerDialog(draft.colorHex, onDismiss = { colorPicker = false }) { draft.colorHex = it; colorPicker = false }
    }
}

@Composable
private fun Preview(draft: Draft) {
    val color = colorFromHex(draft.colorHex)
    Row(
        Modifier.padding(start = 16.dp, end = 16.dp, bottom = 24.dp).fillMaxWidth().clip(RoundedCornerShape(22.dp))
            .background(Brush.linearGradient(listOf(color.copy(0.18f), AppTheme.palette.card))).padding(16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconTile(draft.icon, draft.colorHex, 56.dp)
        Spacer(Modifier.width(14.dp))
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                draft.trimmedName.ifEmpty { t("订阅名称", "Subscription name") }, fontSize = 17.sp, fontWeight = FontWeight.SemiBold,
                color = if (draft.trimmedName.isEmpty()) AppTheme.palette.secondary else AppTheme.palette.label,
            )
            Row(verticalAlignment = Alignment.Bottom) {
                Text(Money.format(draft.price ?: 0.0, draft.currency), fontSize = 20.sp, fontWeight = FontWeight.Bold, color = AppTheme.palette.label)
                Text(draft.cycle.suffix, fontSize = 12.sp, color = AppTheme.palette.secondary, modifier = Modifier.padding(bottom = 3.dp))
            }
        }
    }
}

@Composable
fun FieldRow(
    value: String,
    placeholder: String,
    keyboard: KeyboardType = KeyboardType.Text,
    singleLine: Boolean = true,
    divider: Boolean = true,
    trailing: @Composable () -> Unit = {},
    onChange: (String) -> Unit,
) {
    FormRow(divider = divider) {
        Box(Modifier.weight(1f).padding(vertical = 4.dp)) {
            if (value.isEmpty()) Text(placeholder, color = AppTheme.palette.tertiary, fontSize = 17.sp)
            BasicTextField(
                value, onChange, singleLine = singleLine, maxLines = if (singleLine) 1 else 6,
                textStyle = TextStyle(color = AppTheme.palette.label, fontSize = 17.sp),
                cursorBrush = SolidColor(AppTheme.accent),
                keyboardOptions = KeyboardOptions(
                    keyboardType = keyboard,
                    capitalization = if (keyboard == KeyboardType.Uri) KeyboardCapitalization.None else KeyboardCapitalization.Sentences,
                    autoCorrectEnabled = keyboard != KeyboardType.Uri,
                ),
                modifier = Modifier.fillMaxWidth(),
            )
        }
        trailing()
    }
}

@Composable
private fun PaymentMethodRow(draft: Draft) {
    val menu = LocalGlassMenu.current
    val anchor = rememberMenuAnchor()
    FieldRow(draft.paymentMethod, t("付款方式", "Payment method"), trailing = {
        Icon(
            Icons.Filled.UnfoldMore, t("选择常用付款方式", "Choose a payment method"), tint = AppTheme.accent,
            modifier = Modifier.menuAnchor(anchor).clip(CircleShape).clickable {
                menu.open(anchor.bounds, AppTheme.paymentMethods.map { m -> GlassMenuItem(m, checked = m == draft.paymentMethod) { draft.paymentMethod = m } })
            }.padding(4.dp),
        )
    }) { draft.paymentMethod = it }
}

@Composable
private fun Stepper(value: Int, range: IntRange, onChange: (Int) -> Unit) {
    Row(Modifier.clip(CircleShape).background(AppTheme.palette.fill), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.clickable(enabled = value > range.first) { onChange(value - 1) }.padding(horizontal = 12.dp, vertical = 6.dp)) {
            Icon(Icons.Filled.Remove, null, tint = if (value > range.first) AppTheme.palette.label else AppTheme.palette.tertiary, modifier = Modifier.size(18.dp))
        }
        Box(Modifier.width(1.dp).height(18.dp).background(AppTheme.palette.separator))
        Box(Modifier.clickable(enabled = value < range.last) { onChange(value + 1) }.padding(horizontal = 12.dp, vertical = 6.dp)) {
            Icon(Icons.Filled.Add, null, tint = if (value < range.last) AppTheme.palette.label else AppTheme.palette.tertiary, modifier = Modifier.size(18.dp))
        }
    }
}

/** Hue / saturation / brightness picker standing in for the iOS system color picker. */
@Composable
fun ColorPickerDialog(initialHex: String, onDismiss: () -> Unit, onPick: (String) -> Unit) {
    val hsv = remember {
        FloatArray(3).also { android.graphics.Color.colorToHSV(colorFromHex(initialHex).toArgb(), it) }
    }
    var hue by remember { mutableFloatStateOf(hsv[0]) }
    var sat by remember { mutableFloatStateOf(hsv[1]) }
    var value by remember { mutableFloatStateOf(hsv[2]) }
    val color = Color(android.graphics.Color.HSVToColor(floatArrayOf(hue, sat, value)))
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = AppTheme.palette.card,
        title = { Text(t("自定义颜色", "Custom color")) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Box(Modifier.fillMaxWidth().height(56.dp).clip(RoundedCornerShape(14.dp)).background(color))
                ColorSlider(t("色相", "Hue"), hue, 0f..360f) { hue = it }
                ColorSlider(t("饱和度", "Saturation"), sat, 0f..1f) { sat = it }
                ColorSlider(t("亮度", "Brightness"), value, 0f..1f) { value = it }
                Text(color.toHex(), fontSize = 13.sp, color = AppTheme.palette.secondary)
            }
        },
        confirmButton = { TextButton(onClick = { onPick(color.toHex()) }) { Text(t("使用", "Use")) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(t("取消", "Cancel")) } },
    )
}

@Composable
private fun ColorSlider(title: String, value: Float, range: ClosedFloatingPointRange<Float>, onChange: (Float) -> Unit) {
    Column {
        Text(title, fontSize = 13.sp, color = AppTheme.palette.secondary)
        Slider(value, onChange, valueRange = range, colors = SliderDefaults.colors(thumbColor = AppTheme.accent, activeTrackColor = AppTheme.accent))
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun IconPickerScreen() {
    val nav = LocalNav.current
    val draft = EditorSession.draft
    if (draft == null) { Box(Modifier.fillMaxSize().background(AppTheme.palette.groupedBackground)); return }
    var monogram by remember { mutableStateOf(if (!isSymbol(draft.icon) && !draft.icon.startsWith("logo:") && !draft.icon.startsWith("card:")) draft.icon else "") }
    fun pick(icon: String) { draft.icon = icon; nav.popBackStack() }

    GlassPage(t("选择图标", "Choose icon"), leading = { BackButton { nav.popBackStack() } }) { insets ->
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(insets).padding(horizontal = 16.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(20.dp)) {
            CardBox {
                Text(t("文字图标", "Text icon"), fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = AppTheme.palette.secondary)
                Gap(10.dp)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconTile(monogram.ifEmpty { "?" }, draft.colorHex, 44.dp)
                    Spacer(Modifier.width(12.dp))
                    Box(Modifier.weight(1f).clip(RoundedCornerShape(8.dp)).border(1.dp, AppTheme.palette.separator, RoundedCornerShape(8.dp)).padding(10.dp)) {
                        if (monogram.isEmpty()) Text(t("输入 1–2 个字，例如 N、爱", "1–2 characters, e.g. N"), color = AppTheme.palette.tertiary, fontSize = 15.sp)
                        BasicTextField(
                            monogram, { monogram = it.take(2) }, singleLine = true,
                            textStyle = TextStyle(color = AppTheme.palette.label, fontSize = 15.sp), cursorBrush = SolidColor(AppTheme.accent),
                        )
                    }
                    Spacer(Modifier.width(12.dp))
                    BarButton(t("使用", "Use"), enabled = monogram.isNotBlank(), bold = true) { pick(monogram) }
                }
            }
            IconGrid(t("品牌图标", "Brand icons"), Templates.brandIcons, draft, ::pick)
            IconGrid(t("符号图标", "Symbol icons"), AppTheme.symbols, draft, ::pick)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun IconGrid(title: String, icons: List<String>, draft: Draft, onPick: (String) -> Unit) {
    CardBox {
        Text(title, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = AppTheme.palette.secondary)
        Gap(12.dp)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            icons.forEach { icon ->
                val selected = icon == draft.icon
                Box(
                    Modifier.size(60.dp).clip(RoundedCornerShape(18.dp))
                        .then(if (selected) Modifier.border(3.dp, AppTheme.accent, RoundedCornerShape(18.dp)) else Modifier)
                        .clickable { onPick(icon) },
                    contentAlignment = Alignment.Center,
                ) { IconTile(icon, draft.colorHex, 48.dp) }
            }
        }
    }
}
