package com.subkeeper.app.data

import com.subkeeper.app.util.L10n.t
import kotlinx.serialization.Serializable
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import java.util.UUID

enum class BillingUnit(val raw: String) {
    DAY("day"), WEEK("week"), MONTH("month"), YEAR("year");

    val unitName: String
        get() = when (this) {
            DAY -> t("天", "days")
            WEEK -> t("周", "weeks")
            MONTH -> t("个月", "months")
            YEAR -> t("年", "years")
        }

    val shortName: String
        get() = when (this) {
            DAY -> t("天", "day")
            WEEK -> t("周", "wk")
            MONTH -> t("月", "mo")
            YEAR -> t("年", "yr")
        }

    internal val averageDays: Double
        get() = when (this) {
            DAY -> 1.0
            WEEK -> 7.0
            MONTH -> 365.2425 / 12
            YEAR -> 365.2425
        }

    companion object {
        fun from(raw: String) = entries.firstOrNull { it.raw == raw } ?: MONTH
    }
}

data class BillingCycle(val unit: BillingUnit, val count: Int = 1) {
    val safeCount: Int get() = maxOf(1, count)

    val title: String
        get() {
            val c = safeCount
            if (c == 1) return when (unit) {
                BillingUnit.DAY -> t("每天", "Daily")
                BillingUnit.WEEK -> t("每周", "Weekly")
                BillingUnit.MONTH -> t("每月", "Monthly")
                BillingUnit.YEAR -> t("每年", "Yearly")
            }
            if (unit == BillingUnit.MONTH && c == 3) return t("每季度", "Quarterly")
            if (unit == BillingUnit.MONTH && c == 6) return t("每半年", "Every 6 months")
            return t("每 $c ${unit.unitName}", "Every $c ${unit.unitName}")
        }

    val suffix: String
        get() {
            val c = safeCount
            if (c == 1) return "/${unit.shortName}"
            if (unit == BillingUnit.MONTH && c == 3) return t("/季", "/qtr")
            if (unit == BillingUnit.MONTH && c == 6) return t("/半年", "/6 mo")
            return "/$c${unit.unitName}"
        }

    /** Multiply a per-cycle price by this to get the average monthly cost. */
    val monthlyFactor: Double get() = (365.2425 / 12) / (unit.averageDays * safeCount)

    /** Always offsets from the anchor so month-end dates don't drift (Jan 31 → Feb 28 → Mar 31). */
    fun occurrence(index: Int, anchor: LocalDate): LocalDate {
        val n = index.toLong() * safeCount
        return when (unit) {
            BillingUnit.DAY -> anchor.plusDays(n)
            BillingUnit.WEEK -> anchor.plusDays(n * 7)
            BillingUnit.MONTH -> anchor.plusMonths(n)
            BillingUnit.YEAR -> anchor.plusYears(n)
        }
    }

    /** Index of the first occurrence on or after [reference]. */
    fun firstIndex(onOrAfter: LocalDate, anchor: LocalDate): Int {
        if (!onOrAfter.isAfter(anchor)) return 0
        val elapsed = when (unit) {
            BillingUnit.DAY -> ChronoUnit.DAYS.between(anchor, onOrAfter)
            BillingUnit.WEEK -> ChronoUnit.DAYS.between(anchor, onOrAfter) / 7
            BillingUnit.MONTH -> ChronoUnit.MONTHS.between(anchor, onOrAfter)
            BillingUnit.YEAR -> ChronoUnit.YEARS.between(anchor, onOrAfter)
        }
        var index = maxOf(0L, elapsed / safeCount - 1).toInt()
        while (occurrence(index, anchor).isBefore(onOrAfter)) index++
        return index
    }

    fun nextDate(onOrAfter: LocalDate, anchor: LocalDate): LocalDate = occurrence(firstIndex(onOrAfter, anchor), anchor)

    /** Occurrences in `[start, end)`. */
    fun occurrences(start: LocalDate, end: LocalDate, anchor: LocalDate): List<LocalDate> {
        var index = firstIndex(start, anchor)
        val dates = mutableListOf<LocalDate>()
        while (dates.size < 1000) {
            val date = occurrence(index, anchor)
            if (!date.isBefore(end)) break
            dates += date
            index++
        }
        return dates
    }

    /** Number of occurrences from the anchor up to and including [date]. */
    fun occurrenceCount(through: LocalDate, anchor: LocalDate): Int {
        if (through.isBefore(anchor)) return 0
        val next = firstIndex(through, anchor)
        return if (occurrence(next, anchor) == through) next + 1 else next
    }
}

enum class Category(val raw: String, val colorHex: String) {
    VIDEO("video", "#F43F5E"),
    MUSIC("music", "#EC4899"),
    AI("ai", "#8B5CF6"),
    PRODUCTIVITY("productivity", "#3B82F6"),
    CLOUD("cloud", "#06B6D4"),
    GAMING("gaming", "#22C55E"),
    EDUCATION("education", "#F59E0B"),
    HEALTH("health", "#10B981"),
    READING("reading", "#A16207"),
    LIFESTYLE("lifestyle", "#F97316"),
    TELECOM("telecom", "#0284C7"),
    INSURANCE("insurance", "#2563EB"),
    CARD("card", "#0F766E"),
    OTHER("other", "#64748B");

    val title: String
        get() = when (this) {
            VIDEO -> t("影音娱乐", "Video")
            MUSIC -> t("音乐", "Music")
            AI -> t("AI 工具", "AI Tools")
            PRODUCTIVITY -> t("效率办公", "Productivity")
            CLOUD -> t("云存储", "Cloud Storage")
            GAMING -> t("游戏", "Gaming")
            EDUCATION -> t("学习", "Education")
            HEALTH -> t("健康运动", "Health & Fitness")
            READING -> t("阅读资讯", "Reading")
            LIFESTYLE -> t("生活服务", "Lifestyle")
            TELECOM -> t("通讯话费", "Phone Plans")
            INSURANCE -> t("保险", "Insurance")
            CARD -> t("信用卡年费", "Card Annual Fees")
            OTHER -> t("其他", "Other")
        }

    /** SF Symbol name, mapped to a Material icon in the UI layer. */
    val symbol: String
        get() = when (this) {
            VIDEO -> "play.rectangle.fill"
            MUSIC -> "music.note"
            AI -> "sparkles"
            PRODUCTIVITY -> "briefcase.fill"
            CLOUD -> "icloud.fill"
            GAMING -> "gamecontroller.fill"
            EDUCATION -> "graduationcap.fill"
            HEALTH -> "heart.fill"
            READING -> "book.fill"
            LIFESTYLE -> "bag.fill"
            TELECOM -> "antenna.radiowaves.left.and.right"
            INSURANCE -> "shield.lefthalf.filled"
            CARD -> "creditcard.fill"
            OTHER -> "square.grid.2x2.fill"
        }

    companion object {
        fun from(raw: String) = entries.firstOrNull { it.raw == raw } ?: OTHER
    }
}

/** Stored form. Dates are ISO `yyyy-MM-dd` strings; [createdAt] is epoch millis. */
@Serializable
data class Subscription(
    val id: String = UUID.randomUUID().toString(),
    val name: String = "",
    val price: Double = 0.0,
    val currencyCode: String = "CNY",
    val cycleUnit: String = "month",
    val cycleCount: Int = 1,
    /** First billing date. For a free trial this is the day the trial ends and billing starts. */
    val startDate: String = LocalDate.now().toString(),
    val category: String = "other",
    val icon: String = "creditcard.fill",
    val colorHex: String = "#6366F1",
    val paymentMethod: String = "",
    val notes: String = "",
    val urlString: String = "",
    val isPaused: Boolean = false,
    val isTrial: Boolean = false,
    val reminderEnabled: Boolean = true,
    val reminderDaysBefore: Int = 1,
    val createdAt: Long = System.currentTimeMillis(),
) {
    val cycle: BillingCycle get() = BillingCycle(BillingUnit.from(cycleUnit), cycleCount)
    val categoryValue: Category get() = Category.from(category)
    val start: LocalDate get() = runCatching { LocalDate.parse(startDate) }.getOrElse { LocalDate.now() }

    val url: String?
        get() {
            val trimmed = urlString.trim()
            if (trimmed.isEmpty()) return null
            return if ("://" in trimmed) trimmed else "https://$trimmed"
        }

    fun isTrialActive(today: LocalDate = LocalDate.now()) = isTrial && start.isAfter(today)

    fun nextPaymentDate(today: LocalDate = LocalDate.now()): LocalDate? =
        if (isPaused) null else cycle.nextDate(today, start)

    fun upcomingPayments(count: Int, today: LocalDate = LocalDate.now()): List<LocalDate> {
        if (isPaused) return emptyList()
        val first = cycle.firstIndex(today, start)
        return (first until first + count).map { cycle.occurrence(it, start) }
    }

    fun payments(from: LocalDate, until: LocalDate): List<LocalDate> =
        if (isPaused) emptyList() else cycle.occurrences(from, until, start)

    fun convertedPrice(currency: String) = Rates.convert(price, currencyCode, currency)
    fun monthlyCost(currency: String) = convertedPrice(currency) * cycle.monthlyFactor
    fun yearlyCost(currency: String) = monthlyCost(currency) * 12

    /** Amount paid so far in the subscription's own currency. */
    fun totalSpent(today: LocalDate = LocalDate.now()) = cycle.occurrenceCount(today, start) * price
}

@Serializable
data class ServiceTemplate(
    val name: String,
    val price: Double,
    val currency: String,
    val unit: String = "month",
    val count: Int = 1,
    val category: String,
    val icon: String,
    val color: String,
    val url: String = "",
    /** Sub-heading in the add screen, e.g. the card issuer. Empty for most services. */
    val group: String = "",
) {
    val cycle: BillingCycle get() = BillingCycle(BillingUnit.from(unit), count)
    val categoryValue: Category get() = Category.from(category)

    companion object {
        const val CHINA_GROUP = "CN"
        const val US_GROUP = "US"
        const val US_AUTO_GROUP = "US-auto"
        const val US_HEALTH_GROUP = "US-health"

        fun groupTitle(key: String): String = when (key) {
            CHINA_GROUP -> t("国内", "China")
            US_GROUP -> t("美国", "United States")
            US_AUTO_GROUP -> t("美国 · 车险 / 房屋险", "US · Auto & Home")
            US_HEALTH_GROUP -> t("美国 · 医疗险", "US · Health")
            else -> key
        }
    }
}

object Currencies {
    /** The app supports these four currencies only. */
    val codes = listOf("CNY", "USD", "GBP", "EUR")

    fun isSupported(code: String) = code in codes

    fun name(code: String): String = when (code) {
        "CNY" -> t("人民币", "Chinese Yuan")
        "USD" -> t("美元", "US Dollar")
        "GBP" -> t("英镑", "British Pound")
        "EUR" -> t("欧元", "Euro")
        else -> code
    }
}
