import SwiftData
import SwiftUI

enum HomeMode: String, CaseIterable, Identifiable {
    case near, year, all

    var id: String { rawValue }

    var title: String {
        switch self {
        case .near: L10n.t("近期", "Soon")
        case .year: L10n.t("全年", "Year")
        case .all: L10n.t("全部", "All")
        }
    }
}

enum Route: Hashable {
    case detail(Subscription, source: String)
    case month(Date)
}

/// The whole app is one river. The three modes are three distances to look at it from.
struct RiverHome: View {
    static let maxWidth: CGFloat = 520

    @Binding var mode: HomeMode
    /// True once the water has arrived; kept outside so a theme change doesn't replay it.
    @Binding var hasArrived: Bool
    let openSettings: () -> Void

    @Environment(\.modelContext) private var context
    @Environment(\.accessibilityReduceMotion) private var reduceMotion
    @Environment(ExchangeRateStore.self) private var rates
    @Query private var subscriptions: [Subscription]
    @AppStorage(AppSettings.baseCurrencyKey) private var baseCurrency = AppSettings.defaultCurrency
    @AppStorage("allSort") private var sortRaw = AllSort.category.rawValue
    @ScaledMetric(relativeTo: .callout) private var textScale: CGFloat = 1
    @Namespace private var namespace

    @State private var path: [Route] = []
    @State private var yearPage = 0
    @State private var searchText = ""
    @State private var isAdding = false
    @State private var pendingDeletion: Subscription?
    @FocusState private var isSearching: Bool
    #if DEBUG
    @State private var debugSheet: DebugScreen?
    #endif

    private var active: [Subscription] { subscriptions.filter { !$0.isPaused } }
    private var monthlyTotal: Double { active.reduce(0) { $0 + $1.monthlyCost(in: baseCurrency) } }
    private var scale: CGFloat { min(max(textScale, 1), 1.3) }

    var body: some View {
        let _ = rates.revision
        NavigationStack(path: $path) {
            GeometryReader { proxy in
                river(in: proxy.size)
            }
            .dynamicTypeSize(...DynamicTypeSize.xxLarge)
            .background(Theme.page.ignoresSafeArea())
            .toolbar(.hidden, for: .navigationBar)
            .navigationDestination(for: Route.self) { route in
                switch route {
                case let .detail(subscription, source):
                    SubscriptionDetailView(subscription: subscription)
                        .zoomDestination(id: source, in: namespace)
                case let .month(month):
                    MonthView(month: month, namespace: namespace)
                }
            }
        }
        .sensoryFeedback(.selection, trigger: mode)
        .sheet(isPresented: $isAdding) { AddSubscriptionFlow() }
        .confirmationDialog(
            L10n.t("删除“\(pendingDeletion?.name ?? "")”？", "Delete “\(pendingDeletion?.name ?? "")”?"),
            isPresented: Binding(get: { pendingDeletion != nil }, set: { if !$0 { pendingDeletion = nil } }),
            titleVisibility: .visible
        ) {
            Button(L10n.t("删除", "Delete"), role: .destructive) {
                if let pendingDeletion {
                    withAnimation(Theme.Motion.calm) { context.delete(pendingDeletion) }
                }
                pendingDeletion = nil
            }
        } message: {
            Text(L10n.t("删除后无法恢复。如果只是暂时不用，可以选择暂停。", "This can't be undone. Pause it instead if you might use it again."))
        }
        .task { await arrive() }
        #if DEBUG
        .sheet(item: $debugSheet) { DebugSheet(name: $0.id, card: firstCard) { debugSheet = nil } }
        .task { await openDebugScreen() }
        #endif
    }

    // MARK: - River

    private struct Content {
        var near: FlowLayout?
        var year: YearLayout?
        var all: AllLayout?
        var caption = ""
        var amount = 0.0

        var stops: [RiverStop] { near?.stops ?? year?.stops ?? all?.stops ?? [] }
        var height: CGFloat { near?.height ?? year?.height ?? all?.height ?? 0 }
    }

    private func content(width: CGFloat) -> Content {
        var content = Content()
        switch mode {
        case .near:
            let near = Charges.near(subscriptions)
            content.near = FlowLayout(near: near, later: Charges.later(subscriptions), width: width, scale: scale)
            content.amount = Charges.total(near, in: baseCurrency)
            content.caption = L10n.t("接下来 \(Charges.nearDays) 天，\(near.count) 笔", "Next \(Charges.nearDays) days, \(near.count) payments")
        case .year:
            let year = YearLayout(subscriptions: subscriptions, page: yearPage, currency: baseCurrency, width: width, scale: scale)
            content.year = year
            content.amount = year.total
            content.caption = yearCaption(year)
        case .all:
            content.all = AllLayout(subscriptions: subscriptions, sort: AllSort(rawValue: sortRaw) ?? .category, search: searchText, currency: baseCurrency, scale: scale)
            content.amount = monthlyTotal
            content.caption = L10n.t("平均每月，\(active.count) 个订阅", "Monthly average, \(active.count) subscriptions")
        }
        return content
    }

    private func yearCaption(_ year: YearLayout) -> String {
        if yearPage == 0 { return L10n.t("未来 12 个月", "Next 12 months") }
        if yearPage == -1 { return L10n.t("过去 12 个月", "Past 12 months") }
        guard let first = year.rows.first?.month, let last = year.rows.last?.month else { return "" }
        return "\(DateText.yearMonth(first)) – \(DateText.yearMonth(last))"
    }

    @ViewBuilder
    private func river(in size: CGSize) -> some View {
        let width = min(size.width, Self.maxWidth)
        if subscriptions.isEmpty {
            emptyState(size: size, width: width)
        } else {
            let content = self.content(width: width)
            // Water keeps running past the last payment, under the controls and off the screen.
            let tail = max(280, size.height - content.height + 160)
            let profile = RiverProfile(stops: content.stops, height: content.height + tail)
            ScrollViewReader { scroller in
                ScrollView {
                    VStack(spacing: 0) {
                        if mode == .all { searchBar.transition(.opacity) }
                        ZStack(alignment: .top) {
                            ZStack(alignment: .top) {
                                if let all = content.all {
                                    AllStreams(layout: all, height: profile.height).transition(.opacity)
                                }
                                RiverWater(profile: profile, progress: hasArrived ? 1 : 0)
                            }
                            .frame(height: content.height, alignment: .top)
                            rows(content, width: width)
                                .opacity(hasArrived ? 1 : 0)
                        }
                        if mode == .all && searchText.isEmpty { currencySplit.transition(.opacity) }
                    }
                    .frame(width: width)
                    .frame(maxWidth: .infinity)
                    .id("top")
                }
                .screenshotAnchor()
                .scrollDismissesKeyboard(.immediately)
                .onChange(of: mode) { withAnimation(Theme.Motion.calm) { scroller.scrollTo("top", anchor: .top) } }
                .onChange(of: yearPage) { withAnimation(Theme.Motion.calm) { scroller.scrollTo("top", anchor: .top) } }
            }
            .simultaneousGesture(pinch)
            .safeAreaInset(edge: .top, spacing: 0) { header(content, width: width) }
            .safeAreaInset(edge: .bottom, spacing: 0) { if !isSearching { controls(width: width) } }
            .animation(Theme.Motion.calm, value: profile)
        }
    }

    @ViewBuilder
    private func rows(_ content: Content, width: CGFloat) -> some View {
        if let near = content.near {
            FlowRows(layout: near, width: width, namespace: namespace, sourcePrefix: "near-")
                .transition(.opacity)
        } else if let year = content.year {
            YearRows(layout: year, currency: baseCurrency, width: width)
                .id(yearPage)
                .transition(.opacity)
        } else if let all = content.all {
            AllRows(layout: all, currency: baseCurrency, width: width, namespace: namespace) { subscription in
                withAnimation(Theme.Motion.calm) { subscription.isPaused.toggle() }
            } onDelete: {
                pendingDeletion = $0
            }
            .overlay(alignment: .top) {
                if all.isEmpty {
                    ContentUnavailableView.search(text: searchText).padding(.top, 60)
                }
            }
            .transition(.opacity)
        }
    }

    /// Pinch in to see the whole year, spread to come back to the next few weeks.
    private var pinch: some Gesture {
        MagnifyGesture()
            .onEnded { value in
                withAnimation(Theme.Motion.calm) {
                    if value.magnification < 0.8, mode == .near { mode = .year }
                    if value.magnification > 1.25, mode == .year { mode = .near }
                }
            }
    }

    // MARK: - Header

    private func header(_ content: Content, width: CGFloat) -> some View {
        VStack(alignment: .leading, spacing: 0) {
            HStack(spacing: 0) {
                Text(content.caption)
                    .font(.subheadline)
                    .foregroundStyle(.secondary)
                    .lineLimit(1)
                    .contentTransition(.opacity)
                Spacer(minLength: Theme.Space.s)
                currencyMenu
                Button(action: openSettings) {
                    Image(systemName: "gearshape")
                        .font(.body)
                        .frame(width: 44, height: 40)
                        .contentShape(Rectangle())
                }
                .accessibilityLabel(L10n.t("设置", "Settings"))
                .padding(.trailing, -12)
            }
            .foregroundStyle(.secondary)
            HStack(spacing: 0) {
                AmountText(amount: content.amount, code: baseCurrency, size: 42)
                Spacer(minLength: Theme.Space.s)
                if mode == .year { yearStepper }
            }
        }
        .padding(.horizontal, 24)
        .padding(.top, 2)
        .padding(.bottom, 4)
        .frame(width: width)
        .frame(maxWidth: .infinity)
        .background(Theme.page.ignoresSafeArea(edges: .top))
        .overlay(alignment: .bottom) {
            LinearGradient(colors: [Theme.page, Theme.page.opacity(0)], startPoint: .top, endPoint: .bottom)
                .frame(height: 26)
                .offset(y: 26)
                .allowsHitTesting(false)
        }
    }

    private var currencyMenu: some View {
        Menu {
            Picker(L10n.t("统计币种", "Display currency"), selection: $baseCurrency) {
                ForEach(CurrencyCatalog.currencies) { currency in
                    Text("\(currency.code) · \(currency.name)").tag(currency.code)
                }
            }
        } label: {
            Text(baseCurrency)
                .font(.subheadline)
                .frame(minWidth: 44, minHeight: 40)
                .contentShape(Rectangle())
        }
        .foregroundStyle(.secondary)
        .accessibilityLabel(L10n.t("统计币种 \(baseCurrency)", "Display currency \(baseCurrency)"))
    }

    private var yearStepper: some View {
        HStack(spacing: 0) {
            stepButton("chevron.left", label: L10n.t("往前 12 个月", "Previous 12 months"), by: -1)
            stepButton("chevron.right", label: L10n.t("往后 12 个月", "Next 12 months"), by: 1)
        }
        .padding(.trailing, -12)
        .transition(.opacity)
    }

    private func stepButton(_ symbol: String, label: String, by step: Int) -> some View {
        Button {
            withAnimation(Theme.Motion.calm) { yearPage += step }
        } label: {
            Image(systemName: symbol)
                .font(.body.weight(.medium))
                .frame(width: 44, height: 44)
                .contentShape(Rectangle())
        }
        .foregroundStyle(.primary)
        .accessibilityLabel(label)
    }

    // MARK: - Controls

    private func controls(width: CGFloat) -> some View {
        HStack {
            ModeSwitch(mode: $mode)
            Spacer()
            Button {
                isAdding = true
            } label: {
                Image(systemName: "plus")
                    .font(.title2.weight(.regular))
                    .foregroundStyle(Theme.page)
                    .frame(width: 56, height: 56)
                    .background(Theme.button, in: Circle())
            }
            .buttonStyle(PressableStyle())
            .accessibilityLabel(L10n.t("添加订阅", "Add subscription"))
        }
        .padding(.horizontal, 24)
        .padding(.vertical, Theme.Space.s)
        .frame(width: width)
        .frame(maxWidth: .infinity)
    }

    private var searchBar: some View {
        HStack(spacing: Theme.Space.s) {
            HStack(spacing: Theme.Space.s) {
                Image(systemName: "magnifyingglass").foregroundStyle(.secondary)
                TextField(L10n.t("搜索订阅", "Search"), text: $searchText)
                    .focused($isSearching)
                    .autocorrectionDisabled()
                    .submitLabel(.search)
                if !searchText.isEmpty {
                    Button {
                        searchText = ""
                    } label: {
                        Image(systemName: "xmark.circle.fill").foregroundStyle(.secondary)
                    }
                    .accessibilityLabel(L10n.t("清除", "Clear"))
                }
            }
            .padding(.horizontal, 14)
            .frame(height: 44)
            .background(Theme.canvas, in: Capsule())
            Menu {
                Picker(L10n.t("排序方式", "Sort by"), selection: $sortRaw) {
                    ForEach(AllSort.allCases) { Text($0.title).tag($0.rawValue) }
                }
            } label: {
                Image(systemName: "arrow.up.arrow.down")
                    .frame(width: 44, height: 44)
                    .background(Theme.canvas, in: Circle())
            }
            .foregroundStyle(.primary)
            .accessibilityLabel(L10n.t("排序", "Sort"))
        }
        .padding(.horizontal, 24)
        .padding(.top, Theme.Space.l)
        .padding(.bottom, Theme.Space.m)
    }

    /// Only worth showing to someone who really pays in more than one currency.
    @ViewBuilder
    private var currencySplit: some View {
        let groups = Dictionary(grouping: active, by: \.currencyCode)
            .map { (code: String, items: [Subscription]) -> (code: String, count: Int, amount: Double) in
                (code: code, count: items.count, amount: items.reduce(0.0) { $0 + $1.price * $1.cycle.monthlyFactor })
            }
            .sorted { $0.code < $1.code }
        if groups.count > 1 {
            VStack(alignment: .leading, spacing: Theme.Space.m) {
                Text(L10n.t("按扣费币种", "By billing currency")).font(.headline)
                ForEach(groups, id: \.code) { group in
                    HStack {
                        Text(CurrencyConverter.name(for: group.code))
                        Text(L10n.t("\(group.count) 个", "\(group.count)")).foregroundStyle(.secondary)
                        Spacer()
                        Text(L10n.t("每月 \(Money.format(group.amount, code: group.code))", "\(Money.format(group.amount, code: group.code)) / mo"))
                            .monospacedDigit()
                    }
                    .font(.subheadline)
                }
            }
            .padding(.leading, AllLayout.iconX - 20)
            .padding(.trailing, 24)
            .padding(.vertical, Theme.Space.xl)
        }
    }

    // MARK: - Empty

    private func emptyState(size: CGSize, width: CGFloat) -> some View {
        let center = width * 0.42
        let stops = [
            RiverStop(y: 0, half: 3, center: center),
            RiverStop(y: size.height * 0.3, half: 4, center: center - 10),
            RiverStop(y: size.height * 0.62, half: 5, center: center + 8),
            RiverStop(y: size.height + 100, half: 7, center: center),
        ]
        return ZStack(alignment: .topLeading) {
            RiverWater(profile: RiverProfile(stops: stops, height: size.height + 100), progress: hasArrived ? 1 : 0)
            VStack(alignment: .leading, spacing: Theme.Space.s) {
                Text(L10n.t("还没有订阅", "No subscriptions yet"))
                    .font(.title2.weight(.semibold))
                Text(L10n.t("添加第一个，它会出现在下次扣费的那一天。花得越多，河面越宽。", "Add one and it appears on the day it's next billed. The more it costs, the wider the river."))
                    .font(.subheadline)
                    .foregroundStyle(.secondary)
                    .fixedSize(horizontal: false, vertical: true)
                Button {
                    isAdding = true
                } label: {
                    Text(L10n.t("添加订阅", "Add subscription"))
                        .font(.callout.weight(.medium))
                        .foregroundStyle(Theme.page)
                        .padding(.horizontal, 22)
                        .frame(height: 50)
                        .background(Theme.button, in: Capsule())
                }
                .buttonStyle(PressableStyle())
                .padding(.top, Theme.Space.m)
            }
            .padding(.leading, center + 36)
            .padding(.trailing, 24)
            .padding(.top, size.height * 0.34)
            Button(action: openSettings) {
                Image(systemName: "gearshape")
                    .foregroundStyle(.secondary)
                    .frame(width: 44, height: 44)
                    .contentShape(Rectangle())
            }
            .accessibilityLabel(L10n.t("设置", "Settings"))
            .frame(maxWidth: .infinity, alignment: .trailing)
            .padding(.trailing, 14)
        }
        .frame(width: width, height: size.height, alignment: .topLeading)
        .frame(maxWidth: .infinity)
    }

    /// The one expressive moment: on a cold launch the water runs down the page.
    private func arrive() async {
        guard !hasArrived else { return }
        if SubKeeperApp.startsWithSplash { try? await Task.sleep(for: .milliseconds(950)) }
        withAnimation(reduceMotion ? .easeOut(duration: 0.2) : .easeInOut(duration: 1.1)) { hasArrived = true }
    }

    // MARK: - Debug

    #if DEBUG
    private var firstCard: Subscription? {
        active.filter { BrandLogo.cardImage(for: $0.icon) != nil }
            .min { ($0.nextPaymentDate() ?? .distantFuture) < ($1.nextPaymentDate() ?? .distantFuture) }
    }

    /// CI photographs deeper screens with `-openScreen add|detail|card|month|edit|new|icons|converter|theme`.
    private func openDebugScreen() async {
        try? await Task.sleep(for: .seconds(2))
        switch UserDefaults.standard.string(forKey: "openScreen") {
        case "add": isAdding = true
        case "detail": if let charge = Charges.near(subscriptions).first { path = [.detail(charge.subscription, source: "near-" + charge.id)] }
        case "card": if let firstCard { path = [.detail(firstCard, source: "debug")] }
        case "month": path = [.month(Calendar.current.startOfMonth(for: .now))]
        case "settings": openSettings()
        case let name? where !name.isEmpty: debugSheet = DebugScreen(id: name)
        default: break
        }
    }
    #endif
}

private struct ModeSwitch: View {
    @Binding var mode: HomeMode
    @Namespace private var selection

    var body: some View {
        HStack(spacing: 0) {
            ForEach(HomeMode.allCases) { item in
                Button {
                    withAnimation(Theme.Motion.calm) { mode = item }
                } label: {
                    Text(item.title)
                        .font(.callout.weight(.medium))
                        .foregroundStyle(mode == item ? Theme.page : Color.primary)
                        .padding(.horizontal, 18)
                        .frame(height: 46)
                        .background {
                            if mode == item {
                                Capsule().fill(Theme.button).matchedGeometryEffect(id: "selection", in: selection)
                            }
                        }
                        .contentShape(Capsule())
                }
                .buttonStyle(.plain)
                .accessibilityAddTraits(mode == item ? .isSelected : [])
            }
        }
        .padding(5)
        .floatingGlass(in: Capsule())
    }
}

#if DEBUG
private struct DebugScreen: Identifiable {
    let id: String
}

private struct DebugSheet: View {
    let name: String
    let card: Subscription?
    let close: () -> Void

    var body: some View {
        NavigationStack {
            switch name {
            case "edit": if let card { SubscriptionEditorView(editing: card, onFinish: close) }
            case "new":
                if let template = ServiceTemplate.all.last(where: { $0.category == .card && $0.currencyCode == "CNY" }) {
                    SubscriptionEditorView(draft: SubscriptionDraft(template: template), onFinish: close)
                }
            case "icons": IconPickerView(icon: .constant(IconPickerView.brandIcons[0]), colorHex: Theme.defaultAccentHex)
            default: CurrencyConverterView()
            }
        }
    }
}
#endif
