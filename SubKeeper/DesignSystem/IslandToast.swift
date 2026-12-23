import SwiftUI

struct IslandMessage: Equatable, Identifiable {
    let id = UUID()
    let icon: String
    let colorHex: String
    let title: String
    let text: String
}

/// A short confirmation that grows out of the Dynamic Island. Phones without one get it from the top edge.
struct IslandToast: View {
    @Binding var message: IslandMessage?
    let topInset: CGFloat
    let width: CGFloat

    @Environment(\.accessibilityReduceMotion) private var reduceMotion
    @State private var isOpen = false
    @State private var ring: CGFloat = 0
    @State private var check: CGFloat = 0

    private var openWidth: CGFloat { min(width - 28, 372) }
    private var hasIsland: Bool { topInset >= 55 }
    /// The island sits a little lower on the newer, taller status bars.
    private var islandTop: CGFloat { topInset >= 61 ? 14 : 11 }

    var body: some View {
        ZStack(alignment: .top) {
            if let message {
                HStack(spacing: Theme.Space.m) {
                    IconTile(icon: message.icon, colorHex: message.colorHex, size: 44)
                    VStack(alignment: .leading, spacing: 1) {
                        Text(message.title).font(.footnote.weight(.medium)).foregroundStyle(.white.opacity(0.6))
                        Text(message.text).font(.callout.weight(.semibold)).foregroundStyle(.white)
                    }
                    .lineLimit(1)
                    Spacer(minLength: Theme.Space.s)
                    tick
                }
                .padding(.horizontal, 18)
                .frame(width: openWidth)
                .opacity(isOpen ? 1 : 0)
                .blur(radius: isOpen ? 0 : 8)
                .scaleEffect(isOpen ? 1 : 0.6)
                .frame(width: isOpen ? openWidth : hasIsland ? 124 : 180, height: isOpen ? 80 : 36)
                .background(.black, in: Capsule())
                .clipShape(Capsule())
                .offset(y: hasIsland ? islandTop - topInset : isOpen ? 6 : -140)
                .environment(\.colorScheme, .dark)
                .accessibilityElement(children: .combine)
                .task(id: message.id) { await play() }
            }
        }
        .frame(maxWidth: .infinity)
        .allowsHitTesting(false)
    }

    private var tick: some View {
        ZStack {
            Circle().trim(from: 0, to: ring).rotation(.degrees(-90))
                .stroke(Color.green, style: StrokeStyle(lineWidth: 2.6, lineCap: .round))
            Path { path in
                path.move(to: CGPoint(x: 9, y: 15.5))
                path.addLine(to: CGPoint(x: 13.2, y: 19.7))
                path.addLine(to: CGPoint(x: 21.5, y: 11))
            }
            .trim(from: 0, to: check)
            .stroke(Color.green, style: StrokeStyle(lineWidth: 2.6, lineCap: .round, lineJoin: .round))
        }
        .frame(width: 30, height: 30)
    }

    private func play() async {
        (ring, check) = (0, 0)
        withAnimation(reduceMotion ? .easeOut(duration: 0.2) : Theme.Motion.pop) { isOpen = true }
        withAnimation(.easeOut(duration: 0.45).delay(0.25)) { ring = 1 }
        withAnimation(.easeOut(duration: 0.22).delay(0.6)) { check = 1 }
        try? await Task.sleep(for: .seconds(2.3))
        withAnimation(reduceMotion ? .easeOut(duration: 0.2) : Theme.Motion.flow) { isOpen = false }
        try? await Task.sleep(for: .seconds(0.4))
        message = nil
    }
}
