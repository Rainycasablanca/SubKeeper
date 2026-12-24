package com.subkeeper.app.ui.add

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.subkeeper.app.data.MonthGrid
import com.subkeeper.app.ui.AppTheme
import com.subkeeper.app.ui.Glyphs
import com.subkeeper.app.ui.Label
import com.subkeeper.app.ui.Squircle
import com.subkeeper.app.ui.Symbol
import com.subkeeper.app.ui.Type
import com.subkeeper.app.ui.eyeAt
import com.subkeeper.app.ui.glass.PanelButton
import com.subkeeper.app.ui.pressable
import com.subkeeper.app.ui.tabular
import com.subkeeper.app.ui.tappable
import com.subkeeper.app.util.DateText
import com.subkeeper.app.util.L10n
import com.subkeeper.app.util.L10n.t
import com.subkeeper.app.util.colorFromHex
import com.subkeeper.app.util.toHex
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.YearMonth
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos

// region Date

/** A month to pick a day from. The title opens two wheels for jumping further. */
@Composable
fun DatePanel(initial: LocalDate, today: LocalDate, onPick: (LocalDate) -> Unit) {
    val palette = AppTheme.palette
    var month by remember { mutableStateOf(YearMonth.from(initial)) }
    var chosen by remember { mutableStateOf(initial) }
    var isJumping by remember { mutableStateOf(false) }
    val firstWeekday = MonthGrid.firstDay
    Column(Modifier.padding(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 16.dp)) {
        Row(Modifier.fillMaxWidth().height(44.dp).padding(start = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Row(Modifier.pressable { isJumping = !isJumping }.height(44.dp), Arrangement.spacedBy(5.dp), Alignment.CenterVertically) {
                Label(DateText.monthTitle(month), Type.headline, color = if (isJumping) palette.accent else palette.label)
                Symbol(Glyphs.forward, palette.accent, 14.dp, Modifier.rotate(if (isJumping) 90f else 0f))
            }
            Box(Modifier.weight(1f))
            if (!isJumping) for ((glyph, step, name) in listOf(Triple(Glyphs.back, -1L, t("上个月", "Previous month")), Triple(Glyphs.forward, 1L, t("下个月", "Next month")))) {
                Box(Modifier.pressable(name, shrink = 0.85f) { month = month.plusMonths(step) }.size(44.dp), Alignment.Center) { Symbol(glyph, palette.accent, 19.dp) }
            }
        }
        AnimatedContent(isJumping, transitionSpec = { (fadeIn(tween(200)) togetherWith fadeOut(tween(120))).using(SizeTransform(clip = false)) }, label = "jump") { jumping ->
            if (jumping) {
                val years = (1990..today.year + 20).toList()
                Row(Modifier.fillMaxWidth().padding(vertical = 14.dp), Arrangement.Center) {
                    val year: @Composable () -> Unit = { Wheel(years, month.year, { if (L10n.isEnglish) "$it" else "$it 年" }, 124.dp) { month = YearMonth.of(it, month.monthValue) } }
                    val name: @Composable () -> Unit = { Wheel((1..12).toList(), month.monthValue, { DateText.monthName(YearMonth.of(2026, it)) }, 124.dp) { month = YearMonth.of(month.year, it) } }
                    if (L10n.isEnglish) { name(); year() } else { year(); name() }
                }
            } else Column {
                Row(Modifier.padding(top = 4.dp, bottom = 4.dp)) {
                    val names = if (L10n.isEnglish) listOf("Mo", "Tu", "We", "Th", "Fr", "Sa", "Su") else listOf("一", "二", "三", "四", "五", "六", "日")
                    for (i in 0..6) Label(names[(i + firstWeekday.value - 1) % 7], Type.footnoteBold, Modifier.weight(1f), palette.tertiary, align = TextAlign.Center)
                }
                val weeks = MonthGrid(month, firstWeekday).weeks
                // Always six rows, so the panel doesn't jump from month to month.
                for (week in weeks + List(6 - weeks.size) { List(7) { null } }) Row {
                    for (day in week) {
                        if (day == null) { Box(Modifier.weight(1f).height(42.dp)); continue }
                        val isChosen = day == chosen
                        Box(Modifier.weight(1f).height(42.dp).tappable(DateText.full(day)) { chosen = day }.semantics { selected = isChosen }, Alignment.Center) {
                            if (isChosen) Box(Modifier.size(40.dp).background(palette.accent, CircleShape))
                            Label(
                                "${day.dayOfMonth}", if (isChosen || day == today) Type.style(18f, 600, 23f).tabular else Type.style(18f, 400, 23f).tabular,
                                color = if (isChosen) palette.onAccent else if (day == today) palette.accent else palette.label,
                            )
                        }
                    }
                }
            }
        }
        PanelButton(if (isJumping) t("选好了", "OK") else t("完成", "Done"), Modifier.fillMaxWidth().padding(top = 12.dp), palette.accent) { if (isJumping) isJumping = false else onPick(chosen) }
    }
}

// endregion
// region Time

@Composable
fun TimePanel(title: String, initial: Int, onPick: (Int) -> Unit) {
    var hour by remember { mutableStateOf(initial / 60) }
    var minute by remember { mutableStateOf(initial % 60) }
    Column(Modifier.padding(18.dp)) {
        Label(title, Type.headline, Modifier.padding(start = 4.dp, top = 4.dp))
        Row(Modifier.fillMaxWidth().padding(vertical = 10.dp), Arrangement.Center, Alignment.CenterVertically) {
            Wheel((0..23).toList(), hour, { "%02d".format(it) }, 96.dp) { hour = it }
            Label(":", Type.title2)
            Wheel((0..59).toList(), minute, { "%02d".format(it) }, 96.dp) { minute = it }
        }
        PanelButton(t("完成", "Done"), Modifier.fillMaxWidth(), AppTheme.accent) { onPick(hour * 60 + minute) }
    }
}

private val WheelRow = 36.dp

/** A drum of values that turns under the finger and clicks into place. */
@Composable
fun <T> Wheel(options: List<T>, selection: T, label: (T) -> String, width: Dp, onSelect: (T) -> Unit) {
    val palette = AppTheme.palette
    val haptics = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val visible = 5
    val state = rememberLazyListState(options.indexOf(selection).coerceAtLeast(0))
    val row = with(LocalDensity.current) { WheelRow.toPx() }
    val current by remember { derivedStateOf { (state.firstVisibleItemIndex + if (state.firstVisibleItemScrollOffset > row / 2) 1 else 0).coerceIn(options.indices) } }
    val select by rememberUpdatedState(onSelect)
    LaunchedEffect(state) {
        snapshotFlow { current }.distinctUntilChanged().drop(1).collect { haptics.performHapticFeedback(HapticFeedbackType.SegmentFrequentTick); select(options[it]) }
    }
    Box(Modifier.size(width, WheelRow * visible).semantics { stateDescription = label(options[current]) }, Alignment.Center) {
        Box(Modifier.fillMaxWidth().padding(horizontal = 4.dp).height(WheelRow).clip(Squircle(10.dp)).background(palette.label.copy(alpha = 0.07f)))
        LazyColumn(Modifier.size(width, WheelRow * visible), state, PaddingValues(vertical = WheelRow * (visible / 2)), flingBehavior = rememberSnapFlingBehavior(state)) {
            items(options.size) { index ->
                Box(
                    Modifier.fillMaxWidth().height(WheelRow).tappable { scope.launch { state.animateScrollToItem(index) } }.graphicsLayer {
                        // Lies on a drum: the further from the middle, the more it turns away.
                        val away = (index - state.firstVisibleItemIndex - state.firstVisibleItemScrollOffset / row).coerceIn(-3f, 3f)
                        rotationX = -away * 24
                        alpha = (1 - abs(away) * 0.33f).coerceIn(0f, 1f)
                        translationY = -away * row * (1 - cos(away * 24 * PI.toFloat() / 180)) * 0.5f
                        eyeAt(220.dp)
                    }, Alignment.Center,
                ) { Label(label(options[index]), Type.style(21f, 400, 27f).tabular) }
            }
        }
    }
}

// endregion
// region Color

/** Saturation and brightness in one field, the hue below it. */
@Composable
fun ColorPanel(initial: String, onPick: (String) -> Unit) {
    val hsv = remember { FloatArray(3).also { android.graphics.Color.colorToHSV(colorFromHex(initial).toArgb(), it) } }
    var hue by remember { mutableFloatStateOf(hsv[0]) }
    var saturation by remember { mutableFloatStateOf(hsv[1]) }
    var brightness by remember { mutableFloatStateOf(hsv[2]) }
    fun color(h: Float, s: Float, v: Float) = Color(android.graphics.Color.HSVToColor(floatArrayOf(h, s, v)))
    val color = color(hue, saturation, brightness)
    Column(Modifier.padding(18.dp), Arrangement.spacedBy(16.dp)) {
        Row(Modifier.padding(start = 4.dp, end = 4.dp, top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Label(t("自定义颜色", "Custom color"), Type.headline, Modifier.weight(1f))
            Label(color.toHex(), Type.subhead.tabular, color = AppTheme.palette.secondary)
        }
        Field(t("饱和度与亮度", "Saturation and brightness"), Modifier.fillMaxWidth().height(180.dp).clip(Squircle(18.dp)).drawBehind {
            drawRect(Brush.horizontalGradient(listOf(Color.White, color(hue, 1f, 1f))))
            drawRect(Brush.verticalGradient(listOf(Color.Transparent, Color.Black)))
        }, saturation, 1 - brightness, color) { x, y -> saturation = x; brightness = 1 - y }
        Field(t("色相", "Hue"), Modifier.fillMaxWidth().height(28.dp).clip(CircleShape).drawBehind {
            drawRect(Brush.horizontalGradient((0..6).map { color(it * 60f, 1f, 1f) }))
        }, hue / 360, 0.5f, color(hue, 1f, 1f)) { x, _ -> hue = (x * 360).coerceAtMost(359.9f) }
        PanelButton(t("使用这个颜色", "Use this color"), Modifier.fillMaxWidth(), AppTheme.accent) { onPick(color.toHex()) }
    }
}

@Composable
private fun Field(label: String, modifier: Modifier, x: Float, y: Float, color: Color, onMove: (Float, Float) -> Unit) {
    val move by rememberUpdatedState(onMove)
    Box(modifier.semantics { contentDescription = label }.pointerInput(Unit) {
        awaitEachGesture {
            fun go(to: Offset) = move((to.x / size.width).coerceIn(0f, 1f), (to.y / size.height).coerceIn(0f, 1f))
            val down = awaitFirstDown()
            down.consume()
            go(down.position)
            drag(down.id) { it.consume(); go(it.position) }
        }
    }.drawWithKnob(x, y, color))
}

private fun Modifier.drawWithKnob(x: Float, y: Float, color: Color) = drawBehind {
    val r = 11.dp.toPx()
    val inset = r + 3.dp.toPx()
    val at = Offset((x * size.width).coerceIn(inset, size.width - inset), (y * size.height).coerceIn(minOf(inset, size.height / 2), maxOf(size.height - inset, size.height / 2)))
    drawCircle(Color.Black.copy(alpha = 0.18f), r + 1.5.dp.toPx(), at + Offset(0f, 1.dp.toPx()))
    drawCircle(Color.White, r, at)
    drawCircle(color, r - 3.dp.toPx(), at)
}

// endregion
