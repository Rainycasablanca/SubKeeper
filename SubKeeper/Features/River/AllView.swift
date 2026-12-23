import SwiftUI

enum AllSort: String, CaseIterable, Identifiable {
    case category, nextPayment, price, name, recent

    var id: String { rawValue }

    var title: String {
        switch self {
        case .category: L10n.t("按类别", "By category")
        case .nextPayment: L10n.t("下次扣费", "Next payment")
        case .price: L10n.t("每月花费", "Monthly cost")
        case .name: L10n.t("名称", "Name")
        case .recent: L10n.t("最近添加", "Recently added")
        }
    }
}

/// What the "All" page shows: real cards in a wallet, everything else in a plain list.
struct AllContents {
    struct Group: Identifiable {
        var title = ""
        var share = ""
        var amount: Double?
        var items: [Subscription]
        var id: String { title }
    }

    /// Active credit cards with a real face. Nothing else belongs in a wallet.
    let cards: [Subscription]
    let groups: [Group]
    var isEmpty: Bool { cards.isEmpty && groups.isEmpty }

    init(subscriptions: [Subscription], sort: AllSort, search: String, currency: String) {
        let overall = max(subscriptions.filter { !$0.isPaused }.reduce(0.0) { $0 + $1.monthlyCost(in: currency) }, 0.01)
        let matches = subscriptions.filter {
            search.isEmpty || $0.name.localizedCaseInsensitiveContains(search) || $0.notes.localizedCaseInsensitiveContains(search)
                || $0.category.title.localizedCaseInsensitiveContains(search)
        }
        func belongsInWallet(_ subscription: Subscription) -> Bool {
            !subscription.isPaused && BrandLogo.cardImage(for: subscription.icon) != nil
        }
        cards = matches.filter(belongsInWallet)
            .sorted { Self.isBefore($0, $1, sort: sort == .category ? .nextPayment : sort, currency: currency) }

        let rest = matches.filter { !$0.isPaused && !belongsInWallet($0) }
        var groups: [Group] = []
        if sort == .category {
            groups = Dictionary(grouping: rest, by: \.category)
                .map { (category: SubscriptionCategory, items: [Subscription]) -> Group in
                    let amount = items.reduce(0.0) { $0 + $1.monthlyCost(in: currency) }
                    return Group(
                        title: category.title,
                        share: (amount / overall).formatted(.percent.precision(.fractionLength(0))),
                        amount: amount,
                        items: items.sorted { $0.monthlyCost(in: currency) > $1.monthlyCost(in: currency) }
                    )
                }
                .sorted { ($0.amount ?? 0, $1.title) > ($1.amount ?? 0, $0.title) }
        } else if !rest.isEmpty {
            groups = [Group(
                title: L10n.t("订阅", "Subscriptions"),
                amount: rest.reduce(0.0) { $0 + $1.monthlyCost(in: currency) },
                items: rest.sorted { Self.isBefore($0, $1, sort: sort, currency: currency) }
            )]
        }
        let paused = matches.filter(\.isPaused).sorted { $0.name.localizedStandardCompare($1.name) == .orderedAscending }
        if !paused.isEmpty { groups.append(Group(title: L10n.t("已暂停", "Paused"), items: paused)) }
        self.groups = groups
    }

    private static func isBefore(_ lhs: Subscription, _ rhs: Subscription, sort: AllSort, currency: String) -> Bool {
        switch sort {
        case .nextPayment: (lhs.nextPaymentDate() ?? .distantFuture) < (rhs.nextPaymentDate() ?? .distantFuture)
        case .category, .price: lhs.monthlyCost(in: currency) > rhs.monthlyCost(in: currency)
        case .name: lhs.name.localizedStandardCompare(rhs.name) == .orderedAscending
        case .recent: lhs.createdAt > rhs.createdAt
        }
    }
}

struct AllList: View {
    let contents: AllContents
    let currency: String
    let width: CGFloat
    let namespace: Namespace.ID
    let onTogglePause: (Subscription) -> Void
    let onDelete: (Subscription) -> Void

    var body: some View {
        VStack(alignment: .leading, spacing: Theme.Space.xxl) {
            if !contents.cards.isEmpty { wallet }
            ForEach(contents.groups) { group in
                VStack(alignment: .leading, spacing: Theme.Space.xs) {
                    header(group.title, detail: group.share, amount: group.amount)
                    ForEach(group.items) { row($0) }
                }
            }
        }
        .padding(.horizontal, 24)
    }

    private func header(_ title: String, detail: String, amount: Double?) -> some View {
        HStack(alignment: .firstTextBaseline, spacing: Theme.Space.s) {
            Text(title).font(.headline)
            Text(detail).font(.subheadline).foregroundStyle(.secondary)
            Spacer(minLength: Theme.Space.s)
            if let amount {
                Text(L10n.t("每月 \(Money.format(amount, code: currency))", "\(Money.format(amount, code: currency)) / mo"))
                    .font(.subheadline)
                    .monospacedDigit()
                    .foregroundStyle(.secondary)
            }
        }
        .lineLimit(1)
        .accessibilityElement(children: .combine)
        .accessibilityAddTraits(.isHeader)
    }

    // MARK: - Wallet

    private var wallet: some View {
        let cards = contents.cards
        let face = width - 48
        let faceHeight = face / 1.586
        let strip: CGFloat = cards.count > 5 ? 48 : 64
        let yearly = cards.reduce(0.0) { $0 + $1.yearlyCost(in: currency) }
        return VStack(alignment: .leading, spacing: Theme.Space.l) {
            HStack(alignment: .firstTextBaseline, spacing: Theme.Space.s) {
                Text(L10n.t("信用卡", "Credit cards")).font(.headline)
                Text(L10n.t("\(cards.count) 张", "\(cards.count)")).font(.subheadline).foregroundStyle(.secondary)
                Spacer(minLength: Theme.Space.s)
                Text(L10n.t("年费共 \(Money.whole(yearly, code: currency))", "\(Money.whole(yearly, code: currency)) / yr"))
                    .font(.subheadline)
                    .monospacedDigit()
                    .foregroundStyle(.secondary)
            }
            .accessibilityElement(children: .combine)
            .accessibilityAddTraits(.isHeader)

            ZStack(alignment: .top) {
                ForEach(Array(cards.enumerated()), id: \.element.id) { index, card in
                    let source = "wallet-\(card.id)"
                    NavigationLink(value: Route.detail(card, source: source)) {
                        WalletFace(icon: card.icon, width: face, height: faceHeight)
                            .zoomSource(id: source, in: namespace)
                    }
                    .buttonStyle(PressableStyle())
                    .contextMenu { menu(card) }
                    .padding(.top, CGFloat(index) * strip)
                    .accessibilityLabel(card.name)
                }
            }
            .frame(height: faceHeight + CGFloat(cards.count - 1) * strip, alignment: .top)

            VStack(spacing: 0) {
                ForEach(cards) { card in
                    NavigationLink(value: Route.detail(card, source: "wallet-\(card.id)")) {
                        HStack(spacing: Theme.Space.m) {
                            VStack(alignment: .leading, spacing: 1) {
                                Text(card.name).font(.callout.weight(.medium))
                                Text(schedule(of: card)).font(.footnote).foregroundStyle(.secondary)
                            }
                            Spacer(minLength: 0)
                            Text(Money.format(card.price, code: card.currencyCode))
                                .font(.callout.weight(.medium))
                                .layoutPriority(1)
                        }
                        .lineLimit(1)
                        .monospacedDigit()
                        .frame(minHeight: 58)
                        .contentShape(Rectangle())
                    }
                    .buttonStyle(PressableStyle())
                    .contextMenu { menu(card) }
                }
            }
        }
    }

    // MARK: - Rows

    private func row(_ subscription: Subscription) -> some View {
        let source = "all-\(subscription.id)"
        return NavigationLink(value: Route.detail(subscription, source: source)) {
            HStack(spacing: 14) {
                IconTile(icon: subscription.icon, colorHex: subscription.colorHex, size: 44)
                    .saturation(subscription.isPaused ? 0 : 1)
                    .zoomSource(id: source, in: namespace)
                VStack(alignment: .leading, spacing: 1) {
                    Text(subscription.name)
                        .font(.callout.weight(.medium))
                        .lineLimit(1)
                    Text(schedule(of: subscription))
                        .font(.footnote)
                        .monospacedDigit()
                        .foregroundStyle(subscription.isTrialActive() ? AnyShapeStyle(Tone.soon) : AnyShapeStyle(.secondary))
                        .lineLimit(1)
                }
                Spacer(minLength: 0)
                Text(Money.format(subscription.price, code: subscription.currencyCode))
                    .font(.callout.weight(.medium))
                    .monospacedDigit()
                    .layoutPriority(1)
            }
            .foregroundStyle(subscription.isPaused ? .secondary : .primary)
            .frame(minHeight: 64)
            .contentShape(Rectangle())
            .accessibilityElement(children: .combine)
        }
        .buttonStyle(PressableStyle())
        .contextMenu { menu(subscription) }
    }

    @ViewBuilder
    private func menu(_ subscription: Subscription) -> some View {
        Button {
            onTogglePause(subscription)
        } label: {
            Label(
                subscription.isPaused ? L10n.t("恢复", "Resume") : L10n.t("暂停", "Pause"),
                systemImage: subscription.isPaused ? "play" : "pause"
            )
        }
        Button(role: .destructive) {
            onDelete(subscription)
        } label: {
            Label(L10n.t("删除", "Delete"), systemImage: "trash")
        }
    }

    private func schedule(of subscription: Subscription) -> String {
        guard let next = subscription.nextPaymentDate() else { return subscription.cycle.title }
        if subscription.isTrialActive() { return L10n.t("试用到 \(DateText.monthDay(next))", "Trial until \(DateText.monthDay(next))") }
        return L10n.t("\(subscription.cycle.title)，\(DateText.monthDay(next))", "\(subscription.cycle.title), \(DateText.monthDay(next))")
    }
}

/// A card in the wallet. All share one size, so an upright design fills the width and shows its top.
private struct WalletFace: View {
    let icon: String
    let width: CGFloat
    let height: CGFloat

    var body: some View {
        if let image = BrandLogo.cardImage(for: icon) {
            let shape = RoundedRectangle(cornerRadius: width * 0.045, style: .continuous)
            Image(uiImage: image)
                .resizable()
                .interpolation(.high)
                .scaledToFill()
                .frame(width: width, height: height, alignment: .top)
                .clipShape(shape)
                .overlay { shape.strokeBorder(.white.opacity(0.25), lineWidth: 0.7) }
                .shadow(color: .black.opacity(0.22), radius: 9, y: -1)
                .contentShape(shape)
        }
    }
}
