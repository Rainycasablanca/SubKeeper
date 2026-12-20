import SwiftData
import SwiftUI

@main
struct SubKeeperApp: App {
    @State private var showsSplash = true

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
