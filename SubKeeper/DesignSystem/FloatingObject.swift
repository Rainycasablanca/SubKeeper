import CoreMotion
import SwiftUI

/// Something you could pick up: it leans with the phone and with a finger, and light runs across it.
struct FloatingObject<Content: View>: View {
    let isActive: Bool
    /// Off while it still lies in its old place: the shadow there has to match the original.
    let isRaised: Bool
    /// Shadow in the old place. An app icon brings its own.
    let groundShadow: Double
    let cornerRadius: CGFloat
    /// How strongly light plays on it. A metal card more than a plastic icon.
    let gloss: Double
    let onTap: () -> Void
    /// Gets the light, to lay it over the face that is turned towards the viewer.
    @ViewBuilder let content: (Sheen) -> Content

    @Environment(\.accessibilityReduceMotion) private var reduceMotion
    @State private var source = TiltSource()
    @State private var drag: CGSize = .zero
    @State private var strength: Double = 0

    var body: some View {
        TimelineView(.animation(paused: !isActive || reduceMotion)) { timeline in
            let lean = source.lean(at: timeline.date)
            content(Sheen(x: lean.x * strength + drag.width, y: lean.y * strength + drag.height, gloss: gloss * strength, cornerRadius: cornerRadius))
                .compositingGroup()
                .shadow(color: .black.opacity(isRaised ? 0.24 : groundShadow), radius: isRaised ? 26 : 9, x: -lean.x * strength * 0.5, y: isRaised ? 20 : 3)
                .modifier(Lean(x: lean.x, y: lean.y, strength: strength, turnX: drag.width, turnY: drag.height))
        }
        // The finger holds on to the place, not to the picture that turns away under it.
        .contentShape(Rectangle())
        .onTapGesture(perform: onTap)
        .onSidewaysDrag { phase in
            // The strength says whether it floats. Unlike the properties above, it is never out of date in here.
            guard strength > 0, case .moved(_, let distance) = phase else {
                return withAnimation(.spring(response: 0.75, dampingFraction: 0.52)) { drag = .zero }
            }
            withAnimation(.interactiveSpring(response: 0.25, dampingFraction: 0.8)) {
                drag = CGSize(width: limit(distance.width / 6, 28), height: limit(distance.height / 7, 18))
            }
        }
        .onChange(of: isActive, initial: true) { _, isActive in
            if isActive { source.start() } else { source.stop() }
            withAnimation(.easeInOut(duration: isActive ? 1.2 : 0.2)) { strength = isActive && !reduceMotion ? 1 : 0 }
        }
        .onDisappear { source.stop() }
    }

    private func limit(_ value: CGFloat, _ bound: CGFloat) -> CGFloat { min(max(value, -bound), bound) }
}

/// How the phone is held and how the finger turns it add up to one rotation, as they would for a real card.
/// The first part fades in and out with `strength`, so stopping never jumps.
private struct Lean: ViewModifier, Animatable {
    var x: Double
    var y: Double
    var strength: Double
    var turnX: Double
    var turnY: Double

    nonisolated var animatableData: AnimatablePair<Double, AnimatablePair<Double, Double>> {
        get { AnimatablePair(strength, AnimatablePair(turnX, turnY)) }
        set { (strength, turnX, turnY) = (newValue.first, newValue.second.first, newValue.second.second) }
    }

    func body(content: Content) -> some View {
        content
            .rotation3DEffect(.degrees(x * strength + turnX), axis: (x: 0, y: 1, z: 0), perspective: 0.5)
            .rotation3DEffect(.degrees(-(y * strength + turnY)), axis: (x: 1, y: 0, z: 0), perspective: 0.5)
    }
}

/// A faint rainbow and a soft highlight that slide as the object leans.
struct Sheen: View {
    let x: Double
    let y: Double
    let gloss: Double
    let cornerRadius: CGFloat

    var body: some View {
        GeometryReader { proxy in
            let size = proxy.size
            ZStack {
                LinearGradient(
                    stops: [
                        .init(color: .clear, location: 0.36),
                        .init(color: Color(red: 1, green: 0.35, blue: 0.62).opacity(0.38), location: 0.43),
                        .init(color: Color(red: 1, green: 0.86, blue: 0.38).opacity(0.38), location: 0.48),
                        .init(color: Color(red: 0.38, green: 1, blue: 0.75).opacity(0.38), location: 0.53),
                        .init(color: Color(red: 0.34, green: 0.6, blue: 1).opacity(0.4), location: 0.58),
                        .init(color: .clear, location: 0.66),
                    ],
                    startPoint: .topLeading, endPoint: .bottomTrailing
                )
                .frame(width: size.width * 2.2, height: size.height * 2.2)
                .offset(x: size.width * x * 0.05, y: size.height * y * 0.03)
                .blendMode(.colorDodge)
                .opacity(gloss * (0.12 + min(abs(x) / 40, 0.34)))
                RadialGradient(colors: [.white.opacity(0.75), .white.opacity(0)], center: .center, startRadius: 0, endRadius: size.width * 0.55)
                    .frame(width: size.width * 1.6, height: size.width * 1.6)
                    .offset(x: -size.width * x * 0.035 - size.width * 0.12, y: size.height * y * 0.045 - size.height * 0.2)
                    .blendMode(.softLight)
                    .opacity(gloss)
            }
            .position(x: size.width / 2, y: size.height / 2)
        }
        .clipShape(RoundedRectangle(cornerRadius: cornerRadius, style: .continuous))
        .allowsHitTesting(false)
    }
}

/// Lets something small lean along with the phone, just a few degrees.
struct Leaning: ViewModifier {
    let source: TiltSource
    @Environment(\.accessibilityReduceMotion) private var reduceMotion

    func body(content: Content) -> some View {
        TimelineView(.animation(minimumInterval: 1.0 / 60, paused: reduceMotion)) { timeline in
            let lean = source.lean(at: timeline.date, swaysWithoutSensor: false)
            content
                .rotation3DEffect(.degrees(lean.x * 0.5), axis: (x: 0, y: 1, z: 0), perspective: 0.5)
                .rotation3DEffect(.degrees(-lean.y * 0.5), axis: (x: 1, y: 0, z: 0), perspective: 0.5)
        }
    }
}

/// How the phone is held, relative to how it was held a moment ago.
@MainActor
final class TiltSource {
    /// Core Motion wants a single manager per app. It runs as long as anything on screen leans.
    private static let manager = CMMotionManager()
    private static var users = 0

    private var isRunning = false
    private var began = Date.now
    private var rest: (x: Double, y: Double)?
    private var last: (x: Double, y: Double) = (0, 0)
    private var lastDate: Date?

    /// Starting again while running makes the current way of holding the phone the new level.
    func start() {
        began = .now
        rest = nil
        last = (0, 0)
        guard !isRunning, Self.manager.isDeviceMotionAvailable else { return }
        isRunning = true
        Self.users += 1
        guard !Self.manager.isDeviceMotionActive else { return }
        Self.manager.deviceMotionUpdateInterval = 1.0 / 60
        Self.manager.startDeviceMotionUpdates()
    }

    func stop() {
        guard isRunning else { return }
        isRunning = false
        Self.users -= 1
        if Self.users == 0 { Self.manager.stopDeviceMotionUpdates() }
    }

    /// Degrees around the vertical and the horizontal axis. Without a sensor the object sways gently, if asked to.
    func lean(at date: Date, swaysWithoutSensor: Bool = true) -> (x: Double, y: Double) {
        guard Self.manager.isDeviceMotionAvailable else {
            guard swaysWithoutSensor else { return (0, 0) }
            let time = date.timeIntervalSince(began)
            return (sin(time * 0.9) * 11, sin(time * 0.63) * 6)
        }
        // Before the first reading and after the last one, it stays as it is.
        guard isRunning, let gravity = Self.manager.deviceMotion?.gravity else { return last }
        // Several things can share one source; they all get the same answer for the same frame.
        guard lastDate != date else { return last }
        let passed = min(max(date.timeIntervalSince(lastDate ?? date), 0), 0.1)
        lastDate = date
        var rest = self.rest ?? (x: gravity.x, y: gravity.y)
        // The resting position follows slowly, so any way of holding the phone becomes level again.
        let catchUp = 1 - exp(-passed * 0.72)
        rest.x += (gravity.x - rest.x) * catchUp
        rest.y += (gravity.y - rest.y) * catchUp
        self.rest = rest
        // In steps too small to see, so that a phone lying still causes no work at all.
        last = (
            (min(max((gravity.x - rest.x) * 62, -20), 20) * 10).rounded() / 10,
            (min(max((gravity.y - rest.y) * 48, -14), 14) * 10).rounded() / 10
        )
        return last
    }
}

/// A card turning over in the air. Its back has the card's own color, a magnetic stripe and a strip to sign on.
struct CardFlip<Front: View>: View, Animatable {
    var angle: Double
    let width: CGFloat
    let color: Color
    @ViewBuilder let front: Front

    nonisolated var animatableData: Double {
        get { angle }
        set { angle = newValue }
    }

    var body: some View {
        let turn = (angle.truncatingRemainder(dividingBy: 360) + 360).truncatingRemainder(dividingBy: 360)
        let showsBack = turn > 90 && turn < 270
        ZStack {
            front.opacity(showsBack ? 0 : 1)
            back.scaleEffect(x: -1).opacity(showsBack ? 1 : 0)
        }
        .rotation3DEffect(.degrees(angle), axis: (x: 0, y: 1, z: 0), perspective: 0.5)
    }

    private var back: some View {
        let height = CardArt.height(for: width)
        let shape = RoundedRectangle(cornerRadius: width * 0.046, style: .continuous)
        return shape
            .fill(color)
            .overlay {
                shape.fill(LinearGradient(colors: [.white.opacity(0.28), .clear, .black.opacity(0.22)], startPoint: .topLeading, endPoint: .bottomTrailing))
            }
            .overlay(alignment: .top) {
                VStack(alignment: .leading, spacing: height * 0.11) {
                    Color(white: 0.09).frame(height: height * 0.2)
                    HStack(spacing: width * 0.03) {
                        RoundedRectangle(cornerRadius: 3, style: .continuous)
                            .fill(.white.opacity(0.88))
                            .frame(width: width * 0.58, height: height * 0.15)
                        Text(verbatim: "•••")
                            .font(.system(size: height * 0.1, weight: .semibold))
                            .foregroundStyle(.white.opacity(0.7))
                    }
                    .padding(.leading, width * 0.07)
                }
                .padding(.top, height * 0.12)
            }
            .clipShape(shape)
            .frame(width: width, height: height)
    }
}
