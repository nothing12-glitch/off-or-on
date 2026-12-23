import Foundation
import UserNotifications

enum OutageNotifier {
    static func requestAuth() {
        UNUserNotificationCenter.current().requestAuthorization(options: [.alert, .sound, .badge]) { _, _ in }
    }

    static func postNow(title: String, body: String) {
        let content = UNMutableNotificationContent()
        content.title = title
        content.body = body
        content.sound = .default
        let request = UNNotificationRequest(identifier: "offoron-live-\(Int(Date().timeIntervalSince1970))",
                                           content: content, trigger: nil)
        UNUserNotificationCenter.current().add(request)
    }

    static func cancelReminders(for locationId: String) {
        removePending(prefix: reminderPrefix(locationId))
    }

    static func rescheduleFor(location: UserLocation, days: [DaySchedule], leadMinutes: Int, enabled: Bool) {
        let center = UNUserNotificationCenter.current()
        // Only this location's reminders: other locations keep theirs.
        removePending(prefix: reminderPrefix(location.id))
        guard enabled, let group = location.group else { return }

        var scheduled = 0
        for day in days where day.group == group {
            for slot in day.slots {
                guard let start = parse(day: day.dateIso, iso: slot.startIso) else { continue }
                let triggerAt = start.addingTimeInterval(TimeInterval(-leadMinutes * 60))
                let now = Date()
                guard triggerAt > now, triggerAt < now.addingTimeInterval(3 * 86400) else { continue }

                let content = UNMutableNotificationContent()
                content.title = "Світло вимкнуть за \(leadMinutes) хв"
                let time = start.formatted(date: .omitted, time: .shortened)
                content.body = "Група \(group) · \(location.name) · о \(time)"
                content.sound = .default

                let interval = triggerAt.timeIntervalSinceNow
                let request = UNNotificationRequest(
                    identifier: "\(reminderPrefix(location.id))\(day.dateIso)-\(slot.startIso)",
                    content: content,
                    trigger: UNTimeIntervalNotificationTrigger(timeInterval: max(1, interval), repeats: false)
                )
                center.add(request)
                scheduled += 1
                if scheduled >= 60 { return }
            }
        }
    }

    private static func reminderPrefix(_ locationId: String) -> String {
        "offoron-rem-\(locationId)-"
    }

    private static func removePending(prefix: String) {
        let center = UNUserNotificationCenter.current()
        center.getPendingNotificationRequests { requests in
            let ids = requests.filter { $0.identifier.hasPrefix(prefix) }.map(\.identifier)
            center.removePendingNotificationRequests(withIdentifiers: ids)
        }
    }

    private static func parse(day: String, iso: String) -> Date? {
        if let full = ISO8601DateFormatter().date(from: iso) { return full }
        let df = DateFormatter()
        df.locale = Locale(identifier: "uk_UA")
        df.timeZone = TimeZone(identifier: "Europe/Kyiv")
        df.dateFormat = "yyyy-MM-dd'T'HH:mm"
        if let d = df.date(from: "\(day)T\(iso)") { return d }
        df.dateFormat = "yyyy-MM-dd HH:mm"
        return df.date(from: "\(day) \(iso)")
    }
}
