import SwiftUI

/// Twelve months of the same river seen from further away: wide where a lot is due.
struct YearLayout {
    struct Row: Identifiable {
        let month: Date
        let total: Double
        let cards: [Subscription]
        let height: CGFloat
        let center: CGFloat
        let half: CGFloat
        let isCurrent: Bool

        var id: Date { month }
    }

    let rows: [Row]
    let height: CGFloat
    let stops: [RiverStop]

    var total: Double { rows.reduce(0) { $0 + $1.total } }

    /// `page` 0 is the twelve months from this one on, -1 the twelve before it.
    init(subscriptions: [Subscription], page: Int, currency: String, width: CGFloat, scale: CGFloat = 1) {
        let calendar = Calendar.current
        let current = calendar.startOfMonth(for: .now)
        let months = (0..<12).compactMap { calendar.date(byAdding: .month, value: page * 12 + $0, to: current) }
        let data = months.map { month -> (month: Date, total: Double, cards: [Subscription]) in
            let charges = Charges.charges(subscriptions, in: calendar.monthInterval(containing: month))
            var seen = Set<UUID>()
            let cards = charges.map(\.subscription)
                .filter { BrandLogo.cardImage(for: $0.icon) != nil && seen.insert($0.id).inserted }
                .sorted { $0.convertedPrice(in: currency) > $1.convertedPrice(in: currency) }
            return (month, Charges.total(charges, in: currency), cards)
        }

        // Measured against the widest month, but a year where every month is alike stays a calm, medium-width river.
        let totals = data.map(\.total).sorted()
        let reference = max(totals.last ?? 0, (totals.isEmpty ? 0 : totals[totals.count / 2]) * 2.5, 1)

        var rows: [Row] = []
        var stops: [RiverStop] = []
        var cursor: CGFloat = 14
        for (index, item) in data.enumerated() {
            let half = item.total > 0 ? 14 + 74 * CGFloat(sqrt(item.total / reference)) : 6
            let height: CGFloat = (item.cards.isEmpty ? 46 : 116) * scale
            let center = width * 0.42 + CGFloat(sin(Double(index) * 0.9)) * width * 0.016
            rows.append(Row(
                month: item.month, total: item.total, cards: item.cards, height: height,
                center: center, half: half, isCurrent: item.month == current
            ))
            stops.append(RiverStop(y: cursor + height / 2, half: half, center: center))
            cursor += height
        }
        let end = stops.last ?? RiverStop(y: 0, half: 6, center: width * 0.42)
        self.rows = rows
        self.height = cursor + 40
        self.stops = [RiverStop(y: 0, half: max((stops.first?.half ?? 6) * 0.8, 5), center: width * 0.42)] + stops
            + [RiverStop(y: cursor + 70, half: end.half * 0.9, center: width * 0.41)]
    }
}

struct YearRows: View {
    let layout: YearLayout
    let currency: String
    let width: CGFloat

    var body: some View {
        VStack(spacing: 0) {
            ForEach(layout.rows) { row in
                NavigationLink(value: Route.month(row.month)) {
                    YearRow(row: row, currency: currency, width: width)
                }
                .buttonStyle(PressableStyle())
                .disabled(row.total == 0)
            }
        }
        .padding(.top, 14)
        .frame(height: layout.height, alignment: .top)
    }
}

private struct YearRow: View {
    let row: YearLayout.Row
    let currency: String
    let width: CGFloat

    var body: some View {
        ZStack(alignment: .leading) {
            VStack(alignment: .leading, spacing: 1) {
                Text(row.isCurrent ? L10n.t("本月", "Now") : DateText.monthName(row.month))
                    .font(.callout.weight(row.isCurrent ? .medium : .regular))
                    .foregroundStyle(row.isCurrent ? .primary : .secondary)
                if Calendar.current.component(.month, from: row.month) == 1 {
                    Text(DateText.yearNumber(row.month))
                        .font(.caption)
                        .foregroundStyle(.secondary)
                }
            }
            .padding(.leading, 24)

            if !row.cards.isEmpty {
                let face = row.half * 1.6
                ZStack {
                    ForEach(Array(row.cards.prefix(3).enumerated().reversed()), id: \.element.id) { index, card in
                        CardFace(icon: card.icon, width: face * (1 - CGFloat(index) * 0.08))
                            .offset(y: -CGFloat(index) * 11)
                    }
                }
                .frame(width: row.half * 2)
                .offset(x: row.center - row.half)
            }

            VStack(alignment: .trailing, spacing: 1) {
                Text(row.total == 0 ? "—" : Money.whole(row.total, code: currency))
                    .font(.callout.weight(.medium))
                    .monospacedDigit()
                    .lineLimit(1)
                    .minimumScaleFactor(0.7)
                ForEach(row.cards.prefix(2)) { card in
                    Text(card.name)
                        .font(.caption)
                        .foregroundStyle(.secondary)
                        .lineLimit(row.cards.count > 1 ? 1 : 2)
                        .multilineTextAlignment(.trailing)
                }
            }
            .padding(.leading, row.center + row.half + 10)
            .padding(.trailing, 24)
            .frame(width: width, alignment: .trailing)
        }
        .frame(width: width, height: row.height, alignment: .leading)
        .contentShape(Rectangle())
        .accessibilityElement(children: .combine)
    }
}
