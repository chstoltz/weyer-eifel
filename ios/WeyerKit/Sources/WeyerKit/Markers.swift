import Foundation

/// Was die Karte zeigt.
public enum Layer: String, Hashable, Sendable {
    case trail, rest, market, sights, hiking, bus

    public var title: String {
        switch self {
        case .trail: return "Geschichtspfad"
        case .rest: return "Bänke und Rastplätze"
        case .market: return "Standkarte Dorftrödel"
        case .sights: return "Sehenswertes"
        case .hiking: return "Wanderwege"
        case .bus: return "Haltestellen"
        }
    }

    /// Ebene zu ihrem Namen in orte.json; nil, wenn es keine gibt.
    public static func of(_ key: String) -> Layer? {
        switch key {
        case Guide.sights: return .sights
        case "wandern": return .hiking
        case "bus": return .bus
        case "rast": return .rest
        default: return nil
        }
    }
}

public enum Kind: Int, CaseIterable, Hashable, Sendable {
    case station, bench, rest, view, parking, stand, sight, stop

    public var label: String {
        switch self {
        case .station: return "Tafel"
        case .bench: return "Bank"
        case .rest: return "Rastplatz, Hütte"
        case .view: return "Aussicht"
        case .parking: return "Parkplatz"
        case .stand: return "Stand"
        case .sight: return "Sehenswertes"
        case .stop: return "Haltestelle"
        }
    }

    /// Halbmesser des Punkts auf dem Bildschirm.
    public var radius: Double {
        switch self {
        case .station: return 13
        case .bench: return 6
        case .rest, .view: return 8
        case .parking: return 9
        case .stand: return 7
        case .sight: return 11
        case .stop: return 10
        }
    }
}

/// Ein antippbarer Punkt der Karte.
public struct Marker: Hashable, Sendable {
    public let ids: [String]
    public let kind: Kind
    public let spot: Spot
    public let label: String
    public let title: String
    public let text: String
}

public enum Markers {
    /// Tafeln am selben Pfosten zu einem Punkt: 4a und 4b werden „4“, 5 und 6 werden „5+6“.
    public static func stations(_ stations: [Station], _ projection: Projection) -> [Marker] {
        var groups: [[Station]] = []
        for s in stations {
            if let i = groups.firstIndex(where: { $0[0].lat == s.lat && $0[0].lon == s.lon }) { groups[i].append(s) } else { groups.append([s]) }
        }
        return groups.map { group in
            var numbers: [String] = []
            for s in group {
                var n = s.nr
                while let last = n.last, last.isLetter { n.removeLast() }
                if !numbers.contains(n) { numbers.append(n) }
            }
            return Marker(ids: group.map(\.nr), kind: .station, spot: projection.spot(group[0].lat, group[0].lon), label: numbers.joined(separator: "+"),
                          title: group.map { "\($0.nr)  \($0.name)" }.joined(separator: "\n"), text: "Tafel des Geschichtspfads")
        }
    }

    public static func of(_ places: Places, _ map: MapData, _ layer: Layer) -> [Marker] {
        func point(_ kind: Kind, _ poi: Poi, _ fallback: String, label: String = "") -> Marker {
            Marker(ids: [], kind: kind, spot: poi.spot, label: label, title: poi.name ?? fallback, text: "")
        }
        let parking = map.pois.filter { $0.type == "parken" }.map { point(.parking, $0, "Parkplatz", label: "P") }
        switch layer {
        case .trail:
            return stations(places.stations, map.projection) + parking
        case .rest:
            return map.pois.compactMap { poi -> Marker? in
                switch poi.type {
                case "bank": return point(.bench, poi, "Bank")
                case "huette": return point(.rest, poi, "Überdachter Platz")
                case "rast": return point(.rest, poi, "Rastplatz")
                case "aussicht": return point(.view, poi, "Aussichtspunkt")
                default: return nil
                }
            } + parking
        case .sights:
            let sights = (places.guides[Guide.sights]?.entries ?? []).compactMap { entry -> Marker? in
                guard let lat = entry.lat, let lon = entry.lon else { return nil }
                let spot = map.projection.spot(lat, lon)
                // Auf der Karte genügt der erste Satz
                var first = entry.text.components(separatedBy: ". ").first ?? ""
                while first.hasSuffix(".") { first.removeLast() }
                return map.contains(spot) ? Marker(ids: [entry.title], kind: .sight, spot: spot, label: "", title: entry.title, text: first + ".") : nil
            }
            return sights + parking
        case .hiking:
            return parking
        case .bus:
            return map.pois.filter { $0.type == "bus" }.map { Marker(ids: [], kind: .stop, spot: $0.spot, label: "H", title: $0.name ?? "Haltestelle", text: "Bushaltestelle") }
        case .market:
            return places.market.stands.map { Marker(ids: [], kind: .stand, spot: map.projection.spot($0.lat, $0.lon), label: "", title: "Stand", text: places.market.title) } + parking
        }
    }
}

/// Ausschnitt der Karte: Kartenpunkt in der Bildmitte und Maßstab in Bildpunkten je Meter.
public struct Camera: Hashable, Sendable {
    public var x = 0.0, y = 0.0, scale = 1.0
    public var width = 0.0, height = 0.0
    /// Größter Maßstab
    public static let closest = 5.0

    public init() {}

    public func screen(_ spot: Spot) -> (x: Double, y: Double) { (width / 2 + (spot.x - x) * scale, height / 2 - (spot.y - y) * scale) }

    public mutating func limit(_ box: [Double]) {
        guard width > 0, height > 0 else { return }
        let least = min(width / (box[2] - box[0]), height / (box[3] - box[1]))
        scale = min(max(scale, least), max(least, Camera.closest))
        x = min(max(x, box[0]), box[2])
        y = min(max(y, box[1]), box[3])
    }

    /// Alle Punkte ins Bild holen, mit Rand.
    public mutating func fit(_ spots: [Spot], _ box: [Double]) {
        guard width > 0, height > 0, let first = spots.first else { return }
        var x0 = first.x, x1 = first.x, y0 = first.y, y1 = first.y
        for s in spots { x0 = min(x0, s.x); x1 = max(x1, s.x); y0 = min(y0, s.y); y1 = max(y1, s.y) }
        x = (x0 + x1) / 2
        y = (y0 + y1) / 2
        scale = min(width / (x1 - x0 + 250), height / (y1 - y0 + 250))
        limit(box)
    }

    public mutating func center(_ spot: Spot, scale least: Double, _ box: [Double]) {
        x = spot.x
        y = spot.y
        scale = max(scale, least)
        limit(box)
    }

    /// Um `factor` vergrößern, wobei der Kartenpunkt unter (ax, ay) dort bleibt; danach um (px, py) verschieben.
    public mutating func zoom(_ factor: Double, ax: Double, ay: Double, px: Double = 0, py: Double = 0, _ box: [Double]) {
        guard width > 0, scale > 0 else { return }
        let mx = x + (ax - width / 2) / scale
        let my = y - (ay - height / 2) / scale
        scale *= factor
        limit(box)
        x = mx - (ax + px - width / 2) / scale
        y = my + (ay + py - height / 2) / scale
        limit(box)
    }
}
