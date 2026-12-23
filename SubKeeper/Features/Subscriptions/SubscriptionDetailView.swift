import SwiftData
import SwiftUI

struct SubscriptionDetailView: View {
    @Bindable var subscription: Subscription

    @Environment(\.modelContext) private var context
    @Environment(\.dismiss) private var dismiss
    @Environment(\.openURL) private var openURL
    @Environment(ExchangeRateStore.self) private var rates
    @AppStorage(AppSettings.baseCurrencyKey) private var baseCurrency = AppSettings.defaultCurrency
    @State private var isEditing = false
    @State private var isConfirmingDelete = false

    var body: some View {
        let _ = rates.revision
        ScrollView {
            VStack(spacing: Theme.Space.xl) {
                header
                statsGrid
                if !subscription.isPaused { upcomingCard }
                infoCard
                if !subscription.notes.isEmpty { notesCard }
                actions
            }
            .padding(.horizontal, Theme.Space.l)
            .padding(.bottom, Theme.Space.xxl)
        }
        .screenshotAnchor()
        .canvasBackground()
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

    /// A card shows its real face; anything else shows its icon. Both sit straight on the page, no box around them.
    private var header: some View {
        VStack(spacing: Theme.Space.xl) {
            if BrandLogo.cardImage(for: subscription.icon) != nil {
                CardFace(icon: subscription.icon, width: 300)
                    .saturation(subscription.isPaused ? 0 : 1)
                    .padding(.top, Theme.Space.s)
            } else {
                IconTile(icon: subscription.icon, colorHex: subscription.colorHex, size: 88)
                    .saturation(subscription.isPaused ? 0 : 1)
                    .padding(.top, Theme.Space.s)
            }
            VStack(spacing: Theme.Space.s) {
                Text(subscription.name)
                    .font(.title3.weight(.medium))
                    .multilineTextAlignment(.center)
                HStack(alignment: .firstTextBaseline, spacing: Theme.Space.xs) {
                    AmountText(amount: subscription.price, code: subscription.currencyCode, size: 52)
                    Text(subscription.cycle.suffix)
                        .font(.callout)
                        .foregroundStyle(.secondary)
                }
                HStack(spacing: Theme.Space.s) {
                    Text(subscription.category.title)
                        .font(.footnote)
                        .foregroundStyle(.secondary)
                    if subscription.isPaused {
                        Badge(text: L10n.t("已暂停", "Paused"), color: .secondary)
                    } else if subscription.isTrialActive() {
                        Badge(text: L10n.t("试用中", "Trial"), color: Tone.soon)
                    }
                }
            }
        }
        .frame(maxWidth: .infinity)
        .padding(.bottom, Theme.Space.s)
    }

    /// Four facts on one surface, separated by hairlines instead of four floating boxes.
    private var statsGrid: some View {
        let next = subscription.nextPaymentDate()
        let count = subscription.cycle.occurrenceCount(through: .now, anchor: subscription.startDate)
        return VStack(spacing: 0) {
            HStack(spacing: 0) {
                FactCell(
                    title: subscription.isTrialActive() ? L10n.t("试用结束", "Trial ends") : L10n.t("下次扣费", "Next payment"),
                    value: next.map(DateText.monthDay) ?? "—",
                    detail: next.map { DateText.relative($0) } ?? L10n.t("已暂停", "Paused")
                )
                Rectangle().fill(Theme.hairline).frame(width: 0.5)
                FactCell(
                    title: L10n.t("每月折合", "Per month"),
                    value: Money.format(subscription.monthlyCost(in: baseCurrency), code: baseCurrency),
                    detail: L10n.t("每年 \(Money.format(subscription.yearlyCost(in: baseCurrency), code: baseCurrency))", "\(Money.format(subscription.yearlyCost(in: baseCurrency), code: baseCurrency)) / year")
                )
            }
            Rectangle().fill(Theme.hairline).frame(height: 0.5)
            HStack(spacing: 0) {
                FactCell(
                    title: L10n.t("累计已付", "Paid so far"),
                    value: Money.format(subscription.totalSpent(), code: subscription.currencyCode),
                    detail: L10n.t("共 \(count) 期", "\(count) payments")
                )
                Rectangle().fill(Theme.hairline).frame(width: 0.5)
                FactCell(
                    title: L10n.t("订阅时长", "Subscribed"),
                    value: durationText,
                    detail: L10n.t("始于 ", "Since ") + subscription.startDate.formatted(.dateTime.year().month(.defaultDigits).locale(L10n.locale))
                )
            }
        }
        .fixedSize(horizontal: false, vertical: true)
        .card(padding: 0)
    }

    private var durationText: String {
        let calendar = Calendar.current
        guard subscription.startDate < .now else { return L10n.t("未开始", "Not started") }
        let parts = calendar.dateComponents([.year, .month, .day], from: subscription.startDate, to: .now)
        if let years = parts.year, years > 0 {
            return L10n.t("\(years) 年 \(parts.month ?? 0) 个月", "\(years) yr \(parts.month ?? 0) mo")
        }
        if let months = parts.month, months > 0 { return L10n.t("\(months) 个月", "\(months) mo") }
        return L10n.t("\(max(parts.day ?? 0, 1)) 天", "\(max(parts.day ?? 0, 1)) days")
    }

    private var upcomingCard: some View {
        VStack(alignment: .leading, spacing: Theme.Space.l) {
            Text(L10n.t("接下来的扣费", "Upcoming payments"))
                .font(.headline)
            ForEach(Array(subscription.upcomingPayments(count: 5).enumerated()), id: \.offset) { index, date in
                HStack {
                    Text(DateText.full(date))
                        .font(.subheadline.weight(index == 0 ? .medium : .regular))
                    Spacer()
                    Text(index == 0 ? DateText.relative(date) : Money.format(subscription.price, code: subscription.currencyCode))
                        .font(.subheadline)
                        .monospacedDigit()
                }
                .foregroundStyle(index == 0 ? AnyShapeStyle(.primary) : AnyShapeStyle(.secondary))
            }
        }
        .card(padding: Theme.Space.xl)
    }

    private var infoCard: some View {
        VStack(spacing: 0) {
            InfoRow(title: L10n.t("账单周期", "Billing cycle"), value: subscription.cycle.title, systemImage: "arrow.triangle.2.circlepath")
            Rectangle().fill(Theme.hairline).frame(height: 0.5).padding(.leading, 40)
            InfoRow(title: L10n.t("付款方式", "Payment method"), value: subscription.paymentMethod.isEmpty ? L10n.t("未设置", "Not set") : subscription.paymentMethod, systemImage: "creditcard")
            Rectangle().fill(Theme.hairline).frame(height: 0.5).padding(.leading, 40)
            InfoRow(
                title: L10n.t("扣费提醒", "Reminder"),
                value: subscription.reminderEnabled ? AppSettings.reminderDayTitle(subscription.reminderDaysBefore) : L10n.t("已关闭", "Off"),
                systemImage: "bell"
            )
            if subscription.currencyCode != baseCurrency {
                Rectangle().fill(Theme.hairline).frame(height: 0.5).padding(.leading, 40)
                InfoRow(
                    title: L10n.t("约合\(CurrencyConverter.name(for: baseCurrency))", "About in \(baseCurrency)"),
                    value: "\(Money.format(subscription.convertedPrice(in: baseCurrency), code: baseCurrency))\(subscription.cycle.suffix)",
                    systemImage: "arrow.left.arrow.right"
                )
            }
            if let url = subscription.url {
                Rectangle().fill(Theme.hairline).frame(height: 0.5).padding(.leading, 40)
                Button {
                    openURL(url)
                } label: {
                    InfoRow(title: L10n.t("管理订阅", "Manage"), value: url.host() ?? url.absoluteString, systemImage: "safari", showsChevron: true)
                }
                .buttonStyle(.plain)
            }
        }
        .padding(.horizontal, Theme.Space.l)
        .padding(.vertical, Theme.Space.xs)
        .card(padding: 0)
    }

    private var notesCard: some View {
        VStack(alignment: .leading, spacing: 8) {
            Text(L10n.t("备注", "Notes"))
                .font(.headline)
            Text(subscription.notes)
                .font(.subheadline)
                .foregroundStyle(.secondary)
                .lineSpacing(3)
        }
        .card(padding: Theme.Space.xl)
    }

    private var actions: some View {
        VStack(spacing: Theme.Space.s) {
            Button {
                withAnimation(Theme.Motion.calm) { subscription.isPaused.toggle() }
            } label: {
                Text(subscription.isPaused ? L10n.t("恢复订阅", "Resume") : L10n.t("暂停订阅", "Pause"))
                    .font(.body.weight(.medium))
                    .frame(maxWidth: .infinity)
                    .frame(height: 52)
                    .background(Theme.surface, in: Capsule())
            }
            .buttonStyle(PressableStyle())
            Button(role: .destructive) {
                isConfirmingDelete = true
            } label: {
                Text(L10n.t("删除订阅", "Delete"))
                    .font(.body)
                    .foregroundStyle(Tone.urgent)
                    .frame(maxWidth: .infinity)
                    .frame(height: 48)
                    .contentShape(Capsule())
            }
            .buttonStyle(PressableStyle())
        }
        .foregroundStyle(.tint)
    }
}

private struct FactCell: View {
    let title: String
    let value: String
    let detail: String

    var body: some View {
        VStack(alignment: .leading, spacing: Theme.Space.xs) {
            Text(title)
                .font(.caption)
                .foregroundStyle(.secondary)
            Text(value)
                .font(.title3.weight(.medium))
                .monospacedDigit()
                .lineLimit(1)
                .minimumScaleFactor(0.6)
            Text(detail)
                .font(.caption)
                .foregroundStyle(.secondary)
                .lineLimit(1)
        }
        .frame(maxWidth: .infinity, alignment: .leading)
        .padding(Theme.Space.l)
        .accessibilityElement(children: .combine)
    }
}

private struct InfoRow: View {
    let title: String
    let value: String
    let systemImage: String
    var showsChevron = false

    var body: some View {
        HStack(spacing: 12) {
            Image(systemName: systemImage)
                .font(.subheadline)
                .foregroundStyle(.secondary)
                .frame(width: 28)
            Text(title)
                .font(.subheadline)
            Spacer()
            Text(value)
                .font(.subheadline)
                .foregroundStyle(.secondary)
                .lineLimit(1)
            if showsChevron {
                Image(systemName: "arrow.up.right")
                    .font(.caption.weight(.semibold))
                    .foregroundStyle(.tertiary)
            }
        }
        .padding(.vertical, 14)
        .contentShape(Rectangle())
    }
}
