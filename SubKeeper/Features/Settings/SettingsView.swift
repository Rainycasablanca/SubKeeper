import SwiftData
import SwiftUI
import UIKit
import UserNotifications

struct SettingsView: View {
    @Environment(\.modelContext) private var context
    @Environment(\.dismiss) private var dismiss
    @Environment(\.scenePhase) private var scenePhase
    @Environment(ExchangeRateStore.self) private var rates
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
                Section {
                    // Menu pickers keep the tint they were created with, so rebuild them when the theme changes.
                    Picker(L10n.t("语言", "Language"), selection: $languageRaw) {
                        ForEach(AppLanguage.allCases) { language in
                            Text(language.title).tag(language.rawValue)
                        }
                    }
                    .id("language-\(themeHex)")
                    CurrencyPickerLink(title: L10n.t("统计币种", "Display currency"), selection: $baseCurrency)
                        .id("currency-\(themeHex)")
                    NavigationLink {
                        ThemeColorView(themeHex: $themeHex)
                    } label: {
                        LabeledContent(L10n.t("主题色", "Theme color")) {
                            HStack(spacing: 6) {
                                Text(ThemeColorView.name(for: themeHex))
                                Circle().fill(Color(hex: themeHex)).frame(width: 14, height: 14)
                            }
                        }
                    }
                    NavigationLink {
                        CurrencyConverterView()
                    } label: {
                        Text(L10n.t("汇率换算", "Currency converter"))
                    }
                } header: {
                    Text(L10n.t("通用", "General"))
                } footer: {
                    Text(L10n.t(
                        "所有合计金额会按最新汇率折算为该币种。",
                        "All totals are converted into this currency with the latest rates."
                    ))
                }

                Section {
                    LabeledContent(L10n.t("汇率来源", "Rate source"), value: rates.sourceSummary)
                    Button {
                        Task { await rates.refresh() }
                    } label: {
                        if rates.isRefreshing {
                            ProgressView()
                        } else {
                            Text(L10n.t("更新汇率", "Update rates"))
                        }
                    }
                    .disabled(rates.isRefreshing)
                    if let lastError = rates.lastError {
                        Text(lastError)
                            .font(.footnote)
                            .foregroundStyle(.secondary)
                    }
                } header: {
                    Text(L10n.t("汇率", "Exchange rates"))
                } footer: {
                    Text(L10n.t(
                        "支持人民币、美元、英镑和欧元。换算使用欧洲央行每个工作日公布的参考汇率。",
                        "Supports CNY, USD, GBP and EUR. Conversion uses the ECB reference rates published each working day."
                    ))
                }

                Section {
                    LabeledContent(L10n.t("通知权限", "Notifications"), value: statusText)
                    switch notificationStatus {
                    case .notDetermined:
                        Button(L10n.t("开启通知", "Enable notifications")) {
                            Task {
                                await NotificationScheduler.requestAuthorization()
                                notificationStatus = await NotificationScheduler.authorizationStatus()
                            }
                        }
                    case .denied:
                        if let url = URL(string: UIApplication.openSettingsURLString) {
                            Link(L10n.t("前往系统设置开启", "Open Settings"), destination: url)
                        }
                    default:
                        EmptyView()
                    }
                    DatePicker(L10n.t("提醒时间", "Reminder time"), selection: reminderTime, displayedComponents: .hourAndMinute)
                    Picker(L10n.t("新订阅默认提醒", "Default reminder"), selection: $defaultReminderDays) {
                        ForEach(AppSettings.reminderDayOptions, id: \.self) { days in
                            Text(AppSettings.reminderDayTitle(days)).tag(days)
                        }
                    }
                    .id("reminder-\(themeHex)")
                } header: {
                    Text(L10n.t("扣费提醒", "Billing reminders"))
                } footer: {
                    Text(L10n.t(
                        "每个订阅可以单独设置是否提醒以及提前几天。提醒会在 App 打开时自动更新。",
                        "Each subscription can set its own reminder. Reminders refresh when the app opens."
                    ))
                }

                Section(L10n.t("数据", "Data")) {
                    ShareLink(item: CSVExport(subscriptions: subscriptions, baseCurrency: baseCurrency), preview: SharePreview(L10n.t("订阅清单.csv", "subscriptions.csv"))) {
                        Text(L10n.t("导出为 CSV", "Export CSV"))
                    }
                    .disabled(subscriptions.isEmpty)

                    Button {
                        if subscriptions.isEmpty {
                            SampleData.insert(into: context)
                        } else {
                            isConfirmingSample = true
                        }
                    } label: {
                        Text(L10n.t("载入示例数据", "Load sample data"))
                    }

                    Button(role: .destructive) {
                        isConfirmingClear = true
                    } label: {
                        Text(L10n.t("清空所有数据", "Delete all data"))
                    }
                    .disabled(subscriptions.isEmpty)
                }

                Section {
                    LabeledContent(L10n.t("订阅数量", "Subscriptions"), value: "\(subscriptions.count)")
                    LabeledContent(L10n.t("版本", "Version"), value: Bundle.main.object(forInfoDictionaryKey: "CFBundleShortVersionString") as? String ?? "1.0")
                } header: {
                    Text(L10n.t("关于", "About"))
                } footer: {
                    Text(L10n.t("订阅管家 · 所有数据只保存在这台设备上。", "SubKeeper · All data stays on this device."))
                }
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
                    try? context.delete(model: Subscription.self)
                    SampleData.insert(into: context)
                }
            }
            .confirmationDialog(L10n.t("清空所有订阅？", "Delete all subscriptions?"), isPresented: $isConfirmingClear, titleVisibility: .visible) {
                Button(L10n.t("清空", "Delete"), role: .destructive) {
                    try? context.delete(model: Subscription.self)
                }
            } message: {
                Text(L10n.t("此操作无法撤销，建议先导出 CSV 备份。", "This can't be undone. Export a CSV backup first."))
            }
        }
    }

    private var statusText: String {
        switch notificationStatus {
        case .authorized, .provisional, .ephemeral: L10n.t("已开启", "On")
        case .denied: L10n.t("已关闭", "Off")
        default: L10n.t("未设置", "Not set")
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

/// Theme color picker, one level below Settings so it doesn't crowd the main list.
private struct ThemeColorView: View {
    @Binding var themeHex: String

    static func name(for hex: String) -> String {
        if let preset = Theme.accentPresets.first(where: { $0.hex.caseInsensitiveCompare(hex) == .orderedSame }) {
            return L10n.t(preset.zh, preset.en)
        }
        return L10n.t("自定义", "Custom")
    }

    var body: some View {
        Form {
            Section {
                ForEach(Theme.accentPresets, id: \.hex) { preset in
                    Button {
                        withAnimation(Theme.Motion.calm) { themeHex = preset.hex }
                    } label: {
                        HStack(spacing: 12) {
                            Circle().fill(Color(hex: preset.hex)).frame(width: 22, height: 22)
                            Text(L10n.t(preset.zh, preset.en)).foregroundStyle(.primary)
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
