import SwiftUI
import WeyerKit

/// Ein Führer aus orte.json: Sehenswertes, Geschichte kompakt, Anreise und Parken, Bus.
struct GuideScreen: View {
    let key: String

    var body: some View {
        Sheet {
            if let guide = Store.shared.places.guides[key] {
                if !guide.text.isEmpty { Text(guide.text).padding(.bottom, 2) }
                ForEach(guide.entries, id: \.self) { entry in EntryCard(entry: entry) }
            } else {
                Text("Dieser Inhalt ist noch nicht verfügbar.")
            }
        }
    }
}

private struct EntryCard: View {
    @Environment(Nav.self) private var nav
    let entry: GuideEntry

    var body: some View {
        let layer = Layer.of(entry.map)
        let other = Store.shared.places.guides[entry.guide]
        Card {
            VStack(alignment: .leading, spacing: 6) {
                if !entry.year.isEmpty { Text(entry.year).font(.subheadline.weight(.semibold)).foregroundStyle(Color.wAccent) }
                HStack(alignment: .center, spacing: 10) {
                    if entry.picture == "wappen" { Image("Wappen").resizable().scaledToFit().frame(height: 64).accessibilityLabel("Wappen von Weyer") }
                    VStack(alignment: .leading, spacing: 2) {
                        Text(entry.title).font(.headline).foregroundStyle(Color.wOnSurface)
                        if !entry.text.isEmpty { Text(entry.text).font(.subheadline).foregroundStyle(Color.wOnSurface) }
                    }
                }
                if layer != nil || entry.lat != nil || entry.link != nil || !entry.phone.isEmpty || other != nil {
                    ScrollView(.horizontal, showsIndicators: false) {
                        HStack(spacing: 8) {
                            if let layer {
                                Button { nav.open(.map(layer, focus: entry.lat == nil ? nil : entry.title)) } label: { Label("Karte", systemImage: "map") }
                            }
                            if let lat = entry.lat, let lon = entry.lon {
                                Button { nav.outside("https://maps.apple.com/?daddr=\(lat),\(lon)") } label: { Label("Route", systemImage: "arrow.triangle.turn.up.right.diamond") }
                            }
                            if !entry.phone.isEmpty {
                                Button { nav.link("tel:" + entry.phone) } label: { Label("Anrufen", systemImage: "phone") }
                            }
                            if let link = entry.link { Button(entry.linkText.isEmpty ? "Mehr lesen" : entry.linkText) { nav.link(link) } }
                            if let other { Button(other.title) { nav.open(.guide(entry.guide)) } }
                        }
                    }
                    .buttonStyle(.bordered)
                    .padding(.top, 4)
                }
            }
            .padding(14)
        }
    }
}

/// Wanderwege rund um Weyer, aus OpenStreetMap; die Karte zeigt den Verlauf im Ausschnitt um den Ort.
struct Hikes: View {
    @Environment(Nav.self) private var nav

    var body: some View {
        Sheet {
            Text("Markierte Wege, die durch Weyer oder dicht daran vorbei führen. Antippen zeigt den Verlauf auf der Karte.")
            ForEach(Store.shared.map.routes, id: \.name) { route in
                Tile(icon: "figure.hiking", title: route.name, text: route.label) { nav.open(.map(.hiking, focus: route.name)) }
            }
            SectionTitle("Mehr")
            Tile(icon: "map", title: "Alle Wege auf der Karte", text: "Mit Parkplätzen") { nav.open(.map(.hiking, focus: nil)) }
            Tile(icon: "book", title: "Beschreibungen der Internetseite", text: "Geschichtspfad, Kelten-Römer-Ritter und weitere") { nav.link(Site.base + "/index.php/tourismus/wanderwege") }
            Text("Wege und Längen aus OpenStreetMap (© OpenStreetMap-Mitwirkende); Gehzeit gerechnet mit 4 km in der Stunde. Die Karte reicht etwa 1,3 km um den Ort, längere Wege sind dort nur zum Teil zu sehen.")
                .font(.footnote).foregroundStyle(Color.wMuted)
        }
    }
}

/// Vereine aus Weyer mit Bild; führt zur Seite des Vereins und, wo die Terminliste eine passende Art kennt, zu dessen Terminen.
struct ClubList: View {
    @Environment(Nav.self) private var nav
    @State private var loader = Loader(Site.clubs) { try Clubs.parse($0) }

    var body: some View {
        Loading(loader: loader) { clubs, offline, time in
            ScrollView {
                LazyVStack(alignment: .leading, spacing: 10) {
                    if offline { OfflineNote(time: time).padding(.horizontal, -16) }
                    ForEach(clubs) { club in
                        Card {
                            HStack(spacing: 14) {
                                Button { nav.link(club.link) } label: {
                                    HStack(spacing: 14) {
                                        Color.wSecondaryContainer.frame(width: 56, height: 56)
                                            .overlay { if let picture = club.picture { Picture(url: picture) } }
                                            .clipShape(RoundedRectangle(cornerRadius: 10))
                                        Text(club.title).font(.headline).foregroundStyle(Color.wOnSurface).multilineTextAlignment(.leading)
                                        Spacer(minLength: 0)
                                    }
                                    .contentShape(Rectangle())
                                }
                                .buttonStyle(.plain)
                                if !club.category.isEmpty {
                                    Button { nav.category = club.category; nav.home(.dates) } label: {
                                        Image(systemName: "calendar").foregroundStyle(Color.wPrimary).frame(width: 44, height: 44)
                                    }
                                    .buttonStyle(.plain)
                                    .accessibilityLabel("Termine: " + club.category)
                                }
                            }
                            .padding(.leading, 12).padding(.vertical, 10).padding(.trailing, 4)
                        }
                    }
                }
                .padding(.horizontal, 16).padding(.vertical, 12)
            }
            .background(Color.wSurface)
            .refreshable { await loader.load(force: true) }
        }
    }
}
