import SwiftUI

/// A point the river passes through: how far down, how wide, and where its middle is.
struct RiverStop: Equatable {
    var y: CGFloat
    var half: CGFloat
    var center: CGFloat
}

/// The river's outline, sampled at a fixed number of evenly spaced heights.
/// Because the count never changes, any river can flow into any other one.
struct RiverProfile: Equatable {
    static let sampleCount = 240

    let height: CGFloat
    let samples: RiverSamples

    init(stops: [RiverStop], height: CGFloat) {
        self.height = max(height, 1)
        let stops = stops.sorted { $0.y < $1.y }
        var values: [CGFloat] = []
        values.reserveCapacity(Self.sampleCount * 2)
        var index = 0
        for i in 0..<Self.sampleCount {
            let y = self.height * CGFloat(i) / CGFloat(Self.sampleCount - 1)
            while index + 1 < stops.count, stops[index + 1].y < y { index += 1 }
            let point = Self.interpolate(stops, after: index, at: y)
            values.append(point.half)
            values.append(point.center)
        }
        samples = RiverSamples(values: values)
    }

    private static func interpolate(_ stops: [RiverStop], after index: Int, at y: CGFloat) -> (half: CGFloat, center: CGFloat) {
        guard let from = stops.indices.contains(index) ? stops[index] : stops.last else { return (0, 0) }
        guard index + 1 < stops.count, y > from.y else { return (from.half, from.center) }
        let to = stops[index + 1]
        let t = min(max((y - from.y) / max(to.y - from.y, 0.001), 0), 1)
        let eased = t * t * (3 - 2 * t)
        return (from.half + (to.half - from.half) * eased, from.center + (to.center - from.center) * eased)
    }
}

struct RiverSamples: VectorArithmetic, Sendable {
    var values: [CGFloat]

    static var zero: RiverSamples { RiverSamples(values: []) }

    static func + (lhs: RiverSamples, rhs: RiverSamples) -> RiverSamples { combine(lhs, rhs, +) }
    static func - (lhs: RiverSamples, rhs: RiverSamples) -> RiverSamples { combine(lhs, rhs, -) }

    mutating func scale(by rhs: Double) {
        for i in values.indices { values[i] *= CGFloat(rhs) }
    }

    var magnitudeSquared: Double {
        values.reduce(0) { $0 + Double($1 * $1) }
    }

    private static func combine(_ lhs: RiverSamples, _ rhs: RiverSamples, _ operation: (CGFloat, CGFloat) -> CGFloat) -> RiverSamples {
        let count = max(lhs.values.count, rhs.values.count)
        var result: [CGFloat] = []
        result.reserveCapacity(count)
        for i in 0..<count {
            result.append(operation(i < lhs.values.count ? lhs.values[i] : 0, i < rhs.values.count ? rhs.values[i] : 0))
        }
        return RiverSamples(values: result)
    }
}

/// Both banks and the water between them. `progress` lets the water arrive from the top.
struct RiverShape: Shape {
    var samples: RiverSamples
    var progress: Double = 1

    var animatableData: AnimatablePair<RiverSamples, Double> {
        get { AnimatablePair(samples, progress) }
        set {
            samples = newValue.first
            progress = newValue.second
        }
    }

    func path(in rect: CGRect) -> Path {
        let left = RiverLine.points(samples, fraction: -1, progress: progress, in: rect)
        let right = RiverLine.points(samples, fraction: 1, progress: progress, in: rect)
        guard left.count > 1 else { return Path() }
        var path = Path()
        RiverLine.addCurve(through: left, to: &path, moving: true)
        RiverLine.addCurve(through: right.reversed(), to: &path, moving: false)
        path.closeSubpath()
        return path
    }
}

/// A line that follows the current. -1 is the left bank, 1 the right one.
struct RiverLine: Shape {
    var samples: RiverSamples
    var fraction: CGFloat
    var progress: Double = 1

    var animatableData: AnimatablePair<RiverSamples, Double> {
        get { AnimatablePair(samples, progress) }
        set {
            samples = newValue.first
            progress = newValue.second
        }
    }

    func path(in rect: CGRect) -> Path {
        var path = Path()
        Self.addCurve(through: Self.points(samples, fraction: fraction, progress: progress, in: rect), to: &path, moving: true)
        return path
    }

    static func points(_ samples: RiverSamples, fraction: CGFloat, progress: Double, in rect: CGRect) -> [CGPoint] {
        let count = samples.values.count / 2
        guard count > 1 else { return [] }
        let visible = min(max(Int((Double(count) * progress).rounded(.up)), 0), count)
        return (0..<visible).map { i in
            CGPoint(
                x: rect.minX + samples.values[i * 2 + 1] + fraction * samples.values[i * 2],
                y: rect.minY + rect.height * CGFloat(i) / CGFloat(count - 1)
            )
        }
    }

    /// Runs through the midpoints, so evenly spaced samples read as one smooth curve.
    static func addCurve(through points: [CGPoint], to path: inout Path, moving: Bool) {
        guard let first = points.first, let last = points.last else { return }
        if moving { path.move(to: first) } else { path.addLine(to: first) }
        guard points.count > 2 else {
            path.addLine(to: last)
            return
        }
        for i in 1..<(points.count - 1) {
            let middle = CGPoint(x: (points[i].x + points[i + 1].x) / 2, y: (points[i].y + points[i + 1].y) / 2)
            path.addQuadCurve(to: middle, control: points[i])
        }
        path.addLine(to: last)
    }
}

/// The river as drawn: colored water with a few faint lines of current drifting downstream.
struct RiverWater: View {
    let profile: RiverProfile
    var progress: Double = 1
    var isStill = false

    @Environment(\.accessibilityReduceMotion) private var reduceMotion
    @Environment(\.scenePhase) private var scenePhase

    private struct Current: Identifiable {
        let id: Int
        let fraction: CGFloat
        let dash: [CGFloat]
        let speed: Double
    }

    private static let currents = [
        Current(id: 0, fraction: -0.62, dash: [90, 150], speed: 15),
        Current(id: 1, fraction: -0.12, dash: [140, 210], speed: 21),
        Current(id: 2, fraction: 0.52, dash: [70, 170], speed: 17),
    ]

    var body: some View {
        RiverShape(samples: profile.samples, progress: progress)
            .fill(LinearGradient(colors: Theme.water, startPoint: .top, endPoint: .bottom))
            .overlay {
                if !isStill {
                    TimelineView(.animation(minimumInterval: 1.0 / 30, paused: reduceMotion || scenePhase != .active)) { timeline in
                        let time = timeline.date.timeIntervalSinceReferenceDate
                        ZStack {
                            ForEach(Self.currents) { current in
                                RiverLine(samples: profile.samples, fraction: current.fraction, progress: progress)
                                    .stroke(.white.opacity(0.20), style: StrokeStyle(
                                        lineWidth: 1.2,
                                        lineCap: .round,
                                        dash: current.dash,
                                        dashPhase: -CGFloat((time * current.speed).truncatingRemainder(dividingBy: Double(current.dash.reduce(0, +))))
                                    ))
                            }
                        }
                    }
                }
            }
            .frame(height: profile.height)
            .allowsHitTesting(false)
            .accessibilityHidden(true)
    }
}

enum RiverScale {
    /// Half the river's width for one payment. The square root keeps a small app visible next to a large annual fee,
    /// and the curve levels off so even a huge one stays on the screen. `amount` is in CNY to keep one scale.
    static func half(cny amount: Double) -> CGFloat {
        16 + 76 * CGFloat(1 - exp(-sqrt(max(amount, 0)) / 38))
    }

    static func half(_ subscription: Subscription) -> CGFloat {
        half(cny: subscription.convertedPrice(in: "CNY"))
    }
}
