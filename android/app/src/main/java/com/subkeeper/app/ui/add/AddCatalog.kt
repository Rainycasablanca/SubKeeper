package com.subkeeper.app.ui.add

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.subkeeper.app.data.Category
import com.subkeeper.app.data.ServiceTemplate
import com.subkeeper.app.data.Settings
import com.subkeeper.app.data.Subscription
import com.subkeeper.app.data.Templates
import com.subkeeper.app.ui.AppTheme
import com.subkeeper.app.ui.CardFace
import com.subkeeper.app.ui.FilterChip
import com.subkeeper.app.ui.IconTile
import com.subkeeper.app.ui.Label
import com.subkeeper.app.ui.LocalPages
import com.subkeeper.app.ui.Motion
import com.subkeeper.app.ui.SearchField
import com.subkeeper.app.ui.SheetPage
import com.subkeeper.app.ui.Type
import com.subkeeper.app.ui.glass.CapsuleButton
import com.subkeeper.app.ui.glass.floatingGlass
import com.subkeeper.app.ui.pressable
import com.subkeeper.app.ui.squirclePath
import com.subkeeper.app.ui.tabular
import com.subkeeper.app.util.L10n.t
import com.subkeeper.app.util.Money

private class CatalogSection(val category: Category, val group: String, val templates: List<ServiceTemplate>) {
    val title: String get() = if (group.isEmpty()) category.title else ServiceTemplate.groupTitle(group)
}

/** Find a service or a card, then confirm price and date. Cards are chosen by their real faces. */
@Composable
fun AddCatalog(close: () -> Unit, onAdded: (Subscription) -> Unit) {
    val pages = LocalPages.current
    val focus = LocalFocusManager.current
    var search by rememberSaveable { mutableStateOf("") }
    var categoryRaw by rememberSaveable { mutableStateOf<String?>(null) }
    var issuer by rememberSaveable { mutableStateOf<String?>(null) }
    val category = categoryRaw?.let(Category::from)
    val query = search.trim()
    val sections = remember(query, category, issuer) {
        Templates.all.filter { template ->
            if (query.isNotEmpty()) template.name.contains(query, true) || template.group.contains(query, true)
            else (category == null || template.categoryValue == category) && (issuer == null || template.group == issuer)
        }.let { matches -> Category.entries.flatMap { c -> matches.filter { it.categoryValue == c }.groupBy { it.group }.map { (group, list) -> CatalogSection(c, group, list) } } }
    }
    val issuers = remember(category) { if (category == null) emptyList() else Templates.all.filter { it.categoryValue == category && it.group.isNotEmpty() }.map { it.group }.distinct() }
    val grid = rememberLazyGridState()
    LaunchedEffect(Unit) {
        // A new choice starts at the top. Coming back from the editor doesn't.
        var last = listOf(categoryRaw, issuer, search)
        snapshotFlow { listOf(categoryRaw, issuer, search) }.collect { if (it != last) { last = it; grid.scrollToItem(0) } }
    }
    LaunchedEffect(grid) { snapshotFlow { grid.isScrollInProgress }.collect { if (it) focus.clearFocus() } }

    fun edit(draft: Draft) {
        focus.clearFocus()
        draft.reminderDays = Settings.defaultReminderDays
        pages.push { EditorPage(draft, null, cancel = pages::pop, onFinish = onAdded) }
    }

    val hasIssuers = query.isEmpty() && issuers.size > 1
    val pinned by animateDpAsState(56.dp + (if (query.isEmpty()) 48.dp else 0.dp) + if (hasIssuers) 42.dp else 0.dp, Motion.calm(), label = "pinned")
    SheetPage(
        t("添加", "Add"),
        leading = { CapsuleButton(t("取消", "Cancel"), color = AppTheme.accent, onClick = close) },
        actions = { CapsuleButton(t("自定义", "Custom"), color = AppTheme.accent) { edit(Draft()) } },
        pinnedHeight = pinned,
        pinned = {
            Column(Modifier.padding(top = 10.dp)) {
                Box(Modifier.padding(horizontal = 16.dp).floatingGlass()) {
                    SearchField(search, t("搜索服务、银行或卡名", "Search services, banks or cards"), background = Color.Transparent) { search = it }
                }
                AnimatedVisibility(query.isEmpty(), enter = fadeIn(), exit = fadeOut()) {
                    Column {
                        Row(Modifier.padding(top = 5.dp).horizontalScroll(rememberScrollState()).padding(horizontal = 18.dp), Arrangement.spacedBy(8.dp)) {
                            FilterChip(t("全部", "All"), category == null) { categoryRaw = null; issuer = null }
                            for (item in Category.entries) if (item != Category.OTHER) FilterChip(item.title, category == item) {
                                categoryRaw = if (category == item) null else item.raw
                                issuer = null
                            }
                        }
                        if (hasIssuers) key(category) {
                            Row(Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 18.dp), Arrangement.spacedBy(6.dp)) {
                                for (item in issuers) Box(
                                    Modifier.pressable(role = null) { issuer = if (issuer == item) null else item }.semantics { selected = issuer == item }.height(42.dp).padding(horizontal = 8.dp),
                                    Alignment.Center,
                                ) {
                                    val palette = AppTheme.palette
                                    Label(
                                        ServiceTemplate.groupTitle(item), if (issuer == item) Type.subheadBold else Type.subheadMedium,
                                        color = if (issuer == item) palette.accent else if (issuer == null) palette.label else palette.secondary,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        },
    ) { insets ->
        BoxWithConstraints(Modifier.fillMaxSize()) {
            // Three apps or two cards side by side on a phone, twice as many on a tablet.
            val columns = if (maxWidth > 560.dp) 12 else 6
            val gap = 12.dp
            val inner = maxWidth - 36.dp
            val cardWidth = (inner - gap * (columns / 3 - 1)) / (columns / 3)
            LazyVerticalGrid(
                GridCells.Fixed(columns), Modifier.fillMaxSize(), grid,
                PaddingValues(start = 18.dp, end = 18.dp, top = insets.calculateTopPadding() + 10.dp, bottom = insets.calculateBottomPadding()),
                horizontalArrangement = Arrangement.spacedBy(gap), verticalArrangement = Arrangement.spacedBy(gap),
            ) {
                sections.forEachIndexed { index, section ->
                    item("head-${section.category.raw}-${section.group}", { GridItemSpan(maxLineSpan) }, "head") {
                        Label(section.title, Type.title3, Modifier.padding(start = 4.dp, top = if (index == 0) 0.dp else 16.dp).semantics { heading() })
                    }
                    val isCard = section.category == Category.CARD
                    items(section.templates, { it.name }, { GridItemSpan(if (isCard) 3 else 2) }, { if (isCard) "card" else "app" }) { template ->
                        if (isCard) CardTemplate(template, cardWidth - 28.dp) { edit(Draft.from(template)) } else AppTemplate(template) { edit(Draft.from(template)) }
                    }
                }
                item("custom", { GridItemSpan(maxLineSpan) }) {
                    Column(
                        Modifier.padding(top = 16.dp).pressable { edit(Draft().apply { if (sections.isEmpty()) name = query }) }.fillMaxWidth().templateTile().padding(20.dp),
                        Arrangement.spacedBy(4.dp),
                    ) {
                        Label(if (sections.isEmpty()) t("没有找到“$query”", "No results for “$query”") else t("没有你要的？", "Can't find it?"), Type.headline, lines = 2)
                        Label(t("自己填一个：房租、话费、任何定期支出都可以", "Enter your own: rent, phone bills, any recurring cost"), Type.subhead, color = AppTheme.palette.secondary, lines = 3)
                    }
                }
            }
        }
    }
}

@Composable
private fun CardTemplate(template: ServiceTemplate, face: Dp, onClick: () -> Unit) {
    Column(Modifier.pressable(onClick = onClick).fillMaxWidth().templateTile().padding(14.dp), Arrangement.spacedBy(12.dp)) {
        CardFace(template.icon, face)
        Caption(template, TextAlign.Start)
    }
}

@Composable
private fun AppTemplate(template: ServiceTemplate, onClick: () -> Unit) {
    Column(Modifier.pressable(onClick = onClick).fillMaxWidth().templateTile().padding(start = 6.dp, end = 6.dp, top = 20.dp, bottom = 12.dp), Arrangement.spacedBy(12.dp), Alignment.CenterHorizontally) {
        IconTile(template.icon, template.color, 60.dp, patient = true)
        Caption(template, TextAlign.Center)
    }
}

/** Name and price. A short name leaves its spare line at the bottom, so the two always stay together. */
@Composable
private fun Caption(template: ServiceTemplate, align: TextAlign) {
    Column(Modifier.fillMaxWidth().heightIn(min = 56.dp), Arrangement.spacedBy(2.dp)) {
        Label(template.name, Type.footnoteBold, Modifier.fillMaxWidth(), lines = 2, align = align)
        Label("${Money.format(template.price, template.currency)}${template.cycle.suffix}", Type.footnote.tabular, Modifier.fillMaxWidth(), AppTheme.palette.secondary, align = align, shrinksTo = 0.8f)
    }
}

@Composable
private fun Modifier.templateTile(): Modifier {
    val surface = AppTheme.palette.surface
    return drawWithCache {
        val path = squirclePath(size, 24.dp.toPx())
        onDrawBehind { drawPath(path, surface) }
    }
}
