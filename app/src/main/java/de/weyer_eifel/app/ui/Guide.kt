package de.weyer_eifel.app.ui

import android.net.Uri
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Directions
import androidx.compose.material.icons.filled.Event
import androidx.compose.material.icons.filled.Hiking
import androidx.compose.material.icons.filled.Map
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import de.weyer_eifel.app.R
import de.weyer_eifel.app.data.Club
import de.weyer_eifel.app.data.Clubs
import de.weyer_eifel.app.data.GuideEntry
import de.weyer_eifel.app.data.Site
import de.weyer_eifel.app.data.Store

/** Ein Führer aus orte.json: Sehenswertes, Geschichte kompakt, Anreise und Parken, Bus. */
@Composable
fun GuideScreen(store: Store, key: String, nav: Nav) {
    val guide = store.places.guides[key]
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        if (guide == null) Text("Dieser Inhalt ist noch nicht verfügbar.")
        else {
            if (guide.text.isNotEmpty()) Text(guide.text, style = MaterialTheme.typography.bodyLarge)
            for (entry in guide.entries) EntryCard(store, entry, nav)
        }
        Spacer(Modifier.padding(4.dp))
    }
}

@Composable
private fun EntryCard(store: Store, entry: GuideEntry, nav: Nav) {
    val context = LocalContext.current
    val layer = Layer.of(entry.map)
    val other = store.places.guides[entry.guide]
    Card(Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            if (entry.year.isNotEmpty()) Text(entry.year, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.tertiary, fontWeight = FontWeight.SemiBold)
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (entry.picture == "wappen") {
                    Image(painterResource(R.drawable.ic_foreground), "Wappen von Weyer", Modifier.size(72.dp))
                    Spacer(Modifier.width(8.dp))
                }
                Column(Modifier.weight(1f)) {
                    Text(entry.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    if (entry.text.isNotEmpty()) Text(entry.text, style = MaterialTheme.typography.bodyMedium)
                }
            }
            if (layer != null || entry.lat != null || entry.link != null || entry.phone.isNotEmpty() || other != null) {
                Row(Modifier.horizontalScroll(rememberScrollState()).padding(top = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (layer != null) FilledTonalButton(onClick = { nav.open(Screen.Karte(layer, entry.title.takeIf { entry.lat != null })) }) {
                        Icon(Icons.Filled.Map, null); Spacer(Modifier.width(6.dp)); Text("Karte")
                    }
                    if (entry.lat != null && entry.lon != null) FilledTonalButton(onClick = { context.view("geo:${entry.lat},${entry.lon}?q=${entry.lat},${entry.lon}(${Uri.encode(entry.title)})") }) {
                        Icon(Icons.Filled.Directions, null); Spacer(Modifier.width(6.dp)); Text("Route")
                    }
                    if (entry.phone.isNotEmpty()) FilledTonalButton(onClick = { nav.link("tel:${entry.phone}") }) {
                        Icon(Icons.Filled.Call, null); Spacer(Modifier.width(6.dp)); Text("Anrufen")
                    }
                    if (entry.link != null) FilledTonalButton(onClick = { nav.link(entry.link) }) { Text(entry.linkText.ifEmpty { "Mehr lesen" }) }
                    if (other != null) FilledTonalButton(onClick = { nav.open(Screen.Guide(entry.guide)) }) { Text(other.title) }
                }
            }
        }
    }
}

/** Wanderwege rund um Weyer, aus OpenStreetMap; die Karte zeigt den Verlauf im Ausschnitt um den Ort. */
@Composable
fun Hikes(store: Store, nav: Nav) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Markierte Wege, die durch Weyer oder dicht daran vorbei führen. Antippen zeigt den Verlauf auf der Karte.", style = MaterialTheme.typography.bodyLarge)
        for (route in store.map.routes) Tile(Icons.Filled.Hiking, route.name, route.label) { nav.open(Screen.Karte(Layer.Hiking, route.name)) }
        Section("Mehr")
        Tile(Icons.Filled.Map, "Alle Wege auf der Karte", "Mit Parkplätzen") { nav.open(Screen.Karte(Layer.Hiking)) }
        Tile(Icons.AutoMirrored.Filled.MenuBook, "Beschreibungen der Internetseite", "Geschichtspfad, Kelten-Römer-Ritter und weitere") { nav.link("${Site.BASE}/index.php/tourismus/wanderwege") }
        Text("Wege und Längen aus OpenStreetMap (© OpenStreetMap-Mitwirkende); Gehzeit gerechnet mit 4 km in der Stunde. Die Karte reicht etwa 1,3 km um den Ort, längere Wege sind dort nur zum Teil zu sehen.",
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.padding(4.dp))
    }
}

/** Vereine aus Weyer mit Bild; führt zur Seite des Vereins und, wo die Terminliste eine passende Art kennt, zu dessen Terminen. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ClubList(store: Store, nav: Nav) {
    var reload by remember { mutableIntStateOf(0) }
    val loaded by rememberLoaded(store, Site.CLUBS, reload) { Clubs.parse(it) }
    when (val state = loaded) {
        Load.Busy -> Busy()
        is Load.Failed -> Failed(state.message) { reload++ }
        is Load.Ready -> PullToRefreshBox(isRefreshing = state.refreshing && reload > 0, onRefresh = { reload++ }, modifier = Modifier.fillMaxSize()) {
            LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 16.dp)) {
                if (state.offline) item { OfflineNote(state.time) }
                items(state.value, key = { it.link }) { club -> ClubRow(club, { nav.link(club.link) }) { nav.category = club.category; nav.home(Tab.Dates) } }
            }
        }
    }
}

@Composable
private fun ClubRow(club: Club, onOpen: () -> Unit, onDates: () -> Unit) {
    Card(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 5.dp).clip(RoundedCornerShape(16.dp)).clickable(onClick = onOpen), shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)) {
        Row(Modifier.padding(start = 12.dp, top = 10.dp, bottom = 10.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            if (club.picture != null) AsyncImage(Site.image(club.picture), null, Modifier.size(56.dp).clip(RoundedCornerShape(10.dp)), contentScale = ContentScale.Crop)
            else Spacer(Modifier.size(56.dp))
            Spacer(Modifier.width(14.dp))
            Text(club.title, Modifier.weight(1f), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            if (club.category.isNotEmpty()) IconButton(onClick = onDates) { Icon(Icons.Filled.Event, "Termine: ${club.category}", tint = MaterialTheme.colorScheme.primary) }
        }
    }
}
