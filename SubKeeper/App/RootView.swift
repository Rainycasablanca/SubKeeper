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
    @State private var selection: AppTab = RootView.launchTab

    /// Every launch opens on Overview. Debug builds can pass `-initialTab stats` etc. for screenshots.
    nonisolated private static var launchTab: AppTab {
        #if DEBUG
        AppTab(rawValue: UserDefaults.standard.string(forKey: "initialTab") ?? "") ?? .dashboard
        #else
        .dashboard
        #endif
    }

    var body: some View {
        TabView(selection: $selection) {
            DashboardView(selectedTab: $selection)
                .id(viewIdentity)
                .tint(themeColor)
                .tabItem { Label(L10n.t("总览", "Overview"), systemImage: "square.grid.2x2.fill") }
                .tag(AppTab.dashboard)
            SubscriptionListView()
                .id(viewIdentity)
                .tint(themeColor)
                .tabItem { Label(L10n.t("订阅", "Subscriptions"), systemImage: "rectangle.stack.fill") }
                .tag(AppTab.subscriptions)
            PaymentCalendarView()
                .id(viewIdentity)
                .tint(themeColor)
                .tabItem { Label(L10n.t("日历", "Calendar"), systemImage: "calendar") }
                .tag(AppTab.calendar)
            StatsView()
                .id(viewIdentity)
                .tint(themeColor)
                .tabItem { Label(L10n.t("统计", "Stats"), systemImage: "chart.pie.fill") }
                .tag(AppTab.stats)
            SettingsView()
                .id(languageRaw)
                .tint(themeColor)
                .tabItem { Label(L10n.t("设置", "Settings"), systemImage: "gearshape.fill") }
                .tag(AppTab.settings)
        }
        .tint(themeColor) // tab bar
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

    /// Applied to each tab's content as well as the TabView: on newer iOS the TabView's tint only reaches the tab bar.
    private var themeColor: Color { Color(hex: themeHex) }

    /// Rebuilds the tabs when the language or theme color changes, since they read both outside the environment.
    private var viewIdentity: String { "\(languageRaw)|\(themeHex)" }

    private var reminderSignature: String {
        subscriptions.map(\.reminderSignature).sorted().joined(separator: ";")
            + "#\(reminderMinutes)#\(scenePhase == .active)#\(languageRaw)"
    }

    /// Existing subscriptions that still use the old letter or symbol icon pick up the service logo.
    private func applyBrandLogos() {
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
    }
}
