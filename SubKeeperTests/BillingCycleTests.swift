import Foundation
import Testing
import UIKit
@testable import SubKeeper

struct BillingCycleTests {
    let calendar: Calendar = {
        var calendar = Calendar(identifier: .gregorian)
        calendar.timeZone = TimeZone(identifier: "Asia/Shanghai")!
        return calendar
    }()

    func date(_ year: Int, _ month: Int, _ day: Int) -> Date {
        calendar.date(from: DateComponents(year: year, month: month, day: day))!
    }

    @Test func monthlyKeepsAnchorDayAfterShortMonths() {
        let cycle = BillingCycle(unit: .month)
        let anchor = date(2026, 1, 31)
        #expect(cycle.occurrence(1, anchor: anchor, calendar: calendar) == date(2026, 2, 28))
        #expect(cycle.occurrence(2, anchor: anchor, calendar: calendar) == date(2026, 3, 31))
    }

    @Test func nextDateIsTodayWhenDueToday() {
        let cycle = BillingCycle(unit: .month)
        #expect(cycle.nextDate(onOrAfter: date(2026, 12, 20), anchor: date(2025, 3, 20), calendar: calendar) == date(2026, 12, 20))
    }

    @Test func nextDateMovesToNextPeriodAfterDueDay() {
        let cycle = BillingCycle(unit: .month)
        #expect(cycle.nextDate(onOrAfter: date(2026, 12, 21), anchor: date(2025, 3, 20), calendar: calendar) == date(2027, 1, 20))
    }

    @Test func futureAnchorIsItsOwnNextDate() {
        let cycle = BillingCycle(unit: .year)
        #expect(cycle.nextDate(onOrAfter: date(2026, 12, 20), anchor: date(2027, 2, 1), calendar: calendar) == date(2027, 2, 1))
    }

    @Test func weeklyAndCustomCycles() {
        #expect(BillingCycle(unit: .week, count: 2).nextDate(onOrAfter: date(2026, 12, 20), anchor: date(2026, 12, 1), calendar: calendar) == date(2026, 12, 29))
        #expect(BillingCycle(unit: .month, count: 3).nextDate(onOrAfter: date(2026, 12, 20), anchor: date(2026, 1, 15), calendar: calendar) == date(2027, 1, 15))
        #expect(BillingCycle(unit: .year).nextDate(onOrAfter: date(2026, 12, 20), anchor: date(2024, 2, 29), calendar: calendar) == date(2027, 2, 28))
    }

    @Test func occurrencesInsideAMonth() {
        let weekly = BillingCycle(unit: .week)
        let december = DateInterval(start: date(2026, 12, 1), end: date(2027, 1, 1))
        #expect(weekly.occurrences(in: december, anchor: date(2026, 11, 3), calendar: calendar).count == 5)

        let yearly = BillingCycle(unit: .year)
        #expect(yearly.occurrences(in: december, anchor: date(2020, 12, 25), calendar: calendar) == [date(2026, 12, 25)])
        #expect(yearly.occurrences(in: december, anchor: date(2020, 11, 25), calendar: calendar).isEmpty)
    }

    @Test func occurrenceCountIncludesAnchorAndToday() {
        let cycle = BillingCycle(unit: .month)
        #expect(cycle.occurrenceCount(through: date(2026, 12, 20), anchor: date(2026, 12, 20), calendar: calendar) == 1)
        #expect(cycle.occurrenceCount(through: date(2026, 12, 19), anchor: date(2026, 12, 20), calendar: calendar) == 0)
        #expect(cycle.occurrenceCount(through: date(2026, 12, 20), anchor: date(2026, 1, 20), calendar: calendar) == 12)
        #expect(cycle.occurrenceCount(through: date(2026, 12, 20), anchor: date(2026, 1, 21), calendar: calendar) == 11)
    }

    @Test func monthlyFactorNormalizesCycles() {
        #expect(abs(BillingCycle(unit: .year).monthlyFactor - 1.0 / 12) < 0.0001)
        #expect(abs(BillingCycle(unit: .month).monthlyFactor - 1) < 0.0001)
        #expect(abs(BillingCycle(unit: .month, count: 3).monthlyFactor - 1.0 / 3) < 0.0001)
    }

    @Test func titlesAndSuffixes() {
        UserDefaults.standard.set(AppLanguage.zhHans.rawValue, forKey: L10n.languageKey)
        #expect(BillingCycle(unit: .month).title == "每月")
        #expect(BillingCycle(unit: .month, count: 3).title == "每季度")
        #expect(BillingCycle(unit: .week, count: 2).suffix == "/2周")
        UserDefaults.standard.set(AppLanguage.english.rawValue, forKey: L10n.languageKey)
        #expect(BillingCycle(unit: .month).title == "Monthly")
        UserDefaults.standard.set(AppLanguage.zhHans.rawValue, forKey: L10n.languageKey)
    }

    @Test func currencyConversionUsesECBCrossRates() {
        ExchangeRateStore.bootstrapFallbackRates()
        let usdToCny = CurrencyConverter.convert(1, from: "USD", to: "CNY")
        let cnyToUsd = CurrencyConverter.convert(usdToCny, from: "CNY", to: "USD")
        #expect(usdToCny > 1)
        #expect(abs(cnyToUsd - 1) < 0.0001)
        #expect(CurrencyConverter.convert(5, from: "CNY", to: "CNY") == 5)
        #expect(CurrencyCatalog.supportedCodes == ["CNY", "USD", "GBP", "EUR"])
        let gbpToEur = CurrencyConverter.convert(1, from: "GBP", to: "EUR")
        #expect(gbpToEur > 1)
    }

    @Test func sampleDataIsConsistent() {
        let samples = SampleData.make(now: date(2026, 12, 20))
        #expect(samples.count == 14)
        #expect(samples.contains { $0.name == "招商银行经典版白金卡" && $0.icon.hasPrefix("card:") && $0.cycle.unit == .year })
        let cards = ServiceTemplate.all.filter { $0.category == .card }
        #expect(cards.count == 245)
        #expect(cards.allSatisfy { ["CNY", "USD"].contains($0.currencyCode) })
        #expect(cards.allSatisfy { !$0.group.isEmpty && $0.icon.hasPrefix("card:") && $0.price > 0 })
        #expect(Set(ServiceTemplate.all.map(\.name)).count == ServiceTemplate.all.count)
        #expect(ServiceTemplate.all.filter { $0.category == .telecom }.count == 13)
        #expect(ServiceTemplate.all.filter { $0.category == .insurance }.count == 16)
        #expect(Set(samples.map(\.name)).count == samples.count)
        for subscription in samples where !subscription.isPaused {
            let next = subscription.nextPaymentDate(from: date(2026, 12, 20))
            #expect(next != nil && next! >= date(2026, 12, 20))
        }
    }

    @Test func moneyUsesPlainSymbols() {
        #expect(Money.format(1070.34, code: "CNY") == "¥1,070.34")
        #expect(Money.format(22.1, code: "USD") == "$22.10")
        #expect(Money.format(30, code: "GBP") == "£30")
        #expect(Money.format(5, code: "EUR") == "€5")
        #expect(!Money.format(12, code: "CNY").contains("CN"))
    }

    @MainActor @Test func everyTemplateIconHasAnAsset() {
        for template in ServiceTemplate.all {
            if template.icon.hasPrefix("card:") {
                #expect(BrandLogo.cardImage(for: template.icon) != nil, "missing card art for \(template.name)")
            } else if let asset = BrandLogo.assetName(for: template.icon) {
                #expect(UIImage(named: asset) != nil, "missing logo for \(template.name)")
            }
        }
    }
}

@MainActor
struct RiverTests {
    let samples = SampleData.make()
    var active: [Subscription] { samples.filter { !$0.isPaused } }

    /// The home river must never lose anything: due soon or due next year, each active subscription is on it.
    @Test func homeRiverShowsEveryActiveSubscriptionInDateOrder() {
        let near = Charges.near(samples), later = Charges.later(samples)
        #expect(Set((near + later).map(\.subscription.id)) == Set(active.map(\.id)))
        #expect(Set(near.map(\.subscription.id)).isDisjoint(with: later.map(\.subscription.id)))
        let dates = (near + later).map(\.date)
        #expect(dates == dates.sorted())
    }

    @Test func pausedSubscriptionsKeepPastPaymentsButGetNoNewOnes() {
        let calendar = Calendar.current
        let today = calendar.startOfDay(for: .now)
        let paused = samples.filter(\.isPaused)
        let year = DateInterval(start: calendar.date(byAdding: .year, value: -1, to: today)!, end: calendar.date(byAdding: .year, value: 1, to: today)!)
        let charges = Charges.charges(paused, in: year)
        #expect(!charges.isEmpty)
        #expect(charges.allSatisfy { $0.date < today })
    }

    @Test func flowRowsFillTheLayoutAndStayOnScreen() {
        let layout = FlowLayout(near: Charges.near(samples), later: Charges.later(samples), width: 393)
        let used = layout.rows.reduce(0) { $0 + $1.gap + $1.height }
        #expect(abs(layout.height - used - 40) < 0.01)
        #expect(layout.rows.allSatisfy { $0.center - $0.half > 60 && $0.textX(in: 393) < 300 })
        #expect(layout.rows.filter(\.startsLater).count == 1)
    }

    @Test func yearAddsUpItsMonthsAndFillsTheDialOnce() {
        let plan = YearPlan(subscriptions: samples, page: 0, currency: "CNY")
        #expect(Set(plan.months.map(\.position)) == Set(0..<12))
        let start = plan.months[0].date
        let end = Calendar.current.date(byAdding: .year, value: 1, to: start)!
        let expected = Charges.total(Charges.charges(samples, in: DateInterval(start: start, end: end)), in: "CNY")
        #expect(abs(plan.total - expected) < 0.01)
    }

    @Test func touchingTheDialPicksTheMonthUnderTheFinger() {
        let rect = CGRect(x: 0, y: 0, width: 300, height: 300)
        for month in 0..<12 {
            let point = Dial.point(in: rect, radius: 100, angle: .degrees(Double(month) * 30 + 15))
            #expect(Dial.month(at: point, diameter: 300) == month)
        }
    }

    /// Only real credit cards go in the wallet; apps stay in the list, and nothing is lost or shown twice.
    @Test func walletHoldsOnlyRealCards() {
        for sort in AllSort.allCases {
            let contents = AllContents(subscriptions: samples, sort: sort, search: "", currency: "CNY")
            #expect(contents.cards.allSatisfy { $0.category == .card && !$0.isPaused })
            #expect(!contents.cards.isEmpty)
            let shown = contents.cards.map(\.id) + contents.groups.flatMap(\.items).map(\.id)
            #expect(shown.count == samples.count)
            #expect(Set(shown) == Set(samples.map(\.id)))
        }
        let search = AllContents(subscriptions: samples, sort: .name, search: "netflix", currency: "CNY")
        #expect(search.cards.isEmpty && search.groups.flatMap(\.items).count == 1)
        #expect(AllContents(subscriptions: samples, sort: .name, search: "没有这个", currency: "CNY").isEmpty)
    }

    @Test func anyRiverCanFlowIntoAnyOther() {
        let short = RiverProfile(stops: [RiverStop(y: 0, half: 4, center: 100), RiverStop(y: 50, half: 40, center: 120)], height: 100)
        let empty = RiverProfile(stops: [], height: 0)
        #expect(short.samples.values.count == empty.samples.values.count)
        #expect(short.samples.values.first == 4)
        #expect(short.samples.values.suffix(2) == [40, 120])
        #expect((short.samples - short.samples).magnitudeSquared == 0)
    }

    @Test func moreMoneyMeansAWiderRiverThatStillFits() {
        let widths = [0, 21, 134, 299, 3600, 20000].map { RiverScale.half(cny: $0) }
        #expect(widths == widths.sorted())
        #expect(widths.last! < 92)
    }
}
