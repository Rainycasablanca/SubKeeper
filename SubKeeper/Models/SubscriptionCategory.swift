import SwiftUI

enum SubscriptionCategory: String, CaseIterable, Identifiable, Codable, Sendable {
    case video, music, ai, productivity, cloud, gaming, education, health, reading, lifestyle, telecom, insurance, card, other

    var id: String { rawValue }

    var title: String {
        switch self {
        case .video: L10n.t("影音娱乐", "Video")
        case .music: L10n.t("音乐", "Music")
        case .ai: L10n.t("AI 工具", "AI Tools")
        case .productivity: L10n.t("效率办公", "Productivity")
        case .cloud: L10n.t("云存储", "Cloud Storage")
        case .gaming: L10n.t("游戏", "Gaming")
        case .education: L10n.t("学习", "Education")
        case .health: L10n.t("健康运动", "Health & Fitness")
        case .reading: L10n.t("阅读资讯", "Reading")
        case .lifestyle: L10n.t("生活服务", "Lifestyle")
        case .telecom: L10n.t("通讯话费", "Phone Plans")
        case .insurance: L10n.t("保险", "Insurance")
        case .card: L10n.t("信用卡年费", "Card Annual Fees")
        case .other: L10n.t("其他", "Other")
        }
    }

    var symbol: String {
        switch self {
        case .video: "play.rectangle.fill"
        case .music: "music.note"
        case .ai: "sparkles"
        case .productivity: "briefcase.fill"
        case .cloud: "icloud.fill"
        case .gaming: "gamecontroller.fill"
        case .education: "graduationcap.fill"
        case .health: "heart.fill"
        case .reading: "book.fill"
        case .lifestyle: "bag.fill"
        case .telecom: "antenna.radiowaves.left.and.right"
        case .insurance: "shield.lefthalf.filled"
        case .card: "creditcard.fill"
        case .other: "square.grid.2x2.fill"
        }
    }

    var colorHex: String {
        switch self {
        case .video: "#F43F5E"
        case .music: "#EC4899"
        case .ai: "#8B5CF6"
        case .productivity: "#3B82F6"
        case .cloud: "#06B6D4"
        case .gaming: "#22C55E"
        case .education: "#F59E0B"
        case .health: "#10B981"
        case .reading: "#A16207"
        case .lifestyle: "#F97316"
        case .telecom: "#0284C7"
        case .insurance: "#2563EB"
        case .card: "#0F766E"
        case .other: "#64748B"
        }
    }

    var color: Color { Color(hex: colorHex) }
}
