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
                .shadow(color: .black.opacity(0.18), radius: size * 0.1, y: size * 0.05)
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
                .shadow(color: color.opacity(0.28), radius: size * 0.12, y: size * 0.06)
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
                .font(.title3.weight(.bold))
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
        .background(color.opacity(0.14), in: Capsule())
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
                }
                Text(title)
                    .font(.subheadline.weight(.medium))
            }
            .padding(.horizontal, 12)
            .padding(.vertical, 7)
            .foregroundStyle(isSelected ? .white : .primary)
            .background {
                Capsule().fill(isSelected ? AnyShapeStyle(color.gradient) : AnyShapeStyle(Color(.secondarySystemGroupedBackground)))
            }
        }
        .buttonStyle(.plain)
        .animation(.snappy, value: isSelected)
    }
}

/// Days-until label that turns orange as the payment approaches.
struct DueLabel: View {
    let date: Date

    var body: some View {
        let days = Calendar.current.daysBetween(.now, date)
        let color: Color = days <= 1 ? .red : (days <= 3 ? .orange : .secondary)
        Text(DateText.relative(date))
            .font(.caption.weight(.semibold))
            .foregroundStyle(color)
    }
}
