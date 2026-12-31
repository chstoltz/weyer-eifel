package de.weyer_eifel.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.DirectionsWalk
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.Chair
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.DirectionsBus
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.HistoryEdu
import androidx.compose.material.icons.filled.Hiking
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Landscape
import androidx.compose.material.icons.filled.Mail
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.MeetingRoom
import androidx.compose.material.icons.filled.Place
import androidx.compose.material.icons.filled.Policy
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Recycling
import androidx.compose.material.icons.filled.SportsSoccer
import androidx.compose.material.icons.filled.Store
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material.icons.filled.Timeline
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import de.weyer_eifel.app.BuildConfig
import de.weyer_eifel.app.data.Guide
import de.weyer_eifel.app.data.Menu
import de.weyer_eifel.app.data.MenuItem
import de.weyer_eifel.app.data.Site
import de.weyer_eifel.app.data.Store as Data
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

private const val P = "${Site.BASE}/index.php"
private const val TOUR = "https://www.outdooractive.com/de/r/352097914"

@Composable
private fun Page(content: @Composable () -> Unit) = Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 8.dp),
    verticalArrangement = Arrangement.spacedBy(8.dp)) { content(); Spacer(Modifier.padding(4.dp)) }

/** Entdecken: was Gäste und Einwohner:innen im Ort finden, dazu alle Bereiche der Internetseite. */
@Composable
fun Discover(store: Data, nav: Nav) {
    val menu by rememberLoaded(store, Site.MENU, 0) { Menu.parse(it) }
    val items = (menu as? Load.Ready)?.value?.ifEmpty { null } ?: Menu.fallback
    Page {
        Section("Unterwegs in Weyer")
        Tile(Icons.Filled.HistoryEdu, "Geschichtspfad", "Rundweg zu den Tafeln der Ortsgeschichte, mit Karte") { nav.open(Screen.Trail) }
        Tile(Icons.Filled.Chair, "Bänke und Rastplätze", "Karte der Plätze zum Ausruhen rund um den Ort") { nav.open(Screen.Karte(Layer.Rest)) }
        Tile(Icons.Filled.Storefront, "Dorftrödel", "Standkarte und Hinweise für Gäste und Aussteller:innen") { nav.open(Screen.Market) }
        Tile(Icons.Filled.Hiking, "Wanderwege", "${store.map.routes.size} markierte Wege mit Länge und Karte") { nav.open(Screen.Hikes) }
        GuideTile(store, nav, Guide.SIGHTS, Icons.Filled.Landscape, "Kakushöhle, Brehberg, Kirche und mehr")
        GuideTile(store, nav, Guide.HISTORY, Icons.Filled.Timeline, "Zeittafel und Wappen")
        GuideTile(store, nav, Guide.ARRIVAL, Icons.Filled.DirectionsCar, "Auto, Bus, Parkplätze, Übernachten")
        Section("Mehr über Weyer")
        for (item in items.filter { !it.url.endsWith("/termine") && !it.url.endsWith("/kontakt") }) {
            Tile(Icons.AutoMirrored.Filled.MenuBook, item.title) { if (item.children.isEmpty()) nav.link(item.url) else nav.open(Screen.Section(item.title, listOf(item.copy(title = "Übersicht", children = emptyList())) + item.children)) }
        }
    }
}

/** Kachel zu einem Führer; fehlt er (alter Stand der Orte), fehlt auch die Kachel. */
@Composable
private fun GuideTile(store: Data, nav: Nav, key: String, icon: ImageVector, text: String) {
    val guide = store.places.guides[key] ?: return
    Tile(icon, guide.title, text) { nav.open(Screen.Guide(key)) }
}

/** Unterseiten eines Bereichs der Internetseite. */
@Composable
fun SectionList(section: Screen.Section, nav: Nav) = Page {
    for (item in section.items) {
        Tile(Icons.AutoMirrored.Filled.MenuBook, item.title) { if (item.children.isEmpty()) nav.link(item.url) else nav.open(Screen.Section(item.title, listOf(item.copy(title = "Übersicht", children = emptyList())) + item.children)) }
    }
}

/** Service: das Praktische für den Alltag im Ort. */
@Composable
fun Service(store: Data, nav: Nav) {
    Page {
        Section("Alltag")
        Tile(Icons.Filled.DeleteSweep, "Abfallkalender", "Die nächsten Abfuhrtermine in Weyer") { nav.open(Screen.Pickups) }
        Tile(Icons.Filled.Recycling, "Abfallentsorgung", "Hinweise der Internetseite") { nav.link("$P/aktuelles/abfallentsorgung") }
        if (Guide.BUS in store.places.guides) Tile(Icons.Filled.DirectionsBus, "Bus", "Linien, Rufbus bestellen, Haltestellen") { nav.open(Screen.Guide(Guide.BUS)) }
        else Tile(Icons.Filled.DirectionsBus, "Busfahrplan", "Linien und TaxiBusPlus") { nav.link("$P/aktuelles/busfahrplan") }
        Tile(Icons.Filled.Cloud, "Wetterstationen", "Messwerte aus Weyer") { nav.link("$P/aktuelles/wetterstationen-in-weyer") }
        Tile(Icons.Filled.SportsSoccer, "Fußball", "Ergebnisse und Tabelle") { nav.link("$P/aktuelles/fussball-ergebnisse") }
        Section("Im Ort")
        Tile(Icons.Filled.MeetingRoom, "Bürgerhaus", "Ausstattung und Vermietung") { nav.link("$P/ort/das-buergerhaus") }
        Tile(Icons.Filled.Groups, "Vereine", "Vereine aus Weyer und ihre Termine") { nav.open(Screen.Clubs) }
        Tile(Icons.Filled.Store, "Firmen", "Betriebe aus Weyer") { nav.link("$P/ort/firmen-aus-weyer") }
        Tile(Icons.Filled.Mail, "Kontakt", "Ansprechpersonen im Ort") { nav.link("$P/kontakt") }
        Section("Weyer im Netz")
        Tile(Icons.Filled.Public, "WhatsApp-Kanal") { nav.link("https://www.whatsapp.com/channel/0029VafNCiy77qVSOiqTfo0G") }
        Tile(Icons.Filled.Public, "Facebook") { nav.link("https://www.facebook.com/WeyerEifel") }
        Tile(Icons.Filled.Public, "Instagram") { nav.link("https://www.instagram.com/weyer_eifel/") }
        Tile(Icons.Filled.Public, "YouTube") { nav.link("https://www.youtube.com/@Weyer_Eifel") }
        Section("Rechtliches")
        Tile(Icons.Filled.AccountBalance, "Impressum der Internetseite") { nav.link("$P/impressum") }
        Tile(Icons.Filled.Policy, "Datenschutz der Internetseite") { nav.link("$P/datenschutz") }
        Tile(Icons.Filled.Info, "Über die App", "Fassung ${BuildConfig.VERSION_NAME}, Datenschutz, Lizenzen") { nav.open(Screen.About) }
    }
}

/** Geschichtspfad: Tafeln mit Lage, Abhaken des Besuchten, nächste Tafel über den Standort. */
@Composable
fun Trail(store: Data, nav: Nav) {
    val stations = store.places.stations
    var visited by remember { mutableStateOf(store.strings(Data.VISITED)) }
    Page {
        Text("Der Rundweg führt zu Tafeln, die von der langen Geschichte des Ortes erzählen. Start und Ziel ist die Pfarrkirche St. Cyriakus. " +
            "Der Weg ist nicht ausgeschildert – die Karte zeigt, wo die Tafeln stehen.", style = MaterialTheme.typography.bodyLarge)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilledTonalButton(onClick = { nav.open(Screen.Karte(Layer.Trail)) }) { Icon(Icons.Filled.Map, null); Spacer(Modifier.width(6.dp)); Text("Karte der Tafeln") }
            FilledTonalButton(onClick = { nav.link("$P/tourismus/wanderwege/weyerer-geschichtspfad") }) { Text("Bilder und Text") }
        }
        Tile(Icons.AutoMirrored.Filled.DirectionsWalk, "Wegführung bei Outdooractive", "Empfohlene Route mit GPX-Daten, öffnet den Browser") { nav.ask = TOUR }
        Section("${visited.size} von ${stations.size} Tafeln besucht")
        LinearProgressIndicator(progress = { if (stations.isEmpty()) 0f else visited.size / stations.size.toFloat() }, modifier = Modifier.fillMaxWidth())
        for (station in stations) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Checkbox(station.nr in visited, { on -> store.toggle(Data.VISITED, station.nr, on); visited = store.strings(Data.VISITED) })
                Text(station.nr, Modifier.width(40.dp), fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.primary)
                Text(station.name, Modifier.weight(1f))
                FilledTonalButton(onClick = { nav.open(Screen.Karte(Layer.Trail, station.nr)) }) { Icon(Icons.Filled.Place, "Auf der Karte zeigen") }
            }
        }
        Text("Die QR-Codes auf den Tafeln führen alle zur Startseite von Weyer; die App öffnet dafür diese Übersicht. " + store.places.note,
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** Dorftrödel: Standkarte und die Hinweise der Internetseite. */
@Composable
fun Market(store: Data, nav: Nav) {
    val market = store.places.market
    val day = runCatching { LocalDate.parse(market.date) }.getOrNull()
    val past = day != null && day.isBefore(LocalDate.now())
    Page {
        Text(market.title, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold)
        Text(listOfNotNull(day?.format(DateTimeFormatter.ofPattern("EEEE, d. MMMM yyyy", Locale.GERMANY)), market.time).joinToString(", "), style = MaterialTheme.typography.bodyLarge)
        if (past) Text("Dieser Trödel ist vorbei. Die Karte zeigt die Stände von damals; die Karte für den nächsten Dorftrödel folgt, sobald sie veröffentlicht ist.",
            color = MaterialTheme.colorScheme.onSurfaceVariant)
        Tile(Icons.Filled.Map, "Standkarte", "${market.stands.size} Stände im Ort") { nav.open(Screen.Karte(Layer.Market)) }
        Tile(Icons.Filled.Info, "Hinweise für Gäste") { nav.link("$P/dorftroedel/informationen-fuer-besucher") }
        Tile(Icons.Filled.Storefront, "Hinweise für Aussteller:innen") { nav.link("$P/dorftroedel/informationen-fuer-aussteller") }
    }
}

/** Über die App: wer sie macht, was sie überträgt, unter welcher Lizenz sie steht. */
@Composable
fun About(store: Data, nav: Nav) {
    val context = LocalContext.current
    val licenses = remember { runCatching { context.assets.open("lizenzen.txt").bufferedReader().use { it.readText() } }.getOrDefault("") }
    Page {
        Text("Weyer", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold)
        Text("Fassung ${BuildConfig.VERSION_NAME}")
        UpdateCard(always = true)
        PushCard()
        Text("Diese App zeigt die Inhalte von weyer-eifel.de, der Internetseite des Eifelortes Weyer. Sie ist ein Entwurf zur Vorstellung im Ort; " +
            "für die Inhalte sind die auf der Internetseite Genannten verantwortlich.")
        Section("Datenschutz")
        Text("Die App zeigt Meldungen, Termine und Seiten von weyer-eifel.de und speichert sie auf dem Gerät, damit sie auch ohne Netz lesbar sind. " +
            "Es gibt kein Konto, keine Werbung und keine Auswertung der Nutzung. Inhalte fremder Dienste (Karten, Videos, Wetter) lädt die App nie von selbst; " +
            "solche Verweise öffnet erst nach Rückfrage der Browser.\n\n" +
            "Kamera: nur zum Lesen von QR-Codes, Bilder verlassen das Gerät nicht.\n" +
            "Standort: nur auf Wunsch und nur solange die Karte offen ist; er wird nicht übertragen.\n" +
            "Mitteilungen: für Termine und Abfuhrtage, an die erinnert werden soll (die Erinnerung entsteht auf dem Gerät), und – nur nach Anmeldung oben – für neue Meldungen. Dafür speichert api.eifel.cloud die Empfangsadresse des Geräts beim gewählten Push-Weg (Google-Dienste oder Push-App), sonst nichts; mit „Abmelden“ wird sie gelöscht.\n" +
            "Alle Inhalte kommen über api.eifel.cloud, einen Dienst des Entwicklers dieser App, der sie laufend bei weyer-eifel.de und Abfall+ abholt und Bilder verkleinert; dabei erfährt dieser Dienst die Internetadresse des Geräts und welche Seite angefragt wird. Was dort noch fehlt, holt die App direkt von weyer-eifel.de.\n" +
            "Aktualisierung: Die App fragt einmal am Tag bei api.eifel.cloud nach einer neuen Fassung; geladen wird sie von GitHub (github.com), dabei erfährt GitHub die Internetadresse des Geräts.")
        Section("Karte")
        Text("Kartendaten © OpenStreetMap-Mitwirkende, Open Database License (ODbL), Stand ${runCatching { LocalDate.parse(store.map.date).format(DateTimeFormatter.ofPattern("d. MMMM yyyy", Locale.GERMANY)) }.getOrDefault(store.map.date)}. " + store.places.note)
        Tile(Icons.Filled.Public, "openstreetmap.org/copyright") { nav.ask = "https://www.openstreetmap.org/copyright" }
        Section("Lizenz")
        Text("Freie Software unter der GNU Affero General Public License, Version 3 oder später (AGPL-3.0-or-later), ohne jede Gewährleistung. " +
            "Zusätzliche Bedingung nach Abschnitt 7(b): Der folgende Urheberhinweis muss in jeder Fassung erhalten bleiben.")
        Text("Based on Weyer-Eifel App by Christoph Stoltz, kontakt@stoltz-it.de, https://www.stoltz-it.de", fontWeight = FontWeight.SemiBold)
        Tile(Icons.Filled.Public, "Quelltext") { nav.ask = "https://dev.nw20.de/chrsto/weyer-eifel" }
        Tile(Icons.Filled.Public, "Text der Lizenz") { nav.ask = "https://www.gnu.org/licenses/agpl-3.0.de.html" }
        if (licenses.isNotEmpty()) { Section("Verwendete Bausteine"); Text(licenses, style = MaterialTheme.typography.bodySmall) }
    }
}
