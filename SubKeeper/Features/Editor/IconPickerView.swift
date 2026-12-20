import SwiftUI

struct IconPickerView: View {
    @Binding var icon: String
    let colorHex: String

    @Environment(\.dismiss) private var dismiss
    @State private var monogram = ""

    private let columns = [GridItem(.adaptive(minimum: 52), spacing: 12)]

    /// Every brand logo used by the service templates, so an existing subscription can switch to one.
    static let brandIcons: [String] = {
        var seen = Set<String>()
        return ServiceTemplate.all.map(\.icon).filter { $0.hasPrefix("logo:") && seen.insert($0).inserted }
    }()

    var body: some View {
        ScrollView {
            VStack(alignment: .leading, spacing: 20) {
                VStack(alignment: .leading, spacing: 10) {
                    Text(L10n.t("文字图标", "Text icon"))
                        .font(.subheadline.weight(.semibold))
                        .foregroundStyle(.secondary)
                    HStack(spacing: 12) {
                        IconTile(icon: monogram.isEmpty ? "?" : monogram, colorHex: colorHex, size: 44)
                        TextField(L10n.t("输入 1–2 个字，例如 N、爱", "1–2 characters, e.g. N"), text: $monogram)
                            .textFieldStyle(.roundedBorder)
                            .onChange(of: monogram) { _, newValue in
                                if newValue.count > 2 { monogram = String(newValue.prefix(2)) }
                            }
                        Button(L10n.t("使用", "Use")) {
                            icon = monogram
                            dismiss()
                        }
                        .buttonStyle(.borderedProminent)
                        .disabled(monogram.trimmingCharacters(in: .whitespaces).isEmpty)
                    }
                }
                .card()

                VStack(alignment: .leading, spacing: 10) {
                    Text(L10n.t("品牌图标", "Brand icons"))
                        .font(.subheadline.weight(.semibold))
                        .foregroundStyle(.secondary)
                    LazyVGrid(columns: columns, spacing: 12) {
                        ForEach(Self.brandIcons, id: \.self) { brand in
                            Button {
                                icon = brand
                                dismiss()
                            } label: {
                                IconTile(icon: brand, colorHex: colorHex, size: 52)
                                    .overlay {
                                        if brand == icon {
                                            RoundedRectangle(cornerRadius: 52 * 0.28 + 3, style: .continuous)
                                                .strokeBorder(Theme.accent, lineWidth: 3)
                                                .padding(-5)
                                        }
                                    }
                            }
                            .buttonStyle(.plain)
                        }
                    }
                    .padding(.vertical, 6)
                }
                .card()

                VStack(alignment: .leading, spacing: 10) {
                    Text(L10n.t("符号图标", "Symbol icons"))
                        .font(.subheadline.weight(.semibold))
                        .foregroundStyle(.secondary)
                    LazyVGrid(columns: columns, spacing: 12) {
                        ForEach(Theme.symbols, id: \.self) { symbol in
                            Button {
                                icon = symbol
                                dismiss()
                            } label: {
                                IconTile(icon: symbol, colorHex: colorHex, size: 52)
                                    .overlay {
                                        if symbol == icon {
                                            RoundedRectangle(cornerRadius: 52 * 0.28 + 3, style: .continuous)
                                                .strokeBorder(Theme.accent, lineWidth: 3)
                                                .padding(-5)
                                        }
                                    }
                            }
                            .buttonStyle(.plain)
                        }
                    }
                    .padding(.vertical, 6)
                }
                .card()
            }
            .padding()
        }
        .background(Color(.systemGroupedBackground))
        .navigationTitle(L10n.t("选择图标", "Choose icon"))
        .navigationBarTitleDisplayMode(.inline)
        .onAppear {
            if !IconTile.isSymbol(icon) && !icon.hasPrefix("logo:") && !icon.hasPrefix("card:") { monogram = icon }
        }
    }
}
