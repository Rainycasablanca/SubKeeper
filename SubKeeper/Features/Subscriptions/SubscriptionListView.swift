import SwiftData
import SwiftUI

struct SubscriptionListView: View {
    enum SortOrder: String, CaseIterable, Identifiable {
        case nextPayment, price, name, recent

        var id: String { rawValue }

        var title: String {
            switch self {
            case .nextPayment: L10n.t("下次扣费", "Next payment")
            case .price: L10n.t("每月花费", "Monthly cost")
            case .name: L10n.t("名称", "Name")
            case .recent: L10n.t("最近添加", "Recently added")
            }
        }
    }

    @Environment(\.modelContext) private var context
    @Environment(ExchangeRateStore.self) private var rates
    @Query private var subscriptions: [Subscription]
    @AppStorage(AppSettings.baseCurrencyKey) private var baseCurrency = AppSettings.defaultCurrency
    @State private var searchText = ""
    @State private var categoryFilter: SubscriptionCategory?
    @State private var sortOrder: SortOrder = .nextPayment
    @State private var isAdding = false
    @State private var pendingDeletion: Subscription?

    private var usedCategories: [SubscriptionCategory] {
        let used = Set(subscriptions.map(\.category))
        return SubscriptionCategory.allCases.filter(used.contains)
    }

    private var filtered: [Subscription] {
        subscriptions
            .filter { categoryFilter == nil || $0.category == categoryFilter }
            .filter { searchText.isEmpty || $0.name.localizedCaseInsensitiveContains(searchText) || $0.notes.localizedCaseInsensitiveContains(searchText) }
            .sorted(by: comparator)
    }

    private func comparator(_ lhs: Subscription, _ rhs: Subscription) -> Bool {
        switch sortOrder {
        case .nextPayment:
            (lhs.nextPaymentDate() ?? .distantFuture) < (rhs.nextPaymentDate() ?? .distantFuture)
        case .price:
            lhs.monthlyCost(in: baseCurrency) > rhs.monthlyCost(in: baseCurrency)
        case .name:
            lhs.name.localizedStandardCompare(rhs.name) == .orderedAscending
        case .recent:
            lhs.createdAt > rhs.createdAt
        }
    }

    var body: some View {
        let _ = rates.revision
        NavigationStack {
            List {
                if usedCategories.count > 1 {
                    Section {
                        categoryChips
                    }
                    .listRowInsets(EdgeInsets())
                    .listRowBackground(Color.clear)
                }

                let active = filtered.filter { !$0.isPaused }
                let paused = filtered.filter(\.isPaused)

                if !active.isEmpty {
                    Section {
                        ForEach(active) { row(for: $0) }
                            .listRowBackground(Theme.surface)
                            .listRowSeparatorTint(Theme.hairline)
                    } header: {
                        sectionHeader(L10n.t("活跃中", "Active"), count: active.count, amount: active.reduce(0) { $0 + $1.monthlyCost(in: baseCurrency) })
                    }
                }
                if !paused.isEmpty {
                    Section {
                        ForEach(paused) { row(for: $0) }
                            .listRowBackground(Theme.surface)
                            .listRowSeparatorTint(Theme.hairline)
                    } header: {
                        sectionHeader(L10n.t("已暂停", "Paused"), count: paused.count, amount: nil)
                    }
                }
            }
            .listStyle(.insetGrouped)
            .scrollContentBackground(.hidden)
            .canvasBackground()
            .overlay {
                if subscriptions.isEmpty {
                    ContentUnavailableView {
                        Label(L10n.t("还没有订阅", "No subscriptions yet"), systemImage: "rectangle.stack.badge.plus")
                    } description: {
                        Text(L10n.t("点击右上角的 + 添加你的第一个订阅", "Tap + to add your first subscription"))
                    } actions: {
                        Button(L10n.t("添加订阅", "Add subscription")) { isAdding = true }
                            .buttonStyle(.borderedProminent)
                    }
                } else if filtered.isEmpty {
                    ContentUnavailableView.search(text: searchText)
                }
            }
            .searchable(text: $searchText, placement: .navigationBarDrawer(displayMode: .always), prompt: L10n.t("搜索订阅", "Search subscriptions"))
            .tint(Theme.accent)
            .navigationTitle(L10n.t("我的订阅", "Subscriptions"))
            .navigationDestination(for: Subscription.self) { SubscriptionDetailView(subscription: $0) }
            .toolbar {
                ToolbarItem(placement: .topBarLeading) {
                    Menu {
                        Picker(L10n.t("排序方式", "Sort by"), selection: $sortOrder) {
                            ForEach(SortOrder.allCases) { Text($0.title).tag($0) }
                        }
                    } label: {
                        Image(systemName: "arrow.up.arrow.down")
                    }
                    .accessibilityLabel(L10n.t("排序", "Sort"))
                }
                ToolbarItem(placement: .primaryAction) {
                    Button {
                        isAdding = true
                    } label: {
                        Image(systemName: "plus").fontWeight(.semibold)
                    }
                    .accessibilityLabel(L10n.t("添加订阅", "Add subscription"))
                }
            }
            .sheet(isPresented: $isAdding) {
                AddSubscriptionFlow()
            }
            .confirmationDialog(
                L10n.t("删除“\(pendingDeletion?.name ?? "")”？", "Delete “\(pendingDeletion?.name ?? "")”?"),
                isPresented: Binding(get: { pendingDeletion != nil }, set: { if !$0 { pendingDeletion = nil } }),
                titleVisibility: .visible
            ) {
                Button(L10n.t("删除", "Delete"), role: .destructive) {
                    if let pendingDeletion {
                        withAnimation { context.delete(pendingDeletion) }
                    }
                    pendingDeletion = nil
                }
            } message: {
                Text(L10n.t("删除后无法恢复。如果只是暂时不用，可以选择暂停。", "This can't be undone. Pause it instead if you might use it again."))
            }
        }
    }

    private var categoryChips: some View {
        ScrollView(.horizontal, showsIndicators: false) {
            HStack(spacing: 8) {
                FilterChip(title: L10n.t("全部", "All"), isSelected: categoryFilter == nil) {
                    categoryFilter = nil
                }
                ForEach(usedCategories) { category in
                    FilterChip(
                        title: category.title,
                        systemImage: category.symbol,
                        isSelected: categoryFilter == category
                    ) {
                        categoryFilter = categoryFilter == category ? nil : category
                    }
                }
            }
            .padding(.horizontal, 20)
            .padding(.vertical, 4)
        }
    }

    private func sectionHeader(_ title: String, count: Int, amount: Double?) -> some View {
        HStack {
            Text("\(title) · \(count)")
            Spacer()
            if let amount {
                Text(L10n.t("每月 \(Money.format(amount, code: baseCurrency))", "\(Money.format(amount, code: baseCurrency)) / month"))
                    .monospacedDigit()
            }
        }
    }

    private func row(for subscription: Subscription) -> some View {
        NavigationLink(value: subscription) {
            SubscriptionRow(subscription: subscription)
        }
        .swipeActions(edge: .trailing) {
            Button(role: .destructive) {
                pendingDeletion = subscription
            } label: {
                Label(L10n.t("删除", "Delete"), systemImage: "trash")
            }
            Button {
                withAnimation { subscription.isPaused.toggle() }
            } label: {
                Label(subscription.isPaused ? L10n.t("恢复", "Resume") : L10n.t("暂停", "Pause"), systemImage: subscription.isPaused ? "play.fill" : "pause.fill")
            }
            .tint(subscription.isPaused ? .green : .orange)
        }
    }
}

struct SubscriptionRow: View {
    let subscription: Subscription

    var body: some View {
        HStack(spacing: Theme.Space.l) {
            IconTile(icon: subscription.icon, colorHex: subscription.colorHex, size: 44)
                .saturation(subscription.isPaused ? 0 : 1)
                .opacity(subscription.isPaused ? 0.6 : 1)
            VStack(alignment: .leading, spacing: 4) {
                HStack(spacing: 6) {
                    Text(subscription.name)
                        .font(.body.weight(.medium))
                        .lineLimit(1)
                    if subscription.isTrialActive() {
                        Badge(text: L10n.t("试用", "Trial"), color: Tone.soon)
                    }
                }
                Group {
                    if let next = subscription.nextPaymentDate() {
                        Text("\(subscription.cycle.title) · \(DateText.monthDay(next))")
                    } else {
                        Text("\(subscription.cycle.title) · \(L10n.t("已暂停", "Paused"))")
                    }
                }
                .font(.caption)
                .foregroundStyle(.secondary)
            }
            Spacer(minLength: 8)
            VStack(alignment: .trailing, spacing: 4) {
                HStack(alignment: .firstTextBaseline, spacing: 1) {
                    Text(Money.format(subscription.price, code: subscription.currencyCode))
                        .font(.body.weight(.medium))
                        .monospacedDigit()
                    Text(subscription.cycle.suffix)
                        .font(.caption2)
                        .foregroundStyle(.secondary)
                }
                if let next = subscription.nextPaymentDate() {
                    DueLabel(date: next)
                }
            }
        }
        .padding(.vertical, 6)
    }
}
