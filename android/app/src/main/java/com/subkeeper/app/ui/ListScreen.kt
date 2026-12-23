package com.subkeeper.app.ui

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SwapVert
import androidx.compose.material.icons.filled.ViewAgenda
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.subkeeper.app.ui.glass.GlassIconButton
import com.subkeeper.app.ui.glass.GlassMenuItem
import com.subkeeper.app.ui.glass.LocalGlassMenu
import com.subkeeper.app.ui.glass.menuAnchor
import com.subkeeper.app.ui.glass.rememberMenuAnchor
import com.subkeeper.app.data.Category
import com.subkeeper.app.data.Rates
import com.subkeeper.app.data.Settings
import com.subkeeper.app.data.Subscription
import com.subkeeper.app.data.SubscriptionStore
import com.subkeeper.app.util.DateText
import com.subkeeper.app.util.L10n.t
import com.subkeeper.app.util.Money
import com.subkeeper.app.util.colorFromHex
import java.text.Collator

enum class SortOrder {
    NEXT_PAYMENT, PRICE, NAME, RECENT;

    val title: String
        get() = when (this) {
            NEXT_PAYMENT -> t("下次扣费", "Next payment")
            PRICE -> t("每月花费", "Monthly cost")
            NAME -> t("名称", "Name")
            RECENT -> t("最近添加", "Recently added")
        }
}

@Composable
fun ListScreen() {
    val nav = LocalNav.current
    @Suppress("UNUSED_VARIABLE") val revision = Rates.revision
    val base = Settings.baseCurrency
    var search by rememberSaveable { mutableStateOf("") }
    var filter by rememberSaveable { mutableStateOf<String?>(null) }
    var sort by rememberSaveable { mutableStateOf(SortOrder.NEXT_PAYMENT) }
    val menu = LocalGlassMenu.current
    val sortAnchor = rememberMenuAnchor()
    var pendingDelete by remember { mutableStateOf<Subscription?>(null) }

    val all = SubscriptionStore.items
    val used = Category.entries.filter { c -> all.any { it.categoryValue == c } }
    val collator = remember { Collator.getInstance() }
    val filtered = all
        .filter { filter == null || it.category == filter }
        .filter { search.isBlank() || it.name.contains(search, true) || it.notes.contains(search, true) }
        .let { list ->
            when (sort) {
                SortOrder.NEXT_PAYMENT -> list.sortedBy { it.nextPaymentDate()?.toEpochDay() ?: Long.MAX_VALUE }
                SortOrder.PRICE -> list.sortedByDescending { it.monthlyCost(base) }
                SortOrder.NAME -> list.sortedWith { a, b -> collator.compare(a.name, b.name) }
                SortOrder.RECENT -> list.sortedByDescending { it.createdAt }
            }
        }
    val active = filtered.filter { !it.isPaused }
    val paused = filtered.filter { it.isPaused }

    val scroll = rememberLazyListState()
    GlassPage(
        t("我的订阅", "Subscriptions"),
        collapsed = { scroll.firstVisibleItemIndex > 0 || scroll.firstVisibleItemScrollOffset > 90 },
        leading = {
            GlassIconButton(Icons.Filled.SwapVert, t("排序", "Sort"), Modifier.menuAnchor(sortAnchor)) {
                menu.open(sortAnchor.bounds, SortOrder.entries.map { o -> GlassMenuItem(o.title, checked = o == sort) { sort = o } })
            }
        },
        actions = { GlassIconButton(Icons.Filled.Add, t("添加订阅", "Add subscription")) { nav.navigate(Routes.ADD) } },
    ) { insets ->
        LazyColumn(Modifier.fillMaxSize(), scroll, contentPadding = insets) {
            item { LargeTitle(t("我的订阅", "Subscriptions"), Modifier.padding(horizontal = 16.dp)) }
            item(key = "search") {
                SearchField(search, t("搜索订阅", "Search subscriptions"), Modifier.padding(horizontal = 16.dp, vertical = 6.dp).background(AppTheme.palette.fill, CircleShape)) { search = it }
            }
            if (used.size > 1) {
                item {
                    Row(
                        Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        FilterChip(t("全部", "All"), selected = filter == null) { filter = null }
                        used.forEach { c ->
                            FilterChip(c.title, c.symbol, colorFromHex(c.colorHex), filter == c.raw) { filter = if (filter == c.raw) null else c.raw }
                        }
                    }
                }
            }
            if (active.isNotEmpty()) {
                item {
                    GroupHeader(
                        "${t("活跃中", "Active")} · ${active.size}",
                        t("每月 ${Money.format(active.sumOf { it.monthlyCost(base) }, base)}", "${Money.format(active.sumOf { it.monthlyCost(base) }, base)} / month"),
                    )
                }
                item { RowGroup(active, onDelete = { pendingDelete = it }) }
            }
            if (paused.isNotEmpty()) {
                item { GroupHeader("${t("已暂停", "Paused")} · ${paused.size}", null) }
                item { RowGroup(paused, onDelete = { pendingDelete = it }) }
            }
            if (all.isEmpty()) {
                item {
                    EmptyMessage(Icons.Filled.ViewAgenda, t("还没有订阅", "No subscriptions yet"), t("点击右上角的 + 添加你的第一个订阅", "Tap + to add your first subscription")) {
                        PrimaryButton(t("添加订阅", "Add subscription")) { nav.navigate(Routes.ADD) }
                    }
                }
            } else if (filtered.isEmpty()) {
                item { EmptyMessage(Icons.Filled.Search, t("没有找到“$search”", "No results for “$search”"), t("换个关键词试试", "Try a different search")) }
            }
        }
    }

    pendingDelete?.let { s ->
        ConfirmDelete(
            title = t("删除“${s.name}”？", "Delete “${s.name}”?"),
            message = t("删除后无法恢复。如果只是暂时不用，可以选择暂停。", "This can't be undone. Pause it instead if you might use it again."),
            onConfirm = { SubscriptionStore.delete(s.id); pendingDelete = null },
            onDismiss = { pendingDelete = null },
        )
    }
}

@Composable
fun SearchField(value: String, placeholder: String, modifier: Modifier = Modifier, onChange: (String) -> Unit) {
    Row(
        modifier.fillMaxWidth().height(46.dp).padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Filled.Search, null, tint = AppTheme.palette.secondary, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(6.dp))
        Box(Modifier.weight(1f)) {
            if (value.isEmpty()) Text(placeholder, color = AppTheme.palette.secondary, fontSize = 17.sp)
            BasicTextField(
                value, onChange, singleLine = true,
                textStyle = TextStyle(color = AppTheme.palette.label, fontSize = 17.sp),
                cursorBrush = SolidColor(AppTheme.accent), modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

@Composable
private fun GroupHeader(title: String, trailing: String?) {
    Row(Modifier.fillMaxWidth().padding(start = 32.dp, end = 32.dp, top = 16.dp, bottom = 6.dp)) {
        Text(title, fontSize = 13.sp, color = AppTheme.palette.secondary)
        Spacer(Modifier.weight(1f))
        if (trailing != null) Text(trailing, fontSize = 13.sp, color = AppTheme.palette.secondary)
    }
}

@Composable
private fun RowGroup(items: List<Subscription>, onDelete: (Subscription) -> Unit) {
    Column(Modifier.padding(horizontal = 16.dp).clip(RoundedCornerShape(26.dp)).background(AppTheme.palette.card)) {
        items.forEachIndexed { i, s ->
            SubscriptionRow(s, onDelete)
            if (i < items.size - 1) Divider(72.dp, 16.dp)
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun SubscriptionRow(s: Subscription, onDelete: (Subscription) -> Unit) {
    val nav = LocalNav.current
    val menu = LocalGlassMenu.current
    val anchor = rememberMenuAnchor()
    Box(Modifier.menuAnchor(anchor)) {
        Row(
            Modifier.fillMaxWidth()
                .combinedClickable(onClick = { nav.navigate(Routes.detail(s.id)) }, onLongClick = {
                    menu.open(anchor.bounds, listOf(
                        GlassMenuItem(
                            if (s.isPaused) t("恢复", "Resume") else t("暂停", "Pause"),
                            if (s.isPaused) Icons.Filled.PlayArrow else Icons.Filled.Pause,
                        ) { SubscriptionStore.togglePaused(s.id) },
                        GlassMenuItem(t("删除", "Delete"), Icons.Filled.Delete, destructive = true) { onDelete(s) },
                    ))
                })
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconTile(s.icon, s.colorHex, 44.dp, desaturate = s.isPaused, modifier = Modifier.alpha(if (s.isPaused) 0.6f else 1f))
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    SingleLine(s.name, Modifier.weight(1f, fill = false), size = 17, weight = FontWeight.SemiBold)
                    if (s.isTrialActive()) Badge(t("试用", "Trial"), Orange)
                }
                val next = s.nextPaymentDate()
                Text(
                    "${s.cycle.title} · ${next?.let { DateText.monthDay(it) } ?: t("已暂停", "Paused")}",
                    fontSize = 12.sp, color = AppTheme.palette.secondary,
                )
            }
            Spacer(Modifier.width(8.dp))
            Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(verticalAlignment = Alignment.Bottom) {
                    Text(Money.format(s.price, s.currencyCode), fontSize = 17.sp, fontWeight = FontWeight.Bold, color = AppTheme.palette.label)
                    Text(s.cycle.suffix, fontSize = 11.sp, color = AppTheme.palette.secondary, modifier = Modifier.padding(bottom = 2.dp))
                }
                s.nextPaymentDate()?.let { DueLabel(it) }
            }
            Icon(Icons.Filled.ChevronRight, null, tint = AppTheme.palette.tertiary, modifier = Modifier.padding(start = 4.dp).size(20.dp))
        }
    }
}

@Composable
fun ConfirmDelete(title: String, message: String?, confirm: String = t("删除", "Delete"), onConfirm: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = message?.let { { Text(it) } },
        confirmButton = { TextButton(onClick = onConfirm) { Text(confirm, color = Red) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(t("取消", "Cancel")) } },
        containerColor = AppTheme.palette.card,
    )
}
