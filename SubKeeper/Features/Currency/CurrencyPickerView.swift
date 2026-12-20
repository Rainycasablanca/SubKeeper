import SwiftUI

/// Compact picker used in Settings. Only CNY, USD, GBP and EUR are offered.
/// The row shows just the code so it stays on one line in every language; the menu lists full names.
struct CurrencyPickerLink: View {
    let title: String
    @Binding var selection: String

    var body: some View {
        LabeledContent(title) {
            Menu {
                Picker(title, selection: $selection) {
                    ForEach(CurrencyCatalog.currencies) { currency in
                        Text("\(currency.code) · \(currency.name)").tag(currency.code)
                    }
                }
            } label: {
                HStack(spacing: 4) {
                    Text(selection)
                    Image(systemName: "chevron.up.chevron.down")
                        .font(.footnote.weight(.semibold))
                }
            }
        }
    }
}
