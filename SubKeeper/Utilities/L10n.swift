import Foundation
import SwiftUI

enum AppLanguage: String, CaseIterable, Identifiable {
    case system
    case zhHans = "zh-Hans"
    case english = "en"

    var id: String { rawValue }

    var title: String {
        switch self {
        case .system: L10n.t("跟随系统", "Follow System")
        case .zhHans: "简体中文"
        case .english: "English"
        }
    }
}

/// Runtime language switch. Views read `L10n.revision` through the environment so a change redraws the UI.
enum L10n {
    static let languageKey = "appLanguage"

    static var preference: AppLanguage {
        AppLanguage(rawValue: UserDefaults.standard.string(forKey: languageKey) ?? "") ?? .system
    }

    static var isEnglish: Bool {
        switch preference {
        case .english: true
        case .zhHans: false
        case .system:
            !(Locale.preferredLanguages.first ?? "zh").hasPrefix("zh")
        }
    }

    static var locale: Locale {
        Locale(identifier: isEnglish ? "en_US" : "zh_CN")
    }

    static func t(_ chinese: String, _ english: String) -> String {
        isEnglish ? english : chinese
    }
}

private struct LanguageRevisionKey: EnvironmentKey {
    static let defaultValue = 0
}

extension EnvironmentValues {
    var languageRevision: Int {
        get { self[LanguageRevisionKey.self] }
        set { self[LanguageRevisionKey.self] = newValue }
    }
}
