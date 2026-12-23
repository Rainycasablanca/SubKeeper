package com.subkeeper.app.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBackIosNew
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.UnfoldMore
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.subkeeper.app.ui.glass.GlassIconButton
import com.subkeeper.app.ui.glass.GlassMenuItem
import com.subkeeper.app.ui.glass.GlassStyle
import com.subkeeper.app.ui.glass.LiquidSwitch
import com.subkeeper.app.ui.glass.LocalBackdrop
import com.subkeeper.app.ui.glass.LocalGlassMenu
import com.subkeeper.app.ui.glass.glass
import com.subkeeper.app.ui.glass.glassSource
import com.subkeeper.app.ui.glass.menuAnchor
import com.subkeeper.app.ui.glass.rememberBackdrop
import com.subkeeper.app.ui.glass.rememberMenuAnchor
import com.subkeeper.app.util.L10n.t

/** Space the floating tab bar takes at the bottom of the tab pages; zero on pushed pages. */
val LocalTabBarInset = compositionLocalOf { 0.dp }

/** Large title, the first thing inside a tab page's scrolling content. */
@Composable
fun LargeTitle(title: String, modifier: Modifier = Modifier) {
    Text(title, modifier.padding(horizontal = 4.dp, vertical = 4.dp), fontSize = 34.sp, fontWeight = FontWeight.Bold, color = AppTheme.palette.label)
}

/**
 * Page whose content fills the whole screen and scrolls underneath floating glass buttons.
 *
 * [content] gets the padding that keeps its first and last items clear of the buttons and bars.
 * [collapsed] says when the large title has scrolled away, so the small one can fade in; pages without a large
 * title leave it at true. [pinned] is an extra glass row under the buttons, [pinnedHeight] tall.
 */
@Composable
fun GlassPage(
    title: String,
    collapsed: () -> Boolean = { true },
    leading: @Composable RowScope.() -> Unit = {},
    actions: @Composable RowScope.() -> Unit = {},
    pinnedHeight: Dp = 0.dp,
    pinned: @Composable () -> Unit = {},
    content: @Composable (PaddingValues) -> Unit,
) {
    val backdrop = rememberBackdrop()
    val background = AppTheme.palette.groupedBackground
    val top = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val system = WindowInsets.navigationBars.union(WindowInsets.ime).asPaddingValues().calculateBottomPadding()
    val bottom = maxOf(system, LocalTabBarInset.current) + 24.dp
    val header = top + 56.dp + pinnedHeight
    val compact by remember { derivedStateOf { collapsed() } }
    val titleAlpha by animateFloatAsState(if (compact) 1f else 0f, tween(180), label = "title")

    Box(Modifier.fillMaxSize()) {
        Box(Modifier.fillMaxSize().glassSource(backdrop).background(background)) {
            content(PaddingValues(top = header, bottom = bottom))
        }
        // Content blurs and dissolves as it nears the status bar, so the small title stays readable over it.
        Box(
            Modifier.fillMaxWidth().height(header + 16.dp)
                .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
                .drawWithContent {
                    drawContent()
                    drawRect(Brush.verticalGradient(0f to Color.Black, 0.62f to Color.Black, 1f to Color.Transparent), blendMode = BlendMode.DstIn)
                }
                .glass(backdrop, GlassStyle(blur = 12.dp, refraction = 0.dp, dispersion = 0f, saturation = 1f, tint = background.copy(alpha = 0.72f), rim = 0f), 0.dp),
        )
        CompositionLocalProvider(LocalBackdrop provides backdrop) {
            Column(Modifier.fillMaxWidth().padding(top = top, start = 16.dp, end = 16.dp)) {
                Box(Modifier.fillMaxWidth().height(52.dp)) {
                    Text(
                        title, fontSize = 17.sp, fontWeight = FontWeight.SemiBold, color = AppTheme.palette.label, maxLines = 1,
                        overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center,
                        modifier = Modifier.align(Alignment.Center).padding(horizontal = 88.dp).graphicsLayer { alpha = titleAlpha },
                    )
                    Row(Modifier.align(Alignment.CenterStart), verticalAlignment = Alignment.CenterVertically, content = leading)
                    Row(Modifier.align(Alignment.CenterEnd), verticalAlignment = Alignment.CenterVertically, content = actions)
                }
                pinned()
            }
        }
    }
}

@Composable
fun BackButton(onBack: () -> Unit) =
    GlassIconButton(Icons.Filled.ArrowBackIosNew, t("返回", "Back"), onClick = onBack)

/** Plain text button for use inside cards, where there is nothing to see through. */
@Composable
fun BarButton(title: String, enabled: Boolean = true, bold: Boolean = false, onClick: () -> Unit) {
    Text(
        title, color = if (enabled) AppTheme.accent else AppTheme.palette.tertiary, fontSize = 17.sp,
        fontWeight = if (bold) FontWeight.SemiBold else FontWeight.Normal,
        modifier = Modifier.clip(CircleShape).clickable(enabled = enabled, onClick = onClick).padding(horizontal = 12.dp, vertical = 8.dp),
    )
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
        Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(26.dp)).background(AppTheme.palette.card), content = content)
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
            Modifier.fillMaxWidth().heightIn(min = 52.dp)
                .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            content = content,
        )
        if (divider) Divider(16.dp, 16.dp)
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
        LiquidSwitch(checked, onChange)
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
    val menu = LocalGlassMenu.current
    val anchor = rememberMenuAnchor()
    FormRow(onClick = {
        menu.open(anchor.bounds, options.map { o -> GlassMenuItem(label(o), checked = o == selection) { onSelect(o) } })
    }, divider = divider) {
        Text(title, fontSize = 17.sp, color = AppTheme.palette.label)
        Spacer(Modifier.width(12.dp).weight(1f))
        Row(Modifier.menuAnchor(anchor), verticalAlignment = Alignment.CenterVertically) {
            Text(valueLabel(selection), fontSize = 17.sp, color = AppTheme.palette.secondary, maxLines = 1)
            Icon(Icons.Filled.UnfoldMore, null, tint = AppTheme.palette.secondary, modifier = Modifier.size(18.dp))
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
        modifier.clip(CircleShape).background(AppTheme.heroBrush()).clickable(onClick = onClick).padding(horizontal = 20.dp, vertical = 14.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) { Icon(icon, null, tint = Color.White, modifier = Modifier.size(20.dp)); Spacer(Modifier.width(8.dp)) }
        Text(title, color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
    }
}
