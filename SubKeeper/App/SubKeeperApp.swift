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
        // Once a second as long as the main thread is alive.
        let beat = FileManager.default.temporaryDirectory.appending(path: "heartbeat")
        try? FileManager.default.removeItem(at: beat)
        RunLoop.main.add(Timer(timeInterval: 1, repeats: true) { _ in try? Data().write(to: beat) }, forMode: .common)
    }

    var body: some Scene {
        WindowGroup {
            RootView()
                .environment(ExchangeRateStore.shared)
        }
        .modelContainer(for: Subscription.self)
    }
}
