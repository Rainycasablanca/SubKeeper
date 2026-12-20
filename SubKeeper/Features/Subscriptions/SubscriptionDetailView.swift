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
            VStack(spacing: 20) {
                header
                statsGrid
                if !subscription.isPaused { upcomingCard }
                infoCard
                if !subscription.notes.isEmpty { notesCard }
                actions
            }
            .padding()
        }
        .background(Color(.systemGroupedBackground))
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

    private var header: some View {
        VStack(spacing: 12) {
            IconTile(icon: subscription.icon, colorHex: subscription.colorHex, size: 84)
                .saturation(subscription.isPaused ? 0 : 1)
            VStack(spacing: 6) {
                Text(subscription.name)
                    .font(.title2.weight(.bold))
                    .multilineTextAlignment(.center)
                HStack(spacing: 6) {
                    Badge(text: subscription.category.title, color: subscription.category.color, systemImage: subscription.category.symbol)
                    if subscription.isPaused {
                        Badge(text: L10n.t("已暂停", "Paused"), color: .gray, systemImage: "pause.fill")
                    } else if subscription.isTrialActive() {
                        Badge(text: L10n.t("试用中", "Trial"), color: .orange, systemImage: "hourglass")
                    }
                }
            }
            HStack(alignment: .firstTextBaseline, spacing: 2) {
                Text(Money.format(subscription.price, code: subscription.currencyCode))
                    .font(.system(size: 40, weight: .bold, design: .rounded))
                    .monospacedDigit()
                Text(subscription.cycle.suffix)
                    .font(.title3)
                    .foregroundStyle(.secondary)
            }
        }
        .frame(maxWidth: .infinity)
        .padding(.vertical, 24)
        .background {
            RoundedRectangle(cornerRadius: 28, style: .continuous)
                .fill(Color(.secondarySystemGroupedBackground))
                .overlay(alignment: .top) {
                    LinearGradient(colors: [subscription.color.opacity(0.22), .clear], startPoint: .top, endPoint: .bottom)
                        .frame(height: 140)
                        .clipShape(RoundedRectangle(cornerRadius: 28, style: .continuous))
                }
        }
    }

    private var statsGrid: some View {
        let next = subscription.nextPaymentDate()
        return LazyVGrid(columns: [GridItem(.flexible(), spacing: 12), GridItem(.flexible(), spacing: 12)], spacing: 12) {
            StatTile(
                title: subscription.isTrialActive() ? L10n.t("试用结束", "Trial ends") : L10n.t("下次扣费", "Next payment"),
                value: next.map(DateText.monthDay) ?? "—",
                detail: next.map { DateText.relative($0) } ?? L10n.t("已暂停", "Paused"),
                systemImage: "calendar",
                tint: .blue
            )
            StatTile(
                title: L10n.t("每月折合", "Per month"),
                value: Money.format(subscription.monthlyCost(in: baseCurrency), code: baseCurrency),
                detail: L10n.t("每年 \(Money.format(subscription.yearlyCost(in: baseCurrency), code: baseCurrency))", "\(Money.format(subscription.yearlyCost(in: baseCurrency), code: baseCurrency)) / year"),
                systemImage: "chart.bar.fill",
                tint: .purple
            )
            StatTile(
                title: L10n.t("累计已付", "Paid so far"),
                value: Money.format(subscription.totalSpent(), code: subscription.currencyCode),
                detail: L10n.t("共 \(subscription.cycle.occurrenceCount(through: .now, anchor: subscription.startDate)) 期", "\(subscription.cycle.occurrenceCount(through: .now, anchor: subscription.startDate)) payments"),
                systemImage: "banknote.fill",
                tint: .green
            )
            StatTile(
                title: L10n.t("订阅时长", "Subscribed"),
                value: durationText,
                detail: L10n.t("始于 ", "Since ") + subscription.startDate.formatted(.dateTime.year().month(.defaultDigits).locale(L10n.locale)),
                systemImage: "clock.fill",
                tint: .orange
            )
        }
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
        VStack(alignment: .leading, spacing: 12) {
            Text(L10n.t("接下来的扣费", "Upcoming payments"))
                .font(.headline)
            ForEach(Array(subscription.upcomingPayments(count: 5).enumerated()), id: \.offset) { index, date in
                HStack {
                    Circle()
                        .fill(index == 0 ? subscription.color : Color(.tertiaryLabel))
                        .frame(width: 8, height: 8)
                    Text(DateText.full(date))
                        .font(.subheadline)
                    Spacer()
                    Text(Money.format(subscription.price, code: subscription.currencyCode))
                        .font(.subheadline.weight(.semibold))
                        .monospacedDigit()
                        .foregroundStyle(index == 0 ? .primary : .secondary)
                }
            }
        }
        .card()
    }

    private var infoCard: some View {
        VStack(spacing: 0) {
            InfoRow(title: L10n.t("账单周期", "Billing cycle"), value: subscription.cycle.title, systemImage: "arrow.triangle.2.circlepath")
            Divider().padding(.leading, 40)
            InfoRow(title: L10n.t("付款方式", "Payment method"), value: subscription.paymentMethod.isEmpty ? L10n.t("未设置", "Not set") : subscription.paymentMethod, systemImage: "creditcard")
            Divider().padding(.leading, 40)
            InfoRow(
                title: L10n.t("扣费提醒", "Reminder"),
                value: subscription.reminderEnabled ? AppSettings.reminderDayTitle(subscription.reminderDaysBefore) : L10n.t("已关闭", "Off"),
                systemImage: "bell"
            )
            if subscription.currencyCode != baseCurrency {
                Divider().padding(.leading, 40)
                InfoRow(
                    title: L10n.t("约合\(CurrencyConverter.name(for: baseCurrency))", "About in \(baseCurrency)"),
                    value: "\(Money.format(subscription.convertedPrice(in: baseCurrency), code: baseCurrency))\(subscription.cycle.suffix)",
                    systemImage: "arrow.left.arrow.right"
                )
            }
            if let url = subscription.url {
                Divider().padding(.leading, 40)
                Button {
                    openURL(url)
                } label: {
                    InfoRow(title: L10n.t("管理订阅", "Manage"), value: url.host() ?? url.absoluteString, systemImage: "safari", showsChevron: true)
                }
                .buttonStyle(.plain)
            }
        }
        .card(padding: 14)
    }

    private var notesCard: some View {
        VStack(alignment: .leading, spacing: 8) {
            Label(L10n.t("备注", "Notes"), systemImage: "note.text")
                .font(.headline)
            Text(subscription.notes)
                .font(.subheadline)
                .foregroundStyle(.secondary)
        }
        .card()
    }

    private var actions: some View {
        VStack(spacing: 12) {
            Button {
                withAnimation { subscription.isPaused.toggle() }
            } label: {
                Label(subscription.isPaused ? L10n.t("恢复订阅", "Resume") : L10n.t("暂停订阅", "Pause"), systemImage: subscription.isPaused ? "play.fill" : "pause.fill")
                    .font(.body.weight(.semibold))
                    .frame(maxWidth: .infinity)
                    .padding(.vertical, 14)
                    .background(Color(.secondarySystemGroupedBackground), in: RoundedRectangle(cornerRadius: 16, style: .continuous))
            }
            Button(role: .destructive) {
                isConfirmingDelete = true
            } label: {
                Label(L10n.t("删除订阅", "Delete"), systemImage: "trash")
                    .font(.body.weight(.semibold))
                    .frame(maxWidth: .infinity)
                    .padding(.vertical, 14)
                    .background(Color.red.opacity(0.1), in: RoundedRectangle(cornerRadius: 16, style: .continuous))
            }
        }
        .buttonStyle(.plain)
        .foregroundStyle(.tint)
        .padding(.top, 4)
    }
}

private struct StatTile: View {
    let title: String
    let value: String
    let detail: String
    let systemImage: String
    let tint: Color

    var body: some View {
        VStack(alignment: .leading, spacing: 8) {
            Label(title, systemImage: systemImage)
                .font(.caption.weight(.medium))
                .foregroundStyle(tint)
            Text(value)
                .font(.title3.weight(.bold))
                .monospacedDigit()
                .lineLimit(1)
                .minimumScaleFactor(0.6)
            Text(detail)
                .font(.caption)
                .foregroundStyle(.secondary)
                .lineLimit(1)
        }
        .card(padding: 14)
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
        .padding(.vertical, 10)
        .contentShape(Rectangle())
    }
}
