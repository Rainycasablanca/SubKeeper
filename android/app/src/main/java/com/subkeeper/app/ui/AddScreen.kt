package com.subkeeper.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.subkeeper.app.ui.glass.GlassTextButton
import com.subkeeper.app.ui.glass.LocalBackdrop
import com.subkeeper.app.ui.glass.glass
import com.subkeeper.app.ui.glass.glassShadow
import com.subkeeper.app.data.Category
import com.subkeeper.app.data.ServiceTemplate
import com.subkeeper.app.data.Settings
import com.subkeeper.app.data.Templates
import com.subkeeper.app.util.L10n.t
import com.subkeeper.app.util.Money

@Composable
fun AddScreen() {
    val nav = LocalNav.current
    var search by rememberSaveable { mutableStateOf("") }
    val matches = if (search.isBlank()) Templates.all else Templates.all.filter { it.name.contains(search.trim(), true) }

    fun open(draft: Draft) {
        draft.reminderDays = Settings.defaultReminderDays
        EditorSession.draft = draft
        nav.navigate(Routes.NEW)
    }

    GlassPage(
        t("添加订阅", "Add subscription"),
        leading = { GlassTextButton(t("取消", "Cancel")) { nav.popBackStack() } },
        pinnedHeight = 58.dp,
        pinned = {
            val backdrop = LocalBackdrop.current
            SearchField(
                search, t("搜索 Netflix、爱奇艺、ChatGPT…", "Search Netflix, ChatGPT…"),
                Modifier.padding(top = 6.dp).glassShadow().then(if (backdrop != null) Modifier.glass(backdrop) else Modifier),
            ) { search = it }
        },
    ) { insets ->
        LazyVerticalGrid(
            GridCells.Adaptive(100.dp), Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = insets.calculateTopPadding() + 8.dp, bottom = insets.calculateBottomPadding()),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(AppTheme.palette.card)
                        .clickable { open(Draft(null)) }.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(Modifier.size(48.dp).clip(RoundedCornerShape(14.dp)).background(AppTheme.heroBrush()), contentAlignment = Alignment.Center) {
                        Icon(Icons.Filled.EditNote, null, tint = Color.White)
                    }
                    Spacer(Modifier.width(14.dp))
                    Column(Modifier.weight(1f)) {
                        Text(t("自定义订阅", "Custom subscription"), fontSize = 17.sp, fontWeight = FontWeight.SemiBold, color = AppTheme.palette.label)
                        Text(t("房租、话费、信用卡年费……任何定期支出", "Rent, phone bills, card annual fees, or any recurring cost"), fontSize = 12.sp, color = AppTheme.palette.secondary)
                    }
                    Icon(Icons.Filled.ChevronRight, null, tint = AppTheme.palette.tertiary)
                }
            }
            Category.entries.forEach { category ->
                val templates = matches.filter { it.categoryValue == category }
                if (templates.isEmpty()) return@forEach
                item(span = { GridItemSpan(maxLineSpan) }, key = "cat-${category.raw}") {
                    Row(Modifier.padding(start = 4.dp, top = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                        SymbolIcon(category.symbol, AppTheme.palette.secondary, 16.dp)
                        Spacer(Modifier.width(6.dp))
                        Text(category.title, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = AppTheme.palette.secondary)
                    }
                }
                // Sub-groups (card issuers) in catalog order.
                templates.groupBy { it.group }.forEach { (group, list) ->
                    if (group.isNotEmpty()) {
                        item(span = { GridItemSpan(maxLineSpan) }, key = "grp-${category.raw}-$group") {
                            Text(
                                ServiceTemplate.groupTitle(group), fontSize = 13.sp, fontWeight = FontWeight.SemiBold,
                                color = AppTheme.palette.tertiary, modifier = Modifier.padding(start = 4.dp, top = 4.dp),
                            )
                        }
                    }
                    items(list, key = { "t-${it.name}" }) { tpl -> TemplateTile(tpl) { open(Draft.from(tpl)) } }
                }
            }
            if (matches.isEmpty()) {
                item(span = { GridItemSpan(maxLineSpan) }) {
                    EmptyMessage(Icons.Filled.Search, t("没有找到“$search”", "No results for “$search”"), t("可以点击上方“自定义订阅”手动添加", "Use Custom subscription above to add it yourself"))
                }
            }
        }
    }
}

@Composable
private fun TemplateTile(tpl: ServiceTemplate, onClick: () -> Unit) {
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(AppTheme.palette.card).clickable(onClick = onClick)
            .padding(vertical = 14.dp, horizontal = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        IconTile(tpl.icon, tpl.color, 50.dp)
        Text(tpl.name, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = AppTheme.palette.label, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text("${Money.format(tpl.price, tpl.currency)}${tpl.cycle.suffix}", fontSize = 11.sp, color = AppTheme.palette.secondary, maxLines = 1)
    }
}
