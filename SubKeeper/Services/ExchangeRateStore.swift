import Foundation
import Observation

/// Daily reference rates published by the European Central Bank.
/// All four supported currencies (CNY, USD, GBP, EUR) are in that table.
@MainActor
@Observable
final class ExchangeRateStore {
    static let shared = ExchangeRateStore()

    private(set) var revision = 0
    private(set) var isRefreshing = false
    private(set) var lastError: String?
    private(set) var ecbDate = ""
    private(set) var ecbPerEUR: [String: Double] = [:]

    private let cacheURL: URL = {
        let folder = FileManager.default.urls(for: .applicationSupportDirectory, in: .userDomainMask)[0]
        try? FileManager.default.createDirectory(at: folder, withIntermediateDirectories: true)
        return folder.appending(path: "exchange-rates.json")
    }()

    var sourceSummary: String {
        guard !ecbDate.isEmpty else { return L10n.t("尚未获取汇率", "Rates not loaded yet") }
        return L10n.t("欧洲央行参考汇率 · \(ecbDate)", "ECB reference rates · \(ecbDate)")
    }

    init() {
        loadFallback()
        loadCache()
    }

    /// Loads the bundled snapshot so conversions work before the first network refresh.
    nonisolated static func bootstrapFallbackRates() {
        guard RateSnapshot.current.ecbPerEUR.isEmpty,
              let snapshot = loadBundledSnapshot() else { return }
        RateSnapshot.current = RateSnapshot(ecbPerEUR: snapshot.ecbPerEUR)
    }

    func refresh() async {
        guard !isRefreshing else { return }
        isRefreshing = true
        lastError = nil
        defer { isRefreshing = false }

        guard let result = await fetchECB() else {
            lastError = L10n.t("暂时无法更新汇率，正在使用上次保存的汇率。", "Couldn't update rates. Using the last saved rates.")
            return
        }
        ecbPerEUR = result.rates
        ecbDate = result.date
        RateSnapshot.current = RateSnapshot(ecbPerEUR: ecbPerEUR)
        saveCache()
        revision += 1
    }

    nonisolated static func convert(_ amount: Double, from source: String, to target: String) -> Double {
        guard source != target else { return amount }
        guard let rate = RateSnapshot.current.cross(from: source, to: target) else { return amount }
        return amount * rate
    }

    nonisolated static func unitRate(from source: String, to target: String) -> Double? {
        if source == target { return 1 }
        return RateSnapshot.current.cross(from: source, to: target)
    }

    private func loadFallback() {
        guard let snapshot = Self.loadBundledSnapshot() else { return }
        apply(snapshot)
    }

    private func loadCache() {
        guard let data = try? Data(contentsOf: cacheURL),
              let snapshot = try? JSONDecoder().decode(CachedRates.self, from: data),
              !snapshot.ecbPerEUR.isEmpty else { return }
        apply(snapshot)
        revision += 1
    }

    private func apply(_ snapshot: CachedRates) {
        ecbPerEUR = snapshot.ecbPerEUR
        ecbDate = snapshot.ecbDate
        RateSnapshot.current = RateSnapshot(ecbPerEUR: ecbPerEUR)
    }

    private func saveCache() {
        let snapshot = CachedRates(ecbDate: ecbDate, ecbPerEUR: ecbPerEUR)
        if let data = try? JSONEncoder().encode(snapshot) {
            try? data.write(to: cacheURL, options: .atomic)
        }
    }

    private nonisolated static func loadBundledSnapshot() -> CachedRates? {
        let bundles = [Bundle.main, Bundle(for: ExchangeRateStore.self)] + Bundle.allBundles
        for bundle in bundles {
            if let url = bundle.url(forResource: "FallbackRates", withExtension: "json"),
               let data = try? Data(contentsOf: url),
               let snapshot = try? JSONDecoder().decode(CachedRates.self, from: data) {
                return snapshot
            }
        }
        return nil
    }

    private func fetchECB() async -> (date: String, rates: [String: Double])? {
        guard let url = URL(string: "https://www.ecb.europa.eu/stats/eurofxref/eurofxref-daily.xml") else { return nil }
        guard let (data, response) = try? await URLSession.shared.data(from: url),
              (response as? HTTPURLResponse)?.statusCode == 200,
              let parsed = ECBParser.parse(data) else { return nil }
        let kept = parsed.rates.filter { CurrencyCatalog.isSupported($0.key) || $0.key == "EUR" }
        guard CurrencyCatalog.supportedCodes.allSatisfy({ kept[$0] != nil }) else { return nil }
        return (parsed.date, kept)
    }
}

private struct CachedRates: Codable {
    var ecbDate: String
    var ecbPerEUR: [String: Double]
}

/// Lock-protected copy so model code can convert without hopping to the main actor.
struct RateSnapshot {
    private static let lock = NSLock()
    nonisolated(unsafe) private static var stored = RateSnapshot(ecbPerEUR: [:])

    static var current: RateSnapshot {
        get { lock.lock(); defer { lock.unlock() }; return stored }
        set { lock.lock(); stored = newValue; lock.unlock() }
    }

    var ecbPerEUR: [String: Double]

    /// ECB quotes each currency as units per 1 euro.
    func cross(from source: String, to target: String) -> Double? {
        guard let sourceRate = ecbPerEUR[source], let targetRate = ecbPerEUR[target], sourceRate != 0 else { return nil }
        return targetRate / sourceRate
    }
}

enum ECBParser {
    static func parse(_ data: Data) -> (date: String, rates: [String: Double])? {
        let parser = XMLParser(data: data)
        let delegate = Delegate()
        parser.delegate = delegate
        guard parser.parse(), let date = delegate.date, delegate.rates.count > 1 else { return nil }
        var rates = delegate.rates
        rates["EUR"] = 1
        return (date, rates)
    }

    private final class Delegate: NSObject, XMLParserDelegate {
        var date: String?
        var rates: [String: Double] = [:]

        func parser(
            _ parser: XMLParser,
            didStartElement elementName: String,
            namespaceURI: String?,
            qualifiedName qName: String?,
            attributes attributeDict: [String: String] = [:]
        ) {
            if let time = attributeDict["time"] { date = time }
            if let currency = attributeDict["currency"], let rate = attributeDict["rate"], let value = Double(rate) {
                rates[currency] = value
            }
        }
    }
}
