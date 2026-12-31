package de.weyer_eifel.app.data

import java.net.URI
import java.net.URLEncoder

/** Adressen von weyer-eifel.de und was ein Verweis für die App bedeutet. Reine Logik, ohne Android. */
object Site {
    const val HOST = "weyer-eifel.de"
    const val BASE = "https://www.weyer-eifel.de"
    const val FEED = "$BASE/index.php?format=feed&type=rss"
    /** Eigene Schnittstelle: holt einmal am Tag Termine, Menü, Orte und Abfuhrtermine und reicht sie aufbereitet weiter (docs/TECHNIK.md). */
    private const val API = "https://api.eifel.cloud/api.php?was="
    const val EVENTS = API + "termine"
    const val MENU = API + "menue"
    const val PLACES = API + "orte"
    const val CLUBS = API + "vereine"
    const val WASTE = API + "abfall"
    /** Mitteilungen: Schlüssel des Versenders holen (GET, mit `&app=`), Gerät an- und abmelden (POST). */
    const val PUSH = API + "push"
    private val api = setOf(EVENTS, MENU, PLACES, CLUBS, WASTE)

    private val images = setOf("jpg", "jpeg", "png", "gif", "webp")
    private val documents = setOf("pdf", "doc", "docx", "xls", "xlsx", "odt", "ods", "zip", "gpx", "ics")

    private fun uri(url: String): URI? = try { URI(url.trim().replace(" ", "%20")) } catch (_: Exception) { null }

    /** Verweis gegen die Seite auflösen, auf der er steht. Unbrauchbares ergibt null. */
    fun absolute(href: String, base: String = BASE): String? {
        val h = href.trim()
        if (h.isEmpty() || h.startsWith("#") || h.startsWith("javascript:", true)) return null
        return try { secure(URI(base).resolve(h.replace(" ", "%20")).toString()) } catch (_: Exception) { null }
    }

    /** Gehört die Adresse zur Internetseite des Ortes? */
    fun isOwn(url: String): Boolean {
        val u = uri(url) ?: return false
        val host = u.host?.lowercase() ?: return false
        return (u.scheme == "https" || u.scheme == "http") && (host == HOST || host == "www.$HOST")
    }

    /** Darf die App diese Adresse von sich aus abrufen? Die Internetseite des Ortes und die eigene Schnittstelle. */
    fun isSource(url: String): Boolean = isOwn(url) || url in api

    /**
     * Dieselbe Seite oder dasselbe Bild aus dem Zwischenspeicher der eigenen Schnittstelle: Sie antwortet schneller als die
     * Internetseite und liefert Bilder verkleinert. Null für fremde Adressen und für Dateien (PDF usw.).
     */
    fun cached(url: String): String? {
        if (!isOwn(url)) return null
        val kind = if (isImage(url)) "bild" else if (extension(url) in pages) "seite" else return null
        return API + kind + "&url=" + URLEncoder.encode(secure(url), "UTF-8")
    }

    /** Adresse, von der ein Bild geladen wird: eigene Bilder aus dem Zwischenspeicher (er leitet zur Internetseite um, solange es fehlt). */
    fun image(url: String): String = if (isImage(url)) cached(url) ?: url else url

    /** Eigene Adressen immer verschlüsselt abrufen (die Tafeln im Ort tragen http://). */
    fun secure(url: String): String = if (isOwn(url) && url.startsWith("http://", true)) "https://" + url.substring(7) else url

    /** Startseite: Diesen Code tragen die Tafeln des Geschichtspfads. */
    fun isHome(url: String): Boolean {
        if (!isOwn(url)) return false
        val u = uri(url) ?: return false
        val path = u.path.orEmpty().trimEnd('/')
        return (path.isEmpty() || path == "/index.php") && u.query.isNullOrEmpty()
    }

    private val pages = setOf("", "php", "html")
    private fun extension(url: String): String = uri(url)?.path.orEmpty().substringAfterLast('/').substringAfterLast('.', "").lowercase()
    fun isImage(url: String): Boolean = extension(url) in images
    fun isDocument(url: String): Boolean = extension(url) in documents

    fun host(url: String): String = uri(url)?.host?.removePrefix("www.") ?: url
}

/** Was ein gelesener QR-Code enthält. */
sealed interface ScanTarget {
    /** Startseite des Ortes, so auf den Tafeln des Geschichtspfads. */
    data object Home : ScanTarget
    /** Seite von weyer-eifel.de: wird in der App gezeigt. */
    data class Own(val url: String) : ScanTarget
    /** Fremde Adresse: erst nach Rückfrage im Browser. */
    data class Foreign(val url: String) : ScanTarget
    /** Kein Verweis: Der Text wird nur angezeigt. */
    data class Text(val text: String) : ScanTarget

    companion object {
        fun of(raw: String): ScanTarget {
            val text = raw.trim()
            val url = when {
                text.startsWith("http://", true) || text.startsWith("https://", true) -> text
                text.startsWith("www.", true) || text.startsWith(Site.HOST, true) -> "https://$text"
                else -> return Text(text)
            }
            if (url.any { it.isWhitespace() }) return Text(text)
            return when {
                Site.isHome(url) -> Home
                Site.isOwn(url) -> Own(Site.secure(url))
                else -> Foreign(url)
            }
        }
    }
}
