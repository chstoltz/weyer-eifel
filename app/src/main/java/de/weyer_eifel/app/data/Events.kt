package de.weyer_eifel.app.data

import java.time.LocalDate
import java.time.LocalDateTime
import java.util.Locale
import org.json.JSONObject

/** Ein Termin aus dem Veranstaltungskalender. Zeiten sind Ortszeit; `time` fehlt bei ganztägigen Terminen. */
data class Event(
    val id: String,
    val title: String,
    val day: LocalDate,
    val time: LocalDateTime?,
    val end: LocalDateTime?,
    val venue: String,
    val address: String,
    val category: String,
    val link: String?,
    val image: String?,
    val thumb: String?,
)

/** Terminliste der Internetseite; `Site.EVENTS` liefert sie aufbereitet. */
object Events {
    /** Antwort der Schnittstelle: `{"stand": …, "termine": [{"id", "titel", "beginn", "ende", "ort", "adresse", "art", "link", "bild", "vorschau"}]}`. */
    fun parse(json: String): List<Event> {
        val list = JSONObject(json).getJSONArray("termine")
        return (0 until list.length()).mapNotNull { list.optJSONObject(it) }.mapNotNull { o ->
            val title = o.text("titel")
            val start = o.text("beginn")
            val day = runCatching { LocalDate.parse(start.take(10)) }.getOrNull()
            if (title.isEmpty() || day == null) return@mapNotNull null
            val link = Site.absolute(o.text("link"))
            Event(
                id = o.text("id").ifEmpty { link ?: "$start-$title" },
                title = title,
                day = day,
                time = moment(start),
                end = moment(o.text("ende")),
                venue = o.text("ort"),
                address = o.text("adresse"),
                category = o.text("art"),
                link = link,
                image = Site.absolute(o.text("bild"))?.takeIf { Site.isImage(it) },
                thumb = Site.absolute(o.text("vorschau"))?.takeIf { Site.isImage(it) },
            )
        }.sortedWith(compareBy({ it.day }, { it.time }))
    }

    /** Passt der Termin zur Suche? Jedes Wort muss in Titel, Ort oder Art vorkommen; eine leere Suche passt immer. */
    fun matches(event: Event, query: String): Boolean {
        val text = listOf(event.title, event.venue, event.category).joinToString(" ").lowercase(Locale.GERMANY)
        return query.lowercase(Locale.GERMANY).split(' ').filter { it.isNotBlank() }.all { it in text }
    }

    /** Ortszeit, wie sie auf der Internetseite steht: `2027-01-08T19:00`; ganztägige Termine tragen nur den Tag. */
    private fun moment(text: String): LocalDateTime? = if (text.length < 16) null else runCatching { LocalDateTime.parse(text.take(16)) }.getOrNull()
}

/** Text eines Felds; fehlt es oder ist es leer, "". */
internal fun JSONObject.text(name: String): String = if (isNull(name)) "" else optString(name).trim()
