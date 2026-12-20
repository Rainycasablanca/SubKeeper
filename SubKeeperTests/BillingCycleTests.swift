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
        #expect(cards.count == 103)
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
