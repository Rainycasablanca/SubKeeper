import SwiftData
import SwiftUI

struct DashboardView: View {
    @Binding var selectedTab: AppTab

    @Environment(\.modelContext) private var context
    @Environment(ExchangeRateStore.self) private var rates
    @Query(sort: \Subscription.name) private var subscriptions: [Subscription]
    @AppStorage(AppSettings.baseCurrencyKey) private var baseCurrency = AppSettings.defaultCurrency
    @State private var isAdding = false

    private var active: [Subscription] { subscriptions.filter { !$0.isPaused } }

    private var monthlyTotal: Double {
        active.reduce(0) { $0 + $1.monthlyCost(in: baseCurrency) }
    }

    private var remainingThisMonth: Double {
        let calendar = Calendar.current
        let month = calendar.monthInterval(containing: .now)
        let interval = DateInterval(start: calendar.startOfDay(for: .now), end: month.end)
        return active.reduce(0) { total, subscription in
            total + Double(subscription.payments(in: interval).count) * subscription.convertedPrice(in: baseCurrency)
        }
    }

    private var upcoming: [(subscription: Subscription, date: Date)] {
        let horizon = Calendar.current.date(byAdding: .day, value: 30, to: .now) ?? .now
        return active
            .compactMap { subscription in subscription.nextPaymentDate().map { (subscription, $0) } }
            .filter { $0.1 <= horizon }
            .sorted { $0.1 < $1.1 }
    }

    private var endingTrials: [Subscription] {
        active
            .filter { $0.isTrialActive() && Calendar.current.daysBetween(.now, $0.startDate) <= 7 }
            .sorted { $0.startDate < $1.startDate }
    }

    private var categoryTotals: [(category: SubscriptionCategory, amount: Double)] {
        Dictionary(grouping: active, by: \.category)
            .map { ($0.key, $0.value.reduce(0) { $0 + $1.monthlyCost(in: baseCurrency) }) }
            .sorted { $0.1 > $1.1 }
    }

    var body: some View {
        let _ = rates.revision
        NavigationStack {
            ScrollView {
                VStack(spacing: 24) {
                    if subscriptions.isEmpty {
                        emptyState
                    } else {
                        heroCard
                        ForEach(endingTrials) { trialBanner($0) }
                        if !upcoming.isEmpty { upcomingSection }
                        if !categoryTotals.isEmpty { breakdownSection }
                        topSection
                    }
                }
                .padding(.horizontal)
                .padding(.bottom, 24)
            }
            .background(Color(.systemGroupedBackground))
            .tint(Theme.accent)
            .navigationTitle(L10n.t("总览", "Overview"))
            .toolbar {
                ToolbarItem(placement: .primaryAction) {
                    Button {
                        isAdding = true
                    } label: {
                        Image(systemName: "plus")
                            .fontWeight(.semibold)
                    }
                    .accessibilityLabel(L10n.t("添加订阅", "Add subscription"))
                }
            }
            .sheet(isPresented: $isAdding) {
                AddSubscriptionFlow()
            }
        }
    }

    // MARK: - Hero

    private var heroCard: some View {
        VStack(alignment: .leading, spacing: 18) {
            HStack {
                Label(L10n.t("每月订阅支出", "Monthly spending"), systemImage: "creditcard.fill")
                    .font(.subheadline.weight(.medium))
                    .foregroundStyle(.white.opacity(0.85))
                Spacer()
                Menu {
                    Picker(L10n.t("显示币种", "Display currency"), selection: $baseCurrency.animation(.snappy)) {
                        ForEach(CurrencyCatalog.currencies) { currency in
                            Text("\(currency.code) · \(currency.name)").tag(currency.code)
                        }
                    }
                } label: {
                    HStack(spacing: 3) {
                        Text(baseCurrency)
                        Image(systemName: "chevron.up.chevron.down")
                            .font(.system(size: 9, weight: .bold))
                    }
                    .font(.caption.weight(.bold))
                    .padding(.horizontal, 8)
                    .padding(.vertical, 4)
                    .background(.white.opacity(0.18), in: Capsule())
                    .foregroundStyle(.white)
                }
                .accessibilityLabel(L10n.t("切换显示币种，当前 \(baseCurrency)", "Change display currency, now \(baseCurrency)"))
            }

            VStack(alignment: .leading, spacing: 4) {
                Text(Money.format(monthlyTotal, code: baseCurrency))
                    .font(.system(size: 46, weight: .bold, design: .rounded))
                    .foregroundStyle(.white)
                    .contentTransition(.numericText())
                    .minimumScaleFactor(0.6)
                    .lineLimit(1)
                Text(L10n.t("平均每天 \(Money.format(monthlyTotal * 12 / 365, code: baseCurrency))", "About \(Money.format(monthlyTotal * 12 / 365, code: baseCurrency)) a day"))
                    .font(.footnote)
                    .foregroundStyle(.white.opacity(0.75))
            }

            HStack(spacing: 10) {
                heroStat(title: L10n.t("年度预计", "Yearly"), value: Money.format(monthlyTotal * 12, code: baseCurrency))
                heroStat(title: L10n.t("本月待付", "This month"), value: Money.format(remainingThisMonth, code: baseCurrency))
                heroStat(title: L10n.t("活跃订阅", "Active"), value: L10n.t("\(active.count) 个", "\(active.count)"))
            }
        }
        .padding(20)
        .background {
            ZStack {
                Theme.heroGradient
                Circle()
                    .fill(.white.opacity(0.12))
                    .frame(width: 220)
                    .offset(x: 140, y: -90)
                Circle()
                    .fill(.white.opacity(0.08))
                    .frame(width: 160)
                    .offset(x: -150, y: 110)
            }
        }
        .clipShape(RoundedRectangle(cornerRadius: 28, style: .continuous))
        .shadow(color: Theme.accent.opacity(0.35), radius: 18, y: 10)
        .padding(.top, 8)
    }

    private func heroStat(title: String, value: String) -> some View {
        VStack(alignment: .leading, spacing: 4) {
            Text(title)
                .font(.caption)
                .foregroundStyle(.white.opacity(0.75))
            Text(value)
                .font(.subheadline.weight(.semibold))
                .foregroundStyle(.white)
                .lineLimit(1)
                .minimumScaleFactor(0.7)
        }
        .frame(maxWidth: .infinity, alignment: .leading)
        .padding(.horizontal, 12)
        .padding(.vertical, 10)
        .background(.white.opacity(0.14), in: RoundedRectangle(cornerRadius: 14, style: .continuous))
    }

    // MARK: - Trials

    private func trialBanner(_ subscription: Subscription) -> some View {
        NavigationLink {
            SubscriptionDetailView(subscription: subscription)
        } label: {
            HStack(spacing: 12) {
                Image(systemName: "hourglass")
                    .font(.title3.weight(.semibold))
                    .foregroundStyle(.white)
                    .frame(width: 40, height: 40)
                    .background(Color.orange.gradient, in: RoundedRectangle(cornerRadius: 12, style: .continuous))
                VStack(alignment: .leading, spacing: 2) {
                    Text(L10n.t("\(subscription.name) 试用\(DateText.relative(subscription.startDate))结束", "\(subscription.name) trial ends \(DateText.relative(subscription.startDate).lowercased())"))
                        .font(.subheadline.weight(.semibold))
                        .foregroundStyle(.primary)
                    Text(L10n.t("到期后按 \(Money.format(subscription.price, code: subscription.currencyCode))\(subscription.cycle.suffix) 扣费", "Then \(Money.format(subscription.price, code: subscription.currencyCode))\(subscription.cycle.suffix)"))
                        .font(.caption)
                        .foregroundStyle(.secondary)
                }
                Spacer(minLength: 0)
                Image(systemName: "chevron.right")
                    .font(.footnote.weight(.semibold))
                    .foregroundStyle(.tertiary)
            }
            .card(padding: 14)
            .overlay(
                RoundedRectangle(cornerRadius: Theme.cornerRadius, style: .continuous)
                    .strokeBorder(Color.orange.opacity(0.35), lineWidth: 1)
            )
        }
        .buttonStyle(.plain)
    }

    // MARK: - Upcoming

    private var upcomingSection: some View {
        VStack(alignment: .leading, spacing: 12) {
            SectionHeader(title: L10n.t("即将扣费", "Upcoming"), subtitle: L10n.t("未来 30 天", "Next 30 days")) {
                Button(L10n.t("日历", "Calendar")) { selectedTab = .calendar }
                    .font(.subheadline.weight(.medium))
            }
            ScrollView(.horizontal, showsIndicators: false) {
                HStack(spacing: 12) {
                    ForEach(upcoming, id: \.subscription.id) { item in
                        NavigationLink {
                            SubscriptionDetailView(subscription: item.subscription)
                        } label: {
                            UpcomingCard(subscription: item.subscription, date: item.date)
                        }
                        .buttonStyle(.plain)
                    }
                }
                .padding(.horizontal, 16)
                .padding(.vertical, 4)
            }
            .padding(.horizontal, -16)
        }
    }

    // MARK: - Breakdown

    private var breakdownSection: some View {
        VStack(alignment: .leading, spacing: 12) {
            SectionHeader(title: L10n.t("支出构成", "By category")) {
                Button(L10n.t("详情", "Details")) { selectedTab = .stats }
                    .font(.subheadline.weight(.medium))
            }
            VStack(alignment: .leading, spacing: 16) {
                GeometryReader { proxy in
                    HStack(spacing: 3) {
                        ForEach(categoryTotals, id: \.category) { item in
                            Capsule()
                                .fill(item.category.color.gradient)
                                .frame(width: max(6, (proxy.size.width - CGFloat(categoryTotals.count - 1) * 3) * item.amount / max(monthlyTotal, 0.01)))
                        }
                    }
                }
                .frame(height: 12)

                ForEach(categoryTotals.prefix(4), id: \.category) { item in
                    HStack(spacing: 10) {
                        Image(systemName: item.category.symbol)
                            .font(.caption.weight(.semibold))
                            .foregroundStyle(item.category.color)
                            .frame(width: 26, height: 26)
                            .background(item.category.color.opacity(0.14), in: Circle())
                        Text(item.category.title)
                            .font(.subheadline)
                        Spacer()
                        Text(Money.format(item.amount, code: baseCurrency))
                            .font(.subheadline.weight(.semibold))
                            .monospacedDigit()
                        Text(item.amount / max(monthlyTotal, 0.01), format: .percent.precision(.fractionLength(0)))
                            .font(.caption)
                            .foregroundStyle(.secondary)
                            .frame(width: 38, alignment: .trailing)
                    }
                }
            }
            .card()
        }
    }

    // MARK: - Top

    private var topSection: some View {
        let top = active.sorted { $0.monthlyCost(in: baseCurrency) > $1.monthlyCost(in: baseCurrency) }.prefix(3)
        return VStack(alignment: .leading, spacing: 12) {
            SectionHeader(title: L10n.t("花费最高", "Top spending")) {
                Button(L10n.t("全部", "All")) { selectedTab = .subscriptions }
                    .font(.subheadline.weight(.medium))
            }
            VStack(spacing: 0) {
                ForEach(Array(top.enumerated()), id: \.element.id) { index, subscription in
                    NavigationLink {
                        SubscriptionDetailView(subscription: subscription)
                    } label: {
                        HStack(spacing: 12) {
                            IconTile(icon: subscription.icon, colorHex: subscription.colorHex, size: 40)
                            VStack(alignment: .leading, spacing: 2) {
                                Text(subscription.name)
                                    .font(.subheadline.weight(.semibold))
                                Text("\(Money.format(subscription.price, code: subscription.currencyCode))\(subscription.cycle.suffix)")
                                    .font(.caption)
                                    .foregroundStyle(.secondary)
                            }
                            Spacer()
                            VStack(alignment: .trailing, spacing: 2) {
                                Text(Money.format(subscription.monthlyCost(in: baseCurrency), code: baseCurrency))
                                    .font(.subheadline.weight(.bold))
                                    .monospacedDigit()
                                Text(L10n.t("每月折合", "Per month"))
                                    .font(.caption2)
                                    .foregroundStyle(.secondary)
                            }
                        }
                        .padding(.vertical, 10)
                        .contentShape(Rectangle())
                    }
                    .buttonStyle(.plain)
                    if index < top.count - 1 {
                        Divider().padding(.leading, 52)
                    }
                }
                if top.isEmpty {
                    Text(L10n.t("所有订阅都已暂停", "All subscriptions are paused"))
                        .font(.subheadline)
                        .foregroundStyle(.secondary)
                        .padding(.vertical, 10)
                }
            }
            .card(padding: 14)
        }
    }

    // MARK: - Empty

    private var emptyState: some View {
        VStack(spacing: 20) {
            ZStack {
                Circle()
                    .fill(Theme.heroGradient)
                    .frame(width: 120, height: 120)
                    .shadow(color: Theme.accent.opacity(0.35), radius: 20, y: 10)
                Image(systemName: "creditcard.and.123")
                    .font(.system(size: 48, weight: .semibold))
                    .foregroundStyle(.white)
            }
            .padding(.top, 40)

            VStack(spacing: 8) {
                Text(L10n.t("开始管理你的订阅", "Start tracking subscriptions"))
                    .font(.title2.weight(.bold))
                Text(L10n.t("记录每一笔自动续费，提前提醒扣费，\n看清每个月钱都花在了哪里。", "Track every renewal, get a reminder before you're charged,\nand see where the money goes each month."))
                    .font(.subheadline)
                    .foregroundStyle(.secondary)
                    .multilineTextAlignment(.center)
            }

            VStack(spacing: 12) {
                Button {
                    isAdding = true
                } label: {
                    Label(L10n.t("添加第一个订阅", "Add your first subscription"), systemImage: "plus")
                        .font(.headline)
                        .frame(maxWidth: .infinity)
                        .padding(.vertical, 14)
                        .foregroundStyle(.white)
                        .background(Theme.heroGradient, in: RoundedRectangle(cornerRadius: 16, style: .continuous))
                }
                Button(L10n.t("载入示例数据看看效果", "Load sample data")) {
                    withAnimation { SampleData.insert(into: context) }
                }
                .font(.subheadline.weight(.medium))
            }
            .padding(.horizontal, 24)
        }
        .frame(maxWidth: .infinity)
    }
}

private struct UpcomingCard: View {
    let subscription: Subscription
    let date: Date

    var body: some View {
        VStack(alignment: .leading, spacing: 12) {
            HStack(alignment: .top) {
                IconTile(icon: subscription.icon, colorHex: subscription.colorHex, size: 40)
                Spacer()
                if subscription.isTrialActive() {
                    Badge(text: L10n.t("试用", "Trial"), color: .orange)
                }
            }
            VStack(alignment: .leading, spacing: 3) {
                Text(subscription.name)
                    .font(.subheadline.weight(.semibold))
                    .lineLimit(1)
                Text(Money.format(subscription.price, code: subscription.currencyCode))
                    .font(.headline)
                    .monospacedDigit()
            }
            HStack(spacing: 4) {
                Image(systemName: "clock")
                    .font(.caption2)
                    .foregroundStyle(.secondary)
                DueLabel(date: date)
                Spacer(minLength: 0)
                Text(DateText.monthDay(date))
                    .font(.caption)
                    .foregroundStyle(.secondary)
            }
        }
        .padding(14)
        .frame(width: 158)
        .background(Color(.secondarySystemGroupedBackground), in: RoundedRectangle(cornerRadius: 20, style: .continuous))
    }
}
