import Foundation
#if canImport(FoundationXML)
import FoundationXML
#endif

/// Eine Meldung aus „Aktuelles“.
public struct Post: Hashable, Sendable {
    public let title: String
    public let link: String
    public let date: Date?
    public let image: String?
}

/// RSS-Feed der Internetseite.
public enum Feed {
    public struct Unreadable: Error {}

    public static func parse(_ xml: String) throws -> [Post] {
        let reader = Reader()
        let parser = XMLParser(data: Data(String(xml.drop { $0 == "\u{FEFF}" || $0.isWhitespace }).utf8))
        // Keine fremden Bestandteile nachladen
        parser.shouldResolveExternalEntities = false
        parser.delegate = reader
        guard parser.parse() else { throw Unreadable() }
        return reader.items.compactMap { item in
            let title = item["title"] ?? ""
            guard !title.isEmpty, let link = Site.absolute(item["link"] ?? ""), Site.isOwn(link) else { return nil }
            var image = Pattern.groups(#"<img[^>]+src\s*=\s*["']([^"']+)["']"#, in: item["description"] ?? "", ignoreCase: true).flatMap { Site.absolute($0[1], base: link) }
            if let i = image, !Site.isImage(i) { image = nil }
            return Post(title: title, link: link, date: date(item["pubDate"] ?? ""), image: image)
        }
    }

    /// „Wed, 30 Dec 2026 06:06:39 +0000“
    static func date(_ text: String) -> Date? {
        let f = DateFormatter()
        f.locale = Locale(identifier: "en_US_POSIX")
        f.dateFormat = "EEE, dd MMM yyyy HH:mm:ss Z"
        return f.date(from: text.trimmed)
    }

    private final class Reader: NSObject, XMLParserDelegate {
        var items: [[String: String]] = []
        private var current: [String: String]?
        private var text = ""

        func parser(_ parser: XMLParser, didStartElement elementName: String, namespaceURI: String?, qualifiedName qName: String?, attributes attributeDict: [String: String]) {
            if elementName == "item" { current = [:] }
            text = ""
        }

        func parser(_ parser: XMLParser, foundCharacters string: String) { text += string }

        func parser(_ parser: XMLParser, foundCDATA CDATABlock: Data) { text += String(decoding: CDATABlock, as: UTF8.self) }

        func parser(_ parser: XMLParser, didEndElement elementName: String, namespaceURI: String?, qualifiedName qName: String?) {
            if elementName == "item" {
                if let c = current { items.append(c) }
                current = nil
            } else if current != nil, current?[elementName] == nil {
                current?[elementName] = text.trimmed
            }
            text = ""
        }
    }
}
