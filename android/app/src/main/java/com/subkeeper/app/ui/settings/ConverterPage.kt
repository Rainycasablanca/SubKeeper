package com.subkeeper.app.ui.settings

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import com.subkeeper.app.data.Currencies
import com.subkeeper.app.data.Rates
import com.subkeeper.app.data.Settings
import com.subkeeper.app.ui.AmountDisplay
import com.subkeeper.app.ui.AppTheme
import com.subkeeper.app.ui.Glyphs
import com.subkeeper.app.ui.Hairline
import com.subkeeper.app.ui.Label
import com.subkeeper.app.ui.LocalPages
import com.subkeeper.app.ui.Motion
import com.subkeeper.app.ui.PlainField
import com.subkeeper.app.ui.SheetPage
import com.subkeeper.app.ui.Symbol
import com.subkeeper.app.ui.Type
import com.subkeeper.app.ui.glass.CircleButton
import com.subkeeper.app.ui.glass.GlassMenuItem
import com.subkeeper.app.ui.glass.LocalBackdrop
import com.subkeeper.app.ui.glass.LocalOverlays
import com.subkeeper.app.ui.glass.menu
import com.subkeeper.app.ui.glass.menuAnchor
import com.subkeeper.app.ui.glass.rememberMenuAnchor
import com.subkeeper.app.ui.pressable
import com.subkeeper.app.ui.tabular
import com.subkeeper.app.ui.tile
import com.subkeeper.app.util.L10n.t
import com.subkeeper.app.util.Money
import kotlinx.coroutines.launch

/** Two amounts, one above the other. The upper one can be typed, the lower one follows. */
@Composable
fun ConverterPage() {
    val pages = LocalPages.current
    val palette = AppTheme.palette
    val haptics = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    @Suppress("UNUSED_VARIABLE") val rates = Rates.revision
    var text by rememberSaveable { mutableStateOf("100") }
    var to by rememberSaveable { mutableStateOf(Settings.baseCurrency) }
    var from by rememberSaveable { mutableStateOf(if (to == "USD") "EUR" else "USD") }
    var swaps by remember { mutableIntStateOf(0) }
    val amount = text.replace(",", ".").toDoubleOrNull() ?: 0.0
    val turn by animateFloatAsState(swaps * 180f, Motion.flow(), label = "swap")

    SheetPage(
        t("汇率换算", "Currency Converter"),
        leading = { CircleButton(Glyphs.back, t("返回", "Back"), glyph = 18.dp) { pages.pop() } },
        actions = {
            val spin by animateFloatAsState(if (Rates.isRefreshing) 360f else 0f, if (Rates.isRefreshing) tween(900) else snap(), label = "spin")
            CircleButton(Glyphs.refresh, t("更新汇率", "Update rates"), turn = spin, tint = palette.accent) { scope.launch { Rates.refresh() } }
        },
    ) { insets ->
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(insets).padding(horizontal = 18.dp, vertical = 12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Column(Modifier.widthIn(max = 560.dp), Arrangement.spacedBy(16.dp)) {
                Column(Modifier.fillMaxWidth().tile()) {
                    Column(Modifier.padding(start = 20.dp, end = 20.dp, top = 10.dp, bottom = 16.dp)) {
                        CurrencyMenu(t("从", "From"), from) { from = it }
                        Row(Modifier.height(66.dp), verticalAlignment = Alignment.CenterVertically) {
                            Label(Money.symbol(from).trim(), Type.style(31f, 600, 38f), Modifier.alignByBaseline().padding(end = 3.dp))
                            PlainField(
                                text, "0", Modifier.weight(1f).alignByBaseline(), Type.style(54f, 600, 64f, -0.03f), keyboard = KeyboardType.Decimal, action = ImeAction.Done,
                                label = t("金额", "Amount"),
                            ) { value -> text = value.filter { it.isDigit() || it == '.' || it == ',' }.take(12) }
                        }
                    }
                    Box(Modifier.fillMaxWidth(), Alignment.CenterEnd) {
                        Hairline(20.dp, 20.dp)
                        // Lies on the white tile, so there is nothing to see through.
                        CompositionLocalProvider(LocalBackdrop provides null) {
                            Box(Modifier.padding(end = 20.dp).onLine()) {
                                CircleButton(Glyphs.sort, t("互换币种", "Swap currencies"), turn = turn) {
                                    haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
                                    val old = from; from = to; to = old; swaps++
                                }
                            }
                        }
                    }
                    Column(Modifier.padding(start = 20.dp, end = 20.dp, top = 10.dp, bottom = 16.dp)) {
                        CurrencyMenu(t("到", "To"), to) { to = it }
                        Box(Modifier.height(66.dp), Alignment.CenterStart) { AmountDisplay(Rates.convert(amount, from, to), to, 54f) }
                    }
                }
                Column(Modifier.padding(horizontal = 4.dp), Arrangement.spacedBy(4.dp)) {
                    Rates.unitRate(from, to)?.let { Label("1 $from = ${Money.number(it, 2, 4)} $to", Type.headline.tabular) }
                    Label(Rates.lastError ?: Rates.sourceSummary, Type.subhead, color = palette.secondary, lines = 3)
                    Label(t("实际扣款以账单为准。", "Your statement is what counts."), Type.subhead, color = palette.secondary, lines = 2)
                }
            }
        }
    }
}

/** Sits on a line of no height, half above and half below it. */
private fun Modifier.onLine() = layout { measurable, constraints ->
    val button = measurable.measure(constraints.copy(minHeight = 0, maxHeight = Constraints.Infinity))
    layout(button.width, 0) { button.place(0, -button.height / 2) }
}

@Composable
private fun CurrencyMenu(title: String, code: String, onSelect: (String) -> Unit) {
    val overlays = LocalOverlays.current
    val anchor = rememberMenuAnchor()
    Row(
        Modifier.menuAnchor(anchor).pressable("$title ${Currencies.name(code)}", shrink = 0.95f) {
            overlays.menu(anchor, Currencies.codes.map { c -> GlassMenuItem(Currencies.name(c), checked = c == code) { onSelect(c) } })
        }.height(44.dp),
        Arrangement.spacedBy(5.dp), Alignment.CenterVertically,
    ) {
        Label(Currencies.name(code), Type.calloutMedium, color = AppTheme.palette.secondary)
        Symbol(Glyphs.upDown, AppTheme.palette.secondary, 13.dp)
    }
}
