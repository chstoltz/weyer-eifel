package de.weyer_eifel.app.data

import org.json.JSONArray
import org.json.JSONObject

/** Ein Eintrag der Seitennavigation. */
data class MenuItem(val title: String, val url: String, val children: List<MenuItem> = emptyList())

/** Hauptmenü der Internetseite: So folgt die App neuen Seiten von selbst. `Site.MENU` liefert es aufbereitet. */
object Menu {
    /** Antwort der Schnittstelle: `{"stand": …, "menue": [{"titel", "url", "unter": […]}]}`. */
    fun parse(json: String): List<MenuItem> = items(JSONObject(json).getJSONArray("menue"))

    private fun items(list: JSONArray?): List<MenuItem> = if (list == null) emptyList() else (0 until list.length()).mapNotNull { list.optJSONObject(it) }.mapNotNull { o ->
        val title = o.text("titel")
        val url = Site.absolute(o.text("url"))
        if (title.isEmpty() || url == null) null else MenuItem(title, url, items(o.optJSONArray("unter")))
    }

    /** Falls die Seite nicht erreichbar ist und noch nie geladen wurde. */
    val fallback = listOf(
        MenuItem("Ort", "${Site.BASE}/index.php/ort"),
        MenuItem("Geschichte", "${Site.BASE}/index.php/geschichte"),
        MenuItem("Tourismus", "${Site.BASE}/index.php/tourismus"),
        MenuItem("Kontakt", "${Site.BASE}/index.php/kontakt"),
    )
}
