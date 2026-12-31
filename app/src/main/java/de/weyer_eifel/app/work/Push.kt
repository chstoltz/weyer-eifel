package de.weyer_eifel.app.work

import android.content.Context
import android.util.Log
import de.weyer_eifel.app.BuildConfig
import de.weyer_eifel.app.data.Site
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import org.unifiedpush.android.connector.FailedReason
import org.unifiedpush.android.connector.PushService
import org.unifiedpush.android.connector.UnifiedPush
import org.unifiedpush.android.connector.data.PushEndpoint
import org.unifiedpush.android.connector.data.PushMessage
import java.io.IOException
import java.util.concurrent.TimeUnit
import kotlin.concurrent.thread

/** Eine empfangene Mitteilung: Überschrift, Text und optional eine Seite von weyer-eifel.de. */
data class PushNote(val title: String, val body: String, val url: String?)

/** Was der Versender braucht, um diesem Gerät zu schreiben: Adresse und die beiden Schlüssel des Geräts (Web Push). */
data class PushTarget(val url: String, val key: String, val auth: String)

/**
 * Mitteilungen über neue Meldungen. Empfangen wird als Web Push: über die Google-Dienste des Geräts (eingebaut, ohne
 * Firebase-Projekt) oder über eine UnifiedPush-App (z. B. Sunup oder ntfy). Versender ist der eigene Dienst
 * (api.eifel.cloud, `was=push`): Er nennt seinen öffentlichen Schlüssel und nimmt die Empfangsadresse entgegen.
 * Gespeichert wird dort nur diese Adresse mit ihren Schlüsseln.
 */
object Push {
    /** Name dieser App und der Kanal beim Versender. */
    const val APP = "weyer"
    const val CHANNEL = "meldungen"
    private const val ENDPOINT = "push-adresse"
    private const val KEY = "push-schluessel"
    private const val AUTH = "push-geheimnis"
    private const val REPORTED = "push-gemeldet"
    private const val VAPID = "push-versender"

    private val client by lazy { OkHttpClient.Builder().connectTimeout(15, TimeUnit.SECONDS).readTimeout(20, TimeUnit.SECONDS).callTimeout(40, TimeUnit.SECONDS).build() }

    /** Empfangsadresse dieses Geräts; leer, solange nicht angemeldet. */
    val endpoint = MutableStateFlow("")

    private fun prefs(c: Context) = c.getSharedPreferences("weyer", Context.MODE_PRIVATE)
    fun load(c: Context) { endpoint.value = prefs(c).getString(ENDPOINT, "").orEmpty() }
    private fun target(c: Context) = prefs(c).let { PushTarget(it.getString(ENDPOINT, "").orEmpty(), it.getString(KEY, "").orEmpty(), it.getString(AUTH, "").orEmpty()) }
    private fun save(c: Context, target: PushTarget) {
        prefs(c).edit().putString(ENDPOINT, target.url).putString(KEY, target.key).putString(AUTH, target.auth).putBoolean(REPORTED, false).apply()
        endpoint.value = target.url
    }

    /** Mögliche Wege: installierte UnifiedPush-Apps und der eingebaute Weg über Google (eigener Paketname). */
    fun distributors(c: Context): List<String> = runCatching { UnifiedPush.getDistributors(c) }.getOrDefault(emptyList()).distinct()

    fun current(c: Context): String? = runCatching { UnifiedPush.getSavedDistributor(c) }.getOrNull()

    fun label(c: Context, pkg: String): String = if (pkg == c.packageName) "Google-Dienste" else
        runCatching { c.packageManager.getApplicationLabel(c.packageManager.getApplicationInfo(pkg, 0)).toString() }.getOrDefault(pkg)

    /** Antwort des Versenders auf die Frage nach seinem Schlüssel: `{"vapid": "…"}`; nur ein Punkt auf P-256 (65 Byte, base64url) zählt. */
    fun vapid(json: String): String? = runCatching { JSONObject(json).optString("vapid") }.getOrNull()?.takeIf { Regex("^B[A-Za-z0-9_-]{86}$").matches(it) }

    /** Was der Versender zum An- oder Abmelden bekommt. */
    fun message(target: PushTarget, on: Boolean): String = JSONObject().put("app", APP).put("adresse", target.url).apply {
        if (on) put("kanal", CHANNEL).put("art", "web").put("p256dh", target.key).put("auth", target.auth) else put("an", false)
    }.toString()

    private fun call(request: Request.Builder): String = client.newCall(request.header("User-Agent", "WeyerApp/${BuildConfig.VERSION_NAME} (Android)").build()).execute().use { response ->
        if (!response.isSuccessful) throw IOException("Status ${response.code}")
        response.body?.string().orEmpty()
    }

    /** Anmelden: Schlüssel des Versenders holen, dann beim gewählten Weg registrieren. Die Adresse kommt danach über [PushReceiver]. */
    suspend fun register(c: Context, distributor: String): Boolean = withContext(Dispatchers.IO) {
        try {
            val key = vapid(call(Request.Builder().url(Site.PUSH + "&app=" + APP))) ?: throw IOException("kein Schlüssel")
            prefs(c).edit().putString(VAPID, key).apply()
            UnifiedPush.saveDistributor(c, distributor)
            UnifiedPush.register(c, messageForDistributor = "Neuigkeiten aus Weyer", vapid = key)
            true
        } catch (e: Exception) {
            Log.w("Weyer", "Push-Anmeldung nicht möglich: ${e.message}")
            false
        }
    }

    /** Neue Empfangsadresse vom Push-Weg: merken und dem Versender melden. */
    internal fun arrived(c: Context, target: PushTarget) {
        val old = target(c)
        if (old.url.isNotEmpty() && old.url != target.url) forget(old)
        save(c, target)
        thread { report(c) }
    }

    /** Meldet die Adresse dem Versender, falls das noch aussteht (auch nach einem Start ohne Netz). */
    fun report(c: Context) {
        val target = target(c)
        if (target.url.isEmpty() || target.key.isEmpty() || prefs(c).getBoolean(REPORTED, false)) return
        try {
            call(Request.Builder().url(Site.PUSH).post(message(target, true).toRequestBody("application/json".toMediaType())))
            if (target(c) == target) prefs(c).edit().putBoolean(REPORTED, true).apply()
        } catch (e: Exception) {
            Log.w("Weyer", "Push-Adresse nicht gemeldet: ${e.message}")
        }
    }

    private fun forget(target: PushTarget) {
        thread { runCatching { call(Request.Builder().url(Site.PUSH).post(message(target, false).toRequestBody("application/json".toMediaType()))) } }
    }

    /** Der Push-Weg hat die Anmeldung beendet. */
    internal fun gone(c: Context) {
        val old = target(c)
        if (old.url.isNotEmpty()) forget(old)
        save(c, PushTarget("", "", ""))
    }

    fun unregister(c: Context) {
        runCatching { UnifiedPush.unregister(c) }
        gone(c)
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
        val keys = endpoint.pubKeySet
        if (keys == null) Log.w("Weyer", "Push-Weg liefert keine Schlüssel") else Push.arrived(this, PushTarget(endpoint.url, keys.pubKey, keys.auth))
    }

    override fun onMessage(message: PushMessage, instance: String) {
        if (!message.decrypted) return                   // nur was für dieses Gerät verschlüsselt war
        val note = Push.parse(String(message.content, Charsets.UTF_8)) ?: return
        Reminders.show(this, "push-" + note.title.hashCode(), note.title, note.body, note.url, "neuigkeiten", "Neuigkeiten")
    }

    override fun onRegistrationFailed(reason: FailedReason, instance: String) {
        Log.w("Weyer", "Push-Anmeldung abgelehnt: $reason")
        Push.gone(this)
    }

    override fun onUnregistered(instance: String) {
        Push.gone(this)
    }
}
