import SwiftUI

/// Sheet that starts from a list of common services and pushes the editor.
struct AddSubscriptionFlow: View {
    @Environment(\.dismiss) private var dismiss
    @AppStorage(AppSettings.baseCurrencyKey) private var baseCurrency = AppSettings.defaultCurrency
    @AppStorage(AppSettings.defaultReminderDaysKey) private var defaultReminderDays = AppSettings.defaultReminderDays
    @State private var searchText = Self.initialSearch

    /// Debug builds can pass `-addSearch 白金` to photograph a filtered catalog.
    private static var initialSearch: String {
        #if DEBUG
        UserDefaults.standard.string(forKey: "addSearch") ?? ""
        #else
        ""
        #endif
    }

    private var matches: [ServiceTemplate] {
        guard !searchText.isEmpty else { return ServiceTemplate.all }
        return ServiceTemplate.all.filter { $0.name.localizedCaseInsensitiveContains(searchText) }
    }

    private let columns = [GridItem(.adaptive(minimum: 96), spacing: 12)]
    /// Cards are chosen by their face, so they get room to be recognised.
    private let cardColumns = [GridItem(.adaptive(minimum: 150), spacing: 16, alignment: .top)]

    var body: some View {
        NavigationStack {
            ScrollView {
                VStack(alignment: .leading, spacing: Theme.Space.xxl) {
                    NavigationLink {
                        editor(for: customDraft)
                    } label: {
                        HStack(spacing: 14) {
                            Image(systemName: "square.and.pencil")
                                .font(.title3.weight(.semibold))
                                .foregroundStyle(.white)
                                .frame(width: 48, height: 48)
                                .background(Theme.inkSolid, in: RoundedRectangle(cornerRadius: 14, style: .continuous))
                            VStack(alignment: .leading, spacing: 3) {
                                Text(L10n.t("自定义订阅", "Custom subscription"))
                                    .font(.headline)
                                Text(L10n.t("房租、话费、信用卡年费……任何定期支出", "Rent, phone bills, card annual fees, or any recurring cost"))
                                    .font(.caption)
                                    .foregroundStyle(.secondary)
                            }
                            Spacer()
                            Image(systemName: "chevron.right")
                                .font(.footnote.weight(.semibold))
                                .foregroundStyle(.tertiary)
                        }
                        .card(padding: 14)
                    }
                    .buttonStyle(.plain)

                    ForEach(SubscriptionCategory.allCases) { category in
                        let templates = matches.filter { $0.category == category }
                        if !templates.isEmpty {
                            VStack(alignment: .leading, spacing: 12) {
                                Text(category.title)
                                    .font(.title3.weight(.semibold))
                                    .padding(.horizontal, 4)
                                ForEach(groups(of: templates), id: \.key) { group in
                                    if !group.key.isEmpty {
                                        Text(groupTitle(group.key))
                                            .font(.subheadline)
                                            .foregroundStyle(.secondary)
                                            .padding(.horizontal, 4)
                                            .padding(.top, Theme.Space.m)
                                    }
                                    LazyVGrid(columns: category == .card ? cardColumns : columns, spacing: category == .card ? Theme.Space.xl : Theme.Space.m) {
                                        ForEach(group.templates) { template in
                                            NavigationLink {
                                                editor(for: draft(from: template))
                                            } label: {
                                                if category == .card {
                                                    CardTemplateTile(template: template)
                                                } else {
                                                    TemplateTile(template: template)
                                                }
                                            }
                                            .buttonStyle(PressableStyle())
                                        }
                                    }
                                }
                            }
                        }
                    }

                    if matches.isEmpty {
                        ContentUnavailableView(
                            L10n.t("没有找到“\(searchText)”", "No results for “\(searchText)”"),
                            systemImage: "magnifyingglass",
                            description: Text(L10n.t("可以点击上方“自定义订阅”手动添加", "Use Custom subscription above to add it yourself"))
                        )
                    }
                }
                .padding()
            }
            .canvasBackground()
            .searchable(text: $searchText, placement: .navigationBarDrawer(displayMode: .always), prompt: L10n.t("搜索 Netflix、爱奇艺、ChatGPT…", "Search Netflix, ChatGPT…"))
            .navigationTitle(L10n.t("添加订阅", "Add subscription"))
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .cancellationAction) {
                    Button(L10n.t("取消", "Cancel")) { dismiss() }
                }
            }
        }
    }

    /// Splits templates into sub-groups (card issuers), keeping the catalog order.
    private func groups(of templates: [ServiceTemplate]) -> [(key: String, templates: [ServiceTemplate])] {
        var result: [(key: String, templates: [ServiceTemplate])] = []
        for template in templates {
            if let index = result.firstIndex(where: { $0.key == template.group }) {
                result[index].templates.append(template)
            } else {
                result.append((key: template.group, templates: [template]))
            }
        }
        return result
    }

    private func groupTitle(_ key: String) -> String {
        switch key {
        case ServiceTemplate.chinaGroup: L10n.t("国内", "China")
        case ServiceTemplate.usGroup: L10n.t("美国", "United States")
        case ServiceTemplate.usAutoGroup: L10n.t("美国 · 车险 / 房屋险", "US · Auto & Home")
        case ServiceTemplate.usHealthGroup: L10n.t("美国 · 医疗险", "US · Health")
        default: key
        }
    }

    private var customDraft: SubscriptionDraft {
        var draft = SubscriptionDraft(currencyCode: baseCurrency)
        draft.reminderDaysBefore = defaultReminderDays
        return draft
    }

    private func draft(from template: ServiceTemplate) -> SubscriptionDraft {
        var draft = SubscriptionDraft(template: template)
        draft.reminderDaysBefore = defaultReminderDays
        return draft
    }

    private func editor(for draft: SubscriptionDraft) -> some View {
        SubscriptionEditorView(draft: draft) { dismiss() }
    }
}

private struct CardTemplateTile: View {
    let template: ServiceTemplate

    var body: some View {
        VStack(alignment: .leading, spacing: Theme.Space.m) {
            GeometryReader { proxy in
                CardFace(icon: template.icon, width: proxy.size.width)
            }
            .aspectRatio(1.586, contentMode: .fit)
            VStack(alignment: .leading, spacing: 2) {
                Text(template.name)
                    .font(.footnote.weight(.medium))
                    .lineLimit(2, reservesSpace: true)
                    .multilineTextAlignment(.leading)
                Text("\(Money.format(template.price, code: template.currencyCode))\(template.cycle.suffix)")
                    .font(.footnote)
                    .monospacedDigit()
                    .foregroundStyle(.secondary)
            }
        }
    }
}

private struct TemplateTile: View {
    let template: ServiceTemplate

    var body: some View {
        VStack(spacing: 8) {
            IconTile(icon: template.icon, colorHex: template.colorHex, size: 50)
            VStack(spacing: 2) {
                Text(template.name)
                    .font(.caption.weight(.medium))
                    .lineLimit(1)
                    .minimumScaleFactor(0.8)
                Text("\(Money.format(template.price, code: template.currencyCode))\(template.cycle.suffix)")
                    .font(.caption2)
                    .foregroundStyle(.secondary)
                    .lineLimit(1)
            }
        }
        .frame(maxWidth: .infinity)
        .padding(.vertical, 14)
        .padding(.horizontal, 6)
        .background(Theme.surface, in: RoundedRectangle(cornerRadius: 18, style: .continuous))
    }
}
