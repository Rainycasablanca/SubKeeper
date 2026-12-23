import SwiftData
import SwiftUI

struct SubscriptionEditorView: View {
    private let existing: Subscription?
    private let onFinish: () -> Void

    @Environment(\.modelContext) private var context
    @State private var draft: SubscriptionDraft
    @FocusState private var focusedField: Field?

    private enum Field { case name, price }

    init(draft: SubscriptionDraft, onFinish: @escaping () -> Void) {
        existing = nil
        _draft = State(initialValue: draft)
        self.onFinish = onFinish
    }

    init(editing subscription: Subscription, onFinish: @escaping () -> Void) {
        existing = subscription
        _draft = State(initialValue: SubscriptionDraft(subscription: subscription))
        self.onFinish = onFinish
    }

    var body: some View {
        Form {
            Section {
                preview
            }
            .listRowBackground(Color.clear)
            .listRowInsets(EdgeInsets())
            .listRowSeparator(.hidden)

            Section {
                LabeledContent(L10n.t("名称", "Name")) {
                    TextField(L10n.t("例如 Netflix", "e.g. Netflix"), text: $draft.name)
                        .multilineTextAlignment(.trailing)
                        .focused($focusedField, equals: .name)
                }
                LabeledContent(L10n.t("价格", "Price")) {
                    TextField("0", text: $draft.priceText)
                        .multilineTextAlignment(.trailing)
                        .monospacedDigit()
                        .keyboardType(.decimalPad)
                        .focused($focusedField, equals: .price)
                }
                Picker(L10n.t("币种", "Currency"), selection: $draft.currencyCode) {
                    ForEach(CurrencyConverter.currencies) { currency in
                        Text("\(currency.code) · \(currency.name)").tag(currency.code)
                    }
                }
                Picker(L10n.t("类别", "Category"), selection: $draft.category) {
                    ForEach(SubscriptionCategory.allCases) { category in
                        Label(category.title, systemImage: category.symbol).tag(category)
                    }
                }
            }

            Section {
                Picker(L10n.t("周期", "Cycle"), selection: $draft.unit) {
                    ForEach(BillingUnit.allCases) { unit in
                        Text(unit.shortName).tag(unit)
                    }
                }
                .pickerStyle(.segmented)
                Stepper(value: $draft.count, in: 1...36) {
                    LabeledContent(L10n.t("扣费频率", "Frequency"), value: draft.cycle.title)
                }
                Toggle(L10n.t("免费试用中", "Free trial"), isOn: $draft.isTrial.animation())
                DatePicker(draft.isTrial ? L10n.t("试用结束日", "Trial ends") : L10n.t("首次扣费日", "First payment"), selection: $draft.startDate, displayedComponents: .date)
            } footer: {
                if !draft.isPaused {
                    Text(L10n.t("下次扣费：\(DateText.full(draft.nextPaymentDate))（\(DateText.relative(draft.nextPaymentDate))）", "Next payment: \(DateText.full(draft.nextPaymentDate)) (\(DateText.relative(draft.nextPaymentDate)))"))
                }
            }

            Section {
                Toggle(L10n.t("扣费前提醒我", "Remind me before billing"), isOn: $draft.reminderEnabled.animation())
                if draft.reminderEnabled {
                    Picker(L10n.t("提醒时间", "When"), selection: $draft.reminderDaysBefore) {
                        ForEach(AppSettings.reminderDayOptions, id: \.self) { days in
                            Text(AppSettings.reminderDayTitle(days)).tag(days)
                        }
                    }
                }
            }

            Section(L10n.t("外观", "Appearance")) {
                NavigationLink {
                    IconPickerView(icon: $draft.icon, colorHex: draft.colorHex)
                } label: {
                    HStack {
                        Text(L10n.t("图标", "Icon"))
                        Spacer()
                        IconTile(icon: draft.icon, colorHex: draft.colorHex, size: 30)
                    }
                }
                ScrollView(.horizontal, showsIndicators: false) {
                    HStack(spacing: 10) {
                        ForEach(Theme.swatches, id: \.self) { hex in
                            Circle()
                                .fill(Color(hex: hex))
                                .frame(width: 30, height: 30)
                                .overlay {
                                    if hex.caseInsensitiveCompare(draft.colorHex) == .orderedSame {
                                        Image(systemName: "checkmark")
                                            .font(.caption.weight(.bold))
                                            .foregroundStyle(.white)
                                    }
                                }
                                .onTapGesture { draft.colorHex = hex }
                                .accessibilityLabel(L10n.t("颜色 \(hex)", "Color \(hex)"))
                        }
                    }
                    .padding(.vertical, 4)
                }
                ColorPicker(L10n.t("自定义颜色", "Custom color"), selection: colorBinding, supportsOpacity: false)
            }

            Section(L10n.t("更多", "More")) {
                HStack {
                    TextField(L10n.t("付款方式", "Payment method"), text: $draft.paymentMethod)
                    Menu {
                        ForEach(Theme.paymentMethods, id: \.self) { method in
                            Button(method) { draft.paymentMethod = method }
                        }
                    } label: {
                        Image(systemName: "chevron.up.chevron.down")
                            .font(.footnote)
                    }
                    .accessibilityLabel(L10n.t("选择常用付款方式", "Choose a payment method"))
                }
                TextField(L10n.t("管理/取消订阅的网址", "Manage or cancel URL"), text: $draft.urlString)
                    .keyboardType(.URL)
                    .textInputAutocapitalization(.never)
                    .autocorrectionDisabled()
                TextField(L10n.t("备注", "Notes"), text: $draft.notes, axis: .vertical)
                    .lineLimit(2...6)
            }

            if existing != nil {
                Section {
                    Toggle(L10n.t("暂停这个订阅", "Pause this subscription"), isOn: $draft.isPaused)
                } footer: {
                    Text(L10n.t("暂停后不再计入支出统计，也不会发送提醒。", "Paused subscriptions are left out of totals and reminders."))
                }
            }
        }
        .scrollContentBackground(.hidden)
        .canvasBackground()
        .navigationTitle(existing == nil ? L10n.t("添加订阅", "New subscription") : L10n.t("编辑订阅", "Edit subscription"))
        .navigationBarTitleDisplayMode(.inline)
        .toolbar {
            if existing != nil {
                ToolbarItem(placement: .cancellationAction) {
                    Button(L10n.t("取消", "Cancel"), action: onFinish)
                }
            }
            if existing != nil {
                ToolbarItem(placement: .confirmationAction) {
                    Button(L10n.t("保存", "Save"), action: save)
                        .fontWeight(.semibold)
                        .disabled(!draft.isValid)
                }
            }
            ToolbarItemGroup(placement: .keyboard) {
                Spacer()
                Button(L10n.t("完成", "Done")) { focusedField = nil }
            }
        }
        .safeAreaInset(edge: .bottom) {
            if existing == nil && focusedField == nil {
                Button(action: save) {
                    Text(L10n.t("添加", "Add"))
                        .font(.body.weight(.semibold))
                        .foregroundStyle(Theme.buttonText)
                        .frame(maxWidth: .infinity)
                        .frame(height: 56)
                        .background(Theme.button, in: Capsule())
                }
                .buttonStyle(PressableStyle())
                .disabled(!draft.isValid)
                .opacity(draft.isValid ? 1 : 0.4)
                .padding(.horizontal, 24)
                .padding(.vertical, Theme.Space.s)
                .frame(maxWidth: 560)
                .frame(maxWidth: .infinity)
                .fadesContentBehind(Theme.canvas)
            }
        }
        .onAppear {
            if draft.name.isEmpty { focusedField = .name }
        }
    }

    /// The stretch of river this subscription will make. It widens as the price goes up.
    private var preview: some View {
        let isCard = BrandLogo.cardImage(for: draft.icon) != nil
        let height: CGFloat = isCard ? 172 : 128
        // Thinner than on the main page, so the card or icon always stands clear of the water.
        let half = 0.6 * RiverScale.half(cny: CurrencyConverter.convert(draft.price ?? 0, from: draft.currencyCode, to: "CNY"))
        return VStack(spacing: Theme.Space.xs) {
            GeometryReader { proxy in
                // Drawn like every river, top to bottom, then laid on its side to run behind the icon.
                let length = proxy.size.width
                RiverWater(profile: RiverProfile(stops: [
                    RiverStop(y: 0, half: half, center: height / 2 + 9),
                    RiverStop(y: length * 0.5, half: half, center: height / 2),
                    RiverStop(y: length, half: half, center: height / 2 - 9),
                ], height: length))
                .frame(width: height)
                .rotationEffect(.degrees(-90))
                .frame(width: length, height: height)
                .animation(Theme.Motion.calm, value: half)
            }
            .mask {
                LinearGradient(
                    stops: [.init(color: .clear, location: 0), .init(color: .black, location: 0.22), .init(color: .black, location: 0.78), .init(color: .clear, location: 1)],
                    startPoint: .leading, endPoint: .trailing
                )
            }
            .overlay {
                if isCard {
                    CardFace(icon: draft.icon, width: 216)
                } else {
                    RiverBadge(icon: draft.icon, colorHex: draft.colorHex, size: 72)
                }
            }
            .frame(height: height)
            Text(draft.trimmedName.isEmpty ? L10n.t("订阅名称", "Subscription name") : draft.trimmedName)
                .font(.headline.weight(.medium))
                .foregroundStyle(draft.trimmedName.isEmpty ? .secondary : .primary)
                .multilineTextAlignment(.center)
            HStack(alignment: .firstTextBaseline, spacing: 3) {
                AmountText(amount: draft.price ?? 0, code: draft.currencyCode, size: 40)
                Text(draft.cycle.suffix)
                    .font(.callout)
                    .foregroundStyle(.secondary)
            }
        }
        .frame(maxWidth: .infinity)
        .accessibilityElement(children: .combine)
    }

    private var colorBinding: Binding<Color> {
        Binding(
            get: { Color(hex: draft.colorHex) },
            set: { draft.colorHex = $0.hexString }
        )
    }

    private func save() {
        if let existing {
            draft.apply(to: existing)
        } else {
            context.insert(draft.makeSubscription())
        }
        try? context.save()
        if draft.reminderEnabled && !draft.isPaused {
            Task { await NotificationScheduler.requestAuthorization() }
        }
        onFinish()
    }
}
