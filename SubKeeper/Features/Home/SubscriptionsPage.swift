import SwiftUI

/// Everything you pay for: real cards in a wallet, the rest in plain lists.
struct SubscriptionsPage: View {
    let subscriptions: [Subscription]
    let width: CGFloat
    let open: (Subscription, String) -> Void
    let openCard: (Subscription, String) -> Void
    let onTogglePause: (Subscription) -> Void
    let onDelete: (Subscription) -> Void

    @AppStorage(AppSettings.baseCurrencyKey) private var baseCurrency = AppSettings.defaultCurrency
    @AppStorage("allSort") private var sortRaw = AllSort.category.rawValue
    @State private var searchText = ""
    @State private var isSearching = false
    @FocusState private var isFocused: Bool

    var body: some View {
        let active = subscriptions.filter { !$0.isPaused }
        let monthly = active.reduce(0) { $0 + $1.monthlyCost(in: baseCurrency) }
        let contents = AllContents(subscriptions: subscriptions, sort: AllSort(rawValue: sortRaw) ?? .category, search: searchText, currency: baseCurrency)

        PageScroll {
            VStack(alignment: .leading, spacing: 0) {
                HStack(spacing: 10) {
                    if isSearching { searchField } else {
                        Text(L10n.t("一年 \(Money.whole(monthly * 12, code: baseCurrency))", "\(Money.whole(monthly * 12, code: baseCurrency)) a year")).pageCaption()
                        Spacer(minLength: 0)
                    }
                    CircleButton(symbol: isSearching ? "xmark" : "magnifyingglass", label: isSearching ? L10n.t("取消搜索", "Cancel search") : L10n.t("搜索", "Search")) {
                        withAnimation(Theme.Motion.selection) { isSearching.toggle() }
                        isFocused = isSearching
                        if !isSearching { searchText = "" }
                    }
                    if !isSearching { sortMenu }
                }
                .entrance(0)
                Text(L10n.t("\(active.count) 个订阅", active.count == 1 ? "1 subscription" : "\(active.count) subscriptions"))
                    .pageTitle()
                    .entrance(1)
                Text(L10n.t("平均每月 \(Money.format(monthly, code: baseCurrency))。", "\(Money.format(monthly, code: baseCurrency)) a month on average."))
                    .foregroundStyle(.primary)
                    .pageLead()
                    .entrance(2)

                if !contents.cards.isEmpty {
                    WalletView(cards: contents.cards, currency: baseCurrency, width: width - 40, openCard: openCard, menu: menu)
                        .padding(.top, Theme.Space.l)
                        .entrance(3)
                }
                if contents.isEmpty {
                    ContentUnavailableView.search(text: searchText).padding(.top, 40)
                }
                ForEach(Array(contents.groups.enumerated()), id: \.element.id) { index, group in
                    section(group).padding(.top, 26).entrance(4 + index)
                }
                if searchText.isEmpty { currencySplit(active).padding(.top, 26).entrance(5 + contents.groups.count) }
            }
            .padding(.horizontal, 20)
        }
    }

    private func section(_ group: AllContents.Group) -> some View {
        VStack(alignment: .leading, spacing: 10) {
            HStack(alignment: .firstTextBaseline, spacing: Theme.Space.s) {
                Text(group.title)
                Text(group.share).font(.subheadline).foregroundStyle(Theme.secondary)
                Spacer(minLength: Theme.Space.s)
                if let amount = group.amount {
                    Text(L10n.t("每月 \(Money.format(amount, code: baseCurrency))", "\(Money.format(amount, code: baseCurrency)) / mo"))
                        .font(.callout)
                        .monospacedDigit()
                        .foregroundStyle(Theme.secondary)
                }
            }
            .font(.headline)
            .lineLimit(1)
            .padding(.horizontal, 4)
            .accessibilityElement(children: .combine)
            .accessibilityAddTraits(.isHeader)
            VStack(spacing: 0) {
                ForEach(Array(group.items.enumerated()), id: \.element.id) { index, subscription in
                    let key = HomeTab.subscriptions.key(subscription.id)
                    Button { open(subscription, key) } label: {
                        SubscriptionRow(subscription: subscription, key: key, isFirst: index == 0, detail: schedule(of: subscription))
                    }
                    .buttonStyle(PressableStyle())
                    .contextMenu { menu(subscription) }
                }
            }
            .tile()
        }
    }

    @ViewBuilder
    private func menu(_ subscription: Subscription) -> some View {
        Button { onTogglePause(subscription) } label: {
            Label(subscription.isPaused ? L10n.t("恢复", "Resume") : L10n.t("暂停", "Pause"), systemImage: subscription.isPaused ? "play" : "pause")
        }
        Button(role: .destructive) { onDelete(subscription) } label: {
            Label(L10n.t("删除", "Delete"), systemImage: "trash")
        }
    }

    private func schedule(of subscription: Subscription) -> String {
        guard let next = subscription.nextPaymentDate() else { return subscription.cycle.title }
        if subscription.isTrialActive() { return L10n.t("试用到 \(DateText.monthDayLong(next))", "Trial until \(DateText.monthDayLong(next))") }
        return L10n.t("\(subscription.cycle.title)，\(DateText.monthDayLong(next))", "\(subscription.cycle.title), \(DateText.monthDayLong(next))")
    }

    private var searchField: some View {
        HStack(spacing: Theme.Space.s) {
            Image(systemName: "magnifyingglass").foregroundStyle(Theme.secondary)
            TextField(L10n.t("搜索订阅", "Search"), text: $searchText)
                .focused($isFocused)
                .autocorrectionDisabled()
                .submitLabel(.search)
        }
        .font(.body)
        .padding(.horizontal, 14)
        .frame(height: 44)
        .background(Theme.fill, in: Capsule())
        .transition(.opacity)
    }

    private var sortMenu: some View {
        Menu {
            Picker(L10n.t("排序方式", "Sort by"), selection: $sortRaw.animation(Theme.Motion.calm)) {
                ForEach(AllSort.allCases) { Text($0.title).tag($0.rawValue) }
            }
        } label: {
            CircleLabel(symbol: "arrow.up.arrow.down")
        }
        .accessibilityLabel(L10n.t("排序", "Sort"))
    }

    /// Only worth showing to someone who really pays in more than one currency.
    @ViewBuilder
    private func currencySplit(_ active: [Subscription]) -> some View {
        let groups = Dictionary(grouping: active, by: \.currencyCode)
            .map { (code: String, items: [Subscription]) -> (code: String, count: Int, amount: Double) in
                (code: code, count: items.count, amount: items.reduce(0.0) { $0 + $1.price * $1.cycle.monthlyFactor })
            }
            .sorted { $0.code < $1.code }
        if groups.count > 1 {
            VStack(alignment: .leading, spacing: 10) {
                Text(L10n.t("按扣费币种", "By billing currency")).font(.headline).padding(.horizontal, 4)
                VStack(spacing: 0) {
                    ForEach(Array(groups.enumerated()), id: \.element.code) { index, group in
                        HStack {
                            Text(CurrencyConverter.name(for: group.code))
                            Text(L10n.t("\(group.count) 个", "\(group.count)")).foregroundStyle(Theme.secondary)
                            Spacer()
                            Text(L10n.t("每月 \(Money.format(group.amount, code: group.code))", "\(Money.format(group.amount, code: group.code)) / mo")).monospacedDigit()
                        }
                        .font(.body)
                        .frame(height: 52)
                        .overlay(alignment: .top) { if index > 0 { Divider() } }
                    }
                }
                .padding(.horizontal, 18)
                .tile()
            }
        }
    }
}

// MARK: - Wallet

/// Real cards standing in a pocket. The pocket's front hides their lower half.
struct WalletView<MenuContent: View>: View {
    let cards: [Subscription]
    let currency: String
    let width: CGFloat
    let openCard: (Subscription, String) -> Void
    @ViewBuilder let menu: (Subscription) -> MenuContent

    @Environment(Deck.self) private var deck
    @Environment(\.accessibilityReduceMotion) private var reduceMotion
    @State private var hasRisen = false

    private var strip: CGFloat { cards.count > 5 ? 42 : 52 }
    private let pocket: CGFloat = 98

    var body: some View {
        let face = width - 28
        let cardHeight = face / 1.586
        let height = CGFloat(cards.count - 1) * strip + cardHeight + 9
        ZStack(alignment: .top) {
            UnevenRoundedRectangle(topLeadingRadius: 28, bottomLeadingRadius: 28, bottomTrailingRadius: 28, topTrailingRadius: 28, style: .continuous)
                .fill(Theme.fill)
                .padding(.top, 34)
            ForEach(Array(cards.enumerated()), id: \.element.id) { index, card in
                let key = WalletKeys.key(card.id)
                Button { openCard(card, key) } label: {
                    CardArt(icon: card.icon, width: face)
                        .shadow(color: .black.opacity(0.16), radius: 11, y: -5)
                }
                .buttonStyle(PressableStyle())
                .contextMenu { menu(card) }
                .opacity(deck.hidden.contains(key) ? 0 : 1)
                .modifier(Shift(y: deck.lifted == card.id ? -WalletKeys.lift : 0).ignoredByLayout())
                .onGeometryChange(for: CGRect.self) { $0.frame(in: .named(Deck.space)) } action: { deck.frames[key] = $0 }
                .modifier(Shift(y: hasRisen || reduceMotion ? 0 : cardHeight).ignoredByLayout())
                .animation(Theme.Motion.pop.delay(0.12 + Double(cards.count - 1 - index) * 0.07), value: hasRisen)
                .padding(.top, CGFloat(index) * strip)
                .accessibilityLabel("\(card.name), \(Money.format(card.price, code: card.currencyCode))")
            }
        }
        .frame(width: width, height: height, alignment: .top)
        // Cards may rise above the wallet but never show below it.
        .mask(alignment: .bottom) {
            UnevenRoundedRectangle(bottomLeadingRadius: 28, bottomTrailingRadius: 28, style: .continuous)
                .frame(width: width + 80, height: height + 600)
        }
        .overlay(alignment: .bottom) { front }
        .onAppear { hasRisen = true }
    }

    private var front: some View {
        let yearly = cards.reduce(0.0) { $0 + $1.yearlyCost(in: currency) }
        let next = cards.compactMap { $0.nextPaymentDate() }.min()
        return VStack(spacing: 3) {
            HStack(alignment: .firstTextBaseline) {
                Text(L10n.t("信用卡", "Credit cards"))
                Spacer(minLength: Theme.Space.s)
                Text(Money.whole(yearly, code: currency)).monospacedDigit()
            }
            .font(.headline)
            HStack(alignment: .firstTextBaseline) {
                Text(next.map { L10n.t("\(cards.count) 张，下一笔 \(DateText.monthDayLong($0))", "\(cards.count) cards, next fee \(DateText.monthDayLong($0))") } ?? "")
                Spacer(minLength: Theme.Space.s)
                Text(L10n.t("每年", "a year"))
            }
            .font(.subheadline)
            .foregroundStyle(Theme.secondary)
        }
        .lineLimit(1)
        .padding(.horizontal, 20)
        .frame(height: pocket)
        .background(.regularMaterial, in: UnevenRoundedRectangle(topLeadingRadius: 26, bottomLeadingRadius: 28, bottomTrailingRadius: 28, topTrailingRadius: 26, style: .continuous))
        .shadow(color: .black.opacity(0.08), radius: 12, y: -6)
        .accessibilityElement(children: .combine)
        .accessibilitySortPriority(1)
    }
}

enum WalletKeys {
    /// How far a card slides up before it leaves the wallet.
    static let lift: CGFloat = 140
    static func key(_ id: UUID) -> String { "wallet|\(id)" }
}

// MARK: - Row

struct SubscriptionRow: View {
    let subscription: Subscription
    let key: String
    let isFirst: Bool
    let detail: String

    var body: some View {
        HStack(spacing: 14) {
            TrackedIcon(subscription: subscription, key: key, size: 42)
                .saturation(subscription.isPaused ? 0 : 1)
            VStack(alignment: .leading, spacing: 1) {
                Text(subscription.name).font(.body.weight(.medium)).foregroundStyle(subscription.isPaused ? Theme.secondary : Color.primary)
                Text(detail)
                    .font(.subheadline)
                    .foregroundStyle(subscription.isTrialActive() ? AnyShapeStyle(Tone.soon) : AnyShapeStyle(Theme.secondary))
            }
            .lineLimit(1)
            Spacer(minLength: Theme.Space.s)
            Text(Money.format(subscription.price, code: subscription.currencyCode))
                .font(.body.weight(.medium))
                .monospacedDigit()
                .foregroundStyle(subscription.isPaused ? Theme.secondary : Color.primary)
                .lineLimit(1)
                .layoutPriority(1)
        }
        .padding(.horizontal, Theme.Space.l)
        .frame(minHeight: 68)
        .overlay(alignment: .top) {
            if !isFirst { Rectangle().fill(Theme.hairline).frame(height: 0.5).padding(.leading, 72).padding(.trailing, Theme.Space.l) }
        }
        .contentShape(Rectangle())
        .accessibilityElement(children: .combine)
    }
}
