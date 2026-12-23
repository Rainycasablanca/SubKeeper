import SwiftUI
import UIKit

enum Theme {
    static let cornerRadius: CGFloat = 24

    /// One spring per role, so everything that does the same job moves the same way.
    enum Motion {
        /// Whole blocks and theme changes: calm, never overshoots.
        static let calm = Animation.spring(response: 0.51, dampingFraction: 1)
        /// A selection sliding to its new place.
        static let selection = Animation.spring(response: 0.36, dampingFraction: 0.87)
        static let press = Animation.spring(response: 0.27, dampingFraction: 0.64)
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

    static let defaultAccentHex = "#0F7DBE"

    static let accentPresets: [(zh: String, en: String, hex: String)] = [
        ("河水蓝", "River", "#0F7DBE"),
        ("湖水青", "Teal", "#0E8A9E"),
        ("天空蓝", "Blue", "#007AFF"),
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
        shade(of: UIColor(Color(hex: hex)), light: { ($0, $1, $2) }, dark: { ($0, $1 * 0.72, max($2, 0.86)) })
    }

    // MARK: - Water

    /// The river's gradient, from the present into the distance: deep, clear, pale.
    /// Everything comes from the chosen color, so black gives ink and rose gives rose.
    static var water: [Color] {
        let base = UIColor(Color(hex: accentHex))
        return [
            shade(of: base, light: { ($0 + 0.009, $1, $2 * 0.96) }, dark: { ($0 + 0.004, $1 * 0.92, max($2, 0.66)) }),
            shade(of: base, light: { ($0 - 0.011, $1 * 0.94, $2 + (1 - $2) * 0.17) }, dark: { ($0 - 0.006, $1 * 0.92, max($2, 0.66) * 0.80) }),
            shade(of: base, light: { ($0 - 0.020, $1 * 0.46, $2 + (1 - $2) * 0.52) }, dark: { ($0 - 0.010, $1 * 0.88, max($2, 0.66) * 0.46) }),
        ]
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

    /// Behind everything: a pale stone, so the white dial stands out from it, or near-black at night.
    static let page = Color(light: "#F1F4F6", dark: "#0A0E12")

    // The dial: light from the upper left, a thin rim, a soft shadow on the page.
    static let dialLight = Color(light: "#FFFFFF", dark: "#20272E")
    static let dialShade = Color(light: "#EAEFF2", dark: "#12171C")
    static let dialRim = Color(uiColor: UIColor { UIColor(white: 1, alpha: $0.userInterfaceStyle == .dark ? 0.07 : 0.9) })
    static let dialShadow = Color(uiColor: UIColor {
        $0.userInterfaceStyle == .dark ? UIColor(white: 0, alpha: 0.6) : UIColor(red: 0.06, green: 0.2, blue: 0.31, alpha: 0.20)
    })

    /// Solid controls that must not compete with the water.
    static let button = Color(light: "#101820", dark: "#EDF2F6")
    static let buttonText = Color(light: "#FFFFFF", dark: "#101820")

    /// Background of forms and sheets: a neutral that leans slightly toward the accent, so the whole app shares one temperature.
    static var canvas: Color { tinted(light: 0.957, dark: 0.045, amount: 0.022) }

    /// Cards and list groups.
    static var surface: Color { tinted(light: 1, dark: 0.105, amount: 0.012) }

    static let hairline = Color.primary.opacity(0.09)

    private static func tinted(light: CGFloat, dark: CGFloat, amount: CGFloat) -> Color {
        let tint = UIColor(accent)
        return Color(uiColor: UIColor { traits in
            let base = traits.userInterfaceStyle == .dark ? dark : light
            var r: CGFloat = 0, g: CGFloat = 0, b: CGFloat = 0, a: CGFloat = 0
            tint.getRed(&r, green: &g, blue: &b, alpha: &a)
            func mix(_ channel: CGFloat) -> CGFloat { min(1, base * (1 - amount) + channel * amount + (base == 1 ? amount : 0)) }
            return UIColor(red: mix(r), green: mix(g), blue: mix(b), alpha: 1)
        })
    }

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

    /// Liquid Glass where the system has it, a plain material before that.
    @ViewBuilder
    func floatingGlass<S: Shape>(in shape: S) -> some View {
        if #available(iOS 26.0, *) {
            glassEffect(.regular.interactive(), in: shape)
        } else {
            background(.regularMaterial, in: shape)
                .shadow(color: .black.opacity(0.10), radius: 14, y: 5)
        }
    }

    /// What floats on the river grows into its own page, where the system supports it.
    @ViewBuilder
    func zoomSource(id: String, in namespace: Namespace.ID) -> some View {
        if #available(iOS 18.0, *) { matchedTransitionSource(id: id, in: namespace) } else { self }
    }

    @ViewBuilder
    func zoomDestination(id: String, in namespace: Namespace.ID) -> some View {
        if #available(iOS 18.0, *) { navigationTransition(.zoom(sourceID: id, in: namespace)) } else { self }
    }
}
