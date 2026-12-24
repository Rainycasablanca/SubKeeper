package com.subkeeper.app.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.subkeeper.app.ui.glass.GlassMenuItem
import com.subkeeper.app.ui.glass.LiquidSwitch
import com.subkeeper.app.ui.glass.LocalOverlays
import com.subkeeper.app.ui.glass.menu
import com.subkeeper.app.ui.glass.menuAnchor
import com.subkeeper.app.ui.glass.rememberMenuAnchor

/** A group of settings: a white tile with a heading above and an explanation below. */
@Composable
fun FormSection(header: String? = null, footer: String? = null, content: @Composable ColumnScope.() -> Unit) {
    Column(Modifier.fillMaxWidth().padding(horizontal = 18.dp)) {
        if (header != null) Label(header, Type.headline, Modifier.padding(start = 4.dp, bottom = 10.dp).semantics { heading() })
        Column(Modifier.fillMaxWidth().tile(26.dp), content = content)
        if (footer != null) Label(footer, Type.footnote, Modifier.padding(start = 16.dp, end = 16.dp, top = 10.dp), AppTheme.palette.secondary, lines = 6)
        Spacer(Modifier.height(26.dp))
    }
}

/** A hairline between two rows. */
@Composable
fun Hairline(start: Dp = 18.dp, end: Dp = 18.dp) {
    Box(Modifier.fillMaxWidth().padding(start = start, end = end).height(0.6.dp).background(AppTheme.palette.separator))
}

@Composable
fun FormRow(isFirst: Boolean = false, inset: Dp = 18.dp, onClick: (() -> Unit)? = null, content: @Composable RowScope.() -> Unit) {
    if (!isFirst) Hairline(inset)
    Row(
        Modifier.fillMaxWidth().then(if (onClick != null) Modifier.pressable(shrink = 0.98f, onClick = onClick) else Modifier)
            .heightIn(min = 54.dp).padding(horizontal = 18.dp, vertical = 8.dp),
        Arrangement.spacedBy(12.dp), Alignment.CenterVertically, content,
    )
}

/** A row title with a small colored icon, the way the system's own settings do it. */
@Composable
fun SettingIcon(icon: ImageVector, color: Color) {
    Box(
        Modifier.size(30.dp).clip(Squircle(7.5.dp)).background(Brush.verticalGradient(listOf(lerp(color, Color.White, 0.2f), color))),
        Alignment.Center,
    ) { Symbol(icon, Color.White, 19.dp) }
}

@Composable
fun RowScope.RowTitle(title: String, color: Color = AppTheme.palette.label) = Label(title, Type.body, Modifier.weight(1f), color)

@Composable
fun Chevron() = Symbol(Glyphs.forward, AppTheme.palette.tertiary, 15.dp)

/** The current choice, in the accent color with two small arrows, opens a menu with the others. */
@Composable
fun <T> Choice(title: String, selection: T, options: List<T>, label: (T) -> String, short: (T) -> String = label, onSelect: (T) -> Unit) {
    val overlays = LocalOverlays.current
    val anchor = rememberMenuAnchor()
    Row(
        Modifier.menuAnchor(anchor).pressable("$title, ${short(selection)}", shrink = 0.95f) {
            overlays.menu(anchor, options.map { o -> GlassMenuItem(label(o), checked = o == selection) { onSelect(o) } })
        }.heightIn(min = 38.dp),
        Arrangement.spacedBy(4.dp), Alignment.CenterVertically,
    ) {
        Label(short(selection), Type.body, color = AppTheme.palette.accent)
        Symbol(Glyphs.upDown, AppTheme.palette.accent, 14.dp)
    }
}

@Composable
fun ToggleRow(title: String, checked: Boolean, isFirst: Boolean = false, onChange: (Boolean) -> Unit) {
    FormRow(isFirst) {
        RowTitle(title)
        LiquidSwitch(checked, title, onChange)
    }
}

/** A row that only exists sometimes. It unfolds and folds away. */
@Composable
fun ColumnScope.Unfolding(isShown: Boolean, content: @Composable ColumnScope.() -> Unit) {
    AnimatedVisibility(isShown, enter = expandVertically(Motion.calm()) + fadeIn(Motion.calm()), exit = shrinkVertically(Motion.calm()) + fadeOut(Motion.of(0.25f, 1f))) {
        Column(content = content)
    }
}

/** A text field without any frame. [placeholder] shows while it is empty. */
@Composable
fun PlainField(
    value: String, placeholder: String, modifier: Modifier = Modifier, style: TextStyle = Type.body, align: TextAlign = TextAlign.Start,
    keyboard: KeyboardType = KeyboardType.Text, singleLine: Boolean = true, action: ImeAction = ImeAction.Default, label: String = placeholder,
    onDone: (() -> Unit)? = null, onChange: (String) -> Unit,
) {
    val palette = AppTheme.palette
    val focus = LocalFocusManager.current
    val aligned = remember(style, align, palette) { style.copy(textAlign = align, color = palette.label) }
    BasicTextField(
        value, onChange, modifier.semantics { contentDescription = label }, textStyle = aligned, singleLine = singleLine, maxLines = if (singleLine) 1 else 6,
        cursorBrush = SolidColor(palette.accent),
        keyboardOptions = KeyboardOptions(
            keyboardType = keyboard, imeAction = action,
            capitalization = if (keyboard == KeyboardType.Text) KeyboardCapitalization.Sentences else KeyboardCapitalization.None,
            autoCorrectEnabled = keyboard == KeyboardType.Text,
        ),
        keyboardActions = KeyboardActions(onDone = { focus.clearFocus(); onDone?.invoke() }, onSearch = { focus.clearFocus() }),
        decorationBox = { field ->
            Box(contentAlignment = if (align == TextAlign.End) Alignment.CenterEnd else Alignment.CenterStart) {
                if (value.isEmpty()) Label(placeholder, style, color = palette.tertiary, align = align)
                field()
            }
        },
    )
}

/** What it is on the left, what you type on the right. */
@Composable
fun FieldRow(
    title: String, value: String, placeholder: String, isFirst: Boolean = false, keyboard: KeyboardType = KeyboardType.Text,
    modifier: Modifier = Modifier, onChange: (String) -> Unit,
) {
    FormRow(isFirst) {
        Label(title, Type.body)
        PlainField(value, placeholder, modifier.weight(1f), align = TextAlign.End, keyboard = keyboard, action = ImeAction.Done, label = title, onChange = onChange)
    }
}

/** A gray capsule to type into. */
@Composable
fun SearchField(value: String, placeholder: String, modifier: Modifier = Modifier, background: Color = AppTheme.palette.fill, onChange: (String) -> Unit) {
    val palette = AppTheme.palette
    Row(
        modifier.fillMaxWidth().height(44.dp).background(background, CircleShape).padding(horizontal = 14.dp),
        Arrangement.spacedBy(8.dp), Alignment.CenterVertically,
    ) {
        Symbol(Glyphs.search, palette.secondary, 19.dp)
        PlainField(value, placeholder, Modifier.weight(1f), action = ImeAction.Search, onChange = onChange)
        if (value.isNotEmpty()) Box(
            Modifier.tappable(com.subkeeper.app.util.L10n.t("清除", "Clear")) { onChange("") }.size(28.dp), Alignment.Center,
        ) { Box(Modifier.size(18.dp).background(palette.tertiary, CircleShape), Alignment.Center) { Symbol(Glyphs.close, palette.surface, 11.dp) } }
    }
}

@Composable
fun Stepper(value: Int, range: IntRange, label: String, onChange: (Int) -> Unit) {
    val palette = AppTheme.palette
    Row(Modifier.height(32.dp).background(palette.fill, CircleShape), verticalAlignment = Alignment.CenterVertically) {
        for (step in listOf(-1, 1)) {
            val next = value + step
            Box(
                Modifier.tappable("$label ${if (step < 0) "−" else "+"}", enabled = next in range) { onChange(next) }.size(46.dp, 32.dp), Alignment.Center,
            ) { Symbol(if (step < 0) Glyphs.minus else Glyphs.plus, if (next in range) palette.label else palette.tertiary, 17.dp) }
            if (step < 0) Box(Modifier.width(1.dp).height(18.dp).background(palette.tertiary.copy(alpha = 0.5f), RoundedCornerShape(1.dp)))
        }
    }
}
