import CoreTransferable
import Foundation
import UniformTypeIdentifiers

struct CSVExport: Transferable {
    let text: String

    static var transferRepresentation: some TransferRepresentation {
        FileRepresentation(exportedContentType: .commaSeparatedText) { export in
            let url = FileManager.default.temporaryDirectory.appending(path: L10n.t("订阅清单.csv", "subscriptions.csv"))
            try export.text.write(to: url, atomically: true, encoding: .utf8)
            return SentTransferredFile(url)
        }
    }

    @MainActor
    init(subscriptions: [Subscription], baseCurrency: String) {
        let header = [
            L10n.t("名称", "Name"), L10n.t("价格", "Price"), L10n.t("币种", "Currency"),
            L10n.t("周期", "Cycle"), L10n.t("下次扣费", "Next payment"),
            L10n.t("每月折合(\(baseCurrency))", "Monthly (\(baseCurrency))"),
            L10n.t("类别", "Category"), L10n.t("付款方式", "Payment method"),
            L10n.t("状态", "Status"), L10n.t("备注", "Notes"),
        ]
        let rows = subscriptions.sorted { $0.name < $1.name }.map { subscription -> [String] in
            let next = subscription.nextPaymentDate().map { $0.formatted(.iso8601.year().month().day()) } ?? ""
            let status = subscription.isPaused
                ? L10n.t("已暂停", "Paused")
                : (subscription.isTrialActive() ? L10n.t("试用中", "Trial") : L10n.t("活跃", "Active"))
            return [
                subscription.name,
                String(format: "%.2f", subscription.price),
                subscription.currencyCode,
                subscription.cycle.title,
                next,
                String(format: "%.2f", subscription.monthlyCost(in: baseCurrency)),
                subscription.category.title,
                subscription.paymentMethod,
                status,
                subscription.notes,
            ]
        }
        let lines = ([header] + rows).map { $0.map(Self.escape).joined(separator: ",") }
        // The BOM lets Excel detect UTF-8 so Chinese text isn't garbled.
        text = "\u{FEFF}" + lines.joined(separator: "\n")
    }

    private static func escape(_ field: String) -> String {
        guard field.contains(where: { $0 == "," || $0 == "\"" || $0 == "\n" }) else { return field }
        return "\"\(field.replacingOccurrences(of: "\"", with: "\"\""))\""
    }
}
