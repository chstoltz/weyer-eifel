package de.weyer_eifel.app.ui

import android.Manifest
import android.content.ClipData
import android.content.ClipboardManager
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import de.weyer_eifel.app.BuildConfig
import de.weyer_eifel.app.work.Push
import de.weyer_eifel.app.work.Reminders
import de.weyer_eifel.app.work.Updater
import kotlinx.coroutines.launch

/**
 * Neue Fassung der App. `always` (unter „Über die App“): zeigt auch den Knopf zum Nachsehen;
 * sonst (über den Meldungen) erscheint die Karte nur, wenn es etwas zu installieren gibt.
 */
@Composable
fun UpdateCard(always: Boolean, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val release by Updater.available.collectAsState()
    val status by Updater.status.collectAsState()
    var note by remember { mutableStateOf("") }
    val found = release
    if (!always && found == null && status == null) return

    Card(modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = if (found != null) MaterialTheme.colorScheme.tertiaryContainer else MaterialTheme.colorScheme.surfaceContainer)) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (found != null) {
                Text("Neue Fassung ${found.name}", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                if (found.notes.isNotEmpty()) Text(found.notes.take(400), style = MaterialTheme.typography.bodyMedium)
            } else {
                Text("Aktualisierung", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                Text(note.ifEmpty { "Installiert ist die Fassung ${BuildConfig.VERSION_NAME}. Die App sieht einmal am Tag bei GitHub nach einer neuen." }, style = MaterialTheme.typography.bodyMedium)
            }
            status?.let { s ->
                Text(s.text, style = MaterialTheme.typography.bodyMedium, color = if (s.error) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface)
                if (s.running) { val p = s.progress; if (p != null) LinearProgressIndicator(progress = { p }, modifier = Modifier.fillMaxWidth()) else LinearProgressIndicator(Modifier.fillMaxWidth()) }
            }
            val busy = status?.running == true
            if (found != null) Button(enabled = !busy, onClick = { scope.launch { Updater.install(context, found) } }) { Text("Laden und installieren") }
            else if (always) FilledTonalButton(enabled = !busy, onClick = {
                scope.launch {
                    note = "Sehe nach …"
                    note = try { if (Updater.check(context, force = true) == null) "Die App ist aktuell (Fassung ${BuildConfig.VERSION_NAME})." else "" } catch (e: Exception) { e.message ?: "GitHub ist gerade nicht erreichbar." }
                }
            }) { Text("Jetzt nachsehen") }
        }
    }
}

/** Mitteilungen über Neuigkeiten: Empfangsweg wählen. Vorbereitung – versendet wird noch nichts. */
@Composable
fun PushCard() {
    val context = LocalContext.current
    val endpoint by Push.endpoint.collectAsState()
    var current by remember { mutableStateOf(Push.current(context)) }
    val options = remember { Push.distributors(context) }
    var wanted by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(Unit) { Push.load(context) }

    fun register(pkg: String) {
        if (Push.register(context, pkg)) current = pkg else Toast.makeText(context, "Die Anmeldung hat nicht geklappt.", Toast.LENGTH_LONG).show()
    }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        val pkg = wanted
        wanted = null
        if (granted && pkg != null) register(pkg) else if (!granted) Toast.makeText(context, "Ohne die Erlaubnis für Mitteilungen kann die App nichts anzeigen.", Toast.LENGTH_LONG).show()
    }

    Card(Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Mitteilungen über Neuigkeiten", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            Text("In Vorbereitung: Sobald die Internetseite Neuigkeiten versendet, kommen sie hier an. Der Empfang läuft über eine Push-App wie Sunup oder ntfy" +
                (if (Push.VAPID.isNotEmpty()) " oder über die Google-Dienste des Geräts." else "; der Weg über die Google-Dienste folgt mit dem Versand."), style = MaterialTheme.typography.bodyMedium)
            val active = current
            if (active != null && endpoint.isNotEmpty()) {
                Text("Angemeldet über ${Push.label(context, active)}.", fontWeight = FontWeight.SemiBold)
                if (Push.VAPID.isEmpty()) OutlinedButton(onClick = {
                    context.getSystemService(ClipboardManager::class.java)?.setPrimaryClip(ClipData.newPlainText("Testadresse", endpoint))
                }) { Text("Testadresse kopieren") }
                OutlinedButton(onClick = { Push.unregister(context); current = null }) { Text("Abmelden") }
            } else if (options.isEmpty()) {
                Text("Auf diesem Gerät ist keine Push-App eingerichtet.", color = MaterialTheme.colorScheme.onSurfaceVariant)
            } else for (pkg in options) {
                FilledTonalButton(onClick = {
                    if (Reminders.allowed(context)) register(pkg) else { wanted = pkg; permission.launch(Manifest.permission.POST_NOTIFICATIONS) }
                }) { Text("Empfangen über ${Push.label(context, pkg)}") }
            }
        }
    }
}
