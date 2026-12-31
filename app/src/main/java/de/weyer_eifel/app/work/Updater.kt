package de.weyer_eifel.app.work

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.content.pm.PackageManager
import androidx.core.content.IntentCompat
import de.weyer_eifel.app.BuildConfig
import java.io.File
import java.io.IOException
import java.security.MessageDigest
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject

/** Fassungen der App: JJJJ.MM[.X][.Y][-beta], wie in der Datei RELEASE. */
object Version {
    private val pattern = Regex("""v?(\d{4})\.(\d{2})(?:\.(\d+))?(?:\.(\d+))?(-beta)?""")

    /** Versionscode zu einem Namen, gleiche Rechnung wie beim Bau (app/build.gradle.kts); null, wenn der Name nicht passt. */
    fun code(name: String): Int? {
        val (y, m, x, f, beta) = pattern.matchEntire(name.trim())?.destructured ?: return null
        val feature = x.ifEmpty { "0" }.toInt()
        val fix = f.ifEmpty { "0" }.toInt()
        if (feature >= 1000 || fix >= 50) return null
        return ((y.toInt() - 2000) * 100 + m.toInt()) * 100_000 + feature * 100 + fix * 2 + if (beta.isEmpty()) 1 else 0
    }
}

/** Eine veröffentlichte Fassung; die APK liegt bei GitHub. */
data class Release(val name: String, val code: Int, val url: String, val size: Long, val sha256: String, val notes: String)

/**
 * Aktualisierung der App ohne Play Store: fragt höchstens einmal am Tag die eigene Schnittstelle nach der neuesten Veröffentlichung
 * (GitHub selbst erlaubt ohne Anmeldung nur 60 Abfragen je Stunde und Anschluss), lädt die APK auf Wunsch von GitHub,
 * prüft Prüfsumme, Paket und Signatur und übergibt sie Android zur Installation.
 */
object Updater {
    const val REPO = "chstoltz/weyer-eifel"
    /** Liefert einmal am Tag abgeholt, was GitHub unter „releases/latest“ nennt (docs/TECHNIK.md). */
    private const val LATEST = "https://api.eifel.cloud/api.php?was=app"
    private const val DOWNLOADS = "https://github.com/$REPO/releases/download/"
    private const val CHECKED = "update-geprueft"
    private const val FOUND = "update-gefunden"
    private const val LIMIT = 100L * 1024 * 1024
    private const val INSTALL_TIMEOUT_MS = 120_000L

    /** Stand der laufenden Aktualisierung für die Anzeige; running = Knopf gesperrt. */
    data class Status(val text: String, val progress: Float? = null, val running: Boolean = true, val error: Boolean = false)

    val status = MutableStateFlow<Status?>(null)
    /** Neuere Fassung als die installierte, falls eine gefunden wurde. */
    val available = MutableStateFlow<Release?>(null)

    private val client by lazy { OkHttpClient.Builder().connectTimeout(15, TimeUnit.SECONDS).readTimeout(30, TimeUnit.SECONDS).build() }
    private fun prefs(c: Context) = c.getSharedPreferences("weyer", Context.MODE_PRIVATE)

    /** Antwort lesen (Felder wie bei GitHub); null, wenn keine passende APK dabei ist. Geladen wird nur aus dem eigenen Repository. */
    fun parse(json: String): Release? = runCatching {
        val o = JSONObject(json)
        val name = o.getString("tag_name").removePrefix("v")
        val code = Version.code(name) ?: return null
        val assets = o.getJSONArray("assets")
        val apk = (0 until assets.length()).map { assets.getJSONObject(it) }.firstOrNull { it.optString("name").endsWith(".apk") } ?: return null
        val url = apk.getString("browser_download_url")
        if (!url.startsWith(DOWNLOADS)) return null
        Release(name, code, url, apk.optLong("size"), apk.optString("digest").removePrefix("sha256:").lowercase(), o.optString("body").trim())
    }.getOrNull()

    fun isNewer(release: Release?, installed: Int = BuildConfig.VERSION_CODE): Boolean = release != null && release.code > installed

    /** Nachsehen, ob es eine neuere Fassung gibt. Ohne `force` höchstens alle 20 Stunden; dazwischen gilt das letzte Ergebnis. */
    suspend fun check(c: Context, force: Boolean = false): Release? = withContext(Dispatchers.IO) {
        val p = prefs(c)
        if (force || System.currentTimeMillis() - p.getLong(CHECKED, 0) > TimeUnit.HOURS.toMillis(20)) {
            val request = Request.Builder().url(LATEST).header("User-Agent", "WeyerApp/${BuildConfig.VERSION_NAME}").build()
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) throw IOException("Die Abfrage nach einer neuen Fassung antwortet mit Fehler ${response.code}.")
                p.edit().putLong(CHECKED, System.currentTimeMillis()).putString(FOUND, response.body.string()).apply()
            }
        }
        val found = parse(p.getString(FOUND, "").orEmpty()).takeIf { isNewer(it) }
        available.value = found
        found
    }

    /** Laden, prüfen und an Android übergeben; der Status zeigt jeden Schritt. Ein zweiter Aufruf, solange einer läuft, wird ignoriert. */
    suspend fun install(c: Context, release: Release) {
        if (status.value?.running == true) return
        status.value = Status("Verbinde mit GitHub …")
        try {
            download(c, release)
        } catch (e: CancellationException) {
            status.value = null
            throw e
        } catch (e: Exception) {
            status.value = Status(e.message ?: "Die neue Fassung konnte nicht geladen werden.", running = false, error = true)
            return
        }
        val answer = withTimeoutOrNull(INSTALL_TIMEOUT_MS) { status.first { it?.running != true } }
        if (answer == null) status.value = Status("Android hat nicht auf die Installation reagiert. Bitte erneut versuchen.", running = false, error = true)
    }

    private suspend fun download(c: Context, release: Release) = withContext(Dispatchers.IO) {
        val apk = File(c.cacheDir, "update/weyer.apk")
        apk.parentFile?.mkdirs()
        try {
            client.newCall(Request.Builder().url(release.url).header("User-Agent", "WeyerApp/${BuildConfig.VERSION_NAME}").build()).execute().use { response ->
                if (!response.isSuccessful) throw IOException("Die Datei ist nicht abrufbar (Fehler ${response.code}).")
                val total = release.size.coerceAtLeast(1)
                response.body.byteStream().use { input ->
                    apk.outputStream().use { out ->
                        val buffer = ByteArray(64 * 1024)
                        var done = 0L
                        while (true) {
                            val n = input.read(buffer)
                            if (n < 0) break
                            out.write(buffer, 0, n)
                            done += n
                            if (done > LIMIT) throw IOException("Die Datei ist unerwartet groß.")
                            val part = (done.toFloat() / total).coerceAtMost(1f)
                            status.value = Status("Lade neue Fassung … ${(part * 100).toInt()} %", part)
                        }
                    }
                }
            }
            status.value = Status("Prüfe Prüfsumme und Signatur …")
            check(release.sha256.isEmpty() || sha256(apk) == release.sha256) { "Die Prüfsumme stimmt nicht. Bitte erneut versuchen." }
            val pm = c.packageManager
            val info = pm.getPackageArchiveInfo(apk.path, PackageManager.GET_SIGNING_CERTIFICATES)
            check(info?.packageName == c.packageName) { "Die Datei ist keine Fassung dieser App." }
            val own = pm.getPackageInfo(c.packageName, PackageManager.GET_SIGNING_CERTIFICATES).signingInfo?.apkContentsSigners?.toSet().orEmpty()
            val new = info?.signingInfo?.let { s -> s.apkContentsSigners?.toSet().orEmpty() + s.signingCertificateHistory?.toSet().orEmpty() }.orEmpty()
            check(new.isNotEmpty() && new.containsAll(own)) { "Die neue Fassung ist anders signiert als die installierte App und wurde abgelehnt." }

            val installer = pm.packageInstaller
            val params = PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL).apply {
                setAppPackageName(c.packageName)
                setRequireUserAction(PackageInstaller.SessionParams.USER_ACTION_NOT_REQUIRED)
            }
            status.value = Status("Installiere … Android fragt gegebenenfalls nach einer Bestätigung.")
            val id = installer.createSession(params)
            installer.openSession(id).use { session ->
                session.openWrite("weyer.apk", 0, apk.length()).use { out -> apk.inputStream().use { it.copyTo(out) }; session.fsync(out) }
                session.commit(PendingIntent.getBroadcast(c, id, Intent(c, InstallReceiver::class.java), PendingIntent.FLAG_MUTABLE or PendingIntent.FLAG_UPDATE_CURRENT).intentSender)
            }
        } finally {
            apk.delete()
        }
    }

    fun sha256(file: File): String {
        val md = MessageDigest.getInstance("SHA-256")
        file.inputStream().use { input ->
            val buffer = ByteArray(64 * 1024)
            while (true) { val n = input.read(buffer); if (n < 0) break; md.update(buffer, 0, n) }
        }
        return md.digest().joinToString("") { "%02x".format(it) }
    }
}

/** Rückmeldung von Android zur Installation. */
class InstallReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        when (intent.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE)) {
            PackageInstaller.STATUS_PENDING_USER_ACTION -> {
                Updater.status.value = Updater.Status("Bitte die Installation bestätigen.")
                val confirm = IntentCompat.getParcelableExtra(intent, Intent.EXTRA_INTENT, Intent::class.java) ?: return
                runCatching { context.startActivity(confirm.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
            }
            PackageInstaller.STATUS_SUCCESS -> Updater.status.value = Updater.Status("Installiert – die App startet neu.", running = false)
            PackageInstaller.STATUS_FAILURE_ABORTED -> Updater.status.value = Updater.Status("Installation abgebrochen.", running = false)
            else -> Updater.status.value = Updater.Status("Nicht installiert: " + (intent.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE) ?: "unbekannter Fehler"), running = false, error = true)
        }
    }
}
