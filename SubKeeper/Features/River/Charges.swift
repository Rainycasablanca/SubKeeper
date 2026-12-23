import Foundation

/// One payment on one day: the thing that floats on the river.
struct Charge: Identifiable {
    let subscription: Subscription
    let date: Date

    var id: String { "\(subscription.id)-\(Int(date.timeIntervalSinceReferenceDate))" }

    func amount(in currency: String) -> Double { subscription.convertedPrice(in: currency) }

    /// The first real payment after a free trial.
    var endsTrial: Bool {
        subscription.isTrialActive() && Calendar.current.isDate(date, inSameDayAs: subscription.startDate)
    }
}

enum Charges {
    static let nearDays = 30

    /// Every payment in the next 30 days.
    static func near(_ subscriptions: [Subscription], now: Date = .now) -> [Charge] {
        let calendar = Calendar.current
        let start = calendar.startOfDay(for: now)
        let end = calendar.date(byAdding: .day, value: nearDays, to: start) ?? start
        return charges(subscriptions, in: DateInterval(start: start, end: end), now: now)
    }

    /// The next payment of everything that isn't due within 30 days, so nothing active is ever missing from the river.
    static func later(_ subscriptions: [Subscription], now: Date = .now) -> [Charge] {
        let calendar = Calendar.current
        let start = calendar.startOfDay(for: now)
        let end = calendar.date(byAdding: .day, value: nearDays, to: start) ?? start
        return sorted(subscriptions.compactMap { subscription in
            guard let next = subscription.nextPaymentDate(from: now), next >= end else { return nil }
            return Charge(subscription: subscription, date: next)
        })
    }

    /// Payments in an interval. Paused subscriptions keep the payments they already made but get no new ones.
    static func charges(_ subscriptions: [Subscription], in interval: DateInterval, now: Date = .now) -> [Charge] {
        let today = Calendar.current.startOfDay(for: now)
        return sorted(subscriptions.flatMap { subscription in
            subscription.cycle.occurrences(in: interval, anchor: subscription.startDate)
                .filter { !subscription.isPaused || $0 < today }
                .map { Charge(subscription: subscription, date: $0) }
        })
    }

    static func total(_ charges: [Charge], in currency: String) -> Double {
        charges.reduce(0) { $0 + $1.amount(in: currency) }
    }

    private static func sorted(_ charges: [Charge]) -> [Charge] {
        charges.sorted {
            $0.date == $1.date
                ? $0.subscription.name.localizedStandardCompare($1.subscription.name) == .orderedAscending
                : $0.date < $1.date
        }
    }
}
