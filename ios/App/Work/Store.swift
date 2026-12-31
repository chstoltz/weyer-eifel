import CryptoKit
import Foundation
import WeyerKit

/// Ein abgerufener Text und wann er geholt wurde.
struct Loaded: Sendable {
    let text: String
    let time: Date
}

/// Abruf von weyer-eifel.de. Jede Antwort bleibt auf dem Gerät liegen: Die App zeigt sofort den letzten Stand
/// und funktioniert auch ohne Netz mit dem, was schon einmal geladen wurde. Abgerufen werden nur eigene Adressen
/// und die eigene Schnittstelle (`Site.isSource`).
final class Store: @unchecked Sendable {
    static let shared = Store()

    static let visited = "besucht"
    static let remind = "erinnern"
    /// Abfallarten, die im Abfallkalender ausgeblendet sind.
    static let wasteHidden = "abfall-aus"
    /// Am Vorabend an die Abfuhr erinnern.
    static let wasteRemind = "abfall-erinnern"
    private static let limit = 4 * 1024 * 1024

    struct Failure: LocalizedError {
        let errorDescription: String?
        init(_ text: String) { errorDescription = text }
    }

    /// Tafeln und Trödelstände: der zuletzt von `Site.places` geholte Stand, sonst der mitgelieferte.
    let places: Places
    /// Mitgelieferte Daten, dieselben Dateien wie in der Android-App.
    let map: MapData
    let licenses: String

    private let dir: URL
    private let session: URLSession
    private let prefs = UserDefaults.standard

    /// „2026.12.1-beta“
    static let version = Bundle.main.object(forInfoDictionaryKey: "WeyerVersion") as? String ?? "?"

    private init() {
        func bundled(_ name: String, _ ending: String) -> Data {
            Bundle.main.url(forResource: name, withExtension: ending).flatMap { try? Data(contentsOf: $0) } ?? Data()
        }
        map = (try? MapData.parse(bundled("karte", "json"))) ?? .empty
        licenses = String(decoding: bundled("lizenzen", "txt"), as: UTF8.self)

        let base = FileManager.default.urls(for: .applicationSupportDirectory, in: .userDomainMask).first ?? FileManager.default.temporaryDirectory
        dir = base.appendingPathComponent("seiten", isDirectory: true)
        try? FileManager.default.createDirectory(at: dir, withIntermediateDirectories: true)

        // Keine Cookies, kein zweiter Zwischenspeicher: Was bleibt, liegt in `dir`
        let config = URLSessionConfiguration.ephemeral
        config.timeoutIntervalForRequest = 20
        config.timeoutIntervalForResource = 40
        config.httpCookieStorage = nil
        config.httpShouldSetCookies = false
        config.urlCache = nil
        config.httpAdditionalHeaders = ["User-Agent": "WeyerApp/\(Store.version) (iOS)"]
        session = URLSession(configuration: config)

        var newer: Places?
        if let data = try? Data(contentsOf: dir.appendingPathComponent(Store.name(Site.places))), let read = try? Places.parse(data), !read.stations.isEmpty { newer = read }
        let own = (try? Places.parse(bundled("orte", "json"))) ?? .empty
        // Ein Stand von vor dieser Fassung kennt die Führer noch nicht
        if let newer { places = newer.guides.isEmpty ? newer.with(guides: own.guides) : newer } else { places = own }
    }

    /// Sieht höchstens einmal am Tag nach neuen Orten; sie gelten ab dem nächsten Start der App.
    func refreshPlaces() async {
        if let old = cached(Site.places), Date().timeIntervalSince(old.time) < 24 * 3600 { return }
        _ = try? await fresh(Site.places)
    }

    private static func name(_ url: String) -> String {
        String(SHA256.hash(data: Data(url.utf8)).map { String(format: "%02x", $0) }.joined().prefix(40))
    }

    private func file(_ url: String) -> URL { dir.appendingPathComponent(Store.name(url)) }

    /// Letzter gespeicherter Stand, falls vorhanden.
    func cached(_ url: String) -> Loaded? {
        let f = file(url)
        guard let data = try? Data(contentsOf: f), let time = (try? f.resourceValues(forKeys: [.contentModificationDateKey]))?.contentModificationDate else { return nil }
        return Loaded(text: String(decoding: data, as: UTF8.self), time: time)
    }

    /// Frisch von der Internetseite; schlägt fehl, wenn sie nicht erreichbar ist.
    /// Seiten von weyer-eifel.de kommen aus dem Zwischenspeicher der eigenen Schnittstelle (schneller); fehlt die Seite dort
    /// oder antwortet er nicht bald, von der Internetseite selbst.
    func fresh(_ url: String) async throws -> Loaded {
        guard Site.isSource(url), let address = URL(string: Site.secure(url)) else { throw Failure("Fremde Adresse") }
        var text: String?
        if let quick = Site.cached(url).flatMap({ URL(string: $0) }) { text = try? await load(URLRequest(url: quick, timeoutInterval: 12), service: true) }
        if text == nil { text = try await load(URLRequest(url: address), service: false) }
        guard let text else { throw Failure("Leere Antwort") }
        try? Data(text.utf8).write(to: file(url), options: .atomic)
        return Loaded(text: text, time: Date())
    }

    private func load(_ request: URLRequest, service: Bool) async throws -> String {
        let (data, response) = try await session.data(for: request)
        guard let http = response as? HTTPURLResponse, let final = http.url?.absoluteString, service ? final.hasPrefix(Site.service) : Site.isSource(final) && final.hasPrefix("https://") else { throw Failure("Unerwartete Antwort") }
        guard (200..<300).contains(http.statusCode) else { throw Failure("Die Internetseite antwortet mit Fehler \(http.statusCode).") }
        guard !data.isEmpty else { throw Failure("Leere Antwort") }
        guard data.count <= Store.limit else { throw Failure("Die Seite ist zu groß.") }
        return String(data: data, encoding: .utf8) ?? String(decoding: data, as: UTF8.self)
    }

    // --- kleine Merkzettel auf dem Gerät ---

    func strings(_ key: String) -> Set<String> { Set(prefs.stringArray(forKey: key) ?? []) }

    func flag(_ key: String) -> Bool { prefs.bool(forKey: key) }
    func flag(_ key: String, _ on: Bool) { prefs.set(on, forKey: key) }

    func toggle(_ key: String, _ value: String, _ on: Bool) {
        var now = strings(key)
        if on { now.insert(value) } else { now.remove(value) }
        prefs.set(now.sorted(), forKey: key)
    }
}

/// Zustand eines Abrufs von der Internetseite.
enum Load<T: Sendable>: Sendable {
    case busy
    /// `offline`: Die Seite war nicht erreichbar, gezeigt wird der gespeicherte Stand von `time`.
    case ready(T, time: Date, offline: Bool)
    case failed(String)

    var value: T? { if case .ready(let v, _, _) = self { return v } else { return nil } }
}

/// Zeigt sofort den gespeicherten Stand und holt danach den aktuellen.
@MainActor @Observable
final class Loader<T: Sendable> {
    private(set) var state: Load<T> = .busy
    private let url: String
    private let parse: @Sendable (String) throws -> T
    private static var fresh: TimeInterval { 10 * 60 }

    init(_ url: String, parse: @escaping @Sendable (String) throws -> T) {
        self.url = url
        self.parse = parse
    }

    /// `force`: auch dann abrufen, wenn der gespeicherte Stand jünger als zehn Minuten ist.
    func load(force: Bool = false) async {
        let url = url, parse = parse
        if case .failed = state { state = .busy }
        var old: (value: T, time: Date)?
        if let now = state.value, case .ready(_, let time, _) = state {
            old = (now, time)
        } else if let cached = await Task.detached(operation: { Store.shared.cached(url) }).value,
                  let value = try? await Task.detached(operation: { try parse(cached.text) }).value {
            old = (value, cached.time)
            state = .ready(value, time: cached.time, offline: false)
        }
        if let old, !force, Date().timeIntervalSince(old.time) < Loader.fresh { return }
        do {
            let fresh = try await Store.shared.fresh(url)
            let value = try await Task.detached(operation: { try parse(fresh.text) }).value
            state = .ready(value, time: fresh.time, offline: false)
        } catch is CancellationError {
        } catch let error as URLError where error.code == .cancelled {
        } catch {
            if let old { state = .ready(old.value, time: old.time, offline: true) }
            else { state = .failed("Die Internetseite von Weyer ist gerade nicht erreichbar. Bitte die Verbindung prüfen.") }
        }
    }
}
