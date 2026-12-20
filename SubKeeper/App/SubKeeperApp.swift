import SwiftData
import SwiftUI

@main
struct SubKeeperApp: App {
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
