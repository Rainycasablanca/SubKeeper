import SwiftData
import SwiftUI

/// One month of the river, day by day.
struct MonthView: View {
    let month: Date
    let namespace: Namespace.ID

    @Environment(ExchangeRateStore.self) private var rates
    @Query private var subscriptions: [Subscription]
    @AppStorage(AppSettings.baseCurrencyKey) private var baseCurrency = AppSettings.defaultCurrency
    @ScaledMetric(relativeTo: .callout) private var scale: CGFloat = 1

    var body: some View {
        let _ = rates.revision
        let charges = Charges.charges(subscriptions, in: Calendar.current.monthInterval(containing: month))
        let today = Calendar.current.startOfDay(for: .now)
        let paid = Charges.total(charges.filter { $0.date < today }, in: baseCurrency)
        let total = Charges.total(charges, in: baseCurrency)

        GeometryReader { proxy in
            let width = min(proxy.size.width, RiverHome.maxWidth)
            let layout = FlowLayout(near: charges, width: width, scale: min(scale, 1.3))
            let tail = max(260, proxy.size.height - layout.height + 120)
            ScrollView {
                VStack(alignment: .leading, spacing: 0) {
                    VStack(alignment: .leading, spacing: 0) {
                        AmountText(amount: total, code: baseCurrency, size: 42)
                        Text(summary(paid: paid, total: total))
                            .font(.subheadline)
                            .foregroundStyle(.secondary)
                    }
                    .padding(.horizontal, 24)
                    .padding(.bottom, Theme.Space.l)

                    ZStack(alignment: .top) {
                        RiverWater(profile: RiverProfile(stops: layout.stops, height: layout.height + tail))
                            .frame(height: layout.height, alignment: .top)
                        FlowRows(layout: layout, width: width, dateStyle: .inMonth, namespace: namespace, sourcePrefix: "month-")
                    }
                }
                .frame(width: width, alignment: .leading)
                .frame(maxWidth: .infinity)
            }
        }
        .dynamicTypeSize(...DynamicTypeSize.xxLarge)
        .background(Theme.page.ignoresSafeArea())
        .navigationTitle(DateText.monthTitle(month))
        .navigationBarTitleDisplayMode(.inline)
    }

    private func summary(paid: Double, total: Double) -> String {
        if paid <= 0 { return L10n.t("都还没扣", "Nothing charged yet") }
        if total - paid < 0.005 { return L10n.t("都已付清", "All paid") }
        return L10n.t(
            "已付 \(Money.format(paid, code: baseCurrency))，还要付 \(Money.format(total - paid, code: baseCurrency))",
            "\(Money.format(paid, code: baseCurrency)) paid, \(Money.format(total - paid, code: baseCurrency)) to go"
        )
    }
}
