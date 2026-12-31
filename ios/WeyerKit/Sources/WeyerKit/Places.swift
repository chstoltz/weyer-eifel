import Foundation

/// Eine Tafel des Geschichtspfads. Mehrere Tafeln können am selben Pfosten hängen.
public struct Station: Hashable, Sendable, Decodable {
    public let nr: String, name: String
    public let lat: Double, lon: Double
}

public struct Coordinate: Hashable, Sendable {
    public let lat: Double, lon: Double
}

/// Stände des Dorftrödels, wie sie der Veranstalter als Karte veröffentlicht hat (ohne Namen).
public struct FleaMarket: Hashable, Sendable {
    public let title: String, date: String, time: String
    public let stands: [Coordinate]
}

/// Orte: mitgeliefert (orte.json, dieselbe Datei wie in der Android-App) oder der neuere Stand von `Site.places`.
public struct Places: Hashable, Sendable {
    public let note: String
    public let stations: [Station]
    public let market: FleaMarket
    public let guides: [String: Guide]

    public static let empty = Places(note: "", stations: [], market: FleaMarket(title: "", date: "", time: "", stands: []), guides: [:])

    /// Derselbe Stand mit anderen Führern (ein Stand von vor dieser Fassung kennt sie noch nicht).
    public func with(guides: [String: Guide]) -> Places { Places(note: note, stations: stations, market: market, guides: guides) }

    private struct Raw: Decodable {
        struct Market: Decodable { let titel: String, datum: String, zeit: String, staende: [[Double]] }
        let hinweis: String?
        let stationen: [Station]
        let troedel: Market
        let fuehrer: [String: Guide.Raw]?
    }

    public static func parse(_ json: Data) throws -> Places {
        let raw = try JSONDecoder().decode(Raw.self, from: json)
        let stands = raw.troedel.staende.filter { $0.count >= 2 }.map { Coordinate(lat: $0[0], lon: $0[1]) }
        return Places(note: raw.hinweis ?? "", stations: raw.stationen, market: FleaMarket(title: raw.troedel.titel, date: raw.troedel.datum, time: raw.troedel.zeit, stands: stands),
                      guides: Guide.parse(raw.fuehrer))
    }
}

/// Weg der Karte: Klasse 0 Durchgangsstraße, 1 Ortsstraße, 2 Zufahrt, 3 Feldweg, 4 Pfad. Punkte als x, y, x, y, …
public struct Way: Hashable, Sendable {
    public let kind: Int
    public let name: String?
    public let points: [Double]
}

/// Punkt der Karte aus OpenStreetMap: bank, huette, rast, parken, wc, aussicht, kreuz, spielplatz, bus, kirche.
public struct Poi: Hashable, Sendable {
    public let type: String
    public let name: String?
    public let spot: Spot
}

/// Beschriftung eines Wegs: Lage, Winkel in Grad (gegen den Uhrzeigersinn) und Länge des Wegs in Metern.
public struct WayLabel: Hashable, Sendable {
    public let name: String
    public let spot: Spot
    public let angle: Double
    public let length: Double
}

/// Mitgelieferte Karte (OpenStreetMap), Lagen in Metern um die Ortsmitte; erzeugt von tools/karte.py.
public struct MapData: Sendable {
    public let projection: Projection
    /// links, unten, rechts, oben
    public let box: [Double]
    public let date: String
    public let forest: [[[Double]]]
    public let water: [[[Double]]]
    public let streams: [[Double]]
    public let houses: [[Double]]
    public let ways: [Way]
    public let pois: [Poi]
    public let routes: [Route]

    public static let empty = MapData(projection: Projection(50.5378, 6.651), box: [-1, -1, 1, 1], date: "", forest: [], water: [], streams: [], houses: [], ways: [], pois: [], routes: [])

    private struct Raw: Decodable {
        struct W: Decodable { let k: Int, n: String?, p: [Double] }
        struct P: Decodable { let t: String, n: String?, x: Double, y: Double }
        struct R: Decodable { let n: String, km: Double, rund: Bool?, p: [[Double]] }
        let lat0: Double, lon0: Double
        let box: [Double]
        let stand: String?
        let wald: [[[Double]]], wasser: [[[Double]]]
        let bach: [[Double]], haus: [[Double]]
        let wege: [W]
        let punkte: [P]
        let routen: [R]?
    }

    public static func parse(_ json: Data) throws -> MapData {
        let raw = try JSONDecoder().decode(Raw.self, from: json)
        guard raw.box.count == 4, raw.box[2] > raw.box[0], raw.box[3] > raw.box[1] else { throw DecodingError.dataCorrupted(.init(codingPath: [], debugDescription: "box")) }
        return MapData(
            projection: Projection(raw.lat0, raw.lon0), box: raw.box, date: raw.stand ?? "",
            forest: raw.wald, water: raw.wasser, streams: raw.bach, houses: raw.haus,
            ways: raw.wege.map { Way(kind: $0.k, name: ($0.n ?? "").isEmpty ? nil : $0.n, points: $0.p) },
            pois: raw.punkte.map { Poi(type: $0.t, name: ($0.n ?? "").isEmpty ? nil : $0.n, spot: Spot($0.x, $0.y)) },
            routes: (raw.routen ?? []).map { Route(name: $0.n, km: $0.km, round: $0.rund ?? false, parts: $0.p) })
    }

    public func contains(_ spot: Spot) -> Bool { spot.x >= box[0] && spot.x <= box[2] && spot.y >= box[1] && spot.y <= box[3] }

    /// Straßennamen: je Name der längste Weg, beschriftet in seiner Mitte.
    public var labels: [WayLabel] {
        var longest: [String: [Double]] = [:]
        var order: [String] = []
        for way in ways {
            guard let name = way.name else { continue }
            if longest[name] == nil { order.append(name) }
            if MapData.length(way.points) > MapData.length(longest[name] ?? []) || longest[name] == nil { longest[name] = way.points }
        }
        return order.compactMap { name in longest[name].flatMap { MapData.label(name, $0) } }
    }

    static func length(_ p: [Double]) -> Double {
        var sum = 0.0
        var i = 2
        while i + 1 < p.count { sum += Spot(p[i], p[i + 1]).distance(Spot(p[i - 2], p[i - 1])); i += 2 }
        return sum
    }

    /// Beschriftung in der Mitte des Wegs, entlang des Stücks, das dort liegt; nie auf dem Kopf.
    static func label(_ name: String, _ p: [Double]) -> WayLabel? {
        guard p.count >= 2 else { return nil }
        let total = length(p)
        var walked = 0.0
        var i = 2
        while i + 1 < p.count {
            let dx = p[i] - p[i - 2], dy = p[i + 1] - p[i - 1]
            let step = (dx * dx + dy * dy).squareRoot()
            if walked + step >= total / 2 && step > 0 {
                let t = (total / 2 - walked) / step
                var angle = atan2(dy, dx) * 180 / .pi
                if angle > 90 { angle -= 180 }
                if angle < -90 { angle += 180 }
                return WayLabel(name: name, spot: Spot(p[i - 2] + dx * t, p[i - 1] + dy * t), angle: angle, length: total)
            }
            walked += step
            i += 2
        }
        return WayLabel(name: name, spot: Spot(p[0], p[1]), angle: 0, length: total)
    }
}
