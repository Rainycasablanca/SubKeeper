import SwiftUI

struct IconPickerView: View {
    @Binding var icon: String
    let colorHex: String
    /// The picture of the card this is about, if it is one.
    var faces: [String] = []

    @Environment(\.dismiss) private var dismiss
    @State private var monogram = ""

    private let columns = [GridItem(.adaptive(minimum: 52), spacing: 14)]

    /// Every brand logo used by the service templates, so an existing subscription can switch to one.
    static let brandIcons: [String] = {
        var seen = Set<String>()
        return ServiceTemplate.all.map(\.icon).filter { $0.hasPrefix("logo:") && seen.insert($0).inserted }
    }()

    var body: some View {
        ScrollView {
            VStack(alignment: .leading, spacing: 28) {
                if !faces.isEmpty {
                    section(L10n.t("卡面", "Card")) {
                        HStack(spacing: Theme.Space.l) {
                            ForEach(faces, id: \.self) { face in
                                Button { choose(face) } label: {
                                    CardArt(icon: face, width: 128)
                                        .overlay {
                                            if face == icon { RoundedRectangle(cornerRadius: 11, style: .continuous).strokeBorder(Theme.accent, lineWidth: 3).padding(-5) }
                                        }
                                }
                                .buttonStyle(PressableStyle())
                                .accessibilityLabel(L10n.t("卡面", "Card"))
                                .accessibilityAddTraits(face == icon ? .isSelected : [])
                            }
                            Spacer(minLength: 0)
                        }
                    }
                }
                section(L10n.t("文字", "Text")) {
                    HStack(spacing: Theme.Space.m) {
                        IconTile(icon: monogram.isEmpty ? "Aa" : monogram, colorHex: colorHex, size: 52)
                        TextField(L10n.t("一两个字，例如 N、爱", "One or two characters, e.g. N"), text: $monogram)
                            .padding(.horizontal, Theme.Space.l)
                            .frame(height: 44)
                            .background(Theme.fill, in: Capsule())
                            .submitLabel(.done)
                            .onSubmit { useMonogram() }
                            .onChange(of: monogram) { _, newValue in
                                if newValue.count > 2 { monogram = String(newValue.prefix(2)) }
                            }
                        Button(L10n.t("使用", "Use"), action: useMonogram)
                            .fontWeight(.semibold)
                            .frame(minWidth: 44, minHeight: 44)
                            .disabled(trimmedMonogram.isEmpty)
                    }
                }
                section(L10n.t("品牌", "Brands")) { grid(Self.brandIcons) }
                section(L10n.t("符号", "Symbols")) { grid(Theme.symbols) }
            }
            .padding(.horizontal, 20)
            .padding(.vertical, Theme.Space.m)
            .frame(maxWidth: 640)
            .frame(maxWidth: .infinity)
        }
        .scrollDismissesKeyboard(.immediately)
        .canvasBackground()
        .navigationTitle(L10n.t("选择图标", "Choose icon"))
        .navigationBarTitleDisplayMode(.inline)
        .onAppear {
            if !IconTile.isSymbol(icon) && !icon.hasPrefix("logo:") && !icon.hasPrefix("card:") { monogram = icon }
        }
    }

    private var trimmedMonogram: String { monogram.trimmingCharacters(in: .whitespaces) }

    private func useMonogram() {
        guard !trimmedMonogram.isEmpty else { return }
        choose(trimmedMonogram)
    }

    private func choose(_ item: String) {
        icon = item
        dismiss()
    }

    private func section(_ title: String, @ViewBuilder content: () -> some View) -> some View {
        VStack(alignment: .leading, spacing: Theme.Space.m) {
            Text(title)
                .font(.title3.weight(.semibold))
                .padding(.horizontal, 4)
                .accessibilityAddTraits(.isHeader)
            content()
                .padding(18)
                .frame(maxWidth: .infinity)
                .tile()
        }
    }

    private func grid(_ icons: [String]) -> some View {
        LazyVGrid(columns: columns, spacing: 18) {
            ForEach(icons, id: \.self) { item in
                Button { choose(item) } label: {
                    IconTile(icon: item, colorHex: colorHex, size: 52)
                        .overlay {
                            if item == icon {
                                RoundedRectangle(cornerRadius: 52 * 0.226 + 5, style: .continuous)
                                    .strokeBorder(Theme.accent, lineWidth: 3)
                                    .padding(-5)
                            }
                        }
                }
                .buttonStyle(PressableStyle())
                .accessibilityLabel(item.replacingOccurrences(of: "logo:", with: ""))
                .accessibilityAddTraits(item == icon ? .isSelected : [])
            }
        }
    }
}
