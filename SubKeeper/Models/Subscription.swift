import Foundation
import SwiftData
import SwiftUI

@Model
final class Subscription {
    var id: UUID = UUID()
    var name: String = ""
    var price: Double = 0
    var currencyCode: String = "CNY"
    var cycleUnitRaw: String = BillingUnit.month.rawValue
    var cycleCount: Int = 1
    /// First billing date. For a free trial this is the day the trial ends and billing starts.
    var startDate: Date = Date()
    var categoryRaw: String = SubscriptionCategory.other.rawValue
    var icon: String = "creditcard.fill"
    var colorHex: String = "#6366F1"
    var paymentMethod: String = ""
    var notes: String = ""
    var urlString: String = ""
    var isPaused: Bool = false
    var isTrial: Bool = false
    var reminderEnabled: Bool = true
    var reminderDaysBefore: Int = 1
    var createdAt: Date = Date()

    init(
        name: String,
        price: Double,
        currencyCode: String,
        cycle: BillingCycle,
        startDate: Date,
        category: SubscriptionCategory,
        icon: String,
        colorHex: String,
        paymentMethod: String = "",
        notes: String = "",
        urlString: String = "",
        isPaused: Bool = false,
        isTrial: Bool = false,
        reminderEnabled: Bool = true,
        reminderDaysBefore: Int = 1
    ) {
        self.name = name
        self.price = price
        self.currencyCode = currencyCode
        self.cycleUnitRaw = cycle.unit.rawValue
        self.cycleCount = cycle.count
        self.startDate = startDate
        self.categoryRaw = category.rawValue
        self.icon = icon
        self.colorHex = colorHex
        self.paymentMethod = paymentMethod
        self.notes = notes
        self.urlString = urlString
        self.isPaused = isPaused
        self.isTrial = isTrial
        self.reminderEnabled = reminderEnabled
        self.reminderDaysBefore = reminderDaysBefore
    }
}

extension Subscription {
    var cycle: BillingCycle {
        get { BillingCycle(unit: BillingUnit(rawValue: cycleUnitRaw) ?? .month, count: cycleCount) }
        set {
            cycleUnitRaw = newValue.unit.rawValue
            cycleCount = newValue.count
        }
    }

    var category: SubscriptionCategory {
        get { SubscriptionCategory(rawValue: categoryRaw) ?? .other }
        set { categoryRaw = newValue.rawValue }
    }

    var color: Color { Color(hex: colorHex) }

    var url: URL? {
        let trimmed = urlString.trimmingCharacters(in: .whitespaces)
        guard !trimmed.isEmpty else { return nil }
        return URL(string: trimmed.contains("://") ? trimmed : "https://\(trimmed)")
    }

    func isTrialActive(now: Date = .now) -> Bool {
        isTrial && Calendar.current.startOfDay(for: startDate) > Calendar.current.startOfDay(for: now)
    }

    func nextPaymentDate(from now: Date = .now) -> Date? {
        guard !isPaused else { return nil }
        return cycle.nextDate(onOrAfter: now, anchor: startDate)
    }

    func upcomingPayments(count: Int, from now: Date = .now) -> [Date] {
        guard !isPaused else { return [] }
        let first = cycle.firstIndex(onOrAfter: now, anchor: startDate)
        return (first..<(first + count)).map { cycle.occurrence($0, anchor: startDate) }
    }

    func payments(in interval: DateInterval) -> [Date] {
        guard !isPaused else { return [] }
        return cycle.occurrences(in: interval, anchor: startDate)
    }

    func convertedPrice(in currency: String) -> Double {
        CurrencyConverter.convert(price, from: currencyCode, to: currency)
    }

    func monthlyCost(in currency: String) -> Double {
        convertedPrice(in: currency) * cycle.monthlyFactor
    }

    func yearlyCost(in currency: String) -> Double {
        monthlyCost(in: currency) * 12
    }

    /// Amount paid so far in the subscription's own currency.
    func totalSpent(asOf now: Date = .now) -> Double {
        Double(cycle.occurrenceCount(through: now, anchor: startDate)) * price
    }

    var reminderSignature: String {
        "\(id)|\(name)|\(price)|\(currencyCode)|\(cycleUnitRaw)|\(cycleCount)|\(startDate.timeIntervalSince1970)|\(isPaused)|\(reminderEnabled)|\(reminderDaysBefore)"
    }
}
