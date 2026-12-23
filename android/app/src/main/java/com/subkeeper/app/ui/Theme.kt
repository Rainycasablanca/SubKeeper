package com.subkeeper.app.ui

import android.graphics.Color.HSVToColor
import android.graphics.Color.colorToHSV
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import com.subkeeper.app.data.Settings
import com.subkeeper.app.util.L10n.t
import com.subkeeper.app.util.colorFromHex

@Immutable
data class Palette(
    val groupedBackground: Color,
    val card: Color,
    val fill: Color,
    val label: Color,
    val secondary: Color,
    val tertiary: Color,
    val separator: Color,
    /** Raised thumb of a segmented control. */
    val segment: Color,
)

private val LightPalette = Palette(
    groupedBackground = Color(0xFFF2F2F7), card = Color.White, fill = Color(0x1F787880),
    label = Color(0xFF000000), secondary = Color(0x993C3C43), tertiary = Color(0x4D3C3C43), separator = Color(0x4A3C3C43),
    segment = Color.White,
)
private val DarkPalette = Palette(
    groupedBackground = Color(0xFF000000), card = Color(0xFF1C1C1E), fill = Color(0x3D767680),
    label = Color.White, secondary = Color(0x99EBEBF5), tertiary = Color(0x4DEBEBF5), separator = Color(0x99545458),
    segment = Color(0xFF636366),
)

val LocalPalette = staticCompositionLocalOf { LightPalette }

object AppTheme {
    val palette: Palette @Composable get() = LocalPalette.current
    val accent: Color get() = colorFromHex(Settings.themeHex)

    /** Three-stop gradient from the accent: a deeper shade, the accent, then a lighter neighbouring hue. */
    fun heroBrush(): Brush = Brush.linearGradient(
        listOf(shifted(-0.03f, -0.12f), accent, shifted(0.05f, 0.08f)),
        start = Offset.Zero, end = Offset.Infinite,
    )

    private fun shifted(dh: Float, db: Float): Color {
        val hsv = FloatArray(3)
        colorToHSV(accent.toArgb(), hsv)
        hsv[0] = ((hsv[0] / 360f + dh + 1f) % 1f) * 360f
        hsv[2] = (hsv[2] + db).coerceIn(0f, 1f)
        return Color(HSVToColor(hsv))
    }

    data class Preset(val zh: String, val en: String, val hex: String) {
        val title: String get() = t(zh, en)
    }

    val accentPresets = listOf(
        Preset("湖水青", "Teal", "#0E8A9E"),
        Preset("天空蓝", "Blue", "#007AFF"),
        Preset("靛蓝", "Indigo", "#4F46E5"),
        Preset("经典紫", "Purple", "#7C3AED"),
        Preset("玫红", "Rose", "#E11D48"),
        Preset("活力橙", "Orange", "#F97316"),
        Preset("森林绿", "Green", "#16A34A"),
        Preset("石墨", "Graphite", "#334155"),
    )

    fun themeName(hex: String) = accentPresets.firstOrNull { it.hex.equals(hex, true) }?.title ?: t("自定义", "Custom")

    val swatches = listOf(
        "#6366F1", "#8B5CF6", "#EC4899", "#F43F5E", "#EF4444", "#F97316",
        "#F59E0B", "#84CC16", "#22C55E", "#10B981", "#14B8A6", "#06B6D4",
        "#0EA5E9", "#3B82F6", "#1E293B", "#64748B",
    )

    val symbols = listOf(
        "creditcard.fill", "play.rectangle.fill", "tv.fill", "film.fill", "music.note", "headphones",
        "sparkles", "brain.head.profile", "cpu.fill", "terminal.fill", "chevron.left.forwardslash.chevron.right", "paintbrush.pointed.fill",
        "icloud.fill", "externaldrive.fill", "lock.shield.fill", "key.fill", "gamecontroller.fill", "trophy.fill",
        "book.fill", "newspaper.fill", "graduationcap.fill", "character.book.closed.fill", "heart.fill", "figure.run",
        "dumbbell.fill", "leaf.fill", "cart.fill", "bag.fill", "car.fill", "fork.knife",
        "house.fill", "bolt.fill", "wifi", "phone.fill", "envelope.fill", "camera.fill",
        "photo.fill", "globe", "airplane", "pawprint.fill", "gift.fill", "star.fill",
    )

    val paymentMethods: List<String>
        get() = listOf(
            t("支付宝", "Alipay"), t("微信支付", "WeChat Pay"), "Apple Pay", "Google Pay",
            t("信用卡", "Credit card"), t("储蓄卡", "Debit card"), "PayPal",
        )
}

@Composable
fun SubKeeperTheme(content: @Composable () -> Unit) {
    val dark = isSystemInDarkTheme()
    val accent = AppTheme.accent
    val scheme = if (dark) darkColorScheme(primary = accent, secondary = accent, background = Color.Black, surface = Color(0xFF1C1C1E))
    else lightColorScheme(primary = accent, secondary = accent, background = Color(0xFFF2F2F7), surface = Color.White)
    CompositionLocalProvider(LocalPalette provides if (dark) DarkPalette else LightPalette) {
        MaterialTheme(colorScheme = scheme, content = content)
    }
}
