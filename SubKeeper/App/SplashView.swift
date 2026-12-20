import SwiftUI

/// Opening animation shown once per cold launch.
///
/// It starts as an exact copy of the system launch screen (`UILaunchScreen` in Info.plist:
/// `LaunchBackground` color with the `LaunchReceipt` image centered at its natural size),
/// so the hand-off is seamless. The receipt then hops once and the splash fades away.
struct SplashView: View {
    let onFinish: () -> Void

    @Environment(\.accessibilityReduceMotion) private var reduceMotion
    @State private var hop = 0
    @State private var isLeaving = false

    private struct Pose {
        var offsetY: CGFloat = 0
        var scaleX: CGFloat = 1
        var scaleY: CGFloat = 1
        var rotation: Double = 0
    }

    var body: some View {
        ZStack {
            Color("LaunchBackground")
            Image("LaunchReceipt")
                .keyframeAnimator(initialValue: Pose(), trigger: hop) { content, pose in
                    content
                        .rotationEffect(.degrees(pose.rotation))
                        .scaleEffect(x: pose.scaleX, y: pose.scaleY, anchor: .bottom)
                        .offset(y: pose.offsetY)
                } keyframes: { _ in
                    KeyframeTrack(\.offsetY) {
                        LinearKeyframe(0, duration: 0.12)                 // crouch
                        CubicKeyframe(-44, duration: 0.26)                // rise
                        CubicKeyframe(0, duration: 0.22)                  // fall
                        SpringKeyframe(0, duration: 0.3, spring: .bouncy) // settle
                    }
                    KeyframeTrack(\.scaleY) {
                        CubicKeyframe(0.9, duration: 0.12)
                        CubicKeyframe(1.06, duration: 0.2)
                        CubicKeyframe(1, duration: 0.16)
                        CubicKeyframe(0.92, duration: 0.1)                // land
                        SpringKeyframe(1, duration: 0.32, spring: .bouncy)
                    }
                    KeyframeTrack(\.scaleX) {
                        CubicKeyframe(1.07, duration: 0.12)
                        CubicKeyframe(0.96, duration: 0.2)
                        CubicKeyframe(1, duration: 0.16)
                        CubicKeyframe(1.06, duration: 0.1)
                        SpringKeyframe(1, duration: 0.32, spring: .bouncy)
                    }
                    KeyframeTrack(\.rotation) {
                        LinearKeyframe(0, duration: 0.12)
                        CubicKeyframe(-5, duration: 0.26)
                        CubicKeyframe(0, duration: 0.22)
                    }
                }
                .scaleEffect(isLeaving ? 1.15 : 1)
        }
        .ignoresSafeArea()
        .opacity(isLeaving ? 0 : 1)
        .allowsHitTesting(!isLeaving)
        .accessibilityHidden(true)
        .task {
            // Hold briefly on the launch-screen pose, hop once, then fade out.
            try? await Task.sleep(for: .milliseconds(150))
            if !reduceMotion {
                hop += 1
                try? await Task.sleep(for: .milliseconds(900))
            } else {
                try? await Task.sleep(for: .milliseconds(250))
            }
            withAnimation(.easeOut(duration: 0.35)) { isLeaving = true }
            try? await Task.sleep(for: .milliseconds(350))
            onFinish()
        }
    }
}

#Preview {
    SplashView {}
}
