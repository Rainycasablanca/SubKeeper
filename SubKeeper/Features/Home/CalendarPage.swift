import SwiftUI

/// The month as a wall calendar: every logo sits on the day it is billed.
struct CalendarPage: View {
    let subscriptions: [Subscription]
    let width: CGFloat
    let open: (Subscription, String) -> Void

    @AppStorage(AppSettings.baseCurrencyKey) private var baseCurrency = AppSettings.defaultCurrency
    @State private var month: Date
    @State private var selected: Date
    @State private var isForward = true
    @Namespace private var namespace

    private let calendar = Calendar.current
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
        let byDay = Dictionary(grouping: charges) { calendar.startOfDay(for: $0.date) }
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
                    .contentTransition(.opacity)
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
                    grid(byDay: byDay, today: today)
                        .id(month)
                        .transition(.push(from: isForward ? .trailing : .leading))
                }
                .padding(.horizontal, 10)
                .padding(.vertical, 14)
                .clipShape(RoundedRectangle(cornerRadius: Theme.cornerRadius, style: .continuous))
                .tile()
                .padding(.top, 18)
                .simultaneousGesture(DragGesture(minimumDistance: 24).onEnded { value in
                    guard abs(value.translation.width) > abs(value.translation.height) * 1.5 else { return }
                    step(value.translation.width < 0 ? 1 : -1)
                })
                .entrance(3)

                dayPanel(byDay[selected] ?? [], today: today)
                    .padding(.top, Theme.Space.xl)
                    .entrance(4)
            }
            .padding(.horizontal, 20)
        }
        .sensoryFeedback(.selection, trigger: selected)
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

    private func grid(byDay: [Date: [Charge]], today: Date) -> some View {
        VStack(spacing: 0) {
            ForEach(Array(MonthGrid(month: month, firstWeekday: firstWeekday).weeks.enumerated()), id: \.offset) { _, week in
                HStack(spacing: 0) {
                    ForEach(Array(week.enumerated()), id: \.offset) { _, day in
                        if let day {
                            cell(day, charges: byDay[day] ?? [], today: today)
                        } else {
                            Color.clear.frame(maxWidth: .infinity).frame(height: 60)
                        }
                    }
                }
            }
        }
    }

    private func cell(_ day: Date, charges: [Charge], today: Date) -> some View {
        let isPast = day < today
        return Button {
            withAnimation(Theme.Motion.selection) { selected = day }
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
                    let isNext = !isPast && first.subscription.nextPaymentDate().map { calendar.isDate($0, inSameDayAs: day) } == true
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
            .frame(height: 60)
            .frame(maxWidth: .infinity)
            .background {
                if day == selected {
                    RoundedRectangle(cornerRadius: 16, style: .continuous)
                        .fill(Color.primary.opacity(0.075))
                        .frame(maxWidth: 46)
                        .padding(.vertical, 1)
                        .matchedGeometryEffect(id: "day", in: namespace)
                }
            }
            .contentShape(Rectangle())
        }
        .buttonStyle(.plain)
        .accessibilityLabel(DateText.full(day))
        .accessibilityValue(charges.map(\.subscription.name).joined(separator: ", "))
        .accessibilityAddTraits(day == selected ? .isSelected : [])
    }

    private func dayPanel(_ charges: [Charge], today: Date) -> some View {
        VStack(alignment: .leading, spacing: 10) {
            HStack(alignment: .firstTextBaseline) {
                Text(L10n.t("\(DateText.monthDayLong(selected))，\(DateText.near(selected))", "\(DateText.monthDayLong(selected)), \(DateText.near(selected))"))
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
        isForward = next > month
        withAnimation(Theme.Motion.calm) {
            month = next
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
