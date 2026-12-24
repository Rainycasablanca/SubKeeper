import SwiftUI

/// Everything you pay for: real cards in a wallet, the rest in plain lists.
struct SubscriptionsPage: View {
    let subscriptions: [Subscription]
    let width: CGFloat
    let open: (Subscription, String) -> Void
    /// The card and how far it leans in the wallet.
    let openCard: (Subscription, Double) -> Void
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
                        Text(L10n.t("一年约 \(Money.whole(monthly * 12, code: baseCurrency))", "About \(Money.whole(monthly * 12, code: baseCurrency)) a year")).pageCaption()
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
                        // Fades in as one thing. Otherwise the cards would shine through the list in front of them.
                        .compositingGroup()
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
                            .tileRow(isFirst: index == 0, isLast: index == group.items.count - 1)
                    }
                    .buttonStyle(PressableStyle())
                    .liftsAsTile()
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

/// Real cards tucked in behind the list of their fees, fanned out a little. Tapping a line pulls its card out.
struct WalletView<MenuContent: View>: View {
    let cards: [Subscription]
    let currency: String
    let width: CGFloat
    /// The card and how far it leans in the wallet.
    let openCard: (Subscription, Double) -> Void
    @ViewBuilder let menu: (Subscription) -> MenuContent

    @Environment(Deck.self) private var deck
    @Environment(\.accessibilityReduceMotion) private var reduceMotion
    @State private var hasRisen = false
    @State private var tilt = TiltSource()

    /// How much of each card shows above the list. The rest stands behind it.
    private let peek: CGFloat = 78

    var body: some View {
        VStack(spacing: 0) {
            fan.frame(height: peek, alignment: .top)
            list
        }
        .frame(width: width)
        .onAppear {
            hasRisen = true
            if !reduceMotion { tilt.start() }
        }
        .onChange(of: deck.lifted) { _, lifted in
            // Begins level again, so the cards don't jump when the pulled one is back.
            if lifted == nil, !reduceMotion { tilt.start() }
        }
        .onDisappear { tilt.stop() }
    }

    private var fan: some View {
        ZStack(alignment: .top) {
            ForEach(Array(cards.enumerated()), id: \.element.id) { index, card in
                let key = Wallet.key(card.id)
                let turn = Wallet.turn(index, of: cards.count)
                Button { openCard(card, turn) } label: {
                    CardArt(icon: card.icon, width: Wallet.cardWidth)
                        .shadow(color: .black.opacity(0.18), radius: 9, y: 3)
                }
                .buttonStyle(PressableStyle())
                .liftsAsTile(cornerRadius: Wallet.cardWidth * 0.046)
                .contextMenu { menu(card) }
                .tracked(key)
                .opacity(deck.hidden.contains(key) ? 0 : 1)
                // Cards further in front move further. All are level while one is out: it takes off and lands exactly
                // where it stands in the wallet.
                .modifier(Sliding(source: tilt, turn: turn, depth: CGFloat(index + 1) / CGFloat(cards.count), isLevel: deck.lifted != nil))
                .modifier(Shift(y: deck.lifted == card.id ? -Wallet.lift : 0).ignoredByLayout())
                .modifier(Shift(y: hasRisen || reduceMotion ? 0 : 66).ignoredByLayout())
                .animation(Theme.Motion.pop.delay(0.14 + Double(index) * 0.06), value: hasRisen)
                .offset(x: Wallet.slide(index, of: cards.count, width: width), y: Wallet.drop(index, of: cards.count))
                .accessibilityHidden(true)
            }
        }
        .frame(maxWidth: .infinity, alignment: .top)
    }

    private var list: some View {
        let yearly = cards.reduce(0.0) { $0 + $1.yearlyCost(in: currency) }
        return VStack(spacing: 0) {
            HStack(alignment: .firstTextBaseline) {
                Text(L10n.t("信用卡", "Credit cards"))
                Spacer(minLength: Theme.Space.s)
                Text(L10n.t("每年 \(Money.whole(yearly, code: currency))", "\(Money.whole(yearly, code: currency)) a year"))
                    .font(.callout)
                    .monospacedDigit()
                    .foregroundStyle(Theme.secondary)
            }
            .font(.headline)
            .lineLimit(1)
            .padding(.horizontal, 18)
            .frame(height: 54)
            .accessibilityAddTraits(.isHeader)
            ForEach(Array(cards.enumerated()), id: \.element.id) { index, card in
                Button { openCard(card, Wallet.turn(index, of: cards.count)) } label: {
                    line(card).tileRow(isFirst: false, isLast: index == cards.count - 1)
                }
                .buttonStyle(PressableStyle())
                .liftsAsTile()
                .contextMenu { menu(card) }
            }
        }
        .tile()
    }

    private func line(_ card: Subscription) -> some View {
        HStack(spacing: Theme.Space.m) {
            VStack(alignment: .leading, spacing: 1) {
                Text(card.name).font(.body.weight(.medium)).foregroundStyle(.primary)
                Text(card.nextPaymentDate().map { L10n.t("\(card.cycle.title)，\(DateText.monthDayLong($0))", "\(card.cycle.title), \(DateText.monthDayLong($0))") } ?? card.cycle.title)
                    .font(.subheadline)
                    .foregroundStyle(Theme.secondary)
            }
            Spacer(minLength: Theme.Space.s)
            Text(Money.format(card.price, code: card.currencyCode))
                .font(.body.weight(.medium))
                .monospacedDigit()
                .foregroundStyle(.primary)
                .layoutPriority(1)
        }
        .lineLimit(1)
        .padding(.horizontal, 18)
        .frame(minHeight: 64)
        .overlay(alignment: .top) { Rectangle().fill(Theme.hairline).frame(height: 0.5).padding(.horizontal, 18) }
        .contentShape(Rectangle())
        .accessibilityElement(children: .combine)
    }
}

/// Tilting the phone lets the cards slide against each other, as they do in a real wallet.
private struct Sliding: ViewModifier {
    let source: TiltSource
    let turn: Double
    let depth: CGFloat
    let isLevel: Bool
    @Environment(\.accessibilityReduceMotion) private var reduceMotion

    func body(content: Content) -> some View {
        TimelineView(.animation(minimumInterval: 1.0 / 60, paused: reduceMotion || isLevel)) { timeline in
            let lean = isLevel ? (x: 0, y: 0) : source.lean(at: timeline.date, swaysWithoutSensor: false)
            content
                .modifier(Turn(degrees: turn + lean.x * 0.10 * Double(depth)).ignoredByLayout())
                .modifier(Shift(x: CGFloat(lean.x) * 0.55 * depth, y: CGFloat(lean.y) * 0.35 * depth).ignoredByLayout())
        }
    }
}

/// Where each card stands in the wallet.
enum Wallet {
    /// Small enough that the issuers' own pictures stay sharp.
    static let cardWidth: CGFloat = 196
    /// How far a card slides up before it leaves. Far enough to be clear of the cards in front of it.
    static let lift: CGFloat = 146

    static func key(_ id: UUID) -> String { "wallet|\(id)" }

    /// -1 for the first card, 1 for the last, 0 for a single one.
    private static func place(_ index: Int, of count: Int) -> Double {
        count < 2 ? 0 : Double(index) / Double(count - 1) * 2 - 1
    }

    static func turn(_ index: Int, of count: Int) -> Double { place(index, of: count) * min(5, 2.5 * Double(count - 1)) }

    static func slide(_ index: Int, of count: Int, width: CGFloat) -> CGFloat {
        let reach = min((width - cardWidth) / 2 - 10, 46 * CGFloat(max(count - 1, 0)))
        return CGFloat(place(index, of: count)) * reach
    }

    /// The outer cards sit a little lower, as in a hand of cards.
    static func drop(_ index: Int, of count: Int) -> CGFloat {
        let place = place(index, of: count)
        return 4 + CGFloat(place * place) * 5
    }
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
