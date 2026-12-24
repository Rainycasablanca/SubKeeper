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
            RoundedRectangle(cornerRadius: size * 0.226, style: .continuous)
                .fill(showsLogo ? Color.clear : color)
                .overlay {
                    if showsLogo {
                        IconGlyph(icon: icon, size: size)
                    } else {
                        RoundedRectangle(cornerRadius: size * 0.226, style: .continuous)
                            .fill(LinearGradient(colors: [.white.opacity(0.28), .clear], startPoint: .top, endPoint: .bottom))
                        IconGlyph(icon: icon, size: size)
                    }
                }
                .clipShape(RoundedRectangle(cornerRadius: size * 0.226, style: .continuous))
                .frame(width: size, height: size)
                .shadow(color: .black.opacity(0.13), radius: size * 0.11, y: size * 0.07)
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
                .font(.subheadline.weight(.medium))
                .foregroundStyle(isSelected ? Theme.onAccent : Color.primary)
                .padding(.horizontal, 14)
                .frame(height: 38)
                .background(isSelected ? Theme.accent : Theme.surface, in: Capsule())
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

/// The one figure a page is about: large whole units, a small currency sign, quiet cents.
struct AmountDisplay: View {
    let amount: Double
    let code: String
    var size: CGFloat = 70

    struct Parts: Equatable {
        var symbol: String
        var whole: String
        var cents: String

        init(_ amount: Double, code: String) {
            let text = Money.format(amount, code: code)
            let digits = text.firstIndex { $0.isNumber } ?? text.startIndex
            let point = text.lastIndex(of: ".") ?? text.endIndex
            symbol = String(text[..<digits])
            whole = String(text[digits..<point])
            cents = String(text[point...])
        }
    }

    var body: some View {
        let parts = Parts(amount, code: code)
        // Long amounts step down as a whole, so the three sizes keep their proportions.
        let size = self.size * (parts.whole.count > 7 ? 0.74 : parts.whole.count > 5 ? 0.88 : 1)
        HStack(alignment: .firstTextBaseline, spacing: 0) {
            Text(parts.symbol)
                .font(.system(size: size * 0.56, weight: .semibold))
                .padding(.trailing, size * 0.03)
            Text(parts.whole)
                .font(.system(size: size, weight: .semibold))
                .tracking(-size * 0.03)
                .contentTransition(.numericText(value: amount))
            Text(parts.cents)
                .font(.system(size: size * 0.56, weight: .semibold))
                .foregroundStyle(Theme.tertiary)
                .contentTransition(.numericText(value: amount))
        }
        .lineLimit(1)
        .fixedSize()
        .accessibilityElement(children: .ignore)
        .accessibilityLabel(Money.format(amount, code: code))
    }
}

/// A card face that always fills the given width, for the wallet and the detail page.
struct CardArt: View {
    let icon: String
    let width: CGFloat

    static func height(for width: CGFloat) -> CGFloat { width / 1.586 }

    /// Never larger than the issuer's own picture can take without going soft.
    static func displayWidth(for icon: String) -> CGFloat {
        guard let image = BrandLogo.cardImage(for: icon) else { return 0 }
        return min(max(image.size.width * image.scale / 1.6, 190), 256)
    }

    var body: some View {
        if let image = BrandLogo.cardImage(for: icon) {
            let shape = RoundedRectangle(cornerRadius: width * 0.046, style: .continuous)
            Image(uiImage: image)
                .resizable()
                .interpolation(.high)
                .scaledToFill()
                // An upright design shows its upper part.
                .frame(width: width, height: Self.height(for: width), alignment: .top)
                .clipShape(shape)
                .overlay { shape.strokeBorder(.white.opacity(0.28), lineWidth: 0.7) }
                .contentShape(shape)
                .accessibilityHidden(true)
        }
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
            .scaleEffect(configuration.isPressed && !reduceMotion ? 0.965 : 1)
            .opacity(configuration.isPressed && reduceMotion ? 0.7 : 1)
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

// MARK: - Page building blocks

/// A page of the home screen: scrolls under the clock and the bar at the bottom.
struct PageScroll<Content: View>: View {
    @ViewBuilder let content: Content
    @Environment(Deck.self) private var deck

    var body: some View {
        ScrollViewReader { scroller in
            ScrollView {
                VStack(alignment: .leading, spacing: 0) { content }
                    .padding(.top, 5)
                    .frame(maxWidth: HomeView.maxWidth)
                    .frame(maxWidth: .infinity)
                    .id("page")
            }
            .screenshotAnchor()
            .scrollDismissesKeyboard(.immediately)
            .dynamicTypeSize(...DynamicTypeSize.xxLarge)
            .safeAreaInset(edge: .bottom, spacing: 0) { Color.clear.frame(height: 92) }
            .overlay(alignment: .top) {
                // Content fades out under the clock.
                ZStack(alignment: .top) {
                    Theme.page.ignoresSafeArea(edges: .top).frame(height: 0)
                    LinearGradient(colors: [Theme.page, Theme.page.opacity(0)], startPoint: .top, endPoint: .bottom).frame(height: 10)
                }
                // Out of the way of a card on its way out of the wallet, or it would cut off the card's top.
                .opacity(deck.lifted == nil ? 1 : 0)
                .animation(deck.lifted == nil ? .easeIn(duration: 0.25).delay(0.15) : .easeOut(duration: 0.08), value: deck.lifted)
                .allowsHitTesting(false)
            }
            .onChange(of: deck.topCalls) { withAnimation(Theme.Motion.calm) { scroller.scrollTo("page", anchor: .top) } }
        }
    }
}

/// A round glass button.
struct CircleButton: View {
    let symbol: String
    let label: String
    let action: () -> Void

    var body: some View {
        Button(action: action) { CircleLabel(symbol: symbol) }
            .buttonStyle(PressableStyle())
            .accessibilityLabel(label)
    }
}

struct CircleLabel: View {
    let symbol: String

    var body: some View {
        Image(systemName: symbol)
            .font(.system(size: 17, weight: .medium))
            // Not `.primary`: inside a menu that would mean the accent color.
            .foregroundStyle(Color.primary)
            .contentTransition(.symbolEffect(.replace))
            .frame(width: 44, height: 44)
            .contentShape(Circle())
            .floatingGlass(in: Circle())
    }
}

/// The one thing to do on a page.
struct PrimaryButton: View {
    let title: String
    let action: () -> Void

    var body: some View {
        Button(action: action) {
            Text(title)
                .font(.headline)
                .foregroundStyle(Theme.onAccent)
                .frame(maxWidth: .infinity)
                .frame(height: 54)
                .background(Theme.accent, in: Capsule())
        }
        .buttonStyle(PressableStyle())
    }
}

extension View {
    func pageCaption() -> some View {
        font(.subheadline.weight(.semibold)).foregroundStyle(Theme.secondary).monospacedDigit().lineLimit(1).frame(minHeight: 44)
    }

    func pageTitle() -> some View {
        font(.system(size: 38, weight: .semibold)).tracking(-0.4).lineLimit(1).minimumScaleFactor(0.7).accessibilityAddTraits(.isHeader)
    }

    func pageLead() -> some View {
        font(.headline).lineSpacing(3).fixedSize(horizontal: false, vertical: true)
    }
}

// MARK: - Sideways drags

enum SidewaysDrag {
    /// Where the finger is, and how far it has come.
    case moved(to: CGPoint, by: CGSize)
    /// Lifted this far along, and headed for there.
    case ended(at: CGFloat, toward: CGFloat)
    /// Taken away by the system.
    case cancelled
}

extension View {
    /// Only begins when the finger sets off sideways. Up and down still scrolls the page, even from the same spot,
    /// and a button underneath doesn't take the end of the drag for a tap.
    /// `fromLeftEdge` is for going back: anywhere else the finger belongs to what it touches.
    @ViewBuilder
    func onSidewaysDrag(fromLeftEdge: Bool = false, _ action: @escaping (SidewaysDrag) -> Void) -> some View {
        if #available(iOS 18.0, *) {
            gesture(SidewaysPan(fromLeftEdge: fromLeftEdge, action: action))
        } else {
            modifier(SidewaysDragBefore18(fromLeftEdge: fromLeftEdge, action: action))
        }
    }
}

/// How close to the edge of the screen a finger has to set off to go back.
private let edgeWidth: CGFloat = 30

@available(iOS 18.0, *)
private struct SidewaysPan: UIGestureRecognizerRepresentable {
    let fromLeftEdge: Bool
    let action: (SidewaysDrag) -> Void

    final class Coordinator: NSObject, UIGestureRecognizerDelegate {
        let fromLeftEdge: Bool
        /// Always the newest one. An older one would still see the page as it was when it opened.
        var action: (SidewaysDrag) -> Void

        init(fromLeftEdge: Bool, action: @escaping (SidewaysDrag) -> Void) {
            self.fromLeftEdge = fromLeftEdge
            self.action = action
        }

        func gestureRecognizerShouldBegin(_ recognizer: UIGestureRecognizer) -> Bool {
            guard let pan = recognizer as? UIPanGestureRecognizer else { return true }
            let velocity = pan.velocity(in: nil)
            guard abs(velocity.x) > abs(velocity.y) else { return false }
            return !fromLeftEdge || (velocity.x > 0 && pan.location(in: nil).x - pan.translation(in: nil).x < edgeWidth)
        }
    }

    func makeCoordinator(converter: CoordinateSpaceConverter) -> Coordinator { Coordinator(fromLeftEdge: fromLeftEdge, action: action) }

    func makeUIGestureRecognizer(context: Context) -> UIPanGestureRecognizer {
        let pan = UIPanGestureRecognizer()
        pan.maximumNumberOfTouches = 1
        pan.delegate = context.coordinator
        return pan
    }

    func updateUIGestureRecognizer(_ pan: UIPanGestureRecognizer, context: Context) { context.coordinator.action = action }

    func handleUIGestureRecognizerAction(_ pan: UIPanGestureRecognizer, context: Context) {
        let action = context.coordinator.action
        let moved = pan.translation(in: pan.view)
        switch pan.state {
        case .began, .changed: action(.moved(to: context.converter.localLocation, by: CGSize(width: moved.x, height: moved.y)))
        case .ended: action(.ended(at: moved.x, toward: moved.x + pan.velocity(in: pan.view).x * 0.25))
        case .cancelled, .failed: action(.cancelled)
        default: break
        }
    }
}

/// iOS 17 has no way to use UIKit's own recognizers here, but there scrolling wins over a drag all by itself.
private struct SidewaysDragBefore18: ViewModifier {
    private enum Grip { case undecided, sideways, other }

    let fromLeftEdge: Bool
    let action: (SidewaysDrag) -> Void
    @GestureState private var grip = Grip.undecided

    func body(content: Content) -> some View {
        content
            .simultaneousGesture(
                DragGesture(minimumDistance: 10)
                    .updating($grip) { value, grip, _ in
                        guard grip == .undecided else { return }
                        let isSideways = abs(value.translation.width) > abs(value.translation.height)
                        grip = isSideways && (!fromLeftEdge || value.startLocation.x < edgeWidth) ? .sideways : .other
                    }
                    .onChanged { if grip == .sideways { action(.moved(to: $0.location, by: $0.translation)) } }
                    .onEnded { if grip == .sideways { action(.ended(at: $0.translation.width, toward: $0.predictedEndTranslation.width)) } }
            )
            // Also after a regular end, when there is nothing left to undo.
            .onChange(of: grip) { old, new in if old == .sideways, new == .undecided { action(.cancelled) } }
    }
}
