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

    /// One family: similar lightness and low chroma, so a chart of many categories stays calm.
    var colorHex: String {
        switch self {
        case .video: "#B6646C"
        case .music: "#C183A0"
        case .ai: "#7969A6"
        case .productivity: "#557CAF"
        case .cloud: "#69AABA"
        case .gaming: "#6B9A6C"
        case .education: "#C9A567"
        case .health: "#4E8F79"
        case .reading: "#89674B"
        case .lifestyle: "#C88762"
        case .telecom: "#3D6F8C"
        case .insurance: "#4B5B8E"
        case .card: "#2E6164"
        case .other: "#80878D"
        }
    }

    var color: Color { Color(hex: colorHex) }
}
