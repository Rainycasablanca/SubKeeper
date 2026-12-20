import SwiftUI
import UIKit

enum Theme {
    static let cornerRadius: CGFloat = 22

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

    /// Three-stop gradient built from the accent: a slightly deeper shade, the accent, then a lighter neighbouring hue.
    static var heroGradient: LinearGradient {
        LinearGradient(
            colors: [shifted(hue: -0.03, brightness: -0.12), accent, shifted(hue: 0.05, brightness: 0.08)],
            startPoint: .topLeading,
            endPoint: .bottomTrailing
        )
    }

    private static func shifted(hue dh: CGFloat, brightness db: CGFloat) -> Color {
        var h: CGFloat = 0, s: CGFloat = 0, b: CGFloat = 0, a: CGFloat = 0
        UIColor(accent).getHue(&h, saturation: &s, brightness: &b, alpha: &a)
        let hue = (h + dh + 1).truncatingRemainder(dividingBy: 1)
        return Color(hue: Double(hue), saturation: Double(s), brightness: Double(min(max(b + db, 0), 1)))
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
                Color(.secondarySystemGroupedBackground),
                in: RoundedRectangle(cornerRadius: Theme.cornerRadius, style: .continuous)
            )
    }
}

extension View {
    func card(padding: CGFloat = 16) -> some View {
        modifier(CardBackground(padding: padding))
    }
}
