import Foundation

/// Ein Termin aus dem Veranstaltungskalender. Zeiten sind Ortszeit; `time` fehlt bei ganztägigen Terminen.
public struct Event: Hashable, Sendable, Identifiable {
    public let id: String
    public let title: String
    public let day: Day
    public let time: Moment?
    public let end: Moment?
    public let venue: String
    public let address: String
    public let category: String
    public let link: String?
    public let image: String?
    public let thumb: String?

    /// Beginn; bei ganztägigen Terminen der Tagesanfang.
    public var start: Date { time?.date ?? day.date }
}

/// Terminliste der Internetseite; `Site.events` liefert sie aufbereitet.
public enum Events {
    public struct Unreadable: Error {}

    /// Antwort der Schnittstelle: `{"stand": …, "termine": [{"id", "titel", "beginn", "ende", "ort", "adresse", "art", "link", "bild", "vorschau"}]}`.
    /// Zeiten sind Ortszeit, wie sie auf der Internetseite stehen: `2027-01-08T19:00`; ganztägige Termine tragen nur den Tag.
    public static func parse(_ json: String) throws -> [Event] {
        guard let root = try JSONSerialization.jsonObject(with: Data(json.utf8)) as? [String: Any], let items = root["termine"] as? [Any] else { throw Unreadable() }
        var list: [Event] = []
        for item in items {
            guard let entry = item as? [String: Any] else { continue }
            let title = text(entry, "titel"), start = text(entry, "beginn")
            guard !title.isEmpty, let day = Day(String(start.prefix(10))) else { continue }
            let link = Site.absolute(text(entry, "link"))
            let number = text(entry, "id")
            list.append(Event(
                id: number.isEmpty ? (link ?? "\(start)-\(title)") : number,
                title: title,
                day: day,
                time: Moment(start),
                end: Moment(text(entry, "ende")),
                venue: text(entry, "ort"),
                address: text(entry, "adresse"),
                category: text(entry, "art"),
                link: link,
                image: picture(text(entry, "bild")),
                thumb: picture(text(entry, "vorschau"))
            ))
        }
        // Ganztägige Termine stehen am Tag vorn
        return list.enumerated().sorted { a, b in
            if a.element.day != b.element.day { return a.element.day < b.element.day }
            switch (a.element.time, b.element.time) {
            case let (x?, y?) where x != y: return x < y
            case (nil, _?): return true
            case (_?, nil): return false
            default: return a.offset < b.offset
            }
        }.map(\.element)
    }

    /// Passt der Termin zur Suche? Jedes Wort muss in Titel, Ort oder Art vorkommen; eine leere Suche passt immer.
    public static func matches(_ event: Event, _ query: String) -> Bool {
        let text = [event.title, event.venue, event.category].joined(separator: " ").lowercased()
        return query.lowercased().split(separator: " ").allSatisfy { text.contains($0) }
    }

    private static func text(_ entry: [String: Any], _ name: String) -> String { (entry[name] as? String ?? "").trimmed }

    private static func picture(_ href: String) -> String? {
        guard let full = Site.absolute(href), Site.isImage(full) else { return nil }
        return full
    }
}
