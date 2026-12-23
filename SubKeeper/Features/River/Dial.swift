import SwiftUI

/// The watch face both time pages share. Only what is printed on it changes.
struct DialFace<Content: View>: View {
    let diameter: CGFloat
    @ViewBuilder var content: Content

    var body: some View {
        ZStack { content }
            .frame(width: diameter, height: diameter)
            .background {
                Circle()
                    .fill(RadialGradient(
                        colors: [Theme.dialLight, Theme.dialShade],
                        center: UnitPoint(x: 0.35, y: 0.22), startRadius: 0, endRadius: diameter * 0.9
                    ))
                    .overlay { Circle().strokeBorder(Theme.dialRim, lineWidth: 1) }
                    .shadow(color: .black.opacity(0.06), radius: 3, y: 2)
                    .shadow(color: Theme.dialShadow, radius: diameter * 0.075, y: diameter * 0.07)
            }
    }
}

/// Evenly spaced marks around a dial, clockwise from the top.
struct DialMarks: Shape {
    let count: Int
    /// Which marks belong to this shape: all from `range`, revealed up to `progress`.
    let range: Range<Int>
    /// Distance from the rim and length, for ordinary and for longer marks.
    let inset: CGFloat
    let length: CGFloat
    let longLength: CGFloat
    var isLong: @Sendable (Int) -> Bool = { _ in false }
    var progress: Double = 1

    var animatableData: Double {
        get { progress }
        set { progress = newValue }
    }

    func path(in rect: CGRect) -> Path {
        var path = Path()
        let radius = min(rect.width, rect.height) / 2
        let visible = Int((Double(range.count) * progress).rounded())
        for index in range.prefix(max(visible, 0)) {
            let angle = Dial.angle(index, of: count)
            let end = radius - inset - (isLong(index) ? longLength : length)
            path.move(to: Dial.point(in: rect, radius: radius - inset, angle: angle))
            path.addLine(to: Dial.point(in: rect, radius: end, angle: angle))
        }
        return path
    }
}

enum Dial {
    static func angle(_ index: Int, of count: Int) -> Angle {
        .degrees(Double(index) / Double(max(count, 1)) * 360)
    }

    /// A point at `angle` clockwise from twelve o'clock.
    static func point(in rect: CGRect, radius: CGFloat, angle: Angle) -> CGPoint {
        CGPoint(
            x: rect.midX + radius * CGFloat(sin(angle.radians)),
            y: rect.midY - radius * CGFloat(cos(angle.radians))
        )
    }

    /// The offset from the center of a view, for placing small things around the dial.
    static func offset(radius: CGFloat, angle: Angle) -> CGSize {
        CGSize(width: radius * CGFloat(sin(angle.radians)), height: -radius * CGFloat(cos(angle.radians)))
    }

    /// Which twelfth of the dial was touched.
    static func month(at location: CGPoint, diameter: CGFloat) -> Int {
        let dx = Double(location.x - diameter / 2), dy = Double(location.y - diameter / 2)
        let degrees = atan2(dx, -dy) * 180 / .pi
        return Int(((degrees + 360).truncatingRemainder(dividingBy: 360)) / 30) % 12
    }
}

// MARK: - Month

/// This month as one turn of the hand: what is behind it is paid, what is ahead still has to be.
struct MonthDial: View {
    let charges: [Charge]
    let currency: String
    let diameter: CGFloat
    let progress: Double

    private var radius: CGFloat { diameter / 2 }

    var body: some View {
        let calendar = Calendar.current
        let days = calendar.range(of: .day, in: .month, for: .now)?.count ?? 30
        let today = calendar.component(.day, from: .now)
        let start = calendar.startOfDay(for: .now)
        let ahead = charges.filter { $0.date >= start }
        let paid = Charges.total(charges.filter { $0.date < start }, in: currency)
        let left = Charges.total(ahead, in: currency)
        let isLong: @Sendable (Int) -> Bool = { ($0 + 1) % 5 == 0 }

        ZStack {
            DialMarks(count: days, range: today..<days, inset: 11, length: 8, longLength: 14, isLong: isLong)
                .stroke(Color.primary.opacity(0.26), style: StrokeStyle(lineWidth: 1.8, lineCap: .round))
            DialMarks(count: days, range: 0..<today, inset: 11, length: 8, longLength: 14, isLong: isLong, progress: progress)
                .stroke(Theme.accent, style: StrokeStyle(lineWidth: 2, lineCap: .round))

            Hand()
                .fill(Theme.accent)
                .frame(width: 13, height: 19)
                .offset(y: -radius + 8)
                .rotationEffect(.degrees(Dial.angle(today - 1, of: days).degrees * progress))

            let occupied = Set(ahead.map { calendar.component(.day, from: $0.date) })
            ForEach([5, 10, 15, 20, 25, 30].filter { $0 <= days && !occupied.contains($0) }, id: \.self) { day in
                Text("\(day)")
                    .font(.system(size: 12))
                    .foregroundStyle(.secondary)
                    .offset(Dial.offset(radius: radius - 38, angle: Dial.angle(day - 1, of: days)))
            }

            ForEach(marks(ahead)) { mark in
                IconGlyphBadge(subscription: mark.charge.subscription, size: 22)
                    .offset(Dial.offset(radius: radius - 39 - CGFloat(mark.depth) * 11, angle: Dial.angle(mark.day - 1, of: days)))
                    .zIndex(-Double(mark.depth))
                    .opacity(progress)
            }

            VStack(spacing: 1) {
                Text(left > 0 ? L10n.t("还要付", "Still to pay") : L10n.t("本月付清了", "All paid"))
                    .foregroundStyle(.secondary)
                AmountText(amount: left > 0 ? left : paid, code: currency, size: 36)
                if left > 0, paid > 0 {
                    Text(L10n.t("已付 \(Money.format(paid, code: currency))", "\(Money.format(paid, code: currency)) paid"))
                        .foregroundStyle(.secondary)
                }
            }
            .font(.footnote)
            .lineLimit(1)
            .minimumScaleFactor(0.7)
            .frame(width: diameter * 0.52)
        }
        .frame(width: diameter, height: diameter)
        .accessibilityElement(children: .ignore)
        .accessibilityLabel(L10n.t(
            "本月还要付 \(Money.format(left, code: currency))，已付 \(Money.format(paid, code: currency))",
            "\(Money.format(left, code: currency)) still to pay this month, \(Money.format(paid, code: currency)) paid"
        ))
    }

    private struct Mark: Identifiable {
        let charge: Charge
        let day: Int
        let depth: Int
        var id: String { charge.id }
    }

    /// Two payments on one day overlap a little towards the center; more than that is left to the river below.
    private func marks(_ charges: [Charge]) -> [Mark] {
        var seen: [Int: Int] = [:]
        return charges.compactMap { charge in
            let day = Calendar.current.component(.day, from: charge.date)
            let depth = seen[day, default: 0]
            seen[day] = depth + 1
            return depth < 2 ? Mark(charge: charge, day: day, depth: depth) : nil
        }
    }

    private struct Hand: Shape {
        func path(in rect: CGRect) -> Path {
            Path { path in
                path.move(to: CGPoint(x: rect.minX, y: rect.minY))
                path.addLine(to: CGPoint(x: rect.maxX, y: rect.minY))
                path.addLine(to: CGPoint(x: rect.midX, y: rect.maxY))
                path.closeSubpath()
            }
        }
    }
}

/// A round icon small enough for the dial. Real cards show a tiny version of their face.
private struct IconGlyphBadge: View {
    let subscription: Subscription
    let size: CGFloat

    var body: some View {
        if let card = BrandLogo.cardImage(for: subscription.icon) {
            Image(uiImage: card)
                .resizable()
                .scaledToFit()
                .frame(width: size * 1.3, height: size)
                .shadow(color: .black.opacity(0.25), radius: 1.5, y: 1)
        } else {
            IconGlyph(icon: subscription.icon, size: size)
                .frame(width: size, height: size)
                .background(subscription.color)
                .clipShape(Circle())
                .shadow(color: .black.opacity(0.22), radius: 1.5, y: 1)
        }
    }
}

// MARK: - Year

/// Twelve months that start with this one. A dial has no beginning, so December and January simply sit side by side.
struct YearPlan {
    struct Month: Identifiable {
        let date: Date
        let charges: [Charge]
        let total: Double
        var id: Date { date }
        /// 0 for January: its place on the dial.
        var position: Int { Calendar.current.component(.month, from: date) - 1 }
    }

    let months: [Month]
    var total: Double { months.reduce(0) { $0 + $1.total } }

    /// `page` 0 is the twelve months from this one on, -1 the twelve before it.
    init(subscriptions: [Subscription], page: Int, currency: String) {
        let calendar = Calendar.current
        let current = calendar.startOfMonth(for: .now)
        months = (0..<12).compactMap { index in
            guard let date = calendar.date(byAdding: .month, value: page * 12 + index, to: current) else { return nil }
            let charges = Charges.charges(subscriptions, in: calendar.monthInterval(containing: date))
            return Month(date: date, charges: charges, total: Charges.total(charges, in: currency))
        }
    }

    func month(at position: Int) -> Month? { months.first { $0.position == position } }
}

struct YearDial: View {
    let plan: YearPlan
    /// Position on the dial, 0 for January.
    @Binding var selection: Int
    let currency: String
    let diameter: CGFloat

    private var radius: CGFloat { diameter / 2 }

    var body: some View {
        let widest = max(plan.months.map(\.total).max() ?? 0, 1)
        ZStack {
            DialMarks(count: 12, range: 0..<12, inset: 10, length: 11, longLength: 11)
                .stroke(Color.primary.opacity(0.18), style: StrokeStyle(lineWidth: 1.6, lineCap: .round))

            ForEach(plan.months) { month in
                let isSelected = month.position == selection
                let angle = Angle.degrees(Double(month.position) * 30 + 15)
                // Same square root as the river, so a phone plan stays visible next to an annual fee.
                let length = 9 + (radius * 0.33) * CGFloat(sqrt(month.total / widest))
                Capsule()
                    .fill(isSelected ? Theme.accent : Color.primary.opacity(month.total > 0 ? 0.88 : 0.15))
                    .frame(width: isSelected ? 13 : 9, height: length)
                    .offset(y: -(radius * 0.41 + length / 2))
                    .rotationEffect(angle)
                Text("\(month.position + 1)")
                    .font(.system(size: 13, weight: isSelected ? .semibold : .regular))
                    .foregroundStyle(isSelected ? AnyShapeStyle(Theme.accent) : AnyShapeStyle(.secondary))
                    .offset(Dial.offset(radius: radius - 17, angle: angle))
            }

            VStack(spacing: 0) {
                Text(L10n.t("合计", "Total"))
                    .font(.caption)
                    .foregroundStyle(.secondary)
                Text(Money.whole(plan.total, code: currency))
                    .font(.system(size: 23, weight: .semibold))
                    .tracking(-0.7)
                    .monospacedDigit()
                    .contentTransition(.numericText(value: plan.total))
                    .lineLimit(1)
                    .minimumScaleFactor(0.5)
            }
            .frame(width: radius * 0.72)
        }
        .frame(width: diameter, height: diameter)
        .contentShape(Circle())
        .onTapGesture { location in select(Dial.month(at: location, diameter: diameter)) }
        .accessibilityElement(children: .ignore)
        .accessibilityLabel(L10n.t("12 个月合计 \(Money.whole(plan.total, code: currency))", "\(Money.whole(plan.total, code: currency)) in 12 months"))
        .accessibilityValue(plan.month(at: selection).map { "\(DateText.monthTitle($0.date)), \(Money.format($0.total, code: currency))" } ?? "")
        .accessibilityAdjustableAction { direction in
            switch direction {
            case .increment: select((selection + 1) % 12)
            case .decrement: select((selection + 11) % 12)
            @unknown default: break
            }
        }
    }

    private func select(_ position: Int) {
        withAnimation(Theme.Motion.calm) { selection = position }
    }
}
