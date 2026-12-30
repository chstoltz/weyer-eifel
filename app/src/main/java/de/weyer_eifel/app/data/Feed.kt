package de.weyer_eifel.app.data

import java.io.StringReader
import java.time.Instant
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import javax.xml.parsers.DocumentBuilderFactory
import org.w3c.dom.Element
import org.xml.sax.InputSource

/** Eine Meldung aus „Aktuelles“. */
data class Post(val title: String, val link: String, val date: Instant?, val image: String?)

/** RSS-Feed der Internetseite. */
object Feed {
    private val img = Regex("""<img[^>]+src\s*=\s*["']([^"']+)["']""", RegexOption.IGNORE_CASE)

    fun parse(xml: String): List<Post> {
        val factory = DocumentBuilderFactory.newInstance()
        // Keine fremden Bestandteile nachladen
        runCatching { factory.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true) }
        runCatching { factory.isExpandEntityReferences = false }
        val doc = factory.newDocumentBuilder().parse(InputSource(StringReader(xml.trimStart('\uFEFF', ' ', '\n', '\r', '\t'))))
        val items = doc.getElementsByTagName("item")
        return (0 until items.length).mapNotNull { i ->
            val item = items.item(i) as? Element ?: return@mapNotNull null
            val title = item.text("title")
            val link = Site.absolute(item.text("link")) ?: return@mapNotNull null
            if (title.isEmpty() || !Site.isOwn(link)) return@mapNotNull null
            val date = runCatching { ZonedDateTime.parse(item.text("pubDate"), DateTimeFormatter.RFC_1123_DATE_TIME).toInstant() }.getOrNull()
            val image = img.find(item.text("description"))?.groupValues?.get(1)?.let { Site.absolute(it, link) }?.takeIf { Site.isImage(it) }
            Post(title, link, date, image)
        }
    }

    private fun Element.text(tag: String): String = getElementsByTagName(tag).item(0)?.textContent?.trim().orEmpty()
}
