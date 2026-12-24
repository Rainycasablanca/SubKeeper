import SwiftData
import SwiftUI
import UIKit
import UserNotifications

struct SettingsView: View {
    @Environment(\.modelContext) private var context
    @Environment(\.dismiss) private var dismiss
    @Environment(\.scenePhase) private var scenePhase
    @Query private var subscriptions: [Subscription]

    @AppStorage(AppSettings.baseCurrencyKey) private var baseCurrency = AppSettings.defaultCurrency
    @AppStorage(AppSettings.languageKey) private var languageRaw = AppLanguage.system.rawValue
    @AppStorage(AppSettings.reminderMinutesKey) private var reminderMinutes = AppSettings.defaultReminderMinutes
    @AppStorage(AppSettings.defaultReminderDaysKey) private var defaultReminderDays = AppSettings.defaultReminderDays
    @AppStorage(AppSettings.themeColorKey) private var themeHex = Theme.defaultAccentHex

    @State private var notificationStatus: UNAuthorizationStatus = .notDetermined
    @State private var isConfirmingClear = false
    @State private var isConfirmingSample = false

    var body: some View {
        NavigationStack {
            Form {
                Group {
                    Section { about }

                    Section {
                        // Menu pickers keep the tint they were created with, so rebuild them when the theme changes.
                        Picker(selection: $languageRaw) {
                            ForEach(AppLanguage.allCases) { language in
                                Text(language.title).tag(language.rawValue)
                            }
                        } label: {
                            SettingLabel(L10n.t("语言", "Language"), symbol: "globe", color: .blue)
                        }
                        .id("language-\(themeHex)")
                        Picker(selection: $baseCurrency) {
                            ForEach(CurrencyCatalog.currencies) { currency in
                                Text(currency.code).tag(currency.code)
                            }
                        } label: {
                            SettingLabel(L10n.t("统计币种", "Currency"), symbol: "banknote.fill", color: .green)
                        }
                        .id("currency-\(themeHex)")
                        NavigationLink {
                            CurrencyConverterView()
                        } label: {
                            SettingLabel(L10n.t("汇率换算", "Converter"), symbol: "arrow.left.arrow.right", color: .orange)
                        }
                        NavigationLink {
                            ThemeColorView(themeHex: $themeHex)
                        } label: {
                            LabeledContent {
                                Circle().fill(Color(hex: themeHex)).frame(width: 18, height: 18)
                                    .accessibilityLabel(ThemeColorView.name(for: themeHex))
                            } label: {
                                SettingLabel(L10n.t("主题色", "Theme color"), symbol: "paintpalette.fill", color: .purple)
                            }
                        }
                    } footer: {
                        Text(L10n.t(
                            "合计金额按欧洲央行每个工作日公布的参考汇率折算。",
                            "Totals are converted with the ECB reference rates published each working day."
                        ))
                    }

                    Section {
                        LabeledContent {
                            notificationStatusView
                        } label: {
                            SettingLabel(L10n.t("通知", "Notifications"), symbol: "bell.badge.fill", color: .red)
                        }
                        DatePicker(selection: reminderTime, displayedComponents: .hourAndMinute) {
                            SettingLabel(L10n.t("提醒时间", "Reminder time"), symbol: "clock.fill", color: .indigo)
                        }
                        Picker(selection: $defaultReminderDays) {
                            ForEach(AppSettings.reminderDayOptions, id: \.self) { days in
                                Text(AppSettings.reminderDayTitle(days)).tag(days)
                            }
                        } label: {
                            SettingLabel(L10n.t("默认提前", "Default lead"), symbol: "calendar.badge.clock", color: .teal)
                        }
                        .id("reminder-\(themeHex)")
                    } footer: {
                        Text(L10n.t(
                            "每个订阅都可以单独设置要不要提醒、提前几天。",
                            "Each subscription can have its own reminder."
                        ))
                    }

                    Section {
                        ShareLink(item: CSVExport(subscriptions: subscriptions, baseCurrency: baseCurrency), preview: SharePreview(L10n.t("订阅清单.csv", "subscriptions.csv"))) {
                            SettingLabel(L10n.t("导出为 CSV", "Export CSV"), symbol: "square.and.arrow.up", color: .gray)
                        }
                        .disabled(subscriptions.isEmpty)
                        Button {
                            if subscriptions.isEmpty {
                                SampleData.insert(into: context)
                            } else {
                                isConfirmingSample = true
                            }
                        } label: {
                            SettingLabel(L10n.t("载入示例数据", "Load sample data"), symbol: "sparkles", color: .cyan)
                        }
                        Button(role: .destructive) {
                            isConfirmingClear = true
                        } label: {
                            Text(L10n.t("清空所有数据", "Delete all data")).foregroundStyle(subscriptions.isEmpty ? Theme.tertiary : .red)
                        }
                        .disabled(subscriptions.isEmpty)
                    }
                    .foregroundStyle(.primary)
                }
                .listRowBackground(Theme.surface)
            }
            .scrollContentBackground(.hidden)
            .canvasBackground()
            .tint(Theme.accent(hex: themeHex))
            .navigationTitle(L10n.t("设置", "Settings"))
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .confirmationAction) {
                    Button(L10n.t("完成", "Done")) { dismiss() }
                }
            }
            .task(id: scenePhase) {
                notificationStatus = await NotificationScheduler.authorizationStatus()
            }
            .confirmationDialog(L10n.t("用示例数据替换当前所有订阅？", "Replace all subscriptions with sample data?"), isPresented: $isConfirmingSample, titleVisibility: .visible) {
                Button(L10n.t("替换", "Replace"), role: .destructive) {
                    deleteAll()
                    SampleData.insert(into: context)
                }
            }
            .confirmationDialog(L10n.t("清空所有订阅？", "Delete all subscriptions?"), isPresented: $isConfirmingClear, titleVisibility: .visible) {
                Button(L10n.t("清空", "Delete"), role: .destructive) { deleteAll() }
            } message: {
                Text(L10n.t("此操作无法撤销，建议先导出 CSV 备份。", "This can't be undone. Export a CSV backup first."))
            }
        }
    }

    private var about: some View {
        HStack(spacing: 14) {
            Image("LaunchReceipt")
                .resizable()
                .scaledToFit()
                .padding(5)
                .frame(width: 62, height: 62)
                .background(
                    LinearGradient(colors: [Color(hex: "#FBF8F2"), Color(hex: "#EBE4D8")], startPoint: .top, endPoint: .bottom),
                    in: RoundedRectangle(cornerRadius: 14, style: .continuous)
                )
                .accessibilityHidden(true)
            VStack(alignment: .leading, spacing: 2) {
                Text(L10n.t("订阅管家", "SubKeeper")).font(.title3.weight(.semibold))
                Text(L10n.t("版本 \(version)，\(activeCount) 个订阅", "Version \(version), \(activeCount) \(activeCount == 1 ? "subscription" : "subscriptions")"))
                    .font(.subheadline)
                    .foregroundStyle(Theme.secondary)
                Text(L10n.t("所有数据只保存在这台设备上", "All data stays on this device"))
                    .font(.subheadline)
                    .foregroundStyle(Theme.secondary)
            }
        }
        .padding(.vertical, 4)
        .accessibilityElement(children: .combine)
    }

    /// One by one: a batch delete goes straight to the database, and pages that are open might not notice.
    private func deleteAll() {
        for subscription in subscriptions { context.delete(subscription) }
        try? context.save()
    }

    private var activeCount: Int { subscriptions.filter { !$0.isPaused }.count }
    private var version: String { Bundle.main.object(forInfoDictionaryKey: "CFBundleShortVersionString") as? String ?? "1.0" }

    /// Says whether reminders can arrive, or offers the one step that turns them on.
    @ViewBuilder
    private var notificationStatusView: some View {
        switch notificationStatus {
        case .notDetermined:
            Button(L10n.t("开启", "Turn on")) {
                Task {
                    await NotificationScheduler.requestAuthorization()
                    notificationStatus = await NotificationScheduler.authorizationStatus()
                }
            }
        case .denied:
            if let url = URL(string: UIApplication.openSettingsURLString) {
                Link(L10n.t("去系统设置开启", "Open Settings"), destination: url)
            }
        default:
            Text(L10n.t("已开启", "On"))
        }
    }

    private var reminderTime: Binding<Date> {
        Binding(
            get: {
                Calendar.current.date(byAdding: .minute, value: reminderMinutes, to: Calendar.current.startOfDay(for: .now)) ?? .now
            },
            set: { date in
                let parts = Calendar.current.dateComponents([.hour, .minute], from: date)
                reminderMinutes = (parts.hour ?? 9) * 60 + (parts.minute ?? 0)
            }
        )
    }
}

/// A row title with a small colored icon, the way the system's own Settings app does it.
private struct SettingLabel: View {
    let title: String
    let symbol: String
    let color: Color

    init(_ title: String, symbol: String, color: Color) {
        self.title = title
        self.symbol = symbol
        self.color = color
    }

    var body: some View {
        HStack(spacing: 14) {
            Image(systemName: symbol)
                .font(.system(size: 15, weight: .medium))
                .foregroundStyle(.white)
                .frame(width: 30, height: 30)
                .background(color.gradient, in: RoundedRectangle(cornerRadius: 7.5, style: .continuous))
                .accessibilityHidden(true)
            Text(title).foregroundStyle(.primary)
        }
    }
}

/// Theme color picker, one level below Settings so it doesn't crowd the main list.
struct ThemeColorView: View {
    @Binding var themeHex: String

    static func name(for hex: String) -> String {
        if let preset = Theme.accentPresets.first(where: { $0.hex.caseInsensitiveCompare(hex) == .orderedSame }) {
            return L10n.t(preset.zh, preset.en)
        }
        return L10n.t("自定义", "Custom")
    }

    var body: some View {
        Form {
            Group {
                Section {
                    ForEach(Theme.accentPresets, id: \.hex) { preset in
                        Button {
                            withAnimation(Theme.Motion.calm) { themeHex = preset.hex }
                        } label: {
                            HStack(spacing: 12) {
                                Circle().fill(Color(hex: preset.hex)).frame(width: 22, height: 22)
                                Text(L10n.t(preset.zh, preset.en)).foregroundStyle(Color.primary)
                                Spacer()
                                if preset.hex.caseInsensitiveCompare(themeHex) == .orderedSame {
                                    Image(systemName: "checkmark").fontWeight(.semibold)
                                }
                            }
                        }
                    }
                }
                Section {
                    ColorPicker(L10n.t("自定义颜色", "Custom color"), selection: colorBinding, supportsOpacity: false)
                    if themeHex.caseInsensitiveCompare(Theme.defaultAccentHex) != .orderedSame {
                        Button(L10n.t("恢复默认颜色", "Restore default color")) {
                            withAnimation(Theme.Motion.calm) { themeHex = Theme.defaultAccentHex }
                        }
                    }
                } footer: {
                    Text(L10n.t("按钮、图表和选中的项目都用这个颜色。", "Buttons, charts and selections use this color."))
                }
            }
            .listRowBackground(Theme.surface)
        }
        .scrollContentBackground(.hidden)
        .canvasBackground()
        .tint(Theme.accent(hex: themeHex))
        .navigationTitle(L10n.t("主题色", "Theme color"))
        .navigationBarTitleDisplayMode(.inline)
    }

    private var colorBinding: Binding<Color> {
        Binding(get: { Color(hex: themeHex) }, set: { themeHex = $0.hexString })
    }
}
