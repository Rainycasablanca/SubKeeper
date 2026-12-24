import SwiftData
import SwiftUI

struct DetailRequest: Identifiable {
    let id = UUID()
    let subscription: Subscription
    /// The icon or card on the page below that this one grows out of.
    let sourceKey: String
    /// How far that card had already been pulled up, and how it was leaning.
    var lift: CGFloat = 0
    var turn: Double = 0
}

/// One subscription up close. The icon or card flies in from where it was tapped, and back again.
struct DetailView: View {
    let request: DetailRequest
    let onClosed: () -> Void
    @Bindable private var subscription: Subscription

    @Environment(\.modelContext) private var context
    @Environment(\.openURL) private var openURL
    @Environment(\.accessibilityReduceMotion) private var reduceMotion
    @Environment(ExchangeRateStore.self) private var rates
    @Environment(Deck.self) private var deck
    @AppStorage(AppSettings.baseCurrencyKey) private var baseCurrency = AppSettings.defaultCurrency

    @State private var isOpen = false
    @State private var isSettled = false
    @State private var angle: Double = 0
    /// Where the object rests on this page. Taken on arrival and again just before leaving.
    @State private var rest: CGRect?
    @State private var live = LiveFrame()
    @State private var isScrolled = false
    /// How far a finger from the left edge has dragged the page along.
    @State private var pull: CGSize = .zero
    @GestureState private var grip = Grip.undecided
    /// Counts the taps on the object. Each one turns a card over once more.
    @State private var taps = 0
    @State private var isSquashed = false
    @State private var isEditing = false
    @State private var isConfirmingDelete = false

    private final class LiveFrame { var value: CGRect = .zero }

    /// The first few points of a drag decide whether it goes back or just scrolls.
    private enum Grip { case undecided, back, other }

    /// The space the object has to itself.
    private enum Stage {
        static let top: CGFloat = 40
        static let height: CGFloat = 292
    }

    #if DEBUG
    nonisolated static let closeForDemo = Notification.Name("closeForDemo")
    #endif

    init(request: DetailRequest, onClosed: @escaping () -> Void) {
        self.request = request
        self.onClosed = onClosed
        _subscription = Bindable(request.subscription)
    }

    /// 0 at rest, 1 when the page is as good as gone.
    private var pulled: Double { min(Double(pull.width) / 240, 1) }

    private var isCard: Bool { BrandLogo.cardImage(for: subscription.icon) != nil }
    private var objectSize: CGSize {
        guard isCard else { return CGSize(width: 148, height: 148) }
        let width = CardArt.displayWidth(for: subscription.icon)
        return CGSize(width: width, height: CardArt.height(for: width))
    }

    var body: some View {
        let _ = rates.revision
        page
            .simultaneousGesture(swipeBack)
            .onChange(of: grip) { _, grip in
                // The finger let go, or the system took over.
                if grip == .undecided, pull != .zero { withAnimation(Theme.Motion.flow) { pull = .zero } }
            }
            // The object lands with a soft tap.
            .sensoryFeedback(.impact(flexibility: .soft), trigger: isSettled) { _, hasLanded in hasLanded }
            .sensoryFeedback(.impact(weight: .light), trigger: taps)
            .accessibilityAddTraits(.isModal)
            .accessibilityAction(.escape) { close() }
            .sheet(isPresented: $isEditing) {
                NavigationStack {
                    SubscriptionEditorView(editing: subscription) { _ in isEditing = false }
                }
            }
            .confirmationDialog(L10n.t("删除“\(subscription.name)”？", "Delete “\(subscription.name)”?"), isPresented: $isConfirmingDelete, titleVisibility: .visible) {
                Button(L10n.t("删除", "Delete"), role: .destructive) { delete() }
            } message: {
                Text(L10n.t("删除后无法恢复。", "This can't be undone."))
            }
            #if DEBUG
            .onReceive(NotificationCenter.default.publisher(for: Self.closeForDemo)) { note in play(note.object as? String) }
            #endif
    }

    #if DEBUG
    private func play(_ step: String?) {
        if step == "tap" { return tap() }
        guard step == "pull" else { return close() }
        Task {
            withAnimation(.easeOut(duration: 0.5)) { pull = CGSize(width: 130, height: 46) }
            await Theme.pause(0.55)
            // In the order a real finger causes them.
            close()
            withAnimation(Theme.Motion.flow) { pull = .zero }
        }
    }
    #endif

    private var page: some View {
        // Only the object stays in hand; everything around it lets go.
        let fade: Double = 1 - pulled
        return ZStack(alignment: .top) {
            Theme.page.ignoresSafeArea()
                .opacity(isOpen ? 1 : 0)
                .animation(.easeOut(duration: 0.3), value: isOpen)
                .opacity(1 - pulled * 0.8)
            ambience.opacity(fade)
            scroller
            topBar.opacity(1 - pulled * 2)
        }
    }

    private var scroller: some View {
        let words: Double = 1 - pulled * 1.4
        let haze = CGFloat(pulled) * 9
        return ScrollView {
            VStack(spacing: 0) {
                object.frame(height: Stage.height).frame(maxWidth: .infinity).padding(.top, Stage.top).zIndex(1)
                VStack(alignment: .leading, spacing: 0) {
                    title.rises(0, isOpen)
                    facts.padding(.top, 20).rises(1, isOpen)
                    if !subscription.isPaused { upcoming.padding(.top, 14).rises(2, isOpen) }
                    if !subscription.notes.isEmpty { notes.padding(.top, 14).rises(3, isOpen) }
                    actions.padding(.top, Theme.Space.l).rises(4, isOpen)
                }
                .padding(.horizontal, 20)
                .padding(.bottom, Theme.Space.xl)
                .opacity(words)
                .blur(radius: haze)
                .offset(x: pull.width * 0.2)
            }
            .frame(maxWidth: HomeView.maxWidth)
            .frame(maxWidth: .infinity)
        }
        .scrollDisabled(grip == .back)
        .scrollClipDisabled()
        .screenshotAnchor()
        .dynamicTypeSize(...DynamicTypeSize.xxLarge)
        .softTopEdge(height: 64, isVisible: isScrolled && isOpen)
    }

    /// The way back everyone knows, only that the object itself comes along with the finger.
    private var swipeBack: some Gesture {
        DragGesture(minimumDistance: 10, coordinateSpace: .global)
            .updating($grip) { value, grip, _ in
                guard grip == .undecided else { return }
                let (across, along) = (value.translation.width, abs(value.translation.height))
                grip = value.startLocation.x < 30 && across > along ? .back : .other
            }
            .onChanged { value in
                guard grip == .back, isOpen, !reduceMotion else { return }
                pull = CGSize(width: max(value.translation.width, 0), height: value.translation.height)
            }
            .onEnded { value in
                guard value.startLocation.x < 30, reduceMotion || pull != .zero else { return }
                if value.translation.width > 110 || value.predictedEndTranslation.width > 230 { close() }
            }
    }

    // MARK: - The object

    private var object: some View {
        let size = objectSize
        return Color.clear
            .frame(width: size.width, height: size.height)
            .onGeometryChange(for: CGRect.self) { $0.frame(in: .named(Deck.space)) } action: { frame in
                live.value = frame
                if rest == nil { arrive(at: frame) }
                let hasMoved = frame.minY < Stage.top + (Stage.height - size.height) / 2 - 12
                if hasMoved != isScrolled { isScrolled = hasMoved }
            }
            .overlay {
                if let rest {
                    let source = reduceMotion ? nil : deck.frames[request.sourceKey]?.offsetBy(dx: 0, dy: -request.lift)
                    let start = source ?? rest.insetBy(dx: rest.width * 0.15, dy: rest.height * 0.15)
                    face(size)
                        .saturation(subscription.isPaused ? 0 : 1)
                        .opacity(source == nil && !isOpen ? 0 : 1)
                        .rotationEffect(.degrees(isOpen ? 0 : request.turn))
                        .scaleEffect(isOpen ? 1 : start.width / max(rest.width, 1))
                        .offset(y: isOpen ? 0 : start.midY - rest.midY)
                        .animation(!isOpen ? Theme.Motion.homeY : isCard ? Theme.Motion.calm : Theme.Motion.flyY, value: isOpen)
                        .offset(x: isOpen ? 0 : start.midX - rest.midX)
                        .animation(isOpen ? Theme.Motion.flyX : Theme.Motion.homeX, value: isOpen)
                        .scaleEffect(1 - 0.16 * CGFloat(pulled))
                        .offset(x: pull.width * 0.7, y: pull.height * 0.7)
                }
            }
            .accessibilityHidden(true)
    }

    @ViewBuilder
    private func face(_ size: CGSize) -> some View {
        FloatingObject(isActive: isSettled, isRaised: isOpen, groundShadow: isCard ? 0.18 : 0,
                       cornerRadius: isCard ? size.width * 0.046 : size.width * 0.226, gloss: isCard ? 1 : 0.35) { light in
            if isCard {
                CardFlip(angle: angle, width: size.width, color: subscription.color) {
                    CardArt(icon: subscription.icon, width: size.width).overlay { light }.compositingGroup()
                }
                .animation(.spring(response: 0.72, dampingFraction: 0.86), value: angle)
            } else {
                IconTile(icon: subscription.icon, colorHex: subscription.colorHex, size: size.width)
                    .overlay { light }
                    .scaleEffect(isSquashed ? 0.9 : 1)
            }
        }
        .onTapGesture { tap() }
    }

    /// Just for fun: a card turns over in the air, an app icon bounces.
    private func tap() {
        guard isSettled, !reduceMotion else { return }
        taps += 1
        guard !isCard else { return angle += 360 }
        Task {
            withAnimation(.easeOut(duration: 0.1)) { isSquashed = true }
            await Theme.pause(0.1)
            withAnimation(.spring(response: 0.42, dampingFraction: 0.42)) { isSquashed = false }
        }
    }

    private func arrive(at frame: CGRect) {
        rest = frame
        deck.hidden.insert(request.sourceKey)
        Task {
            // One frame at the starting point, exactly on top of the original.
            await Theme.pause(0.02)
            isOpen = true
            if isCard, !reduceMotion { angle = 360 }
            await Theme.pause(0.72)
            isSettled = isOpen
        }
    }

    private func close(then finish: (() -> Void)? = nil) {
        guard isOpen else { return }
        rest = live.value
        isSettled = false
        isOpen = false
        Task {
            await Theme.pause(reduceMotion ? 0.3 : Theme.Motion.homeTime)
            onClosed()
            finish?()
        }
    }

    private func delete() {
        let doomed = subscription
        deck.frames[request.sourceKey] = nil
        close { withAnimation(Theme.Motion.calm) { context.delete(doomed) } }
    }

    /// The page takes on a breath of the object's own color, like album art does.
    private var ambience: some View {
        GeometryReader { proxy in
            Group {
                if let image = BrandLogo.cardImage(for: subscription.icon) ?? BrandLogo.assetName(for: subscription.icon).flatMap({ UIImage(named: $0) }) {
                    Image(uiImage: image).resizable().scaledToFill()
                } else {
                    subscription.color
                }
            }
            .frame(width: proxy.size.width * 1.4, height: 560)
            .clipped()
            .blur(radius: 70)
            .saturation(subscription.isPaused ? 0 : 1.5)
            .mask { LinearGradient(stops: [.init(color: .black, location: 0.4), .init(color: .clear, location: 1)], startPoint: .top, endPoint: .bottom) }
            .offset(x: -proxy.size.width * 0.2, y: -200)
        }
        .ignoresSafeArea()
        .opacity(isOpen ? 0.5 : 0)
        .animation(.easeOut(duration: isOpen ? 0.8 : 0.3), value: isOpen)
        .allowsHitTesting(false)
        .accessibilityHidden(true)
    }

    // MARK: - Content

    private var topBar: some View {
        HStack {
            CircleButton(symbol: "chevron.left", label: L10n.t("返回", "Back")) { close() }
            Spacer()
            Button { isEditing = true } label: {
                Text(L10n.t("编辑", "Edit"))
                    .font(.callout.weight(.medium))
                    .foregroundStyle(.primary)
                    .padding(.horizontal, 18)
                    .frame(height: 44)
                    .contentShape(Capsule())
                    .floatingGlass(in: Capsule())
            }
            .buttonStyle(PressableStyle())
        }
        .padding(.horizontal, 20)
        .padding(.top, 5)
        .frame(maxWidth: HomeView.maxWidth)
        .opacity(isOpen ? 1 : 0)
        .animation(.easeOut(duration: 0.25), value: isOpen)
    }

    private var title: some View {
        VStack(alignment: .leading, spacing: 5) {
            Text(subscription.name)
                .font(.system(size: 32, weight: .semibold))
                .lineLimit(3)
                .minimumScaleFactor(0.8)
                .accessibilityAddTraits(.isHeader)
            Text("\(Text(L10n.t("\(subscription.cycle.title) \(price)。", "\(price) \(subscription.cycle.title.lowercased()).")).foregroundStyle(.primary))\(Text(status).foregroundStyle(subscription.isTrialActive() ? Tone.soon : Theme.secondary))")
                .pageLead()
        }
        .frame(maxWidth: .infinity, alignment: .leading)
    }

    private var price: String { Money.format(subscription.price, code: subscription.currencyCode) }

    private var status: String {
        guard let next = subscription.nextPaymentDate() else { return L10n.t("已暂停，不再计入支出。", " Paused and left out of totals.") }
        let day = DateText.monthDayLong(next), when = DateText.relative(next)
        if subscription.isTrialActive() { return L10n.t("免费试用到 \(day)，\(when)开始扣费。", " Free until \(day), \(when.lowercased()).") }
        return L10n.t("\(day)扣费，\(when)。", " Next on \(day), \(when.lowercased()).")
    }

    private struct Fact: Identifiable {
        let title: String
        let value: String
        var url: URL?
        var id: String { title }
    }

    private var factList: [Fact] {
        var facts: [Fact] = []
        if subscription.cycle != BillingCycle(unit: .month) || subscription.currencyCode != baseCurrency {
            facts.append(Fact(title: L10n.t("折合每月", "Per month"), value: Money.format(subscription.monthlyCost(in: baseCurrency), code: baseCurrency)))
        }
        facts.append(Fact(title: L10n.t("折合每年", "Per year"), value: Money.format(subscription.yearlyCost(in: baseCurrency), code: baseCurrency)))
        facts.append(Fact(title: L10n.t("累计已付", "Paid so far"), value: paidSoFar))
        facts.append(Fact(title: L10n.t("开始于", "Since"), value: DateText.numeric(subscription.startDate)))
        facts.append(Fact(title: L10n.t("类别", "Category"), value: subscription.category.title))
        if !subscription.paymentMethod.isEmpty {
            facts.append(Fact(title: L10n.t("付款方式", "Payment method"), value: subscription.paymentMethod))
        }
        facts.append(Fact(title: L10n.t("提醒", "Reminder"), value: subscription.reminderEnabled ? AppSettings.reminderDayTitle(subscription.reminderDaysBefore) : L10n.t("已关闭", "Off")))
        if let url = subscription.url {
            facts.append(Fact(title: L10n.t("管理订阅", "Manage"), value: url.host() ?? url.absoluteString, url: url))
        }
        return facts
    }

    private var facts: some View {
        let list = factList
        return VStack(spacing: 0) {
            ForEach(list) { item in
                if let url = item.url {
                    Button { openURL(url) } label: { line(item.title, item.value, isLink: true, isFirst: item.id == list.first?.id) }
                        .buttonStyle(.plain)
                } else {
                    line(item.title, item.value, isFirst: item.id == list.first?.id)
                }
            }
        }
        .padding(.horizontal, 18)
        .tile()
    }

    private var paidSoFar: String {
        let count = subscription.cycle.occurrenceCount(through: .now, anchor: subscription.startDate)
        guard count > 0 else { return L10n.t("还没扣过费", "Nothing yet") }
        let amount = Money.format(subscription.totalSpent(), code: subscription.currencyCode)
        return L10n.t("\(amount)，共 \(count) 期", "\(amount) in \(count) payments")
    }

    private func line(_ title: String, _ value: String, isLink: Bool = false, isFirst: Bool = false) -> some View {
        HStack(spacing: Theme.Space.m) {
            Text(title).foregroundStyle(Theme.secondary)
            Spacer(minLength: Theme.Space.s)
            Text(value).fontWeight(.medium).monospacedDigit().lineLimit(1).foregroundStyle(isLink ? Theme.accent : Color.primary)
        }
        .font(.body)
        .frame(minHeight: 52)
        .overlay(alignment: .top) { if !isFirst { Rectangle().fill(Theme.hairline).frame(height: 0.5) } }
        .contentShape(Rectangle())
        .accessibilityElement(children: .combine)
    }

    private var upcoming: some View {
        VStack(alignment: .leading, spacing: 0) {
            Text(L10n.t("接下来", "Coming up")).font(.headline).frame(height: 48)
            ForEach(subscription.upcomingPayments(count: 3), id: \.self) { date in
                line(DateText.numeric(date), DateText.relative(date))
            }
        }
        .padding(.horizontal, 18)
        .tile()
    }

    private var notes: some View {
        VStack(alignment: .leading, spacing: 6) {
            Text(L10n.t("备注", "Notes")).font(.headline)
            Text(subscription.notes).lineSpacing(3)
        }
        .frame(maxWidth: .infinity, alignment: .leading)
        .padding(18)
        .tile()
    }

    private var actions: some View {
        HStack(spacing: Theme.Space.m) {
            action(subscription.isPaused ? L10n.t("恢复", "Resume") : L10n.t("暂停", "Pause"), color: .primary) {
                withAnimation(Theme.Motion.calm) { subscription.isPaused.toggle() }
            }
            action(L10n.t("删除", "Delete"), color: .red) { isConfirmingDelete = true }
        }
    }

    private func action(_ title: String, color: Color, run: @escaping () -> Void) -> some View {
        Button(action: run) {
            Text(title)
                .font(.headline)
                .foregroundStyle(color)
                .frame(maxWidth: .infinity)
                .frame(height: 54)
                .background(Theme.surface, in: Capsule())
        }
        .buttonStyle(PressableStyle())
    }
}

private extension View {
    /// Text and tiles come up one after the other, and leave together.
    func rises(_ index: Int, _ isOpen: Bool) -> some View {
        opacity(isOpen ? 1 : 0)
            .blur(radius: isOpen ? 0 : 6)
            .offset(y: isOpen ? 0 : 24)
            .animation(isOpen ? Theme.Motion.calm.delay(0.12 + Double(index) * 0.045) : .easeOut(duration: 0.2), value: isOpen)
    }
}
