import Foundation

/// One payment on one day.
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

    /// The next payment of everything that isn't due within 30 days, so nothing active is ever missing.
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

// MARK: - Year

/// Twelve months in a row, starting with this one.
struct YearPlan {
    struct Month: Identifiable {
        let date: Date
        let charges: [Charge]
        let total: Double
        var id: Date { date }
    }

    let months: [Month]
    var total: Double { months.reduce(0) { $0 + $1.total } }

    /// `page` 0 is the twelve months from this one on, -1 the twelve before it.
    init(subscriptions: [Subscription], page: Int, currency: String) {
        let calendar = Calendar.current
        let current = calendar.startOfMonth(for: .now)
        months = (0..<12).compactMap { index in
            guard let date = calendar.date(byAdding: .month, value: page * 12 + index, to: current) else { return nil }
            let charges = Charges.charges(subscriptions, in: calendar.monthInterval(containing: date))
            return Month(date: date, charges: charges, total: Charges.total(charges, in: currency))
        }
    }

}

// MARK: - Month grid

/// The days of one month laid out in weeks, with empty places before the first and after the last day.
struct MonthGrid {
    let days: [Date?]

    init(month: Date, firstWeekday: Int, calendar: Calendar = .current) {
        let start = calendar.startOfMonth(for: month)
        let count = calendar.range(of: .day, in: .month, for: start)?.count ?? 30
        let leading = (calendar.component(.weekday, from: start) - firstWeekday + 7) % 7
        var days: [Date?] = Array(repeating: nil, count: leading)
        days += (0..<count).map { calendar.date(byAdding: .day, value: $0, to: start) }
        days += Array(repeating: nil, count: (7 - days.count % 7) % 7)
        self.days = days
    }

    var weeks: [[Date?]] { stride(from: 0, to: days.count, by: 7).map { Array(days[$0..<$0 + 7]) } }
}

// MARK: - All subscriptions

enum AllSort: String, CaseIterable, Identifiable {
    case category, nextPayment, price, name, recent

    var id: String { rawValue }

    var title: String {
        switch self {
        case .category: L10n.t("按类别", "By category")
        case .nextPayment: L10n.t("下次扣费", "Next payment")
        case .price: L10n.t("每月花费", "Monthly cost")
        case .name: L10n.t("名称", "Name")
        case .recent: L10n.t("最近添加", "Recently added")
        }
    }
}

/// What the subscriptions page shows: real cards in a wallet, everything else in a plain list.
struct AllContents {
    struct Group: Identifiable {
        var title = ""
        var share = ""
        var amount: Double?
        var items: [Subscription]
        var id: String { title }
    }

    /// Active credit cards with a real face. Nothing else belongs in a wallet.
    let cards: [Subscription]
    let groups: [Group]
    var isEmpty: Bool { cards.isEmpty && groups.isEmpty }

    init(subscriptions: [Subscription], sort: AllSort, search: String, currency: String) {
        let overall = max(subscriptions.filter { !$0.isPaused }.reduce(0.0) { $0 + $1.monthlyCost(in: currency) }, 0.01)
        let matches = subscriptions.filter {
            search.isEmpty || $0.name.localizedCaseInsensitiveContains(search) || $0.notes.localizedCaseInsensitiveContains(search)
                || $0.category.title.localizedCaseInsensitiveContains(search)
        }
        func belongsInWallet(_ subscription: Subscription) -> Bool {
            !subscription.isPaused && BrandLogo.cardImage(for: subscription.icon) != nil
        }
        cards = matches.filter(belongsInWallet)
            .sorted { Self.isBefore($0, $1, sort: sort == .category ? .nextPayment : sort, currency: currency) }

        let rest = matches.filter { !$0.isPaused && !belongsInWallet($0) }
        var groups: [Group] = []
        if sort == .category {
            groups = Dictionary(grouping: rest, by: \.category)
                .map { (category: SubscriptionCategory, items: [Subscription]) -> Group in
                    let amount = items.reduce(0.0) { $0 + $1.monthlyCost(in: currency) }
                    return Group(
                        title: category.title,
                        share: (amount / overall).formatted(.percent.precision(.fractionLength(0))),
                        amount: amount,
                        items: items.sorted { Self.isBefore($0, $1, sort: .price, currency: currency) }
                    )
                }
                .sorted { ($0.amount ?? 0, $1.title) > ($1.amount ?? 0, $0.title) }
        } else if !rest.isEmpty {
            groups = [Group(
                title: L10n.t("订阅", "Subscriptions"),
                amount: rest.reduce(0.0) { $0 + $1.monthlyCost(in: currency) },
                items: rest.sorted { Self.isBefore($0, $1, sort: sort, currency: currency) }
            )]
        }
        let paused = matches.filter(\.isPaused).sorted { $0.name.localizedStandardCompare($1.name) == .orderedAscending }
        if !paused.isEmpty { groups.append(Group(title: L10n.t("已暂停", "Paused"), items: paused)) }
        self.groups = groups
    }

    /// Ties are settled by name, so two subscriptions at the same price never trade places.
    private static func isBefore(_ lhs: Subscription, _ rhs: Subscription, sort: AllSort, currency: String) -> Bool {
        switch sort {
        case .nextPayment:
            let (left, right) = (lhs.nextPaymentDate() ?? .distantFuture, rhs.nextPaymentDate() ?? .distantFuture)
            if left != right { return left < right }
        case .category, .price:
            let (left, right) = (lhs.monthlyCost(in: currency), rhs.monthlyCost(in: currency))
            if left != right { return left > right }
        case .name:
            break
        case .recent:
            if lhs.createdAt != rhs.createdAt { return lhs.createdAt > rhs.createdAt }
        }
        return lhs.name.localizedStandardCompare(rhs.name) == .orderedAscending
    }
}
