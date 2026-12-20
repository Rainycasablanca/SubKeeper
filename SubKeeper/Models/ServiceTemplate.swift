import Foundation

struct ServiceTemplate: Identifiable, Hashable, Sendable {
    let name: String
    let price: Double
    let currencyCode: String
    let unit: BillingUnit
    let count: Int
    let category: SubscriptionCategory
    let icon: String
    let colorHex: String
    let urlString: String

    var id: String { name }
    var cycle: BillingCycle { BillingCycle(unit: unit, count: count) }

    init(
        _ name: String,
        _ price: Double,
        _ currencyCode: String,
        _ unit: BillingUnit = .month,
        count: Int = 1,
        category: SubscriptionCategory,
        icon: String,
        color: String,
        url: String = ""
    ) {
        self.name = name
        self.price = price
        self.currencyCode = currencyCode
        self.unit = unit
        self.count = count
        self.category = category
        self.icon = icon
        self.colorHex = color
        self.urlString = url
    }
}

extension ServiceTemplate {
    /// Common services with reference prices; users can edit everything after picking one.
    static let all: [ServiceTemplate] = [
        ServiceTemplate("Netflix", 15.49, "USD", category: .video, icon: "logo:netflix", color: "#E50914", url: "netflix.com"),
        ServiceTemplate("YouTube Premium", 13.99, "USD", category: .video, icon: "logo:youtube", color: "#FF0033", url: "youtube.com/premium"),
        ServiceTemplate("Disney+", 13.99, "USD", category: .video, icon: "logo:disneyplus", color: "#113CCF", url: "disneyplus.com"),
        ServiceTemplate("爱奇艺 VIP", 30, "CNY", category: .video, icon: "logo:iqiyi", color: "#00BE06", url: "iqiyi.com"),
        ServiceTemplate("腾讯视频 VIP", 30, "CNY", category: .video, icon: "logo:tencentvideo", color: "#FF6A00", url: "v.qq.com"),
        ServiceTemplate("优酷 VIP", 30, "CNY", category: .video, icon: "logo:youku", color: "#1F8FFF", url: "youku.com"),
        ServiceTemplate("芒果 TV", 25, "CNY", category: .video, icon: "logo:mgtv", color: "#FF7F00", url: "mgtv.com"),
        ServiceTemplate("哔哩哔哩大会员", 25, "CNY", category: .video, icon: "logo:bilibili", color: "#FB7299", url: "bilibili.com"),

        ServiceTemplate("Apple Music", 11, "CNY", category: .music, icon: "logo:applemusic", color: "#FA243C", url: "music.apple.com"),
        ServiceTemplate("Spotify", 11.99, "USD", category: .music, icon: "logo:spotify", color: "#1DB954", url: "spotify.com"),
        ServiceTemplate("QQ 音乐", 15, "CNY", category: .music, icon: "logo:qqmusic", color: "#31C27C", url: "y.qq.com"),
        ServiceTemplate("网易云音乐", 15, "CNY", category: .music, icon: "logo:netease", color: "#E60026", url: "music.163.com"),

        ServiceTemplate("ChatGPT Plus", 20, "USD", category: .ai, icon: "logo:chatgpt", color: "#10A37F", url: "chatgpt.com"),
        ServiceTemplate("Claude Pro", 20, "USD", category: .ai, icon: "logo:claude", color: "#D97757", url: "claude.ai"),
        ServiceTemplate("Cursor Pro", 20, "USD", category: .ai, icon: "logo:cursor", color: "#1E1E1E", url: "cursor.com"),
        ServiceTemplate("GitHub Copilot", 10, "USD", category: .ai, icon: "logo:copilot", color: "#24292F", url: "github.com/features/copilot"),
        ServiceTemplate("Midjourney", 10, "USD", category: .ai, icon: "logo:midjourney", color: "#1F1F23", url: "midjourney.com"),

        ServiceTemplate("Microsoft 365", 398, "CNY", .year, category: .productivity, icon: "logo:microsoft365", color: "#D83B01", url: "microsoft.com/microsoft-365"),
        ServiceTemplate("Notion Plus", 10, "USD", category: .productivity, icon: "logo:notion", color: "#191919", url: "notion.so"),
        ServiceTemplate("Adobe Creative Cloud", 59.99, "USD", category: .productivity, icon: "logo:adobe", color: "#EB1000", url: "adobe.com"),
        ServiceTemplate("Figma Professional", 16, "USD", category: .productivity, icon: "logo:figma", color: "#1E1E1E", url: "figma.com"),
        ServiceTemplate("1Password", 2.99, "USD", category: .productivity, icon: "logo:onepassword", color: "#0572EC", url: "1password.com"),
        ServiceTemplate("WPS 会员", 89, "CNY", .year, category: .productivity, icon: "logo:wps", color: "#E8352E", url: "wps.cn"),

        ServiceTemplate("iCloud+ 200GB", 21, "CNY", category: .cloud, icon: "logo:icloud", color: "#3B82F6", url: "icloud.com"),
        ServiceTemplate("百度网盘超级会员", 30, "CNY", category: .cloud, icon: "logo:baidu", color: "#2468F2", url: "pan.baidu.com"),
        ServiceTemplate("Google One", 1.99, "USD", category: .cloud, icon: "logo:googleone", color: "#4285F4", url: "one.google.com"),
        ServiceTemplate("Dropbox Plus", 11.99, "USD", category: .cloud, icon: "logo:dropbox", color: "#0061FF", url: "dropbox.com"),

        ServiceTemplate("Nintendo Switch Online", 19.99, "USD", .year, category: .gaming, icon: "logo:nintendo", color: "#E60012", url: "nintendo.com"),
        ServiceTemplate("PlayStation Plus", 79.99, "USD", .year, category: .gaming, icon: "logo:playstation", color: "#0070D1", url: "playstation.com"),
        ServiceTemplate("Xbox Game Pass", 19.99, "USD", category: .gaming, icon: "logo:xbox", color: "#107C10", url: "xbox.com"),

        ServiceTemplate("多邻国 Super", 12.99, "USD", category: .education, icon: "logo:duolingo", color: "#58CC02", url: "duolingo.com"),
        ServiceTemplate("得到", 365, "CNY", .year, category: .education, icon: "logo:dedao", color: "#F5A623", url: "dedao.cn"),

        ServiceTemplate("Keep 会员", 25, "CNY", category: .health, icon: "logo:keep", color: "#584F60", url: "keep.com"),
        ServiceTemplate("健身房月卡", 299, "CNY", category: .health, icon: "logo:gym", color: "#0EA5E9"),

        ServiceTemplate("微信读书", 19, "CNY", category: .reading, icon: "logo:weread", color: "#1E88E5", url: "weread.qq.com"),
        ServiceTemplate("Kindle Unlimited", 12, "CNY", category: .reading, icon: "logo:kindle", color: "#232F3E", url: "amazon.cn"),

        ServiceTemplate("京东 PLUS", 198, "CNY", .year, category: .lifestyle, icon: "logo:jd", color: "#E1251B", url: "plus.jd.com"),
        ServiceTemplate("淘宝 88VIP", 88, "CNY", .year, category: .lifestyle, icon: "logo:taobao", color: "#FF5000", url: "taobao.com"),
        ServiceTemplate("美团会员", 15, "CNY", category: .lifestyle, icon: "logo:meituan", color: "#FFD100", url: "meituan.com"),
        ServiceTemplate("手机话费套餐", 59, "CNY", category: .lifestyle, icon: "logo:phone", color: "#0284C7"),

        // Reference annual fees from issuer pages. Many cards waive the fee after spending; users can edit the amount.
        ServiceTemplate("招商银行经典版白金卡", 3600, "CNY", .year, category: .card, icon: "card:cmb-classic", color: "#C0C4C8", url: "cc.cmbchina.com"),
        ServiceTemplate("招商银行精致版白金卡", 800, "CNY", .year, category: .card, icon: "card:cmb-refined", color: "#D6DADF", url: "cc.cmbchina.com"),
        ServiceTemplate("工商银行牡丹万事达白金卡", 2000, "CNY", .year, category: .card, icon: "card:icbc-platinum", color: "#C41230", url: "icbc.com.cn"),
        ServiceTemplate("建设银行尊享白金卡", 1800, "CNY", .year, category: .card, icon: "card:ccb-platinum", color: "#003B70", url: "ccb.com"),
        ServiceTemplate("中国银行白金信用卡", 800, "CNY", .year, category: .card, icon: "card:boc-platinum", color: "#A71E32", url: "boc.cn"),
        ServiceTemplate("中信银行白金信用卡", 2000, "CNY", .year, category: .card, icon: "card:citic-platinum", color: "#E60012", url: "creditcard.citicbank.cn"),
        ServiceTemplate("浦发银行尊尚白金卡", 680, "CNY", .year, category: .card, icon: "card:spdb-platinum", color: "#1A1A1A", url: "spdbccc.com.cn"),
        ServiceTemplate("平安银行悦享白金卡PLUS", 480, "CNY", .year, category: .card, icon: "card:pingan-plus", color: "#F5A623", url: "creditcard.pingan.com"),
        ServiceTemplate("American Express Platinum", 895, "USD", .year, category: .card, icon: "card:amex-platinum", color: "#B8C0C8", url: "americanexpress.com"),
        ServiceTemplate("American Express Gold", 325, "USD", .year, category: .card, icon: "card:amex-gold", color: "#C5A572", url: "americanexpress.com"),
        ServiceTemplate("Chase Sapphire Reserve", 795, "USD", .year, category: .card, icon: "card:chase-reserve", color: "#0B1F3A", url: "chase.com"),
        ServiceTemplate("Chase Sapphire Preferred", 95, "USD", .year, category: .card, icon: "card:chase-preferred", color: "#1A365D", url: "chase.com"),
        ServiceTemplate("Capital One Venture X", 395, "USD", .year, category: .card, icon: "card:venture-x", color: "#0A2540", url: "capitalone.com"),
        ServiceTemplate("Capital One Venture", 95, "USD", .year, category: .card, icon: "card:venture", color: "#0A2540", url: "capitalone.com"),
        ServiceTemplate("Citi Strata Premier", 95, "USD", .year, category: .card, icon: "card:citi-strata", color: "#003B70", url: "citi.com"),
        ServiceTemplate("Hilton Honors Aspire", 550, "USD", .year, category: .card, icon: "card:hilton-aspire", color: "#1B3A6B", url: "americanexpress.com"),
        ServiceTemplate("Marriott Bonvoy Brilliant", 650, "USD", .year, category: .card, icon: "card:marriott-brilliant", color: "#1C1C1C", url: "americanexpress.com"),
    ]
}
