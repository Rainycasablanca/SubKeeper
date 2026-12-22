package com.subkeeper.app

import com.subkeeper.app.data.BillingCycle
import com.subkeeper.app.data.BillingUnit
import com.subkeeper.app.data.Subscription
import com.subkeeper.app.util.Money
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate

class BillingCycleTest {
    private fun d(s: String) = LocalDate.parse(s)

    @Test fun monthEndDoesNotDrift() {
        val c = BillingCycle(BillingUnit.MONTH)
        val a = d("2026-01-31")
        assertEquals(d("2026-02-28"), c.occurrence(1, a))
        assertEquals(d("2026-03-31"), c.occurrence(2, a))
    }

    @Test fun nextDateOnOrAfter() {
        val c = BillingCycle(BillingUnit.MONTH)
        assertEquals(d("2026-12-15"), c.nextDate(d("2026-12-15"), d("2026-01-15")))
        assertEquals(d("2027-01-15"), c.nextDate(d("2026-12-16"), d("2026-01-15")))
        assertEquals(d("2027-03-01"), c.nextDate(d("2026-12-16"), d("2027-03-01")))
    }

    @Test fun weeklyAndQuarterly() {
        assertEquals(d("2026-12-28"), BillingCycle(BillingUnit.WEEK, 2).nextDate(d("2026-12-20"), d("2026-12-14")))
        assertEquals(d("2027-01-10"), BillingCycle(BillingUnit.MONTH, 3).nextDate(d("2026-12-20"), d("2026-01-10")))
    }

    @Test fun occurrencesInMonth() {
        val list = BillingCycle(BillingUnit.WEEK).occurrences(d("2026-12-01"), d("2027-01-01"), d("2026-11-03"))
        assertEquals(listOf("2026-12-01", "2026-12-08", "2026-12-15", "2026-12-22", "2026-12-29").map(::d), list)
    }

    @Test fun occurrenceCount() {
        val c = BillingCycle(BillingUnit.MONTH)
        assertEquals(0, c.occurrenceCount(d("2026-01-14"), d("2026-01-15")))
        assertEquals(1, c.occurrenceCount(d("2026-01-15"), d("2026-01-15")))
        assertEquals(12, c.occurrenceCount(d("2026-12-20"), d("2026-01-15")))
    }

    @Test fun monthlyFactor() {
        assertEquals(1.0, BillingCycle(BillingUnit.MONTH).monthlyFactor, 1e-9)
        assertEquals(1.0 / 12, BillingCycle(BillingUnit.YEAR).monthlyFactor, 1e-9)
    }

    @Test fun pausedHasNoNextPayment() {
        assertNull(Subscription(isPaused = true).nextPaymentDate())
    }

    @Test fun moneyUsesPlainSymbols() {
        assertEquals("¥30", Money.format(30.0, "CNY"))
        assertEquals("$15.49", Money.format(15.49, "USD").replace(",", ""))
    }
}
