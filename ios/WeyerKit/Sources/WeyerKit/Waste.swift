import Foundation

/// Ein Abfuhrtag mit allem, was an diesem Tag abgeholt wird.
public struct Pickup: Hashable, Sendable, Identifiable {
    public let day: Day
    public let kinds: [String]

    public var id: Day { day }

    public init(day: Day, kinds: [String]) { self.day = day; self.kinds = kinds }
}

/// Abfallkalender. Die Termine liefert `Site.waste`.
public enum Waste {
    public struct Unreadable: Error {}

    /// Antwort der Schnittstelle: `{"stand": …, "termine": [{"datum": "2027-01-07", "art": "Restabfall"}]}`.
    public static func parse(_ json: String) throws -> [Pickup] {
        guard let root = try JSONSerialization.jsonObject(with: Data(json.utf8)) as? [String: Any], let list = root["termine"] as? [Any] else { throw Unreadable() }
        var days: [Day: Set<String>] = [:]
        for item in list {
            guard let entry = item as? [String: Any], let day = Day(entry["datum"] as? String ?? "") else { continue }
            let kind = (entry["art"] as? String ?? "").trimmed
            if !kind.isEmpty { days[day, default: []].insert(kind) }
        }
        return days.keys.sorted().map { Pickup(day: $0, kinds: (days[$0] ?? []).sorted()) }
    }

    /// Alle Abfallarten, die im Kalender vorkommen.
    public static func kinds(_ list: [Pickup]) -> [String] { Set(list.flatMap(\.kinds)).sorted() }

    /// Termine ab `today`, ohne die ausgeblendeten Abfallarten.
    public static func coming(_ list: [Pickup], today: Day = .today(), hidden: Set<String>) -> [Pickup] {
        list.filter { $0.day >= today }.compactMap { pickup in
            let kinds = pickup.kinds.filter { !hidden.contains($0) }
            return kinds.isEmpty ? nil : Pickup(day: pickup.day, kinds: kinds)
        }
    }

    /// Was am Tag nach `today` abgeholt wird, ohne die ausgeblendeten Abfallarten.
    public static func tomorrow(_ list: [Pickup], today: Day = .today(), hidden: Set<String>) -> [String] {
        coming(list, today: today, hidden: hidden).first { $0.day == today.adding(days: 1) }?.kinds ?? []
    }

    /// Wann an welche Abfuhr erinnert wird: am Vorabend um 18 Uhr, nur künftige Zeitpunkte, höchstens `limit`.
    public static func reminders(_ list: [Pickup], now: Date = Date(), hidden: Set<String>, limit: Int = 30) -> [(at: Moment, kinds: [String])] {
        coming(list, today: Day.today(now), hidden: hidden).map { (at: Moment($0.day.adding(days: -1), 18, 0), kinds: $0.kinds) }.filter { $0.at.date > now }.prefix(limit).map { $0 }
    }

    /// „Heute“ oder „Morgen“, sonst leer.
    public static func soon(_ day: Day, today: Day = .today()) -> String {
        if day == today { return "Heute" }
        if day == today.adding(days: 1) { return "Morgen" }
        return ""
    }
}
