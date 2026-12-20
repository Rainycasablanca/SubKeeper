import Foundation

enum CurrencyConverter {
    static var currencies: [CurrencyInfo] {
        CurrencyCatalog.currencies
    }

    static func convert(_ amount: Double, from source: String, to target: String) -> Double {
        ExchangeRateStore.convert(amount, from: source, to: target)
    }

    static func name(for code: String) -> String {
        CurrencyCatalog.info(for: code).name
    }
}
