import CoreLocation
import SwiftUI
import WeyerKit

/// Eigener Standort, solange die Karte ihn zeigen soll. Er verlässt das Gerät nicht.
@MainActor @Observable
final class Locator: NSObject, CLLocationManagerDelegate {
    private(set) var place: CLLocationCoordinate2D?
    private(set) var denied = false
    private let manager = CLLocationManager()
    private var wanted = false

    override init() {
        super.init()
        manager.delegate = self
        manager.desiredAccuracy = kCLLocationAccuracyBest
        manager.distanceFilter = 2
    }

    func start() {
        wanted = true
        denied = false
        switch manager.authorizationStatus {
        case .notDetermined: manager.requestWhenInUseAuthorization()
        case .authorizedWhenInUse, .authorizedAlways: manager.startUpdatingLocation()
        default: denied = true
        }
    }

    func stop() {
        wanted = false
        manager.stopUpdatingLocation()
        place = nil
    }

    nonisolated func locationManagerDidChangeAuthorization(_ manager: CLLocationManager) {
        Task { @MainActor in if self.wanted { self.start() } }
    }

    nonisolated func locationManager(_ manager: CLLocationManager, didUpdateLocations locations: [CLLocation]) {
        guard let last = locations.last?.coordinate else { return }
        Task { @MainActor in if self.wanted { self.place = last } }
    }

    nonisolated func locationManager(_ manager: CLLocationManager, didFailWithError error: Error) {}
}

/// Fertig aufbereitete Linienzüge der Karte, in Metern (y nach unten gedreht).
private final class Shapes {
    let forest: Path, water: Path, streams: Path, houses: Path
    let ways: [Path]
    let labels: [WayLabel]
    let routes: [(name: String, path: Path)]

    init(_ map: MapData) {
        func trace(_ path: inout Path, _ p: [Double], close: Bool) {
            guard p.count >= (close ? 6 : 4) else { return }
            path.move(to: CGPoint(x: p[0], y: -p[1]))
            var i = 2
            while i + 1 < p.count { path.addLine(to: CGPoint(x: p[i], y: -p[i + 1])); i += 2 }
            if close { path.closeSubpath() }
        }
        func lines(_ list: [[Double]], close: Bool = false) -> Path {
            var path = Path()
            for l in list { trace(&path, l, close: close) }
            return path
        }
        forest = lines(map.forest.flatMap { $0 }, close: true)
        water = lines(map.water.flatMap { $0 }, close: true)
        streams = lines(map.streams)
        houses = lines(map.houses, close: true)
        ways = (0...4).map { k in lines(map.ways.filter { $0.kind == k }.map(\.points)) }
        labels = map.labels
        routes = map.routes.map { (name: $0.name, path: lines($0.parts)) }
    }
}

/// Karte mit den Punkten einer Ebene; funktioniert ohne Netz.
struct MapScreen: View {
    let layer: Layer
    let focus: String?

    @Environment(Nav.self) private var nav
    @State private var camera = Camera()
    /// Ausschnitt, von dem die laufende Geste ausgeht, und was sie bisher bewirkt hat
    @State private var start: Camera?
    @State private var moved = CGSize.zero
    @State private var pinch = 1.0
    @State private var anchor = CGPoint.zero
    @State private var dragging = false
    @State private var pinching = false
    @State private var selected: Marker?
    @State private var locator = Locator()
    @State private var follow = false
    @State private var shapes = Shapes(Store.shared.map)

    private let map = Store.shared.map
    private let markers: [Marker]

    init(layer: Layer, focus: String?) {
        self.layer = layer
        self.focus = focus
        markers = Markers.of(Store.shared.places, Store.shared.map, layer)
    }

    /// Wanderwege: der gewählte Weg, falls einer gewählt ist.
    private var route: Route? { layer == .hiking ? map.routes.first { $0.name == focus } : nil }

    private var me: Spot? {
        guard let place = locator.place else { return nil }
        let spot = map.projection.spot(place.latitude, place.longitude)
        return map.contains(spot) ? spot : nil
    }

    var body: some View {
        GeometryReader { area in
            canvas
                .gesture(SpatialTapGesture().onEnded { tap(at: $0.location) })
                .gesture(
                    DragGesture(minimumDistance: 4)
                        .onChanged { value in
                            dragging = true
                            moved = value.translation
                            move()
                        }
                        .onEnded { _ in
                            dragging = false
                            if !pinching { settle() }
                        }
                        .simultaneously(with: MagnifyGesture()
                            .onChanged { value in
                                pinching = true
                                pinch = Double(value.magnification)
                                anchor = value.startLocation
                                move()
                            }
                            .onEnded { _ in
                                pinching = false
                                if !dragging { settle() }
                            })
                )
                .onAppear { place(area.size) }
                .onChange(of: area.size) { _, size in place(size) }
        }
        .background(Theme.land.color)
        .overlay(alignment: .topLeading) {
            Text("© OpenStreetMap-Mitwirkende").font(.caption2)
                .padding(.horizontal, 6).padding(.vertical, 2)
                .background(Color.wSurface.opacity(0.8)).clipShape(RoundedRectangle(cornerRadius: 6))
                .padding(6)
        }
        .overlay(alignment: .topTrailing) {
            VStack(spacing: 8) {
                MapButton(icon: "location", label: "Meinen Standort zeigen") { follow = true; locator.start() }
                MapButton(icon: "plus", label: "Vergrößern") { camera.zoom(1.6, ax: camera.width / 2, ay: camera.height / 2, map.box) }
                MapButton(icon: "minus", label: "Verkleinern") { camera.zoom(1 / 1.6, ax: camera.width / 2, ay: camera.height / 2, map.box) }
            }
            .padding(10)
        }
        .overlay(alignment: .bottomLeading) { if selected == nil && route == nil { legend } }
        .overlay(alignment: .bottom) {
            if let selected { card(selected) } else if let route { card(route) }
        }
        .onChange(of: locator.place?.latitude) { _, _ in located() }
        .onChange(of: locator.denied) { _, denied in
            if denied { nav.toast = "Ohne die Erlaubnis kann die Karte den Standort nicht zeigen."; follow = false }
        }
        .onDisappear { locator.stop() }
    }

    /// Verschieben und Vergrößern wirken zusammen, immer vom Ausschnitt zu Beginn der Geste aus.
    private func move() {
        var now = start ?? camera
        if start == nil { start = now }
        now.zoom(pinch, ax: Double(anchor.x), ay: Double(anchor.y), px: Double(moved.width), py: Double(moved.height), map.box)
        camera = now
    }

    private func settle() {
        start = nil
        moved = .zero
        pinch = 1
    }

    /// Ausschnitt beim ersten Mal und nach dem Drehen des Geräts.
    private func place(_ size: CGSize) {
        let first = camera.width == 0
        camera.width = Double(size.width)
        camera.height = Double(size.height)
        guard size.width > 0 else { return }
        if first {
            if let target = markers.first(where: { marker in focus.map { marker.ids.contains($0) } ?? false }) {
                selected = target
                camera.scale = 1.8
                camera.center(target.spot, scale: 1.8, map.box)
            } else {
                var spots = route?.spots(in: map.box) ?? markers.filter { $0.kind != .parking }.map(\.spot)
                if spots.isEmpty { spots = [Spot(map.box[0], map.box[1]), Spot(map.box[2], map.box[3])] }
                camera.fit(spots, map.box)
            }
        } else {
            camera.limit(map.box)
        }
    }

    private func located() {
        guard follow, locator.place != nil else { return }
        follow = false
        if let me { camera.center(me, scale: 1.6, map.box) } else { nav.toast = "Der Standort liegt außerhalb der Karte von Weyer." }
    }

    private func tap(at point: CGPoint) {
        let px = Double(point.x), py = Double(point.y)
        func distance(_ m: Marker) -> Double {
            let at = camera.screen(m.spot)
            return ((at.x - px) * (at.x - px) + (at.y - py) * (at.y - py)).squareRoot()
        }
        let hit = markers.min { distance($0) < distance($1) }
        selected = hit.flatMap { distance($0) < 28 ? $0 : nil }
    }

    private var legend: some View {
        VStack(alignment: .leading, spacing: 3) {
            ForEach(Kind.allCases.filter { kind in markers.contains { $0.kind == kind } }, id: \.self) { kind in
                HStack(spacing: 6) {
                    Circle().fill(kind.color).frame(width: 10, height: 10)
                    Text(kind.label).font(.caption)
                }
            }
        }
        .padding(.horizontal, 10).padding(.vertical, 6)
        .background(Color.wSurface.opacity(0.9)).clipShape(RoundedRectangle(cornerRadius: 12))
        .padding(10)
    }

    private func card(_ route: Route) -> some View {
        VStack(alignment: .leading, spacing: 2) {
            Text(route.name).font(.headline)
            Text(route.label).font(.subheadline).foregroundStyle(Color.wMuted)
        }
        .frame(maxWidth: .infinity, alignment: .leading)
        .padding(14)
        .background(Color.wSurface)
        .clipShape(RoundedRectangle(cornerRadius: 16))
        .shadow(radius: 6)
        .padding(12)
    }

    private func card(_ marker: Marker) -> some View {
        HStack(spacing: 12) {
            VStack(alignment: .leading, spacing: 2) {
                Text(marker.title).font(.headline)
                let far = me.map { Distance.text($0.distance(marker.spot)) + " Luftlinie" } ?? ""
                let line = [marker.text, far].filter { !$0.isEmpty }.joined(separator: " · ")
                if !line.isEmpty { Text(line).font(.subheadline).foregroundStyle(Color.wMuted) }
            }
            Spacer(minLength: 0)
            Button {
                // Fußweg in der Karten-App des Geräts
                nav.outside("https://maps.apple.com/?daddr=\(map.projection.lat(marker.spot)),\(map.projection.lon(marker.spot))&dirflg=w")
            } label: { Label("Route", systemImage: "arrow.triangle.turn.up.right.diamond") }
            .buttonStyle(.bordered)
        }
        .padding(14)
        .background(Color.wSurface)
        .clipShape(RoundedRectangle(cornerRadius: 16))
        .shadow(radius: 6)
        .padding(12)
    }

    private var canvas: some View {
        let camera = camera, selected = selected, me = me, shapes = shapes, markers = markers
        let hiking = layer == .hiking, chosen = route?.name
        return Canvas { context, area in
            let s = camera.scale
            let size = (width: Double(area.width), height: Double(area.height))
            var ground = context
            ground.translateBy(x: size.width / 2 - camera.x * s, y: size.height / 2 + camera.y * s)
            ground.scaleBy(x: s, y: s)
            ground.fill(shapes.forest, with: .color(Theme.forest.color), style: FillStyle(eoFill: true))
            ground.fill(shapes.water, with: .color(Theme.water.color), style: FillStyle(eoFill: true))
            ground.stroke(shapes.streams, with: .color(Theme.water.color), lineWidth: 1.5 / s)
            if s > 0.25 { ground.fill(shapes.houses, with: .color(Theme.house.color)) }
            ground.stroke(shapes.ways[4], with: .color(Theme.track.color), style: StrokeStyle(lineWidth: 1 / s, dash: [CGFloat(4 / s), CGFloat(3 / s)]))
            ground.stroke(shapes.ways[3], with: .color(Theme.track.color), lineWidth: 1.2 / s)
            let widths = [max(7, 3.2 / s), max(5, 2.2 / s), max(3, 1.2 / s)]
            for k in [2, 1, 0] {
                ground.stroke(shapes.ways[k], with: .color(Theme.casing.color), style: StrokeStyle(lineWidth: widths[k] + 1.6 / s, lineCap: .round, lineJoin: .round))
            }
            for k in [2, 1, 0] {
                ground.stroke(shapes.ways[k], with: .color(k == 0 ? Theme.mainRoad.color : Theme.road.color), style: StrokeStyle(lineWidth: widths[k], lineCap: .round, lineJoin: .round))
            }
            if hiking {
                // Ohne Auswahl alle Wege kräftig, sonst der gewählte kräftig und die übrigen blass
                for r in shapes.routes where r.name != chosen {
                    ground.stroke(r.path, with: .color(Color.wAccent.opacity(chosen == nil ? 0.75 : 0.25)), style: StrokeStyle(lineWidth: 3 / s, lineCap: .round, lineJoin: .round))
                }
                for r in shapes.routes where r.name == chosen {
                    ground.stroke(r.path, with: .color(Color.wAccent), style: StrokeStyle(lineWidth: 5 / s, lineCap: .round, lineJoin: .round))
                }
            }

            // Straßennamen, sobald sie auf den Weg passen
            if s > 0.7 {
                for label in shapes.labels {
                    let at = camera.screen(label.spot)
                    if at.x < -100 || at.y < -100 || at.x > size.width + 100 || at.y > size.height + 100 { continue }
                    let text = context.resolve(Text(label.name).font(.system(size: 11)).foregroundStyle(Theme.mapLabel.color))
                    if label.length * s < Double(text.measure(in: CGSize(width: 1000, height: 100)).width) * 1.15 { continue }
                    let halo = context.resolve(Text(label.name).font(.system(size: 11)).foregroundStyle(Theme.land.color))
                    var turned = context
                    turned.translateBy(x: at.x, y: at.y)
                    turned.rotate(by: .degrees(-label.angle))
                    for (dx, dy) in [(-1.2, 0.0), (1.2, 0.0), (0.0, -1.2), (0.0, 1.2)] { turned.draw(halo, at: CGPoint(x: dx, y: dy)) }
                    turned.draw(text, at: .zero)
                }
            }

            for marker in markers where marker != selected { draw(marker, false, camera, &context, size) }
            if let selected { draw(selected, true, camera, &context, size) }
            if let me {
                let at = camera.screen(me)
                let blue = Color(red: 0x29 / 255.0, green: 0x79 / 255.0, blue: 1)
                context.fill(circle(at, 22), with: .color(blue.opacity(0.2)))
                context.fill(circle(at, 9), with: .color(.white))
                context.fill(circle(at, 6.5), with: .color(blue))
            }
        }
        .accessibilityLabel(layer.title)
    }

    private func circle(_ at: (x: Double, y: Double), _ r: Double) -> Path {
        Path(ellipseIn: CGRect(x: at.x - r, y: at.y - r, width: 2 * r, height: 2 * r))
    }

    private func draw(_ marker: Marker, _ selected: Bool, _ camera: Camera, _ context: inout GraphicsContext, _ size: (width: Double, height: Double)) {
        let at = camera.screen(marker.spot)
        if at.x < -40 || at.y < -40 || at.x > size.width + 40 || at.y > size.height + 40 { return }
        let grow = selected ? 1.25 : 1.0
        let r = marker.kind.radius * grow
        context.fill(circle(at, r + 2), with: .color(.wSurface))
        context.fill(circle(at, r), with: .color(marker.kind.color))
        if selected { context.stroke(circle(at, r + 5), with: .color(marker.kind.color), lineWidth: 2) }
        if !marker.label.isEmpty {
            let font = Font.system(size: (marker.label.count > 2 ? 8.5 : 12) * grow, weight: .bold)
            context.draw(Text(marker.label).font(font).foregroundStyle(.white), at: CGPoint(x: at.x, y: at.y))
        }
    }
}

private struct MapButton: View {
    let icon: String
    let label: String
    let action: () -> Void

    var body: some View {
        Button(action: action) {
            Image(systemName: icon).font(.system(size: 18, weight: .medium)).foregroundStyle(Color.wOnPrimaryContainer)
                .frame(width: 44, height: 44).background(Color.wPrimaryContainer).clipShape(RoundedRectangle(cornerRadius: 12))
                .shadow(radius: 2)
        }
        .accessibilityLabel(label)
    }
}
