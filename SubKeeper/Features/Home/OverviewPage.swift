import SwiftUI

/// What is still due this month, what comes next, and how the year is spread out.
struct OverviewPage: View {
    let subscriptions: [Subscription]
    let width: CGFloat
    let openSettings: () -> Void
    let open: (Subscription, String) -> Void

    @Environment(Deck.self) private var deck
    @AppStorage(AppSettings.baseCurrencyKey) private var baseCurrency = AppSettings.defaultCurrency
    @State private var shownAmount: Double = 0
    @State private var yearPage = 0

    var body: some View {
        let month = Charges.charges(subscriptions, in: Calendar.current.monthInterval(containing: .now))
        let today = Calendar.current.startOfDay(for: .now)
        let ahead = month.filter { $0.date >= today }
        let paid = Charges.total(month.filter { $0.date < today }, in: baseCurrency)
        let left = Charges.total(ahead, in: baseCurrency)
        let isSettled = ahead.isEmpty

        PageScroll {
            VStack(alignment: .leading, spacing: 0) {
                HStack(spacing: 10) {
                    Text(DateText.today).pageCaption()
                    Spacer(minLength: 0)
                    currencyMenu
                    CircleButton(symbol: "gearshape", label: L10n.t("设置", "Settings"), action: openSettings)
                }
                .entrance(0)

                VStack(alignment: .leading, spacing: 0) {
                    Text(isSettled ? L10n.t("本月付清了", "All paid this month") : L10n.t("本月还要付", "Still to pay this month"))
                        .font(.title.weight(.semibold))
                    AmountDisplay(amount: shownAmount, code: baseCurrency, size: 70)
                }
                .padding(.top, Theme.Space.l)
                .accessibilityElement(children: .combine)
                .accessibilityAddTraits(.isHeader)
                .entrance(1)

                summary(ahead: ahead).padding(.top, 2).entrance(2)
            }
            .padding(.horizontal, 20)

            UpcomingShelf(charges: shelf, width: width, open: open).padding(.top, 14).entrance(3)

            yearTile.padding(.horizontal, 20).entrance(4)
        }
        .onChange(of: deck.isRevealed, initial: true) { _, isRevealed in
            guard isRevealed else { return }
            let amount = isSettled ? paid : left
            if deck.lastAmount == nil {
                withAnimation(Theme.Motion.count.delay(0.1)) { shownAmount = amount }
            } else {
                // The page arrives with an animation of its own, which must not reach the figures.
                var still = Transaction()
                still.disablesAnimations = true
                withTransaction(still) { shownAmount = amount }
            }
            deck.lastAmount = amount
        }
        .onChange(of: isSettled ? paid : left) { _, amount in
            guard deck.isRevealed else { return }
            // Right after adding, the number waits until the sheet is out of the way.
            withAnimation(Theme.Motion.count.delay(deck.justAdded == nil ? 0 : 0.5)) { shownAmount = amount }
            deck.lastAmount = amount
        }
    }

    // MARK: - Next payments

    /// Everything in the next 30 days. If nothing is, the payments after that.
    private var shelf: [Charge] {
        let near = Charges.near(subscriptions)
        return Array((near.isEmpty ? Charges.later(subscriptions) : near).prefix(20))
    }

    private func summary(ahead: [Charge]) -> some View {
        let (lead, rest) = Self.sentence(ahead: ahead, next: shelf.first)
        return Text("\(Text(lead).foregroundStyle(.primary))\(Text(rest).foregroundStyle(Theme.secondary))")
            .pageLead()
    }

    /// Black for the fact, gray for what follows from it.
    static func sentence(ahead: [Charge], next: Charge?) -> (lead: String, rest: String) {
        guard let first = ahead.first ?? next else { return (L10n.t("没有要扣的费用。", "Nothing coming up."), "") }
        let when = DateText.relative(first.date)
        guard !ahead.isEmpty else {
            return (L10n.t("下一笔是 \(first.subscription.name)。", "Next is \(first.subscription.name)."),
                    L10n.t("\(DateText.monthDay(first.date))，\(when)。", " \(DateText.monthDay(first.date)), \(when.lowercased())."))
        }
        var names: [String] = []
        for charge in ahead.dropFirst() where charge.subscription.id != first.subscription.id && !names.contains(charge.subscription.name) {
            names.append(charge.subscription.name)
        }
        let lead = L10n.t("接下来 \(ahead.count) 笔。", ahead.count == 1 ? "One payment to go." : "\(ahead.count) payments to go.")
        let opening = L10n.t("\(when)是 \(first.subscription.name)", " \(first.subscription.name) \(when.lowercased())")
        guard !names.isEmpty else { return (lead, opening + L10n.t("。", ".")) }
        let listed = names.prefix(3).joined(separator: L10n.t("、", ", "))
        let more = names.count > 3 ? L10n.t("等", " and more") : ""
        return (lead, opening + L10n.t("，\n月底前还有 \(listed)\(more)。", ", then \(listed)\(more)."))
    }

    // MARK: - Year

    private var yearTile: some View {
        let plan = YearPlan(subscriptions: subscriptions, page: yearPage, currency: baseCurrency)
        return VStack(alignment: .leading, spacing: 0) {
            YearBars(plan: plan, currency: baseCurrency).id(yearPage)
            Menu {
                Picker("", selection: $yearPage.animation(Theme.Motion.calm)) {
                    Text(L10n.t("未来 12 个月", "Next 12 months")).tag(0)
                    Text(L10n.t("过去 12 个月", "Past 12 months")).tag(-1)
                }
            } label: {
                HStack(spacing: 5) {
                    Text(yearPage == 0 ? L10n.t("未来 12 个月", "Next 12 months") : L10n.t("过去 12 个月", "Past 12 months"))
                    Image(systemName: "chevron.up.chevron.down").font(.caption2.weight(.semibold))
                    Spacer(minLength: Theme.Space.s)
                    Text(Money.whole(plan.total, code: baseCurrency)).monospacedDigit()
                }
                .font(.subheadline)
                .foregroundStyle(Theme.secondary)
                .frame(height: 44)
                .contentShape(Rectangle())
            }
            .padding(.top, Theme.Space.xs)
        }
        .padding(.horizontal, 18)
        .padding(.top, 18)
        .tile()
    }

    private var currencyMenu: some View {
        Menu {
            Picker(L10n.t("统计币种", "Display currency"), selection: $baseCurrency) {
                ForEach(CurrencyCatalog.currencies) { currency in
                    Text("\(currency.code)  \(currency.name)").tag(currency.code)
                }
            }
        } label: {
            Text(baseCurrency)
                .font(.callout.weight(.medium))
                .foregroundStyle(Color.primary)
                .padding(.horizontal, Theme.Space.l)
                .frame(height: 44)
                .contentShape(Capsule())
                .floatingGlass(in: Capsule())
        }
        .accessibilityLabel(L10n.t("统计币种 \(baseCurrency)", "Display currency \(baseCurrency)"))
    }
}

// MARK: - Shelf

/// The next payments, each shown like a product: name and date above, the thing itself below.
private struct UpcomingShelf: View {
    let charges: [Charge]
    let width: CGFloat
    let open: (Subscription, String) -> Void
    @Environment(Deck.self) private var deck
    @Environment(\.accessibilityReduceMotion) private var reduceMotion
    @State private var popped: String?
    @State private var tilt = TiltSource()

    private static let gap: CGFloat = 14

    /// One or two payments fill the row. With more, the edge of the third shows that there is something to swipe to.
    private var tileWidth: CGFloat {
        switch charges.count {
        case ...1: width - 40
        case 2: (width - 40 - Self.gap) / 2
        default: min((width - 20 - Self.gap * 2 - 28) / 2, 184)
        }
    }

    var body: some View {
        ScrollViewReader { scroller in
            ScrollView(.horizontal, showsIndicators: false) {
                HStack(spacing: Self.gap) {
                    ForEach(Array(charges.enumerated()), id: \.element.id) { index, charge in
                        // A weekly payment appears several times; only the first one is the icon that travels.
                        let isFirst = charges.firstIndex { $0.subscription.id == charge.subscription.id } == index
                        ShelfTile(charge: charge, key: isFirst ? HomeTab.overview.key(charge.subscription.id) : "shelf|\(charge.id)", width: tileWidth, tilt: index < 6 ? tilt : nil, open: open)
                            .scaleEffect(popped == charge.id ? 1.05 : 1)
                            .id(charge.id)
                            .scrollTransition(.interactive, axis: .horizontal) { content, phase in
                                content
                                    .rotation3DEffect(.degrees(phase.value * -16), axis: (x: 0, y: 1, z: 0), perspective: 0.5)
                                    .scaleEffect(1 - abs(phase.value) * 0.07)
                            }
                    }
                }
                .scrollTargetLayout()
                .padding(.horizontal, 20)
                .padding(.vertical, Theme.Space.m)
            }
            .scrollTargetBehavior(.viewAligned)
            .scrollBounceBehavior(.basedOnSize, axes: .horizontal)
            .scrollClipDisabled()
            .task(id: arrival) { await welcome(arrival, scroller) }
            .onAppear { if !reduceMotion { tilt.start() } }
            .onDisappear { tilt.stop() }
        }
    }

    /// The tile of the subscription that was just added, as soon as there is one.
    private var arrival: String? {
        guard let added = deck.justAdded else { return nil }
        return charges.first { $0.subscription.id == added }?.id
    }

    /// Brings a new subscription into view and gives it a small bounce.
    private func welcome(_ id: String?, _ scroller: ScrollViewProxy) async {
        guard let id else { return }
        // First the sheet has to be out of the way.
        await Theme.pause(0.56)
        withAnimation(Theme.Motion.calm) { scroller.scrollTo(id, anchor: .center) }
        await Theme.pause(0.36)
        withAnimation(Theme.Motion.pop) { popped = id }
        await Theme.pause(0.18)
        withAnimation(Theme.Motion.pop) { popped = nil }
    }
}

private struct ShelfTile: View {
    let charge: Charge
    let key: String
    let width: CGFloat
    /// Only the first few lean with the phone. The others are out of sight most of the time.
    let tilt: TiltSource?
    let open: (Subscription, String) -> Void

    var body: some View {
        let subscription = charge.subscription
        Button { open(subscription, key) } label: {
            VStack(alignment: .leading, spacing: 2) {
                Text(subscription.name)
                    .font(.headline)
                    .foregroundStyle(.primary)
                    .lineLimit(1)
                    .minimumScaleFactor(0.8)
                Text(L10n.t("\(DateText.near(charge.date))，\(price)", "\(DateText.near(charge.date)), \(price)"))
                    .font(.subheadline)
                    .foregroundStyle(charge.endsTrial ? AnyShapeStyle(Tone.soon) : AnyShapeStyle(Theme.secondary))
                    .lineLimit(1)
                    .minimumScaleFactor(0.8)
                Spacer(minLength: 0)
                Group {
                    if let tilt {
                        TrackedIcon(subscription: subscription, key: key, size: 84).modifier(Leaning(source: tilt))
                    } else {
                        TrackedIcon(subscription: subscription, key: key, size: 84)
                    }
                }
                .frame(maxWidth: .infinity)
            }
            .padding(18)
            .padding(.bottom, 4)
            .frame(width: width, height: 204, alignment: .topLeading)
            .tile()
        }
        .buttonStyle(PressableStyle())
        .accessibilityElement(children: .ignore)
        .accessibilityLabel("\(subscription.name), \(DateText.full(charge.date)), \(price)")
        .accessibilityAddTraits(.isButton)
    }

    private var price: String {
        let price = Money.format(charge.subscription.price, code: charge.subscription.currencyCode)
        return charge.endsTrial ? L10n.t("试用到期", "trial ends") : price
    }
}

// MARK: - Bars

/// A capsule that stands on the ground and grows upwards. Animating a frame would let it grow down from its tip.
private struct Bar: Shape {
    var height: CGFloat

    var animatableData: CGFloat {
        get { height }
        set { height = newValue }
    }

    func path(in rect: CGRect) -> Path {
        let height = max(height, 0)
        let bar = CGRect(x: rect.minX, y: rect.maxY - height, width: rect.width, height: height)
        return Path(roundedRect: bar, cornerRadius: min(rect.width, height) / 2)
    }
}

/// Twelve capsules. A finger sliding across them swells the ones it passes, like the Dock.
private struct YearBars: View {
    let plan: YearPlan
    let currency: String

    @Environment(Deck.self) private var deck
    @State private var selected: Int
    @GestureState private var finger: CGFloat?
    @State private var hasGrown = false

    private let height: CGFloat = 92

    /// Starts on the most expensive month: that is the one worth knowing about.
    init(plan: YearPlan, currency: String) {
        self.plan = plan
        self.currency = currency
        _selected = State(initialValue: plan.months.indices.max { plan.months[$0].total < plan.months[$1].total } ?? 0)
    }

    var body: some View {
        let widest = max(plan.months.map(\.total).max() ?? 0, 1)
        let month = plan.months.indices.contains(selected) ? plan.months[selected] : nil
        VStack(spacing: Theme.Space.l) {
            HStack(alignment: .firstTextBaseline) {
                Text(month.map { DateText.monthName($0.date) } ?? "").contentTransition(.opacity)
                Spacer(minLength: Theme.Space.s)
                Text(Money.whole(month?.total ?? 0, code: currency))
                    .monospacedDigit()
                    .contentTransition(.numericText(value: month?.total ?? 0))
            }
            .font(.headline)
            .animation(Theme.Motion.selection, value: selected)

            HStack(alignment: .bottom, spacing: 0) {
                ForEach(Array(plan.months.enumerated()), id: \.element.id) { index, item in
                    VStack(spacing: Theme.Space.s) {
                        Bar(height: hasGrown ? barHeight(item.total, widest) : 0)
                            .fill(index == selected ? Theme.accent : Theme.fill)
                            .animation(.spring(response: 0.46, dampingFraction: 0.62).delay(Double(index) * 0.035), value: hasGrown)
                            .frame(width: 16, height: height)
                            .scaleEffect(x: swell(index), anchor: .bottom)
                            .animation(Theme.Motion.press, value: finger)
                            .animation(.easeOut(duration: 0.2), value: selected)
                        Text("\(Calendar.current.component(.month, from: item.date))")
                            .font(.caption.weight(.medium))
                            .monospacedDigit()
                            .foregroundStyle(index == selected ? Color.primary : Theme.secondary)
                    }
                    .frame(maxWidth: .infinity)
                }
            }
            .frame(height: height + 24, alignment: .bottom)
            .contentShape(Rectangle())
            .overlay {
                GeometryReader { proxy in
                    Color.clear
                        .contentShape(Rectangle())
                        .onTapGesture { pick(at: $0.x, width: proxy.size.width) }
                        .simultaneousGesture(
                            DragGesture(minimumDistance: 8)
                                .updating($finger) { value, finger, _ in
                                    guard finger != nil || abs(value.translation.width) > abs(value.translation.height) else { return }
                                    finger = value.location.x / max(proxy.size.width, 1) * CGFloat(plan.months.count) - 0.5
                                }
                                .onChanged { if finger != nil { pick(at: $0.location.x, width: proxy.size.width) } }
                        )
                }
            }
        }
        .sensoryFeedback(.selection, trigger: selected)
        .onChange(of: deck.isRevealed, initial: true) { _, isRevealed in
            guard isRevealed, !hasGrown else { return }
            Task {
                await Theme.pause(0.26)
                hasGrown = true
            }
        }
        .accessibilityElement(children: .ignore)
        .accessibilityLabel(L10n.t("每月支出", "Spending by month"))
        .accessibilityValue(month.map { "\(DateText.monthTitle($0.date)), \(Money.format($0.total, code: currency))" } ?? "")
        .accessibilityAdjustableAction { direction in
            switch direction {
            case .increment: selected = min(selected + 1, plan.months.count - 1)
            case .decrement: selected = max(selected - 1, 0)
            @unknown default: break
            }
        }
    }

    private func pick(at x: CGFloat, width: CGFloat) {
        let index = Int(x / max(width, 1) * CGFloat(plan.months.count))
        let next = min(max(index, 0), plan.months.count - 1)
        if next != selected { selected = next }
    }

    /// Slightly compressed, so an ordinary month stays readable next to one with an annual fee.
    private func barHeight(_ total: Double, _ widest: Double) -> CGFloat {
        total <= 0 ? 8 : 16 + (height - 16) * CGFloat(pow(total / widest, 0.72))
    }

    private func swell(_ index: Int) -> CGFloat {
        guard let finger else { return 1 }
        let distance = CGFloat(index) - finger
        return 1 + 0.42 * CGFloat(exp(-Double(distance * distance) / 1.3))
    }
}
