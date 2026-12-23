import SwiftUI

/// Find a service or a card, then confirm price and date. Cards are chosen by their real faces.
struct AddSubscriptionFlow: View {
    let onAdded: (Subscription) -> Void

    @Environment(\.dismiss) private var dismiss
    @AppStorage(AppSettings.baseCurrencyKey) private var baseCurrency = AppSettings.defaultCurrency
    @AppStorage(AppSettings.defaultReminderDaysKey) private var defaultReminderDays = AppSettings.defaultReminderDays
    @State private var searchText = Self.debugValue("addSearch")
    @State private var category = SubscriptionCategory(rawValue: Self.debugValue("addCategory"))
    @State private var issuer: String?

    /// Debug builds can pass `-addSearch 白金` or `-addCategory card` to photograph a filtered catalog.
    private static func debugValue(_ key: String) -> String {
        #if DEBUG
        UserDefaults.standard.string(forKey: key) ?? ""
        #else
        ""
        #endif
    }

    private struct Section: Identifiable {
        let category: SubscriptionCategory
        let group: String
        var templates: [ServiceTemplate]
        var id: String { category.rawValue + "|" + group }
    }

    private var matches: [ServiceTemplate] {
        ServiceTemplate.all.filter { template in
            if !searchText.isEmpty {
                return template.name.localizedCaseInsensitiveContains(searchText) || template.group.localizedCaseInsensitiveContains(searchText)
            }
            return (category == nil || template.category == category) && (issuer == nil || template.group == issuer)
        }
    }

    /// Sections in catalog order; cards are split by issuer.
    private var sections: [Section] {
        var result: [Section] = []
        let found = Dictionary(grouping: matches, by: \.category)
        for category in SubscriptionCategory.allCases {
            for template in found[category] ?? [] {
                if let index = result.firstIndex(where: { $0.category == category && $0.group == template.group }) {
                    result[index].templates.append(template)
                } else {
                    result.append(Section(category: category, group: template.group, templates: [template]))
                }
            }
        }
        return result
    }

    private var issuers: [String] {
        guard let category else { return [] }
        var seen = Set<String>()
        return ServiceTemplate.all.filter { $0.category == category && !$0.group.isEmpty && seen.insert($0.group).inserted }.map(\.group)
    }

    private let iconColumns = [GridItem(.adaptive(minimum: 100), spacing: Theme.Space.m, alignment: .top)]
    private let cardColumns = [GridItem(.adaptive(minimum: 150), spacing: Theme.Space.m, alignment: .top)]

    var body: some View {
        let sections = self.sections
        NavigationStack {
            ScrollViewReader { scroller in
                ScrollView {
                    LazyVStack(alignment: .leading, spacing: 28) {
                        Color.clear.frame(height: 0).id("top")
                        ForEach(sections) { section in
                            VStack(alignment: .leading, spacing: Theme.Space.m) {
                                Text(title(of: section))
                                    .font(.title3.weight(.semibold))
                                    .padding(.horizontal, 4)
                                    .accessibilityAddTraits(.isHeader)
                                if section.category == .card {
                                    LazyVGrid(columns: cardColumns, spacing: Theme.Space.m) {
                                        ForEach(section.templates) { template in
                                            link(to: template) { CardTemplateTile(template: template) }
                                        }
                                    }
                                } else {
                                    LazyVGrid(columns: iconColumns, spacing: Theme.Space.m) {
                                        ForEach(section.templates) { template in
                                            link(to: template) { ServiceTemplateTile(template: template) }
                                        }
                                    }
                                }
                            }
                        }
                        custom(isOnlyChoice: sections.isEmpty)
                    }
                    .padding(.horizontal, 20)
                    .padding(.bottom, Theme.Space.xxl)
                    .frame(maxWidth: 640)
                    .frame(maxWidth: .infinity)
                }
                .scrollDismissesKeyboard(.immediately)
                .onChange(of: category) { scroller.scrollTo("top", anchor: .top) }
                .onChange(of: issuer) { scroller.scrollTo("top", anchor: .top) }
            }
            .safeAreaInset(edge: .top, spacing: 0) { if searchText.isEmpty { filters } }
            .canvasBackground()
            .searchable(text: $searchText, placement: .navigationBarDrawer(displayMode: .always), prompt: L10n.t("搜索服务、银行或卡名", "Search services, banks or cards"))
            .navigationTitle(L10n.t("添加", "Add"))
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .cancellationAction) {
                    Button(L10n.t("取消", "Cancel")) { dismiss() }
                }
                ToolbarItem(placement: .primaryAction) {
                    NavigationLink(L10n.t("自定义", "Custom")) { editor(for: customDraft) }
                }
            }
        }
    }

    private var filters: some View {
        VStack(spacing: Theme.Space.xs) {
            rail {
                FilterChip(title: L10n.t("全部", "All"), isSelected: category == nil) { select(nil) }
                ForEach(SubscriptionCategory.allCases.filter { $0 != .other }) { item in
                    FilterChip(title: item.title, isSelected: category == item) { select(category == item ? nil : item) }
                }
            }
            if issuers.count > 1 {
                rail {
                    ForEach(issuers, id: \.self) { item in
                        Button {
                            issuer = issuer == item ? nil : item
                        } label: {
                            Text(groupTitle(item))
                                .font(.subheadline.weight(issuer == item ? .semibold : .medium))
                                .foregroundStyle(issuer == item ? Theme.accent : issuer == nil ? .primary : Theme.secondary)
                                .padding(.horizontal, 8)
                                .frame(height: 44)
                                .contentShape(Rectangle())
                        }
                        .buttonStyle(.plain)
                        .accessibilityAddTraits(issuer == item ? .isSelected : [])
                    }
                }
            }
        }
        .padding(.bottom, Theme.Space.s)
        .background(Theme.canvas)
    }

    private func rail(@ViewBuilder content: () -> some View) -> some View {
        ScrollView(.horizontal, showsIndicators: false) {
            HStack(spacing: Theme.Space.s) { content() }
                .padding(.horizontal, 20)
        }
    }

    private func select(_ newValue: SubscriptionCategory?) {
        category = newValue
        issuer = nil
    }

    private func custom(isOnlyChoice: Bool) -> some View {
        NavigationLink {
            editor(for: customDraft)
        } label: {
            VStack(alignment: .leading, spacing: 4) {
                Text(isOnlyChoice ? L10n.t("没有找到“\(searchText)”", "No results for “\(searchText)”") : L10n.t("没有你要的？", "Can't find it?"))
                    .font(.headline)
                Text(L10n.t("自己填一个：房租、话费、任何定期支出都可以", "Enter your own: rent, phone bills, any recurring cost"))
                    .font(.subheadline)
                    .foregroundStyle(.secondary)
                    .multilineTextAlignment(.leading)
            }
            .card(padding: 20)
        }
        .buttonStyle(PressableStyle())
        .padding(.top, isOnlyChoice ? Theme.Space.xl : 0)
    }

    private func link(to template: ServiceTemplate, @ViewBuilder label: () -> some View) -> some View {
        NavigationLink {
            editor(for: draft(from: template))
        } label: {
            label()
        }
        .buttonStyle(PressableStyle())
    }

    private func title(of section: Section) -> String {
        section.group.isEmpty ? section.category.title : groupTitle(section.group)
    }

    private func groupTitle(_ key: String) -> String {
        switch key {
        case ServiceTemplate.chinaGroup: L10n.t("国内", "China")
        case ServiceTemplate.usGroup: L10n.t("美国", "United States")
        case ServiceTemplate.usAutoGroup: L10n.t("美国车险与房屋险", "US auto and home")
        case ServiceTemplate.usHealthGroup: L10n.t("美国医疗险", "US health")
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
        SubscriptionEditorView(draft: draft) { added in
            if let added { onAdded(added) } else { dismiss() }
        }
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
            TemplateCaption(template: template, alignment: .leading)
        }
        .padding(14)
        .templateTile()
    }
}

private struct ServiceTemplateTile: View {
    let template: ServiceTemplate

    var body: some View {
        VStack(spacing: Theme.Space.m) {
            IconTile(icon: template.icon, colorHex: template.colorHex, size: 60)
            TemplateCaption(template: template, alignment: .center)
        }
        .frame(maxWidth: .infinity)
        .padding(.horizontal, 6)
        .padding(.top, 20)
        .padding(.bottom, 12)
        .templateTile()
    }
}

/// Name and price. A short name leaves its spare line at the bottom, so the two always stay together.
private struct TemplateCaption: View {
    let template: ServiceTemplate
    let alignment: HorizontalAlignment

    var body: some View {
        // Three invisible lines set the height; the text sits at their top.
        Text(verbatim: " \n \n ")
            .font(.footnote)
            .frame(maxWidth: .infinity)
            .hidden()
            .overlay(alignment: Alignment(horizontal: alignment, vertical: .top)) {
                VStack(alignment: alignment, spacing: 2) {
                    Text(template.name)
                        .font(.footnote.weight(.semibold))
                        .lineLimit(2)
                        .multilineTextAlignment(alignment == .leading ? .leading : .center)
                        .foregroundStyle(Color.primary)
                    Text("\(Money.format(template.price, code: template.currencyCode))\(template.cycle.suffix)")
                        .font(.footnote)
                        .monospacedDigit()
                        .foregroundStyle(Theme.secondary)
                        .lineLimit(1)
                        .minimumScaleFactor(0.8)
                }
            }
            .accessibilityElement(children: .combine)
    }
}

private extension View {
    func templateTile() -> some View {
        background(Theme.surface, in: RoundedRectangle(cornerRadius: 24, style: .continuous))
    }
}
