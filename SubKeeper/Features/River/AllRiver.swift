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

/// Every subscription is a stream running into one river along the left edge. The river widens by what each one costs.
struct AllLayout {
    struct Row: Identifiable {
        enum Kind {
            case header(title: String, detail: String, amount: Double?)
            case item(Subscription)
        }

        let id: String
        let kind: Kind
        let y: CGFloat
        let height: CGFloat
        /// River width before this stream joins, and the stream's own width.
        let river: CGFloat
        let stream: CGFloat
    }

    static let riverWidth: CGFloat = 58
    static let iconX: CGFloat = 104
    static let textX: CGFloat = 138
    static let joinDrop: CGFloat = 30

    let rows: [Row]
    let height: CGFloat
    let stops: [RiverStop]
    let isEmpty: Bool

    private struct Group {
        var title = ""
        var detail = ""
        var amount: Double?
        var items: [Subscription]
    }

    init(subscriptions: [Subscription], sort: AllSort, search: String, currency: String, scale: CGFloat = 1) {
        let active = subscriptions.filter { !$0.isPaused }
        let overall = max(active.reduce(0) { $0 + $1.monthlyCost(in: currency) }, 0.01)
        let matches = subscriptions.filter {
            search.isEmpty || $0.name.localizedCaseInsensitiveContains(search) || $0.notes.localizedCaseInsensitiveContains(search)
                || $0.category.title.localizedCaseInsensitiveContains(search)
        }

        var groups: [Group] = []
        let flowing = matches.filter { !$0.isPaused }
        if sort == .category {
            groups = Dictionary(grouping: flowing, by: \.category)
                .map { (category: SubscriptionCategory, items: [Subscription]) -> Group in
                    let amount = items.reduce(0.0) { $0 + $1.monthlyCost(in: currency) }
                    let share = (amount / overall).formatted(.percent.precision(.fractionLength(0)))
                    return Group(title: category.title, detail: share, amount: amount, items: items.sorted { $0.monthlyCost(in: currency) > $1.monthlyCost(in: currency) })
                }
                .sorted { ($0.amount ?? 0, $1.title) > ($1.amount ?? 0, $0.title) }
        } else if !flowing.isEmpty {
            groups = [Group(items: flowing.sorted { Self.isBefore($0, $1, sort: sort, currency: currency) })]
        }
        let paused = matches.filter(\.isPaused).sorted { $0.name.localizedStandardCompare($1.name) == .orderedAscending }
        if !paused.isEmpty { groups.append(Group(title: L10n.t("已暂停", "Paused"), detail: "\(paused.count)", items: paused)) }

        var rows: [Row] = []
        var cursor: CGFloat = 0
        var river: CGFloat = 5
        var stops = [RiverStop(y: 0, half: river / 2, center: river / 2)]
        for group in groups {
            if !group.title.isEmpty {
                let height = (rows.isEmpty ? 44 : 60) * scale
                rows.append(Row(id: "h-" + group.title, kind: .header(title: group.title, detail: group.detail, amount: group.amount), y: cursor, height: height, river: river, stream: 0))
                cursor += height
            }
            for item in group.items {
                let height = 68 * scale
                let stream = item.isPaused ? 0 : max(CGFloat(item.monthlyCost(in: currency) / overall) * Self.riverWidth, 2.5)
                rows.append(Row(id: item.id.uuidString, kind: .item(item), y: cursor, height: height, river: river, stream: stream))
                if stream > 0 {
                    let middle = cursor + height / 2
                    stops.append(RiverStop(y: middle, half: river / 2, center: river / 2))
                    river += stream
                    stops.append(RiverStop(y: middle + Self.joinDrop, half: river / 2, center: river / 2))
                }
                cursor += height
            }
        }
        stops.append(RiverStop(y: cursor + 60, half: river / 2, center: river / 2))
        self.rows = rows
        self.height = cursor + 24
        self.stops = stops
        self.isEmpty = matches.isEmpty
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

/// The curve from an icon down into the river.
private struct StreamShape: Shape {
    /// Middle of the row the stream starts in.
    let middle: CGFloat
    let river: CGFloat
    let stream: CGFloat

    func path(in rect: CGRect) -> Path {
        let y = rect.minY + middle
        let x = river + stream / 2 - 1
        var path = Path()
        path.move(to: CGPoint(x: AllLayout.iconX, y: y))
        path.addCurve(
            to: CGPoint(x: x, y: y + AllLayout.joinDrop),
            control1: CGPoint(x: x + (AllLayout.iconX - x) * 0.42, y: y),
            control2: CGPoint(x: x, y: y + 2)
        )
        return path.strokedPath(StrokeStyle(lineWidth: stream, lineCap: .butt))
    }
}

/// Streams share the river's gradient, so where they meet there is no seam.
struct AllStreams: View {
    let layout: AllLayout
    let height: CGFloat

    var body: some View {
        ZStack {
            ForEach(layout.rows.filter { $0.stream > 0 }) { row in
                StreamShape(middle: row.y + row.height / 2, river: row.river, stream: row.stream)
                    .fill(LinearGradient(colors: Theme.water, startPoint: .top, endPoint: .bottom))
            }
        }
        .frame(height: height)
        .allowsHitTesting(false)
        .accessibilityHidden(true)
    }
}

struct AllRows: View {
    let layout: AllLayout
    let currency: String
    let width: CGFloat
    let namespace: Namespace.ID
    let onTogglePause: (Subscription) -> Void
    let onDelete: (Subscription) -> Void

    var body: some View {
        VStack(spacing: 0) {
            ForEach(layout.rows) { row in
                switch row.kind {
                case let .header(title, detail, amount):
                    HStack(alignment: .firstTextBaseline, spacing: Theme.Space.s) {
                        Text(title).font(.headline)
                        Text(detail).font(.subheadline).foregroundStyle(.secondary)
                        Spacer(minLength: Theme.Space.s)
                        if let amount {
                            Text(Money.format(amount, code: currency))
                                .font(.headline)
                                .monospacedDigit()
                        }
                    }
                    .lineLimit(1)
                    .padding(.leading, AllLayout.iconX - 20)
                    .padding(.trailing, 24)
                    .padding(.bottom, 4)
                    .frame(width: width, height: row.height, alignment: .bottom)
                    .accessibilityElement(children: .combine)
                    .accessibilityAddTraits(.isHeader)
                case let .item(subscription):
                    let source = "all-" + row.id
                    NavigationLink(value: Route.detail(subscription, source: source)) {
                        AllRow(subscription: subscription, currency: currency, width: width, height: row.height, source: source, namespace: namespace)
                    }
                    .buttonStyle(PressableStyle())
                    .contextMenu {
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
                }
            }
        }
        .frame(height: layout.height, alignment: .top)
    }
}

private struct AllRow: View {
    let subscription: Subscription
    let currency: String
    let width: CGFloat
    let height: CGFloat
    let source: String
    let namespace: Namespace.ID

    var body: some View {
        ZStack(alignment: .leading) {
            Group {
                if BrandLogo.cardImage(for: subscription.icon) != nil {
                    CardFace(icon: subscription.icon, width: 58)
                } else {
                    RiverBadge(icon: subscription.icon, colorHex: subscription.colorHex, size: 40)
                }
            }
            .saturation(subscription.isPaused ? 0 : 1)
            .zoomSource(id: source, in: namespace)
            .frame(width: 60)
            .offset(x: AllLayout.iconX - 30)

            HStack(spacing: Theme.Space.s) {
                VStack(alignment: .leading, spacing: 1) {
                    Text(subscription.name)
                        .font(.callout.weight(.medium))
                        .lineLimit(1)
                    Text(schedule)
                        .font(.footnote)
                        .monospacedDigit()
                        .foregroundStyle(.secondary)
                        .lineLimit(1)
                }
                Spacer(minLength: 0)
                Text(Money.format(subscription.price, code: subscription.currencyCode))
                    .font(.callout)
                    .monospacedDigit()
                    .layoutPriority(1)
            }
            .foregroundStyle(subscription.isPaused ? .secondary : .primary)
            .padding(.leading, AllLayout.textX)
            .padding(.trailing, 24)
        }
        .frame(width: width, height: height, alignment: .leading)
        .contentShape(Rectangle())
        .accessibilityElement(children: .combine)
    }

    private var schedule: String {
        guard let next = subscription.nextPaymentDate() else { return subscription.cycle.title }
        if subscription.isTrialActive() { return L10n.t("试用到 \(DateText.monthDay(next))", "Trial until \(DateText.monthDay(next))") }
        return L10n.t("\(subscription.cycle.title)，\(DateText.monthDay(next))", "\(subscription.cycle.title), \(DateText.monthDay(next))")
    }
}
