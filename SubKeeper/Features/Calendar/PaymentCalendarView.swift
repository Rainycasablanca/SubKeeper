import SwiftData
import SwiftUI

struct PaymentCalendarView: View {
    @Query private var subscriptions: [Subscription]
    @Environment(ExchangeRateStore.self) private var rates
    @AppStorage(AppSettings.baseCurrencyKey) private var baseCurrency = AppSettings.defaultCurrency
    @State private var displayedMonth = Calendar.current.startOfMonth(for: .now)
    @State private var selectedDay: Date? = Calendar.current.startOfDay(for: .now)

    private let calendar = Calendar.current

    private struct Payment: Identifiable {
        let subscription: Subscription
        let date: Date
        var id: String { "\(subscription.id)-\(date.timeIntervalSince1970)" }
    }

    private var monthPayments: [Payment] {
        let interval = calendar.monthInterval(containing: displayedMonth)
        return subscriptions
            .flatMap { subscription in subscription.payments(in: interval).map { Payment(subscription: subscription, date: $0) } }
            .sorted { ($0.date, $0.subscription.name) < ($1.date, $1.subscription.name) }
    }

    private var paymentsByDay: [Date: [Payment]] {
        Dictionary(grouping: monthPayments, by: \.date)
    }

    private var monthTotal: Double {
        monthPayments.reduce(0) { $0 + $1.subscription.convertedPrice(in: baseCurrency) }
    }

    private var selectedPayments: [Payment] {
        guard let selectedDay else { return [] }
        return paymentsByDay[calendar.startOfDay(for: selectedDay)] ?? []
    }

    var body: some View {
        let _ = rates.revision
        NavigationStack {
            ScrollView {
                VStack(spacing: Theme.Space.xl) {
                    monthHeader
                    calendarCard
                    daySection
                    monthListSection
                }
                .padding()
            }
            .screenshotAnchor()
            .canvasBackground()
            .tint(Theme.accent)
            .navigationTitle(L10n.t("付款日历", "Payment calendar"))
            .navigationDestination(for: Subscription.self) { SubscriptionDetailView(subscription: $0) }
        }
    }

    // MARK: - Header

    private var monthHeader: some View {
        HStack(alignment: .center) {
            VStack(alignment: .leading, spacing: 4) {
                Text(DateText.monthTitle(displayedMonth))
                    .font(.title2.weight(.semibold))
                Text(L10n.t("\(monthPayments.count) 笔扣费 · 合计 \(Money.format(monthTotal, code: baseCurrency))", "\(monthPayments.count) payments · \(Money.format(monthTotal, code: baseCurrency))"))
                    .font(.subheadline)
                    .foregroundStyle(.secondary)
                    .contentTransition(.numericText())
            }
            Spacer()
            HStack(spacing: 8) {
                monthButton("chevron.left", label: L10n.t("上个月", "Previous month")) { shiftMonth(-1) }
                Button(L10n.t("今天", "Today")) {
                    withAnimation(Theme.Motion.selection) {
                        displayedMonth = calendar.startOfMonth(for: .now)
                        selectedDay = calendar.startOfDay(for: .now)
                    }
                }
                .font(.subheadline.weight(.semibold))
                .buttonStyle(.bordered)
                .buttonBorderShape(.capsule)
                monthButton("chevron.right", label: L10n.t("下个月", "Next month")) { shiftMonth(1) }
            }
        }
        .padding(.horizontal, 4)
    }

    private func monthButton(_ symbol: String, label: String, action: @escaping () -> Void) -> some View {
        Button(action: action) {
            Image(systemName: symbol)
                .font(.subheadline.weight(.bold))
                .frame(width: 34, height: 34)
                .background(Theme.surface, in: Circle())
        }
        .buttonStyle(.plain)
        .accessibilityLabel(label)
    }

    private func shiftMonth(_ value: Int) {
        guard let next = calendar.date(byAdding: .month, value: value, to: displayedMonth) else { return }
        withAnimation(Theme.Motion.selection) {
            displayedMonth = next
            selectedDay = calendar.isDate(next, equalTo: .now, toGranularity: .month) ? calendar.startOfDay(for: .now) : next
        }
    }

    // MARK: - Grid

    private var weekdaySymbols: [String] {
        var chineseCalendar = calendar
        chineseCalendar.locale = L10n.locale
        let symbols = chineseCalendar.veryShortStandaloneWeekdaySymbols
        let first = calendar.firstWeekday - 1
        return Array(symbols[first...] + symbols[..<first])
    }

    /// Days of the displayed month padded with `nil` so the first day lands on the right weekday.
    private var gridDays: [Date?] {
        guard let range = calendar.range(of: .day, in: .month, for: displayedMonth) else { return [] }
        let leading = (calendar.component(.weekday, from: displayedMonth) - calendar.firstWeekday + 7) % 7
        let days = range.compactMap { calendar.date(byAdding: .day, value: $0 - 1, to: displayedMonth) }
        return Array(repeating: nil, count: leading) + days.map(Optional.some)
    }

    private var calendarCard: some View {
        VStack(spacing: 10) {
            HStack {
                ForEach(Array(weekdaySymbols.enumerated()), id: \.offset) { _, symbol in
                    Text(symbol)
                        .font(.caption.weight(.semibold))
                        .foregroundStyle(.secondary)
                        .frame(maxWidth: .infinity)
                }
            }
            LazyVGrid(columns: Array(repeating: GridItem(.flexible(), spacing: 4), count: 7), spacing: 6) {
                ForEach(Array(gridDays.enumerated()), id: \.offset) { _, day in
                    if let day {
                        dayCell(day)
                    } else {
                        Color.clear.frame(height: 46)
                    }
                }
            }
        }
        .card(padding: Theme.Space.l)
    }

    private func dayCell(_ day: Date) -> some View {
        let payments = paymentsByDay[day] ?? []
        let isSelected = selectedDay.map { calendar.isDate($0, inSameDayAs: day) } ?? false
        let isToday = calendar.isDateInToday(day)
        return Button {
            withAnimation(Theme.Motion.selection) { selectedDay = day }
        } label: {
            VStack(spacing: 4) {
                Text("\(calendar.component(.day, from: day))")
                    .font(.callout.weight(isToday || isSelected ? .semibold : .regular))
                    .monospacedDigit()
                    .foregroundStyle(isSelected ? .white : (isToday ? Theme.accent : .primary))
                    .frame(width: 30, height: 30)
                    .background {
                        if isSelected {
                            Circle().fill(Theme.accent)
                        } else if isToday {
                            Circle().strokeBorder(Theme.accent.opacity(0.5), lineWidth: 1)
                        }
                    }
                HStack(spacing: 2) {
                    ForEach(payments.prefix(3)) { payment in
                        Circle()
                            .fill(payment.subscription.category.color)
                            .frame(width: 5, height: 5)
                    }
                }
                .frame(height: 5)
            }
            .frame(maxWidth: .infinity)
            .frame(height: 46)
            .contentShape(Rectangle())
        }
        .buttonStyle(.plain)
        .accessibilityLabel(L10n.t("\(DateText.monthDay(day))，\(payments.count) 笔扣费", "\(DateText.monthDay(day)), \(payments.count) payments"))
    }

    // MARK: - Lists

    private var daySection: some View {
        VStack(alignment: .leading, spacing: 12) {
            if let selectedDay {
                SectionHeader(
                    title: DateText.full(selectedDay),
                    subtitle: selectedPayments.isEmpty ? nil : L10n.t("\(selectedPayments.count) 笔", "\(selectedPayments.count)")
                )
                if selectedPayments.isEmpty {
                    Label(L10n.t("这一天没有扣费", "No payments on this day"), systemImage: "checkmark.circle")
                        .font(.subheadline)
                        .foregroundStyle(.secondary)
                        .card()
                } else {
                    paymentList(selectedPayments)
                }
            }
        }
    }

    private var monthListSection: some View {
        VStack(alignment: .leading, spacing: 12) {
            SectionHeader(title: L10n.t("本月全部扣费", "This month"), subtitle: monthPayments.isEmpty ? nil : L10n.t("\(monthPayments.count) 笔", "\(monthPayments.count)"))
            if monthPayments.isEmpty {
                Text(L10n.t("这个月没有需要支付的订阅", "No subscription payments this month"))
                    .font(.subheadline)
                    .foregroundStyle(.secondary)
                    .card()
            } else {
                paymentList(monthPayments, showsDate: true)
            }
        }
    }

    private func paymentList(_ payments: [Payment], showsDate: Bool = false) -> some View {
        VStack(spacing: 0) {
            ForEach(Array(payments.enumerated()), id: \.element.id) { index, payment in
                NavigationLink(value: payment.subscription) {
                    HStack(spacing: Theme.Space.l) {
                        IconTile(icon: payment.subscription.icon, colorHex: payment.subscription.colorHex, size: 40)
                        VStack(alignment: .leading, spacing: 2) {
                            Text(payment.subscription.name)
                                .font(.subheadline.weight(.medium))
                            Text(showsDate ? "\(DateText.monthDay(payment.date)) · \(DateText.relative(payment.date))" : payment.subscription.category.title)
                                .font(.caption)
                                .foregroundStyle(.secondary)
                        }
                        Spacer()
                        Text(Money.format(payment.subscription.price, code: payment.subscription.currencyCode))
                            .font(.callout.weight(.medium))
                            .monospacedDigit()
                        Image(systemName: "chevron.right")
                            .font(.caption.weight(.semibold))
                            .foregroundStyle(.tertiary)
                    }
                    .padding(.vertical, Theme.Space.m)
                    .contentShape(Rectangle())
                }
                .buttonStyle(PressableStyle())
                if index < payments.count - 1 {
                    Rectangle().fill(Theme.hairline).frame(height: 0.5).padding(.leading, 56)
                }
            }
        }
        .padding(.horizontal, Theme.Space.l)
        .padding(.vertical, Theme.Space.xs)
        .card(padding: 0)
    }
}
