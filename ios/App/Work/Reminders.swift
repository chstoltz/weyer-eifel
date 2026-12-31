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

/// Erinnerung an die Abfuhr: Mitteilungen am Vorabend um 18 Uhr, auf dem Gerät vorgemerkt. Ohne Server.
enum WasteReminders {
    private static let prefix = "abfall-"

    private static func clear(_ center: UNUserNotificationCenter) async {
        let old = await center.pendingNotificationRequests().map(\.identifier).filter { $0.hasPrefix(prefix) }
        center.removePendingNotificationRequests(withIdentifiers: old)
    }

    /// Einschalten: fragt beim ersten Mal nach der Erlaubnis und merkt die nächsten Abfuhrtage vor; false, wenn die Erlaubnis fehlt.
    static func enable(_ list: [Pickup]) async -> Bool {
        guard (try? await UNUserNotificationCenter.current().requestAuthorization(options: [.alert, .sound])) == true else { return false }
        Store.shared.flag(Store.wasteRemind, true)
        await plan(list)
        return true
    }

    static func disable() async {
        Store.shared.flag(Store.wasteRemind, false)
        await clear(UNUserNotificationCenter.current())
    }

    /// Vormerkungen an den aktuellen Kalender und die ausgeblendeten Abfallarten anpassen; ohne eingeschaltete Erinnerung geschieht nichts.
    static func plan(_ list: [Pickup]) async {
        guard Store.shared.flag(Store.wasteRemind) else { return }
        let center = UNUserNotificationCenter.current()
        await clear(center)
        for reminder in Waste.reminders(list, hidden: Store.shared.strings(Store.wasteHidden)) {
            let content = UNMutableNotificationContent()
            content.title = "Morgen wird abgeholt"
            content.body = reminder.kinds.joined(separator: ", ")
            content.sound = .default
            var parts = DateComponents(year: reminder.at.day.year, month: reminder.at.day.month, day: reminder.at.day.day, hour: reminder.at.hour, minute: reminder.at.minute)
            parts.timeZone = Berlin.zone
            let name = prefix + "\(reminder.at.day.year)-\(reminder.at.day.month)-\(reminder.at.day.day)"
            try? await center.add(UNNotificationRequest(identifier: name, content: content, trigger: UNCalendarNotificationTrigger(dateMatching: parts, repeats: false)))
        }
    }

    /// Beim Start der App: mit dem gespeicherten oder frischen Kalender neu vormerken.
    static func refresh() async {
        guard Store.shared.flag(Store.wasteRemind) else { return }
        let loaded = (try? await Store.shared.fresh(Site.waste)) ?? Store.shared.cached(Site.waste)
        if let loaded, let list = try? Waste.parse(loaded.text) { await plan(list) }
    }
}
