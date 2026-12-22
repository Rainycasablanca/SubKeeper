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
    /// Sub-heading in the add sheet, e.g. the card issuer. Empty for most services.
    let group: String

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
        url: String = "",
        group: String = ""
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
        self.group = group
    }
}

extension ServiceTemplate {
    /// Group key for cards issued by Chinese banks; shown as a localized heading.
    static let chinaGroup = "CN"
    /// Group key for United States providers.
    static let usGroup = "US"
    static let usAutoGroup = "US-auto"
    static let usHealthGroup = "US-health"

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
        ServiceTemplate("Grok", 30, "USD", category: .ai, icon: "logo:grok", color: "#111111", url: "grok.com"),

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

        // Phone plans. Reference monthly prices for a popular single-line plan; users adjust to their own plan.
        ServiceTemplate("手机话费套餐", 59, "CNY", category: .telecom, icon: "logo:phone", color: "#0284C7"),
        ServiceTemplate("中国移动", 128, "CNY", category: .telecom, icon: "logo:chinamobile", color: "#0085D0", url: "10086.cn", group: ServiceTemplate.chinaGroup),
        ServiceTemplate("中国电信", 129, "CNY", category: .telecom, icon: "logo:chinatelecom", color: "#0068B7", url: "189.cn", group: ServiceTemplate.chinaGroup),
        ServiceTemplate("中国联通", 129, "CNY", category: .telecom, icon: "logo:chinaunicom", color: "#E60027", url: "10010.com", group: ServiceTemplate.chinaGroup),
        ServiceTemplate("T-Mobile", 85, "USD", category: .telecom, icon: "logo:tmobile", color: "#E20074", url: "t-mobile.com", group: ServiceTemplate.usGroup),
        ServiceTemplate("AT&T", 65.99, "USD", category: .telecom, icon: "logo:att", color: "#0568AE", url: "att.com", group: ServiceTemplate.usGroup),
        ServiceTemplate("Verizon", 65, "USD", category: .telecom, icon: "logo:verizon", color: "#EE0000", url: "verizon.com", group: ServiceTemplate.usGroup),
        ServiceTemplate("Visible", 25, "USD", category: .telecom, icon: "logo:visible", color: "#2A10E8", url: "visible.com", group: ServiceTemplate.usGroup),
        ServiceTemplate("Mint Mobile", 30, "USD", category: .telecom, icon: "logo:mint", color: "#4CB84F", url: "mintmobile.com", group: ServiceTemplate.usGroup),
        ServiceTemplate("US Mobile", 25, "USD", category: .telecom, icon: "logo:usmobile", color: "#0B0F1A", url: "usmobile.com", group: ServiceTemplate.usGroup),
        ServiceTemplate("Google Fi", 35, "USD", category: .telecom, icon: "logo:googlefi", color: "#4285F4", url: "fi.google.com", group: ServiceTemplate.usGroup),
        ServiceTemplate("Tello", 25, "USD", category: .telecom, icon: "logo:tello", color: "#6230E0", url: "tello.com", group: ServiceTemplate.usGroup),
        ServiceTemplate("Red Pocket", 30, "USD", category: .telecom, icon: "logo:redpocket", color: "#E31B23", url: "redpocket.com", group: ServiceTemplate.usGroup),

        // Insurance. Reference monthly premiums are rough US averages (auto full coverage, renters, individual health); users enter their own.
        ServiceTemplate("State Farm", 180, "USD", category: .insurance, icon: "logo:statefarm", color: "#D62311", url: "statefarm.com", group: ServiceTemplate.usAutoGroup),
        ServiceTemplate("GEICO", 180, "USD", category: .insurance, icon: "logo:geico", color: "#1B4EA0", url: "geico.com", group: ServiceTemplate.usAutoGroup),
        ServiceTemplate("Progressive", 180, "USD", category: .insurance, icon: "logo:progressive", color: "#0077C8", url: "progressive.com", group: ServiceTemplate.usAutoGroup),
        ServiceTemplate("Allstate", 180, "USD", category: .insurance, icon: "logo:allstate", color: "#0A2E5C", url: "allstate.com", group: ServiceTemplate.usAutoGroup),
        ServiceTemplate("USAA", 180, "USD", category: .insurance, icon: "logo:usaa", color: "#12395B", url: "usaa.com", group: ServiceTemplate.usAutoGroup),
        ServiceTemplate("Liberty Mutual", 180, "USD", category: .insurance, icon: "logo:libertymutual", color: "#FFD000", url: "libertymutual.com", group: ServiceTemplate.usAutoGroup),
        ServiceTemplate("Farmers Insurance", 180, "USD", category: .insurance, icon: "logo:farmers", color: "#B8213A", url: "farmers.com", group: ServiceTemplate.usAutoGroup),
        ServiceTemplate("Nationwide", 180, "USD", category: .insurance, icon: "logo:nationwide", color: "#1C57A5", url: "nationwide.com", group: ServiceTemplate.usAutoGroup),
        ServiceTemplate("Travelers", 180, "USD", category: .insurance, icon: "logo:travelers", color: "#E01B22", url: "travelers.com", group: ServiceTemplate.usAutoGroup),
        ServiceTemplate("American Family", 180, "USD", category: .insurance, icon: "logo:amfam", color: "#D6202E", url: "amfam.com", group: ServiceTemplate.usAutoGroup),
        ServiceTemplate("Lemonade", 15, "USD", category: .insurance, icon: "logo:lemonade", color: "#FF0083", url: "lemonade.com", group: ServiceTemplate.usAutoGroup),
        ServiceTemplate("UnitedHealthcare", 500, "USD", category: .insurance, icon: "logo:uhc", color: "#002677", url: "uhc.com", group: ServiceTemplate.usHealthGroup),
        ServiceTemplate("Aetna", 500, "USD", category: .insurance, icon: "logo:aetna", color: "#7D3F98", url: "aetna.com", group: ServiceTemplate.usHealthGroup),
        ServiceTemplate("Cigna", 500, "USD", category: .insurance, icon: "logo:cigna", color: "#0033FF", url: "cigna.com", group: ServiceTemplate.usHealthGroup),
        ServiceTemplate("Kaiser Permanente", 500, "USD", category: .insurance, icon: "logo:kaiser", color: "#006BA6", url: "kp.org", group: ServiceTemplate.usHealthGroup),
        ServiceTemplate("Oscar Health", 500, "USD", category: .insurance, icon: "logo:oscar", color: "#4F4BFF", url: "hioscar.com", group: ServiceTemplate.usHealthGroup),

        // Card annual fees. Reference amounts from issuer pages (checked December 2026); many fees are
        // Includes cards closed to new applicants that existing holders still pay for (e.g. Ritz-Carlton, Plum).
        // waived or credited back, so users can edit the amount after picking a card.
        // China
        ServiceTemplate("招商银行经典版白金卡", 3600, "CNY", .year, category: .card, icon: "card:cmb-classic", color: "#C0C4C8", url: "cc.cmbchina.com", group: "招商银行"),
        ServiceTemplate("招商银行精致版白金卡", 800, "CNY", .year, category: .card, icon: "card:cmb-refined", color: "#D6DADF", url: "cc.cmbchina.com", group: "招商银行"),
        ServiceTemplate("工商银行牡丹万事达白金卡", 2000, "CNY", .year, category: .card, icon: "card:icbc-platinum", color: "#C41230", url: "icbc.com.cn", group: "工商银行"),
        ServiceTemplate("工商银行牡丹黑金卡", 10000, "CNY", .year, category: .card, icon: "card:icbc-black", color: "#281F0C", url: "icbc.com.cn", group: "工商银行"),
        ServiceTemplate("建设银行尊享白金卡", 1800, "CNY", .year, category: .card, icon: "card:ccb-platinum", color: "#003B70", url: "ccb.com", group: "建设银行"),
        ServiceTemplate("中国银行白金信用卡", 800, "CNY", .year, category: .card, icon: "card:boc-platinum", color: "#A71E32", url: "boc.cn", group: "中国银行"),
        ServiceTemplate("中国银行长城卓隽万事达卡", 400, "CNY", .year, category: .card, icon: "card:boc-zhuojun", color: "#52110B", url: "boc.cn", group: "中国银行"),
        ServiceTemplate("中国银行长城银联钻石信用卡", 3600, "CNY", .year, category: .card, icon: "card:boc-diamond", color: "#272727", url: "boc.cn", group: "中国银行"),
        ServiceTemplate("中国银行长城世界之极信用卡", 3600, "CNY", .year, category: .card, icon: "card:boc-world-elite", color: "#282828", url: "boc.cn", group: "中国银行"),
        ServiceTemplate("中国银行Visa无限信用卡", 3600, "CNY", .year, category: .card, icon: "card:boc-visa-infinite", color: "#292829", url: "boc.cn", group: "中国银行"),
        ServiceTemplate("中信银行白金信用卡", 2000, "CNY", .year, category: .card, icon: "card:citic-platinum", color: "#E60012", url: "creditcard.citicbank.cn", group: "中信银行"),
        ServiceTemplate("中信银联钻石卡", 20000, "CNY", .year, category: .card, icon: "card:citic-diamond", color: "#3B3B3B", url: "creditcard.ecitic.com", group: "中信银行"),
        ServiceTemplate("浦发银行尊尚白金卡", 680, "CNY", .year, category: .card, icon: "card:spdb-platinum", color: "#1A1A1A", url: "spdbccc.com.cn", group: "浦发银行"),
        ServiceTemplate("浦发银行美国运通白金卡", 3600, "CNY", .year, category: .card, icon: "card:spdb-amex-platinum", color: "#251E12", url: "ccc.spdb.com.cn", group: "浦发银行"),
        ServiceTemplate("浦发银联永恒钻石信用卡", 10000, "CNY", .year, category: .card, icon: "card:spdb-eternal-diamond", color: "#222B34", url: "ccc.spdb.com.cn", group: "浦发银行"),
        ServiceTemplate("浦发Visa无限信用卡", 10000, "CNY", .year, category: .card, icon: "card:spdb-visa-infinite", color: "#3A4558", url: "ccc.spdb.com.cn", group: "浦发银行"),
        ServiceTemplate("浦发万事达卡无价世界之极信用卡", 10000, "CNY", .year, category: .card, icon: "card:spdb-world-elite", color: "#444140", url: "ccc.spdb.com.cn", group: "浦发银行"),
        ServiceTemplate("浦发银联璀璨钻石信用卡", 3600, "CNY", .year, category: .card, icon: "card:spdb-brilliant-diamond", color: "#CFCFCF", url: "ccc.spdb.com.cn", group: "浦发银行"),
        ServiceTemplate("浦发Visa御玺信用卡", 3600, "CNY", .year, category: .card, icon: "card:spdb-visa-signature", color: "#3F3740", url: "ccc.spdb.com.cn", group: "浦发银行"),
        ServiceTemplate("浦发万事达卡无价世界尊享信用卡", 3600, "CNY", .year, category: .card, icon: "card:spdb-world", color: "#0A2E4C", url: "ccc.spdb.com.cn", group: "浦发银行"),
        ServiceTemplate("浦发银行南航联名卡", 360, "CNY", .year, category: .card, icon: "card:spdb-csair", color: "#B1BED8", url: "ccc.spdb.com.cn", group: "浦发银行"),
        ServiceTemplate("平安银行悦享白金卡PLUS", 480, "CNY", .year, category: .card, icon: "card:pingan-plus", color: "#F5A623", url: "creditcard.pingan.com", group: "平安银行"),
        ServiceTemplate("中信万豪旅享家精逸白金卡", 980, "CNY", .year, category: .card, icon: "card:citic-marriott-platinum", color: "#686561", url: "creditcard.citicbank.cn", group: "中信银行"),
        ServiceTemplate("中信i白金卡", 480, "CNY", .year, category: .card, icon: "card:citic-i-platinum", color: "#353436", url: "creditcard.citicbank.cn", group: "中信银行"),
        ServiceTemplate("中信颜卡GO主题白金卡", 480, "CNY", .year, category: .card, icon: "card:citic-go-platinum", color: "#E9BD49", url: "creditcard.citicbank.cn", group: "中信银行"),
        ServiceTemplate("中信颜卡马到成功i白金卡", 480, "CNY", .year, category: .card, icon: "card:citic-madao-platinum", color: "#E85B49", url: "creditcard.citicbank.cn", group: "中信银行"),
        ServiceTemplate("中信京东PLUS联名卡", 480, "CNY", .year, category: .card, icon: "card:citic-jd-plus", color: "#362A21", url: "creditcard.citicbank.cn", group: "中信银行"),
        ServiceTemplate("中信美国运通Safari白金卡", 480, "CNY", .year, category: .card, icon: "card:citic-safari", color: "#6F6D6C", url: "creditcard.ecitic.com", group: "中信银行"),
        ServiceTemplate("中信i车Pro银联i白金卡", 480, "CNY", .year, category: .card, icon: "card:citic-icar", color: "#383836", url: "creditcard.ecitic.com", group: "中信银行"),
        ServiceTemplate("平安运通百夫长白金卡", 6000, "CNY", .year, category: .card, icon: "card:pingan-centurion", color: "#D0CFCF", url: "creditcard.pingan.com", group: "平安银行"),
        ServiceTemplate("平安好车主白金卡", 600, "CNY", .year, category: .card, icon: "card:pingan-car-platinum", color: "#BFC1C1", url: "creditcard.pingan.com", group: "平安银行"),
        ServiceTemplate("平安爱宠平安白金卡", 1800, "CNY", .year, category: .card, icon: "card:pingan-pet", color: "#E6D2BE", url: "creditcard.pingan.com", group: "平安银行"),
        ServiceTemplate("平安悦享白金卡", 480, "CNY", .year, category: .card, icon: "card:pingan-yuexiang", color: "#4C522C", url: "creditcard.pingan.com", group: "平安银行"),
        ServiceTemplate("平安青年白金卡", 480, "CNY", .year, category: .card, icon: "card:pingan-youth", color: "#A08472", url: "creditcard.pingan.com", group: "平安银行"),
        ServiceTemplate("平安万事达环球旅行卡", 600, "CNY", .year, category: .card, icon: "card:pingan-global-travel", color: "#265A81", url: "creditcard.pingan.com", group: "平安银行"),
        ServiceTemplate("平安腾讯视频VIP白金卡", 600, "CNY", .year, category: .card, icon: "card:pingan-tencent-video", color: "#222223", url: "creditcard.pingan.com", group: "平安银行"),
        ServiceTemplate("平安爱奇艺白金卡", 600, "CNY", .year, category: .card, icon: "card:pingan-iqiyi", color: "#584C38", url: "creditcard.pingan.com", group: "平安银行"),
        ServiceTemplate("平安去哪儿Young白金卡", 480, "CNY", .year, category: .card, icon: "card:pingan-qunar", color: "#71C2A9", url: "creditcard.pingan.com", group: "平安银行"),
        ServiceTemplate("平安腾讯超V联名卡", 480, "CNY", .year, category: .card, icon: "card:pingan-tencent-superv", color: "#BEBCBA", url: "creditcard.pingan.com", group: "平安银行"),
        ServiceTemplate("平安携程白金联名卡", 480, "CNY", .year, category: .card, icon: "card:pingan-ctrip", color: "#393630", url: "creditcard.pingan.com", group: "平安银行"),
        ServiceTemplate("平安私人银行信用卡", 3600, "CNY", .year, category: .card, icon: "card:pingan-private-banking", color: "#282A28", url: "creditcard.pingan.com", group: "平安银行"),
        ServiceTemplate("平安证券财富白金卡", 600, "CNY", .year, category: .card, icon: "card:pingan-securities", color: "#CECBC9", url: "creditcard.pingan.com", group: "平安银行"),
        ServiceTemplate("平安证券财富尊享白金卡", 2800, "CNY", .year, category: .card, icon: "card:pingan-securities-premier", color: "#6E6F71", url: "creditcard.pingan.com", group: "平安银行"),
        ServiceTemplate("平安旅游白金卡", 1200, "CNY", .year, category: .card, icon: "card:pingan-travel", color: "#A6A5A4", url: "creditcard.pingan.com", group: "平安银行"),
        ServiceTemplate("平安好车主白金卡尊享版", 800, "CNY", .year, category: .card, icon: "card:pingan-car-zunxiang", color: "#444644", url: "creditcard.pingan.com", group: "平安银行"),
        ServiceTemplate("平安好车主白金卡畅享版", 480, "CNY", .year, category: .card, icon: "card:pingan-car-changxiang", color: "#42453D", url: "creditcard.pingan.com", group: "平安银行"),
        ServiceTemplate("平安好车主白金卡优享版", 480, "CNY", .year, category: .card, icon: "card:pingan-car-youxiang", color: "#4A403D", url: "creditcard.pingan.com", group: "平安银行"),
        ServiceTemplate("平安好车主白金卡睿享版", 1200, "CNY", .year, category: .card, icon: "card:pingan-car-ruixiang", color: "#424244", url: "creditcard.pingan.com", group: "平安银行"),
        ServiceTemplate("平安好车主白金卡超享版", 2800, "CNY", .year, category: .card, icon: "card:pingan-car-chaoxiang", color: "#474140", url: "creditcard.pingan.com", group: "平安银行"),
        ServiceTemplate("平安好车主白金卡PLUS版", 480, "CNY", .year, category: .card, icon: "card:pingan-car-plus", color: "#414745", url: "creditcard.pingan.com", group: "平安银行"),
        ServiceTemplate("平安好车主白金卡PLUS2.0版", 480, "CNY", .year, category: .card, icon: "card:pingan-car-plus2", color: "#414745", url: "creditcard.pingan.com", group: "平安银行"),
        ServiceTemplate("平安陆金所AI财富白金卡", 600, "CNY", .year, category: .card, icon: "card:pingan-lufax", color: "#4E5662", url: "creditcard.pingan.com", group: "平安银行"),
        ServiceTemplate("平安钻石卡", 10000, "CNY", .year, category: .card, icon: "card:pingan-diamond", color: "#383839", url: "creditcard.pingan.com", group: "平安银行"),
        ServiceTemplate("平安财富宝钻石卡", 10000, "CNY", .year, category: .card, icon: "card:pingan-wealth-diamond", color: "#61605F", url: "creditcard.pingan.com", group: "平安银行"),
        ServiceTemplate("平安财富宝白金卡", 600, "CNY", .year, category: .card, icon: "card:pingan-wealth-platinum", color: "#A6A6A7", url: "creditcard.pingan.com", group: "平安银行"),
        ServiceTemplate("平安聚富白金一账通卡", 2800, "CNY", .year, category: .card, icon: "card:pingan-jufu", color: "#C4C2BE", url: "creditcard.pingan.com", group: "平安银行"),
        ServiceTemplate("平安白金天玑卡", 400, "CNY", .year, category: .card, icon: "card:pingan-tianji", color: "#E02E37", url: "creditcard.pingan.com", group: "平安银行"),
        ServiceTemplate("平安Visa美元白金卡", 600, "CNY", .year, category: .card, icon: "card:pingan-visa-usd", color: "#32688F", url: "creditcard.pingan.com", group: "平安银行"),
        ServiceTemplate("平安京东Joy联名白金卡", 480, "CNY", .year, category: .card, icon: "card:pingan-jd-joy", color: "#755F83", url: "creditcard.pingan.com", group: "平安银行"),
        ServiceTemplate("平安美国运通Safari卡", 1800, "CNY", .year, category: .card, icon: "card:pingan-safari", color: "#57595A", url: "creditcard.pingan.com", group: "平安银行"),
        ServiceTemplate("平安全球守护白金卡", 600, "CNY", .year, category: .card, icon: "card:pingan-guardian", color: "#CBCDCD", url: "creditcard.pingan.com", group: "平安银行"),
        ServiceTemplate("平安车主白金卡", 800, "CNY", .year, category: .card, icon: "card:pingan-car-owner", color: "#C4C3C3", url: "creditcard.pingan.com", group: "平安银行"),
        ServiceTemplate("平安JCB白金卡", 600, "CNY", .year, category: .card, icon: "card:pingan-jcb", color: "#265E87", url: "creditcard.pingan.com", group: "平安银行"),
        ServiceTemplate("民生运通百夫长白金卡", 3600, "CNY", .year, category: .card, icon: "card:cmbc-centurion", color: "#CFCECD", url: "creditcard.cmbc.com.cn", group: "民生银行"),
        ServiceTemplate("民生尊爵钻石卡", 10000, "CNY", .year, category: .card, icon: "card:cmbc-diamond", color: "#353332", url: "creditcard.cmbc.com.cn", group: "民生银行"),
        ServiceTemplate("民生尊尚豪华白金卡", 3600, "CNY", .year, category: .card, icon: "card:cmbc-luxury-platinum", color: "#C1C2BF", url: "creditcard.cmbc.com.cn", group: "民生银行"),
        ServiceTemplate("民生万事达世界之极卡", 3600, "CNY", .year, category: .card, icon: "card:cmbc-world-elite", color: "#B1B1B2", url: "creditcard.cmbc.com.cn", group: "民生银行"),
        ServiceTemplate("民生精英白金卡", 1800, "CNY", .year, category: .card, icon: "card:cmbc-elite-platinum", color: "#C9C8C8", url: "creditcard.cmbc.com.cn", group: "民生银行"),
        ServiceTemplate("民生运通精英白金卡", 1800, "CNY", .year, category: .card, icon: "card:cmbc-amex-elite", color: "#D4D8DB", url: "creditcard.cmbc.com.cn", group: "民生银行"),
        ServiceTemplate("民生运通百夫长绿卡", 300, "CNY", .year, category: .card, icon: "card:cmbc-centurion-green", color: "#A0ADA5", url: "creditcard.cmbc.com.cn", group: "民生银行"),
        ServiceTemplate("民生魅力中国白金卡", 600, "CNY", .year, category: .card, icon: "card:cmbc-charm-china", color: "#EAE2E0", url: "creditcard.cmbc.com.cn", group: "民生银行"),
        ServiceTemplate("民生长三角畅卡无界白金卡", 600, "CNY", .year, category: .card, icon: "card:cmbc-yrd", color: "#213452", url: "creditcard.cmbc.com.cn", group: "民生银行"),
        ServiceTemplate("民生大湾区畅卡无界白金卡", 600, "CNY", .year, category: .card, icon: "card:cmbc-gba", color: "#535972", url: "creditcard.cmbc.com.cn", group: "民生银行"),
        ServiceTemplate("民生车车绿色低碳白金卡", 600, "CNY", .year, category: .card, icon: "card:cmbc-cheche", color: "#404E2A", url: "creditcard.cmbc.com.cn", group: "民生银行"),
        ServiceTemplate("兴业悠逸商旅白金卡", 900, "CNY", .year, category: .card, icon: "card:cib-business-travel", color: "#D2CECE", url: "creditcard.cib.com.cn", group: "兴业银行"),
        ServiceTemplate("兴业悠悦健康白金卡", 900, "CNY", .year, category: .card, icon: "card:cib-health", color: "#D3CFCF", url: "creditcard.cib.com.cn", group: "兴业银行"),
        ServiceTemplate("兴业兴青年白金卡", 600, "CNY", .year, category: .card, icon: "card:cib-youth", color: "#7FA7BF", url: "creditcard.cib.com.cn", group: "兴业银行"),
        ServiceTemplate("华夏银行美国运通Safari信用卡", 3600, "CNY", .year, category: .card, icon: "card:hxb-safari", color: "#6C6B6B", url: "creditcard.hxb.com.cn", group: "华夏银行"),
        ServiceTemplate("华夏南航联名信用卡·超白金卡", 3600, "CNY", .year, category: .card, icon: "card:hxb-csair-elite", color: "#20262B", url: "creditcard.hxb.com.cn", group: "华夏银行"),
        ServiceTemplate("华夏南航联名信用卡·世界卡", 880, "CNY", .year, category: .card, icon: "card:hxb-csair-world", color: "#ABA4A2", url: "creditcard.hxb.com.cn", group: "华夏银行"),
        ServiceTemplate("华夏精英·尊尚白金信用卡", 680, "CNY", .year, category: .card, icon: "card:hxb-elite-metal", color: "#969797", url: "creditcard.hxb.com.cn", group: "华夏银行"),
        ServiceTemplate("华夏优享白金信用卡", 680, "CNY", .year, category: .card, icon: "card:hxb-youxiang", color: "#F0D2CB", url: "creditcard.hxb.com.cn", group: "华夏银行"),
        ServiceTemplate("广发尊旅系列·飞越白金卡", 4000, "CNY", .year, category: .card, icon: "card:cgb-feiyue", color: "#3F3F41", url: "card.cgbchina.com.cn", group: "广发银行"),
        ServiceTemplate("广发万事达臻瑞世界黑卡", 2500, "CNY", .year, category: .card, icon: "card:cgb-zhenrui-black", color: "#36302A", url: "card.cgbchina.com.cn", group: "广发银行"),
        ServiceTemplate("广发银联臻萃白金卡", 800, "CNY", .year, category: .card, icon: "card:cgb-zhencui", color: "#E7E5E4", url: "card.cgbchina.com.cn", group: "广发银行"),
        ServiceTemplate("广发万事达臻瑞世界卡", 800, "CNY", .year, category: .card, icon: "card:cgb-zhenrui-world", color: "#A63B3E", url: "card.cgbchina.com.cn", group: "广发银行"),
        ServiceTemplate("广发万事达臻享白金卡", 800, "CNY", .year, category: .card, icon: "card:cgb-zhenxiang", color: "#CDC5C1", url: "card.cgbchina.com.cn", group: "广发银行"),
        ServiceTemplate("广发万事达真情白金卡", 480, "CNY", .year, category: .card, icon: "card:cgb-mc-zhenqing", color: "#EFC1BF", url: "card.cgbchina.com.cn", group: "广发银行"),
        ServiceTemplate("广发车主精英白金卡", 480, "CNY", .year, category: .card, icon: "card:cgb-car-elite", color: "#323549", url: "card.cgbchina.com.cn", group: "广发银行"),
        ServiceTemplate("广发守护戎光白金卡", 480, "CNY", .year, category: .card, icon: "card:cgb-rongguang", color: "#3C5439", url: "card.cgbchina.com.cn", group: "广发银行"),
        ServiceTemplate("广发漫游城市精英白金卡", 480, "CNY", .year, category: .card, icon: "card:cgb-city-elite", color: "#C8B6AA", url: "card.cgbchina.com.cn", group: "广发银行"),
        ServiceTemplate("广发智汇白金卡", 480, "CNY", .year, category: .card, icon: "card:cgb-zhihui", color: "#8A9EB5", url: "card.cgbchina.com.cn", group: "广发银行"),
        ServiceTemplate("广发真情星钻白金卡", 480, "CNY", .year, category: .card, icon: "card:cgb-xingzuan", color: "#D1D1D1", url: "card.cgbchina.com.cn", group: "广发银行"),
        ServiceTemplate("广发国航精英白金卡", 480, "CNY", .year, category: .card, icon: "card:cgb-airchina-elite", color: "#C4C3C4", url: "card.cgbchina.com.cn", group: "广发银行"),
        ServiceTemplate("广发东航精英白金卡", 480, "CNY", .year, category: .card, icon: "card:cgb-ceair-elite", color: "#C3C2C3", url: "card.cgbchina.com.cn", group: "广发银行"),
        ServiceTemplate("广发南航精英白金卡", 480, "CNY", .year, category: .card, icon: "card:cgb-csair-elite", color: "#CACACB", url: "card.cgbchina.com.cn", group: "广发银行"),
        ServiceTemplate("广发ONE卡白金卡", 480, "CNY", .year, category: .card, icon: "card:cgb-one", color: "#161615", url: "card.cgbchina.com.cn", group: "广发银行"),
        ServiceTemplate("广发微光白金卡", 480, "CNY", .year, category: .card, icon: "card:cgb-weiguang", color: "#CAC9C2", url: "card.cgbchina.com.cn", group: "广发银行"),
        ServiceTemplate("广发智汇尊享白金卡", 480, "CNY", .year, category: .card, icon: "card:cgb-zhihui-zunxiang", color: "#DFE1E3", url: "card.cgbchina.com.cn", group: "广发银行"),
        ServiceTemplate("广发U选信用卡白金卡畅享版", 480, "CNY", .year, category: .card, icon: "card:cgb-uxuan", color: "#CAE0D9", url: "card.cgbchina.com.cn", group: "广发银行"),
        ServiceTemplate("广发臻尚白金卡（珠城粤韵版）", 480, "CNY", .year, category: .card, icon: "card:cgb-zhenshang", color: "#ECDAC2", url: "card.cgbchina.com.cn", group: "广发银行"),
        ServiceTemplate("邮储银行鼎致白金信用卡", 2600, "CNY", .year, category: .card, icon: "card:psbc-dingzhi", color: "#5F686E", url: "psbc.com", group: "邮储银行"),
        ServiceTemplate("邮储银行鼎盛白金信用卡", 2600, "CNY", .year, category: .card, icon: "card:psbc-dingsheng", color: "#2D2D2E", url: "psbc.com", group: "邮储银行"),
        ServiceTemplate("邮储银行万事达耀享世界卡", 1000, "CNY", .year, category: .card, icon: "card:psbc-mc-yaoxiang", color: "#7B9382", url: "psbc.com", group: "邮储银行"),
        ServiceTemplate("邮储银行万事达悦享世界卡", 500, "CNY", .year, category: .card, icon: "card:psbc-mc-yuexiang", color: "#1F392C", url: "psbc.com", group: "邮储银行"),
        ServiceTemplate("邮储银行鼎昌白金信用卡", 500, "CNY", .year, category: .card, icon: "card:psbc-dingchang", color: "#0D273B", url: "psbc.com", group: "邮储银行"),
        ServiceTemplate("邮储银行美国运通生活+卡", 500, "CNY", .year, category: .card, icon: "card:psbc-amex-life", color: "#1E232A", url: "psbc.com", group: "邮储银行"),
        ServiceTemplate("农行运通黑金信用卡", 3000, "CNY", .year, category: .card, icon: "card:abc-amex-black", color: "#090908", url: "abchina.com", group: "农业银行"),
        ServiceTemplate("农行至尊鼎然私人银行信用卡", 3000, "CNY", .year, category: .card, icon: "card:abc-dingran-pb", color: "#2A3252", url: "abchina.com", group: "农业银行"),
        ServiceTemplate("农行运通尊然白金信用卡", 880, "CNY", .year, category: .card, icon: "card:abc-amex-zunran", color: "#454A44", url: "abchina.com", group: "农业银行"),
        ServiceTemplate("农行万事达尊然白金信用卡", 880, "CNY", .year, category: .card, icon: "card:abc-mc-zunran", color: "#363D45", url: "abchina.com", group: "农业银行"),
        ServiceTemplate("农行银联尊然白金信用卡", 880, "CNY", .year, category: .card, icon: "card:abc-up-zunran", color: "#454444", url: "abchina.com", group: "农业银行"),
        ServiceTemplate("农行万事达尊然白金卡（智享AI版）", 880, "CNY", .year, category: .card, icon: "card:abc-mc-zunran-ai", color: "#473C49", url: "abchina.com", group: "农业银行"),
        ServiceTemplate("农行KIMI联名信用卡（高端白金卡）", 880, "CNY", .year, category: .card, icon: "card:abc-kimi", color: "#3A3A3A", url: "abchina.com", group: "农业银行"),
        ServiceTemplate("农行万事达全球支付白金卡", 580, "CNY", .year, category: .card, icon: "card:abc-mc-global", color: "#DACFB7", url: "abchina.com", group: "农业银行"),
        ServiceTemplate("农行车主白金信用卡尊享版", 580, "CNY", .year, category: .card, icon: "card:abc-car-zunxiang", color: "#353430", url: "abchina.com", group: "农业银行"),
        ServiceTemplate("农行车主白金信用卡优享版", 580, "CNY", .year, category: .card, icon: "card:abc-car-youxiang", color: "#504741", url: "abchina.com", group: "农业银行"),
        // Chase
        ServiceTemplate("Chase Sapphire Preferred", 95, "USD", .year, category: .card, icon: "card:chase-preferred", color: "#0E365B", url: "chase.com", group: "Chase"),
        ServiceTemplate("Chase Sapphire Reserve", 795, "USD", .year, category: .card, icon: "card:chase-reserve", color: "#1A202E", url: "chase.com", group: "Chase"),
        ServiceTemplate("United Explorer Card", 150, "USD", .year, category: .card, icon: "card:chase-united-explorer", color: "#194C86", url: "chase.com", group: "Chase"),
        ServiceTemplate("United Quest Card", 350, "USD", .year, category: .card, icon: "card:chase-united-quest", color: "#542E5E", url: "chase.com", group: "Chase"),
        ServiceTemplate("United Club Card", 695, "USD", .year, category: .card, icon: "card:chase-united-club", color: "#3C3C3D", url: "chase.com", group: "Chase"),
        ServiceTemplate("Southwest Rapid Rewards Plus", 99, "USD", .year, category: .card, icon: "card:chase-sw-plus", color: "#80878E", url: "chase.com", group: "Chase"),
        ServiceTemplate("Southwest Rapid Rewards Premier", 149, "USD", .year, category: .card, icon: "card:chase-sw-premier", color: "#2F396E", url: "chase.com", group: "Chase"),
        ServiceTemplate("Southwest Rapid Rewards Priority", 229, "USD", .year, category: .card, icon: "card:chase-sw-priority", color: "#34406D", url: "chase.com", group: "Chase"),
        ServiceTemplate("Marriott Bonvoy Boundless", 95, "USD", .year, category: .card, icon: "card:chase-marriott-boundless", color: "#344866", url: "chase.com", group: "Chase"),
        ServiceTemplate("Marriott Bonvoy Bountiful", 250, "USD", .year, category: .card, icon: "card:chase-marriott-bountiful", color: "#30404F", url: "chase.com", group: "Chase"),
        ServiceTemplate("The Ritz-Carlton Card", 450, "USD", .year, category: .card, icon: "card:chase-ritz-carlton", color: "#1F201B", url: "chase.com", group: "Chase"),
        ServiceTemplate("IHG One Rewards Premier", 150, "USD", .year, category: .card, icon: "card:chase-ihg-premier", color: "#8796A6", url: "chase.com", group: "Chase"),
        ServiceTemplate("IHG One Rewards Premier Select", 350, "USD", .year, category: .card, icon: "card:chase-ihg-premier-select", color: "#3B5565", url: "chase.com", group: "Chase"),
        ServiceTemplate("World of Hyatt Card", 95, "USD", .year, category: .card, icon: "card:chase-hyatt", color: "#AAACB0", url: "chase.com", group: "Chase"),
        ServiceTemplate("Disney Premier Visa", 49, "USD", .year, category: .card, icon: "card:chase-disney-premier", color: "#48547E", url: "chase.com", group: "Chase"),
        ServiceTemplate("Disney Inspire Visa", 149, "USD", .year, category: .card, icon: "card:chase-disney-inspire", color: "#3E3727", url: "chase.com", group: "Chase"),
        ServiceTemplate("Air Canada Aeroplan Card", 195, "USD", .year, category: .card, icon: "card:chase-aeroplan", color: "#A07957", url: "chase.com", group: "Chase"),
        ServiceTemplate("British Airways Visa Signature", 95, "USD", .year, category: .card, icon: "card:chase-british-airways", color: "#1B273D", url: "chase.com", group: "Chase"),
        ServiceTemplate("Aer Lingus Visa Signature", 95, "USD", .year, category: .card, icon: "card:chase-aer-lingus", color: "#0D636F", url: "chase.com", group: "Chase"),
        ServiceTemplate("Iberia Visa Signature", 95, "USD", .year, category: .card, icon: "card:chase-iberia", color: "#B82431", url: "chase.com", group: "Chase"),
        ServiceTemplate("Ink Business Preferred", 95, "USD", .year, category: .card, icon: "card:chase-ink-preferred", color: "#1D2A44", url: "chase.com", group: "Chase"),
        ServiceTemplate("Ink Business Premier", 195, "USD", .year, category: .card, icon: "card:chase-ink-premier", color: "#151D2F", url: "chase.com", group: "Chase"),
        ServiceTemplate("Sapphire Reserve for Business", 795, "USD", .year, category: .card, icon: "card:chase-reserve-business", color: "#2C354D", url: "chase.com", group: "Chase"),
        ServiceTemplate("United Business Card", 150, "USD", .year, category: .card, icon: "card:chase-united-business", color: "#215277", url: "chase.com", group: "Chase"),
        ServiceTemplate("United Club Business Card", 695, "USD", .year, category: .card, icon: "card:chase-united-club-business", color: "#3E3E3F", url: "chase.com", group: "Chase"),
        ServiceTemplate("Southwest Premier Business", 149, "USD", .year, category: .card, icon: "card:chase-sw-premier-business", color: "#413D3F", url: "chase.com", group: "Chase"),
        ServiceTemplate("Southwest Performance Business", 299, "USD", .year, category: .card, icon: "card:chase-sw-performance-business", color: "#322F30", url: "chase.com", group: "Chase"),
        ServiceTemplate("IHG One Rewards Business", 200, "USD", .year, category: .card, icon: "card:chase-ihg-business", color: "#E0E0E1", url: "chase.com", group: "Chase"),
        ServiceTemplate("World of Hyatt Business", 199, "USD", .year, category: .card, icon: "card:chase-hyatt-business", color: "#4A4F52", url: "chase.com", group: "Chase"),
        // American Express
        ServiceTemplate("American Express Platinum", 895, "USD", .year, category: .card, icon: "card:amex-platinum", color: "#B6B8BA", url: "americanexpress.com", group: "American Express"),
        ServiceTemplate("American Express Gold", 325, "USD", .year, category: .card, icon: "card:amex-gold", color: "#B6A564", url: "americanexpress.com", group: "American Express"),
        ServiceTemplate("Amex Classic Green", 150, "USD", .year, category: .card, icon: "card:amex-green", color: "#A4C0A7", url: "americanexpress.com", group: "American Express"),
        ServiceTemplate("Amex Blue Cash Preferred", 95, "USD", .year, category: .card, icon: "card:amex-blue-cash-preferred", color: "#2C3850", url: "americanexpress.com", group: "American Express"),
        ServiceTemplate("Delta SkyMiles Gold", 150, "USD", .year, category: .card, icon: "card:amex-delta-gold", color: "#B69C66", url: "americanexpress.com", group: "American Express"),
        ServiceTemplate("Delta SkyMiles Platinum", 350, "USD", .year, category: .card, icon: "card:amex-delta-platinum", color: "#A9AEAF", url: "americanexpress.com", group: "American Express"),
        ServiceTemplate("Delta SkyMiles Reserve", 650, "USD", .year, category: .card, icon: "card:amex-delta-reserve", color: "#41505A", url: "americanexpress.com", group: "American Express"),
        ServiceTemplate("Hilton Honors Surpass", 150, "USD", .year, category: .card, icon: "card:amex-hilton-surpass", color: "#284871", url: "americanexpress.com", group: "American Express"),
        ServiceTemplate("Hilton Honors Aspire", 550, "USD", .year, category: .card, icon: "card:hilton-aspire", color: "#1A385B", url: "americanexpress.com", group: "American Express"),
        ServiceTemplate("Marriott Bonvoy Bevy", 250, "USD", .year, category: .card, icon: "card:amex-marriott-bevy", color: "#606162", url: "americanexpress.com", group: "American Express"),
        ServiceTemplate("Marriott Bonvoy Brilliant", 650, "USD", .year, category: .card, icon: "card:marriott-brilliant", color: "#242424", url: "americanexpress.com", group: "American Express"),
        ServiceTemplate("Amex Platinum for Schwab", 895, "USD", .year, category: .card, icon: "card:amex-schwab-platinum", color: "#B6B7BA", url: "schwab.com", group: "American Express"),
        ServiceTemplate("Amex Platinum for Morgan Stanley", 895, "USD", .year, category: .card, icon: "card:amex-morgan-stanley-platinum", color: "#B1B6B7", url: "morganstanley.com", group: "American Express"),
        ServiceTemplate("Amex EveryDay Preferred", 95, "USD", .year, category: .card, icon: "card:amex-everyday-preferred", color: "#DBDEE0", url: "americanexpress.com", group: "American Express"),
        ServiceTemplate("Amex Marriott Bonvoy", 95, "USD", .year, category: .card, icon: "card:amex-marriott-bonvoy", color: "#B1B9BB", url: "americanexpress.com", group: "American Express"),
        ServiceTemplate("Amex Business Platinum", 895, "USD", .year, category: .card, icon: "card:amex-business-platinum", color: "#B5B6B8", url: "americanexpress.com", group: "American Express"),
        ServiceTemplate("Amex Business Gold", 375, "USD", .year, category: .card, icon: "card:amex-business-gold", color: "#B5A564", url: "americanexpress.com", group: "American Express"),
        ServiceTemplate("Amex Business Green", 95, "USD", .year, category: .card, icon: "card:amex-business-green", color: "#A4BFA6", url: "americanexpress.com", group: "American Express"),
        ServiceTemplate("Graphite Business Cash Unlimited", 295, "USD", .year, category: .card, icon: "card:amex-graphite", color: "#515F6A", url: "americanexpress.com", group: "American Express"),
        ServiceTemplate("Delta SkyMiles Gold Business", 150, "USD", .year, category: .card, icon: "card:amex-delta-gold-business", color: "#B69C66", url: "americanexpress.com", group: "American Express"),
        ServiceTemplate("Delta SkyMiles Platinum Business", 350, "USD", .year, category: .card, icon: "card:amex-delta-platinum-business", color: "#A8ADAE", url: "americanexpress.com", group: "American Express"),
        ServiceTemplate("Delta SkyMiles Reserve Business", 650, "USD", .year, category: .card, icon: "card:amex-delta-reserve-business", color: "#42515B", url: "americanexpress.com", group: "American Express"),
        ServiceTemplate("Hilton Honors Business", 195, "USD", .year, category: .card, icon: "card:amex-hilton-business", color: "#194F94", url: "americanexpress.com", group: "American Express"),
        ServiceTemplate("Marriott Bonvoy Business", 125, "USD", .year, category: .card, icon: "card:amex-marriott-business", color: "#8B9BAF", url: "americanexpress.com", group: "American Express"),
        ServiceTemplate("Amex Plum Card", 250, "USD", .year, category: .card, icon: "card:amex-plum", color: "#7A3146", url: "americanexpress.com", group: "American Express"),
        // Citi
        ServiceTemplate("Citi Strata Premier", 95, "USD", .year, category: .card, icon: "card:citi-strata", color: "#747378", url: "citi.com", group: "Citi"),
        ServiceTemplate("Citi Strata Elite", 595, "USD", .year, category: .card, icon: "card:citi-strata-elite", color: "#2C2E2E", url: "citi.com", group: "Citi"),
        ServiceTemplate("Citi AAdvantage Platinum Select", 99, "USD", .year, category: .card, icon: "card:citi-aa-platinum", color: "#838386", url: "citi.com", group: "Citi"),
        ServiceTemplate("Citi AAdvantage Globe", 350, "USD", .year, category: .card, icon: "card:citi-aa-globe", color: "#36444A", url: "citi.com", group: "Citi"),
        ServiceTemplate("Citi AAdvantage Executive", 695, "USD", .year, category: .card, icon: "card:citi-aa-executive", color: "#4E4F4F", url: "citi.com", group: "Citi"),
        ServiceTemplate("Citi AAdvantage Business", 99, "USD", .year, category: .card, icon: "card:citi-aa-business", color: "#7F8385", url: "citi.com", group: "Citi"),
        // Bank of America
        ServiceTemplate("BofA Premium Rewards", 95, "USD", .year, category: .card, icon: "card:boa-premium-rewards", color: "#3B3C3D", url: "bankofamerica.com", group: "Bank of America"),
        ServiceTemplate("BofA Premium Rewards Elite", 550, "USD", .year, category: .card, icon: "card:boa-premium-rewards-elite", color: "#2B2728", url: "bankofamerica.com", group: "Bank of America"),
        ServiceTemplate("Atmos Rewards Ascent", 95, "USD", .year, category: .card, icon: "card:boa-atmos-ascent", color: "#213459", url: "bankofamerica.com", group: "Bank of America"),
        ServiceTemplate("Atmos Rewards Summit", 395, "USD", .year, category: .card, icon: "card:boa-atmos-summit", color: "#212223", url: "bankofamerica.com", group: "Bank of America"),
        ServiceTemplate("Atmos Rewards Business", 195, "USD", .year, category: .card, icon: "card:boa-atmos-business", color: "#69727A", url: "bankofamerica.com", group: "Bank of America"),
        ServiceTemplate("Air France KLM Visa Signature", 89, "USD", .year, category: .card, icon: "card:boa-air-france", color: "#224251", url: "bankofamerica.com", group: "Bank of America"),
        ServiceTemplate("Allways Rewards Visa", 59, "USD", .year, category: .card, icon: "card:boa-allways", color: "#12568F", url: "bankofamerica.com", group: "Bank of America"),
        ServiceTemplate("Royal ONE Plus Visa Signature", 99, "USD", .year, category: .card, icon: "card:boa-royal-one-plus", color: "#37383C", url: "bankofamerica.com", group: "Bank of America"),
        // Wells Fargo
        ServiceTemplate("Wells Fargo Autograph Journey", 95, "USD", .year, category: .card, icon: "card:wf-autograph-journey", color: "#4D3838", url: "wellsfargo.com", group: "Wells Fargo"),
        ServiceTemplate("Choice Privileges Select Mastercard", 95, "USD", .year, category: .card, icon: "card:wf-choice-select", color: "#3A4140", url: "wellsfargo.com", group: "Wells Fargo"),
        // HSBC
        ServiceTemplate("HSBC Elite Mastercard", 495, "USD", .year, category: .card, icon: "card:hsbc-elite", color: "#131312", url: "us.hsbc.com", group: "HSBC"),
        ServiceTemplate("HSBC Premier Mastercard", 95, "USD", .year, category: .card, icon: "card:hsbc-premier", color: "#56315E", url: "us.hsbc.com", group: "HSBC"),
        // Capital One
        ServiceTemplate("Capital One Venture X", 395, "USD", .year, category: .card, icon: "card:venture-x", color: "#143754", url: "capitalone.com", group: "Capital One"),
        ServiceTemplate("Capital One Venture", 95, "USD", .year, category: .card, icon: "card:venture", color: "#0D2547", url: "capitalone.com", group: "Capital One"),
        ServiceTemplate("Capital One SavorOne", 39, "USD", .year, category: .card, icon: "card:cap1-savorone", color: "#A04833", url: "capitalone.com", group: "Capital One"),
        ServiceTemplate("Capital One QuicksilverOne", 39, "USD", .year, category: .card, icon: "card:cap1-quicksilverone", color: "#78848F", url: "capitalone.com", group: "Capital One"),
        ServiceTemplate("Capital One Venture X Business", 395, "USD", .year, category: .card, icon: "card:cap1-venture-x-business", color: "#0F3350", url: "capitalone.com", group: "Capital One"),
        ServiceTemplate("Capital One Venture Business", 95, "USD", .year, category: .card, icon: "card:cap1-venture-business", color: "#0B2446", url: "capitalone.com", group: "Capital One"),
        ServiceTemplate("Capital One Spark Cash Plus", 150, "USD", .year, category: .card, icon: "card:cap1-spark-cash-plus", color: "#0B1C0B", url: "capitalone.com", group: "Capital One"),
        ServiceTemplate("Capital One Spark Cash", 95, "USD", .year, category: .card, icon: "card:cap1-spark-cash", color: "#0D4A2E", url: "capitalone.com", group: "Capital One"),
        // Barclays
        ServiceTemplate("JetBlue Plus Card", 99, "USD", .year, category: .card, icon: "card:barclays-jetblue-plus", color: "#152E56", url: "barclaycardus.com", group: "Barclays"),
        ServiceTemplate("JetBlue Premier Card", 499, "USD", .year, category: .card, icon: "card:barclays-jetblue-premier", color: "#9D9D9D", url: "barclaycardus.com", group: "Barclays"),
        ServiceTemplate("JetBlue Business Card", 99, "USD", .year, category: .card, icon: "card:barclays-jetblue-business", color: "#183157", url: "barclaycardus.com", group: "Barclays"),
        ServiceTemplate("Frontier Airlines World Mastercard", 99, "USD", .year, category: .card, icon: "card:barclays-frontier", color: "#21492C", url: "barclaycardus.com", group: "Barclays"),
        ServiceTemplate("Lufthansa Miles & More World Elite Mastercard", 89, "USD", .year, category: .card, icon: "card:barclays-lufthansa", color: "#1A1B1B", url: "barclaycardus.com", group: "Barclays"),
        ServiceTemplate("Emirates Skywards Premium World Elite Mastercard", 499, "USD", .year, category: .card, icon: "card:barclays-emirates-premium", color: "#B89D89", url: "barclaycardus.com", group: "Barclays"),
        ServiceTemplate("Emirates Skywards Rewards World Elite Mastercard", 99, "USD", .year, category: .card, icon: "card:barclays-emirates-rewards", color: "#9F8C8D", url: "barclaycardus.com", group: "Barclays"),
        ServiceTemplate("Wyndham Rewards Earner Premier Card", 395, "USD", .year, category: .card, icon: "card:barclays-wyndham-earner-premier", color: "#19202A", url: "barclaycardus.com", group: "Barclays"),
        ServiceTemplate("Wyndham Rewards Earner Plus Card", 95, "USD", .year, category: .card, icon: "card:barclays-wyndham-earner-plus", color: "#325992", url: "barclaycardus.com", group: "Barclays"),
        ServiceTemplate("Wyndham Rewards Earner Business Card", 149, "USD", .year, category: .card, icon: "card:barclays-wyndham-earner-business", color: "#1E2B4E", url: "barclaycardus.com", group: "Barclays"),
        // Bilt
        ServiceTemplate("Bilt Palladium Card", 495, "USD", .year, category: .card, icon: "card:bilt-palladium", color: "#8B8883", url: "bilt.com", group: "Bilt"),
        ServiceTemplate("Bilt Obsidian Card", 95, "USD", .year, category: .card, icon: "card:bilt-obsidian", color: "#282828", url: "bilt.com", group: "Bilt"),
        // U.S. Bank
        ServiceTemplate("U.S. Bank Business Essentials Plus Visa Signature", 295, "USD", .year, category: .card, icon: "card:usbank-biz-essentials-plus", color: "#2B2B34", url: "usbank.com", group: "U.S. Bank"),
        ServiceTemplate("U.S. Bank Business Altitude Connect Visa Signature", 95, "USD", .year, category: .card, icon: "card:usbank-biz-altitude-connect", color: "#414050", url: "usbank.com", group: "U.S. Bank"),
        // Truist
        ServiceTemplate("Truist Enjoy Beyond Credit Card", 95, "USD", .year, category: .card, icon: "card:truist-enjoy-beyond", color: "#494642", url: "truist.com", group: "Truist"),
    ]
}
