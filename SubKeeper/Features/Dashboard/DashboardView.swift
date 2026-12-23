import SwiftData
import SwiftUI

struct DashboardView: View {
    @Binding var selectedTab: AppTab

    @Environment(\.modelContext) private var context
    @Environment(ExchangeRateStore.self) private var rates
    @Query(sort: \Subscription.name) private var subscriptions: [Subscription]
    @AppStorage(AppSettings.baseCurrencyKey) private var baseCurrency = AppSettings.defaultCurrency
    @State private var isAdding = false
    #if DEBUG
    @State private var debugDetail: Subscription?
    @State private var showsDebugSheet = false
    #endif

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

    /// Credit cards that have a real card face to show.
    private var cards: [Subscription] {
        active
            .filter { BrandLogo.cardImage(for: $0.icon) != nil }
            .sorted { ($0.nextPaymentDate() ?? .distantFuture) < ($1.nextPaymentDate() ?? .distantFuture) }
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
                VStack(spacing: Theme.Space.xxl) {
                    if subscriptions.isEmpty {
                        emptyState
                    } else {
                        VStack(spacing: Theme.Space.m) {
                            statementCard
                            ForEach(endingTrials) { trialNotice($0) }
                        }
                        if !upcoming.isEmpty { upcomingSection }
                        if !cards.isEmpty { cardsSection }
                        if !categoryTotals.isEmpty { breakdownSection }
                        topSection
                    }
                }
                .padding(.horizontal, Theme.Space.l)
                .padding(.bottom, Theme.Space.xxl)
            }
            .screenshotAnchor()
            .canvasBackground()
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
            #if DEBUG
            // CI photographs deeper screens with `-openScreen add|detail|card|edit|icons|converter`.
            .navigationDestination(item: $debugDetail) { SubscriptionDetailView(subscription: $0) }
            .sheet(isPresented: $showsDebugSheet) {
                NavigationStack {
                    switch UserDefaults.standard.string(forKey: "openScreen") {
                    case "edit":
                        if let card = cards.first { SubscriptionEditorView(editing: card) { showsDebugSheet = false } }
                    case "icons": IconPickerView(icon: .constant(IconPickerView.brandIcons[0]), colorHex: Theme.defaultAccentHex)
                    default: CurrencyConverterView()
                    }
                }
            }
            .task {
                try? await Task.sleep(for: .seconds(2))
                switch UserDefaults.standard.string(forKey: "openScreen") {
                case "add": isAdding = true
                case "detail": debugDetail = upcoming.first?.subscription
                case "card": debugDetail = cards.first
                case "edit", "icons", "converter": showsDebugSheet = true
                default: break
                }
            }
            #endif
        }
    }

    // MARK: - Statement

    /// The one focal point of the page: what everything costs, set like a statement on an engraved card.
    private var statementCard: some View {
        VStack(alignment: .leading, spacing: 0) {
            HStack {
                Text(L10n.t("每月订阅支出", "Monthly spending"))
                    .font(.subheadline)
                    .foregroundStyle(.white.opacity(0.72))
                Spacer()
                currencyMenu
            }
            AmountText(amount: monthlyTotal, code: baseCurrency, size: 56)
                .foregroundStyle(.white)
                .padding(.top, Theme.Space.xl)
            Text(L10n.t("平均每天 \(Money.format(monthlyTotal * 12 / 365, code: baseCurrency))", "About \(Money.format(monthlyTotal * 12 / 365, code: baseCurrency)) a day"))
                .font(.footnote)
                .foregroundStyle(.white.opacity(0.6))
                .padding(.top, Theme.Space.xs)
            Rectangle()
                .fill(.white.opacity(0.14))
                .frame(height: 0.5)
                .padding(.vertical, Theme.Space.xl)
            HStack(alignment: .top, spacing: Theme.Space.l) {
                figure(L10n.t("年度预计", "Yearly"), Money.format(monthlyTotal * 12, code: baseCurrency))
                figure(L10n.t("本月待付", "This month"), Money.format(remainingThisMonth, code: baseCurrency))
                figure(L10n.t("活跃订阅", "Active"), L10n.t("\(active.count) 个", "\(active.count)"))
            }
        }
        .padding(Theme.Space.xl)
        .background {
            ZStack {
                Theme.ink
                EngravedPattern()
            }
        }
        .clipShape(RoundedRectangle(cornerRadius: 28, style: .continuous))
        .overlay {
            RoundedRectangle(cornerRadius: 28, style: .continuous)
                .strokeBorder(LinearGradient(colors: [.white.opacity(0.32), .white.opacity(0.04)], startPoint: .topLeading, endPoint: .bottomTrailing), lineWidth: 0.7)
        }
        .shadow(color: .black.opacity(0.16), radius: 22, y: 12)
        .padding(.top, Theme.Space.s)
    }

    private var currencyMenu: some View {
        Menu {
            Picker(L10n.t("显示币种", "Display currency"), selection: $baseCurrency.animation(Theme.Motion.calm)) {
                ForEach(CurrencyCatalog.currencies) { currency in
                    Text("\(currency.code) · \(currency.name)").tag(currency.code)
                }
            }
        } label: {
            HStack(spacing: Theme.Space.xs) {
                Text(baseCurrency)
                Image(systemName: "chevron.up.chevron.down")
                    .font(.system(size: 9, weight: .semibold))
                    .foregroundStyle(.white.opacity(0.6))
            }
            .font(.footnote.weight(.medium))
            .foregroundStyle(.white)
            .padding(.horizontal, Theme.Space.m)
            .frame(height: 30)
            .overlay(Capsule().strokeBorder(.white.opacity(0.24), lineWidth: 0.7))
            .contentShape(Capsule().inset(by: -7))
        }
        .accessibilityLabel(L10n.t("切换显示币种，当前 \(baseCurrency)", "Change display currency, now \(baseCurrency)"))
    }

    private func figure(_ title: String, _ value: String) -> some View {
        VStack(alignment: .leading, spacing: Theme.Space.xs) {
            Text(title)
                .font(.caption)
                .foregroundStyle(.white.opacity(0.6))
            Text(value)
                .font(.callout.weight(.medium))
                .monospacedDigit()
                .foregroundStyle(.white)
                .lineLimit(1)
                .minimumScaleFactor(0.7)
        }
        .frame(maxWidth: .infinity, alignment: .leading)
    }

    // MARK: - Trials

    private func trialNotice(_ subscription: Subscription) -> some View {
        NavigationLink {
            SubscriptionDetailView(subscription: subscription)
        } label: {
            HStack(spacing: Theme.Space.m) {
                IconTile(icon: subscription.icon, colorHex: subscription.colorHex, size: 36)
                VStack(alignment: .leading, spacing: 2) {
                    Text(L10n.t("\(subscription.name) 试用期 · \(DateText.relative(subscription.startDate))结束", "\(subscription.name) trial ends \(DateText.relative(subscription.startDate).lowercased())"))
                        .font(.subheadline.weight(.medium))
                        .foregroundStyle(Tone.soon)
                    Text(L10n.t("到期后按 \(Money.format(subscription.price, code: subscription.currencyCode))\(subscription.cycle.suffix) 扣费", "Then \(Money.format(subscription.price, code: subscription.currencyCode))\(subscription.cycle.suffix)"))
                        .font(.caption)
                        .foregroundStyle(.secondary)
                }
                Spacer(minLength: 0)
                Image(systemName: "chevron.right")
                    .font(.caption.weight(.semibold))
                    .foregroundStyle(.tertiary)
            }
            .card(padding: Theme.Space.l)
        }
        .buttonStyle(PressableStyle())
    }

    // MARK: - Upcoming

    /// A ledger: the date leads each line, because "when" is the question here.
    private var upcomingSection: some View {
        VStack(alignment: .leading, spacing: Theme.Space.m) {
            SectionHeader(title: L10n.t("即将扣费", "Upcoming"), subtitle: L10n.t("未来 30 天", "Next 30 days")) {
                Button(L10n.t("日历", "Calendar")) { selectedTab = .calendar }
                    .font(.subheadline)
            }
            VStack(spacing: 0) {
                let rows = Array(upcoming.prefix(5))
                ForEach(Array(rows.enumerated()), id: \.element.subscription.id) { index, item in
                    NavigationLink {
                        SubscriptionDetailView(subscription: item.subscription)
                    } label: {
                        LedgerRow(subscription: item.subscription, date: item.date)
                    }
                    .buttonStyle(PressableStyle())
                    if index < rows.count - 1 {
                        Rectangle().fill(Theme.hairline).frame(height: 0.5).padding(.leading, 56)
                    }
                }
            }
            .padding(.horizontal, Theme.Space.l)
            .padding(.vertical, Theme.Space.xs)
            .card(padding: 0)
        }
    }

    // MARK: - Cards

    private var cardsSection: some View {
        VStack(alignment: .leading, spacing: Theme.Space.m) {
            SectionHeader(title: L10n.t("我的卡片", "My cards"), subtitle: L10n.t("年费", "Annual fees"))
            ScrollView(.horizontal, showsIndicators: false) {
                HStack(alignment: .top, spacing: Theme.Space.l) {
                    ForEach(cards) { subscription in
                        NavigationLink {
                            SubscriptionDetailView(subscription: subscription)
                        } label: {
                            VStack(alignment: .leading, spacing: Theme.Space.l) {
                                CardFace(icon: subscription.icon, width: 252)
                                VStack(alignment: .leading, spacing: 2) {
                                    Text(subscription.name)
                                        .font(.subheadline.weight(.medium))
                                        .lineLimit(1)
                                    HStack(spacing: Theme.Space.xs) {
                                        Text("\(Money.format(subscription.price, code: subscription.currencyCode))\(subscription.cycle.suffix)")
                                            .monospacedDigit()
                                        if let next = subscription.nextPaymentDate() {
                                            Text("· \(DateText.monthDay(next))")
                                        }
                                    }
                                    .font(.caption)
                                    .foregroundStyle(.secondary)
                                }
                            }
                            .frame(width: 252, alignment: .leading)
                        }
                        .buttonStyle(PressableStyle())
                    }
                }
                .padding(.horizontal, Theme.Space.l)
                .padding(.top, Theme.Space.xs)
                .padding(.bottom, Theme.Space.s)
                .scrollTargetLayout()
            }
            .scrollTargetBehavior(.viewAligned)
            .scrollClipDisabled()
            .padding(.horizontal, -Theme.Space.l)
        }
    }

    // MARK: - Breakdown

    private var breakdownSection: some View {
        VStack(alignment: .leading, spacing: Theme.Space.m) {
            SectionHeader(title: L10n.t("支出构成", "By category")) {
                Button(L10n.t("详情", "Details")) { selectedTab = .stats }
                    .font(.subheadline)
            }
            VStack(alignment: .leading, spacing: Theme.Space.l) {
                GeometryReader { proxy in
                    HStack(spacing: 2) {
                        ForEach(categoryTotals, id: \.category) { item in
                            Rectangle()
                                .fill(item.category.color)
                                .frame(width: max(3, (proxy.size.width - CGFloat(categoryTotals.count - 1) * 2) * item.amount / max(monthlyTotal, 0.01)))
                        }
                    }
                    .clipShape(Capsule())
                }
                .frame(height: 8)
                .padding(.bottom, Theme.Space.xs)

                ForEach(categoryTotals.prefix(4), id: \.category) { item in
                    HStack(spacing: Theme.Space.m) {
                        Circle().fill(item.category.color).frame(width: 8, height: 8)
                        Text(item.category.title)
                            .font(.subheadline)
                        Spacer()
                        Text(item.amount / max(monthlyTotal, 0.01), format: .percent.precision(.fractionLength(0)))
                            .font(.footnote)
                            .monospacedDigit()
                            .foregroundStyle(.secondary)
                        Text(Money.format(item.amount, code: baseCurrency))
                            .font(.subheadline.weight(.medium))
                            .monospacedDigit()
                            .frame(minWidth: 84, alignment: .trailing)
                    }
                }
            }
            .card(padding: Theme.Space.xl)
        }
    }

    // MARK: - Top

    private var topSection: some View {
        let top = active.sorted { $0.monthlyCost(in: baseCurrency) > $1.monthlyCost(in: baseCurrency) }.prefix(3)
        return VStack(alignment: .leading, spacing: Theme.Space.m) {
            SectionHeader(title: L10n.t("花费最高", "Top spending"), subtitle: L10n.t("每月折合", "Per month")) {
                Button(L10n.t("全部", "All")) { selectedTab = .subscriptions }
                    .font(.subheadline)
            }
            VStack(spacing: 0) {
                ForEach(Array(top.enumerated()), id: \.element.id) { index, subscription in
                    NavigationLink {
                        SubscriptionDetailView(subscription: subscription)
                    } label: {
                        HStack(spacing: Theme.Space.l) {
                            IconTile(icon: subscription.icon, colorHex: subscription.colorHex, size: 40)
                            VStack(alignment: .leading, spacing: 2) {
                                Text(subscription.name)
                                    .font(.subheadline.weight(.medium))
                                    .lineLimit(1)
                                Text("\(Money.format(subscription.price, code: subscription.currencyCode))\(subscription.cycle.suffix)")
                                    .font(.caption)
                                    .foregroundStyle(.secondary)
                            }
                            Spacer(minLength: Theme.Space.s)
                            Text(Money.format(subscription.monthlyCost(in: baseCurrency), code: baseCurrency))
                                .font(.callout.weight(.medium))
                                .monospacedDigit()
                        }
                        .padding(.vertical, Theme.Space.m)
                        .contentShape(Rectangle())
                    }
                    .buttonStyle(PressableStyle())
                    if index < top.count - 1 {
                        Rectangle().fill(Theme.hairline).frame(height: 0.5).padding(.leading, 56)
                    }
                }
                if top.isEmpty {
                    Text(L10n.t("所有订阅都已暂停", "All subscriptions are paused"))
                        .font(.subheadline)
                        .foregroundStyle(.secondary)
                        .padding(.vertical, Theme.Space.m)
                }
            }
            .padding(.horizontal, Theme.Space.l)
            .padding(.vertical, Theme.Space.xs)
            .card(padding: 0)
        }
    }

    // MARK: - Empty

    private var emptyState: some View {
        VStack(spacing: Theme.Space.xxl) {
            // A blank statement card: shows what the page will become, instead of a generic icon.
            ZStack {
                Theme.ink
                EngravedPattern()
                VStack(alignment: .leading) {
                    Text(L10n.t("每月订阅支出", "Monthly spending"))
                        .font(.subheadline)
                        .foregroundStyle(.white.opacity(0.72))
                    Spacer()
                    AmountText(amount: 0, code: baseCurrency, size: 48)
                        .foregroundStyle(.white)
                }
                .frame(maxWidth: .infinity, alignment: .leading)
                .padding(Theme.Space.xl)
            }
            .frame(height: 190)
            .clipShape(RoundedRectangle(cornerRadius: 28, style: .continuous))
            .shadow(color: .black.opacity(0.16), radius: 22, y: 12)
            .padding(.top, Theme.Space.s)
            .accessibilityHidden(true)

            VStack(spacing: Theme.Space.s) {
                Text(L10n.t("开始管理你的订阅", "Start tracking subscriptions"))
                    .font(.title2.weight(.semibold))
                Text(L10n.t("记录每一笔自动续费，提前提醒扣费，\n看清每个月钱都花在了哪里。", "Track every renewal, get a reminder before you're charged,\nand see where the money goes each month."))
                    .font(.subheadline)
                    .foregroundStyle(.secondary)
                    .multilineTextAlignment(.center)
                    .lineSpacing(4)
            }

            VStack(spacing: Theme.Space.l) {
                Button {
                    isAdding = true
                } label: {
                    Text(L10n.t("添加第一个订阅", "Add your first subscription"))
                        .font(.headline)
                        .frame(maxWidth: .infinity)
                        .frame(height: 52)
                        .foregroundStyle(.white)
                        .background(Theme.inkSolid, in: Capsule())
                }
                Button(L10n.t("载入示例数据看看效果", "Load sample data")) {
                    withAnimation { SampleData.insert(into: context) }
                }
                .font(.subheadline)
            }
        }
        .frame(maxWidth: .infinity)
    }
}

/// One upcoming payment, led by its date.
private struct LedgerRow: View {
    let subscription: Subscription
    let date: Date

    var body: some View {
        HStack(spacing: Theme.Space.l) {
            VStack(spacing: 0) {
                Text("\(Calendar.current.component(.day, from: date))")
                    .font(.system(size: 22, weight: .regular, design: .serif))
                Text(date.formatted(.dateTime.month(.abbreviated).locale(L10n.locale)))
                    .font(.caption2)
                    .foregroundStyle(.secondary)
            }
            .frame(width: 40)
            VStack(alignment: .leading, spacing: 2) {
                HStack(spacing: Theme.Space.s) {
                    Text(subscription.name)
                        .font(.subheadline.weight(.medium))
                        .lineLimit(1)
                    if subscription.isTrialActive() {
                        Badge(text: L10n.t("试用", "Trial"), color: Tone.soon)
                    }
                }
                DueLabel(date: date)
            }
            Spacer(minLength: Theme.Space.s)
            Text(Money.format(subscription.price, code: subscription.currencyCode))
                .font(.callout.weight(.medium))
                .monospacedDigit()
            IconTile(icon: subscription.icon, colorHex: subscription.colorHex, size: 32)
        }
        .padding(.vertical, Theme.Space.m)
        .contentShape(Rectangle())
        .accessibilityElement(children: .combine)
    }
}
