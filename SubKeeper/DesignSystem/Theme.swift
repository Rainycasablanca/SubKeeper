import os
import SwiftUI
import UIKit

enum Theme {
    static let cornerRadius: CGFloat = 28

    /// One spring per role, so everything that does the same job moves the same way.
    enum Motion {
        /// Whole blocks and theme changes: calm, never overshoots.
        static let calm = Animation.spring(response: 0.51, dampingFraction: 1)
        /// A selection sliding to its new place.
        static let selection = Animation.spring(response: 0.36, dampingFraction: 0.87)
        static let press = Animation.spring(response: 0.27, dampingFraction: 0.64)
        /// Something arrives and settles with a little life.
        static let pop = Animation.spring(response: 0.39, dampingFraction: 0.62)
        /// Quick and smooth, for things that set off.
        static let flow = Animation.spring(response: 0.43, dampingFraction: 0.83)
        /// Figures rolling to a new amount.
        static let count = Animation.spring(response: 0.75, dampingFraction: 0.9)
        /// Travelling icons: sideways and downward ride different springs, which bends the path.
        static let flyX = Animation.spring(response: 0.48, dampingFraction: 0.92)
        static let flyY = Animation.spring(response: 0.51, dampingFraction: 0.78)
        /// A card coming up out of the wallet. It stands still at the top, where it changes hands.
        /// Slows down evenly, like anything thrown upwards.
        static let rise = Animation.timingCurve(0.33, 0.67, 0.67, 1, duration: riseTime)
        static let riseTime = 0.24
        /// The way back home. Unlike a spring it ends at a known moment, when the original takes over again.
        static let homeX = Animation.timingCurve(0.5, 0, 0.5, 1, duration: homeTime)
        static let homeY = Animation.timingCurve(0.38, 0, 0.42, 1, duration: homeTime)
        static let homeTime = 0.4
    }

    /// Waits between two steps of an animation.
    static func pause(_ seconds: Double) async {
        try? await Task.sleep(for: .seconds(seconds))
    }

    /// Spacing scale. Inside a group use the small steps, between groups the large ones.
    enum Space {
        static let xs: CGFloat = 4
        static let s: CGFloat = 8
        static let m: CGFloat = 12
        static let l: CGFloat = 16
        static let xl: CGFloat = 24
        static let xxl: CGFloat = 40
    }

    // MARK: - Accent (user-selectable in Settings)

    static let defaultAccentHex = "#007AFF"

    static let accentPresets: [(zh: String, en: String, hex: String)] = [
        ("蓝色", "Blue", "#007AFF"),
        ("海蓝", "Ocean", "#0F7DBE"),
        ("湖水青", "Teal", "#0E8A9E"),
        ("靛蓝", "Indigo", "#4F46E5"),
        ("经典紫", "Purple", "#7C3AED"),
        ("玫红", "Rose", "#E11D48"),
        ("活力橙", "Orange", "#F97316"),
        ("森林绿", "Green", "#16A34A"),
        ("石墨", "Graphite", "#334155"),
    ]

    static var accentHex: String {
        UserDefaults.standard.string(forKey: AppSettings.themeColorKey) ?? defaultAccentHex
    }

    static var accent: Color { accent(hex: accentHex) }

    /// The chosen color, lifted in dark mode so that black or deep blue text stays readable there.
    static func accent(hex: String) -> Color {
        once("accent" + hex) {
            shade(of: UIColor(Color(hex: hex)), light: { ($0, $1, $2) }, dark: { ($0, $2 > 0.8 ? $1 * 0.96 : $1 * 0.72, max($2, 0.86)) })
        }
    }

    /// Text on top of the accent: white, or near-black when the accent itself is light.
    static var onAccent: Color {
        let hex = accentHex
        let base = UIColor(accent(hex: hex))
        return once("onAccent" + hex) {
            Color(uiColor: UIColor { traits in
                var r: CGFloat = 0, g: CGFloat = 0, b: CGFloat = 0, a: CGFloat = 0
                base.resolvedColor(with: traits).getRed(&r, green: &g, blue: &b, alpha: &a)
                return 0.299 * r + 0.587 * g + 0.114 * b > 0.72 ? UIColor(white: 0.08, alpha: 1) : .white
            })
        }
    }

    private static let made = OSAllocatedUnfairLock(initialState: [String: Color]())

    /// Hands out the same object every time. SwiftUI takes a new one for a change, and would animate text whose color
    /// hasn't changed at all.
    private static func once(_ key: String, make: @Sendable () -> Color) -> Color {
        made.withLock { colors in
            if let color = colors[key] { return color }
            let color = make()
            colors[key] = color
            return color
        }
    }

    private typealias HSB = @Sendable (CGFloat, CGFloat, CGFloat) -> (CGFloat, CGFloat, CGFloat)

    private static func shade(of color: UIColor, light: @escaping HSB, dark: @escaping HSB) -> Color {
        var h: CGFloat = 0, s: CGFloat = 0, b: CGFloat = 0, a: CGFloat = 0
        color.getHue(&h, saturation: &s, brightness: &b, alpha: &a)
        let base = (h, s, b)
        return Color(uiColor: UIColor { traits in
            let (hue, saturation, brightness) = (traits.userInterfaceStyle == .dark ? dark : light)(base.0, base.1, base.2)
            return UIColor(
                hue: (hue + 1).truncatingRemainder(dividingBy: 1),
                saturation: min(max(saturation, 0), 1),
                brightness: min(max(brightness, 0), 1),
                alpha: 1
            )
        })
    }

    // MARK: - Surfaces

    /// Behind everything.
    static let page = Color(light: "#F5F5F7", dark: "#000000")
    /// Forms and sheets share the page color.
    static let canvas = page
    /// Tiles and list groups.
    static let surface = Color(light: "#FFFFFF", dark: "#1C1C1E")
    /// Quiet shapes: idle bars, search fields, the wallet.
    static let fill = Color(light: "#E8E8ED", dark: "#2C2C2E")

    // Text below the primary color.
    static let secondary = Color(light: "#6E6E73", dark: "#98989F")
    static let tertiary = Color(light: "#AEAEB2", dark: "#636366")

    static let hairline = Color(uiColor: .separator)

    static let swatches = [
        "#6366F1", "#8B5CF6", "#EC4899", "#F43F5E", "#EF4444", "#F97316",
        "#F59E0B", "#84CC16", "#22C55E", "#10B981", "#14B8A6", "#06B6D4",
        "#0EA5E9", "#3B82F6", "#1E293B", "#64748B",
    ]

    static let symbols = [
        "creditcard.fill", "play.rectangle.fill", "tv.fill", "film.fill", "music.note", "headphones",
        "sparkles", "brain.head.profile", "cpu.fill", "terminal.fill", "chevron.left.forwardslash.chevron.right", "paintbrush.pointed.fill",
        "icloud.fill", "externaldrive.fill", "lock.shield.fill", "key.fill", "gamecontroller.fill", "trophy.fill",
        "book.fill", "newspaper.fill", "graduationcap.fill", "character.book.closed.fill", "heart.fill", "figure.run",
        "dumbbell.fill", "leaf.fill", "cart.fill", "bag.fill", "car.fill", "fork.knife",
        "house.fill", "bolt.fill", "wifi", "phone.fill", "envelope.fill", "camera.fill",
        "photo.fill", "globe", "airplane", "pawprint.fill", "gift.fill", "star.fill",
    ]

    static var paymentMethods: [String] {
        [
            L10n.t("支付宝", "Alipay"),
            L10n.t("微信支付", "WeChat Pay"),
            "Apple Pay",
            L10n.t("Apple ID 余额", "Apple ID balance"),
            L10n.t("信用卡", "Credit card"),
            L10n.t("储蓄卡", "Debit card"),
            "PayPal",
        ]
    }
}

struct CardBackground: ViewModifier {
    var padding: CGFloat = 16

    func body(content: Content) -> some View {
        content
            .padding(padding)
            .frame(maxWidth: .infinity, alignment: .leading)
            .background(Theme.surface, in: RoundedRectangle(cornerRadius: Theme.cornerRadius, style: .continuous))
    }
}

extension View {
    /// A tile: plain white, large corners, a shadow you feel more than see.
    func tile() -> some View {
        background {
            RoundedRectangle(cornerRadius: Theme.cornerRadius, style: .continuous)
                .fill(Theme.surface)
                .shadow(color: .black.opacity(0.045), radius: 10, y: 6)
        }
    }

    /// A row inside a tile brings its own share of the white, so that a long press lifts a whole tile.
    func tileRow(isFirst: Bool, isLast: Bool) -> some View {
        let (top, bottom) = (isFirst ? Theme.cornerRadius : 0, isLast ? Theme.cornerRadius : 0)
        return background(Theme.surface, in: UnevenRoundedRectangle(
            topLeadingRadius: top, bottomLeadingRadius: bottom, bottomTrailingRadius: bottom, topTrailingRadius: top, style: .continuous
        ))
    }

    /// How a long press lifts it off the page. Goes right before `contextMenu`.
    func liftsAsTile(cornerRadius: CGFloat = 24) -> some View {
        contentShape(.contextMenuPreview, RoundedRectangle(cornerRadius: cornerRadius, style: .continuous))
    }

    func card(padding: CGFloat = 16) -> some View {
        modifier(CardBackground(padding: padding))
    }

    /// For buttons that float at the bottom: what scrolls below them fades out instead of running underneath.
    func fadesContentBehind(_ color: Color) -> some View {
        background {
            LinearGradient(
                stops: [.init(color: color.opacity(0), location: 0), .init(color: color.opacity(0.92), location: 0.45), .init(color: color, location: 1)],
                startPoint: .top, endPoint: .bottom
            )
            .padding(.top, -36)
            .ignoresSafeArea(edges: .bottom)
            .allowsHitTesting(false)
        }
    }

    /// Blurs whatever scrolls up towards the clock and the buttons there, stronger the closer it gets.
    func softTopEdge(height: CGFloat, isVisible: Bool = true) -> some View {
        overlay(alignment: .top) {
            Rectangle()
                .fill(.ultraThinMaterial)
                .mask {
                    LinearGradient(stops: [.init(color: .black, location: 0.45), .init(color: .clear, location: 1)], startPoint: .top, endPoint: .bottom)
                }
                .ignoresSafeArea(edges: .top)
                .frame(height: height)
                .opacity(isVisible ? 1 : 0)
                .animation(.easeOut(duration: 0.2), value: isVisible)
                .allowsHitTesting(false)
        }
    }

    private func frosted<S: Shape>(in shape: S) -> some View {
        background(.regularMaterial, in: shape)
            .overlay { shape.stroke(.white.opacity(0.25), lineWidth: 0.5) }
            .shadow(color: .black.opacity(0.10), radius: 14, y: 5)
    }

    /// Liquid Glass where the system has it, frosted glass before that.
    @ViewBuilder
    func floatingGlass<S: Shape>(in shape: S) -> some View {
        #if compiler(>=6.2)
        if #available(iOS 26.0, *) {
            glassEffect(.regular.interactive(), in: shape)
        } else {
            frosted(in: shape)
        }
        #else
        // Older Xcode versions don't know Liquid Glass yet.
        frosted(in: shape)
        #endif
    }

    /// A sheet that grows out of the round button that opened it, where the system supports it.
    @ViewBuilder
    func zoomSource(id: String, in namespace: Namespace.ID, radius: CGFloat) -> some View {
        if #available(iOS 26.0, *) {
            matchedTransitionSource(id: id, in: namespace)
        } else if #available(iOS 18.0, *) {
            // Cuts the button off at its square frame, shadow included, unless told otherwise.
            matchedTransitionSource(id: id, in: namespace) { source in
                source
                    .clipShape(RoundedRectangle(cornerRadius: radius, style: .continuous))
                    .shadow(color: .black.opacity(0.10), radius: 14, y: 5)
            }
        } else {
            self
        }
    }

    @ViewBuilder
    func zoomDestination(id: String, in namespace: Namespace.ID) -> some View {
        if #available(iOS 18.0, *) { navigationTransition(.zoom(sourceID: id, in: namespace)) } else { self }
    }
}
