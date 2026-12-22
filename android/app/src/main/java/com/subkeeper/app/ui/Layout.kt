package com.subkeeper.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.UnfoldMore
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** Large-title header used on the five tab pages. */
@Composable
fun LargeTitle(title: String, leading: @Composable RowScope.() -> Unit = {}, actions: @Composable RowScope.() -> Unit = {}) {
    Column(Modifier.fillMaxWidth().windowInsetsPadding(WindowInsets.statusBars).padding(horizontal = 8.dp)) {
        Row(Modifier.fillMaxWidth().height(44.dp), verticalAlignment = Alignment.CenterVertically) {
            leading()
            Spacer(Modifier.weight(1f))
            actions()
        }
        Text(
            title, fontSize = 32.sp, fontWeight = FontWeight.Bold, color = AppTheme.palette.label,
            modifier = Modifier.padding(start = 12.dp, bottom = 6.dp),
        )
    }
}

/** Compact bar with a back button for pushed screens. */
@Composable
fun TopBar(
    title: String,
    onBack: (() -> Unit)?,
    backLabel: String? = null,
    actions: @Composable RowScope.() -> Unit = {},
) {
    Box(
        Modifier.fillMaxWidth().background(AppTheme.palette.groupedBackground)
            .windowInsetsPadding(WindowInsets.statusBars).height(52.dp),
    ) {
        Text(
            title, fontSize = 17.sp, fontWeight = FontWeight.SemiBold, color = AppTheme.palette.label, maxLines = 1,
            overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center,
            modifier = Modifier.align(Alignment.Center).padding(horizontal = 96.dp),
        )
        Row(Modifier.align(Alignment.CenterStart), verticalAlignment = Alignment.CenterVertically) {
            if (onBack != null) {
                if (backLabel != null) {
                    Text(
                        backLabel, color = AppTheme.accent, fontSize = 17.sp,
                        modifier = Modifier.padding(start = 8.dp).clip(RoundedCornerShape(8.dp)).clickable(onClick = onBack).padding(8.dp),
                    )
                } else {
                    IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, null, tint = AppTheme.accent) }
                }
            }
        }
        Row(Modifier.align(Alignment.CenterEnd).padding(end = 4.dp), verticalAlignment = Alignment.CenterVertically, content = actions)
    }
}

@Composable
fun BarButton(title: String, enabled: Boolean = true, bold: Boolean = false, onClick: () -> Unit) {
    Text(
        title, color = if (enabled) AppTheme.accent else AppTheme.palette.tertiary, fontSize = 17.sp,
        fontWeight = if (bold) FontWeight.SemiBold else FontWeight.Normal,
        modifier = Modifier.clip(RoundedCornerShape(8.dp)).clickable(enabled = enabled, onClick = onClick).padding(horizontal = 12.dp, vertical = 8.dp),
    )
}

@Composable
fun BarIcon(icon: ImageVector, description: String, onClick: () -> Unit) {
    IconButton(onClick = onClick) { Icon(icon, description, tint = AppTheme.accent) }
}

/** iOS-style grouped form section. */
@Composable
fun FormSection(header: String? = null, footer: String? = null, content: @Composable ColumnScope.() -> Unit) {
    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
        if (header != null) {
            Text(
                header, fontSize = 13.sp, color = AppTheme.palette.secondary,
                modifier = Modifier.padding(start = 16.dp, bottom = 6.dp),
            )
        }
        Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(AppTheme.palette.card), content = content)
        if (footer != null) {
            Text(footer, fontSize = 13.sp, color = AppTheme.palette.secondary, modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 6.dp))
        }
        Spacer(Modifier.height(24.dp))
    }
}

@Composable
fun FormRow(
    onClick: (() -> Unit)? = null,
    divider: Boolean = true,
    content: @Composable RowScope.() -> Unit,
) {
    Column {
        Row(
            Modifier.fillMaxWidth().heightIn(min = 46.dp)
                .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            content = content,
        )
        if (divider) Divider(16.dp)
    }
}

@Composable
fun LabeledRow(title: String, value: String, divider: Boolean = true, chevron: Boolean = false, onClick: (() -> Unit)? = null) {
    FormRow(onClick, divider) {
        Text(title, fontSize = 17.sp, color = AppTheme.palette.label)
        Spacer(Modifier.width(12.dp).weight(1f))
        Text(value, fontSize = 17.sp, color = AppTheme.palette.secondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
        if (chevron) Icon(Icons.Filled.ChevronRight, null, tint = AppTheme.palette.tertiary)
    }
}

@Composable
fun ToggleRow(title: String, checked: Boolean, divider: Boolean = true, onChange: (Boolean) -> Unit) {
    FormRow(onClick = { onChange(!checked) }, divider = divider) {
        Text(title, fontSize = 17.sp, color = AppTheme.palette.label, modifier = Modifier.weight(1f))
        Switch(
            checked, onChange,
            colors = SwitchDefaults.colors(checkedTrackColor = Green, checkedThumbColor = Color.White, checkedBorderColor = Green),
        )
    }
}

@Composable
fun ActionRow(title: String, icon: ImageVector? = null, color: Color = AppTheme.accent, enabled: Boolean = true, divider: Boolean = true, onClick: () -> Unit) {
    FormRow(onClick = if (enabled) onClick else null, divider = divider) {
        val c = if (enabled) color else AppTheme.palette.tertiary
        if (icon != null) {
            Icon(icon, null, tint = c, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(12.dp))
        }
        Text(title, fontSize = 17.sp, color = c)
    }
}

/** A row whose value opens a menu of options, like a SwiftUI menu Picker. */
@Composable
fun <T> PickerRow(
    title: String,
    selection: T,
    options: List<T>,
    label: (T) -> String,
    valueLabel: (T) -> String = label,
    divider: Boolean = true,
    onSelect: (T) -> Unit,
) {
    var open by remember { mutableStateOf(false) }
    FormRow(onClick = { open = true }, divider = divider) {
        Text(title, fontSize = 17.sp, color = AppTheme.palette.label)
        Spacer(Modifier.width(12.dp).weight(1f))
        Box {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(valueLabel(selection), fontSize = 17.sp, color = AppTheme.palette.secondary, maxLines = 1)
                Icon(Icons.Filled.UnfoldMore, null, tint = AppTheme.palette.secondary, modifier = Modifier.size(18.dp))
            }
            DropdownMenu(open, onDismissRequest = { open = false }) {
                options.forEach { option ->
                    DropdownMenuItem(
                        text = { Text(label(option)) },
                        trailingIcon = { if (option == selection) Icon(Icons.Filled.Check, null, tint = AppTheme.accent) },
                        onClick = { open = false; onSelect(option) },
                    )
                }
            }
        }
    }
}

/** Segmented control in the iOS style. */
@Composable
fun <T> Segmented(options: List<T>, selection: T, label: (T) -> String, modifier: Modifier = Modifier, onSelect: (T) -> Unit) {
    Row(
        modifier.fillMaxWidth().clip(RoundedCornerShape(9.dp)).background(AppTheme.palette.fill).padding(2.dp),
        horizontalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        options.forEach { option ->
            val selected = option == selection
            Box(
                Modifier.weight(1f).clip(RoundedCornerShape(7.dp))
                    .background(if (selected) AppTheme.palette.card else Color.Transparent)
                    .clickable { onSelect(option) }.padding(vertical = 6.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(label(option), fontSize = 14.sp, fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium, color = AppTheme.palette.label)
            }
        }
    }
}

/** Centered empty-state message. */
@Composable
fun EmptyMessage(icon: ImageVector, title: String, message: String, action: (@Composable () -> Unit)? = null) {
    Column(
        Modifier.fillMaxWidth().padding(top = 80.dp, start = 32.dp, end = 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Icon(icon, null, tint = AppTheme.palette.secondary, modifier = Modifier.size(52.dp))
        Text(title, fontSize = 22.sp, fontWeight = FontWeight.Bold, color = AppTheme.palette.label, textAlign = TextAlign.Center)
        Text(message, fontSize = 15.sp, color = AppTheme.palette.secondary, textAlign = TextAlign.Center)
        if (action != null) { Spacer(Modifier.height(6.dp)); action() }
    }
}

@Composable
fun PrimaryButton(title: String, icon: ImageVector? = null, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Row(
        modifier.clip(RoundedCornerShape(16.dp)).background(AppTheme.heroBrush()).clickable(onClick = onClick).padding(horizontal = 20.dp, vertical = 14.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) { Icon(icon, null, tint = Color.White, modifier = Modifier.size(20.dp)); Spacer(Modifier.width(8.dp)) }
        Text(title, color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
fun Screen(content: @Composable ColumnScope.() -> Unit) {
    Column(Modifier.fillMaxSize().background(AppTheme.palette.groupedBackground), content = content)
}

@Composable
fun CircleIconButton(icon: ImageVector, description: String, onClick: () -> Unit) {
    Box(
        Modifier.size(34.dp).clip(CircleShape).background(AppTheme.palette.card).clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { Icon(icon, description, tint = AppTheme.accent, modifier = Modifier.size(20.dp)) }
}
