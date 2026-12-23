import SwiftUI
import UIKit

/// Rounded app-icon style tile showing either an SF Symbol or a short monogram.
struct IconTile: View {
    let icon: String
    let colorHex: String
    var size: CGFloat = 44

    var body: some View {
        let color = Color(hex: colorHex)
        if let card = BrandLogo.cardImage(for: icon) {
            // Cards are a bit wider than the square icon tile but centered on the same point,
            // so in lists they line up with the app icons above and below.
            let aspect = card.size.width / max(card.size.height, 1)
            let cardWidth = aspect < 1 ? size * 1.05 * aspect : size * 1.3
            let cardHeight = cardWidth / aspect
            Image(uiImage: card)
                .resizable()
                .scaledToFit()
                .frame(width: cardWidth, height: cardHeight)
                .clipShape(RoundedRectangle(cornerRadius: min(cardWidth, cardHeight) * 0.08, style: .continuous))
                .shadow(color: .black.opacity(0.16), radius: size * 0.08, y: size * 0.04)
                .frame(width: size, height: size)
                .accessibilityHidden(true)
        } else {
            let showsLogo = BrandLogo.assetName(for: icon).flatMap { UIImage(named: $0) } != nil
            RoundedRectangle(cornerRadius: size * 0.28, style: .continuous)
                .fill(showsLogo ? Color.clear : color)
                .overlay {
                    if showsLogo {
                        IconGlyph(icon: icon, size: size)
                    } else {
                        RoundedRectangle(cornerRadius: size * 0.28, style: .continuous)
                            .fill(LinearGradient(colors: [.white.opacity(0.28), .clear], startPoint: .top, endPoint: .bottom))
                        IconGlyph(icon: icon, size: size)
                    }
                }
                .clipShape(RoundedRectangle(cornerRadius: size * 0.28, style: .continuous))
                .frame(width: size, height: size)
                .shadow(color: .black.opacity(0.10), radius: size * 0.08, y: size * 0.04)
                .accessibilityHidden(true)
        }
    }

    static func isSymbol(_ name: String) -> Bool {
        !name.hasPrefix("logo:") && !name.hasPrefix("card:") && name.count > 2 && UIImage(systemName: name) != nil
    }
}

/// What is drawn inside an icon: a brand logo, a symbol or one or two letters.
struct IconGlyph: View {
    let icon: String
    let size: CGFloat

    var body: some View {
        if let asset = BrandLogo.assetName(for: icon), UIImage(named: asset) != nil {
            Image(asset)
                .resizable()
                .scaledToFill()
        } else if IconTile.isSymbol(icon) {
            Image(systemName: icon)
                .font(.system(size: size * 0.44, weight: .semibold))
                .foregroundStyle(.white)
        } else {
            let text = String(icon.prefix(2))
            Text(text)
                .font(.system(size: size * (text.count > 1 ? 0.36 : 0.5), weight: .heavy, design: .rounded))
                .foregroundStyle(.white)
                .minimumScaleFactor(0.5)
                .padding(size * 0.1)
        }
    }
}

/// An icon afloat on the river: round, with a rim in the page color so it reads on any water.
struct RiverBadge: View {
    let icon: String
    let colorHex: String
    let size: CGFloat

    var body: some View {
        IconGlyph(icon: icon, size: size)
            .frame(width: size, height: size)
            .background(Color(hex: colorHex))
            .clipShape(Circle())
            .padding(3)
            .background(Theme.page, in: Circle())
            .accessibilityHidden(true)
    }
}

enum BrandLogo {
    static func assetName(for icon: String) -> String? {
        guard icon.hasPrefix("logo:") else { return nil }
        return "logo-" + icon.dropFirst(5)
    }

    static func cardImage(for icon: String) -> UIImage? {
        guard icon.hasPrefix("card:") else { return nil }
        return UIImage(named: "card-" + icon.dropFirst(5))
    }
}

struct FilterChip: View {
    let title: String
    let isSelected: Bool
    let action: () -> Void

    var body: some View {
        Button(action: action) {
            Text(title)
                .font(.subheadline.weight(isSelected ? .semibold : .regular))
                .foregroundStyle(isSelected ? Theme.buttonText : Color.primary)
                .padding(.horizontal, 14)
                .frame(height: 38)
                .background(isSelected ? Theme.button : Theme.surface, in: Capsule())
                .padding(.vertical, 3)
                .contentShape(Capsule())
        }
        .buttonStyle(.plain)
        .accessibilityAddTraits(isSelected ? .isSelected : [])
    }
}

/// Status colors, a step quieter than the system red and orange.
enum Tone {
    static let urgent = Color(light: "#B8433A", dark: "#E8857C")
    static let soon = Color(light: "#A66A1B", dark: "#DDA75B")
}

/// A headline amount in heavy, tightly set figures.
struct AmountText: View {
    let amount: Double
    let code: String
    var size: CGFloat = 42

    var body: some View {
        Text(Money.format(amount, code: code))
            .font(.system(size: size, weight: .semibold))
            .tracking(-size * 0.034)
            .monospacedDigit()
            .contentTransition(.numericText(value: amount))
            .lineLimit(1)
            .minimumScaleFactor(0.5)
    }
}

/// A real card face at display size. Falls back to nothing when the icon isn't a card.
struct CardFace: View {
    let icon: String
    var width: CGFloat

    var body: some View {
        if let image = BrandLogo.cardImage(for: icon) {
            let aspect = image.size.width / max(image.size.height, 1)
            // Every face gets the same frame height, so portrait cards sit beside landscape ones without jumping.
            let height = width / 1.586
            // Some issuers only publish a small picture. On a page of its own, show it smaller instead of blowing it
            // up into a blur; in the catalog grid it is small enough already.
            let sharp = max(image.size.width, image.size.height) * image.scale / 1.5
            let fit = width < 240 ? 1 : min(1, max(sharp / width, 0.62))
            let faceWidth = (aspect < 1 ? height * aspect : width) * fit
            Image(uiImage: image)
                .resizable()
                .interpolation(.high)
                .scaledToFit()
                .frame(width: faceWidth, height: faceWidth / aspect)
                .clipShape(RoundedRectangle(cornerRadius: width * 0.045, style: .continuous))
                .overlay {
                    RoundedRectangle(cornerRadius: width * 0.045, style: .continuous)
                        .strokeBorder(LinearGradient(colors: [.white.opacity(0.45), .white.opacity(0.05)], startPoint: .topLeading, endPoint: .bottomTrailing), lineWidth: 0.7)
                }
                .shadow(color: .black.opacity(0.20), radius: width * 0.055, y: width * 0.035)
                .frame(width: width, height: height)
                .accessibilityHidden(true)
        }
    }
}

/// Gives a little under the finger. For whole cards and rows, where the default button dims too much.
struct PressableStyle: ButtonStyle {
    @Environment(\.accessibilityReduceMotion) private var reduceMotion

    func makeBody(configuration: Configuration) -> some View {
        configuration.label
            .scaleEffect(configuration.isPressed && !reduceMotion ? 0.98 : 1)
            .opacity(configuration.isPressed ? 0.85 : 1)
            .animation(Theme.Motion.press, value: configuration.isPressed)
    }
}

extension View {
    /// Page background for scrolling screens.
    func canvasBackground() -> some View { background(Theme.canvas.ignoresSafeArea()) }

    /// Debug builds can pass `-anchorBottom YES` so CI also photographs the lower half of a page.
    @ViewBuilder
    func screenshotAnchor() -> some View {
        #if DEBUG
        if UserDefaults.standard.bool(forKey: "anchorBottom") { defaultScrollAnchor(.bottom) } else { self }
        #else
        self
        #endif
    }
}
