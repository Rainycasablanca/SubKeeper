import SwiftUI

/// Two amounts, one above the other. The upper one can be typed, the lower one follows.
struct CurrencyConverterView: View {
    @Environment(ExchangeRateStore.self) private var rates
    @AppStorage(AppSettings.baseCurrencyKey) private var baseCurrency = AppSettings.defaultCurrency
    @State private var amountText = "100"
    @State private var fromCode = "USD"
    @State private var toCode = "CNY"
    @State private var swaps = 0
    @FocusState private var isTyping: Bool

    private var amount: Double {
        Double(amountText.replacingOccurrences(of: ",", with: ".")) ?? 0
    }

    private var converted: Double {
        CurrencyConverter.convert(amount, from: fromCode, to: toCode)
    }

    var body: some View {
        let _ = rates.revision
        ScrollView {
            VStack(alignment: .leading, spacing: Theme.Space.l) {
                VStack(alignment: .leading, spacing: 0) {
                    VStack(alignment: .leading, spacing: 0) {
                        currencyMenu(L10n.t("从", "From"), selection: $fromCode)
                        HStack(alignment: .firstTextBaseline, spacing: 2) {
                            Text(AmountDisplay.Parts(0, code: fromCode).symbol).font(.system(size: 31, weight: .semibold))
                            TextField("0", text: $amountText)
                                .font(.system(size: 54, weight: .semibold))
                                .keyboardType(.decimalPad)
                                .focused($isTyping)
                                .accessibilityLabel(L10n.t("金额", "Amount"))
                        }
                        .frame(height: 66)
                    }
                    .padding(.top, 10)
                    .padding(.bottom, Theme.Space.l)
                    Rectangle().fill(Theme.hairline).frame(height: 0.5)
                        .overlay(alignment: .trailing) { swapButton }
                    VStack(alignment: .leading, spacing: 0) {
                        currencyMenu(L10n.t("到", "To"), selection: $toCode)
                        AmountDisplay(amount: converted, code: toCode, size: 54)
                            .frame(height: 66)
                    }
                    .padding(.top, 10)
                    .padding(.bottom, Theme.Space.l)
                }
                .padding(.horizontal, 20)
                .tile()

                VStack(alignment: .leading, spacing: Theme.Space.xs) {
                    if let rate = ExchangeRateStore.unitRate(from: fromCode, to: toCode) {
                        Text("1 \(fromCode) = \(rate.formatted(.number.precision(.fractionLength(2...6)).locale(L10n.locale))) \(toCode)")
                            .font(.headline)
                            .monospacedDigit()
                    }
                    Text(rates.lastError ?? rates.sourceSummary)
                    Text(L10n.t(
                        "参考汇率由欧洲央行每个工作日公布，实际扣款以账单为准。",
                        "Reference rates are published by the ECB each working day. Your statement is what counts."
                    ))
                }
                .font(.subheadline)
                .foregroundStyle(Theme.secondary)
                .padding(.horizontal, 4)
            }
            .padding(.horizontal, 20)
            .padding(.vertical, Theme.Space.m)
            .frame(maxWidth: 560)
            .frame(maxWidth: .infinity)
        }
        .scrollDismissesKeyboard(.immediately)
        .canvasBackground()
        .navigationTitle(L10n.t("汇率换算", "Currency Converter"))
        .navigationBarTitleDisplayMode(.inline)
        .toolbar {
            ToolbarItem(placement: .primaryAction) {
                Button {
                    Task { await rates.refresh() }
                } label: {
                    if rates.isRefreshing { ProgressView() } else { Image(systemName: "arrow.clockwise") }
                }
                .disabled(rates.isRefreshing)
                .accessibilityLabel(L10n.t("更新汇率", "Update rates"))
            }
            ToolbarItemGroup(placement: .keyboard) {
                Spacer()
                Button(L10n.t("完成", "Done")) { isTyping = false }
            }
        }
        .sensoryFeedback(.selection, trigger: swaps)
        .onAppear {
            toCode = CurrencyCatalog.isSupported(baseCurrency) ? baseCurrency : "CNY"
            if fromCode == toCode {
                fromCode = toCode == "USD" ? "EUR" : "USD"
            }
        }
    }

    private var swapButton: some View {
        Button {
            withAnimation(Theme.Motion.flow) {
                swap(&fromCode, &toCode)
                swaps += 1
            }
        } label: {
            CircleLabel(symbol: "arrow.up.arrow.down")
                .rotationEffect(.degrees(Double(swaps) * 180))
        }
        .buttonStyle(PressableStyle())
        .accessibilityLabel(L10n.t("互换币种", "Swap currencies"))
    }

    private func currencyMenu(_ title: String, selection: Binding<String>) -> some View {
        Menu {
            Picker(title, selection: selection.animation(Theme.Motion.count)) {
                ForEach(CurrencyCatalog.currencies) { currency in
                    Text(currency.name).tag(currency.code)
                }
            }
        } label: {
            HStack(spacing: 5) {
                Text(CurrencyConverter.name(for: selection.wrappedValue))
                Image(systemName: "chevron.up.chevron.down").font(.caption2.weight(.semibold))
            }
            .font(.callout.weight(.medium))
            .foregroundStyle(Theme.secondary)
            .frame(height: 44)
            .contentShape(Rectangle())
        }
        .accessibilityLabel("\(title) \(CurrencyConverter.name(for: selection.wrappedValue))")
    }
}
