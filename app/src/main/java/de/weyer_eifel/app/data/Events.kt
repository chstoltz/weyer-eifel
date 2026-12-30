package de.weyer_eifel.app.data

import java.time.LocalDate
import java.time.LocalDateTime
import org.jsoup.Jsoup
import org.jsoup.nodes.Element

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

/** Terminliste der Internetseite (Joomla Event Manager). */
object Events {
    fun parse(html: String, url: String = Site.EVENTS): List<Event> =
        Jsoup.parse(html, url).select("li.jem-event").mapNotNull { li ->
            val title = li.selectFirst("h4 [itemprop=name]")?.text()?.trim().orEmpty()
            val start = li.selectFirst("meta[itemprop=startDate]")?.attr("content").orEmpty()
            val day = runCatching { LocalDate.parse(start.take(10)) }.getOrNull()
            if (title.isEmpty() || day == null) return@mapNotNull null
            val link = li.selectFirst("meta[itemprop=url]")?.attr("content")?.let { Site.absolute(it, url) }
            val id = li.classNames().firstOrNull { it.startsWith("event_id") }?.removePrefix("event_id") ?: (link ?: "$start-$title")
            val place = li.selectFirst("[itemprop=location]")
            Event(
                id = id,
                title = title,
                day = day,
                time = moment(start),
                end = moment(li.selectFirst("meta[itemprop=endDate]")?.attr("content").orEmpty()),
                venue = place?.selectFirst("[itemprop=name]")?.text()?.trim().orEmpty(),
                address = listOf(place.meta("streetAddress"), listOf(place.meta("postalCode"), place.meta("addressLocality")).filter { it.isNotEmpty() }.joinToString(" "))
                    .filter { it.isNotEmpty() }.joinToString(", "),
                category = li.select("[title^=Category:]").firstOrNull()?.text()?.trim().orEmpty(),
                link = link,
                image = li.selectFirst(".flyerimage a[href]")?.attr("href")?.let { Site.absolute(it, url) }?.takeIf { Site.isImage(it) },
                thumb = li.selectFirst("img[itemprop=image]")?.attr("src")?.let { Site.absolute(it, url) }?.takeIf { Site.isImage(it) },
            )
        }.sortedWith(compareBy({ it.day }, { it.time }))

    /** Die Seite schreibt Ortszeit mit dem Zusatz +00:00; es zählt die Uhrzeit, wie sie dasteht. */
    private fun moment(text: String): LocalDateTime? = if (text.length < 16) null else runCatching { LocalDateTime.parse(text.take(16)) }.getOrNull()

    private fun Element?.meta(name: String): String = this?.selectFirst("meta[itemprop=$name]")?.attr("content")?.trim().orEmpty()
}
