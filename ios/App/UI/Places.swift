import SwiftUI
import WeyerKit

private let P = Site.base + "/index.php"
private let tour = "https://www.outdooractive.com/de/r/352097914"

/// Entdecken: was Gäste und Einwohner:innen im Ort finden, dazu alle Bereiche der Internetseite.
struct Discover: View {
    @Environment(Nav.self) private var nav
    @State private var menu = Loader(Site.menu) { try SiteMenu.parse($0) }

    var body: some View {
        let loaded = menu.state.value ?? []
        let items = (loaded.isEmpty ? SiteMenu.fallback : loaded).filter { !$0.url.hasSuffix("/termine") && !$0.url.hasSuffix("/kontakt") }
        Sheet {
            SectionTitle("Unterwegs in Weyer")
            Tile(icon: "signpost.right", title: "Geschichtspfad", text: "Rundweg zu den Tafeln der Ortsgeschichte, mit Karte") { nav.open(.trail) }
            Tile(icon: "chair", title: "Bänke und Rastplätze", text: "Karte der Plätze zum Ausruhen rund um den Ort") { nav.open(.map(.rest, focus: nil)) }
            Tile(icon: "storefront", title: "Dorftrödel", text: "Standkarte und Hinweise für Gäste und Aussteller:innen") { nav.open(.market) }
            Tile(icon: "figure.hiking", title: "Wanderwege", text: "\(Store.shared.map.routes.count) markierte Wege mit Länge und Karte") { nav.open(.hikes) }
            GuideTile(key: Guide.sights, icon: "mountain.2", text: "Kakushöhle, Brehberg, Kirche und mehr")
            GuideTile(key: Guide.history, icon: "clock.arrow.circlepath", text: "Zeittafel und Wappen")
            GuideTile(key: Guide.arrival, icon: "car", text: "Auto, Bus, Parkplätze, Übernachten")
            SectionTitle("Mehr über Weyer")
            MenuTiles(items: items)
        }
        .task { await menu.load() }
    }
}

/// Kachel zu einem Führer; fehlt er (alter Stand der Orte), fehlt auch die Kachel.
private struct GuideTile: View {
    @Environment(Nav.self) private var nav
    let key: String
    let icon: String
    let text: String

    var body: some View {
        if let guide = Store.shared.places.guides[key] {
            Tile(icon: icon, title: guide.title, text: text) { nav.open(.guide(key)) }
        }
    }
}

/// Einträge des Seitenmenüs: ohne Unterseiten direkt zur Seite, sonst zur Liste der Unterseiten.
private struct MenuTiles: View {
    @Environment(Nav.self) private var nav
    let items: [MenuItem]

    var body: some View {
        ForEach(items, id: \.self) { item in
            Tile(icon: "book", title: item.title) {
                if item.children.isEmpty { nav.link(item.url) } else { nav.open(.section(item.title, SiteMenu.below(item))) }
            }
        }
    }
}

/// Unterseiten eines Bereichs der Internetseite.
struct SectionList: View {
    let items: [MenuItem]

    var body: some View {
        Sheet { MenuTiles(items: items) }
    }
}

/// Service: das Praktische für den Alltag im Ort.
struct Service: View {
    @Environment(Nav.self) private var nav

    var body: some View {
        Sheet {
            SectionTitle("Alltag")
            Tile(icon: "trash", title: "Abfallkalender", text: "Die nächsten Abfuhrtermine in Weyer") { nav.open(.pickups) }
            Tile(icon: "arrow.3.trianglepath", title: "Abfallentsorgung", text: "Hinweise der Internetseite") { nav.link(P + "/aktuelles/abfallentsorgung") }
            if Store.shared.places.guides[Guide.bus] != nil {
                Tile(icon: "bus", title: "Bus", text: "Linien, Rufbus bestellen, Haltestellen") { nav.open(.guide(Guide.bus)) }
            } else {
                Tile(icon: "bus", title: "Busfahrplan", text: "Linien und TaxiBusPlus") { nav.link(P + "/aktuelles/busfahrplan") }
            }
            Tile(icon: "cloud.sun", title: "Wetterstationen", text: "Messwerte aus Weyer") { nav.link(P + "/aktuelles/wetterstationen-in-weyer") }
            Tile(icon: "soccerball", title: "Fußball", text: "Ergebnisse und Tabelle") { nav.link(P + "/aktuelles/fussball-ergebnisse") }
            SectionTitle("Im Ort")
            Tile(icon: "building.columns", title: "Bürgerhaus", text: "Ausstattung und Vermietung") { nav.link(P + "/ort/das-buergerhaus") }
            Tile(icon: "person.3", title: "Vereine", text: "Vereine aus Weyer und ihre Termine") { nav.open(.clubs) }
            Tile(icon: "bag", title: "Firmen", text: "Betriebe aus Weyer") { nav.link(P + "/ort/firmen-aus-weyer") }
            Tile(icon: "envelope", title: "Kontakt", text: "Ansprechpersonen im Ort") { nav.link(P + "/kontakt") }
            SectionTitle("Weyer im Netz")
            Tile(icon: "globe", title: "WhatsApp-Kanal") { nav.link("https://www.whatsapp.com/channel/0029VafNCiy77qVSOiqTfo0G") }
            Tile(icon: "globe", title: "Facebook") { nav.link("https://www.facebook.com/WeyerEifel") }
            Tile(icon: "globe", title: "Instagram") { nav.link("https://www.instagram.com/weyer_eifel/") }
            Tile(icon: "globe", title: "YouTube") { nav.link("https://www.youtube.com/@Weyer_Eifel") }
            SectionTitle("Rechtliches")
            Tile(icon: "doc.text", title: "Impressum der Internetseite") { nav.link(P + "/impressum") }
            Tile(icon: "hand.raised", title: "Datenschutz der Internetseite") { nav.link(P + "/datenschutz") }
            Tile(icon: "info.circle", title: "Über die App", text: "Fassung \(Store.version), Datenschutz, Lizenzen") { nav.open(.about) }
        }
    }
}

/// Geschichtspfad: Tafeln mit Lage, Abhaken des Besuchten.
struct Trail: View {
    @Environment(Nav.self) private var nav
    @State private var visited = Store.shared.strings(Store.visited)
    private let stations = Store.shared.places.stations

    var body: some View {
        Sheet {
            Text("Der Rundweg führt zu Tafeln, die von der langen Geschichte des Ortes erzählen. Start und Ziel ist die Pfarrkirche St. Cyriakus. " +
                 "Der Weg ist nicht ausgeschildert – die Karte zeigt, wo die Tafeln stehen.")
            HStack(spacing: 8) {
                Button { nav.open(.map(.trail, focus: nil)) } label: { Label("Karte der Tafeln", systemImage: "map") }
                Button("Bilder und Text") { nav.link(P + "/tourismus/wanderwege/weyerer-geschichtspfad") }
            }
            .buttonStyle(.bordered)
            Tile(icon: "figure.walk", title: "Wegführung bei Outdooractive", text: "Empfohlene Route mit GPX-Daten, öffnet den Browser") { nav.ask = tour }
            SectionTitle("\(visited.count) von \(stations.count) Tafeln besucht")
            ProgressView(value: stations.isEmpty ? 0 : Double(visited.count) / Double(stations.count))
            ForEach(stations, id: \.nr) { station in
                HStack(spacing: 10) {
                    Button {
                        Store.shared.toggle(Store.visited, station.nr, !visited.contains(station.nr))
                        visited = Store.shared.strings(Store.visited)
                    } label: {
                        HStack(spacing: 10) {
                            Image(systemName: visited.contains(station.nr) ? "checkmark.circle.fill" : "circle").font(.title3).foregroundStyle(Color.wPrimary)
                            Text(station.nr).fontWeight(.semibold).foregroundStyle(Color.wPrimary).frame(width: 34, alignment: .leading)
                            Text(station.name).foregroundStyle(Color.wOnSurface).multilineTextAlignment(.leading)
                            Spacer(minLength: 0)
                        }
                        .contentShape(Rectangle())
                    }
                    .buttonStyle(.plain)
                    .accessibilityAddTraits(visited.contains(station.nr) ? .isSelected : [])
                    Button { nav.open(.map(.trail, focus: station.nr)) } label: { Image(systemName: "mappin.and.ellipse") }
                        .buttonStyle(.bordered)
                        .accessibilityLabel("Auf der Karte zeigen")
                }
            }
            Text("Die QR-Codes auf den Tafeln führen alle zur Startseite von Weyer; die App öffnet dafür diese Übersicht. " + Store.shared.places.note)
                .font(.footnote).foregroundStyle(Color.wMuted)
        }
    }
}

/// Dorftrödel: Standkarte und die Hinweise der Internetseite.
struct Market: View {
    @Environment(Nav.self) private var nav
    private let market = Store.shared.places.market

    var body: some View {
        let day = Day(market.date)
        Sheet {
            Text(market.title).font(.title2.weight(.semibold))
            Text([day?.text("EEEE, d. MMMM yyyy") ?? "", market.time].filter { !$0.isEmpty }.joined(separator: ", "))
            if let day, day < Day.today() {
                Text("Dieser Trödel ist vorbei. Die Karte zeigt die Stände von damals; die Karte für den nächsten Dorftrödel folgt, sobald sie veröffentlicht ist.")
                    .foregroundStyle(Color.wMuted)
            }
            Tile(icon: "map", title: "Standkarte", text: "\(market.stands.count) Stände im Ort") { nav.open(.map(.market, focus: nil)) }
            Tile(icon: "info.circle", title: "Hinweise für Gäste") { nav.link(P + "/dorftroedel/informationen-fuer-besucher") }
            Tile(icon: "storefront", title: "Hinweise für Aussteller:innen") { nav.link(P + "/dorftroedel/informationen-fuer-aussteller") }
        }
    }
}

/// Schalter für Mitteilungen über neue Meldungen.
struct PushToggle: View {
    @Environment(Nav.self) private var nav
    @State private var on = PushNews.on

    var body: some View {
        Toggle(isOn: Binding(get: { on }, set: { want in switched(want) })) {
            VStack(alignment: .leading, spacing: 2) {
                Text("Neue Meldungen als Mitteilung").font(.headline).foregroundStyle(Color.wOnSurface)
                Text("Erscheint auf weyer-eifel.de eine neue Meldung, zeigt Ihr Gerät sie an – auch wenn die App geschlossen ist.").font(.footnote).foregroundStyle(Color.wMuted)
            }
        }
        .padding(.vertical, 6)
    }

    private func switched(_ want: Bool) {
        on = want
        Task {
            if !want { await PushNews.disable() }
            else if !(await PushNews.enable()) {
                on = false
                nav.toast = "Ohne die Erlaubnis für Mitteilungen kann die App nichts anzeigen."
            }
        }
    }
}

/// Über die App: wer sie macht, was sie überträgt, unter welcher Lizenz sie steht.
struct About: View {
    @Environment(Nav.self) private var nav

    var body: some View {
        let store = Store.shared
        Sheet {
            HStack(spacing: 14) {
                Image("Wappen").resizable().scaledToFit().frame(height: 64).accessibilityHidden(true)
                VStack(alignment: .leading) {
                    Text("Weyer").font(.title2.weight(.semibold))
                    Text("Fassung \(Store.version)")
                }
            }
            Text("Diese App zeigt die Inhalte von weyer-eifel.de, der Internetseite des Eifelortes Weyer. Sie ist ein Entwurf zur Vorstellung im Ort; " +
                 "für die Inhalte sind die auf der Internetseite Genannten verantwortlich.")
            PushToggle()
            SectionTitle("Datenschutz")
            Text("Die App zeigt Meldungen, Termine und Seiten von weyer-eifel.de und speichert sie auf dem Gerät, damit sie auch ohne Netz lesbar sind. " +
                 "Es gibt kein Konto, keine Werbung und keine Auswertung der Nutzung. Inhalte fremder Dienste (Karten, Videos, Wetter) lädt die App nie von selbst; " +
                 "solche Verweise öffnet erst nach Rückfrage der Browser.\n\n" +
                 "Kamera: nur zum Lesen von QR-Codes, Bilder verlassen das Gerät nicht.\n" +
                 "Standort: nur auf Wunsch und nur solange die Karte offen ist; er wird nicht übertragen.\n" +
                 "Mitteilungen: für Termine und Abfuhrtage, an die erinnert werden soll (die Erinnerung entsteht auf dem Gerät), und – nur wenn oben eingeschaltet – für neue Meldungen. Dafür speichert api.eifel.cloud die Kennung, unter der Apple diesem Gerät Mitteilungen zustellt, sonst nichts; beim Ausschalten wird sie gelöscht.\n" +
                 "Alle Inhalte kommen über api.eifel.cloud, einen Dienst des Entwicklers dieser App, der sie laufend bei weyer-eifel.de und Abfall+ abholt und Bilder verkleinert; dabei erfährt dieser Dienst die Internetadresse des Geräts und welche Seite angefragt wird. Was dort noch fehlt, holt die App direkt von weyer-eifel.de.\n" +
                 "Kalender: Ein Termin wird erst nach Bestätigung im Fenster des Systems eingetragen; die App liest den Kalender nicht.")
            SectionTitle("Karte")
            Text("Kartendaten © OpenStreetMap-Mitwirkende, Open Database License (ODbL), Stand \(Day(store.map.date)?.text("d. MMMM yyyy") ?? store.map.date). " + store.places.note)
            Tile(icon: "globe", title: "openstreetmap.org/copyright") { nav.ask = "https://www.openstreetmap.org/copyright" }
            SectionTitle("Lizenz")
            Text("Freie Software unter der GNU Affero General Public License, Version 3 oder später (AGPL-3.0-or-later), ohne jede Gewährleistung. " +
                 "Zusätzliche Bedingung nach Abschnitt 7(b): Der folgende Urheberhinweis muss in jeder Fassung erhalten bleiben.")
            Text("Based on Weyer-Eifel App by Christoph Stoltz, kontakt@stoltz-it.de, https://www.stoltz-it.de").fontWeight(.semibold)
            Tile(icon: "globe", title: "Quelltext") { nav.ask = "https://dev.nw20.de/chrsto/weyer-eifel" }
            Tile(icon: "globe", title: "Text der Lizenz") { nav.ask = "https://www.gnu.org/licenses/agpl-3.0.de.html" }
            if !store.licenses.isEmpty {
                SectionTitle("Verwendete Bausteine")
                Text(store.licenses).font(.footnote)
            }
        }
    }
}
