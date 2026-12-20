import Foundation

struct CurrencyInfo: Identifiable, Hashable, Sendable {
    let code: String
    var id: String { code }

    var name: String {
        switch code {
        case "CNY": L10n.t("人民币", "Chinese Yuan")
        case "USD": L10n.t("美元", "US Dollar")
        case "GBP": L10n.t("英镑", "British Pound")
        case "EUR": L10n.t("欧元", "Euro")
        default: L10n.locale.localizedString(forCurrencyCode: code) ?? code
        }
    }
}

enum CurrencyCatalog {
    /// The app supports these four currencies only.
    static let supportedCodes = ["CNY", "USD", "GBP", "EUR"]

    static func info(for code: String) -> CurrencyInfo {
        CurrencyInfo(code: code)
    }

    static var currencies: [CurrencyInfo] {
        supportedCodes.map(info(for:))
    }

    static func isSupported(_ code: String) -> Bool {
        supportedCodes.contains(code)
    }
}
