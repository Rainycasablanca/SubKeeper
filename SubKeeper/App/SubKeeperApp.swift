import SwiftData
import SwiftUI

@main
struct SubKeeperApp: App {
    @State private var showsSplash = Self.startsWithSplash

    /// CI passes `-skipSplash YES` so a slow simulator never photographs the splash instead of the screen.
    private static var startsWithSplash: Bool {
        #if DEBUG
        !UserDefaults.standard.bool(forKey: "skipSplash")
        #else
        true
        #endif
    }

    init() {
        ExchangeRateStore.bootstrapFallbackRates()
    }

    var body: some Scene {
        WindowGroup {
            ZStack {
                RootView()
                if showsSplash {
                    SplashView { showsSplash = false }
                        .zIndex(1)
                }
            }
            .environment(ExchangeRateStore.shared)
        }
        .modelContainer(for: Subscription.self)
    }
}
