import SwiftData
import SwiftUI

/// One subscription's own stretch of the river: where it began, what it is now, and what comes next.
struct SubscriptionDetailView: View {
    @Bindable var subscription: Subscription

    @Environment(\.modelContext) private var context
    @Environment(\.dismiss) private var dismiss
    @Environment(\.openURL) private var openURL
    @Environment(ExchangeRateStore.self) private var rates
    @AppStorage(AppSettings.baseCurrencyKey) private var baseCurrency = AppSettings.defaultCurrency
    @ScaledMetric(relativeTo: .callout) private var textScale: CGFloat = 1
    @State private var isEditing = false
    @State private var isConfirmingDelete = false

    private var scale: CGFloat { min(max(textScale, 1), 1.3) }
    private var isCard: Bool { BrandLogo.cardImage(for: subscription.icon) != nil }

    /// Fixed heights, because the water behind has to know where everything is.
    private var originHeight: CGFloat { 92 * scale }
    private var heroHeight: CGFloat { isCard ? 224 : 168 }
    private var titleHeight: CGFloat { 146 * scale }
    private var stepHeight: CGFloat { 62 * scale }
    /// Water drawn above the top edge, so pulling down never shows where it starts.
    private let overshoot: CGFloat = 400

    var body: some View {
        let _ = rates.revision
        let upcoming = subscription.upcomingPayments(count: 4)
        GeometryReader { proxy in
            let width = min(proxy.size.width, RiverHome.maxWidth)
            ScrollView {
                VStack(spacing: 0) {
                    ZStack(alignment: .top) {
                        river(width: width, steps: upcoming.count)
                        VStack(spacing: 0) {
                            origin(width: width)
                            hero
                            title
                            ForEach(Array(upcoming.enumerated()), id: \.element) { index, date in
                                step(date, isNext: index == 0, width: width)
                            }
                        }
                    }
                    facts
                    if !subscription.notes.isEmpty { notes }
                    actions
                }
                .frame(width: width)
                .frame(maxWidth: .infinity)
            }
            .screenshotAnchor()
        }
        .dynamicTypeSize(...DynamicTypeSize.xxLarge)
        .background(Theme.page.ignoresSafeArea())
        .navigationBarTitleDisplayMode(.inline)
        .toolbar {
            Button(L10n.t("编辑", "Edit")) { isEditing = true }
        }
        .sheet(isPresented: $isEditing) {
            NavigationStack {
                SubscriptionEditorView(editing: subscription) { isEditing = false }
            }
        }
        .confirmationDialog(L10n.t("删除“\(subscription.name)”？", "Delete “\(subscription.name)”?"), isPresented: $isConfirmingDelete, titleVisibility: .visible) {
            Button(L10n.t("删除", "Delete"), role: .destructive) {
                context.delete(subscription)
                dismiss()
            }
        } message: {
            Text(L10n.t("删除后无法恢复。", "This can't be undone."))
        }
    }

    // MARK: - Water

    private func river(width: CGFloat, steps: Int) -> some View {
        let center = width / 2
        let thin: CGFloat = 13
        let bulge: CGFloat = subscription.isPaused ? thin : (isCard ? 118 : max(RiverScale.half(subscription) * 1.5, 66))
        let heroMiddle = overshoot + originHeight + heroHeight / 2
        let reach: CGFloat = isCard ? 0.62 : 0.60
        let height = overshoot + originHeight + heroHeight + titleHeight + CGFloat(steps) * stepHeight + 50
        let stops = [
            RiverStop(y: 0, half: thin, center: center),
            RiverStop(y: overshoot + originHeight * 0.55, half: thin, center: center),
            RiverStop(y: heroMiddle, half: bulge, center: center),
            RiverStop(y: heroMiddle + heroHeight * reach + 14, half: thin, center: center),
            RiverStop(y: height, half: thin, center: center),
        ]
        return RiverWater(profile: RiverProfile(stops: stops, height: height), isStill: subscription.isPaused)
            .overlay(alignment: .bottom) {
                LinearGradient(colors: [Theme.page.opacity(0), Theme.page], startPoint: .top, endPoint: .bottom).frame(height: 70)
            }
            .saturation(subscription.isPaused ? 0 : 1)
            .opacity(subscription.isPaused ? 0.35 : 1)
            .padding(.top, -overshoot)
            .padding(.bottom, -50)
            .animation(Theme.Motion.calm, value: subscription.isPaused)
    }

    private func origin(width: CGFloat) -> some View {
        let count = subscription.cycle.occurrenceCount(through: .now, anchor: subscription.startDate)
        return split(width: width, inset: 26) {
            pair(DateText.numeric(subscription.startDate), subscription.startDate > .now ? L10n.t("开始扣费", "Billing starts") : L10n.t("开始", "Started"), trailing: true)
        } right: {
            pair(
                Money.format(subscription.totalSpent(), code: subscription.currencyCode),
                count == 0 ? L10n.t("还没扣过费", "Nothing paid yet") : L10n.t("已付 \(count) 期", "Paid \(count)×"),
                trailing: false
            )
        }
        .frame(height: originHeight, alignment: .top)
    }

    private var hero: some View {
        Group {
            if isCard {
                CardFace(icon: subscription.icon, width: 282)
            } else {
                RiverBadge(icon: subscription.icon, colorHex: subscription.colorHex, size: 92)
            }
        }
        .saturation(subscription.isPaused ? 0 : 1)
        .frame(height: heroHeight)
    }

    /// The water dips under the page here, so the price stands on plain ground.
    private var title: some View {
        VStack(spacing: 0) {
            Text(subscription.name)
                .font(.headline.weight(.medium))
                .lineLimit(2)
                .multilineTextAlignment(.center)
            HStack(alignment: .firstTextBaseline, spacing: 4) {
                AmountText(amount: subscription.price, code: subscription.currencyCode, size: 50)
                Text(subscription.cycle.suffix)
                    .font(.callout)
                    .foregroundStyle(.secondary)
            }
            Text(status)
                .font(.subheadline)
                .foregroundStyle(subscription.isTrialActive() ? AnyShapeStyle(Tone.soon) : AnyShapeStyle(.secondary))
        }
        .padding(.horizontal, 24)
        .frame(maxWidth: .infinity)
        .frame(height: titleHeight)
        .background {
            LinearGradient(
                stops: [
                    .init(color: Theme.page.opacity(0), location: 0),
                    .init(color: Theme.page, location: 0.10),
                    .init(color: Theme.page, location: 0.90),
                    .init(color: Theme.page.opacity(0), location: 1),
                ],
                startPoint: .top, endPoint: .bottom
            )
        }
    }

    private var status: String {
        guard let next = subscription.nextPaymentDate() else { return L10n.t("已暂停，不再计入支出", "Paused, left out of totals") }
        if subscription.isTrialActive() {
            return L10n.t("免费试用，\(DateText.relative(next))开始扣费", "Free trial, billing starts \(DateText.relative(next).lowercased())")
        }
        return L10n.t("\(DateText.relative(next))扣费", "Billed \(DateText.relative(next).lowercased())")
    }

    private func step(_ date: Date, isNext: Bool, width: CGFloat) -> some View {
        split(width: width, inset: 26) {
            pair(DateText.monthDay(date), isNext ? DateText.weekday(date) : DateText.yearNumber(date), trailing: true)
        } right: {
            pair(Money.format(subscription.price, code: subscription.currencyCode), DateText.relative(date), trailing: false)
        }
        .overlay {
            Circle()
                .fill(Theme.page)
                .frame(width: isNext ? 14 : 8, height: isNext ? 14 : 8)
        }
        .frame(height: stepHeight)
    }

    /// Two columns with the stream running between them.
    private func split(width: CGFloat, inset: CGFloat, @ViewBuilder left: () -> some View, @ViewBuilder right: () -> some View) -> some View {
        HStack(spacing: 0) {
            left().frame(maxWidth: .infinity, alignment: .trailing).padding(.trailing, inset)
            right().frame(maxWidth: .infinity, alignment: .leading).padding(.leading, inset)
        }
        .frame(width: width)
    }

    private func pair(_ value: String, _ detail: String, trailing: Bool) -> some View {
        VStack(alignment: trailing ? .trailing : .leading, spacing: 1) {
            Text(value).font(.callout.weight(.medium)).monospacedDigit()
            Text(detail).font(.footnote).foregroundStyle(.secondary)
        }
        .lineLimit(1)
        .minimumScaleFactor(0.75)
        .accessibilityElement(children: .combine)
    }

    // MARK: - Facts

    private var facts: some View {
        VStack(spacing: 0) {
            fact(L10n.t("每月折合", "Per month"), Money.format(subscription.monthlyCost(in: baseCurrency), code: baseCurrency))
            fact(L10n.t("每年折合", "Per year"), Money.format(subscription.yearlyCost(in: baseCurrency), code: baseCurrency))
            fact(L10n.t("账单周期", "Billing cycle"), subscription.cycle.title)
            fact(L10n.t("类别", "Category"), subscription.category.title)
            if !subscription.paymentMethod.isEmpty {
                fact(L10n.t("付款方式", "Payment method"), subscription.paymentMethod)
            }
            fact(L10n.t("扣费提醒", "Reminder"), subscription.reminderEnabled ? AppSettings.reminderDayTitle(subscription.reminderDaysBefore) : L10n.t("已关闭", "Off"))
            if let url = subscription.url {
                Button { openURL(url) } label: {
                    fact(L10n.t("管理订阅", "Manage"), url.host() ?? url.absoluteString, isLink: true)
                }
                .buttonStyle(.plain)
            }
        }
        .padding(.horizontal, 24)
        .padding(.top, Theme.Space.xxl)
    }

    private func fact(_ title: String, _ value: String, isLink: Bool = false) -> some View {
        HStack(spacing: Theme.Space.m) {
            Text(title).foregroundStyle(.secondary)
            Spacer(minLength: Theme.Space.s)
            Text(value).monospacedDigit().lineLimit(1)
            if isLink {
                Image(systemName: "arrow.up.right").font(.footnote.weight(.medium)).foregroundStyle(.secondary)
            }
        }
        .font(.callout)
        .padding(.vertical, 14)
        .overlay(alignment: .top) { Rectangle().fill(Theme.hairline).frame(height: 0.5) }
        .contentShape(Rectangle())
        .accessibilityElement(children: .combine)
    }

    private var notes: some View {
        VStack(alignment: .leading, spacing: 6) {
            Text(L10n.t("备注", "Notes")).foregroundStyle(.secondary)
            Text(subscription.notes).lineSpacing(3)
        }
        .font(.callout)
        .padding(.vertical, 14)
        .frame(maxWidth: .infinity, alignment: .leading)
        .overlay(alignment: .top) { Rectangle().fill(Theme.hairline).frame(height: 0.5) }
        .padding(.horizontal, 24)
    }

    private var actions: some View {
        VStack(spacing: Theme.Space.xs) {
            Button {
                withAnimation(Theme.Motion.calm) { subscription.isPaused.toggle() }
            } label: {
                Text(subscription.isPaused ? L10n.t("恢复订阅", "Resume") : L10n.t("暂停订阅", "Pause"))
                    .font(.callout.weight(.medium))
                    .frame(maxWidth: .infinity)
                    .frame(height: 54)
                    .background(Theme.canvas, in: Capsule())
            }
            Button(role: .destructive) {
                isConfirmingDelete = true
            } label: {
                Text(L10n.t("删除订阅", "Delete"))
                    .font(.callout)
                    .foregroundStyle(Tone.urgent)
                    .frame(maxWidth: .infinity)
                    .frame(height: 50)
                    .contentShape(Capsule())
            }
        }
        .foregroundStyle(.primary)
        .buttonStyle(PressableStyle())
        .padding(.horizontal, 24)
        .padding(.vertical, Theme.Space.xl)
    }
}
