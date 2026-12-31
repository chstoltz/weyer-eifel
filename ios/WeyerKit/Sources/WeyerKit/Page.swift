import Foundation
import SwiftSoup

/// Eine Seite von weyer-eifel.de, für die Anzeige in der App aufbereitet: Überschrift und bereinigter Inhalt.
public struct Page: Hashable, Sendable {
    public let title: String
    public let body: String
}

/// Farben der App für die Seitenanzeige, als #RRGGBB.
public struct PageColors: Hashable, Sendable {
    public let text: String, background: String, link: String, line: String, card: String
    public init(text: String, background: String, link: String, line: String, card: String) {
        self.text = text; self.background = background; self.link = link; self.line = line; self.card = card
    }
}

/// Holt aus einer Seite der Internetseite den Inhalt heraus: ohne Kopf, Menü, Skripte und fremde Einbettungen.
/// Fremde Inhalte (Karten, Videos, Wetter) werden nie von selbst geladen; an ihrer Stelle steht ein Verweis,
/// den die App erst nach Rückfrage im Browser öffnet (Adressen mit `extern`).
public enum Pages {
    public static let extern = "weyer-extern:"

    private static let remove = "script, style, link, meta, noscript, form, input, button, select, textarea, object, embed, svg, canvas, audio, video, " +
        "#system-message-container, .article-info, .icons, .sigplus-download, .copyright, .jem-sort, .jem-removebutton, .pagination-wrapper, .visually-hidden, .sr-only, [class*=redim-cc]"
    private static let keep: Set<String> = ["href", "src", "alt", "title", "colspan", "rowspan", "id", "datetime", "start", "loading"]

    public static func parse(_ html: String, url: String) throws -> Page {
        let doc = try SwiftSoup.parse(html, url)
        guard let area = try doc.select("#sp-component").first() ?? doc.body() else { return Page(title: "", body: "") }
        let articles = try area.select("[itemprop=articleBody]").array()
        let article = articles.count == 1 ? articles[0] : nil
        let heading = try area.select("h2[itemprop=name], h2[itemprop=headline], h1[itemprop=name], h1[itemprop=headline], .page-header h1, .page-header h2, h1").first()
        var title = (try heading?.text() ?? "").trimmed
        if title.isEmpty { title = (try doc.title()).components(separatedBy: " - ").first?.trimmed ?? "" }
        let root = article ?? area
        if article == nil { try heading?.remove() }

        try galleries(root, url)
        try mails(root)
        try embeds(root, url)
        for e in try root.select(remove).array() { try e.remove() }
        // Verweise der Seite zum Ändern der Schriftgröße
        for a in try root.select("a[href]").array() where (try a.attr("href")).contains("rCH=") { try a.remove() }
        try images(root, url)
        try links(root, url)
        for e in try root.getAllElements().array() {
            for key in e.getAttributes()?.asList().map({ $0.getKey() }) ?? [] {
                let own = try key == "class" && e.className().hasPrefix("x-")
                if !keep.contains(key) && !own { try e.removeAttr(key) }
            }
        }
        for table in try root.select("table").array() where !table.parents().array().contains(where: { $0.tagName() == "table" }) {
            try table.wrap("<div class=\"x-scroll\"></div>")
        }
        for p in try root.select("p, div, span").array() where p.children().array().isEmpty {
            if try p.text().trimmed.isEmpty { try p.remove() }
        }
        return Page(title: title, body: try root.html())
    }

    private static func element(_ tag: String) throws -> Element { Element(try Tag.valueOf(tag), "") }

    /// Bildergalerien (sigplus) stehen in der Seite nur für Browser ohne Skripte; daraus wird ein einfaches Raster.
    private static func galleries(_ root: Element, _ url: String) throws {
        for gallery in try root.select("div.sigplus-gallery").array() {
            var source = gallery
            if try gallery.select("a.sigplus-image").array().isEmpty {
                var hidden = ""
                for n in try gallery.select("noscript").array() {
                    if !n.children().array().isEmpty { hidden += try n.html() } else if !n.data().isEmpty { hidden += n.data() } else { hidden += try n.text() }
                }
                if let body = try SwiftSoup.parseBodyFragment(hidden, url).body() { source = body }
            }
            let grid = try element("div")
            try grid.addClass("x-galerie")
            for a in try source.select("a.sigplus-image").array() {
                guard let full = Site.absolute(try a.attr("href"), base: url) else { continue }
                let img = try a.select("img").first()
                let wide = (try img?.attr("srcset") ?? "").split(separator: ",").map { $0.trimmed }.first { $0.hasSuffix(" 400w") }
                let preview = try wide.flatMap { $0.split(separator: " ").first.map(String.init) } ?? img?.attr("src") ?? ""
                let small = Site.absolute(preview, base: url) ?? full
                let caption = (try img?.attr("alt") ?? "").trimmed
                let summary = (try a.parent()?.select(".sigplus-summary").first()?.text() ?? "").trimmed
                let item = try grid.appendElement("a")
                try item.attr("href", full)
                try item.addClass("x-bild")
                let picture = try item.appendElement("img")
                try picture.attr("src", small)
                try picture.attr("alt", caption)
                try picture.attr("loading", "lazy")
                if !caption.isEmpty { try item.appendElement("span").addClass("x-titel").text(caption) }
                if !summary.isEmpty { try item.appendElement("small").addClass("x-text").text(summary) }
            }
            if grid.children().array().isEmpty { try gallery.remove() } else { try gallery.replaceWith(grid) }
        }
    }

    /// Joomla versteckt E-Mail-Adressen vor Sammlern; ohne Skripte bliebe nur ein Hinweistext.
    private static func mails(_ root: Element) throws {
        for m in try root.select("joomla-hidden-mail").array() {
            var address: String?
            if let first = Data(base64Encoded: try m.attr("first")), let last = Data(base64Encoded: try m.attr("last")) {
                let a = String(decoding: first, as: UTF8.self) + "@" + String(decoding: last, as: UTF8.self)
                if Pattern.groups(#"^[^\s@<>"']+@[^\s@<>"']+\.[^\s@<>"']+$"#, in: a) != nil { address = a }
            }
            guard let address else { try m.remove(); continue }
            let a = try element("a")
            try a.attr("href", "mailto:" + address)
            try a.text(address)
            try m.replaceWith(a)
        }
    }

    /// Einbettungen fremder Dienste durch einen Verweis ersetzen.
    private static func embeds(_ root: Element, _ url: String) throws {
        for frame in try root.select("iframe").array() {
            var address = try frame.attr("src")
            if address.isEmpty { address = try frame.attr("data-src") }
            guard let src = Site.absolute(address, base: url), src.hasPrefix("https://") else { try frame.remove(); continue }
            if let video = Pattern.groups(#"youtube(?:-nocookie)?\.com/embed/([\w-]{6,})"#, in: src) {
                try frame.replaceWith(try externLink("https://www.youtube.com/watch?v=" + video[1], "Video bei YouTube ansehen"))
            } else {
                try frame.replaceWith(try externLink(src, "Inhalt von \(Site.host(src)) im Browser öffnen"))
            }
        }
        var shown: Set<String> = []
        for script in try root.select("script[src]").array() {
            guard let src = Site.absolute(try script.attr("src"), base: url), !Site.isOwn(src), src.hasPrefix("https://") else { continue }
            if let tour = Pattern.groups(#"^(https://[\w.-]*outdooractive\.com/(?:[\w-]+/)?[a-z]{2})/embed/(\d+)/"#, in: src) {
                try script.replaceWith(try externLink(tour[1] + "/r/" + tour[2], "Tour mit Karte bei Outdooractive öffnen"))
            } else if shown.insert(Site.host(src)).inserted {
                // Der Inhalt entsteht erst im Browser: dorthin führt der Verweis auf die Seite selbst
                try script.replaceWith(try externLink(url, "Hier zeigt die Internetseite einen Inhalt von \(Site.host(src)). Seite im Browser öffnen"))
            }
        }
    }

    private static func externLink(_ target: String, _ text: String) throws -> Element {
        let p = try element("p")
        try p.addClass("x-extern")
        let a = try p.appendElement("a")
        try a.attr("href", extern + (target.addingPercentEncoding(withAllowedCharacters: .alphanumerics) ?? ""))
        try a.text(text)
        return p
    }

    /// Ziel eines Verweises aus `externLink`, sonst nil.
    public static func externTarget(_ href: String) -> String? {
        guard href.hasPrefix(extern), let target = String(href.dropFirst(extern.count)).removingPercentEncoding, target.hasPrefix("https://") else { return nil }
        return target
    }

    private static func images(_ root: Element, _ url: String) throws {
        for img in try root.select("img").array() {
            var address = try img.attr("data-src")
            if address.isEmpty { address = try img.attr("src") }
            // Nur verschlüsselt; eigene Adressen ohne Bildendung sind auf der Seite Platzhalter ohne Bild
            guard let src = Site.absolute(address, base: url), src.hasPrefix("https://"), !(Site.isOwn(src) && !Site.isImage(src)) else { try img.remove(); continue }
            try img.attr("src", src)
            try img.attr("loading", "lazy")
            if Site.isOwn(src), !img.parents().array().contains(where: { $0.tagName() == "a" }) {
                try img.wrap("<a></a>")
                try img.parent()?.attr("href", src)
                try img.parent()?.addClass("x-bild")
            }
        }
    }

    private static func links(_ root: Element, _ url: String) throws {
        for a in try root.select("a").array() {
            let href = try a.attr("href")
            if href.hasPrefix(extern) { continue }
            if let target = Site.absolute(href, base: url), ["https://", "http://", "mailto:", "tel:"].contains(where: { target.hasPrefix($0) }) {
                try a.attr("href", target)
            } else {
                try a.unwrap()
            }
        }
    }

    /// Vollständiges Dokument für die Anzeige: eigenes Aussehen, keine Skripte, nur Bilder über verschlüsselte Verbindungen.
    /// Bilder der Internetseite über den Zwischenspeicher laden (`Site.image`); Verweise auf das große Bild bleiben, wie sie sind.
    public static func cachedImages(_ body: String) -> String {
        guard let re = try? NSRegularExpression(pattern: #"(<img\b[^>]*?\ssrc=")([^"]+)(")"#) else { return body }
        var result = body
        for m in re.matches(in: body, range: NSRange(body.startIndex..., in: body)).reversed() {
            guard let range = Range(m.range(at: 2), in: result) else { continue }
            let url = String(result[range]).replacingOccurrences(of: "&amp;", with: "&")
            result.replaceSubrange(range, with: Site.image(url).replacingOccurrences(of: "&", with: "&amp;"))
        }
        return result
    }

    public static func document(_ page: Page, _ c: PageColors) -> String {
        let heading = page.title.isEmpty ? "" : "<h1>" + escape(page.title) + "</h1>"
        return """
        <!doctype html>
        <html lang="de"><head><meta charset="utf-8">
        <meta name="viewport" content="width=device-width, initial-scale=1">
        <meta http-equiv="Content-Security-Policy" content="default-src 'none'; img-src https:; style-src 'unsafe-inline'">
        <style>
        body{margin:0;padding:16px 16px 32px;font:17px/1.55 -apple-system,sans-serif;color:\(c.text);background:\(c.background);overflow-wrap:break-word;-webkit-text-size-adjust:100%}
        h1{font-size:1.45em;line-height:1.25;margin:.1em 0 .7em}
        h2{font-size:1.25em;line-height:1.3;margin:1.2em 0 .5em}
        h3,h4,h5,h6{font-size:1.1em;line-height:1.3;margin:1.1em 0 .4em}
        p{margin:.6em 0}
        img{max-width:100%;height:auto;border-radius:10px}
        a{color:\(c.link)}
        ul,ol{padding-left:1.3em}
        hr{border:0;border-top:1px solid \(c.line)}
        table{border-collapse:collapse}
        td,th{padding:6px 8px;border:1px solid \(c.line);vertical-align:top;text-align:left}
        .x-scroll{overflow-x:auto}
        .x-galerie{display:grid;grid-template-columns:repeat(auto-fill,minmax(140px,1fr));gap:12px;margin:1em 0}
        .x-galerie a{display:block;text-decoration:none;color:inherit;font-size:.85em;line-height:1.3}
        .x-galerie img{width:100%;aspect-ratio:1;object-fit:cover;display:block;margin-bottom:4px}
        .x-titel{display:block;font-weight:600}
        .x-text{display:block;opacity:.75}
        .x-extern{border:1px solid \(c.line);border-radius:12px;padding:12px 14px;background:\(c.card)}
        </style></head><body>
        \(heading)
        \(cachedImages(page.body))
        </body></html>
        """
    }

    private static func escape(_ text: String) -> String {
        text.replacingOccurrences(of: "&", with: "&amp;").replacingOccurrences(of: "<", with: "&lt;").replacingOccurrences(of: ">", with: "&gt;")
    }
}
