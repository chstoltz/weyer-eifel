import Foundation

/// Ein Eintrag der Seitennavigation.
public struct MenuItem: Hashable, Sendable {
    public let title: String
    public let url: String
    public let children: [MenuItem]

    public init(_ title: String, _ url: String, _ children: [MenuItem] = []) { self.title = title; self.url = url; self.children = children }
}

/// Hauptmenü der Internetseite: So folgt die App neuen Seiten von selbst. `Site.menu` liefert es aufbereitet.
public enum SiteMenu {
    public struct Unreadable: Error {}

    /// Antwort der Schnittstelle: `{"stand": …, "menue": [{"titel", "url", "unter": […]}]}`.
    public static func parse(_ json: String) throws -> [MenuItem] {
        guard let root = try JSONSerialization.jsonObject(with: Data(json.utf8)) as? [String: Any], let list = root["menue"] as? [Any] else { throw Unreadable() }
        return items(list)
    }

    private static func items(_ list: [Any]) -> [MenuItem] {
        var result: [MenuItem] = []
        for item in list {
            guard let entry = item as? [String: Any] else { continue }
            let title = (entry["titel"] as? String ?? "").trimmed
            guard !title.isEmpty, let url = Site.absolute(entry["url"] as? String ?? "") else { continue }
            result.append(MenuItem(title, url, items(entry["unter"] as? [Any] ?? [])))
        }
        return result
    }

    /// Falls die Seite nicht erreichbar ist und noch nie geladen wurde.
    public static let fallback = [
        MenuItem("Ort", Site.base + "/index.php/ort"),
        MenuItem("Geschichte", Site.base + "/index.php/geschichte"),
        MenuItem("Tourismus", Site.base + "/index.php/tourismus"),
        MenuItem("Kontakt", Site.base + "/index.php/kontakt"),
    ]

    /// Was „Entdecken“ unter einem Eintrag zeigt: bei Unterseiten zuerst die Seite selbst als „Übersicht“.
    public static func below(_ item: MenuItem) -> [MenuItem] {
        item.children.isEmpty ? [] : [MenuItem("Übersicht", item.url)] + item.children
    }
}
