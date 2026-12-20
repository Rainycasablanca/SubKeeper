import SwiftUI

enum Theme {
    static let cornerRadius: CGFloat = 22

    static var heroGradient: LinearGradient {
        LinearGradient(
            colors: [Color(hex: "#4F46E5"), Color(hex: "#7C3AED"), Color(hex: "#C026D3")],
            startPoint: .topLeading,
            endPoint: .bottomTrailing
        )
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
