import SwiftData
import SwiftUI

enum HomeMode: String, CaseIterable, Identifiable {
    case month, year, all

    var id: String { rawValue }

    var title: String {
        switch self {
        case .month: L10n.t("本月", "Month")
        case .year: L10n.t("全年", "Year")
        case .all: L10n.t("全部", "All")
        }
    }
}

enum Route: Hashable {
    case detail(Subscription, source: String)
}

/// The dial tells the time and the total, the river below it carries each payment, and the last page holds
/// the subscriptions themselves.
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
    /// Position on the year dial, 0 for January. Opens on next month: this one is already on the first page.
    @State private var selectedMonth = Calendar.current.component(.month, from: .now) % 12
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

    // MARK: - Pages

    @ViewBuilder
    private func river(in size: CGSize) -> some View {
        let width = min(size.width, Self.maxWidth)
        if subscriptions.isEmpty {
            emptyState(size: size, width: width)
        } else {
            ScrollViewReader { scroller in
                ScrollView {
                    Group {
                        if mode == .all {
                            allPage(width: width).transition(.opacity)
                        } else {
                            timePage(width: width, viewport: size.height).transition(.opacity)
                        }
                    }
                    .frame(width: width)
                    .frame(maxWidth: .infinity)
                    .id("top")
                }
                .screenshotAnchor()
                .scrollDismissesKeyboard(.immediately)
                .onChange(of: mode) { withAnimation(Theme.Motion.calm) { scroller.scrollTo("top", anchor: .top) } }
            }
            .simultaneousGesture(pinch)
            .safeAreaInset(edge: .top, spacing: 0) { header(width: width) }
            .safeAreaInset(edge: .bottom, spacing: 0) { if !isSearching { controls(width: width) } }
        }
    }

    /// Month and year share one dial and one river: turning the dial over changes what flows out of it.
    private func timePage(width: CGFloat, viewport: CGFloat) -> some View {
        let diameter = min(width * 0.76, 320)
        let isYear = mode == .year
        let plan = isYear ? YearPlan(subscriptions: subscriptions, page: yearPage, currency: baseCurrency) : nil
        let month = plan?.month(at: selectedMonth)
        let layout = isYear
            ? FlowLayout(near: month?.charges ?? [], width: width, lead: 58 * scale, scale: scale)
            : FlowLayout(near: Charges.near(subscriptions), later: Charges.later(subscriptions), width: width, scale: scale)
        // Water keeps running past the last payment, under the controls and off the screen.
        let tail = max(300, viewport - diameter - layout.height + 200)
        let profile = RiverProfile(stops: layout.stops, height: layout.height + tail)

        return VStack(spacing: 0) {
            DialFace(diameter: diameter) {
                if let plan {
                    YearDial(plan: plan, selection: $selectedMonth, currency: baseCurrency, diameter: diameter)
                        .transition(.opacity)
                } else {
                    MonthDial(charges: thisMonth, currency: baseCurrency, diameter: diameter, progress: hasArrived ? 1 : 0)
                        .transition(.opacity)
                }
            }
            .padding(.top, 14)
            .padding(.bottom, -FlowLayout.underDial)
            .zIndex(1)

            ZStack(alignment: .top) {
                RiverWater(profile: profile, progress: hasArrived ? 1 : 0)
                    .frame(height: layout.height, alignment: .top)
                if let month {
                    monthHeading(month)
                        .padding(.top, FlowLayout.underDial + 14)
                    if month.charges.isEmpty {
                        Text(L10n.t("这个月没有扣费", "Nothing due this month"))
                            .font(.callout)
                            .foregroundStyle(.secondary)
                            .padding(.leading, width * 0.585)
                            .frame(width: width, alignment: .leading)
                            .padding(.top, FlowLayout.underDial + 80)
                    }
                }
                FlowRows(
                    layout: layout, width: width, dateStyle: isYear ? .inMonth : .fromToday,
                    namespace: namespace, sourcePrefix: isYear ? "year-" : "near-"
                )
                .id(isYear ? "year-\(yearPage)-\(selectedMonth)" : "month")
                .transition(.opacity)
                .opacity(hasArrived ? 1 : 0)
            }
        }
        .animation(Theme.Motion.calm, value: profile)
    }

    private var thisMonth: [Charge] {
        Charges.charges(subscriptions, in: Calendar.current.monthInterval(containing: .now))
    }

    /// The chosen month and what it costs, one on each bank.
    private func monthHeading(_ month: YearPlan.Month) -> some View {
        HStack {
            Text(DateText.monthName(month.date))
                .contentTransition(.opacity)
            Spacer()
            Text(Money.format(month.total, code: baseCurrency))
                .monospacedDigit()
                .contentTransition(.numericText(value: month.total))
        }
        .font(.title3.weight(.semibold))
        .padding(.horizontal, 24)
        .accessibilityElement(children: .combine)
        .accessibilityAddTraits(.isHeader)
    }

    private func allPage(width: CGFloat) -> some View {
        let contents = AllContents(
            subscriptions: subscriptions, sort: AllSort(rawValue: sortRaw) ?? .category,
            search: searchText, currency: baseCurrency
        )
        return VStack(alignment: .leading, spacing: 0) {
            VStack(alignment: .leading, spacing: 0) {
                Text(L10n.t("平均每月", "Monthly average"))
                    .font(.subheadline)
                    .foregroundStyle(.secondary)
                AmountText(amount: monthlyTotal, code: baseCurrency, size: 42)
            }
            .padding(.horizontal, 24)
            .padding(.top, Theme.Space.s)
            .accessibilityElement(children: .combine)
            searchBar
            if contents.isEmpty {
                ContentUnavailableView.search(text: searchText).padding(.top, 40)
            }
            AllList(contents: contents, currency: baseCurrency, width: width, namespace: namespace) { subscription in
                withAnimation(Theme.Motion.calm) { subscription.isPaused.toggle() }
            } onDelete: {
                pendingDeletion = $0
            }
            if searchText.isEmpty { currencySplit }
        }
        .padding(.bottom, Theme.Space.xxl)
    }

    /// Pinch in to see the whole year, spread to come back to this month.
    private var pinch: some Gesture {
        MagnifyGesture()
            .onEnded { value in
                withAnimation(Theme.Motion.calm) {
                    if value.magnification < 0.8, mode == .month { mode = .year }
                    if value.magnification > 1.25, mode == .year { mode = .month }
                }
            }
    }

    // MARK: - Header

    private func header(width: CGFloat) -> some View {
        HStack(spacing: 0) {
            Text(title)
                .font(.title3.weight(.semibold))
                .lineLimit(1)
                .minimumScaleFactor(0.8)
                .contentTransition(.opacity)
                .accessibilityAddTraits(.isHeader)
            if mode == .year { yearStepper }
            Spacer(minLength: Theme.Space.s)
            currencyMenu
            Button(action: openSettings) {
                Image(systemName: "gearshape")
                    .font(.body)
                    .frame(width: 44, height: 44)
                    .contentShape(Rectangle())
            }
            .foregroundStyle(.secondary)
            .accessibilityLabel(L10n.t("设置", "Settings"))
            .padding(.trailing, -12)
        }
        .padding(.horizontal, 24)
        .frame(width: width)
        .frame(maxWidth: .infinity)
        .background(Theme.page.ignoresSafeArea(edges: .top))
        .overlay(alignment: .bottom) {
            LinearGradient(colors: [Theme.page, Theme.page.opacity(0)], startPoint: .top, endPoint: .bottom)
                .frame(height: 14)
                .offset(y: 14)
                .allowsHitTesting(false)
        }
    }

    private var title: String {
        switch mode {
        case .month: return DateText.monthName(.now)
        case .all: return L10n.t("\(active.count) 个订阅", "\(active.count) subscriptions")
        case .year:
            if yearPage == 0 { return L10n.t("未来 12 个月", "Next 12 months") }
            if yearPage == -1 { return L10n.t("过去 12 个月", "Past 12 months") }
            let calendar = Calendar.current
            let current = calendar.startOfMonth(for: .now)
            guard let first = calendar.date(byAdding: .month, value: yearPage * 12, to: current),
                  let last = calendar.date(byAdding: .month, value: 11, to: first) else { return "" }
            return "\(DateText.yearMonth(first)) – \(DateText.yearMonth(last))"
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
                .frame(minWidth: 44, minHeight: 44)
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
        .padding(.leading, Theme.Space.xs)
        .transition(.opacity)
    }

    private func stepButton(_ symbol: String, label: String, by step: Int) -> some View {
        Button {
            withAnimation(Theme.Motion.calm) { yearPage += step }
        } label: {
            Image(systemName: symbol)
                .font(.subheadline.weight(.semibold))
                .frame(width: 40, height: 44)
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
                    .foregroundStyle(Theme.buttonText)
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
        .background {
            // Text fades out before it reaches the buttons instead of running underneath them.
            LinearGradient(
                stops: [.init(color: Theme.page.opacity(0), location: 0), .init(color: Theme.page.opacity(0.92), location: 0.55), .init(color: Theme.page, location: 1)],
                startPoint: .top, endPoint: .bottom
            )
            .padding(.top, -36)
            .ignoresSafeArea(edges: .bottom)
            .allowsHitTesting(false)
        }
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
            .background(Theme.surface, in: Capsule())
            Menu {
                Picker(L10n.t("排序方式", "Sort by"), selection: $sortRaw) {
                    ForEach(AllSort.allCases) { Text($0.title).tag($0.rawValue) }
                }
            } label: {
                Image(systemName: "arrow.up.arrow.down")
                    .frame(width: 44, height: 44)
                    .background(Theme.surface, in: Circle())
            }
            .foregroundStyle(.primary)
            .accessibilityLabel(L10n.t("排序", "Sort"))
        }
        .padding(.horizontal, 24)
        .padding(.top, Theme.Space.l)
        .padding(.bottom, Theme.Space.xl)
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
            .padding(.horizontal, 24)
            .padding(.top, Theme.Space.xxl)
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
                        .foregroundStyle(Theme.buttonText)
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

    /// CI photographs deeper screens with `-openScreen add|detail|card|settings|edit|new|icons|converter|theme`.
    private func openDebugScreen() async {
        try? await Task.sleep(for: .seconds(2))
        switch UserDefaults.standard.string(forKey: "openScreen") {
        case "add": isAdding = true
        case "detail": if let charge = Charges.near(subscriptions).first { path = [.detail(charge.subscription, source: "near-" + charge.id)] }
        case "card": if let firstCard { path = [.detail(firstCard, source: "debug")] }
        case "settings": openSettings()
        case let name? where !name.isEmpty: debugSheet = DebugScreen(id: name)
        default: break
        }
        // Tells the screenshot script that this screen is up.
        try? await Task.sleep(for: .seconds(2))
        try? Data().write(to: FileManager.default.temporaryDirectory.appending(path: "ready"))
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
                        .foregroundStyle(mode == item ? Theme.buttonText : Color.primary)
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
