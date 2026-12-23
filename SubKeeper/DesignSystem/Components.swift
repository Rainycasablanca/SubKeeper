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
                        glyph
                    } else {
                        RoundedRectangle(cornerRadius: size * 0.28, style: .continuous)
                            .fill(LinearGradient(colors: [.white.opacity(0.28), .clear], startPoint: .top, endPoint: .bottom))
                        glyph
                    }
                }
                .clipShape(RoundedRectangle(cornerRadius: size * 0.28, style: .continuous))
                .frame(width: size, height: size)
                .shadow(color: .black.opacity(0.10), radius: size * 0.08, y: size * 0.04)
                .accessibilityHidden(true)
        }
    }

    @ViewBuilder
    private var glyph: some View {
        if let asset = BrandLogo.assetName(for: icon), UIImage(named: asset) != nil {
            Image(asset)
                .resizable()
                .scaledToFill()
        } else if Self.isSymbol(icon) {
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

    static func isSymbol(_ name: String) -> Bool {
        !name.hasPrefix("logo:") && !name.hasPrefix("card:") && name.count > 2 && UIImage(systemName: name) != nil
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

struct SectionHeader<Trailing: View>: View {
    let title: String
    var subtitle: String?
    @ViewBuilder var trailing: Trailing

    var body: some View {
        HStack(alignment: .firstTextBaseline) {
            Text(title)
                .font(.title3.weight(.semibold))
            if let subtitle {
                Text(subtitle)
                    .font(.subheadline)
                    .foregroundStyle(.secondary)
            }
            Spacer()
            trailing
        }
        .padding(.horizontal, 4)
    }
}

extension SectionHeader where Trailing == EmptyView {
    init(title: String, subtitle: String? = nil) {
        self.title = title
        self.subtitle = subtitle
        self.trailing = EmptyView()
    }
}

struct Badge: View {
    let text: String
    var color: Color = Theme.accent
    var systemImage: String?

    var body: some View {
        HStack(spacing: 3) {
            if let systemImage {
                Image(systemName: systemImage)
            }
            Text(text)
        }
        .font(.caption2.weight(.semibold))
        .padding(.horizontal, 7)
        .padding(.vertical, 3)
        .foregroundStyle(color)
        .background(color.opacity(0.10), in: Capsule())
    }
}

struct FilterChip: View {
    let title: String
    var systemImage: String?
    var color: Color = Theme.accent
    let isSelected: Bool
    let action: () -> Void

    var body: some View {
        Button(action: action) {
            HStack(spacing: 5) {
                if let systemImage {
                    Image(systemName: systemImage)
                        .font(.caption)
                        .foregroundStyle(isSelected ? AnyShapeStyle(.white.opacity(0.85)) : AnyShapeStyle(.secondary))
                }
                Text(title)
                    .font(.subheadline.weight(isSelected ? .semibold : .regular))
            }
            .padding(.horizontal, 12)
            .padding(.vertical, 7)
            .foregroundStyle(isSelected ? .white : .primary)
            .background {
                Capsule().fill(isSelected ? color : Theme.surface)
            }
        }
        .buttonStyle(.plain)
        .animation(Theme.Motion.selection, value: isSelected)
    }
}

/// Days-until label. Only the next three days get a color; everything else stays quiet.
struct DueLabel: View {
    let date: Date

    var body: some View {
        let days = Calendar.current.daysBetween(.now, date)
        Text(DateText.relative(date))
            .font(.caption.weight(days <= 3 ? .semibold : .regular))
            .foregroundStyle(days <= 1 ? AnyShapeStyle(Tone.urgent) : (days <= 3 ? AnyShapeStyle(Tone.soon) : AnyShapeStyle(.secondary)))
    }
}

/// Status colors, a step quieter than the system red and orange.
enum Tone {
    static let urgent = Color(light: "#B8433A", dark: "#E8857C")
    static let soon = Color(light: "#A66A1B", dark: "#DDA75B")
}

/// An amount set like print: serif figures, with a smaller symbol and cents.
struct AmountText: View {
    let amount: Double
    let code: String
    var size: CGFloat = 40

    var body: some View {
        let text = Money.format(amount, code: code)
        let symbol = Money.symbol(for: code)
        let negative = text.hasPrefix("-")
        let digits = text.dropFirst((negative ? 1 : 0) + symbol.count)
        let parts = digits.split(separator: ".", maxSplits: 1)
        let small = Font.system(size: size * 0.52, weight: .regular, design: .serif)
        let lift = size * 0.02
        (
            Text((negative ? "-" : "") + symbol + "\u{2009}").font(small).baselineOffset(lift)
                + Text(String(parts.first ?? "")).font(.system(size: size, weight: .regular, design: .serif))
                + Text(parts.count > 1 ? "." + parts[1] : "").font(small).baselineOffset(lift)
        )
        .contentTransition(.numericText())
        .lineLimit(1)
        .minimumScaleFactor(0.5)
        .accessibilityLabel(text)
    }
}

/// Fine interlaced waves, like the engraving on a banknote. Drawn once, very faintly, on the statement card.
struct EngravedPattern: View {
    var body: some View {
        Canvas { context, size in
            let lines = 26
            for i in 0..<lines {
                let t = Double(i) / Double(lines - 1)
                var path = Path()
                var x = 0.0
                while x <= size.width {
                    let u = x / size.width
                    let envelope = sin(.pi * u) * 0.5 + 0.5
                    let y = size.height * (0.5 + (t - 0.5) * 1.5 * envelope)
                        + sin(u * .pi * 3 + t * .pi * 2) * size.height * 0.13
                        + sin(u * .pi * 7 - t * .pi) * size.height * 0.025
                    if x == 0 { path.move(to: CGPoint(x: x, y: y)) } else { path.addLine(to: CGPoint(x: x, y: y)) }
                    x += 4
                }
                context.stroke(path, with: .color(.white.opacity(0.10)), lineWidth: 0.6)
            }
        }
        .allowsHitTesting(false)
        .accessibilityHidden(true)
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
