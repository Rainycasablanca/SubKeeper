import SwiftUI

/// How far a finger has pulled the months sideways. Kept apart from the page, so that following the finger
/// moves three pictures instead of building the whole page again.
@MainActor @Observable
private final class Pull {
    var x: CGFloat = 0
}

private struct Pulled: ViewModifier {
    let pull: Pull
    let distance: CGFloat

    func body(content: Content) -> some View { content.offset(x: distance + pull.x) }
}

/// The month as a wall calendar: every logo sits on the day it is billed.
struct CalendarPage: View {
    let subscriptions: [Subscription]
    let width: CGFloat
    let open: (Subscription, String) -> Void

    @AppStorage(AppSettings.baseCurrencyKey) private var baseCurrency = AppSettings.defaultCurrency
    @State private var month: Date
    @State private var selected: Date
    @State private var pull = Pull()
    @GestureState private var grip = Grip.undecided
    @Namespace private var namespace

    /// The first few points of a drag decide whether it turns the page or scrolls it.
    private enum Grip { case undecided, sideways, other }

    private let calendar = Calendar.current
    private static let rowHeight: CGFloat = 60

    #if DEBUG
    nonisolated static let turnForDemo = Notification.Name("turnForDemo")
    #endif

    init(subscriptions: [Subscription], width: CGFloat, open: @escaping (Subscription, String) -> Void) {
        self.subscriptions = subscriptions
        self.width = width
        self.open = open
        let month = Calendar.current.startOfMonth(for: .now)
        _month = State(initialValue: month)
        _selected = State(initialValue: Self.firstDay(in: month, subscriptions: subscriptions))
    }

    /// Monday first in Chinese, the region's own habit otherwise.
    private var firstWeekday: Int { L10n.isEnglish ? calendar.firstWeekday : 2 }

    var body: some View {
        let charges = Charges.charges(subscriptions, in: calendar.monthInterval(containing: month))
        let today = calendar.startOfDay(for: .now)
        let paid = Charges.total(charges.filter { $0.date < today }, in: baseCurrency)

        PageScroll {
            VStack(alignment: .leading, spacing: 0) {
                HStack(spacing: 10) {
                    Text(L10n.t("\(DateText.yearNumber(month)) 年", DateText.yearNumber(month))).pageCaption()
                    Spacer(minLength: 0)
                    if !calendar.isDate(month, equalTo: .now, toGranularity: .month) {
                        Button(L10n.t("今天", "Today")) { show(calendar.startOfMonth(for: .now)) }
                            .font(.callout.weight(.medium))
                            .foregroundStyle(.primary)
                            .padding(.horizontal, Theme.Space.l)
                            .frame(height: 44)
                            .floatingGlass(in: Capsule())
                            .buttonStyle(PressableStyle())
                    }
                    CircleButton(symbol: "chevron.left", label: L10n.t("上个月", "Previous month")) { step(-1) }
                    CircleButton(symbol: "chevron.right", label: L10n.t("下个月", "Next month")) { step(1) }
                }
                .entrance(0)
                Text(DateText.monthName(month))
                    .pageTitle()
                    .contentTransition(.numericText(value: month.timeIntervalSinceReferenceDate))
                    .entrance(1)
                Text("\(Text(total(charges)).foregroundStyle(.primary))\(Text(settled(paid)).foregroundStyle(Theme.secondary))")
                    .pageLead()
                    .entrance(2)

                VStack(spacing: Theme.Space.xs) {
                    HStack(spacing: 0) {
                        ForEach(weekdays, id: \.self) {
                            Text($0).font(.footnote.weight(.semibold)).foregroundStyle(Theme.secondary).frame(maxWidth: .infinity)
                        }
                    }
                    .accessibilityHidden(true)
                    months(today: today)
                }
                .padding(.horizontal, 10)
                .padding(.vertical, 14)
                .clipShape(RoundedRectangle(cornerRadius: Theme.cornerRadius, style: .continuous))
                .tile()
                .contentShape(Rectangle())
                .simultaneousGesture(turning)
                .onChange(of: grip) { _, grip in
                    // Interrupted by the system before the finger was lifted.
                    if grip == .undecided, pull.x != 0 { withAnimation(Theme.Motion.flow) { pull.x = 0 } }
                }
                .padding(.top, 18)
                .entrance(3)

                dayPanel(charges.filter { calendar.isDate($0.date, inSameDayAs: selected) }, today: today)
                    .padding(.top, Theme.Space.xl)
                    .entrance(4)
            }
            .padding(.horizontal, 20)
        }
        .sensoryFeedback(.selection, trigger: selected)
        #if DEBUG
        .onReceive(NotificationCenter.default.publisher(for: Self.turnForDemo)) { _ in
            Task {
                withAnimation(.easeOut(duration: 0.4)) { pull.x = -width * 0.45 }
                await Theme.pause(0.45)
                step(1)
            }
        }
        #endif
    }

    private func total(_ charges: [Charge]) -> String {
        let amount = Money.format(Charges.total(charges, in: baseCurrency), code: baseCurrency)
        return L10n.t("\(charges.count) 笔，共 \(amount)。", charges.count == 1 ? "1 payment, \(amount)." : "\(charges.count) payments, \(amount).")
    }

    private func settled(_ paid: Double) -> String {
        guard paid > 0 else { return "" }
        let amount = Money.format(paid, code: baseCurrency)
        return L10n.t("已付 \(amount)。", " \(amount) paid.")
    }

    private var weekdays: [String] {
        let symbols = L10n.isEnglish ? ["Su", "Mo", "Tu", "We", "Th", "Fr", "Sa"] : ["日", "一", "二", "三", "四", "五", "六"]
        return (0..<7).map { symbols[($0 + firstWeekday - 1) % 7] }
    }

    /// This month with its neighbors left and right, so a finger can pull them in.
    private func months(today: Date) -> some View {
        let pageWidth = width - 40
        let near = (-1...1).compactMap { calendar.date(byAdding: .month, value: $0, to: month) }
        let rows = MonthGrid(month: month, firstWeekday: firstWeekday).weeks.count
        return ZStack(alignment: .topLeading) {
            ForEach(near, id: \.self) { item in
                let distance = calendar.dateComponents([.month], from: month, to: item).month ?? 0
                grid(of: item, today: today)
                    .frame(width: pageWidth - 20)
                    .modifier(Pulled(pull: pull, distance: CGFloat(distance) * pageWidth))
                    .accessibilityHidden(distance != 0)
                    .transition(.opacity)
            }
        }
        .frame(width: pageWidth - 20, height: CGFloat(rows) * Self.rowHeight, alignment: .topLeading)
    }

    private var turning: some Gesture {
        DragGesture(minimumDistance: 10)
            .updating($grip) { value, grip, _ in
                guard grip == .undecided else { return }
                grip = abs(value.translation.width) > abs(value.translation.height) ? .sideways : .other
            }
            .onChanged { value in
                if grip == .sideways { pull.x = value.translation.width }
            }
            .onEnded { value in
                guard pull.x != 0 else { return }
                let goal = value.predictedEndTranslation.width
                if abs(goal) > width / 3 {
                    step(goal < 0 ? 1 : -1)
                } else {
                    withAnimation(Theme.Motion.flow) { pull.x = 0 }
                }
            }
    }

    private func grid(of item: Date, today: Date) -> some View {
        let charges = Charges.charges(subscriptions, in: calendar.monthInterval(containing: item))
        let byDay = Dictionary(grouping: charges) { calendar.startOfDay(for: $0.date) }
        let isShown = item == month
        // The neighbors already highlight the day that will be selected once they have been pulled in.
        let chosen = isShown ? selected : Self.firstDay(in: item, subscriptions: subscriptions)
        return VStack(spacing: 0) {
            ForEach(Array(MonthGrid(month: item, firstWeekday: firstWeekday).weeks.enumerated()), id: \.offset) { _, week in
                HStack(spacing: 0) {
                    ForEach(Array(week.enumerated()), id: \.offset) { _, day in
                        if let day {
                            cell(day, charges: byDay[day] ?? [], today: today, isShown: isShown, isChosen: day == chosen)
                        } else {
                            Color.clear.frame(maxWidth: .infinity).frame(height: Self.rowHeight)
                        }
                    }
                }
            }
        }
    }

    /// `isShown` is false for the neighboring months that wait left and right.
    private func cell(_ day: Date, charges: [Charge], today: Date, isShown: Bool, isChosen: Bool) -> some View {
        let isPast = day < today
        return Button {
            if isShown { withAnimation(Theme.Motion.selection) { selected = day } }
        } label: {
            VStack(spacing: 4) {
                Text("\(calendar.component(.day, from: day))")
                    .font(.body.weight(.medium))
                    .monospacedDigit()
                    .foregroundStyle(day == today ? Theme.onAccent : isPast ? Theme.tertiary : Color.primary)
                    .frame(minWidth: 28, minHeight: 22)
                    .background { if day == today { Capsule().fill(Theme.accent) } }
                if let first = charges.first {
                    // Only the next payment of a subscription is the icon that travels between pages.
                    let isNext = isShown && !isPast && first.subscription.nextPaymentDate().map { calendar.isDate($0, inSameDayAs: day) } == true
                    TrackedIcon(subscription: first.subscription, key: isNext ? HomeTab.calendar.key(first.subscription.id) : "cell|\(first.id)", size: 26)
                        .saturation(isPast ? 0 : 1)
                        .opacity(isPast ? 0.4 : 1)
                        .overlay(alignment: .topTrailing) {
                            if charges.count > 1 {
                                Text("\(charges.count)")
                                    .font(.system(size: 10, weight: .bold))
                                    .foregroundStyle(Theme.surface)
                                    .frame(width: 15, height: 15)
                                    .background(Theme.secondary, in: Circle())
                                    .offset(x: 7, y: -5)
                            }
                        }
                }
                Spacer(minLength: 0)
            }
            .padding(.top, 7)
            .frame(height: Self.rowHeight)
            .frame(maxWidth: .infinity)
            .background {
                if isChosen {
                    RoundedRectangle(cornerRadius: 16, style: .continuous)
                        .fill(Color.primary.opacity(0.075))
                        .frame(maxWidth: 46)
                        .padding(.vertical, 1)
                        .matchedGeometryEffect(id: calendar.startOfMonth(for: day), in: namespace)
                }
            }
            .contentShape(Rectangle())
        }
        .buttonStyle(.plain)
        .accessibilityLabel(DateText.full(day))
        .accessibilityValue(charges.map(\.subscription.name).joined(separator: ", "))
        .accessibilityAddTraits(isChosen ? .isSelected : [])
    }

    private func dayPanel(_ charges: [Charge], today: Date) -> some View {
        VStack(alignment: .leading, spacing: 10) {
            HStack(alignment: .firstTextBaseline) {
                Text(L10n.t("\(DateText.monthDayLong(selected))，\(DateText.relative(selected))", "\(DateText.monthDayLong(selected)), \(DateText.relative(selected).lowercased())"))
                Spacer(minLength: Theme.Space.s)
                if !charges.isEmpty {
                    Text(Money.format(Charges.total(charges, in: baseCurrency), code: baseCurrency))
                        .foregroundStyle(Theme.secondary)
                        .monospacedDigit()
                }
            }
            .font(.headline)
            .padding(.horizontal, 4)
            VStack(spacing: 0) {
                if charges.isEmpty {
                    Text(L10n.t("这天没有扣费", "Nothing due on this day"))
                        .font(.body)
                        .foregroundStyle(Theme.secondary)
                        .frame(maxWidth: .infinity, alignment: .leading)
                        .padding(.horizontal, Theme.Space.l)
                        .frame(height: 68)
                }
                ForEach(Array(charges.enumerated()), id: \.element.id) { index, charge in
                    let key = "day|\(charge.id)"
                    Button { open(charge.subscription, key) } label: {
                        SubscriptionRow(subscription: charge.subscription, key: key, isFirst: index == 0,
                                        detail: L10n.t("\(charge.subscription.category.title)，\(charge.subscription.cycle.title)", "\(charge.subscription.category.title), \(charge.subscription.cycle.title.lowercased())"))
                    }
                    .buttonStyle(PressableStyle())
                }
            }
            .tile()
            .id(selected)
            .transition(.asymmetric(insertion: .opacity.combined(with: .offset(y: 10)), removal: .opacity))
        }
    }

    // MARK: - Moving through time

    private func step(_ months: Int) {
        guard let next = calendar.date(byAdding: .month, value: months, to: month) else { return }
        show(next)
    }

    private func show(_ next: Date) {
        withAnimation(Theme.Motion.flow) {
            month = next
            pull.x = 0
            selected = Self.firstDay(in: next, subscriptions: subscriptions)
        }
    }

    /// The first day worth looking at: the next payment in that month, otherwise its first day.
    private static func firstDay(in month: Date, subscriptions: [Subscription]) -> Date {
        let calendar = Calendar.current
        let today = calendar.startOfDay(for: .now)
        let days = Charges.charges(subscriptions, in: calendar.monthInterval(containing: month)).map { calendar.startOfDay(for: $0.date) }
        if let next = days.first(where: { $0 >= today }) { return next }
        return calendar.isDate(month, equalTo: .now, toGranularity: .month) ? today : days.first ?? month
    }
}
