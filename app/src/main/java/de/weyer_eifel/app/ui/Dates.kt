package de.weyer_eifel.app.ui

import android.Manifest
import android.content.Context
import android.content.Intent
import android.provider.CalendarContract
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.NotificationsNone
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.ViewList
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import de.weyer_eifel.app.data.Event
import de.weyer_eifel.app.data.Events
import de.weyer_eifel.app.data.Site
import de.weyer_eifel.app.data.Store
import de.weyer_eifel.app.work.Reminders
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

private val monthName = DateTimeFormatter.ofPattern("MMMM yyyy", Locale.GERMANY)
private val weekday = DateTimeFormatter.ofPattern("EEE", Locale.GERMANY)

/** Termine: Veranstaltungskalender der Internetseite, nach Art filterbar, mit Erinnerung und Übernahme in den Kalender. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun Dates(store: Store, nav: Nav) {
    val context = LocalContext.current
    var reload by remember { mutableIntStateOf(0) }
    val loaded by rememberLoaded(store, Site.EVENTS, reload) { Events.parse(it) }
    var query by rememberSaveable { mutableStateOf("") }
    var grid by rememberSaveable { mutableStateOf(false) }
    var month by remember { mutableStateOf(YearMonth.now(ZoneId.of("Europe/Berlin"))) }
    var day by remember { mutableStateOf<LocalDate?>(null) }
    var open by remember { mutableStateOf<Event?>(null) }
    var reminded by remember { mutableStateOf(store.strings(Store.REMIND)) }
    var pending by remember { mutableStateOf<Event?>(null) }

    fun remind(event: Event, on: Boolean) {
        if (on && !Reminders.schedule(context, event)) return
        if (!on) Reminders.cancel(context, event.id)
        store.toggle(Store.REMIND, event.id, on)
        reminded = store.strings(Store.REMIND)
        Toast.makeText(context, if (on) "Erinnerung am Vortag um 18 Uhr" else "Erinnerung entfernt", Toast.LENGTH_SHORT).show()
    }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        val event = pending
        pending = null
        if (granted && event != null) remind(event, true)
        else if (!granted) Toast.makeText(context, "Ohne die Erlaubnis für Mitteilungen kann die App nicht erinnern.", Toast.LENGTH_LONG).show()
    }
    fun toggle(event: Event) {
        val on = event.id !in reminded
        if (on && !Reminders.allowed(context)) { pending = event; permission.launch(Manifest.permission.POST_NOTIFICATIONS) } else remind(event, on)
    }

    when (val state = loaded) {
        Load.Busy -> Busy()
        is Load.Failed -> Failed(state.message) { reload++ }
        is Load.Ready -> {
            val today = LocalDate.now(ZoneId.of("Europe/Berlin"))
            val coming = state.value.filter { !it.day.isBefore(today) }
            val categories = coming.map { it.category }.filter { it.isNotEmpty() }.distinct().sorted()
            val category = nav.category.takeIf { it in categories }.orEmpty()
            val matching = coming.filter { (category.isEmpty() || it.category == category) && Events.matches(it, query) }
            val shown = if (!grid) matching else matching.filter { if (day != null) it.day == day else YearMonth.from(it.day) == month }
            PullToRefreshBox(isRefreshing = state.refreshing && reload > 0, onRefresh = { reload++ }, modifier = Modifier.fillMaxSize()) {
                LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 16.dp)) {
                    if (state.offline) item { OfflineNote(state.time) }
                    item {
                        Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 8.dp, top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                            OutlinedTextField(query, { query = it }, Modifier.weight(1f), singleLine = true, placeholder = { Text("Termine durchsuchen") },
                                leadingIcon = { Icon(Icons.Filled.Search, null) }, shape = RoundedCornerShape(16.dp))
                            IconButton(onClick = { grid = !grid; day = null }) {
                                Icon(if (grid) Icons.AutoMirrored.Filled.ViewList else Icons.Filled.CalendarMonth, if (grid) "Als Liste zeigen" else "Als Monat zeigen")
                            }
                        }
                    }
                    if (categories.size > 1) item {
                        Row(Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilterChip(category.isEmpty(), { nav.category = "" }, { Text("Alle") })
                            for (c in categories) FilterChip(category == c, { nav.category = if (category == c) "" else c }, { Text(c) })
                        }
                    }
                    if (grid) item {
                        MonthGrid(month, matching.map { it.day }.toSet(), day, today, { month = it; day = null }) { day = if (day == it) null else it }
                    }
                    if (shown.isEmpty()) item {
                        Text(if (coming.isEmpty()) "Zurzeit sind keine Termine eingetragen." else if (grid) "Keine Termine in dieser Auswahl." else "Keine passenden Termine.", Modifier.padding(24.dp))
                    }
                    for ((month, list) in shown.groupBy { YearMonth.from(it.day) }) {
                        item(key = month.toString()) {
                            Text(month.format(monthName), Modifier.padding(start = 20.dp, top = 16.dp, bottom = 4.dp), style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.SemiBold)
                        }
                        items(list, key = { "t" + it.id + it.day }) { event -> EventRow(event, event.id in reminded, { open = event }, { toggle(event) }) }
                    }
                }
            }
        }
    }

    open?.let { event ->
        ModalBottomSheet(onDismissRequest = { open = null }) {
            Column(Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(bottom = 24.dp).navigationBarsPadding(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(event.title, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold)
                Text(Reminders.text(event), style = MaterialTheme.typography.bodyLarge)
                if (event.address.isNotEmpty()) Text(event.address, color = MaterialTheme.colorScheme.onSurfaceVariant)
                if (event.category.isNotEmpty()) Text(event.category, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilledTonalButton(onClick = { calendar(context, event) }) { Icon(Icons.Filled.CalendarMonth, null); Spacer(Modifier.width(6.dp)); Text("In den Kalender") }
                    FilledTonalButton(onClick = { toggle(event) }) {
                        Icon(if (event.id in reminded) Icons.Filled.Notifications else Icons.Filled.NotificationsNone, null); Spacer(Modifier.width(6.dp))
                        Text(if (event.id in reminded) "Erinnerung an" else "Erinnern")
                    }
                }
                if (event.link != null) FilledTonalButton(onClick = { open = null; nav.open(Screen.Reader(event.link)) }) {
                    Icon(Icons.AutoMirrored.Filled.OpenInNew, null); Spacer(Modifier.width(6.dp)); Text("Einzelheiten ansehen")
                }
                val picture = event.image ?: event.thumb
                if (picture != null) AsyncImage(Site.image(picture), "Plakat", Modifier.fillMaxWidth().heightIn(max = 520.dp).clip(RoundedCornerShape(12.dp)).clickable { open = null; nav.open(Screen.Picture(picture)) },
                    contentScale = ContentScale.Fit)
            }
        }
    }
}

/** Ein Monat als Raster; Tage mit Terminen sind hinterlegt, Antippen wählt den Tag. */
@Composable
private fun MonthGrid(month: YearMonth, marked: Set<LocalDate>, selected: LocalDate?, today: LocalDate, onMonth: (YearMonth) -> Unit, onDay: (LocalDate) -> Unit) {
    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = { onMonth(month.minusMonths(1)) }, enabled = month > YearMonth.from(today)) { Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, "Monat zurück") }
            Text(month.format(monthName), Modifier.weight(1f), textAlign = TextAlign.Center, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            IconButton(onClick = { onMonth(month.plusMonths(1)) }) { Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, "Monat vor") }
        }
        Row(Modifier.fillMaxWidth()) {
            for (name in listOf("Mo", "Di", "Mi", "Do", "Fr", "Sa", "So")) Text(name, Modifier.weight(1f), textAlign = TextAlign.Center, style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        val lead = month.atDay(1).dayOfWeek.value - 1
        for (week in 0 until (lead + month.lengthOfMonth() + 6) / 7) Row(Modifier.fillMaxWidth()) {
            for (column in 0..6) {
                val number = week * 7 + column - lead + 1
                if (number < 1 || number > month.lengthOfMonth()) Spacer(Modifier.weight(1f))
                else {
                    val date = month.atDay(number)
                    val on = date in marked
                    val color = when { date == selected -> MaterialTheme.colorScheme.primary; on -> MaterialTheme.colorScheme.primaryContainer; else -> Color.Transparent }
                    Box(Modifier.weight(1f).padding(2.dp).clip(RoundedCornerShape(10.dp)).background(color).clickable(enabled = on) { onDay(date) }.padding(vertical = 8.dp), contentAlignment = Alignment.Center) {
                        Text(number.toString(), fontWeight = if (on) FontWeight.SemiBold else FontWeight.Normal,
                            color = when { date == selected -> MaterialTheme.colorScheme.onPrimary; on -> MaterialTheme.colorScheme.onPrimaryContainer; date.isBefore(today) -> MaterialTheme.colorScheme.outline; else -> MaterialTheme.colorScheme.onSurface })
                    }
                }
            }
        }
    }
}

@Composable
private fun EventRow(event: Event, reminded: Boolean, onClick: () -> Unit, onRemind: () -> Unit) {
    Card(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 5.dp).clip(RoundedCornerShape(16.dp)).clickable(onClick = onClick), shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)) {
        Row(Modifier.padding(start = 14.dp, top = 10.dp, bottom = 10.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.width(46.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(event.day.format(weekday).trimEnd('.'), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.tertiary)
                Text(event.day.dayOfMonth.toString(), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold)
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(event.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                val line = listOfNotNull(event.time?.format(DateTimeFormatter.ofPattern("H:mm"))?.let { "$it Uhr" }, event.venue.ifEmpty { null }).joinToString(" · ")
                if (line.isNotEmpty()) Text(line, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            IconButton(onClick = onRemind) {
                Icon(if (reminded) Icons.Filled.Notifications else Icons.Filled.NotificationsNone, if (reminded) "Erinnerung entfernen" else "Erinnern",
                    tint = if (reminded) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

/** Termin an die Kalender-App des Geräts übergeben; gespeichert wird erst dort. */
private fun calendar(context: Context, event: Event) {
    val zone = ZoneId.of("Europe/Berlin")
    val start = (event.time ?: event.day.atStartOfDay()).atZone(zone).toInstant().toEpochMilli()
    val end = when {
        event.end != null -> event.end.atZone(zone).toInstant().toEpochMilli()
        event.time != null -> start + 2 * 3_600_000L
        else -> event.day.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli()
    }
    val intent = Intent(Intent.ACTION_INSERT, CalendarContract.Events.CONTENT_URI)
        .putExtra(CalendarContract.Events.TITLE, event.title)
        .putExtra(CalendarContract.Events.EVENT_LOCATION, listOf(event.venue, event.address).filter { it.isNotEmpty() }.joinToString(", "))
        .putExtra(CalendarContract.Events.DESCRIPTION, event.link.orEmpty())
        .putExtra(CalendarContract.EXTRA_EVENT_BEGIN_TIME, start)
        .putExtra(CalendarContract.EXTRA_EVENT_END_TIME, end)
        .putExtra(CalendarContract.EXTRA_EVENT_ALL_DAY, event.time == null)
    try { context.startActivity(intent) } catch (_: Exception) { Toast.makeText(context, "Auf diesem Gerät ist keine Kalender-App eingerichtet.", Toast.LENGTH_LONG).show() }
}
