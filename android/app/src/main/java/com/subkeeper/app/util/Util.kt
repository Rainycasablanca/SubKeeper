package com.subkeeper.app.util

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import java.text.NumberFormat
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.time.temporal.ChronoUnit
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

enum class AppLanguage(val raw: String) {
    SYSTEM("system"), ZH_HANS("zh-Hans"), ENGLISH("en");

    val title: String
        get() = when (this) {
            SYSTEM -> L10n.t("跟随系统", "Follow System")
            ZH_HANS -> "简体中文"
            ENGLISH -> "English"
        }

    companion object {
        fun from(raw: String?) = entries.firstOrNull { it.raw == raw } ?: SYSTEM
    }
}

/** Runtime language switch. [preference] is Compose state, so every `t()` call recomposes when it changes. */
object L10n {
    var preference by mutableStateOf(AppLanguage.SYSTEM)

    val isEnglish: Boolean
        get() = when (preference) {
            AppLanguage.ENGLISH -> true
            AppLanguage.ZH_HANS -> false
            AppLanguage.SYSTEM -> !Locale.getDefault().language.startsWith("zh")
        }

    val locale: Locale get() = if (isEnglish) Locale.US else Locale.SIMPLIFIED_CHINESE

    fun t(chinese: String, english: String) = if (isEnglish) english else chinese
}

object Money {
    /** Plain symbols in every language, so ¥ never turns into "CN¥". */
    fun symbol(code: String) = when (code) {
        "CNY" -> "¥"
        "USD" -> "$"
        "GBP" -> "£"
        "EUR" -> "€"
        else -> "$code "
    }

    fun format(amount: Double, code: String): String {
        val whole = abs(Math.round(amount) - amount) < 0.005
        val nf = NumberFormat.getNumberInstance(L10n.locale).apply {
            minimumFractionDigits = if (whole) 0 else 2
            maximumFractionDigits = if (whole) 0 else 2
            isGroupingUsed = true
        }
        return (if (amount < -0.005) "-" else "") + symbol(code) + nf.format(abs(amount))
    }

    /** For overviews where cents would only be noise. */
    fun whole(amount: Double, code: String) = format(Math.round(amount).toDouble(), code)

    fun number(value: Double, minFraction: Int, maxFraction: Int): String =
        NumberFormat.getNumberInstance(L10n.locale).apply {
            minimumFractionDigits = minFraction
            maximumFractionDigits = maxFraction
        }.format(value)

    fun percent(fraction: Double) = "${(fraction * 100).roundToInt()}%"
}

object DateText {
    fun daysBetween(from: LocalDate, to: LocalDate) = ChronoUnit.DAYS.between(from, to).toInt()

    fun relative(date: LocalDate, from: LocalDate = LocalDate.now()): String {
        val days = daysBetween(from, date)
        return when {
            days < 0 -> L10n.t("${-days} 天前", "${-days} days ago")
            days == 0 -> L10n.t("今天", "Today")
            days == 1 -> L10n.t("明天", "Tomorrow")
            days == 2 -> L10n.t("后天", "In 2 days")
            else -> L10n.t("$days 天后", "In $days days")
        }
    }

    private fun pattern(date: java.time.temporal.TemporalAccessor, english: String) = DateTimeFormatter.ofPattern(english, Locale.US).format(date)

    /** 12月24日 / Dec 24 */
    fun monthDay(date: LocalDate): String = if (L10n.isEnglish) pattern(date, "MMM d") else "${date.monthValue}月${date.dayOfMonth}日"

    /** 12月24日 星期四 / Thursday, Dec 24 */
    fun today(date: LocalDate = LocalDate.now()): String {
        val weekday = date.dayOfWeek.getDisplayName(TextStyle.FULL, L10n.locale)
        return if (L10n.isEnglish) "$weekday, ${monthDay(date)}" else "${monthDay(date)} $weekday"
    }

    /** Close days are named, further ones are dated: whichever is quicker to grasp. */
    fun near(date: LocalDate, from: LocalDate = LocalDate.now()): String {
        val days = daysBetween(from, date)
        return when {
            days in 0..1 || (days == 2 && !L10n.isEnglish) -> relative(date, from)
            days in 2..6 -> date.dayOfWeek.getDisplayName(TextStyle.SHORT, L10n.locale)
            else -> monthDay(date)
        }
    }

    /** 2月 / February */
    fun monthName(month: YearMonth): String = if (L10n.isEnglish) pattern(month, "MMMM") else "${month.monthValue}月"

    fun monthTitle(month: YearMonth): String = if (L10n.isEnglish) pattern(month, "MMMM yyyy") else "${month.year}年${month.monthValue}月"

    /** 2026/12/24 / 12/24/2026 */
    fun numeric(date: LocalDate): String =
        if (L10n.isEnglish) "${date.monthValue}/${date.dayOfMonth}/${date.year}" else "${date.year}/${date.monthValue}/${date.dayOfMonth}"

    fun full(date: LocalDate): String =
        if (L10n.isEnglish) pattern(date, "EEE, MMMM d, yyyy")
        else "${date.year}年${date.monthValue}月${date.dayOfMonth}日 ${date.dayOfWeek.getDisplayName(TextStyle.SHORT, L10n.locale)}"
}

fun colorFromHex(hex: String): Color {
    val value = hex.trim().removePrefix("#")
    if (value.length != 6) return Color.Gray
    val rgb = value.toLongOrNull(16) ?: return Color.Gray
    return Color(0xFF000000 or rgb)
}

fun Color.toHex(): String {
    fun channel(v: Float) = (v.coerceIn(0f, 1f) * 255).roundToInt()
    return "#%02X%02X%02X".format(channel(red), channel(green), channel(blue))
}
