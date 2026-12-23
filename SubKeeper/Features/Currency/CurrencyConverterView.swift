import SwiftUI

struct CurrencyConverterView: View {
    @Environment(ExchangeRateStore.self) private var rates
    @AppStorage(AppSettings.baseCurrencyKey) private var baseCurrency = AppSettings.defaultCurrency
    @State private var amountText = "100"
    @State private var fromCode = "USD"
    @State private var toCode = "CNY"

    private var amount: Double {
        Double(amountText.replacingOccurrences(of: ",", with: ".")) ?? 0
    }

    private var converted: Double {
        CurrencyConverter.convert(amount, from: fromCode, to: toCode)
    }

    private var unitRate: Double? {
        ExchangeRateStore.unitRate(from: fromCode, to: toCode)
    }

    var body: some View {
        let _ = rates.revision
        Form {
            Group {
                Section {
                    TextField(L10n.t("金额", "Amount"), text: $amountText)
                        .keyboardType(.decimalPad)
                    currencyPicker(L10n.t("从", "From"), selection: $fromCode)
                    currencyPicker(L10n.t("到", "To"), selection: $toCode)
                    Button {
                        swap(&fromCode, &toCode)
                    } label: {
                        Label(L10n.t("互换币种", "Swap currencies"), systemImage: "arrow.up.arrow.down")
                    }
                }

                Section {
                    VStack(alignment: .leading, spacing: 6) {
                        AmountText(amount: converted, code: toCode, size: 44)
                        if let unitRate {
                            Text("1 \(fromCode) = \(unitRate.formatted(.number.precision(.fractionLength(2...6)).locale(L10n.locale))) \(toCode)")
                                .font(.subheadline)
                                .foregroundStyle(.secondary)
                        }
                        Text(rates.sourceSummary)
                            .font(.caption)
                            .foregroundStyle(.secondary)
                    }
                    .padding(.vertical, 6)
                } footer: {
                    Text(L10n.t(
                        "换算使用欧洲央行每个工作日公布的参考汇率。结果仅供估算，实际扣款以账单为准。",
                        "Conversion uses the European Central Bank's reference rates, published each working day. Results are estimates; your statement is authoritative."
                    ))
                }

                Section {
                    Button {
                        Task { await rates.refresh() }
                    } label: {
                        if rates.isRefreshing {
                            ProgressView()
                        } else {
                            Label(L10n.t("更新汇率", "Update rates"), systemImage: "arrow.clockwise")
                        }
                    }
                    .disabled(rates.isRefreshing)
                    if let lastError = rates.lastError {
                        Text(lastError)
                            .font(.footnote)
                            .foregroundStyle(.secondary)
                    }
                }
            }
            .listRowBackground(Theme.surface)
        }
        .scrollContentBackground(.hidden)
        .canvasBackground()
        .navigationTitle(L10n.t("汇率换算", "Currency Converter"))
        .navigationBarTitleDisplayMode(.inline)
        .onAppear {
            toCode = CurrencyCatalog.isSupported(baseCurrency) ? baseCurrency : "CNY"
            if fromCode == toCode {
                fromCode = toCode == "USD" ? "EUR" : "USD"
            }
        }
    }

    private func currencyPicker(_ title: String, selection: Binding<String>) -> some View {
        Picker(title, selection: selection) {
            ForEach(CurrencyCatalog.currencies) { currency in
                Text(currency.name).tag(currency.code)
            }
        }
    }
}
