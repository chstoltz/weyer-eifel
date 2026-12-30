package de.weyer_eifel.app.work

import android.content.Context
import android.util.Log
import de.weyer_eifel.app.data.Site
import kotlinx.coroutines.flow.MutableStateFlow
import org.json.JSONObject
import org.unifiedpush.android.connector.FailedReason
import org.unifiedpush.android.connector.PushService
import org.unifiedpush.android.connector.UnifiedPush
import org.unifiedpush.android.connector.data.PushEndpoint
import org.unifiedpush.android.connector.data.PushMessage

/** Eine empfangene Mitteilung: Überschrift, Text und optional eine Seite von weyer-eifel.de. */
data class PushNote(val title: String, val body: String, val url: String?)

/**
 * Mitteilungen über Neuigkeiten – vorbereitet. Empfangen wird über eine UnifiedPush-App (z. B. Sunup oder ntfy) oder,
 * auf Wunsch, über die Google-Dienste des Geräts. Noch versendet niemand: Dazu braucht es eine Stelle bei der Internetseite,
 * die [VAPID] (öffentlicher Schlüssel des Versenders) und [SERVER] (Meldeadresse) liefert. Solange beide leer sind,
 * lässt sich der Empfang nur mit einer UnifiedPush-App und der angezeigten Testadresse ausprobieren.
 */
object Push {
    /** Öffentlicher VAPID-Schlüssel des künftigen Versenders; Voraussetzung für Google und für Sunup. */
    const val VAPID = ""
    /** Adresse, der die App ihre Empfangsadresse meldet, sobald es sie gibt. */
    const val SERVER = ""
    private const val ENDPOINT = "push-adresse"

    /** Empfangsadresse dieses Geräts; leer, solange nicht angemeldet. */
    val endpoint = MutableStateFlow("")

    private fun prefs(c: Context) = c.getSharedPreferences("weyer", Context.MODE_PRIVATE)
    fun load(c: Context) { endpoint.value = prefs(c).getString(ENDPOINT, "").orEmpty() }
    internal fun save(c: Context, url: String) { prefs(c).edit().putString(ENDPOINT, url).apply(); endpoint.value = url }

    /** Mögliche Wege: installierte UnifiedPush-Apps; der eingebaute Weg über Google (eigener Paketname) nur mit VAPID-Schlüssel. */
    fun distributors(c: Context): List<String> = options(c.packageName, runCatching { UnifiedPush.getDistributors(c) }.getOrDefault(emptyList()), VAPID)
    fun options(own: String, all: List<String>, vapid: String): List<String> = all.filter { it != own || vapid.isNotEmpty() }.distinct()

    fun current(c: Context): String? = runCatching { UnifiedPush.getSavedDistributor(c) }.getOrNull()

    fun label(c: Context, pkg: String): String = if (pkg == c.packageName) "Google-Dienste" else
        runCatching { c.packageManager.getApplicationLabel(c.packageManager.getApplicationInfo(pkg, 0)).toString() }.getOrDefault(pkg)

    fun register(c: Context, distributor: String): Boolean = try {
        UnifiedPush.saveDistributor(c, distributor)
        UnifiedPush.register(c, messageForDistributor = "Neuigkeiten aus Weyer", vapid = VAPID.ifEmpty { null })
        true
    } catch (e: Exception) {
        Log.w("Weyer", "Push-Anmeldung nicht möglich: ${e.message}")
        false
    }

    fun unregister(c: Context) {
        runCatching { UnifiedPush.unregister(c) }
        save(c, "")
    }

    /** Inhalt einer Mitteilung: JSON mit title, body und url. Verweise außerhalb von weyer-eifel.de fallen weg. */
    fun parse(content: String): PushNote? = runCatching {
        val o = JSONObject(content)
        val title = o.optString("title").trim().take(120)
        if (title.isEmpty()) return null
        PushNote(title, o.optString("body").trim().take(600), o.optString("url").takeIf { Site.isOwn(it) }?.let { Site.secure(it) })
    }.getOrNull()
}

class PushReceiver : PushService() {
    override fun onNewEndpoint(endpoint: PushEndpoint, instance: String) {
        Push.save(this, endpoint.url)                    // Meldung an Push.SERVER folgt, sobald es den Versender gibt
    }

    override fun onMessage(message: PushMessage, instance: String) {
        // Mit Versender zählt nur, was für dieses Gerät verschlüsselt war; ohne ihn (Test) auch Klartext
        if (Push.VAPID.isNotEmpty() && !message.decrypted) return
        val note = Push.parse(String(message.content, Charsets.UTF_8)) ?: return
        Reminders.show(this, "push-" + note.title.hashCode(), note.title, note.body, note.url, "neuigkeiten", "Neuigkeiten")
    }

    override fun onRegistrationFailed(reason: FailedReason, instance: String) {
        Log.w("Weyer", "Push-Anmeldung abgelehnt: $reason")
        Push.save(this, "")
    }

    override fun onUnregistered(instance: String) {
        Push.save(this, "")
    }
}
