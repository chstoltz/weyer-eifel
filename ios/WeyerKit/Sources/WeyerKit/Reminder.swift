import Foundation

/// Erinnerung an einen Termin: wann und mit welchem Text. Die Mitteilung selbst entsteht auf dem Gerät, ohne Server.
public enum Reminder {
    /// Wann erinnert wird: am Vortag um 18 Uhr.
    public static func moment(_ event: Event) -> Moment { Moment(event.day.adding(days: -1), 18, 0) }

    /// Zeitpunkt der Erinnerung; nil, wenn der Termin schon begonnen hat.
    /// Ist der Vortag schon vorbei, der Termin aber noch nicht, wird gleich erinnert (Ergebnis ist `now`).
    public static func date(_ event: Event, now: Date = Date()) -> Date? {
        guard event.start > now else { return nil }
        return max(moment(event).date, now)
    }

    /// „Freitag, 8. Januar, 19:00 Uhr · Dorfsaal“
    public static func text(_ event: Event) -> String {
        let day = event.day.text("EEEE, d. MMMM") + (event.time.map { ", \($0.clock) Uhr" } ?? "")
        return [day, event.venue].filter { !$0.isEmpty }.joined(separator: " · ")
    }

    /// Ende für den Kalender: eingetragenes Ende, sonst zwei Stunden, ganztägig bis zum Tagesende.
    public static func end(_ event: Event) -> Date {
        if let end = event.end, end.date > event.start { return end.date }
        return event.time == nil ? event.day.adding(days: 1).date : event.start.addingTimeInterval(2 * 3600)
    }
}
