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
        #expect(cards.count == 365)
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
struct HomeTests {
    let samples = SampleData.make()
    var active: [Subscription] { samples.filter { !$0.isPaused } }

    /// Nothing may get lost: due soon or due next year, each active subscription shows up.
    @Test func upcomingShowsEveryActiveSubscriptionInDateOrder() {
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

    @Test func yearAddsUpItsMonths() {
        let plan = YearPlan(subscriptions: samples, page: 0, currency: "CNY")
        #expect(plan.months.count == 12)
        let start = plan.months[0].date
        let end = Calendar.current.date(byAdding: .year, value: 1, to: start)!
        let expected = Charges.total(Charges.charges(samples, in: DateInterval(start: start, end: end)), in: "CNY")
        #expect(abs(plan.total - expected) < 0.01)
    }

    /// Every day appears once, on its own weekday, in full weeks.
    @Test func monthGridPutsEachDayUnderItsWeekday() {
        let calendar = Calendar.current
        for offset in -14...14 {
            let month = calendar.date(byAdding: .month, value: offset, to: .now)!
            for firstWeekday in [1, 2] {
                let grid = MonthGrid(month: month, firstWeekday: firstWeekday)
                #expect(grid.days.count % 7 == 0)
                #expect(grid.days.compactMap { $0 }.count == calendar.range(of: .day, in: .month, for: month)!.count)
                for (index, day) in grid.days.enumerated() {
                    guard let day else { continue }
                    #expect(calendar.component(.weekday, from: day) == (index + firstWeekday - 1) % 7 + 1)
                }
            }
        }
    }

    @Test func amountSplitsIntoSymbolWholeAndCents() {
        let amount = AmountDisplay.Parts(1701.92, code: "CNY")
        #expect(amount.symbol == "¥" && amount.whole == "1,701" && amount.cents == ".92")
        let whole = AmountDisplay.Parts(20, code: "USD")
        #expect(whole.symbol == "$" && whole.whole == "20" && whole.cents.isEmpty)
    }

    @Test @MainActor func overviewSentenceNamesWhatIsStillDue() {
        let near = Charges.near(samples)
        let (lead, rest) = OverviewPage.sentence(ahead: Array(near.prefix(4)), next: near.first)
        #expect(lead.contains("4"))
        #expect(rest.contains("iCloud") && rest.contains("Netflix"))
        #expect(!OverviewPage.sentence(ahead: [], next: near.first).lead.isEmpty)
        #expect(!OverviewPage.sentence(ahead: [], next: nil).lead.isEmpty)
    }

    /// Typing a well-known name brings its logo along, but never replaces an icon chosen by hand.
    @Test func knownNamesBringTheirLogo() {
        var typed = SubscriptionDraft(currencyCode: "CNY")
        typed.name = "netflix "
        typed.adoptKnownLogo()
        #expect(typed.icon == "logo:netflix" && typed.category == .video)
        typed.name = "Spotify"
        typed.adoptKnownLogo()
        #expect(typed.icon == "logo:spotify" && typed.category == .music)
        typed.icon = "star.fill"
        typed.name = "Netflix"
        typed.adoptKnownLogo()
        #expect(typed.icon == "star.fill")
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

    /// Whatever order the database returns, the lists look the same.
    @Test func equalPricesKeepTheirOrder() {
        for sort in AllSort.allCases {
            let forward = AllContents(subscriptions: samples, sort: sort, search: "", currency: "CNY")
            let backward = AllContents(subscriptions: samples.reversed(), sort: sort, search: "", currency: "CNY")
            #expect(forward.cards.map(\.name) == backward.cards.map(\.name))
            #expect(forward.groups.map(\.title) == backward.groups.map(\.title))
            #expect(forward.groups.map { $0.items.map(\.name) } == backward.groups.map { $0.items.map(\.name) })
        }
    }

    /// A pulled card has to be clear of the cards in front of it, or it would seem to jump through them when it takes off.
    @Test func pulledCardClearsTheWallet() {
        let height = Double(CardArt.height(for: Wallet.cardWidth)), width = Double(Wallet.cardWidth)
        /// How far the corners of a leaning card reach above and below its center.
        func reach(_ degrees: Double) -> Double {
            let angle = abs(degrees) * .pi / 180
            return height / 2 * cos(angle) + width / 2 * sin(angle)
        }
        for count in 2...20 {
            for index in 0..<count {
                let bottom = Double(Wallet.drop(index, of: count) - Wallet.lift) + reach(Wallet.turn(index, of: count))
                for other in (index + 1)..<max(count, index + 1) {
                    #expect(bottom <= Double(Wallet.drop(other, of: count)) - reach(Wallet.turn(other, of: count)))
                }
            }
        }
    }
}
