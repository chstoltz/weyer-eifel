import Foundation

/// Ein Eintrag eines Führers. Was vorhanden ist, bestimmt die Knöpfe: `map` öffnet eine Ebene der Karte (mit Lage: diesen Punkt),
/// Lage allein die Route in der Karten-App, `link` eine Seite, `phone` das Telefon, `guide` einen anderen Führer.
public struct GuideEntry: Hashable, Sendable {
    public let title: String, text: String, year: String
    public let lat: Double?, lon: Double?
    public let map: String
    public let link: String?
    public let linkText: String, phone: String, guide: String, picture: String
}

/// Zusammengestellte Hinweise (Sehenswertes, Geschichte, Anreise, Bus); sie stehen in orte.json unter `fuehrer`.
public struct Guide: Hashable, Sendable {
    public static let sights = "sehenswert"
    public static let history = "geschichte"
    public static let arrival = "anreise"
    public static let bus = "bus"

    public let title: String, text: String
    public let entries: [GuideEntry]

    struct Raw: Decodable {
        struct Entry: Decodable {
            let titel: String?, text: String?, jahr: String?
            let lat: Double?, lon: Double?
            let karte: String?, link: String?, linktext: String?, tel: String?, fuehrer: String?, bild: String?
        }
        let titel: String?, text: String?
        let eintraege: [Entry]?
    }

    static func parse(_ all: [String: Raw]?) -> [String: Guide] {
        var result: [String: Guide] = [:]
        for (key, raw) in all ?? [:] {
            let entries = (raw.eintraege ?? []).compactMap { e -> GuideEntry? in
                let title = (e.titel ?? "").trimmed
                if title.isEmpty { return nil }
                let placed = e.lat != nil && e.lon != nil
                return GuideEntry(title: title, text: (e.text ?? "").trimmed, year: (e.jahr ?? "").trimmed, lat: placed ? e.lat : nil, lon: placed ? e.lon : nil,
                                  map: (e.karte ?? "").trimmed, link: Site.absolute(e.link ?? ""), linkText: (e.linktext ?? "").trimmed,
                                  phone: (e.tel ?? "").trimmed, guide: (e.fuehrer ?? "").trimmed, picture: (e.bild ?? "").trimmed)
            }
            let title = (raw.titel ?? "").trimmed
            if !title.isEmpty && !entries.isEmpty { result[key] = Guide(title: title, text: (raw.text ?? "").trimmed, entries: entries) }
        }
        return result
    }
}

/// Ein Verein der Internetseite; `category` ist die passende Art in der Terminliste oder leer.
public struct Club: Hashable, Sendable, Identifiable {
    public let title: String, link: String
    public let picture: String?
    public let category: String

    public var id: String { link }
}

/// Vereine; `Site.clubs` liefert sie aufbereitet.
public enum Clubs {
    public struct Unreadable: Error {}

    /// Antwort der Schnittstelle: `{"stand": …, "vereine": [{"titel", "link", "bild", "termine"}]}`.
    public static func parse(_ json: String) throws -> [Club] {
        guard let root = try JSONSerialization.jsonObject(with: Data(json.utf8)) as? [String: Any], let items = root["vereine"] as? [Any] else { throw Unreadable() }
        var list: [Club] = []
        for item in items {
            guard let entry = item as? [String: Any] else { continue }
            func text(_ name: String) -> String { (entry[name] as? String ?? "").trimmed }
            guard !text("titel").isEmpty, let link = Site.absolute(text("link")), Site.isOwn(link) else { continue }
            var picture = Site.absolute(text("bild"))
            if let found = picture, !(Site.isImage(found) && Site.isOwn(found)) { picture = nil }
            list.append(Club(title: text("titel"), link: link, picture: picture, category: text("termine")))
        }
        return list
    }
}

/// Ein Wanderweg aus OpenStreetMap. `parts`: die Stücke im Kartenausschnitt (x, y, x, y, …); `km` gilt für den ganzen Weg.
public struct Route: Hashable, Sendable {
    public let name: String
    public let km: Double
    public let round: Bool
    public let parts: [[Double]]

    public init(name: String, km: Double, round: Bool, parts: [[Double]]) { self.name = name; self.km = km; self.round = round; self.parts = parts }

    /// „7,8 km · etwa 2 Std.“; gerechnet mit 4 km in der Stunde, auf Viertelstunden gerundet.
    public var label: String {
        let length = String(format: "%.1f", km).replacingOccurrences(of: ".", with: ",") + " km"
        if km > 30 { return length + " · Fernwanderweg in Etappen" }
        let minutes = Int(km.rounded()) * 15
        let time: String
        if minutes < 60 { time = "\(minutes) Min." } else if minutes % 60 == 0 { time = "\(minutes / 60) Std." } else { time = "\(minutes / 60) Std. \(minutes % 60) Min." }
        return length + " · etwa " + time + (round ? " · Rundweg" : "")
    }

    /// Punkte des Wegs, die im Ausschnitt `box` liegen.
    public func spots(in box: [Double]) -> [Spot] {
        var result: [Spot] = []
        for p in parts {
            var i = 0
            while i + 1 < p.count {
                if p[i] >= box[0] && p[i] <= box[2] && p[i + 1] >= box[1] && p[i + 1] <= box[3] { result.append(Spot(p[i], p[i + 1])) }
                i += 2
            }
        }
        return result
    }
}
