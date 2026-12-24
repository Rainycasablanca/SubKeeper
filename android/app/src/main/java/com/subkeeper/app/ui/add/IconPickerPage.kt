package com.subkeeper.app.ui.add

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.subkeeper.app.data.Templates
import com.subkeeper.app.ui.AppTheme
import com.subkeeper.app.ui.CardArt
import com.subkeeper.app.ui.Glyphs
import com.subkeeper.app.ui.IconTile
import com.subkeeper.app.ui.Label
import com.subkeeper.app.ui.LocalPages
import com.subkeeper.app.ui.PlainField
import com.subkeeper.app.ui.SheetPage
import com.subkeeper.app.ui.Squircle
import com.subkeeper.app.ui.Type
import com.subkeeper.app.ui.glass.CircleButton
import com.subkeeper.app.ui.isSymbol
import com.subkeeper.app.ui.pressable
import com.subkeeper.app.ui.tile
import com.subkeeper.app.util.L10n.t

/** [faces] holds the picture of the card this is about, if it is one, so there is a way back after trying another icon. */
@Composable
fun IconPickerPage(draft: Draft, faces: List<String>) {
    val pages = LocalPages.current
    val palette = AppTheme.palette
    var monogram by remember { mutableStateOf(draft.icon.takeIf { !isSymbol(it) && ":" !in it }.orEmpty()) }
    fun choose(icon: String) { draft.icon = icon; pages.pop() }
    fun useMonogram() { if (monogram.isNotBlank()) choose(monogram.trim()) }

    SheetPage(t("选择图标", "Choose icon"), leading = { CircleButton(Glyphs.back, t("返回", "Back"), glyph = 18.dp) { pages.pop() } }) { insets ->
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(insets).padding(top = 10.dp), Arrangement.spacedBy(28.dp), Alignment.CenterHorizontally) {
            if (faces.isNotEmpty()) Block(t("卡面", "Card")) {
                Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    for (face in faces) Box(Modifier.pressable(t("卡面", "Card")) { choose(face) }.semantics { selected = face == draft.icon }) {
                        CardArt(face, 128.dp)
                        if (face == draft.icon) Box(Modifier.align(Alignment.Center).requiredSize(138.dp, 128.dp / CardArt.ASPECT + 10.dp).border(3.dp, palette.accent, Squircle(11.dp)))
                    }
                }
            }
            Block(t("文字", "Text")) {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    IconTile(monogram.ifBlank { "Aa" }, draft.colorHex, 52.dp)
                    Box(Modifier.weight(1f).height(44.dp).background(palette.fill, CircleShape).padding(horizontal = 16.dp), Alignment.CenterStart) {
                        PlainField(monogram, t("一两个字，例如 N、爱", "One or two characters, e.g. N"), Modifier.fillMaxWidth(), action = ImeAction.Done, onDone = ::useMonogram) { monogram = it.take(2) }
                    }
                    Box(Modifier.pressable(enabled = monogram.isNotBlank(), onClick = ::useMonogram).height(44.dp).padding(horizontal = 4.dp), Alignment.Center) {
                        Label(t("使用", "Use"), Type.headline, color = if (monogram.isBlank()) palette.tertiary else palette.accent)
                    }
                }
            }
            Block(t("品牌", "Brands")) { IconGrid(Templates.brandIcons, draft, ::choose) }
            Block(t("符号", "Symbols")) { IconGrid(AppTheme.symbols, draft, ::choose) }
        }
    }
}

@Composable
private fun Block(title: String, content: @Composable () -> Unit) {
    Column(Modifier.widthIn(max = 640.dp).padding(horizontal = 18.dp), Arrangement.spacedBy(12.dp)) {
        Label(title, Type.title3, Modifier.padding(horizontal = 4.dp).semantics { heading() })
        Box(Modifier.fillMaxWidth().tile().padding(18.dp)) { content() }
    }
}

@Composable
private fun IconGrid(icons: List<String>, draft: Draft, choose: (String) -> Unit) {
    val size: Dp = 52.dp
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val columns = ((maxWidth + 14.dp) / (size + 14.dp)).toInt().coerceAtLeast(1)
        Column(verticalArrangement = Arrangement.spacedBy(18.dp)) {
            for (row in icons.chunked(columns)) Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) {
                for (icon in row) Box(Modifier.pressable(icon.substringAfter(":")) { choose(icon) }.semantics { selected = icon == draft.icon }) {
                    IconTile(icon, draft.colorHex, size, patient = true)
                    if (icon == draft.icon) Box(Modifier.align(Alignment.Center).requiredSize(size + 10.dp).border(3.dp, AppTheme.palette.accent, Squircle(size * 0.226f + 5.dp)))
                }
                repeat(columns - row.size) { Box(Modifier.size(size)) }
            }
        }
    }
}
