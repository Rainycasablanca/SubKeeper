import Foundation

enum Money {
    static func format(_ amount: Double, code: String) -> String {
        let isWhole = abs(amount.rounded() - amount) < 0.005
        let fraction = isWhole ? 0 : 2
        return amount.formatted(
            .currency(code: code)
                .precision(.fractionLength(fraction))
                .locale(L10n.locale)
        )
    }
}

extension Calendar {
    func startOfMonth(for date: Date) -> Date {
        self.date(from: dateComponents([.year, .month], from: date)) ?? startOfDay(for: date)
    }

    func monthInterval(containing date: Date) -> DateInterval {
        let start = startOfMonth(for: date)
        let end = self.date(byAdding: .month, value: 1, to: start) ?? start
        return DateInterval(start: start, end: end)
    }

    func daysBetween(_ from: Date, _ to: Date) -> Int {
        dateComponents([.day], from: startOfDay(for: from), to: startOfDay(for: to)).day ?? 0
    }
}

enum DateText {
    static func relative(_ date: Date, from now: Date = .now) -> String {
        let days = Calendar.current.daysBetween(now, date)
        switch days {
        case ..<0: return L10n.t("\(-days) 天前", "\(-days) days ago")
        case 0: return L10n.t("今天", "Today")
        case 1: return L10n.t("明天", "Tomorrow")
        case 2: return L10n.t("后天", "In 2 days")
        default: return L10n.t("\(days) 天后", "In \(days) days")
        }
    }

    static func monthDay(_ date: Date) -> String {
        date.formatted(.dateTime.month(.defaultDigits).day().locale(L10n.locale))
    }

    static func full(_ date: Date) -> String {
        date.formatted(.dateTime.year().month(.wide).day().weekday(.abbreviated).locale(L10n.locale))
    }

    static func monthTitle(_ date: Date) -> String {
        date.formatted(.dateTime.year().month(.wide).locale(L10n.locale))
    }
}
