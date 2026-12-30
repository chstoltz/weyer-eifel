package de.weyer_eifel.app.ui

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import de.weyer_eifel.app.data.Store
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Zustand eines Abrufs von der Internetseite. */
sealed interface Load<out T> {
    data object Busy : Load<Nothing>
    /** `offline`: Die Seite war nicht erreichbar, gezeigt wird der gespeicherte Stand von `time`. */
    data class Ready<T>(val value: T, val time: Long, val refreshing: Boolean, val offline: Boolean) : Load<T>
    data class Failed(val message: String) : Load<Nothing>
}

private const val FRESH = 10 * 60_000L

/** Zeigt sofort den gespeicherten Stand und holt danach den aktuellen; `reload` > 0 erzwingt den Abruf. */
@Composable
fun <T> rememberLoaded(store: Store, url: String, reload: Int, parse: (String) -> T): State<Load<T>> = produceState<Load<T>>(Load.Busy, url, reload) {
    val old = store.cached(url)?.let { c -> runCatching { withContext(Dispatchers.Default) { parse(c.text) } }.getOrNull()?.let { Load.Ready(it, c.time, true, false) } }
    if (old != null) {
        if (reload == 0 && System.currentTimeMillis() - old.time < FRESH) { value = old.copy(refreshing = false); return@produceState }
        value = old
    } else value = Load.Busy
    try {
        val fresh = store.fresh(url)
        value = Load.Ready(withContext(Dispatchers.Default) { parse(fresh.text) }, fresh.time, false, false)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        value = old?.copy(refreshing = false, offline = true) ?: Load.Failed("Die Internetseite von Weyer ist gerade nicht erreichbar. Bitte die Verbindung prüfen.")
    }
}

private val zone: ZoneId = ZoneId.of("Europe/Berlin")
fun dateTime(millis: Long): String = Instant.ofEpochMilli(millis).atZone(zone).format(DateTimeFormatter.ofPattern("d. MMMM, H:mm 'Uhr'", Locale.GERMANY))
fun date(instant: Instant): String = instant.atZone(zone).format(DateTimeFormatter.ofPattern("d. MMMM yyyy", Locale.GERMANY))

@Composable
fun Busy() = Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }

@Composable
fun Failed(message: String, onRetry: () -> Unit) = Column(Modifier.fillMaxSize().padding(32.dp), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
    Icon(Icons.Filled.CloudOff, null, Modifier.size(48.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
    Spacer(Modifier.size(12.dp))
    Text(message, textAlign = TextAlign.Center)
    Spacer(Modifier.size(16.dp))
    Button(onClick = onRetry) { Text("Erneut versuchen") }
}

/** Hinweis über einer Liste, wenn nur der gespeicherte Stand gezeigt werden kann. */
@Composable
fun OfflineNote(time: Long) = Surface(color = MaterialTheme.colorScheme.secondaryContainer, modifier = Modifier.fillMaxWidth()) {
    Row(Modifier.padding(horizontal = 16.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(Icons.Filled.CloudOff, null, Modifier.size(18.dp))
        Spacer(Modifier.width(8.dp))
        Text("Keine Verbindung – Stand vom ${dateTime(time)}", style = MaterialTheme.typography.bodySmall)
    }
}

/** Zeile mit Symbol, Titel und Erklärung, wie sie Entdecken und Service verwenden. */
@Composable
fun Tile(icon: ImageVector, title: String, text: String = "", tint: Color = MaterialTheme.colorScheme.primary, onClick: () -> Unit) {
    Card(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).clickable(onClick = onClick), shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)) {
        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(44.dp).clip(CircleShape), contentAlignment = Alignment.Center) {
                Surface(color = tint.copy(alpha = 0.14f), modifier = Modifier.fillMaxSize()) {}
                Icon(icon, null, tint = tint)
            }
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                if (text.isNotEmpty()) Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
fun Section(title: String) = Text(title, Modifier.padding(start = 4.dp, top = 12.dp, bottom = 2.dp), style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.SemiBold)

/** Etwas außerhalb der App öffnen (Browser, Telefon, Karten-App); sagt Bescheid, wenn keine passende App da ist. */
fun Context.view(uri: String, action: String = Intent.ACTION_VIEW) {
    try { startActivity(Intent(action, Uri.parse(uri)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) } catch (_: ActivityNotFoundException) {
        Toast.makeText(this, "Dafür ist keine passende App eingerichtet.", Toast.LENGTH_LONG).show()
    }
}

fun Context.share(text: String) {
    try { startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text), null).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) } catch (_: ActivityNotFoundException) { }
}
