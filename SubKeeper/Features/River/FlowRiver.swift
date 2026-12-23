import SwiftUI

/// Places payments along the river: more days between two payments means more water between them.
struct FlowLayout {
    struct Row: Identifiable {
        let charge: Charge
        let gap: CGFloat
        let height: CGFloat
        let center: CGFloat
        let half: CGFloat
        let showsDate: Bool
        let startsLater: Bool
        let isCard: Bool

        var id: String { charge.id }
        func textX(in width: CGFloat) -> CGFloat { max(width * 0.585, center + half + 14) }
    }

    let rows: [Row]
    let height: CGFloat
    let stops: [RiverStop]

    /// Water already hidden under the dial before the first payment comes into view.
    static let underDial: CGFloat = 40

    /// `lead` is the room between the dial and the first payment.
    init(near: [Charge], later: [Charge] = [], width: CGFloat, lead: CGFloat = 26, scale: CGFloat = 1) {
        let calendar = Calendar.current
        var rows: [Row] = []
        var stops: [RiverStop] = []
        var cursor: CGFloat = Self.underDial + lead
        var previous: Date?

        for (index, charge) in (near + later).enumerated() {
            let startsLater = index == near.count && !near.isEmpty
            let isCard = BrandLogo.cardImage(for: charge.subscription.icon) != nil
            let days = previous.map { calendar.daysBetween($0, charge.date) } ?? 0
            let gap: CGFloat = startsLater ? 64 * scale : min(CGFloat(days) * 4, 36)
            let height: CGFloat = (isCard ? 124 : 70) * scale
            let center = width * 0.42 + CGFloat(sin(Double(index) * 1.1)) * width * 0.028
            let half = RiverScale.half(charge.subscription)
            rows.append(Row(
                charge: charge, gap: gap + (index == 0 ? cursor : 0), height: height, center: center, half: half,
                showsDate: previous.map { !calendar.isDate($0, inSameDayAs: charge.date) } ?? true,
                startsLater: startsLater, isCard: isCard
            ))
            cursor += gap
            stops.append(RiverStop(y: cursor + height / 2, half: half, center: center))
            cursor += height
            previous = charge.date
        }

        let start = [
            RiverStop(y: 0, half: 17, center: width / 2),
            RiverStop(y: Self.underDial + 8, half: 16, center: width / 2),
        ]
        let end = stops.last ?? start[1]
        self.rows = rows
        self.height = cursor + 40
        self.stops = start + stops + [RiverStop(y: cursor + 80, half: max(end.half * 0.55, 12), center: width * 0.42)]
    }
}

struct FlowRows: View {
    enum DateStyle { case fromToday, inMonth }

    let layout: FlowLayout
    let width: CGFloat
    var dateStyle: DateStyle = .fromToday
    let namespace: Namespace.ID
    let sourcePrefix: String

    var body: some View {
        VStack(spacing: 0) {
            ForEach(layout.rows) { row in
                let source = sourcePrefix + row.id
                NavigationLink(value: Route.detail(row.charge.subscription, source: source)) {
                    FlowRow(row: row, width: width, dateStyle: dateStyle, source: source, namespace: namespace)
                }
                .buttonStyle(PressableStyle())
                .padding(.top, row.gap)
                .overlay(alignment: .topLeading) {
                    if row.startsLater {
                        Text(L10n.t("\(Charges.nearDays) 天以后", "After \(Charges.nearDays) days"))
                            .font(.subheadline)
                            .foregroundStyle(.secondary)
                            .padding(.leading, width * 0.585)
                            .padding(.top, row.gap * 0.42)
                            .accessibilityAddTraits(.isHeader)
                    }
                }
            }
        }
        .frame(height: layout.height, alignment: .top)
    }
}

private struct FlowRow: View {
    let row: FlowLayout.Row
    let width: CGFloat
    let dateStyle: FlowRows.DateStyle
    let source: String
    let namespace: Namespace.ID

    private var subscription: Subscription { row.charge.subscription }
    private var days: Int { Calendar.current.daysBetween(.now, row.charge.date) }
    private var isPaid: Bool { days < 0 }

    var body: some View {
        ZStack(alignment: .leading) {
            if row.showsDate {
                VStack(alignment: .leading, spacing: 1) {
                    Text(dateTitle)
                        .font(.callout.weight(.medium))
                    Text(dateDetail)
                        .font(.footnote)
                        .foregroundStyle(.secondary)
                }
                .lineLimit(1)
                .minimumScaleFactor(0.7)
                .frame(width: max(row.center - row.half - 28, 44), alignment: .leading)
                .padding(.leading, 24)
            }

            floating
                .zoomSource(id: source, in: namespace)
                .opacity(isPaid ? 0.55 : 1)
                .frame(width: row.half * 2)
                .offset(x: row.center - row.half)

            VStack(alignment: .leading, spacing: 1) {
                Text(subscription.name)
                    .font(.callout.weight(.medium))
                    .lineLimit(2)
                Text(detail)
                    .font(.footnote)
                    .monospacedDigit()
                    .foregroundStyle(row.charge.endsTrial ? AnyShapeStyle(Tone.soon) : AnyShapeStyle(.secondary))
                    .lineLimit(1)
                    .minimumScaleFactor(0.8)
            }
            .multilineTextAlignment(.leading)
            .padding(.leading, row.textX(in: width))
            .padding(.trailing, 20)
        }
        .frame(width: width, height: row.height, alignment: .leading)
        .contentShape(Rectangle())
        .accessibilityElement(children: .ignore)
        .accessibilityLabel("\(subscription.name), \(detail), \(DateText.full(row.charge.date))")
    }

    @ViewBuilder
    private var floating: some View {
        if row.isCard {
            CardFace(icon: subscription.icon, width: row.half * 1.64)
        } else {
            RiverBadge(icon: subscription.icon, colorHex: subscription.colorHex, size: min(max(row.half * 1.25, 32), 46))
        }
    }

    private var detail: String {
        let price = Money.format(subscription.price, code: subscription.currencyCode)
        if row.charge.endsTrial { return L10n.t("\(price)，试用到期", "\(price), trial ends") }
        if isPaid { return L10n.t("\(price)，已付", "\(price), paid") }
        return price
    }

    /// Close days are named, further ones are dated: whichever is quicker to grasp comes first.
    private var dateTitle: String {
        let date = row.charge.date
        guard dateStyle == .fromToday else { return DateText.monthDay(date) }
        switch days {
        case 0, 1: return DateText.relative(date)
        case 2 where !L10n.isEnglish: return DateText.relative(date)
        case 2...6: return DateText.weekday(date)
        default: return DateText.monthDay(date)
        }
    }

    private var dateDetail: String {
        let date = row.charge.date
        guard dateStyle == .fromToday else { return DateText.weekday(date) }
        if days <= 6 { return DateText.monthDay(date) }
        if days < Charges.nearDays { return DateText.weekday(date) }
        return L10n.t("\(days) 天后", "\(days) days")
    }
}
