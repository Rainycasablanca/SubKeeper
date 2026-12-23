import SwiftUI

/// Shown once per cold launch. It starts as an exact copy of the system launch screen, the receipt hops, the logos of
/// your own subscriptions burst out of it, and each one flies to its place on the page.
struct OpeningView: View {
    let subscriptions: [Subscription]
    let bounds: CGRect
    let onReveal: () -> Void
    let onFinish: () -> Void

    @Environment(Deck.self) private var deck
    @Environment(\.accessibilityReduceMotion) private var reduceMotion
    @State private var hop = 0
    @State private var isReceiptGone = false
    @State private var stage = 0
    @State private var pieces: [Piece] = []

    private struct Piece: Identifiable {
        let id: UUID
        let icon: String
        let colorHex: String
        let size: CGFloat
        let angle: Double
        let radius: CGFloat
        let key: String
        var slot: CGRect?
    }

    private struct Pose {
        var y: CGFloat = 0
        var squash: CGFloat = 1
    }

    var body: some View {
        GeometryReader { proxy in
            let center = CGPoint(x: proxy.size.width / 2, y: proxy.size.height * 0.46)
            ZStack(alignment: .topLeading) {
                Color.clear
                ForEach(Array(pieces.enumerated()), id: \.element.id) { index, piece in
                    PieceView(icon: piece.icon, colorHex: piece.colorHex, size: piece.size, stage: stage, index: index,
                              start: center, ring: ring(piece, around: center), slot: piece.slot, angle: piece.angle)
                }
            }
        }
        .overlay { receipt.ignoresSafeArea() }
        .allowsHitTesting(false)
        .accessibilityHidden(true)
        .sensoryFeedback(.impact(flexibility: .soft), trigger: stage)
        .task { await run() }
    }

    /// Centered on the whole screen, exactly like `UILaunchScreen` in Info.plist.
    private var receipt: some View {
        ZStack {
            Color.clear
            Image("LaunchReceipt")
                .keyframeAnimator(initialValue: Pose(), trigger: hop) { content, pose in
                    content
                        .scaleEffect(x: 2 - pose.squash, y: pose.squash, anchor: .bottom)
                        .offset(y: pose.y)
                } keyframes: { _ in
                    KeyframeTrack(\.squash) {
                        CubicKeyframe(0.88, duration: 0.14)
                        CubicKeyframe(1.08, duration: 0.18)
                        CubicKeyframe(1, duration: 0.2)
                    }
                    KeyframeTrack(\.y) {
                        LinearKeyframe(0, duration: 0.14)
                        CubicKeyframe(-46, duration: 0.24)
                    }
                }
                .scaleEffect(isReceiptGone ? 0.3 : 1)
                .blur(radius: isReceiptGone ? 14 : 0)
                .opacity(isReceiptGone ? 0 : 1)
        }
    }

    private func ring(_ piece: Piece, around center: CGPoint) -> CGPoint {
        CGPoint(x: center.x + CGFloat(cos(piece.angle)) * piece.radius * 0.92, y: center.y + CGFloat(sin(piece.angle)) * piece.radius * 1.14)
    }

    private func run() async {
        guard !reduceMotion else {
            onReveal()
            withAnimation(.easeOut(duration: 0.3)) { isReceiptGone = true }
            try? await Task.sleep(for: .milliseconds(320))
            return onFinish()
        }
        try? await Task.sleep(for: .milliseconds(120))
        makePieces()
        hop += 1
        try? await Task.sleep(for: .milliseconds(340))
        withAnimation(.easeOut(duration: 0.28)) { isReceiptGone = true }
        stage = 1
        try? await Task.sleep(for: .milliseconds(pieces.isEmpty ? 120 : 1000))
        for index in pieces.indices { pieces[index].slot = deck.frames[pieces[index].key].flatMap { bounds.contains(CGPoint(x: $0.midX, y: $0.midY)) ? $0 : nil } }
        deck.hidden = Set(pieces.filter { $0.slot != nil }.map(\.key))
        stage = 2
        onReveal()
        try? await Task.sleep(for: .milliseconds(pieces.isEmpty ? 100 : 1250))
        deck.hidden.subtract(pieces.map(\.key))
        onFinish()
    }

    /// The next payments form the inner circle; a few of the others drift around them.
    private func makePieces() {
        var seen = Set<UUID>()
        var ordered: [Subscription] = []
        for charge in Charges.near(subscriptions) + Charges.later(subscriptions) where seen.insert(charge.subscription.id).inserted {
            ordered.append(charge.subscription)
        }
        let inner = Array(ordered.prefix(4))
        let outer = Array(ordered.dropFirst(4).prefix(7))
        var pieces = circle(of: inner, size: 76, radius: inner.count > 1 ? 74 : 0, turn: 0.4)
        pieces += circle(of: outer, size: 54, radius: 164, turn: 0)
        self.pieces = pieces
        deck.hidden = Set(pieces.map(\.key))
    }

    private func circle(of items: [Subscription], size: CGFloat, radius: CGFloat, turn: Double) -> [Piece] {
        let slice: Double = 2 * Double.pi / Double(max(items.count, 1))
        return items.enumerated().map { index, item in
            Piece(id: item.id, icon: item.icon, colorHex: item.colorHex, size: size,
                  angle: Double(index) * slice + turn, radius: radius, key: HomeTab.overview.key(item.id))
        }
    }

    private struct PieceView: View {
        let icon: String
        let colorHex: String
        let size: CGFloat
        let stage: Int
        let index: Int
        let start: CGPoint
        let ring: CGPoint
        let slot: CGRect?
        let angle: Double

        /// Pieces without a place on the page drift past the viewer.
        private var end: CGPoint {
            if let slot { return CGPoint(x: slot.midX, y: slot.midY) }
            return CGPoint(x: ring.x + CGFloat(cos(angle)) * 260, y: ring.y + CGFloat(sin(angle)) * 300)
        }

        private var place: CGPoint { stage == 0 ? start : stage == 1 ? ring : end }

        private var scale: CGFloat {
            switch stage {
            case 0: 0.05
            case 1: 1
            default: slot.map { $0.width / size } ?? 2.4
            }
        }

        private var isVisible: Bool { stage == 1 || (stage == 2 && slot != nil) }

        private func motion(_ settled: Animation) -> Animation {
            if stage == 1 { return .spring(response: 0.80, dampingFraction: 0.73).delay(Double(index) * 0.034) }
            return slot == nil ? .easeIn(duration: 0.5) : settled.delay(Double(index) * 0.045)
        }

        var body: some View {
            IconTile(icon: icon, colorHex: colorHex, size: size)
                .rotationEffect(.degrees(stage == 0 ? -70 - Double(index) * 6 : 0))
                .scaleEffect(scale)
                .blur(radius: isVisible ? 0 : 14)
                .opacity(isVisible ? 1 : 0)
                .offset(y: place.y - size / 2)
                .animation(motion(.spring(response: 0.61, dampingFraction: 0.75)), value: stage)
                .offset(x: place.x - size / 2)
                .animation(motion(.spring(response: 0.57, dampingFraction: 0.87)), value: stage)
        }
    }
}
