import Foundation
import SwiftSoup

/// Ein Eintrag der Seitennavigation.
public struct MenuItem: Hashable, Sendable {
    public let title: String
    public let url: String
    public let children: [MenuItem]

    public init(_ title: String, _ url: String, _ children: [MenuItem] = []) { self.title = title; self.url = url; self.children = children }
}

/// Hauptmenü der Internetseite: So folgt die App neuen Seiten von selbst.
public enum SiteMenu {
    public static func parse(_ html: String, url: String = Site.base) throws -> [MenuItem] {
        guard let root = try SwiftSoup.parse(html, url).select("#sp-menu ul.sp-megamenu-parent").first() else { return [] }
        return try items(root, url)
    }

    private static func items(_ list: Element, _ base: String) throws -> [MenuItem] {
        var result: [MenuItem] = []
        for li in list.children().array() where li.tagName() == "li" {
            guard let a = li.children().array().first(where: { $0.tagName() == "a" }) else { continue }
            let title = try a.text().trimmed
            let target = Site.absolute(try a.attr("href"), base: base)
            var below: [MenuItem] = []
            if let box = li.children().array().first(where: { $0.tagName() == "div" }), let sub = try box.select("ul.sp-dropdown-items").first() { below = try items(sub, base) }
            if title.isEmpty || (target == nil && below.isEmpty) { continue }
            result.append(MenuItem(title, target ?? base, below))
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
