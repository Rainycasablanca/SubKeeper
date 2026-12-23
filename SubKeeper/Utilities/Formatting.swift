import Foundation

enum Money {
    /// Plain symbols in every language. The system style adds a country prefix to some of them
    /// depending on the locale ("CN¥" in English, "US$" in Chinese), which reads inconsistently.
    static func symbol(for code: String) -> String {
        switch code {
        case "CNY": "¥"
        case "USD": "$"
        case "GBP": "£"
        case "EUR": "€"
        default: code + " "
        }
    }

    static func format(_ amount: Double, code: String) -> String {
        let isWhole = abs(amount.rounded() - amount) < 0.005
        let fraction = isWhole ? 0 : 2
        let number = abs(amount).formatted(
            .number
                .precision(.fractionLength(fraction))
                .grouping(.automatic)
                .locale(L10n.locale)
        )
        return (amount < -0.005 ? "-" : "") + symbol(for: code) + number
    }

    /// For overviews where cents would only be noise.
    static func whole(_ amount: Double, code: String) -> String {
        format(amount.rounded(), code: code)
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

    /// 12月24日 / Dec 24
    static func monthDayLong(_ date: Date) -> String {
        date.formatted(.dateTime.month(.abbreviated).day().locale(L10n.locale))
    }

    /// 12月23日 星期三 / Wednesday, Dec 23
    static var today: String {
        let day = Date.now.formatted(.dateTime.month(.abbreviated).day().locale(L10n.locale))
        let weekday = Date.now.formatted(.dateTime.weekday(.wide).locale(L10n.locale))
        return L10n.isEnglish ? "\(weekday), \(day)" : "\(day) \(weekday)"
    }

    /// Close days are named, further ones are dated: whichever is quicker to grasp.
    static func near(_ date: Date, from now: Date = .now) -> String {
        switch Calendar.current.daysBetween(now, date) {
        case 0, 1: relative(date, from: now)
        case 2 where !L10n.isEnglish: relative(date, from: now)
        case 2...6: weekday(date)
        default: monthDayLong(date)
        }
    }

    /// 周六 / Sat
    static func weekday(_ date: Date) -> String {
        date.formatted(.dateTime.weekday(.abbreviated).locale(L10n.locale))
    }

    /// 2月 / February
    static func monthName(_ date: Date) -> String {
        // The wide Chinese form is 二月, which reads slower next to all the other figures.
        date.formatted(.dateTime.month(L10n.isEnglish ? .wide : .abbreviated).locale(L10n.locale))
    }

    static func yearNumber(_ date: Date) -> String {
        String(Calendar.current.component(.year, from: date))
    }

    static func yearMonth(_ date: Date) -> String {
        date.formatted(.dateTime.year().month(.defaultDigits).locale(L10n.locale))
    }

    static func numeric(_ date: Date) -> String {
        date.formatted(.dateTime.year().month(.defaultDigits).day().locale(L10n.locale))
    }

    static func full(_ date: Date) -> String {
        date.formatted(.dateTime.year().month(.wide).day().weekday(.abbreviated).locale(L10n.locale))
    }

    static func monthTitle(_ date: Date) -> String {
        date.formatted(.dateTime.year().month(.wide).locale(L10n.locale))
    }
}
