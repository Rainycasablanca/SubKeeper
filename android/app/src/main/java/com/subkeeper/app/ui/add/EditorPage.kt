package com.subkeeper.app.ui.add

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.subkeeper.app.data.BillingUnit
import com.subkeeper.app.data.Category
import com.subkeeper.app.data.Currencies
import com.subkeeper.app.data.Settings
import com.subkeeper.app.data.Subscription
import com.subkeeper.app.data.SubscriptionStore
import com.subkeeper.app.data.Templates
import com.subkeeper.app.ui.AmountDisplay
import com.subkeeper.app.ui.AppTheme
import com.subkeeper.app.ui.CardArt
import com.subkeeper.app.ui.Chevron
import com.subkeeper.app.ui.Choice
import com.subkeeper.app.ui.FieldRow
import com.subkeeper.app.ui.FormRow
import com.subkeeper.app.ui.FormSection
import com.subkeeper.app.ui.Glyphs
import com.subkeeper.app.ui.Hairline
import com.subkeeper.app.ui.IconTile
import com.subkeeper.app.ui.Label
import com.subkeeper.app.ui.LocalPages
import com.subkeeper.app.ui.Motion
import com.subkeeper.app.ui.PlainField
import com.subkeeper.app.ui.PrimaryButton
import com.subkeeper.app.ui.RowTitle
import com.subkeeper.app.ui.SheetPage
import com.subkeeper.app.ui.Stepper
import com.subkeeper.app.ui.Symbol
import com.subkeeper.app.ui.ToggleRow
import com.subkeeper.app.ui.Type
import com.subkeeper.app.ui.Unfolding
import com.subkeeper.app.ui.glass.CapsuleButton
import com.subkeeper.app.ui.glass.CircleButton
import com.subkeeper.app.ui.glass.GlassMenuItem
import com.subkeeper.app.ui.glass.LiquidSegmented
import com.subkeeper.app.ui.glass.LocalOverlays
import com.subkeeper.app.ui.glass.menu
import com.subkeeper.app.ui.glass.menuAnchor
import com.subkeeper.app.ui.glass.rememberMenuAnchor
import com.subkeeper.app.ui.pressable
import com.subkeeper.app.ui.tabular
import com.subkeeper.app.util.DateText
import com.subkeeper.app.util.L10n.t
import com.subkeeper.app.util.colorFromHex
import kotlinx.coroutines.delay
import java.time.LocalDate

/** Everything about one subscription. A new one ends with a large button, an existing one is saved at the top. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun EditorPage(draft: Draft, existing: Subscription?, cancel: () -> Unit, onFinish: (Subscription) -> Unit) {
    val palette = AppTheme.palette
    val overlays = LocalOverlays.current
    val pages = LocalPages.current
    val focus = LocalFocusManager.current
    val today = LocalDate.now()
    val nameField = remember { FocusRequester() }
    val isTyping = androidx.compose.foundation.layout.WindowInsets.isImeVisible

    fun save() {
        focus.clearFocus()
        val saved = draft.toSubscription(existing?.let { SubscriptionStore.get(it.id) } ?: existing)
        SubscriptionStore.upsert(saved)
        onFinish(saved)
    }

    LaunchedEffect(Unit) {
        if (draft.name.isNotEmpty() || existing != null) return@LaunchedEffect
        // The keyboard comes up once the page has arrived.
        delay(380)
        runCatching { nameField.requestFocus() }
    }

    SheetPage(
        if (existing == null) t("添加订阅", "New subscription") else t("编辑订阅", "Edit subscription"),
        leading = {
            if (existing != null) CapsuleButton(t("取消", "Cancel"), color = palette.accent, onClick = cancel)
            else CircleButton(Glyphs.back, t("返回", "Back"), glyph = 18.dp) { focus.clearFocus(); cancel() }
        },
        actions = { if (existing != null) CapsuleButton(t("保存", "Save"), color = palette.accent, bold = true, enabled = draft.isValid, onClick = ::save) },
        footer = if (existing != null || isTyping) null else ({ PrimaryButton(t("添加", "Add"), enabled = draft.isValid, onClick = ::save) }),
    ) { insets ->
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(insets), horizontalAlignment = Alignment.CenterHorizontally) {
            Column(Modifier.widthIn(max = 560.dp)) {
                Preview(draft)
                FormSection {
                    FieldRow(t("名称", "Name"), draft.name, t("例如 Netflix", "e.g. Netflix"), isFirst = true, modifier = Modifier.focusRequester(nameField)) { draft.name = it; draft.adoptKnownLogo() }
                    FieldRow(t("价格", "Price"), draft.priceText, "0", keyboard = KeyboardType.Decimal) { text -> draft.priceText = text.filter { it.isDigit() || it == '.' || it == ',' } }
                    FormRow {
                        RowTitle(t("币种", "Currency"))
                        Choice(t("币种", "Currency"), draft.currency, Currencies.codes, Currencies::name) { draft.currency = it }
                    }
                    FormRow {
                        RowTitle(t("类别", "Category"))
                        Choice(t("类别", "Category"), draft.category, Category.entries, { it.title }) { draft.category = it }
                    }
                }
                val next = draft.nextPayment(today)
                FormSection(footer = if (draft.isPaused) null else t("下次扣费：${DateText.full(next)}（${DateText.relative(next, today)}）", "Next payment: ${DateText.full(next)} (${DateText.relative(next, today)})")) {
                    Box(Modifier.padding(horizontal = 18.dp, vertical = 12.dp)) { LiquidSegmented(BillingUnit.entries, draft.unit, { it.shortName }) { draft.unit = it } }
                    FormRow {
                        RowTitle(t("扣费频率", "Frequency"))
                        Label(draft.cycle.title, Type.body, color = palette.secondary)
                        Stepper(draft.count, 1..36, t("扣费频率", "Frequency")) { draft.count = it }
                    }
                    ToggleRow(t("免费试用中", "Free trial"), draft.isTrial) { draft.isTrial = it }
                    val title = if (draft.isTrial) t("试用结束日", "Trial ends") else t("首次扣费日", "First payment")
                    fun pickDate() {
                        focus.clearFocus()
                        overlays.panel(title) { close -> DatePanel(draft.startDate, today) { draft.startDate = it; close() } }
                    }
                    FormRow(onClick = ::pickDate) {
                        RowTitle(title)
                        ValueCapsule(DateText.numeric(draft.startDate), title, ::pickDate)
                    }
                }
                FormSection {
                    ToggleRow(t("扣费前提醒我", "Remind me before billing"), draft.reminderEnabled, isFirst = true) { draft.reminderEnabled = it }
                    Unfolding(draft.reminderEnabled) {
                        FormRow {
                            RowTitle(t("提醒时间", "When"))
                            Choice(t("提醒时间", "When"), draft.reminderDays, Settings.reminderDayOptions, Settings::reminderDayTitle) { draft.reminderDays = it }
                        }
                    }
                }
                FormSection(t("外观", "Appearance")) {
                    FormRow(isFirst = true, onClick = {
                        focus.clearFocus()
                        val faces = listOfNotNull(existing?.icon, Templates.known(draft.name)?.icon, draft.icon).filter { it.startsWith("card:") }.distinct()
                        pages.push { IconPickerPage(draft, faces) }
                    }) {
                        RowTitle(t("图标", "Icon"))
                        IconTile(draft.icon, draft.colorHex, 30.dp)
                        Chevron()
                    }
                    Hairline()
                    Row(Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 18.dp, vertical = 14.dp), Arrangement.spacedBy(10.dp)) {
                        for (hex in AppTheme.swatches) {
                            val isChosen = hex.equals(draft.colorHex, true)
                            Box(
                                Modifier.pressable(t("颜色 $hex", "Color $hex"), shrink = 0.9f) { draft.colorHex = hex }.semantics { selected = isChosen }.size(30.dp).background(colorFromHex(hex), CircleShape),
                                Alignment.Center,
                            ) { if (isChosen) Symbol(Glyphs.check, Color.White, 15.dp) }
                        }
                    }
                    FormRow(onClick = {
                        focus.clearFocus()
                        overlays.panel(t("自定义颜色", "Custom color")) { close -> ColorPanel(draft.colorHex) { draft.colorHex = it; close() } }
                    }) {
                        RowTitle(t("自定义颜色", "Custom color"))
                        ColorWell(colorFromHex(draft.colorHex))
                    }
                }
                FormSection(t("更多", "More")) {
                    val anchor = rememberMenuAnchor()
                    FormRow(isFirst = true) {
                        PlainField(draft.paymentMethod, t("付款方式", "Payment method"), Modifier.weight(1f)) { draft.paymentMethod = it }
                        Box(
                            Modifier.menuAnchor(anchor).pressable(t("选择常用付款方式", "Choose a payment method"), shrink = 0.9f) {
                                focus.clearFocus()
                                overlays.menu(anchor, AppTheme.paymentMethods.map { m -> GlassMenuItem(m, checked = m == draft.paymentMethod) { draft.paymentMethod = m } })
                            }.size(38.dp), Alignment.CenterEnd,
                        ) { Symbol(Glyphs.upDown, palette.accent, 16.dp) }
                    }
                    FormRow { PlainField(draft.url, t("管理/取消订阅的网址", "Manage or cancel URL"), Modifier.weight(1f), keyboard = KeyboardType.Uri) { draft.url = it } }
                    FormRow { PlainField(draft.notes, t("备注", "Notes"), Modifier.weight(1f).padding(vertical = 6.dp), singleLine = false) { draft.notes = it } }
                }
                if (existing != null) FormSection(footer = t("暂停后不再计入支出统计，也不会发送提醒。", "Paused subscriptions are left out of totals and reminders.")) {
                    ToggleRow(t("暂停这个订阅", "Pause this subscription"), draft.isPaused, isFirst = true) { draft.isPaused = it }
                }
            }
        }
    }
}

/** The thing itself, its name and what it costs, updated while typing. */
@Composable
private fun Preview(draft: Draft) {
    val palette = AppTheme.palette
    val context = LocalContext.current
    Column(Modifier.fillMaxWidth().padding(horizontal = 24.dp).padding(bottom = 26.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        AnimatedContent(
            draft.icon, Modifier.padding(vertical = 22.dp),
            transitionSpec = { (scaleIn(Motion.pop(), 0.7f) + fadeIn(tween(160)) togetherWith scaleOut(tween(140), 0.8f) + fadeOut(tween(140))).using(SizeTransform(clip = false) { _, _ -> Motion.calm() }) }, label = "icon",
        ) { icon ->
            if (icon.startsWith("card:")) CardArt(icon, minOf(CardArt.displayWidth(context, icon), 220.dp), Modifier.padding(horizontal = 24.dp), shade = 0.2f, softness = 18.dp, drop = 12.dp)
            else Box(Modifier.padding(16.dp)) { IconTile(icon, draft.colorHex, 104.dp) }
        }
        val isNamed = draft.trimmedName.isNotEmpty()
        Label(if (isNamed) draft.trimmedName else t("订阅名称", "Subscription name"), Type.title2, color = if (isNamed) palette.label else palette.tertiary, lines = 2, align = TextAlign.Center)
        Row(Modifier.padding(top = 2.dp)) {
            AmountDisplay(draft.price ?: 0.0, draft.currency, 46f, Modifier.alignByBaseline())
            Label(draft.cycle.suffix, Type.style(20f, 500, 25f), Modifier.alignByBaseline().padding(start = 4.dp), palette.secondary)
        }
    }
}

/** A value on a gray capsule, for things that open a picker of their own. */
@Composable
fun ValueCapsule(text: String, title: String, onClick: () -> Unit) {
    val palette = AppTheme.palette
    Box(Modifier.pressable("$title, $text", shrink = 0.95f, onClick = onClick).height(36.dp).background(palette.fill, CircleShape).padding(horizontal = 13.dp), Alignment.Center) {
        Label(text, Type.body.tabular)
    }
}

/** The chosen color inside a ring of all others. */
@Composable
fun ColorWell(color: Color) {
    Box(Modifier.size(28.dp).border(3.dp, Brush.sweepGradient(rainbowRing), CircleShape), Alignment.Center) { Box(Modifier.size(18.dp).background(color, CircleShape)) }
}

private val rainbowRing = listOf(Color(0xFFFF5B5B), Color(0xFFFFC24B), Color(0xFF6BD96B), Color(0xFF4BC6E8), Color(0xFF6B7BFF), Color(0xFFE36BE0), Color(0xFFFF5B5B))
