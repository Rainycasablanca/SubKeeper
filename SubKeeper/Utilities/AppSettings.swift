import Foundation

enum AppSettings {
    static let baseCurrencyKey = "baseCurrency"
    static let defaultCurrency = "CNY"

    /// Minutes after midnight at which reminders fire.
    static let reminderMinutesKey = "reminderMinutes"
    static let defaultReminderMinutes = 9 * 60

    static let defaultReminderDaysKey = "defaultReminderDays"
    static let defaultReminderDays = 1

    static let reminderDayOptions = [0, 1, 2, 3, 5, 7]

    static let languageKey = L10n.languageKey

    /// Hex string of the user-chosen accent color.
    static let themeColorKey = "themeColor"

    /// Set once old subscriptions have been given their official logos.
    static let hasBrandLogosKey = "hasBrandLogos"

    static func reminderDayTitle(_ days: Int) -> String {
        if days == 0 { return L10n.t("扣费当天", "On the billing day") }
        return L10n.t("提前 \(days) 天", days == 1 ? "1 day before" : "\(days) days before")
    }
}
