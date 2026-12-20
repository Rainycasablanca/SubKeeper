import Charts
import SwiftData
import SwiftUI

struct StatsView: View {
    enum Period: String, CaseIterable, Identifiable {
        case month, year
        var id: String { rawValue }
        var title: String {
            switch self {
            case .month: L10n.t("每月", "Monthly")
            case .year: L10n.t("每年", "Yearly")
            }
        }
    }

    @Query private var subscriptions: [Subscription]
    @Environment(ExchangeRateStore.self) private var rates
    @AppStorage(AppSettings.baseCurrencyKey) private var baseCurrency = AppSettings.defaultCurrency
    @State private var period: Period = .month
    @State private var selectedAngle: Double?

    private var active: [Subscription] { subscriptions.filter { !$0.isPaused } }

    private func cost(_ subscription: Subscription) -> Double {
        period == .month ? subscription.monthlyCost(in: baseCurrency) : subscription.yearlyCost(in: baseCurrency)
    }

    private var total: Double { active.reduce(0) { $0 + cost($1) } }

    private var categoryTotals: [(category: SubscriptionCategory, amount: Double)] {
        Dictionary(grouping: active, by: \.category)
            .map { ($0.key, $0.value.reduce(0) { $0 + cost($1) }) }
            .sorted { $0.1 > $1.1 }
    }

    private var currencyTotals: [(code: String, amount: Double, count: Int)] {
        let groups = Dictionary(grouping: active, by: \.currencyCode)
        let multiplier = period == .month ? 1.0 : 12.0
        var totals: [(code: String, amount: Double, count: Int)] = []
        for (code, items) in groups {
            let amount = items.reduce(0.0) { $0 + $1.price * $1.cycle.monthlyFactor } * multiplier
            totals.append((code: code, amount: amount, count: items.count))
        }
        return totals.sorted { $0.amount > $1.amount }
    }

    /// Actual charges in each of the last 6 months, converted to the base currency.
    private var history: [(month: Date, amount: Double)] {
        let calendar = Calendar.current
        let current = calendar.startOfMonth(for: .now)
        return (-5...0).compactMap { offset in
            guard let month = calendar.date(byAdding: .month, value: offset, to: current) else { return nil }
            let interval = calendar.monthInterval(containing: month)
            let amount = subscriptions.reduce(0.0) { sum, subscription in
                let count = subscription.cycle.occurrences(in: interval, anchor: subscription.startDate).count
                return sum + Double(count) * subscription.convertedPrice(in: baseCurrency)
            }
            return (month, amount)
        }
    }

    var body: some View {
        let _ = rates.revision
        NavigationStack {
            ScrollView {
                if active.isEmpty {
                    ContentUnavailableView(
                        L10n.t("暂无统计数据", "No stats yet"),
                        systemImage: "chart.pie",
                        description: Text(L10n.t("添加订阅后，这里会显示支出分布和趋势", "Add a subscription to see spending and trends"))
                    )
                    .padding(.top, 80)
                } else {
                    VStack(spacing: 24) {
                        Picker(L10n.t("统计周期", "Period"), selection: $period.animation(.snappy)) {
                            ForEach(Period.allCases) { Text($0.title).tag($0) }
                        }
                        .pickerStyle(.segmented)

                        summaryRow
                        categorySection
                        historySection
                        if currencyTotals.count > 1 { currencySection }
                        rankingSection
                    }
                    .padding()
                }
            }
            .background(Color(.systemGroupedBackground))
            .tint(Theme.accent)
            .navigationTitle(L10n.t("统计", "Stats"))
            .navigationDestination(for: Subscription.self) { SubscriptionDetailView(subscription: $0) }
        }
    }

    private var summaryRow: some View {
        HStack(spacing: 12) {
            summaryTile(title: L10n.t("\(period.title)总支出", "\(period.title) total"), value: Money.format(total, code: baseCurrency), tint: .indigo)
            summaryTile(
                title: L10n.t("平均每个订阅", "Average per subscription"),
                value: Money.format(total / Double(max(active.count, 1)), code: baseCurrency),
                tint: .pink
            )
        }
    }

    private func summaryTile(title: String, value: String, tint: Color) -> some View {
        VStack(alignment: .leading, spacing: 6) {
            HStack(spacing: 5) {
                Circle().fill(tint.gradient).frame(width: 7, height: 7)
                Text(title)
                    .font(.caption.weight(.medium))
                    .foregroundStyle(.secondary)
            }
            Text(value)
                .font(.title2.weight(.bold))
                .monospacedDigit()
                .lineLimit(1)
                .minimumScaleFactor(0.6)
        }
        .card(padding: 14)
    }

    // MARK: - Category donut

    /// `chartAngleSelection` reports a cumulative value in the units of the sector angles (here, amounts).
    private var highlightedCategory: (category: SubscriptionCategory, amount: Double)? {
        guard let selectedAngle else { return nil }
        var cumulative = 0.0
        for item in categoryTotals {
            cumulative += item.amount
            if selectedAngle <= cumulative { return item }
        }
        return nil
    }

    private var categorySection: some View {
        VStack(alignment: .leading, spacing: 12) {
            SectionHeader(title: L10n.t("按类别", "By category"))
            VStack(spacing: 20) {
                Chart(categoryTotals, id: \.category) { item in
                    SectorMark(
                        angle: .value(L10n.t("金额", "Amount"), item.amount),
                        innerRadius: .ratio(0.66),
                        angularInset: 1.5
                    )
                    .cornerRadius(5)
                    .foregroundStyle(item.category.color.gradient)
                    .opacity(highlightedCategory == nil || highlightedCategory?.category == item.category ? 1 : 0.3)
                }
                .chartAngleSelection(value: $selectedAngle)
                .chartLegend(.hidden)
                .frame(height: 220)
                .chartBackground { _ in
                    VStack(spacing: 4) {
                        if let highlighted = highlightedCategory {
                            Label(highlighted.category.title, systemImage: highlighted.category.symbol)
                                .font(.caption.weight(.medium))
                                .foregroundStyle(highlighted.category.color)
                            Text(Money.format(highlighted.amount, code: baseCurrency))
                                .font(.title3.weight(.bold))
                                .monospacedDigit()
                            Text(highlighted.amount / max(total, 0.01), format: .percent.precision(.fractionLength(0)))
                                .font(.caption)
                                .foregroundStyle(.secondary)
                        } else {
                            Text(L10n.t("\(period.title)合计", "\(period.title) total"))
                                .font(.caption)
                                .foregroundStyle(.secondary)
                            Text(Money.format(total, code: baseCurrency))
                                .font(.title3.weight(.bold))
                                .monospacedDigit()
                        }
                    }
                }

                VStack(spacing: 10) {
                    ForEach(categoryTotals, id: \.category) { item in
                        Button {
                            withAnimation(.snappy) {
                                selectedAngle = highlightedCategory?.category == item.category ? nil : midpoint(of: item.category)
                            }
                        } label: {
                            HStack(spacing: 10) {
                                RoundedRectangle(cornerRadius: 3)
                                    .fill(item.category.color)
                                    .frame(width: 10, height: 10)
                                Text(item.category.title)
                                    .font(.subheadline)
                                Spacer()
                                Text(Money.format(item.amount, code: baseCurrency))
                                    .font(.subheadline.weight(.semibold))
                                    .monospacedDigit()
                                Text(item.amount / max(total, 0.01), format: .percent.precision(.fractionLength(0)))
                                    .font(.caption)
                                    .foregroundStyle(.secondary)
                                    .frame(width: 38, alignment: .trailing)
                            }
                            .opacity(highlightedCategory == nil || highlightedCategory?.category == item.category ? 1 : 0.45)
                            .contentShape(Rectangle())
                        }
                        .buttonStyle(.plain)
                    }
                }
            }
            .card()
        }
    }

    private func midpoint(of category: SubscriptionCategory) -> Double {
        var cumulative = 0.0
        for item in categoryTotals {
            if item.category == category { return cumulative + item.amount / 2 }
            cumulative += item.amount
        }
        return cumulative
    }

    // MARK: - History

    private var historySection: some View {
        VStack(alignment: .leading, spacing: 12) {
            SectionHeader(title: L10n.t("近 6 个月实际扣费", "Last 6 months"), subtitle: L10n.t("按\(CurrencyConverter.name(for: baseCurrency))折算", "In \(baseCurrency)"))
            Chart(history, id: \.month) { item in
                BarMark(
                    x: .value(L10n.t("月份", "Month"), item.month, unit: .month),
                    y: .value(L10n.t("金额", "Amount"), item.amount)
                )
                .foregroundStyle(
                    Calendar.current.isDate(item.month, equalTo: .now, toGranularity: .month)
                        ? AnyShapeStyle(Theme.heroGradient)
                        : AnyShapeStyle(Theme.accent.opacity(0.35))
                )
                .cornerRadius(6)
                .annotation(position: .top) {
                    if item.amount > 0 {
                        Text(item.amount, format: .number.precision(.fractionLength(0)))
                            .font(.caption2)
                            .foregroundStyle(.secondary)
                    }
                }
            }
            .chartXAxis {
                AxisMarks(values: .stride(by: .month)) { _ in
                    AxisValueLabel(format: .dateTime.month(.abbreviated))
                }
            }
            .frame(height: 200)
            .card()
        }
    }

    // MARK: - Currency

    private var currencySection: some View {
        VStack(alignment: .leading, spacing: 12) {
            SectionHeader(title: L10n.t("按币种", "By currency"))
            VStack(spacing: 0) {
                ForEach(Array(currencyTotals.enumerated()), id: \.element.code) { index, item in
                    HStack {
                        Text(item.code)
                            .font(.caption.weight(.bold))
                            .frame(width: 44, height: 28)
                            .background(Theme.accent.opacity(0.12), in: RoundedRectangle(cornerRadius: 8, style: .continuous))
                        VStack(alignment: .leading, spacing: 2) {
                            Text(CurrencyConverter.name(for: item.code))
                                .font(.subheadline)
                            Text(L10n.t("\(item.count) 个订阅", "\(item.count) subscriptions"))
                                .font(.caption)
                                .foregroundStyle(.secondary)
                        }
                        Spacer()
                        Text(Money.format(item.amount, code: item.code))
                            .font(.subheadline.weight(.semibold))
                            .monospacedDigit()
                    }
                    .padding(.vertical, 8)
                    if index < currencyTotals.count - 1 { Divider().padding(.leading, 56) }
                }
                Text(L10n.t("跨币种合计按欧洲央行参考汇率估算，实际扣款以账单为准。", "Cross-currency totals use ECB reference rates. Your statement is authoritative."))
                    .font(.caption2)
                    .foregroundStyle(.tertiary)
                    .frame(maxWidth: .infinity, alignment: .leading)
                    .padding(.top, 8)
            }
            .card(padding: 14)
        }
    }

    // MARK: - Ranking

    private var rankingSection: some View {
        let ranked = active.sorted { cost($0) > cost($1) }
        let maxCost = ranked.first.map(cost) ?? 1
        return VStack(alignment: .leading, spacing: 12) {
            SectionHeader(title: L10n.t("订阅排行", "Ranking"))
            VStack(spacing: 14) {
                ForEach(Array(ranked.enumerated()), id: \.element.id) { index, subscription in
                    NavigationLink(value: subscription) {
                        HStack(spacing: 12) {
                            Text("\(index + 1)")
                                .font(.caption.weight(.bold))
                                .foregroundStyle(index < 3 ? .white : .secondary)
                                .frame(width: 22, height: 22)
                                .background(index < 3 ? AnyShapeStyle(Theme.accent.gradient) : AnyShapeStyle(Color(.tertiarySystemFill)), in: Circle())
                            IconTile(icon: subscription.icon, colorHex: subscription.colorHex, size: 34)
                            VStack(alignment: .leading, spacing: 5) {
                                HStack {
                                    Text(subscription.name)
                                        .font(.subheadline.weight(.semibold))
                                        .lineLimit(1)
                                    Spacer()
                                    Text(Money.format(cost(subscription), code: baseCurrency))
                                        .font(.subheadline.weight(.bold))
                                        .monospacedDigit()
                                }
                                GeometryReader { proxy in
                                    Capsule()
                                        .fill(subscription.color.gradient)
                                        .frame(width: max(4, proxy.size.width * cost(subscription) / max(maxCost, 0.01)))
                                }
                                .frame(height: 5)
                                .background(Color(.tertiarySystemFill), in: Capsule())
                            }
                        }
                        .contentShape(Rectangle())
                    }
                    .buttonStyle(.plain)
                }
            }
            .card()
        }
    }
}
