import Foundation
import UserNotifications

struct ReminderPlan: Sendable, Equatable {
    let id: String
    let title: String
    let body: String
    let fireDate: Date
}

@MainActor
enum NotificationScheduler {
    /// iOS keeps at most 64 pending local notifications per app.
    private static let maxPending = 60

    static func plans(for subscriptions: [Subscription], reminderMinutes: Int, now: Date = .now) -> [ReminderPlan] {
        let calendar = Calendar.current
        var plans: [ReminderPlan] = []
        for subscription in subscriptions where subscription.reminderEnabled && !subscription.isPaused {
            for payment in subscription.upcomingPayments(count: 3, from: now) {
                let day = calendar.date(byAdding: .day, value: -subscription.reminderDaysBefore, to: payment) ?? payment
                let fireDate = calendar.date(byAdding: .minute, value: reminderMinutes, to: calendar.startOfDay(for: day)) ?? day
                guard fireDate > now else { continue }
                let when = subscription.reminderDaysBefore == 0
                    ? L10n.t("今天", "today")
                    : "\(DateText.relative(payment, from: day)) (\(DateText.monthDay(payment)))"
                let price = Money.format(subscription.price, code: subscription.currencyCode)
                let title = subscription.isTrialActive(now: now) && payment == calendar.startOfDay(for: subscription.startDate)
                    ? L10n.t("\(subscription.name) 试用即将结束", "\(subscription.name) trial is ending")
                    : L10n.t("\(subscription.name) 即将扣费", "\(subscription.name) renews soon")
                plans.append(ReminderPlan(
                    id: subscription.id.uuidString,
                    title: title,
                    body: L10n.t("\(price) 将于\(when)扣费", "\(price) will be charged \(when)"),
                    fireDate: fireDate
                ))
                break
            }
        }
        return Array(plans.sorted { $0.fireDate < $1.fireDate }.prefix(maxPending))
    }

    static func authorizationStatus() async -> UNAuthorizationStatus {
        await UNUserNotificationCenter.current().notificationSettings().authorizationStatus
    }

    @discardableResult
    static func requestAuthorization() async -> Bool {
        (try? await UNUserNotificationCenter.current().requestAuthorization(options: [.alert, .sound, .badge])) ?? false
    }

    static func reschedule(_ plans: [ReminderPlan]) async {
        let center = UNUserNotificationCenter.current()
        let status = await authorizationStatus()
        center.removeAllPendingNotificationRequests()
        guard status == .authorized || status == .provisional else { return }

        let calendar = Calendar.current
        for plan in plans {
            let content = UNMutableNotificationContent()
            content.title = plan.title
            content.body = plan.body
            content.sound = .default
            let components = calendar.dateComponents([.year, .month, .day, .hour, .minute], from: plan.fireDate)
            let trigger = UNCalendarNotificationTrigger(dateMatching: components, repeats: false)
            try? await center.add(UNNotificationRequest(identifier: plan.id, content: content, trigger: trigger))
        }
    }
}
