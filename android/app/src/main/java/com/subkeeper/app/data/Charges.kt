package com.subkeeper.app.data

import com.subkeeper.app.util.L10n
import com.subkeeper.app.util.L10n.t
import com.subkeeper.app.util.Money
import java.text.Collator
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.time.temporal.WeekFields
import java.util.Locale

/** One payment on one day. */
data class Charge(val subscription: Subscription, val date: LocalDate) {
    val id: String get() = "${subscription.id}-${date.toEpochDay()}"

    fun amount(currency: String) = subscription.convertedPrice(currency)

    /** The first real payment after a free trial. */
    fun endsTrial(today: LocalDate = LocalDate.now()) = subscription.isTrialActive(today) && date == subscription.start
}

/** Names in the order of the current language, Chinese by pinyin. */
object ByName : Comparator<Subscription> {
    private var made: Pair<Locale, Collator>? = null

    override fun compare(a: Subscription, b: Subscription): Int {
        val collator = made?.takeIf { it.first == L10n.locale }?.second ?: Collator.getInstance(L10n.locale).also { made = L10n.locale to it }
        return collator.compare(a.name, b.name)
    }
}

object Charges {
    const val NEAR_DAYS = 30L

    /** Every payment in the next 30 days. */
    fun near(list: List<Subscription>, today: LocalDate = LocalDate.now()) = between(list, today, today.plusDays(NEAR_DAYS), today)

    /** The next payment of everything that isn't due within 30 days, so nothing active is ever missing. */
    fun later(list: List<Subscription>, today: LocalDate = LocalDate.now()): List<Charge> = sorted(
        list.mapNotNull { s -> s.nextPaymentDate(today)?.takeIf { !it.isBefore(today.plusDays(NEAR_DAYS)) }?.let { Charge(s, it) } },
    )

    fun month(list: List<Subscription>, month: YearMonth, today: LocalDate = LocalDate.now()) =
        between(list, month.atDay(1), month.plusMonths(1).atDay(1), today)

    /** Payments in `[from, until)`. Paused subscriptions keep the payments they already made but get no new ones. */
    fun between(list: List<Subscription>, from: LocalDate, until: LocalDate, today: LocalDate = LocalDate.now()): List<Charge> = sorted(
        list.flatMap { s -> s.cycle.occurrences(from, until, s.start).filter { !s.isPaused || it.isBefore(today) }.map { Charge(s, it) } },
    )

    fun total(charges: List<Charge>, currency: String) = charges.sumOf { it.amount(currency) }

    private fun sorted(charges: List<Charge>) = charges.sortedWith { a, b -> a.date.compareTo(b.date).takeIf { it != 0 } ?: ByName.compare(a.subscription, b.subscription) }
}

/** Twelve months in a row. Page 0 starts with this month, page -1 holds the twelve before it. */
class YearPlan(list: List<Subscription>, page: Int, currency: String, today: LocalDate = LocalDate.now()) {
    data class Month(val month: YearMonth, val total: Double)

    val months: List<Month> = (0L until 12).map { index ->
        val month = YearMonth.from(today).plusMonths(page * 12 + index)
        Month(month, Charges.total(Charges.month(list, month, today), currency))
    }
    val total: Double get() = months.sumOf { it.total }

    /** The most expensive one: that is the one worth knowing about. */
    val peak: Int get() = months.indices.maxByOrNull { months[it].total } ?: 0
}

/** The days of one month laid out in weeks, with empty places before the first and after the last day. */
class MonthGrid(month: YearMonth, firstDay: DayOfWeek) {
    val weeks: List<List<LocalDate?>>

    init {
        val leading = Math.floorMod(month.atDay(1).dayOfWeek.value - firstDay.value, 7)
        val days = List<LocalDate?>(leading) { null } + (1..month.lengthOfMonth()).map { month.atDay(it) }
        weeks = days.chunked(7).map { it + List(7 - it.size) { null } }
    }

    companion object {
        /** Monday first in Chinese, the region's own habit otherwise. */
        val firstDay: DayOfWeek get() = if (L10n.isEnglish) WeekFields.of(Locale.getDefault()).firstDayOfWeek else DayOfWeek.MONDAY
    }
}

enum class AllSort(val raw: String) {
    CATEGORY("category"), NEXT_PAYMENT("nextPayment"), PRICE("price"), NAME("name"), RECENT("recent");

    val title: String
        get() = when (this) {
            CATEGORY -> t("按类别", "By category")
            NEXT_PAYMENT -> t("下次扣费", "Next payment")
            PRICE -> t("每月花费", "Monthly cost")
            NAME -> t("名称", "Name")
            RECENT -> t("最近添加", "Recently added")
        }

    companion object {
        fun from(raw: String?) = entries.firstOrNull { it.raw == raw } ?: CATEGORY
    }
}

val Subscription.isCard: Boolean get() = icon.startsWith("card:")

/** What the subscriptions page shows: real cards in a wallet, everything else in plain lists. */
class AllContents(list: List<Subscription>, sort: AllSort, search: String, currency: String, today: LocalDate = LocalDate.now()) {
    class Group(val title: String, val items: List<Subscription>, val amount: Double? = null, val share: String = "")

    /** Active credit cards with a real face. Nothing else belongs in a wallet. */
    val cards: List<Subscription>
    val groups: List<Group>
    val isEmpty: Boolean get() = cards.isEmpty() && groups.isEmpty()

    init {
        val query = search.trim()
        val matches = list.filter { s -> query.isEmpty() || listOf(s.name, s.notes, s.categoryValue.title).any { it.contains(query, true) } }
        val overall = maxOf(list.filter { !it.isPaused }.sumOf { it.monthlyCost(currency) }, 0.01)
        val (inWallet, rest) = matches.filter { !it.isPaused }.partition { it.isCard }
        cards = inWallet.sortedWith(order(if (sort == AllSort.CATEGORY) AllSort.NEXT_PAYMENT else sort, currency, today))
        val groups = mutableListOf<Group>()
        if (sort == AllSort.CATEGORY) {
            rest.groupBy { it.categoryValue }
                .map { (category, items) ->
                    val amount = items.sumOf { it.monthlyCost(currency) }
                    Group(category.title, items.sortedWith(order(AllSort.PRICE, currency, today)), amount, Money.percent(amount / overall))
                }
                .sortedWith(compareByDescending<Group> { it.amount }.thenBy { it.title })
                .let(groups::addAll)
        } else if (rest.isNotEmpty()) {
            groups += Group(t("订阅", "Subscriptions"), rest.sortedWith(order(sort, currency, today)), rest.sumOf { it.monthlyCost(currency) })
        }
        val paused = matches.filter { it.isPaused }.sortedWith(ByName)
        if (paused.isNotEmpty()) groups += Group(t("已暂停", "Paused"), paused)
        this.groups = groups
    }

    companion object {
        /** Ties are settled by name, so two subscriptions at the same price never trade places. */
        fun order(sort: AllSort, currency: String, today: LocalDate): Comparator<Subscription> = when (sort) {
            AllSort.NEXT_PAYMENT -> compareBy<Subscription> { it.nextPaymentDate(today) ?: LocalDate.MAX }.then(ByName)
            AllSort.CATEGORY, AllSort.PRICE -> compareByDescending<Subscription> { it.monthlyCost(currency) }.then(ByName)
            AllSort.NAME -> ByName
            AllSort.RECENT -> compareByDescending<Subscription> { it.createdAt }.then(ByName)
        }
    }
}
