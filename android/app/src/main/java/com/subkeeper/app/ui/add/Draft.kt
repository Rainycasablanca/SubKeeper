package com.subkeeper.app.ui.add

import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.subkeeper.app.data.BillingCycle
import com.subkeeper.app.data.BillingUnit
import com.subkeeper.app.data.Category
import com.subkeeper.app.data.ServiceTemplate
import com.subkeeper.app.data.Settings
import com.subkeeper.app.data.Subscription
import com.subkeeper.app.data.Templates
import java.time.LocalDate
import java.util.Locale

/** Editable copy of a subscription used by the editor. */
@Stable
class Draft {
    var name by mutableStateOf("")
    var priceText by mutableStateOf("")
    var currency by mutableStateOf(Settings.baseCurrency)
    var unit by mutableStateOf(BillingUnit.MONTH)
    var count by mutableIntStateOf(1)
    var startDate: LocalDate by mutableStateOf(LocalDate.now())
    var category by mutableStateOf(Category.OTHER)
    var icon by mutableStateOf(PLAIN_ICON)
    var colorHex by mutableStateOf("#6366F1")
    var paymentMethod by mutableStateOf("")
    var notes by mutableStateOf("")
    var url by mutableStateOf("")
    var isPaused by mutableStateOf(false)
    var isTrial by mutableStateOf(false)
    var reminderEnabled by mutableStateOf(true)
    var reminderDays by mutableIntStateOf(Settings.defaultReminderDays)
    private var adopted: ServiceTemplate? = null

    val cycle get() = BillingCycle(unit, count)
    val price: Double? get() = priceText.replace(",", ".").trim().toDoubleOrNull()
    val trimmedName get() = name.trim()
    val isValid get() = (price ?: -1.0) >= 0 && trimmedName.isNotEmpty()
    fun nextPayment(today: LocalDate): LocalDate = cycle.nextDate(today, startDate)

    /** A well-known name typed by hand brings its official logo along, as long as no other icon was chosen. */
    fun adoptKnownLogo() {
        if (icon != PLAIN_ICON && icon != adopted?.icon) return
        val known = Templates.known(name) ?: return
        if (category == Category.OTHER || category == adopted?.categoryValue) category = known.categoryValue
        if (url.isEmpty() || url == adopted?.url) url = known.url
        icon = known.icon
        colorHex = known.color
        adopted = known
    }

    fun toSubscription(base: Subscription?): Subscription = (base ?: Subscription()).copy(
        name = trimmedName, price = price ?: 0.0, currencyCode = currency, cycleUnit = unit.raw, cycleCount = count,
        startDate = startDate.toString(), category = category.raw, icon = icon, colorHex = colorHex,
        paymentMethod = paymentMethod.trim(), notes = notes.trim(), urlString = url.trim(),
        isPaused = isPaused, isTrial = isTrial, reminderEnabled = reminderEnabled, reminderDaysBefore = reminderDays,
    )

    companion object {
        /** What everything starts with that is entered by hand. */
        const val PLAIN_ICON = "creditcard.fill"

        private fun priceString(p: Double) = if (Math.rint(p) == p) p.toLong().toString() else "%.2f".format(Locale.US, p)

        fun from(template: ServiceTemplate) = Draft().apply {
            name = template.name; priceText = priceString(template.price); currency = template.currency
            unit = BillingUnit.from(template.unit); count = template.count; category = template.categoryValue
            icon = template.icon; colorHex = template.color; url = template.url
        }

        fun from(s: Subscription) = Draft().apply {
            name = s.name; priceText = priceString(s.price); currency = s.currencyCode; unit = s.cycle.unit; count = s.cycleCount
            startDate = s.start; category = s.categoryValue; icon = s.icon; colorHex = s.colorHex; paymentMethod = s.paymentMethod
            notes = s.notes; url = s.urlString; isPaused = s.isPaused; isTrial = s.isTrial; reminderEnabled = s.reminderEnabled
            reminderDays = s.reminderDaysBefore
        }
    }
}
