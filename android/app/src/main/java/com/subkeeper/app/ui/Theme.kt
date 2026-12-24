package com.subkeeper.app.ui

import android.app.Activity
import android.graphics.Color.HSVToColor
import android.graphics.Color.colorToHSV
import android.provider.Settings.Global
import androidx.compose.foundation.LocalOverscrollFactory
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.text.selection.LocalTextSelectionColors
import androidx.compose.foundation.text.selection.TextSelectionColors
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.Density
import androidx.core.view.WindowCompat
import com.subkeeper.app.data.Settings
import com.subkeeper.app.util.L10n.t
import com.subkeeper.app.util.colorFromHex

/** Colors of the iOS app. Tiles are white on a light gray page, or a step lighter than black in the dark. */
@Immutable
data class Palette(
    val isDark: Boolean,
    /** Behind everything. */
    val page: Color,
    /** Tiles and list groups. */
    val surface: Color,
    /** Quiet shapes: idle bars, search fields. */
    val fill: Color,
    val label: Color,
    val secondary: Color,
    val tertiary: Color,
    val separator: Color,
    /** Raised thumb of a segmented control. */
    val segment: Color,
    val accent: Color,
    /** Text on top of the accent. */
    val onAccent: Color,
    /** A payment that needs attention, a step quieter than the system's orange. */
    val soon: Color,
    val red: Color,
    val green: Color,
)

private fun palette(dark: Boolean, themeHex: String): Palette {
    val accent = accentFor(themeHex, dark)
    val onAccent = if (accent.luma > 0.72f) Color(0xFF141414) else Color.White
    return if (dark) Palette(
        isDark = true, page = Color.Black, surface = Color(0xFF1C1C1E), fill = Color(0xFF2C2C2E), label = Color.White,
        secondary = Color(0xFF98989F), tertiary = Color(0xFF636366), separator = Color(0x99545458), segment = Color(0xFF636366),
        accent = accent, onAccent = onAccent, soon = Color(0xFFDDA75B), red = Color(0xFFFF453A), green = Color(0xFF30D158),
    ) else Palette(
        isDark = false, page = Color(0xFFF5F5F7), surface = Color.White, fill = Color(0xFFE8E8ED), label = Color.Black,
        secondary = Color(0xFF6E6E73), tertiary = Color(0xFFAEAEB2), separator = Color(0x4A3C3C43), segment = Color.White,
        accent = accent, onAccent = onAccent, soon = Color(0xFFA66A1B), red = Color(0xFFFF3B30), green = Color(0xFF34C759),
    )
}

private val Color.luma get() = 0.299f * red + 0.587f * green + 0.114f * blue

/** The chosen color, lifted in dark mode so that black or deep blue text stays readable there. */
private fun accentFor(hex: String, dark: Boolean): Color {
    val base = colorFromHex(hex)
    if (!dark) return base
    val hsv = FloatArray(3)
    colorToHSV(base.toArgb(), hsv)
    hsv[1] = hsv[1] * if (hsv[2] > 0.8f) 0.96f else 0.72f
    hsv[2] = maxOf(hsv[2], 0.86f)
    return Color(HSVToColor(hsv))
}

val LocalPalette = staticCompositionLocalOf { palette(false, Settings.DEFAULT_ACCENT) }

/** True when the system's animations are switched off. Things then change place without travelling. */
val LocalReduceMotion = staticCompositionLocalOf { false }

object AppTheme {
    val palette: Palette @Composable get() = LocalPalette.current
    val accent: Color @Composable get() = LocalPalette.current.accent

    data class Preset(val zh: String, val en: String, val hex: String) {
        val title: String get() = t(zh, en)
    }

    val accentPresets = listOf(
        Preset("蓝色", "Blue", "#007AFF"),
        Preset("海蓝", "Ocean", "#0F7DBE"),
        Preset("湖水青", "Teal", "#0E8A9E"),
        Preset("靛蓝", "Indigo", "#4F46E5"),
        Preset("经典紫", "Purple", "#7C3AED"),
        Preset("玫红", "Rose", "#E11D48"),
        Preset("活力橙", "Orange", "#F97316"),
        Preset("森林绿", "Green", "#16A34A"),
        Preset("石墨", "Graphite", "#334155"),
    )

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
            t("支付宝", "Alipay"), t("微信支付", "WeChat Pay"), "Google Pay", "Samsung Pay", "Apple Pay",
            t("信用卡", "Credit card"), t("储蓄卡", "Debit card"), "PayPal",
        )
}

@Composable
fun SubKeeperTheme(content: @Composable () -> Unit) {
    val dark = isSystemInDarkTheme()
    val hex = Settings.themeHex
    val palette = remember(dark, hex) { palette(dark, hex) }
    val view = LocalView.current
    val context = LocalContext.current
    val density = LocalDensity.current
    val reduceMotion = remember(context) { Global.getFloat(context.contentResolver, Global.ANIMATOR_DURATION_SCALE, 1f) == 0f }
    // The activity stays alive when the phone turns dark, so its status bar has to be told.
    if (!view.isInEditMode) SideEffect {
        (view.context as? Activity)?.window?.let { window ->
            WindowCompat.getInsetsController(window, view).apply {
                isAppearanceLightStatusBars = !dark
                isAppearanceLightNavigationBars = !dark
            }
        }
    }
    val scheme = if (dark) darkColorScheme(primary = palette.accent, background = palette.page, surface = palette.surface)
    else lightColorScheme(primary = palette.accent, background = palette.page, surface = palette.surface)
    MaterialTheme(colorScheme = scheme) {
        CompositionLocalProvider(
            LocalPalette provides palette,
            LocalReduceMotion provides reduceMotion,
            LocalOverscrollFactory provides remember { RubberBandFactory() },
            LocalTextSelectionColors provides TextSelectionColors(palette.accent, palette.accent.copy(alpha = 0.3f)),
            // Large system text is respected up to the point where figures would no longer fit their tiles.
            LocalDensity provides Density(density.density, density.fontScale.coerceIn(0.85f, 1.3f)),
            content = content,
        )
    }
}
