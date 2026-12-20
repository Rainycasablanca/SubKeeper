import Foundation
import SwiftData

enum SampleData {
    @MainActor
    static func insert(into context: ModelContext, now: Date = .now) {
        for subscription in make(now: now) {
            context.insert(subscription)
        }
        try? context.save()
    }

    static func make(now: Date = .now) -> [Subscription] {
        let calendar = Calendar.current
        let today = calendar.startOfDay(for: now)

        func template(_ name: String) -> ServiceTemplate {
            ServiceTemplate.all.first { $0.name == name }!
        }

        /// A start date whose next billing day is `nextIn` days away, `periodsAgo` cycles after the first payment.
        func anchor(nextIn days: Int, cycle: BillingCycle, periodsAgo: Int) -> Date {
            let next = calendar.date(byAdding: .day, value: days, to: today)!
            return cycle.occurrence(-periodsAgo, anchor: next, calendar: calendar)
        }

        func make(
            _ name: String,
            nextIn days: Int,
            periodsAgo: Int,
            paymentMethod: String,
            price: Double? = nil,
            isTrial: Bool = false,
            isPaused: Bool = false,
            notes: String = ""
        ) -> Subscription {
            let t = template(name)
            return Subscription(
                name: t.name,
                price: price ?? t.price,
                currencyCode: t.currencyCode,
                cycle: t.cycle,
                startDate: isTrial
                    ? calendar.date(byAdding: .day, value: days, to: today)!
                    : anchor(nextIn: days, cycle: t.cycle, periodsAgo: periodsAgo),
                category: t.category,
                icon: t.icon,
                colorHex: t.colorHex,
                paymentMethod: paymentMethod,
                notes: notes,
                urlString: t.urlString,
                isPaused: isPaused,
                isTrial: isTrial
            )
        }

        return [
            make("iCloud+ 200GB", nextIn: 1, periodsAgo: 26, paymentMethod: "Apple ID 余额", notes: "家人共享"),
            make("Netflix", nextIn: 2, periodsAgo: 14, paymentMethod: "招商银行信用卡"),
            make("Claude Pro", nextIn: 3, periodsAgo: 0, paymentMethod: "Visa 信用卡", isTrial: true, notes: "试用结束前记得评估"),
            make("Spotify", nextIn: 5, periodsAgo: 31, paymentMethod: "PayPal"),
            make("ChatGPT Plus", nextIn: 9, periodsAgo: 18, paymentMethod: "Visa 信用卡"),
            make("哔哩哔哩大会员", nextIn: 14, periodsAgo: 40, paymentMethod: "支付宝"),
            make("爱奇艺 VIP", nextIn: 20, periodsAgo: 9, paymentMethod: "微信支付"),
            make("健身房月卡", nextIn: 23, periodsAgo: 6, paymentMethod: "储蓄卡"),
            make("Keep 会员", nextIn: 41, periodsAgo: 4, paymentMethod: "支付宝"),
            make("Microsoft 365", nextIn: 118, periodsAgo: 2, paymentMethod: "支付宝"),
            make("京东 PLUS", nextIn: 203, periodsAgo: 3, paymentMethod: "京东白条"),
            make("百度网盘超级会员", nextIn: 12, periodsAgo: 11, paymentMethod: "微信支付", isPaused: true, notes: "暂时用不到，先停掉"),
            make("招商银行经典版白金卡", nextIn: 46, periodsAgo: 2, paymentMethod: "招商银行信用卡", notes: "参考年费，消费达标后可按规定减免"),
            make("American Express Platinum", nextIn: 80, periodsAgo: 1, paymentMethod: "American Express", notes: "Reference annual fee"),
        ]
    }
}
