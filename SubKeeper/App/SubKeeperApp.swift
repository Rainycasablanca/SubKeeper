import SwiftData
import SwiftUI

@main
struct SubKeeperApp: App {
    /// CI passes `-skipSplash YES` so a slow simulator never photographs the opening instead of the screen.
    static var startsWithSplash: Bool {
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
            RootView()
                .environment(ExchangeRateStore.shared)
        }
        .modelContainer(for: Subscription.self)
    }
}
