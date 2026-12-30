import Foundation
import UserNotifications
import WeyerKit

/// Erinnerung an einen Termin: eine Mitteilung auf dem Gerät, ohne Server.
enum Reminders {
    static let link = "link"

    enum Outcome { case done, started, denied }

    private static func name(_ id: String) -> String { "termin-" + id }

    /// Erinnerung einplanen; fragt beim ersten Mal nach der Erlaubnis für Mitteilungen.
    static func schedule(_ event: Event) async -> Outcome {
        let now = Date()
        guard let at = Reminder.date(event, now: now) else { return .started }
        let center = UNUserNotificationCenter.current()
        guard (try? await center.requestAuthorization(options: [.alert, .sound])) == true else { return .denied }

        let content = UNMutableNotificationContent()
        content.title = event.title
        content.body = Reminder.text(event)
        content.sound = .default
        content.userInfo = [link: event.link ?? ""]
        let trigger: UNNotificationTrigger
        if at.timeIntervalSince(now) < 60 {
            // Vortag schon vorbei, Termin aber noch nicht: gleich erinnern
            trigger = UNTimeIntervalNotificationTrigger(timeInterval: 5, repeats: false)
        } else {
            var parts = Berlin.calendar.dateComponents([.year, .month, .day, .hour, .minute], from: at)
            parts.timeZone = Berlin.zone
            trigger = UNCalendarNotificationTrigger(dateMatching: parts, repeats: false)
        }
        do {
            try await center.add(UNNotificationRequest(identifier: name(event.id), content: content, trigger: trigger))
            return .done
        } catch {
            return .denied
        }
    }

    static func cancel(_ id: String) {
        UNUserNotificationCenter.current().removePendingNotificationRequests(withIdentifiers: [name(id)])
    }
}
