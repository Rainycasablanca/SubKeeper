import Foundation

/// Editable copy of a subscription used by the editor form.
struct SubscriptionDraft {
    /// What everything starts with that is entered by hand.
    static let plainIcon = "creditcard.fill"

    var name = ""
    var priceText = ""
    var currencyCode = AppSettings.defaultCurrency
    var unit: BillingUnit = .month
    var count = 1
    var startDate = Calendar.current.startOfDay(for: .now)
    var category: SubscriptionCategory = .other
    var icon = Self.plainIcon
    var colorHex = "#6366F1"
    var paymentMethod = ""
    var notes = ""
    var urlString = ""
    var isPaused = false
    var isTrial = false
    var reminderEnabled = true
    var reminderDaysBefore = 1

    init(currencyCode: String) {
        self.currencyCode = currencyCode
    }

    init(template: ServiceTemplate) {
        name = template.name
        priceText = Self.priceString(template.price)
        currencyCode = template.currencyCode
        unit = template.unit
        count = template.count
        category = template.category
        icon = template.icon
        colorHex = template.colorHex
        urlString = template.urlString
    }

    init(subscription: Subscription) {
        name = subscription.name
        priceText = Self.priceString(subscription.price)
        currencyCode = subscription.currencyCode
        unit = subscription.cycle.unit
        count = subscription.cycle.count
        startDate = subscription.startDate
        category = subscription.category
        icon = subscription.icon
        colorHex = subscription.colorHex
        paymentMethod = subscription.paymentMethod
        notes = subscription.notes
        urlString = subscription.urlString
        isPaused = subscription.isPaused
        isTrial = subscription.isTrial
        reminderEnabled = subscription.reminderEnabled
        reminderDaysBefore = subscription.reminderDaysBefore
    }

    var cycle: BillingCycle { BillingCycle(unit: unit, count: count) }

    var price: Double? {
        Double(priceText.replacingOccurrences(of: ",", with: ".").trimmingCharacters(in: .whitespaces))
    }

    var trimmedName: String { name.trimmingCharacters(in: .whitespacesAndNewlines) }

    var isValid: Bool {
        guard let price, price >= 0 else { return false }
        return !trimmedName.isEmpty
    }

    var nextPaymentDate: Date { cycle.nextDate(onOrAfter: .now, anchor: startDate) }

    /// A well-known name typed by hand brings its official logo along, as long as no other icon was chosen.
    mutating func adoptKnownLogo() {
        guard icon == Self.plainIcon || icon == adopted?.icon,
              let known = ServiceTemplate.all.first(where: { $0.name.caseInsensitiveCompare(trimmedName) == .orderedSame }) else { return }
        if category == .other || category == adopted?.category { category = known.category }
        if urlString.isEmpty || urlString == adopted?.urlString { urlString = known.urlString }
        (icon, colorHex, adopted) = (known.icon, known.colorHex, known)
    }

    private var adopted: ServiceTemplate?

    func apply(to subscription: Subscription) {
        subscription.name = trimmedName
        subscription.price = price ?? 0
        subscription.currencyCode = currencyCode
        subscription.cycle = cycle
        subscription.startDate = Calendar.current.startOfDay(for: startDate)
        subscription.category = category
        subscription.icon = icon
        subscription.colorHex = colorHex
        subscription.paymentMethod = paymentMethod.trimmingCharacters(in: .whitespaces)
        subscription.notes = notes.trimmingCharacters(in: .whitespacesAndNewlines)
        subscription.urlString = urlString.trimmingCharacters(in: .whitespaces)
        subscription.isPaused = isPaused
        subscription.isTrial = isTrial
        subscription.reminderEnabled = reminderEnabled
        subscription.reminderDaysBefore = reminderDaysBefore
    }

    func makeSubscription() -> Subscription {
        let subscription = Subscription(
            name: trimmedName,
            price: price ?? 0,
            currencyCode: currencyCode,
            cycle: cycle,
            startDate: startDate,
            category: category,
            icon: icon,
            colorHex: colorHex
        )
        apply(to: subscription)
        return subscription
    }

    private static func priceString(_ price: Double) -> String {
        price.rounded() == price ? String(Int(price)) : String(format: "%.2f", price)
    }
}
