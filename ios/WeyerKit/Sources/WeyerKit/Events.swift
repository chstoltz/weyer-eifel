import Foundation
import SwiftSoup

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

/// Terminliste der Internetseite (Joomla Event Manager).
public enum Events {
    public static func parse(_ html: String, url: String = Site.events) throws -> [Event] {
        var list: [Event] = []
        for li in try SwiftSoup.parse(html, url).select("li.jem-event").array() {
            let title = (try li.select("h4 [itemprop=name]").first()?.text() ?? "").trimmed
            let start = try li.select("meta[itemprop=startDate]").first()?.attr("content") ?? ""
            guard !title.isEmpty, let day = Day(String(start.prefix(10))) else { continue }
            let link = Site.absolute(try li.select("meta[itemprop=url]").first()?.attr("content") ?? "", base: url)
            let number = (try li.className()).split(separator: " ").first { $0.hasPrefix("event_id") }.map { String($0.dropFirst(8)) }
            let place = try li.select("[itemprop=location]").first()
            let town = [try meta(place, "postalCode"), try meta(place, "addressLocality")].filter { !$0.isEmpty }.joined(separator: " ")
            list.append(Event(
                id: number ?? link ?? "\(start)-\(title)",
                title: title,
                day: day,
                time: Moment(start),
                end: Moment(try li.select("meta[itemprop=endDate]").first()?.attr("content") ?? ""),
                venue: (try place?.select("[itemprop=name]").first()?.text() ?? "").trimmed,
                address: [try meta(place, "streetAddress"), town].filter { !$0.isEmpty }.joined(separator: ", "),
                category: (try li.select("[title^=Category:]").first()?.text() ?? "").trimmed,
                link: link,
                image: picture(try li.select(".flyerimage a[href]").first()?.attr("href"), url),
                thumb: picture(try li.select("img[itemprop=image]").first()?.attr("src"), url)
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

    private static func meta(_ place: Element?, _ name: String) throws -> String {
        (try place?.select("meta[itemprop=\(name)]").first()?.attr("content") ?? "").trimmed
    }

    private static func picture(_ href: String?, _ url: String) -> String? {
        guard let href, let full = Site.absolute(href, base: url), Site.isImage(full) else { return nil }
        return full
    }
}
