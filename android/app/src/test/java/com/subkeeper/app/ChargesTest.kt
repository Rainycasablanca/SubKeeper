package com.subkeeper.app

import com.subkeeper.app.data.AllContents
import com.subkeeper.app.data.AllSort
import com.subkeeper.app.data.Charges
import com.subkeeper.app.data.MonthGrid
import com.subkeeper.app.data.Subscription
import com.subkeeper.app.data.YearPlan
import com.subkeeper.app.util.AppLanguage
import com.subkeeper.app.util.DateText
import com.subkeeper.app.util.L10n
import com.subkeeper.app.util.Money
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth

class ChargesTest {
    private val today = LocalDate.parse("2026-12-24")
    private fun s(name: String, start: String, unit: String = "month", price: Double = 10.0, icon: String = "logo:x", paused: Boolean = false, category: String = "video", trial: Boolean = false) =
        Subscription(id = name, name = name, price = price, startDate = start, cycleUnit = unit, icon = icon, isPaused = paused, category = category, isTrial = trial)

    @Before fun chinese() { L10n.preference = AppLanguage.ZH_HANS }

    @Test fun nearAndLaterCoverEverythingActive() {
        val list = listOf(s("A", "2026-01-25"), s("B", "2026-03-14", "year"), s("C", "2026-12-20", "week"), s("D", "2026-01-26", paused = true))
        assertEquals(listOf("A", "C", "C", "C", "C"), Charges.near(list, today).map { it.subscription.name }.sorted())
        assertEquals(LocalDate.parse("2026-12-25"), Charges.near(list, today).first().date)
        assertEquals(listOf("B"), Charges.later(list, today).map { it.subscription.name })
    }

    /** What was paid before a pause stays in the calendar, nothing new appears. */
    @Test fun pausedKeepsItsPast() {
        val list = listOf(s("A", "2026-01-10", paused = true))
        assertEquals(1, Charges.month(list, YearMonth.of(2026, 12), today).size)
        assertEquals(0, Charges.month(list, YearMonth.of(2027, 1), today).size)
    }

    @Test fun yearStartsWithThisMonth() {
        val plan = YearPlan(listOf(s("A", "2026-03-14", "year", 1200.0), s("B", "2026-01-02")), 0, "CNY", today)
        assertEquals(YearMonth.of(2026, 12), plan.months.first().month)
        assertEquals(12, plan.months.size)
        assertEquals(YearMonth.of(2027, 3), plan.months[plan.peak].month)
        assertEquals(1200.0 + 12 * 10, plan.total, 0.001)
    }

    @Test fun gridFillsWholeWeeks() {
        val grid = MonthGrid(YearMonth.of(2026, 12), DayOfWeek.MONDAY).weeks
        assertEquals(5, grid.size)
        assertTrue(grid.all { it.size == 7 })
        assertNull(grid[0][0])
        assertEquals(LocalDate.parse("2026-12-01"), grid[0][1])
        assertEquals(LocalDate.parse("2026-12-24"), grid[3][3])
        assertEquals(6, MonthGrid(YearMonth.of(2026, 8), DayOfWeek.SUNDAY).weeks.size)
    }

    @Test fun walletHoldsOnlyActiveCards() {
        val list = listOf(
            s("卡", "2026-03-14", "year", 895.0, "card:a", category = "card"), s("停用的卡", "2026-03-14", "year", 895.0, "card:b", paused = true, category = "card"),
            s("便宜", "2026-01-25", price = 5.0), s("贵", "2026-01-25", price = 50.0), s("音乐", "2026-01-25", price = 100.0, category = "music"),
        )
        val all = AllContents(list, AllSort.CATEGORY, "", "CNY", today)
        assertEquals(listOf("卡"), all.cards.map { it.name })
        assertEquals(listOf("音乐", "影音娱乐", "已暂停"), all.groups.map { it.title })
        assertEquals(listOf("贵", "便宜"), all.groups[1].items.map { it.name })
        assertEquals(listOf("音乐"), AllContents(list, AllSort.CATEGORY, "音", "CNY", today).groups.first().items.map { it.name })
        assertTrue(AllContents(list, AllSort.PRICE, "没有", "CNY", today).isEmpty)
    }

    @Test fun datesReadNaturally() {
        assertEquals("明天", DateText.near(today.plusDays(1), today))
        assertEquals("后天", DateText.near(today.plusDays(2), today))
        assertEquals("1月16日", DateText.near(LocalDate.parse("2027-01-16"), today))
        assertEquals("2026/12/24", DateText.numeric(today))
        assertEquals("¥6,852", Money.whole(6852.4, "CNY"))
        L10n.preference = AppLanguage.ENGLISH
        assertEquals("In 2 days", DateText.relative(today.plusDays(2), today))
        assertEquals("Thursday, Dec 24", DateText.today(today))
        assertEquals("December", DateText.monthName(YearMonth.of(2026, 12)))
    }
}
