package de.weyer_eifel.app.data

import java.util.Locale
import org.json.JSONObject

/**
 * Ein Eintrag eines Führers. Was vorhanden ist, bestimmt die Knöpfe: `map` öffnet eine Ebene der Karte (mit Lage: diesen Punkt),
 * Lage allein die Route in der Karten-App, `link` eine Seite, `phone` das Telefon, `guide` einen anderen Führer.
 */
data class GuideEntry(
    val title: String,
    val text: String,
    val year: String,
    val lat: Double?,
    val lon: Double?,
    val map: String,
    val link: String?,
    val linkText: String,
    val phone: String,
    val guide: String,
    val picture: String,
)

/** Zusammengestellte Hinweise (Sehenswertes, Geschichte, Anreise, Bus); sie stehen in orte.json unter `fuehrer`. */
data class Guide(val title: String, val text: String, val entries: List<GuideEntry>) {
    companion object {
        const val SIGHTS = "sehenswert"
        const val HISTORY = "geschichte"
        const val ARRIVAL = "anreise"
        const val BUS = "bus"

        fun parse(all: JSONObject?): Map<String, Guide> {
            if (all == null) return emptyMap()
            val result = LinkedHashMap<String, Guide>()
            for (key in all.keys()) {
                val o = all.optJSONObject(key) ?: continue
                val list = o.optJSONArray("eintraege")
                val entries = if (list == null) emptyList() else (0 until list.length()).mapNotNull { list.optJSONObject(it) }.mapNotNull { e ->
                    val title = e.text("titel")
                    val lat = e.optDouble("lat")
                    val lon = e.optDouble("lon")
                    val placed = !lat.isNaN() && !lon.isNaN()
                    if (title.isEmpty()) null else GuideEntry(title, e.text("text"), e.text("jahr"), lat.takeIf { placed }, lon.takeIf { placed }, e.text("karte"),
                        Site.absolute(e.text("link")), e.text("linktext"), e.text("tel"), e.text("fuehrer"), e.text("bild"))
                }
                if (o.text("titel").isNotEmpty() && entries.isNotEmpty()) result[key] = Guide(o.text("titel"), o.text("text"), entries)
            }
            return result
        }
    }
}

/** Ein Verein der Internetseite; `category` ist die passende Art in der Terminliste oder leer. */
data class Club(val title: String, val link: String, val picture: String?, val category: String)

/** Vereine; `Site.CLUBS` liefert sie aufbereitet. */
object Clubs {
    /** Antwort der Schnittstelle: `{"stand": …, "vereine": [{"titel", "link", "bild", "termine"}]}`. */
    fun parse(json: String): List<Club> {
        val list = JSONObject(json).getJSONArray("vereine")
        return (0 until list.length()).mapNotNull { list.optJSONObject(it) }.mapNotNull { o ->
            val title = o.text("titel")
            val link = Site.absolute(o.text("link"))
            if (title.isEmpty() || link == null || !Site.isOwn(link)) null
            else Club(title, link, Site.absolute(o.text("bild"))?.takeIf { Site.isImage(it) && Site.isOwn(it) }, o.text("termine"))
        }
    }
}

/** Ein Wanderweg aus OpenStreetMap. `parts`: die Stücke im Kartenausschnitt (x, y, x, y, …); `km` gilt für den ganzen Weg. */
class Route(val name: String, val km: Double, val round: Boolean, val parts: List<FloatArray>) {
    /** „7,8 km · etwa 2 Std.“; gerechnet mit 4 km in der Stunde, auf Viertelstunden gerundet. */
    val label: String get() {
        val length = "%.1f km".format(Locale.GERMANY, km)
        if (km > 30) return "$length · Fernwanderweg in Etappen"
        val minutes = Math.round(km).toInt() * 15
        val time = when {
            minutes < 60 -> "$minutes Min."
            minutes % 60 == 0 -> "${minutes / 60} Std."
            else -> "${minutes / 60} Std. ${minutes % 60} Min."
        }
        return "$length · etwa $time" + if (round) " · Rundweg" else ""
    }
}
