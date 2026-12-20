import SwiftUI

/// Compact picker used in Settings. Only CNY, USD, GBP and EUR are offered.
struct CurrencyPickerLink: View {
    let title: String
    @Binding var selection: String

    var body: some View {
        Picker(title, selection: $selection) {
            ForEach(CurrencyCatalog.currencies) { currency in
                Text("\(currency.code) · \(currency.name)").tag(currency.code)
            }
        }
    }
}
