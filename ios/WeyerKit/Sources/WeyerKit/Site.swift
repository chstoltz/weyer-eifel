import Foundation

extension StringProtocol {
    var trimmed: String { trimmingCharacters(in: .whitespacesAndNewlines) }
}

enum Pattern {
    /// Erster Treffer mit seinen Gruppen (Index 0 ist der ganze Treffer), sonst nil.
    static func groups(_ pattern: String, in text: String, ignoreCase: Bool = false) -> [String]? {
        guard let re = try? NSRegularExpression(pattern: pattern, options: ignoreCase ? [.caseInsensitive] : []),
              let m = re.firstMatch(in: text, range: NSRange(text.startIndex..., in: text)) else { return nil }
        return (0..<m.numberOfRanges).map { i in Range(m.range(at: i), in: text).map { String(text[$0]) } ?? "" }
    }
}

/// Adressen von weyer-eifel.de und was ein Verweis für die App bedeutet.
public enum Site {
    public static let host = "weyer-eifel.de"
    public static let base = "https://www.weyer-eifel.de"
    public static let feed = base + "/index.php?format=feed&type=rss"
    /// Eigene Schnittstelle: holt einmal am Tag Termine, Menü, Orte und Abfuhrtermine und reicht sie aufbereitet weiter (docs/TECHNIK.md).
    private static let api = "https://api.eifel.cloud/api.php?was="
    public static let events = api + "termine"
    public static let menu = api + "menue"
    public static let places = api + "orte"
    public static let clubs = api + "vereine"
    public static let waste = api + "abfall"
    /// Mitteilungen: Gerät an- und abmelden (POST)
    public static let push = api + "push"
    private static let sources: Set<String> = [events, menu, places, clubs, waste]

    private static let images: Set<String> = ["jpg", "jpeg", "png", "gif", "webp"]
    private static let documents: Set<String> = ["pdf", "doc", "docx", "xls", "xlsx", "odt", "ods", "zip", "gpx", "ics"]

    private static func parts(_ url: String) -> URLComponents? {
        URLComponents(string: url.trimmed.replacingOccurrences(of: " ", with: "%20"))
    }

    /// Verweis gegen die Seite auflösen, auf der er steht. Unbrauchbares ergibt nil.
    public static func absolute(_ href: String, base: String = Site.base) -> String? {
        let h = href.trimmed
        if h.isEmpty || h.hasPrefix("#") || h.lowercased().hasPrefix("javascript:") { return nil }
        guard let b = URL(string: base), let u = URL(string: h.replacingOccurrences(of: " ", with: "%20"), relativeTo: b) else { return nil }
        return secure(u.absoluteURL.absoluteString)
    }

    /// Darf die App diese Adresse von sich aus abrufen? Die Internetseite des Ortes und die eigene Schnittstelle.
    public static func isSource(_ url: String) -> Bool { isOwn(url) || sources.contains(url) }

    /// Gehört die Adresse zur Internetseite des Ortes?
    public static func isOwn(_ url: String) -> Bool {
        guard let u = parts(url), let host = u.host?.lowercased(), let scheme = u.scheme?.lowercased() else { return false }
        return (scheme == "https" || scheme == "http") && (host == Site.host || host == "www." + Site.host)
    }

    /// Eigene Adressen immer verschlüsselt abrufen (die Tafeln im Ort tragen http://).
    public static func secure(_ url: String) -> String {
        isOwn(url) && url.lowercased().hasPrefix("http://") ? "https://" + url.dropFirst(7) : url
    }

    /// Startseite: Diesen Code tragen die Tafeln des Geschichtspfads.
    public static func isHome(_ url: String) -> Bool {
        guard isOwn(url), let u = parts(url) else { return false }
        var path = u.path
        while path.hasSuffix("/") { path.removeLast() }
        return (path.isEmpty || path == "/index.php") && (u.query ?? "").isEmpty
    }

    private static func ending(_ url: String) -> String {
        guard let name = parts(url)?.path.split(separator: "/").last, let dot = name.lastIndex(of: ".") else { return "" }
        return name[name.index(after: dot)...].lowercased()
    }
    public static func isImage(_ url: String) -> Bool { images.contains(ending(url)) }

    /// Anfang aller Adressen der eigenen Schnittstelle.
    public static let service = "https://api.eifel.cloud/"

    /// Dieselbe Seite oder dasselbe Bild aus dem Zwischenspeicher der eigenen Schnittstelle: Sie antwortet schneller als die
    /// Internetseite und liefert Bilder verkleinert. Nil für fremde Adressen und für Dateien (PDF usw.).
    public static func cached(_ url: String) -> String? {
        guard isOwn(url) else { return nil }
        let kind: String
        if isImage(url) { kind = "bild" } else if ["", "php", "html"].contains(ending(url)) { kind = "seite" } else { return nil }
        var plain = CharacterSet.alphanumerics
        plain.insert(charactersIn: "-._*")
        guard let packed = secure(url).addingPercentEncoding(withAllowedCharacters: plain) else { return nil }
        return api + kind + "&url=" + packed
    }

    /// Adresse, von der ein Bild geladen wird: eigene Bilder aus dem Zwischenspeicher (er leitet zur Internetseite um, solange es fehlt).
    public static func image(_ url: String) -> String { isImage(url) ? cached(url) ?? url : url }
    public static func isDocument(_ url: String) -> Bool { documents.contains(ending(url)) }

    public static func host(_ url: String) -> String {
        guard let h = parts(url)?.host, !h.isEmpty else { return url }
        return h.hasPrefix("www.") ? String(h.dropFirst(4)) : h
    }

    /// Was mit einem Verweis aus einer Seite, einer Meldung oder einem QR-Code geschieht:
    /// Eigene Seiten bleiben in der App, alles Fremde erst nach Rückfrage.
    public static func action(_ url: String) -> LinkAction {
        if let target = Pages.externTarget(url) { return .ask(target) }
        if url.hasPrefix(Pages.extern) { return .ignore }
        if url.hasPrefix("mailto:") { return .mail(url) }
        if url.hasPrefix("tel:") { return .phone(url) }
        if !isOwn(url) { return url.hasPrefix("https://") || url.hasPrefix("http://") ? .ask(url) : .ignore }
        let own = secure(url)
        if isImage(own) { return .picture(own) }
        if isDocument(own) { return .document(own) }
        if isHome(own) { return .home }
        var path = String(own.prefix { $0 != "?" })
        while path.hasSuffix("/") { path.removeLast() }
        return path.hasSuffix("/index.php/termine") ? .dates : .reader(own)
    }
}

public enum LinkAction: Equatable, Sendable {
    /// Fremde Adresse: fragen, ob sie im Browser geöffnet werden soll
    case ask(String)
    case ignore
    case mail(String)
    case phone(String)
    case picture(String)
    case document(String)
    case home
    case dates
    case reader(String)
}

/// Was ein gelesener QR-Code enthält.
public enum ScanTarget: Equatable, Sendable {
    /// Startseite des Ortes, so auf den Tafeln des Geschichtspfads.
    case home
    /// Seite von weyer-eifel.de: wird in der App gezeigt.
    case own(String)
    /// Fremde Adresse: erst nach Rückfrage im Browser.
    case foreign(String)
    /// Kein Verweis: Der Text wird nur angezeigt.
    case text(String)

    public static func of(_ raw: String) -> ScanTarget {
        let text = raw.trimmed
        let lower = text.lowercased()
        let url: String
        if lower.hasPrefix("http://") || lower.hasPrefix("https://") { url = text }
        else if lower.hasPrefix("www.") || lower.hasPrefix(Site.host) { url = "https://" + text }
        else { return .text(text) }
        if url.contains(where: { $0.isWhitespace }) { return .text(text) }
        if Site.isHome(url) { return .home }
        if Site.isOwn(url) { return .own(Site.secure(url)) }
        return .foreign(url)
    }
}
