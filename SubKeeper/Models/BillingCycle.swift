import Foundation

enum BillingUnit: String, CaseIterable, Identifiable, Codable, Sendable {
    case day, week, month, year

    var id: String { rawValue }

    var unitName: String {
        switch self {
        case .day: L10n.t("天", "days")
        case .week: L10n.t("周", "weeks")
        case .month: L10n.t("个月", "months")
        case .year: L10n.t("年", "years")
        }
    }

    var shortName: String {
        switch self {
        case .day: L10n.t("天", "day")
        case .week: L10n.t("周", "wk")
        case .month: L10n.t("月", "mo")
        case .year: L10n.t("年", "yr")
        }
    }

    fileprivate var step: (component: Calendar.Component, multiplier: Int) {
        switch self {
        case .day: (.day, 1)
        case .week: (.day, 7)
        case .month: (.month, 1)
        case .year: (.year, 1)
        }
    }

    fileprivate var averageDays: Double {
        switch self {
        case .day: 1
        case .week: 7
        case .month: 365.2425 / 12
        case .year: 365.2425
        }
    }
}

struct BillingCycle: Hashable, Sendable {
    var unit: BillingUnit
    var count: Int

    init(unit: BillingUnit, count: Int = 1) {
        self.unit = unit
        self.count = max(1, count)
    }

    var title: String {
        if count == 1 {
            switch unit {
            case .day: return L10n.t("每天", "Daily")
            case .week: return L10n.t("每周", "Weekly")
            case .month: return L10n.t("每月", "Monthly")
            case .year: return L10n.t("每年", "Yearly")
            }
        }
        if unit == .month && count == 3 { return L10n.t("每季度", "Quarterly") }
        if unit == .month && count == 6 { return L10n.t("每半年", "Every 6 months") }
        return L10n.t("每 \(count) \(unit.unitName)", "Every \(count) \(unit.unitName)")
    }

    var suffix: String {
        if count == 1 { return "/\(unit.shortName)" }
        if unit == .month && count == 3 { return L10n.t("/季", "/qtr") }
        if unit == .month && count == 6 { return L10n.t("/半年", "/6 mo") }
        return "/\(count)\(unit.unitName)"
    }

    /// Multiply a per-cycle price by this to get the average monthly cost.
    var monthlyFactor: Double {
        (365.2425 / 12) / (unit.averageDays * Double(count))
    }

    func occurrence(_ index: Int, anchor: Date, calendar: Calendar = .current) -> Date {
        let start = calendar.startOfDay(for: anchor)
        let step = unit.step
        // Always offset from the anchor so month-end dates don't drift (Jan 31 → Feb 28 → Mar 31).
        return calendar.date(byAdding: step.component, value: index * step.multiplier * count, to: start) ?? start
    }

    /// Index of the first occurrence on or after `reference`.
    func firstIndex(onOrAfter reference: Date, anchor: Date, calendar: Calendar = .current) -> Int {
        let start = calendar.startOfDay(for: anchor)
        let target = calendar.startOfDay(for: reference)
        guard target > start else { return 0 }
        let step = unit.step
        let elapsed = calendar.dateComponents([step.component], from: start, to: target).value(for: step.component) ?? 0
        var index = max(0, elapsed / (step.multiplier * count) - 1)
        while occurrence(index, anchor: start, calendar: calendar) < target {
            index += 1
        }
        return index
    }

    func nextDate(onOrAfter reference: Date, anchor: Date, calendar: Calendar = .current) -> Date {
        occurrence(firstIndex(onOrAfter: reference, anchor: anchor, calendar: calendar), anchor: anchor, calendar: calendar)
    }

    /// Occurrences that fall in `[interval.start, interval.end)`.
    func occurrences(in interval: DateInterval, anchor: Date, calendar: Calendar = .current) -> [Date] {
        var index = firstIndex(onOrAfter: interval.start, anchor: anchor, calendar: calendar)
        var dates: [Date] = []
        while dates.count < 1000 {
            let date = occurrence(index, anchor: anchor, calendar: calendar)
            guard date < interval.end else { break }
            dates.append(date)
            index += 1
        }
        return dates
    }

    /// Number of occurrences from the anchor up to and including `date`.
    func occurrenceCount(through date: Date, anchor: Date, calendar: Calendar = .current) -> Int {
        let target = calendar.startOfDay(for: date)
        guard target >= calendar.startOfDay(for: anchor) else { return 0 }
        let next = firstIndex(onOrAfter: target, anchor: anchor, calendar: calendar)
        return occurrence(next, anchor: anchor, calendar: calendar) == target ? next + 1 : next
    }
}
