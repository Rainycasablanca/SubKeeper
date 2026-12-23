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

    /// Teal from the app icon.
    static let defaultAccentHex = "#0E8A9E"

    static let accentPresets: [(zh: String, en: String, hex: String)] = [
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

    static var accent: Color { Color(hex: accentHex) }

    // MARK: - Surfaces

    /// Page background: a neutral that leans slightly toward the accent, so the whole app shares one temperature.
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

    /// Deep ink made from the accent: the one saturated-dark surface in the app, kept for the statement card.
    static var ink: LinearGradient {
        LinearGradient(colors: [inkShade(0.36), inkShade(0.24), inkShade(0.17)], startPoint: .topLeading, endPoint: .bottomTrailing)
    }

    static var inkSolid: Color { inkShade(0.30) }

    private static func inkShade(_ brightness: CGFloat) -> Color {
        var h: CGFloat = 0, s: CGFloat = 0, b: CGFloat = 0, a: CGFloat = 0
        UIColor(accent).getHue(&h, saturation: &s, brightness: &b, alpha: &a)
        // Black stays black, and pale accents still give a dark card.
        return Color(hue: Double(h), saturation: Double(min(s, 0.82)), brightness: Double(min(brightness, max(b, 0.12))))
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
            .background(
                Theme.surface,
                in: RoundedRectangle(cornerRadius: Theme.cornerRadius, style: .continuous)
            )
    }
}

extension View {
    func card(padding: CGFloat = 16) -> some View {
        modifier(CardBackground(padding: padding))
    }
}
