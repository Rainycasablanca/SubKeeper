package com.subkeeper.app.ui.home

import android.Manifest
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.subkeeper.app.data.Rates
import com.subkeeper.app.data.Subscription
import com.subkeeper.app.data.SubscriptionStore
import com.subkeeper.app.data.isCard
import com.subkeeper.app.notify.Reminders
import com.subkeeper.app.ui.AppTheme
import com.subkeeper.app.ui.Glyphs
import com.subkeeper.app.ui.LocalReduceMotion
import com.subkeeper.app.ui.Motion
import com.subkeeper.app.ui.SheetHost
import com.subkeeper.app.ui.Squircle
import com.subkeeper.app.ui.add.AddCatalog
import com.subkeeper.app.ui.add.Draft
import com.subkeeper.app.ui.add.EditorPage
import com.subkeeper.app.ui.blur
import com.subkeeper.app.ui.detail.DetailPage
import com.subkeeper.app.ui.detail.DetailRequest
import com.subkeeper.app.ui.glass.CircleButton
import com.subkeeper.app.ui.glass.GlassTab
import com.subkeeper.app.ui.glass.LiquidTabBar
import com.subkeeper.app.ui.glass.LocalBackdrop
import com.subkeeper.app.ui.glass.LocalOverlays
import com.subkeeper.app.ui.glass.TabBar
import com.subkeeper.app.ui.glass.glassSource
import com.subkeeper.app.ui.glass.rememberBackdrop
import com.subkeeper.app.ui.rememberHaptics
import com.subkeeper.app.ui.rememberSheetState
import com.subkeeper.app.ui.settings.SettingsPage
import com.subkeeper.app.util.L10n.t
import com.subkeeper.app.util.Money
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.LocalDate

object Home {
    /** On a tablet the pages stay as wide as a large phone. */
    val maxWidth = 560.dp
    val margin = 20.dp
    /** Room at the end of every page for the bar that floats there. */
    val barRoom = 104.dp
}

/** One appearance of a page. Coming back to a page later starts a new one. */
private class Shown(val id: Int, val tab: HomeTab) { val out = Animatable(0f) }

/** One screen with three pages, a glass bar below and everything that travels above them. */
@Composable
fun HomeScreen(opens: Boolean, isLaunchScreenGone: () -> Boolean = { true }, onOpened: () -> Unit) {
    val deck = remember { Deck().apply { isRevealed = !opens } }
    val scope = rememberCoroutineScope()
    val overlays = LocalOverlays.current
    val reduceMotion = LocalReduceMotion.current
    val haptics = rememberHaptics()
    val focus = LocalFocusManager.current
    val density = LocalDensity.current
    // The same list as long as nothing changed, so that nothing is drawn again without need.
    val fresh = SubscriptionStore.items.toList()
    val list = remember(fresh) { fresh }
    @Suppress("UNUSED_VARIABLE") val rates = Rates.revision

    // The app may stay open overnight.
    var today by remember { mutableStateOf(LocalDate.now()) }
    LifecycleResumeEffect(Unit) { today = LocalDate.now(); onPauseOrDispose { } }

    var tab by rememberSaveable { mutableStateOf(HomeTab.OVERVIEW) }
    val pages = remember { mutableStateListOf(Shown(0, tab)) }
    var isOpening by remember { mutableStateOf(opens) }
    var detail by remember { mutableStateOf<DetailRequest?>(null) }
    var toast by remember { mutableStateOf<ToastMessage?>(null) }
    val sheet = rememberSheetState()
    val backdrop = rememberBackdrop()
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }
    var plus by remember { mutableStateOf<Rect?>(null) }

    BoxWithConstraints(Modifier.fillMaxSize().background(AppTheme.palette.page)) {
        val width = minOf(maxWidth, Home.maxWidth)
        val size = with(density) { Offset(maxWidth.toPx(), maxHeight.toPx()) }
        /** Where icons may fly: everything above the bar. */
        val stage = with(density) { Rect(0f, 20.dp.toPx(), size.x, size.y - 100.dp.toPx()) }

        fun switchTo(next: HomeTab, travels: Boolean) {
            val old = tab
            val origins = if (travels) deck.prepare(old, next, list, stage) else emptyMap()
            val leaving = pages.last()
            tab = next
            pages += Shown(leaving.id + 1, next)
            scope.launch {
                leaving.out.animateTo(1f, tween(if (reduceMotion) 0 else 200, easing = Motion.easeIn))
                pages.remove(leaving)
            }
            if (travels) scope.launch {
                // One pass of layout, so the new page knows where its icons are.
                withFrameNanos { }
                withFrameNanos { }
                deck.launch(origins, old, next, list, stage, scope)
            }
        }

        fun go(next: HomeTab) {
            // Tapping the current page takes it back to its top, as everywhere on the phone.
            if (next == tab) { deck.topCalls++; return }
            haptics.tick()
            switchTo(next, !reduceMotion)
        }

        fun open(subscription: Subscription, key: String) {
            if (detail != null) return
            // Search results are opened while the search field still has the keyboard.
            focus.clearFocus()
            detail = DetailRequest(subscription.id, key)
        }

        /** A card first slides up out of the wallet, then takes off from there. */
        fun openCard(subscription: Subscription, turn: Float) {
            if (detail != null || deck.lifted != null) return
            val key = Wallet.key(subscription.id)
            if (reduceMotion) return open(subscription, key)
            focus.clearFocus()
            haptics.bump()
            deck.lifted = subscription.id
            scope.launch {
                delay(Motion.RISE_TIME.toLong())
                detail = DetailRequest(subscription.id, key, with(density) { Wallet.lift.toPx() }, turn)
            }
        }

        fun askToDelete(subscription: Subscription) = overlays.ask(
            t("删除“${subscription.name}”？", "Delete “${subscription.name}”?"),
            t("删除后无法恢复。如果只是暂时不用，可以选择暂停。", "This can't be undone. Pause it instead if you might use it again."),
            t("删除", "Delete"),
        ) {
            scope.launch {
                deck.leaving = subscription.id
                delay(180)
                SubscriptionStore.delete(subscription.id)
                deck.leaving = null
            }
        }

        fun askForPermission(wait: Long) {
            if (Build.VERSION.SDK_INT < 33) return
            scope.launch {
                // The system's question waits until the new subscription has settled in.
                delay(wait)
                permission.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }

        val context = androidx.compose.ui.platform.LocalContext.current

        /** An app shows up among the next payments. A credit card is put into the wallet, for its fee may be months away. */
        fun didAdd(subscription: Subscription) {
            sheet.close()
            val isCard = subscription.isCard && !subscription.isPaused
            val place = if (isCard) HomeTab.SUBSCRIPTIONS else HomeTab.OVERVIEW
            if (!isCard) deck.justAdded = subscription.id else if (!reduceMotion) deck.lifted = subscription.id
            val price = Money.format(subscription.price, subscription.currencyCode)
            scope.launch {
                delay(400)
                if (tab == place) deck.topCalls++ else switchTo(place, travels = false)
                if (deck.lifted == subscription.id) {
                    // It hovers above the others for a moment, then slips in. Only after that comes the confirmation.
                    delay(800)
                    deck.lifted = null
                    delay(300)
                }
                haptics.confirm()
                toast = ToastMessage(subscription.icon, subscription.colorHex, t("已添加，$price", "Added, $price"), subscription.name)
                delay(2000)
                if (deck.justAdded == subscription.id) deck.justAdded = null
            }
            if (subscription.reminderEnabled && !subscription.isPaused && !Reminders.canNotify(context)) askForPermission(3600)
        }

        fun openAdd() = sheet.open(t("添加", "Add"), plus) { AddCatalog(close = sheet::close) { didAdd(it) } }
        fun openSettings() = sheet.open(t("设置", "Settings")) { SettingsPage(sheet::close) }
        fun openEditor(id: String) {
            val existing = SubscriptionStore.get(id) ?: return
            sheet.open(t("编辑订阅", "Edit subscription")) {
                val draft = remember { Draft.from(existing) }
                EditorPage(draft, existing, cancel = sheet::close) { saved ->
                    sheet.close()
                    if (saved.reminderEnabled && !saved.isPaused && !Reminders.canNotify(context)) askForPermission(600)
                }
            }
        }

        CompositionLocalProvider(LocalDeck provides deck) {
            Box(
                Modifier.fillMaxSize().graphicsLayer {
                    // Steps back a little when a sheet comes up in front.
                    val back = sheet.presence
                    val scale = 1f - 0.055f * back
                    scaleX = scale; scaleY = scale
                    translationY = back * 6.dp.toPx()
                    if (back > 0f) { shape = Squircle((38 * back.coerceAtMost(1f)).dp); clip = true }
                }.background(AppTheme.palette.page).onGloballyPositioned { deck.root = it },
            ) {
                BackHandler(enabled = tab != HomeTab.OVERVIEW && detail == null && list.isNotEmpty()) { go(HomeTab.OVERVIEW) }
                Box(Modifier.fillMaxSize().graphicsLayer { alpha = if (deck.isCovered) 0f else 1f }.then(if (detail != null || sheet.isOpen) Modifier.clearAndSetSemantics { } else Modifier)) {
                    if (list.isEmpty()) {
                        EmptyHome(::openSettings, Modifier.onGloballyPositioned { }) { from -> plus = from; openAdd() }
                    } else {
                        Box(Modifier.fillMaxSize().glassSource(backdrop).background(AppTheme.palette.page)) {
                            for (page in pages.toList()) key(page.id) {
                                // The old page steps back out of focus. The new one brings in its own blocks, one by one.
                                Box(Modifier.fillMaxSize().graphicsLayer {
                                    val out = page.out.value
                                    alpha = 1 - out
                                    scaleX = 1 - 0.03f * out; scaleY = 1 - 0.03f * out
                                    blur(out * 6 * this.density)
                                }) {
                                    when (page.tab) {
                                        HomeTab.OVERVIEW -> OverviewPage(list, today, width, ::openSettings, ::open)
                                        HomeTab.CALENDAR -> CalendarPage(list, today, width, ::open)
                                        HomeTab.SUBSCRIPTIONS -> SubscriptionsPage(list, today, width, ::open, ::openCard, { SubscriptionStore.togglePaused(it.id) }, ::askToDelete)
                                    }
                                }
                            }
                        }
                        Bar(tab, backdrop, width, Modifier.align(Alignment.BottomCenter), { plus = it }, ::go, ::openAdd)
                    }
                    FlightLayer(deck)
                }
                detail?.let { request ->
                    key(request) {
                        DetailPage(
                            request, today, edit = { openEditor(request.id) }, onCovered = { deck.isCovered = it },
                            onClosed = {
                                deck.hidden -= request.sourceKey
                                detail = null
                                deck.lifted = null
                            },
                        )
                    }
                }
                if (isOpening) Opening(list, today, stage, isLaunchScreenGone, onReveal = { deck.isRevealed = true }) { isOpening = false; onOpened() }
            }
            SheetHost(sheet)
            Toast(toast) { toast = null }
        }
    }
}

// region Bar

@Composable
private fun Bar(tab: HomeTab, backdrop: com.subkeeper.app.ui.glass.Backdrop, width: Dp, modifier: Modifier, onPlus: (Rect) -> Unit, go: (HomeTab) -> Unit, add: () -> Unit) {
    val deck = LocalDeck.current
    val page = AppTheme.palette.page
    val inset = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val away by animateFloatAsState(if (deck.isRevealed) 0f else 1f, Motion.pop(), label = "bar")
    val density = LocalDensity.current
    val fade = rememberBackdrop()
    // The labels would outgrow the bar long before they became easier to read.
    CompositionLocalProvider(LocalDensity provides Density(density.density, density.fontScale.coerceAtMost(1f)), LocalBackdrop provides backdrop) {
        Box(modifier.fillMaxWidth().graphicsLayer { translationY = away * 150.dp.toPx() }, Alignment.BottomCenter) {
            Box(
                Modifier.fillMaxWidth().height(inset + 124.dp).glassSource(fade)
                    .background(Brush.verticalGradient(0f to page.copy(alpha = 0f), 0.55f to page.copy(alpha = 0.72f), 1f to page.copy(alpha = 0.96f))),
            )
            Row(
                Modifier.widthIn(max = Home.maxWidth).fillMaxWidth().padding(start = Home.margin, end = Home.margin, bottom = maxOf(inset + 6.dp, 18.dp)),
                Arrangement.SpaceBetween, Alignment.CenterVertically,
            ) {
                val item = minOf(84.dp, (width - Home.margin * 2 - TabBar.height - 14.dp - TabBar.inset * 2) / HomeTab.entries.size)
                LiquidTabBar(HomeTab.entries.map { GlassTab(it.title, it.icon) }, tab.ordinal, backdrop, fade, item) { go(HomeTab.entries[it]) }
                CircleButton(
                    Glyphs.plus, t("添加订阅", "Add subscription"),
                    Modifier.onGloballyPositioned { spot -> deck.locate(spot)?.let(onPlus) }, size = TabBar.height, glyph = 27.dp, onClick = add,
                )
            }
        }
    }
}

// endregion
// region Page

/** A page of the home screen: scrolls under the clock and the bar at the bottom. */
@Composable
fun PageScroll(content: @Composable ColumnScope.() -> Unit) {
    val deck = LocalDeck.current
    val scroll = rememberScrollState()
    val calls = remember { deck.topCalls }
    LaunchedEffect(deck.topCalls) { if (deck.topCalls != calls) scroll.animateScrollBy(-scroll.value.toFloat(), Motion.calm()) }
    val top = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val bottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val page = AppTheme.palette.page
    val isSettled = remember { booleanArrayOf(false) }
    LaunchedEffect(deck.isRevealed) { if (deck.isRevealed) { delay(700); isSettled[0] = true } }
    CompositionLocalProvider(LocalPageIsSettled provides remember { { isSettled[0] } }) { Box(Modifier.fillMaxSize()) {
        Column(
            Modifier.fillMaxSize().verticalScroll(scroll).padding(top = top + 6.dp, bottom = bottom + Home.barRoom),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) { Column(Modifier.widthIn(max = Home.maxWidth).fillMaxWidth(), content = content) }
        // Content fades out under the clock. Out of the way of a card on its way out of the wallet, or it would cut off its top.
        val strip by animateFloatAsState(if (deck.lifted == null) 1f else 0f, if (deck.lifted == null) tween(250, 150) else tween(80), label = "strip")
        val solid = top / (top + 10.dp)
        Box(
            Modifier.fillMaxWidth().height(top + 10.dp).graphicsLayer { alpha = strip }
                .background(Brush.verticalGradient(0f to page, solid to page, 1f to page.copy(alpha = 0f))),
        )
    } }
}

/** The line at the top of a page: something quiet on the left, buttons on the right. */
@Composable
fun PageHeader(caption: String, modifier: Modifier = Modifier, buttons: @Composable RowScope.() -> Unit) {
    Row(modifier.fillMaxWidth().height(44.dp), Arrangement.spacedBy(10.dp), Alignment.CenterVertically) {
        com.subkeeper.app.ui.Label(caption, com.subkeeper.app.ui.Type.subheadBold, Modifier.weight(1f), AppTheme.palette.secondary)
        buttons()
    }
}

@Composable
fun Room(height: Dp) = Spacer(Modifier.height(height))

// endregion
