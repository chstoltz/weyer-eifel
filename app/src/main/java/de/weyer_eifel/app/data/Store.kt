package de.weyer_eifel.app.data

import android.content.Context
import de.weyer_eifel.app.BuildConfig
import java.io.File
import java.io.IOException
import java.security.MessageDigest
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject

/** Ein abgerufener Text und wann er geholt wurde (Millisekunden). */
data class Loaded(val text: String, val time: Long)

/**
 * Abruf von weyer-eifel.de. Jede Antwort bleibt auf dem Gerät liegen: Die App zeigt sofort den letzten Stand
 * und funktioniert auch ohne Netz mit dem, was schon einmal geladen wurde. Abgerufen werden nur eigene Adressen
 * und die eigene Schnittstelle (`Site.isSource`).
 */
class Store(private val context: Context) {
    private val client = OkHttpClient.Builder().connectTimeout(15, TimeUnit.SECONDS).readTimeout(20, TimeUnit.SECONDS).callTimeout(40, TimeUnit.SECONDS).build()
    /** Für den Zwischenspeicher: Antwortet er nicht bald, ist der direkte Weg schneller. */
    private val quick = client.newBuilder().connectTimeout(5, TimeUnit.SECONDS).callTimeout(12, TimeUnit.SECONDS).build()
    private val dir = File(context.filesDir, "seiten").apply { mkdirs() }
    private val prefs = context.getSharedPreferences("weyer", Context.MODE_PRIVATE)

    private fun file(url: String): File {
        val hash = MessageDigest.getInstance("SHA-256").digest(url.toByteArray()).joinToString("") { "%02x".format(it) }
        return File(dir, hash.take(40))
    }

    /** Letzter gespeicherter Stand, falls vorhanden. */
    suspend fun cached(url: String): Loaded? = withContext(Dispatchers.IO) {
        val f = file(url)
        if (f.isFile) runCatching { Loaded(f.readText(), f.lastModified()) }.getOrNull() else null
    }

    /**
     * Frisch geholt; schlägt mit IOException fehl, wenn die Quelle nicht erreichbar ist. Seiten von weyer-eifel.de kommen aus dem
     * Zwischenspeicher der eigenen Schnittstelle (schneller); fehlt die Seite dort oder antwortet er nicht, von der Internetseite selbst.
     */
    suspend fun fresh(url: String): Loaded = withContext(Dispatchers.IO) {
        if (!Site.isSource(url)) throw IOException("Fremde Adresse")
        val text = Site.cached(url)?.let { try { load(quick, it) } catch (_: IOException) { null } } ?: load(client, Site.secure(url))
        val f = file(url)
        val tmp = File(dir, f.name + ".neu")
        tmp.writeText(text)
        if (!tmp.renameTo(f)) { f.delete(); tmp.renameTo(f) }
        Loaded(text, System.currentTimeMillis())
    }

    private fun load(client: OkHttpClient, address: String): String {
        val request = Request.Builder().url(address).header("User-Agent", "WeyerApp/${BuildConfig.VERSION_NAME} (Android)").build()
        return client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) throw IOException("Die Internetseite antwortet mit Fehler ${response.code}.")
            val source = response.body.source()
            if (!source.request(1)) throw IOException("Leere Antwort")
            source.request(LIMIT + 1)
            if (source.buffer.size > LIMIT) throw IOException("Die Seite ist zu groß.")
            source.readString(response.body.contentType()?.charset() ?: Charsets.UTF_8)
        }
    }

    /** Einen Stand ablegen, als wäre er gerade geladen worden (Bildschirmfoto-Tests). */
    internal fun put(url: String, text: String) = file(url).writeText(text)

    // --- kleine Merkzettel auf dem Gerät ---

    fun strings(key: String): Set<String> = prefs.getStringSet(key, emptySet()).orEmpty().toSet()
    fun toggle(key: String, value: String, on: Boolean) {
        val now = strings(key).toMutableSet().apply { if (on) add(value) else remove(value) }
        prefs.edit().putStringSet(key, now).apply()
    }
    fun flag(key: String): Boolean = prefs.getBoolean(key, false)
    fun flag(key: String, on: Boolean) = prefs.edit().putBoolean(key, on).apply()

    // --- mitgelieferte Daten ---

    /** Tafeln und Trödelstände: der zuletzt von `Site.PLACES` geholte Stand, sonst der mitgelieferte. */
    val places: Places by lazy {
        val bundled = Places.parse(context.assets.open("orte.json").bufferedReader().use { it.readText() })
        val newer = runCatching { Places.parse(file(Site.PLACES).readText()) }.getOrNull()?.takeIf { it.stations.isNotEmpty() }
        // Ein Stand von vor dieser Fassung kennt die Führer noch nicht
        if (newer == null) bundled else if (newer.guides.isEmpty()) newer.copy(guides = bundled.guides) else newer
    }

    /** Sieht höchstens einmal am Tag nach neuen Orten; sie gelten ab dem nächsten Start der App. */
    suspend fun refreshPlaces() {
        val old = cached(Site.PLACES)
        if (old != null && System.currentTimeMillis() - old.time < 24 * 3600_000L) return
        try { fresh(Site.PLACES) } catch (e: CancellationException) { throw e } catch (_: Exception) {}
    }

    val map: MapData by lazy { MapData.parse(context.assets.open("karte.json").bufferedReader().use { it.readText() }) }

    companion object {
        private const val LIMIT = 4L * 1024 * 1024
        const val VISITED = "besucht"
        const val REMIND = "erinnern"
        /** Abfallarten, die im Abfallkalender ausgeblendet sind. */
        const val WASTE_HIDDEN = "abfall-aus"
        /** Am Vorabend an die Abfuhr erinnern. */
        const val WASTE_REMIND = "abfall-erinnern"
    }
}

/** Eine Tafel des Geschichtspfads. Mehrere Tafeln können am selben Pfosten hängen. */
data class Station(val nr: String, val name: String, val lat: Double, val lon: Double)

/** Stände des Dorftrödels, wie sie der Veranstalter als Karte veröffentlicht hat (ohne Namen). */
data class FleaMarket(val title: String, val date: String, val time: String, val stands: List<Pair<Double, Double>>)

data class Places(val note: String, val stations: List<Station>, val market: FleaMarket, val guides: Map<String, Guide> = emptyMap()) {
    companion object {
        fun parse(json: String): Places {
            val o = JSONObject(json)
            val s = o.getJSONArray("stationen")
            val t = o.getJSONObject("troedel")
            val stands = t.getJSONArray("staende")
            return Places(
                o.optString("hinweis"),
                (0 until s.length()).map { s.getJSONObject(it) }.map { Station(it.getString("nr"), it.getString("name"), it.getDouble("lat"), it.getDouble("lon")) },
                FleaMarket(t.getString("titel"), t.getString("datum"), t.getString("zeit"), (0 until stands.length()).map { stands.getJSONArray(it) }.map { it.getDouble(0) to it.getDouble(1) }),
                Guide.parse(o.optJSONObject("fuehrer")),
            )
        }
    }
}

/** Weg der Karte: Klasse 0 Durchgangsstraße, 1 Ortsstraße, 2 Zufahrt, 3 Feldweg, 4 Pfad. */
class Way(val kind: Int, val name: String?, val points: FloatArray)

/** Punkt der Karte aus OpenStreetMap: bank, huette, rast, parken, wc, aussicht, kreuz, spielplatz, bus, kirche. */
class Poi(val type: String, val name: String?, val spot: Spot)

/** Mitgelieferte Karte (OpenStreetMap), Lagen in Metern um die Ortsmitte; erzeugt von tools/karte.py. */
class MapData(
    val projection: Projection,
    val box: FloatArray,
    val date: String,
    val forest: List<List<FloatArray>>,
    val water: List<List<FloatArray>>,
    val streams: List<FloatArray>,
    val houses: List<FloatArray>,
    val ways: List<Way>,
    val pois: List<Poi>,
    val routes: List<Route>,
) {
    companion object {
        private fun floats(a: JSONArray) = FloatArray(a.length()) { a.getDouble(it).toFloat() }
        private fun lines(a: JSONArray) = (0 until a.length()).map { floats(a.getJSONArray(it)) }
        private fun areas(a: JSONArray) = (0 until a.length()).map { lines(a.getJSONArray(it)) }

        fun parse(json: String): MapData {
            val o = JSONObject(json)
            val w = o.getJSONArray("wege")
            val p = o.getJSONArray("punkte")
            val r = o.optJSONArray("routen") ?: JSONArray()
            return MapData(
                Projection(o.getDouble("lat0"), o.getDouble("lon0")),
                floats(o.getJSONArray("box")),
                o.optString("stand"),
                areas(o.getJSONArray("wald")),
                areas(o.getJSONArray("wasser")),
                lines(o.getJSONArray("bach")),
                lines(o.getJSONArray("haus")),
                (0 until w.length()).map { w.getJSONObject(it) }.map { Way(it.getInt("k"), it.optString("n").ifEmpty { null }, floats(it.getJSONArray("p"))) },
                (0 until p.length()).map { p.getJSONObject(it) }.map { Poi(it.getString("t"), it.optString("n").ifEmpty { null }, Spot(it.getDouble("x").toFloat(), it.getDouble("y").toFloat())) },
                (0 until r.length()).map { r.getJSONObject(it) }.map { Route(it.getString("n"), it.getDouble("km"), it.optBoolean("rund"), lines(it.getJSONArray("p"))) },
            )
        }
    }
}
