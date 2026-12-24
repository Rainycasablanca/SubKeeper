import SwiftData
import SwiftUI
import UIKit

/// One screen with three pages, a glass bar below and everything that travels above them.
struct HomeView: View {
    static let maxWidth: CGFloat = 560

    @Binding var tab: HomeTab
    @State var isOpening: Bool
    let openSettings: () -> Void

    @Environment(\.modelContext) private var context
    @Environment(\.accessibilityReduceMotion) private var reduceMotion
    @Environment(ExchangeRateStore.self) private var rates
    @Environment(Deck.self) private var deck
    @Query private var subscriptions: [Subscription]
    @Namespace private var namespace

    @State private var detail: DetailRequest?
    @State private var isAdding = false
    @State private var pendingDeletion: Subscription?
    /// Kept while the question fades away and the subscription is already gone.
    @State private var pendingName = ""
    @State private var toast: IslandMessage?
    /// Where icons may fly: everything above the bar.
    @State private var stage: CGRect = .zero
    #if DEBUG
    @State private var debugSheet: DebugScreen?
    #endif

    var body: some View {
        let _ = rates.revision
        GeometryReader { proxy in
            ZStack(alignment: .bottom) {
                page(width: min(proxy.size.width, Self.maxWidth))
                if !subscriptions.isEmpty {
                    VStack(spacing: 0) {
                        Spacer(minLength: 0)
                        bar
                            // Sits as low as the system's own tab bar, inside the home indicator's margin.
                            .padding(.bottom, proxy.safeAreaInsets.bottom > 0 ? -10 : Theme.Space.m)
                            .modifier(Shift(y: deck.isRevealed ? 0 : 140))
                            .animation(Theme.Motion.pop, value: deck.isRevealed)
                    }
                    // Stays down when the keyboard comes up in front of it.
                    .ignoresSafeArea(.keyboard, edges: .bottom)
                }
            }
            .frame(width: proxy.size.width, height: proxy.size.height)
            .accessibilityHidden(detail != nil)
            .overlay { FlightLayer() }
            .overlay {
                if let detail {
                    DetailView(request: detail) { finishClosing(detail) }
                        .id(detail.id)
                }
            }
            .overlay {
                if isOpening {
                    // Not the state: the opening starts before that has its first value.
                    OpeningView(subscriptions: subscriptions, bounds: Self.stage(in: proxy.size), onReveal: reveal) { isOpening = false }
                }
            }
            .coordinateSpace(.named(Deck.space))
            .overlay(alignment: .top) { IslandToast(message: $toast, topInset: proxy.safeAreaInsets.top, width: proxy.size.width) }
            .onChange(of: proxy.size, initial: true) { _, size in stage = Self.stage(in: size) }
        }
        .background(Theme.page.ignoresSafeArea())
        .statusBarHidden(toast != nil)
        .sensoryFeedback(.selection, trigger: tab)
        .sensoryFeedback(.success, trigger: toast) { _, new in new != nil }
        .sensoryFeedback(.impact(weight: .light), trigger: deck.lifted) { _, new in new != nil }
        .sheet(isPresented: $isAdding) {
            AddSubscriptionFlow { added in didAdd(added) }
                .zoomDestination(id: "add", in: namespace)
        }
        .confirmationDialog(
            L10n.t("删除“\(pendingName)”？", "Delete “\(pendingName)”?"),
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
        .onAppear { if !isOpening { deck.isRevealed = true } }
        #if DEBUG
        .sheet(item: $debugSheet) { DebugSheet(name: $0.id, card: firstCard) { debugSheet = nil } }
        .task { await openDebugScreen() }
        #endif
    }

    private func reveal() { deck.isRevealed = true }

    private static func stage(in size: CGSize) -> CGRect {
        CGRect(x: 0, y: -20, width: size.width, height: size.height - 56)
    }

    // MARK: - Pages

    @ViewBuilder
    private func page(width: CGFloat) -> some View {
        if subscriptions.isEmpty {
            EmptyHome(openSettings: openSettings) { isAdding = true }
        } else {
            Group {
                switch tab {
                case .overview:
                    OverviewPage(subscriptions: subscriptions, width: width, openSettings: openSettings, open: open)
                case .calendar:
                    CalendarPage(subscriptions: subscriptions, width: width, open: open)
                case .subscriptions:
                    SubscriptionsPage(subscriptions: subscriptions, width: width, open: open, openCard: openCard) { subscription in
                        withAnimation(Theme.Motion.calm) { subscription.isPaused.toggle() }
                    } onDelete: { askToDelete($0) }
                }
            }
            .id(tab)
            .transition(Dissolve())
        }
    }

    /// The old page steps back out of focus. The new one brings in its own blocks, one by one.
    private struct Dissolve: Transition {
        func body(content: Content, phase: TransitionPhase) -> some View {
            content
                .opacity(phase == .didDisappear ? 0 : 1)
                .blur(radius: phase == .didDisappear ? 6 : 0)
                .scaleEffect(phase == .didDisappear ? 0.97 : 1)
        }
    }

    private func go(to next: HomeTab) {
        // Tapping the current page takes it back to its top, as everywhere on the phone.
        guard next != tab else { return deck.scrollToTop() }
        guard !reduceMotion else { return tab = next }
        let old = tab
        let origins = deck.prepare(from: old, to: next, subscriptions: subscriptions, bounds: stage)
        withAnimation(.easeIn(duration: 0.2)) { tab = next }
        Task {
            // One layout pass, so the new page knows where its icons are.
            await Theme.pause(0.034)
            deck.launch(origins, from: old, to: next, subscriptions: subscriptions, bounds: stage)
        }
    }

    /// The menu this was chosen from has to be gone before the question comes up. The two would get in each other's way.
    private func askToDelete(_ subscription: Subscription) {
        pendingName = subscription.name
        if UserDefaults.standard.bool(forKey: "askAtOnce") { return pendingDeletion = subscription }
        Task {
            await Theme.pause(0.45)
            pendingDeletion = subscription
        }
    }

    // MARK: - Detail

    private func open(_ subscription: Subscription, key: String) {
        guard detail == nil else { return }
        putKeyboardAway()
        detail = DetailRequest(subscription: subscription, sourceKey: key)
    }

    /// A card first slides up out of the wallet, then takes off from there.
    private func openCard(_ subscription: Subscription, turn: Double) {
        let key = Wallet.key(subscription.id)
        guard detail == nil, deck.lifted == nil else { return }
        guard !reduceMotion else { return open(subscription, key: key) }
        putKeyboardAway()
        withAnimation(Theme.Motion.rise) { deck.lifted = subscription.id }
        Task {
            await Theme.pause(Theme.Motion.riseTime)
            detail = DetailRequest(subscription: subscription, sourceKey: key, lift: Wallet.lift, turn: turn)
        }
    }

    /// Search results are opened while the search field still has the keyboard.
    private func putKeyboardAway() {
        UIApplication.shared.sendAction(#selector(UIResponder.resignFirstResponder), to: nil, from: nil, for: nil)
    }

    private func finishClosing(_ request: DetailRequest) {
        deck.hidden.remove(request.sourceKey)
        detail = nil
        withAnimation(Theme.Motion.flow) { deck.lifted = nil }
    }

    // MARK: - Adding

    /// An app shows up among the next payments. A credit card is put into the wallet, for its fee may be months away.
    private func didAdd(_ subscription: Subscription) {
        isAdding = false
        let isCard = !subscription.isPaused && BrandLogo.cardImage(for: subscription.icon) != nil
        let place: HomeTab = isCard ? .subscriptions : .overview
        if !isCard { deck.justAdded = subscription.id } else if !reduceMotion { deck.lifted = subscription.id }
        let price = Money.format(subscription.price, code: subscription.currencyCode)
        let message = IslandMessage(icon: subscription.icon, colorHex: subscription.colorHex,
                                    title: L10n.t("已添加，\(price)", "Added, \(price)"), text: subscription.name)
        Task {
            await Theme.pause(0.42)
            if tab == place { deck.scrollToTop() } else { withAnimation(.easeIn(duration: 0.2)) { tab = place } }
            if deck.lifted == subscription.id {
                // It hovers above the others for a moment, then slips in. Only after that comes the confirmation.
                await Theme.pause(0.8)
                withAnimation(Theme.Motion.flow) { deck.lifted = nil }
                await Theme.pause(0.3)
            }
            toast = message
            await Theme.pause(2)
            if deck.justAdded == subscription.id { deck.justAdded = nil }
        }
    }

    // MARK: - Bar

    private var bar: some View {
        HStack {
            TabStrip(tab: tab) { go(to: $0) }
            Spacer(minLength: Theme.Space.m)
            Button { isAdding = true } label: {
                Image(systemName: "plus")
                    .font(.title2)
                    .foregroundStyle(.primary)
                    .frame(width: 62, height: 62)
                    .contentShape(Circle())
                    .floatingGlass(in: Circle())
            }
            .buttonStyle(PressableStyle())
            .zoomSource(id: "add", in: namespace, radius: 31)
            .accessibilityLabel(L10n.t("添加订阅", "Add subscription"))
        }
        .padding(.horizontal, 20)
        .frame(maxWidth: Self.maxWidth)
        .frame(maxWidth: .infinity)
        .dynamicTypeSize(.large)
        .background(alignment: .bottom) {
            LinearGradient(colors: [Theme.page.opacity(0), Theme.page.opacity(0.94)], startPoint: .top, endPoint: .bottom)
                .frame(height: 130)
                .offset(y: 40)
                .allowsHitTesting(false)
        }
    }

    // MARK: - Debug

    #if DEBUG
    private var firstCard: Subscription? {
        subscriptions.filter { !$0.isPaused && BrandLogo.cardImage(for: $0.icon) != nil }
            .min { ($0.nextPaymentDate() ?? .distantFuture) < ($1.nextPaymentDate() ?? .distantFuture) }
    }

    /// CI photographs deeper screens with `-openScreen add|detail|card|settings|edit|new|newapp|theme|icons|converter|demo`.
    private func openDebugScreen() async {
        await Theme.pause(2)
        switch UserDefaults.standard.string(forKey: "openScreen") {
        case "add": isAdding = true
        case "detail": if let first = Charges.near(subscriptions).first?.subscription { open(first, key: tab.key(first.id)) }
        case "card": if let firstCard { open(firstCard, key: tab.key(firstCard.id)) }
        case "settings": openSettings()
        case "demo": await demo()
        case let name? where !name.isEmpty: debugSheet = DebugScreen(id: name)
        default: break
        }
        // Tells the screenshot script that this screen is up.
        await Theme.pause(2.5)
        try? Data().write(to: FileManager.default.temporaryDirectory.appending(path: "ready"))
    }

    /// Walks through every journey an icon can make, for the CI video.
    private func demo() async {
        await Theme.pause(1.2)
        if let first = Charges.near(subscriptions).first?.subscription { open(first, key: HomeTab.overview.key(first.id)) }
        await Theme.pause(1.8)
        NotificationCenter.default.post(name: DetailView.closeForDemo, object: "pull")
        await Theme.pause(1.6)
        go(to: .calendar)
        await Theme.pause(1.4)
        NotificationCenter.default.post(name: CalendarPage.turnForDemo, object: nil)
        await Theme.pause(1.6)
        go(to: .subscriptions)
        await Theme.pause(1.4)
        if let firstCard { openCard(firstCard, turn: Wallet.turn(0, of: 2)) }
        await Theme.pause(2)
        NotificationCenter.default.post(name: DetailView.closeForDemo, object: "tap")
        await Theme.pause(1)
        NotificationCenter.default.post(name: DetailView.closeForDemo, object: nil)
        await Theme.pause(1.4)
        go(to: .overview)
        await Theme.pause(1.6)
        if let template = ServiceTemplate.all.first(where: { $0.icon == "card:chase-reserve" }) {
            let added = SubscriptionDraft(template: template).makeSubscription()
            added.startDate = Calendar.current.date(byAdding: .day, value: 120, to: .now) ?? .now
            context.insert(added)
            didAdd(added)
        }
        // The card slips in, the confirmation comes and goes.
        await Theme.pause(4.6)
    }
    #endif
}

// MARK: - Tab strip

/// The capsule can be tapped or dragged. The selection follows the finger and stretches as it travels.
private struct TabStrip: View {
    let tab: HomeTab
    let select: (HomeTab) -> Void

    private static let item = CGSize(width: 84, height: 54)
    /// Gesture state, so that it also lets go when the system interrupts the finger.
    @GestureState private var drag: CGFloat?

    private var rest: CGFloat { CGFloat(tab.rawValue) * Self.item.width }
    private var highlighted: HomeTab {
        guard let drag else { return tab }
        return HomeTab(rawValue: Int((drag / Self.item.width).rounded())) ?? tab
    }

    var body: some View {
        HStack(spacing: 0) {
            ForEach(HomeTab.allCases) { item in
                // Two copies trade places. Recoloring a single symbol makes it vanish for a moment.
                ZStack {
                    label(item).foregroundStyle(Color.primary).opacity(item == highlighted ? 0 : 1)
                    label(item).foregroundStyle(Theme.accent).opacity(item == highlighted ? 1 : 0)
                }
                .animation(.easeOut(duration: 0.2), value: highlighted)
                .frame(width: Self.item.width, height: Self.item.height)
                .contentShape(Rectangle())
                .accessibilityElement(children: .ignore)
                .accessibilityLabel(item.title)
                .accessibilityAddTraits(item == tab ? [.isButton, .isSelected] : .isButton)
                .accessibilityAction { select(item) }
            }
        }
        .background(alignment: .leading) {
            Capsule()
                .fill(Color.primary.opacity(0.085))
                .frame(width: Self.item.width, height: Self.item.height)
                .keyframeAnimator(initialValue: CGFloat(0), trigger: tab) { content, stretch in
                    content.scaleEffect(x: 1 + stretch * 0.22, y: 1 - stretch * 0.13)
                } keyframes: { _ in
                    KeyframeTrack(\.self) {
                        CubicKeyframe(1, duration: 0.12)
                        SpringKeyframe(0, duration: 0.5, spring: .init(response: 0.4, dampingRatio: 0.7))
                    }
                }
                .scaleEffect(drag == nil ? 1 : 1.1)
                .offset(x: drag ?? rest)
                .animation(Theme.Motion.selection, value: drag)
                .animation(Theme.Motion.selection, value: tab)
        }
        .padding(4)
        .floatingGlass(in: Capsule())
        .contentShape(Capsule())
        .gesture(
            DragGesture(minimumDistance: 0)
                .updating($drag) { value, drag, _ in drag = position(of: value.location.x) }
                .onEnded { value in
                    let target = HomeTab(rawValue: Int((position(of: value.location.x) / Self.item.width).rounded())) ?? tab
                    // Letting go well above or below the bar means "never mind".
                    if (-60...130).contains(value.location.y) { select(target) }
                }
        )
    }

    private func label(_ item: HomeTab) -> some View {
        VStack(spacing: 3) {
            Image(systemName: item.symbol).font(.system(size: 20, weight: .semibold)).frame(height: 24)
            Text(item.title).font(.system(size: 11, weight: .semibold)).lineLimit(1).minimumScaleFactor(0.7)
        }
    }

    private func position(of x: CGFloat) -> CGFloat {
        min(max(x - 4 - Self.item.width / 2, 0), Self.item.width * CGFloat(HomeTab.allCases.count - 1))
    }
}

// MARK: - Empty

private struct EmptyHome: View {
    let openSettings: () -> Void
    let add: () -> Void

    var body: some View {
        VStack(spacing: 0) {
            HStack {
                Spacer()
                CircleButton(symbol: "gearshape", label: L10n.t("设置", "Settings"), action: openSettings)
            }
            // Exactly where it sits once there is something to show.
            .padding(.horizontal, -4)
            .padding(.top, 5)
            Spacer(minLength: 0)
            LogoCloud().frame(height: 380)
            Text(L10n.t("所有订阅，一眼看清", "Every subscription, at a glance"))
                .font(.title.weight(.semibold))
                .multilineTextAlignment(.center)
                .entrance(2)
            Text(L10n.t("添加第一个，看看这个月还要付多少。", "Add your first one to see what's still due this month."))
                .font(.body)
                .foregroundStyle(Theme.secondary)
                .multilineTextAlignment(.center)
                .padding(.top, Theme.Space.s)
                .entrance(3)
            Spacer(minLength: Theme.Space.l)
            PrimaryButton(title: L10n.t("添加订阅", "Add subscription"), action: add)
                .entrance(4)
        }
        .padding(.horizontal, 24)
        .padding(.bottom, Theme.Space.s)
        .frame(maxWidth: HomeView.maxWidth)
        .frame(maxWidth: .infinity, maxHeight: .infinity)
    }
}

/// Well-known logos burst out of the middle and stay afloat. Tilting the phone moves the near ones more than the far ones.
private struct LogoCloud: View {
    private struct Logo {
        let icon: String
        let angle: Double
        let radius: Double
        let size: CGFloat
    }

    private static let logos: [Logo] = [
        Logo(icon: "logo:netflix", angle: 0.5, radius: 74, size: 76), Logo(icon: "logo:icloud", angle: 2.1, radius: 74, size: 76),
        Logo(icon: "logo:spotify", angle: 3.7, radius: 74, size: 76), Logo(icon: "logo:chatgpt", angle: 5.3, radius: 74, size: 76),
        Logo(icon: "logo:youtube", angle: 0, radius: 156, size: 54), Logo(icon: "logo:disneyplus", angle: 1.05, radius: 156, size: 54),
        Logo(icon: "logo:bilibili", angle: 2.1, radius: 156, size: 54), Logo(icon: "logo:applemusic", angle: 3.15, radius: 156, size: 54),
        Logo(icon: "logo:notion", angle: 4.2, radius: 156, size: 54), Logo(icon: "logo:claude", angle: 5.25, radius: 156, size: 54),
    ]

    @Environment(Deck.self) private var deck
    @Environment(\.accessibilityReduceMotion) private var reduceMotion
    @State private var hasAppeared = false
    @State private var tilt = TiltSource()

    var body: some View {
        TimelineView(.animation(minimumInterval: 1.0 / 60, paused: reduceMotion)) { timeline in
            let lean = tilt.lean(at: timeline.date, swaysWithoutSensor: false)
            let time = timeline.date.timeIntervalSinceReferenceDate
            ZStack {
                ForEach(Self.logos.indices, id: \.self) { index in
                    let depth = Double(Self.logos[index].size) / 76
                    let bob = reduceMotion ? 0 : sin(time * 0.9 + Double(index) * 1.7) * 4
                    logo(index).offset(x: CGFloat(lean.x * 1.3 * depth), y: CGFloat(bob + lean.y * 1.3 * depth))
                }
            }
        }
        .onAppear {
            hasAppeared = true
            if !reduceMotion { tilt.start() }
        }
        .onDisappear { tilt.stop() }
        .accessibilityHidden(true)
    }

    private func logo(_ index: Int) -> some View {
        let logo = Self.logos[index]
        let isOut = (hasAppeared && deck.isRevealed) || reduceMotion
        return IconTile(icon: logo.icon, colorHex: "#8E8E93", size: logo.size)
            .rotationEffect(.degrees(isOut ? 0 : -70))
            .scaleEffect(isOut ? 1 : 0.05)
            .blur(radius: isOut ? 0 : 12)
            .opacity(isOut ? 1 : 0)
            .offset(x: isOut ? CGFloat(cos(logo.angle) * logo.radius * 0.94) : 0, y: isOut ? CGFloat(sin(logo.angle) * logo.radius) : 0)
            .animation(.spring(response: 0.8, dampingFraction: 0.73).delay(Double(index) * 0.034), value: isOut)
    }
}

// MARK: - Debug screens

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
            case "edit": if let card { SubscriptionEditorView(editing: card) { _ in close() } }
            case "new":
                if let template = ServiceTemplate.all.last(where: { $0.category == .card && $0.currencyCode == "CNY" }) {
                    SubscriptionEditorView(draft: SubscriptionDraft(template: template)) { _ in close() }
                }
            case "newapp":
                if let template = ServiceTemplate.all.first {
                    SubscriptionEditorView(draft: SubscriptionDraft(template: template)) { _ in close() }
                }
            case "theme": ThemeColorView(themeHex: .constant(Theme.defaultAccentHex))
            case "icons": IconPickerView(icon: .constant(IconPickerView.brandIcons[0]), colorHex: Theme.defaultAccentHex)
            default: CurrencyConverterView()
            }
        }
    }
}
#endif
