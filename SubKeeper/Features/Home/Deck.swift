import SwiftUI

enum HomeTab: Int, CaseIterable, Identifiable {
    case overview, calendar, subscriptions

    var id: Int { rawValue }

    var title: String {
        switch self {
        case .overview: L10n.t("总览", "Overview")
        case .calendar: L10n.t("日历", "Calendar")
        case .subscriptions: L10n.t("订阅", "Subscriptions")
        }
    }

    var symbol: String {
        switch self {
        case .overview: "chart.bar.fill"
        case .calendar: "calendar"
        case .subscriptions: "rectangle.stack.fill"
        }
    }

    func key(_ id: UUID) -> String { "\(rawValue)|\(id)" }
}

/// Knows where every icon is, so one and the same icon can travel from page to page.
@MainActor @Observable
final class Deck {
    nonisolated static let space = "home"

    struct Flight: Identifiable {
        let id: UUID
        let icon: String
        let colorHex: String
        let from: CGRect
        let to: CGRect
        let delay: Double
    }

    /// Where each icon rests, in the home coordinate space. Not observed: it changes on every scroll.
    @ObservationIgnored var frames: [String: CGRect] = [:]
    @ObservationIgnored fileprivate var owners: [String: ObjectIdentifier] = [:]
    @ObservationIgnored private var landing: Task<Void, Never>?
    var hidden: Set<String> = []
    var flights: [Flight] = []
    /// The card that is currently pulled out of the wallet.
    var lifted: UUID?
    var justAdded: UUID?
    /// The amount the overview showed last, so coming back to it doesn't count up again.
    @ObservationIgnored var lastAmount: Double?
    /// False until the opening has handed over to the page.
    var isRevealed = false
    /// Goes up when the current page should return to its top.
    private(set) var topCalls = 0

    func scrollToTop() { topCalls += 1 }

    /// Notes where everything is and hides it on the page to come. Call before the page changes.
    func prepare(from old: HomeTab, to new: HomeTab, subscriptions: [Subscription], bounds: CGRect) -> [UUID: CGRect] {
        landing?.cancel()
        flights = []
        frames = frames.filter { !$0.key.hasPrefix("\(new.rawValue)|") }
        var origins: [UUID: CGRect] = [:]
        for subscription in subscriptions {
            if let frame = frames[old.key(subscription.id)], bounds.contains(CGPoint(x: frame.midX, y: frame.midY)) {
                origins[subscription.id] = frame
            }
        }
        hidden = Set(origins.keys.map(new.key))
        return origins
    }

    /// Sends every icon that is visible on both pages to its new place.
    func launch(_ origins: [UUID: CGRect], from old: HomeTab, to tab: HomeTab, subscriptions: [Subscription], bounds: CGRect) {
        var next: [Flight] = []
        for subscription in subscriptions {
            guard let from = origins[subscription.id], let to = frames[tab.key(subscription.id)],
                  bounds.contains(CGPoint(x: to.midX, y: to.midY)) else { continue }
            next.append(Flight(
                id: subscription.id, icon: subscription.icon, colorHex: subscription.colorHex,
                from: from, to: to, delay: Double(next.count) * 0.028
            ))
        }
        flights = next
        // The page that is fading out keeps its gaps too, or every icon would be seen twice.
        let travelling = Set(next.flatMap { [old.key($0.id), tab.key($0.id)] })
        hidden = travelling
        landing = Task {
            await Theme.pause(0.9 + Double(next.count) * 0.028)
            guard !Task.isCancelled else { return }
            hidden.subtract(travelling)
            flights = []
        }
    }
}

/// Moves a view only while drawing. Layout and coordinate spaces still see it where it will end up.
struct Shift: GeometryEffect {
    var x: CGFloat = 0
    var y: CGFloat = 0

    var animatableData: AnimatablePair<CGFloat, CGFloat> {
        get { AnimatablePair(x, y) }
        set { (x, y) = (newValue.first, newValue.second) }
    }

    func effectValue(size: CGSize) -> ProjectionTransform {
        ProjectionTransform(CGAffineTransform(translationX: x, y: y))
    }
}

/// Turns a view only while drawing, around its center.
struct Turn: GeometryEffect {
    var degrees: Double

    var animatableData: Double {
        get { degrees }
        set { degrees = newValue }
    }

    func effectValue(size: CGSize) -> ProjectionTransform {
        let angle = CGFloat(degrees * .pi / 180)
        return ProjectionTransform(
            CGAffineTransform(translationX: size.width / 2, y: size.height / 2)
                .rotated(by: angle)
                .translatedBy(x: -size.width / 2, y: -size.height / 2)
        )
    }
}

/// Blocks of a page rise into focus one after the other.
private struct Entrance: ViewModifier {
    let index: Int
    @Environment(Deck.self) private var deck
    @Environment(\.accessibilityReduceMotion) private var reduceMotion
    @State private var hasAppeared = false

    func body(content: Content) -> some View {
        let isOn = hasAppeared && deck.isRevealed
        content
            .opacity(isOn ? 1 : 0)
            .blur(radius: isOn || reduceMotion ? 0 : 8)
            .modifier(Shift(y: isOn || reduceMotion ? 0 : 26).ignoredByLayout())
            .animation(Theme.Motion.calm.delay(Double(index) * 0.04), value: isOn)
            .onAppear { hasAppeared = true }
    }
}

extension View {
    func entrance(_ index: Int) -> some View { modifier(Entrance(index: index)) }
}

/// Reports where a view is, for as long as it is there. Something paused or deleted has no place to come home to.
private struct Tracked: ViewModifier {
    private final class Owner {}

    let key: String
    @Environment(Deck.self) private var deck
    @State private var owner = Owner()

    func body(content: Content) -> some View {
        content
            .onGeometryChange(for: CGRect.self) { $0.frame(in: .named(Deck.space)) } action: { frame in
                deck.frames[key] = frame
                deck.owners[key] = ObjectIdentifier(owner)
            }
            .onDisappear {
                // Its successor may have reported already.
                guard deck.owners[key] == ObjectIdentifier(owner) else { return }
                deck.frames[key] = nil
                deck.owners[key] = nil
            }
    }
}

extension View {
    func tracked(_ key: String) -> some View { modifier(Tracked(key: key)) }
}

/// An icon that reports where it is and steps aside while its double is travelling.
struct TrackedIcon: View {
    let subscription: Subscription
    let key: String
    let size: CGFloat
    @Environment(Deck.self) private var deck

    var body: some View {
        IconTile(icon: subscription.icon, colorHex: subscription.colorHex, size: size)
            .opacity(deck.hidden.contains(key) ? 0 : 1)
            .tracked(key)
    }
}

/// Icons on their way. Sideways and downward motion ride different springs, which bends the path.
struct FlightLayer: View {
    @Environment(Deck.self) private var deck

    var body: some View {
        ZStack(alignment: .topLeading) {
            Color.clear
            ForEach(deck.flights) { FlyingIcon(flight: $0) }
        }
        .allowsHitTesting(false)
        .accessibilityHidden(true)
    }

    private struct FlyingIcon: View {
        let flight: Deck.Flight
        @State private var hasLeft = false

        var body: some View {
            let (from, to) = (flight.from, flight.to)
            IconTile(icon: flight.icon, colorHex: flight.colorHex, size: to.width)
                .scaleEffect(hasLeft ? 1 : from.width / max(to.width, 1))
                .offset(y: hasLeft ? to.minY : from.midY - to.height / 2)
                .animation(Theme.Motion.flyY.delay(flight.delay), value: hasLeft)
                .offset(x: hasLeft ? to.minX : from.midX - to.width / 2)
                .animation(Theme.Motion.flyX.delay(flight.delay), value: hasLeft)
                .onAppear { hasLeft = true }
        }
    }
}
