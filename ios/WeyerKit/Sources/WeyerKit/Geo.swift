import Foundation

/// Lage in Metern um die Ortsmitte (x nach Osten, y nach Norden), wie in der mitgelieferten Karte.
public struct Spot: Hashable, Sendable {
    public let x: Double, y: Double
    public init(_ x: Double, _ y: Double) { self.x = x; self.y = y }
    public func distance(_ other: Spot) -> Double { ((x - other.x) * (x - other.x) + (y - other.y) * (y - other.y)).squareRoot() }
}

/// Rechnet GPS-Lagen in Kartenmeter um; für das Dorf genügt die ebene Näherung.
public struct Projection: Hashable, Sendable {
    public let lat0: Double, lon0: Double
    private let kx: Double
    private let ky = 110_574.0

    public init(_ lat0: Double, _ lon0: Double) {
        self.lat0 = lat0
        self.lon0 = lon0
        kx = 111_320.0 * cos(lat0 * .pi / 180)
    }

    public func spot(_ lat: Double, _ lon: Double) -> Spot { Spot((lon - lon0) * kx, (lat - lat0) * ky) }
    public func lat(_ spot: Spot) -> Double { lat0 + spot.y / ky }
    public func lon(_ spot: Spot) -> Double { lon0 + spot.x / kx }
}

public enum Distance {
    /// „120 m“, „1,4 km“
    public static func text(_ meters: Double) -> String {
        if meters < 950 { return "\(Int((meters / 10).rounded()) * 10) m" }
        let tenths = Int((meters / 100).rounded())
        return "\(tenths / 10),\(tenths % 10) km"
    }
}
