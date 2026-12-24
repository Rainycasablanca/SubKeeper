import SwiftData
import SwiftUI

struct RootView: View {
    @Environment(\.modelContext) private var context
    @Environment(\.scenePhase) private var scenePhase
    @Environment(ExchangeRateStore.self) private var rates
    @Query private var subscriptions: [Subscription]
    @AppStorage(AppSettings.reminderMinutesKey) private var reminderMinutes = AppSettings.defaultReminderMinutes
    @AppStorage(AppSettings.languageKey) private var languageRaw = AppLanguage.system.rawValue
    @AppStorage(AppSettings.themeColorKey) private var themeHex = Theme.defaultAccentHex
    @State private var tab = RootView.launchTab
    /// Kept outside the identity below, so a theme change neither replays the opening nor loses a journey.
    @State private var deck = Deck()
    @State private var showsSettings = false

    /// Every launch opens on the overview. Debug builds can pass `-mode calendar` etc. for screenshots.
    nonisolated private static var launchTab: HomeTab {
        #if DEBUG
        switch UserDefaults.standard.string(forKey: "mode") {
        case "calendar": .calendar
        case "subscriptions": .subscriptions
        default: .overview
        }
        #else
        .overview
        #endif
    }

    var body: some View {
        ZStack {
            HomeView(tab: $tab, isOpening: SubKeeperApp.startsWithSplash && !deck.isRevealed) { showsSettings = true }
                .id(viewIdentity)
        }
        .environment(deck)
        .tint(Theme.accent(hex: themeHex))
        // Outside the identity above, so picking a theme color doesn't close the sheet it is picked in.
        .sheet(isPresented: $showsSettings) {
            SettingsView()
                .id(languageRaw)
                .tint(Theme.accent(hex: themeHex))
        }
        .environment(\.locale, L10n.locale)
        .environment(\.languageRevision, languageRaw.hashValue &+ rates.revision)
        .task {
            seedSampleDataIfRequested()
            applyBrandLogos()
            if !CurrencyCatalog.isSupported(UserDefaults.standard.string(forKey: AppSettings.baseCurrencyKey) ?? AppSettings.defaultCurrency) {
                UserDefaults.standard.set(AppSettings.defaultCurrency, forKey: AppSettings.baseCurrencyKey)
            }
            await rates.refresh()
        }
        .task(id: reminderSignature) {
            guard scenePhase == .active else { return }
            await NotificationScheduler.reschedule(
                NotificationScheduler.plans(for: subscriptions, reminderMinutes: reminderMinutes)
            )
        }
    }

    /// Rebuilds the pages when the language or theme color changes, since it reads both outside the environment.
    private var viewIdentity: String { "\(languageRaw)|\(themeHex)" }

    private var reminderSignature: String {
        subscriptions.map(\.reminderSignature).sorted().joined(separator: ";")
            + "#\(reminderMinutes)#\(scenePhase == .active)#\(languageRaw)"
    }

    /// Existing subscriptions that still use the old letter or symbol icon pick up the service logo.
    /// Only once: whoever picks another icon by hand later keeps it.
    private func applyBrandLogos() {
        guard !UserDefaults.standard.bool(forKey: AppSettings.hasBrandLogosKey) else { return }
        UserDefaults.standard.set(true, forKey: AppSettings.hasBrandLogosKey)
        let logos = Dictionary(uniqueKeysWithValues: ServiceTemplate.all.map { ($0.name, $0) })
        var changed = false
        for subscription in subscriptions {
            guard let template = logos[subscription.name], template.icon.hasPrefix("logo:") || template.icon.hasPrefix("card:") else { continue }
            guard subscription.icon != template.icon else { continue }
            subscription.icon = template.icon
            subscription.colorHex = template.colorHex
            changed = true
        }
        if changed { try? context.save() }
    }

    /// `-seedSampleData YES` replaces all data with the demo set (used for screenshots and demos).
    private func seedSampleDataIfRequested() {
        guard UserDefaults.standard.bool(forKey: "seedSampleData") else { return }
        try? context.delete(model: Subscription.self)
        SampleData.insert(into: context)
        #if DEBUG
        varySampleData()
        #endif
    }

    #if DEBUG
    /// `-sampleLimit 1` shows someone who has just begun, `-sampleCards 7` someone who collects credit cards.
    private func varySampleData() {
        let limit = UserDefaults.standard.integer(forKey: "sampleLimit")
        if limit > 0, let all = try? context.fetch(FetchDescriptor<Subscription>()) {
            let kept = Set(SampleData.make().prefix(limit).map(\.name))
            for subscription in all where !kept.contains(subscription.name) { context.delete(subscription) }
        }
        let count = UserDefaults.standard.integer(forKey: "sampleCards")
        let owned = Set(SampleData.make().map(\.name))
        let faces = ServiceTemplate.all.filter { $0.category == .card && !owned.contains($0.name) }
        for index in 0..<max(count, 0) {
            let card = SubscriptionDraft(template: faces[index * faces.count / count]).makeSubscription()
            card.startDate = Calendar.current.date(byAdding: .day, value: 9 * index - 200, to: .now) ?? .now
            context.insert(card)
        }
        try? context.save()
    }
    #endif
}
