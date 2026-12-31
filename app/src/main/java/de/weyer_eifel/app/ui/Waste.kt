package de.weyer_eifel.app.ui

import android.Manifest
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import de.weyer_eifel.app.data.Pickup
import de.weyer_eifel.app.data.Site
import de.weyer_eifel.app.data.Store
import de.weyer_eifel.app.data.Waste
import de.weyer_eifel.app.work.Reminders
import de.weyer_eifel.app.work.WasteReminder
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

private val monthName = DateTimeFormatter.ofPattern("MMMM yyyy", Locale.GERMANY)
private val weekday = DateTimeFormatter.ofPattern("EEE", Locale.GERMANY)

/** Farbe einer Abfallart, angelehnt an die Farben der Tonnen. */
private fun wasteColor(kind: String): Color {
    val k = kind.lowercase(Locale.GERMANY)
    return when {
        "bio" in k -> Color(0xFF8D5A2B)
        "papier" in k -> Color(0xFF1E6FD9)
        "leicht" in k || "gelb" in k -> Color(0xFFE0A800)
        "grün" in k -> Color(0xFF2E7D32)
        "weihnacht" in k -> Color(0xFF1B5E20)
        "rest" in k -> Color(0xFF546E7A)
        else -> Color(0xFF6A4FB3)
    }
}

@Composable
private fun Dot(kind: String) = Box(Modifier.size(12.dp).background(wasteColor(kind), CircleShape))

/** Abfallkalender: die nächsten Abfuhrtermine in Weyer; Abfallarten, die man nicht braucht, lassen sich ausblenden. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun Pickups(store: Store) {
    var reload by remember { mutableIntStateOf(0) }
    val loaded by rememberLoaded(store, Site.WASTE, reload) { Waste.parse(it) }
    var hidden by remember { mutableStateOf(store.strings(Store.WASTE_HIDDEN)) }
    val context = LocalContext.current
    var remind by remember { mutableStateOf(store.flag(Store.WASTE_REMIND)) }
    fun switch(on: Boolean) {
        store.flag(Store.WASTE_REMIND, on)
        WasteReminder.set(context, on)
        remind = on
    }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) switch(true) else Toast.makeText(context, "Ohne die Erlaubnis für Mitteilungen kann die App nicht erinnern.", Toast.LENGTH_LONG).show()
    }

    when (val state = loaded) {
        Load.Busy -> Busy()
        is Load.Failed -> Failed("Die Abfuhrtermine sind gerade nicht erreichbar. Bitte die Verbindung prüfen.") { reload++ }
        is Load.Ready -> {
            val today = LocalDate.now(ZoneId.of("Europe/Berlin"))
            val kinds = Waste.kinds(state.value)
            val shown = Waste.coming(state.value, today, hidden)
            PullToRefreshBox(isRefreshing = state.refreshing && reload > 0, onRefresh = { reload++ }, modifier = Modifier.fillMaxSize()) {
                LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 16.dp)) {
                    if (state.offline) item { OfflineNote(state.time) }
                    if (kinds.size > 1) {
                        item {
                            Text("Antippen blendet eine Abfallart aus oder wieder ein.", Modifier.padding(start = 20.dp, end = 20.dp, top = 10.dp),
                                style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        item {
                            Row(Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                for (kind in kinds) {
                                    val on = kind !in hidden
                                    FilterChip(on, { store.toggle(Store.WASTE_HIDDEN, kind, on); hidden = store.strings(Store.WASTE_HIDDEN) }, { Text(kind) }, leadingIcon = { Dot(kind) })
                                }
                            }
                        }
                    }
                    item {
                        Row(Modifier.fillMaxWidth().padding(start = 20.dp, end = 16.dp, top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text("Am Vorabend erinnern", style = MaterialTheme.typography.titleMedium)
                                Text("Mitteilung gegen 18 Uhr, nur für die eingeblendeten Abfallarten", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Switch(remind, { on -> if (on && !Reminders.allowed(context)) permission.launch(Manifest.permission.POST_NOTIFICATIONS) else switch(on) })
                        }
                    }
                    if (shown.isEmpty()) item { Text("Zurzeit sind keine Abfuhrtermine eingetragen.", Modifier.padding(24.dp)) }
                    for ((month, list) in shown.groupBy { YearMonth.from(it.day) }) {
                        item(key = month.toString()) {
                            Text(month.format(monthName), Modifier.padding(start = 20.dp, top = 16.dp, bottom = 4.dp), style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.SemiBold)
                        }
                        items(list, key = { "a" + it.day }) { pickup -> PickupRow(pickup, Waste.soon(pickup.day, today)) }
                    }
                    item {
                        Text("Termine für Weyer aus dem Abfallkalender des Kreises (Abfall+), einmal am Tag abgeglichen. Angaben ohne Gewähr.",
                            Modifier.padding(horizontal = 20.dp, vertical = 12.dp), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }
}

@Composable
private fun PickupRow(pickup: Pickup, soon: String) {
    Card(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 5.dp), shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)) {
        Row(Modifier.padding(horizontal = 14.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.width(46.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(pickup.day.format(weekday).trimEnd('.'), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.tertiary)
                Text(pickup.day.dayOfMonth.toString(), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold)
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                for (kind in pickup.kinds) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Dot(kind)
                        Spacer(Modifier.width(8.dp))
                        Text(kind, style = MaterialTheme.typography.titleMedium)
                    }
                }
            }
            if (soon.isNotEmpty()) Text(soon, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.tertiary, fontWeight = FontWeight.SemiBold)
        }
    }
}
