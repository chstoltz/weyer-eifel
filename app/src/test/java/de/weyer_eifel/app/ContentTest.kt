package de.weyer_eifel.app

import de.weyer_eifel.app.data.Clubs
import de.weyer_eifel.app.data.Event
import de.weyer_eifel.app.data.Events
import de.weyer_eifel.app.data.Feed
import de.weyer_eifel.app.data.Guide
import de.weyer_eifel.app.data.MapData
import de.weyer_eifel.app.data.Menu
import de.weyer_eifel.app.data.Pages
import de.weyer_eifel.app.data.Places
import de.weyer_eifel.app.data.Route
import de.weyer_eifel.app.data.Waste
import de.weyer_eifel.app.ui.Layer
import de.weyer_eifel.app.ui.Markers
import de.weyer_eifel.app.work.Reminders
import de.weyer_eifel.app.work.WasteReminder
import java.io.File
import java.time.Duration
import java.time.LocalDate
import java.time.LocalDateTime
import java.util.Base64
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Aufbereitung der Inhalte; alle Beispiele sind erfunden und bilden nur den Aufbau der Internetseite nach. */
class ContentTest {
    @Test fun feed() {
        val posts = Feed.parse("""<?xml version="1.0" encoding="utf-8"?>
<rss version="2.0" xmlns:atom="http://www.w3.org/2005/Atom"><channel><title>Beispiel</title>
<item><title>Sommerfest &amp; Musik</title><link>https://weyer-eifel.de/index.php/sommerfest</link>
<description><![CDATA[<p><img src="https://weyer-eifel.de/images/Aktuelles/fest.png" alt="" width="10"></p>]]></description>
<pubDate>Wed, 30 Dec 2026 06:06:39 +0000</pubDate></item>
<item><title>Ohne Bild</title><link>/index.php/ohne-bild</link><description><![CDATA[<p><img src="https://weyer-eifel.de/" alt=""></p>]]></description><pubDate>kaputt</pubDate></item>
<item><title>Fremd</title><link>https://example.org/x</link></item>
<item><title></title><link>https://weyer-eifel.de/index.php/leer</link></item>
</channel></rss>""")
        assertEquals(2, posts.size)
        assertEquals("Sommerfest & Musik", posts[0].title)
        assertEquals("https://weyer-eifel.de/images/Aktuelles/fest.png", posts[0].image)
        assertEquals("2026-12-30T06:06:39Z", posts[0].date.toString())
        assertEquals("https://www.weyer-eifel.de/index.php/ohne-bild", posts[1].link)
        assertNull(posts[1].image)
        assertNull(posts[1].date)
    }

    private val list = """{"stand":"2026-12-31T04:17:02+01:00","termine":[
{"id":"7","titel":"Musikabend","beginn":"2027-01-08T19:00","ende":"","ort":"Dorfsaal","adresse":"Musterweg 1, 12345 Musterort","art":"Konzert",
 "link":"https://weyer-eifel.de/index.php/termine/event/7:musikabend","bild":"https://weyer-eifel.de/images/jem/events/plakat.jpg","vorschau":"https://weyer-eifel.de/images/jem/events/small/plakat.jpg"},
{"id":"3","titel":"Wandertag","beginn":"2027-01-03","ende":"","ort":"","adresse":"","art":"","link":"","bild":"","vorschau":"/index.php/kein-bild"},
{"id":"9","titel":"Ohne Datum","beginn":""}]}"""

    @Test fun termine() {
        val events = Events.parse(list)
        assertEquals(listOf("Wandertag", "Musikabend"), events.map { it.title })
        val e = events[1]
        assertEquals("7", e.id)
        assertEquals(LocalDate.of(2027, 1, 8), e.day)
        assertEquals(LocalDateTime.of(2027, 1, 8, 19, 0), e.time)
        assertEquals("Dorfsaal", e.venue)
        assertEquals("Musterweg 1, 12345 Musterort", e.address)
        assertEquals("Konzert", e.category)
        assertEquals("https://weyer-eifel.de/index.php/termine/event/7:musikabend", e.link)
        assertEquals("https://weyer-eifel.de/images/jem/events/plakat.jpg", e.image)
        assertEquals("https://weyer-eifel.de/images/jem/events/small/plakat.jpg", e.thumb)
        assertNull(events[0].time)
        assertEquals("", events[0].venue)
        assertTrue(Events.matches(e, "") && Events.matches(e, "musik DORFSAAL") && Events.matches(e, " konzert "))
        assertFalse(Events.matches(e, "musik kirche"))
        assertNull(events[0].link)
        assertNull(events[0].thumb)
    }

    @Test fun erinnerung() {
        val e = Events.parse(list)[1]
        assertEquals("Freitag, 8. Januar, 19:00 Uhr · Dorfsaal", Reminders.text(e))
        assertEquals(Duration.ofHours(6), Reminders.delay(e, LocalDateTime.of(2027, 1, 7, 12, 0)))
        assertEquals(Duration.ZERO, Reminders.delay(e, LocalDateTime.of(2027, 1, 8, 9, 0)))
        assertNull(Reminders.delay(e, LocalDateTime.of(2027, 1, 8, 19, 0)))
    }

    @Test fun menue() {
        val menu = Menu.parse("""{"stand":"2026-12-31T04:17:02+01:00","menue":[
{"titel":"Ort","url":"http://www.weyer-eifel.de/index.php/ort","unter":[
 {"titel":"Erstens","url":"https://www.weyer-eifel.de/index.php/ort/a","unter":[{"titel":"Tiefer","url":"https://www.weyer-eifel.de/index.php/ort/a/b","unter":[]}]},
 {"titel":"Plan","url":"https://www.weyer-eifel.de/images/download/Plan.pdf"}]},
{"titel":"Kontakt","url":"https://www.weyer-eifel.de/index.php/kontakt","unter":[]},{"titel":"","url":"https://www.weyer-eifel.de/"},{"titel":"Ohne Ziel","url":""}]}""")
        assertEquals(listOf("Ort", "Kontakt"), menu.map { it.title })
        assertEquals("https://www.weyer-eifel.de/index.php/ort", menu[0].url)
        assertEquals(listOf("Erstens", "Plan"), menu[0].children.map { it.title })
        assertEquals("Tiefer", menu[0].children[0].children.single().title)
        assertTrue(Menu.parse("""{"menue":[]}""").isEmpty())
    }

    private fun b64(text: String) = Base64.getEncoder().encodeToString(text.toByteArray())

    @Test fun seite() {
        val url = "https://weyer-eifel.de/index.php/ort/beispiel"
        val page = Pages.parse("""<html><head><title>Beispiel - Ort</title><script src="/media/a.js"></script></head><body>
<nav id="sp-menu"><a href="/index.php">Menü</a></nav>
<div id="sp-component"><article class="item item-page"><div class="entry-header"><dl class="article-info"><dd>1. Januar</dd></dl><h2 itemprop="name"> Ein Beispiel </h2></div>
<div itemprop="articleBody">
<p style="color:red" onclick="x()" class="isSelectedEnd">Hallo <a href="/index.php/ort/zwei" target="_blank">weiter</a> und <a href="javascript:x()">nichts</a>.</p>
<p><img style="float:left" src="/images/a.jpg" width="900" data-path="x"><img src="https://weyer-eifel.de/" alt=""><img src="http://example.org/b.png"></p>
<p><joomla-hidden-mail is-link="1" is-email="1" first="${b64("post")}" last="${b64("example.org")}" text="x">Diese E-Mail-Adresse ist geschützt.</joomla-hidden-mail></p>
<script type="text/javascript" src="https://www.outdooractive.com/de/embed/123456/js?mw=false"></script>
<script src="https://widget.example.net/w.js"></script><script src="https://widget.example.net/w.js"></script><script>alert(1)</script>
<iframe src="https://www.youtube-nocookie.com/embed/abcDEF12345?si=x"></iframe><iframe src="https://wetter.example.com/karte?a=1&amp;b=2"></iframe>
<div id="sigplus_1" class="sigplus-gallery"><noscript class="sigplus-gallery"><ul><li><a class="sigplus-image" href="/images/g/Platz.jpg"><img class="sigplus-preview" src="/administrator/cache/preview/k.jpg" alt="Am Platz" srcset="/administrator/cache/preview/g.jpg 400w, /administrator/cache/preview/k.jpg 200w"></a><div class="sigplus-summary">Pate: Beispielverein</div><a class="sigplus-download" href="https://weyer-eifel.de/x?sigplus=1"></a></li></ul></noscript></div>
<table><tr><td>Zelle</td></tr></table><p> </p><form><input name="q"></form>
</div></article></div><footer>Fuß</footer></body></html>""", url)
        assertEquals("Ein Beispiel", page.title)
        val b = page.body
        for (gone in listOf("script", "alert", "onclick", "style=", "isSelectedEnd", "javascript", "Menü", "Fuß", "1. Januar", "example.org/b.png", "data-path", "width=", "<form", "geschützt", "sigplus", "noscript", "iframe", "target="))
            assertFalse("$gone in $b", b.contains(gone))
        assertTrue(b, b.contains("""<a href="https://weyer-eifel.de/index.php/ort/zwei">weiter</a>"""))
        assertTrue(b, b.contains("""<a href="https://weyer-eifel.de/images/a.jpg" class="x-bild"><img src="https://weyer-eifel.de/images/a.jpg" loading="lazy"></a>"""))
        assertTrue(b, b.contains("""<a href="mailto:post@example.org">post@example.org</a>"""))
        assertTrue(b, b.contains("https://weyer-eifel.de/administrator/cache/preview/g.jpg"))
        assertTrue(b, b.contains("""href="https://weyer-eifel.de/images/g/Platz.jpg""""))
        assertTrue(b, b.contains("Am Platz") && b.contains("Pate: Beispielverein"))
        assertTrue(b, b.contains("""<div class="x-scroll">"""))
        val links = Regex("""href="(weyer-extern:[^"]+)"""").findAll(b).map { Pages.externTarget(it.groupValues[1]) }.toList()
        assertEquals(listOf("https://www.outdooractive.com/de/r/123456", url, "https://www.youtube.com/watch?v=abcDEF12345", "https://wetter.example.com/karte?a=1&b=2").sorted(), links.map { it.orEmpty() }.sorted())
        assertNull(Pages.externTarget("weyer-extern:http%3A%2F%2Fexample.org"))
        assertNull(Pages.externTarget("https://example.org"))
    }

    @Test fun seiteOhneArtikel() {
        val page = Pages.parse("""<html><head><title>Ort - Weyer</title></head><body><div id="sp-component"><div class="blog"><div class="page-header"><h1>Ort</h1></div>
<div class="item"><h2><a href="/index.php/ort/a">Erster</a></h2><div itemprop="articleBody">Text eins</div></div><div class="item"><div itemprop="articleBody">Text zwei</div></div></div></div></body></html>""", "https://weyer-eifel.de/index.php/ort")
        assertEquals("Ort", page.title)
        assertTrue(page.body.contains("Text eins") && page.body.contains("Text zwei") && page.body.contains("Erster"))
        assertFalse(page.body.contains("<h1>"))
    }

    @Test fun abfallkalender() {
        val list = Waste.parse("""{"stand":"2027-01-01T04:17:02+01:00","termine":[
{"datum":"2027-01-08","art":"Leichtverpackungen"},{"datum":"2027-01-07","art":"Restabfall"},{"datum":"2027-01-07","art":"Bioabfall"},
{"datum":"2027-01-07","art":"Restabfall"},{"datum":"kaputt","art":"Restabfall"},{"datum":"2027-01-09","art":" "},"unsinn"]}""")
        assertEquals(2, list.size)
        assertEquals(LocalDate.of(2027, 1, 7), list[0].day)
        assertEquals(listOf("Bioabfall", "Restabfall"), list[0].kinds)
        assertEquals(listOf("Bioabfall", "Leichtverpackungen", "Restabfall"), Waste.kinds(list))
        val today = LocalDate.of(2027, 1, 7)
        assertEquals(listOf(listOf("Bioabfall"), listOf("Leichtverpackungen")), Waste.coming(list, today, setOf("Restabfall")).map { it.kinds })
        assertEquals(1, Waste.coming(list, today, setOf("Restabfall", "Bioabfall")).size)
        assertEquals(1, Waste.coming(list, today.plusDays(1), emptySet()).size)
        assertEquals(listOf("Heute", "Morgen", ""), listOf(0L, 1L, 2L).map { Waste.soon(today.plusDays(it), today) })
        assertEquals(listOf("Leichtverpackungen"), Waste.tomorrow(list, today, emptySet()))
        assertTrue(Waste.tomorrow(list, today, setOf("Leichtverpackungen")).isEmpty())
        assertTrue(Waste.tomorrow(list, today.plusDays(1), emptySet()).isEmpty())
        assertEquals(Duration.ofHours(6), WasteReminder.delay(LocalDateTime.of(2027, 1, 7, 12, 0)))
        assertEquals(Duration.ofHours(24), WasteReminder.delay(LocalDateTime.of(2027, 1, 7, 18, 0)))
        assertTrue(Waste.parse("""{"stand":null,"termine":[]}""").isEmpty())
        assertTrue(runCatching { Waste.parse("""{"fehler":"Daten zurzeit nicht verfügbar"}""") }.isFailure)
        assertTrue(runCatching { Waste.parse("<html>Wartung") }.isFailure)
    }

    @Test fun vereine() {
        val clubs = Clubs.parse("""{"stand":"2026-12-31T04:17:02+01:00","vereine":[
{"titel":"Musikverein","link":"https://www.weyer-eifel.de/index.php/ort/vereine/musikverein","bild":"https://www.weyer-eifel.de/images/Vereine/musik.jpg","termine":""},
{"titel":"Karnevalsverein","link":"http://www.weyer-eifel.de/index.php/ort/vereine/karnevalsverein","bild":"https://example.org/fremd.jpg","termine":"Karneval"},
{"titel":"Fremd","link":"https://example.org/verein","bild":"","termine":""},{"titel":"","link":"https://www.weyer-eifel.de/x"}]}""")
        assertEquals(listOf("Musikverein", "Karnevalsverein"), clubs.map { it.title })
        assertEquals("https://www.weyer-eifel.de/images/Vereine/musik.jpg", clubs[0].picture)
        assertEquals("https://www.weyer-eifel.de/index.php/ort/vereine/karnevalsverein", clubs[1].link)
        assertNull(clubs[1].picture)
        assertEquals("Karneval", clubs[1].category)
        assertTrue(runCatching { Clubs.parse("<html>Wartung") }.isFailure)
    }

    @Test fun wanderwege() {
        assertEquals("7,8 km · etwa 2 Std. · Rundweg", Route("A", 7.8, true, emptyList()).label)
        assertEquals("9,2 km · etwa 2 Std. 15 Min.", Route("B", 9.2, false, emptyList()).label)
        assertEquals("2,0 km · etwa 30 Min.", Route("C", 2.0, false, emptyList()).label)
        assertEquals("119,6 km · Fernwanderweg in Etappen", Route("D", 119.6, false, emptyList()).label)
    }

    /** Die mitgelieferten Daten müssen lesbar und in sich stimmig sein. */
    @Test fun mitgelieferteDaten() {
        val assets = File("src/main/assets")
        val places = Places.parse(File(assets, "orte.json").readText())
        val map = MapData.parse(File(assets, "karte.json").readText())
        assertEquals(19, places.stations.size)
        assertEquals(places.stations.size, places.stations.map { it.nr }.distinct().size)
        assertTrue(places.market.stands.size > 10)
        assertTrue(map.ways.size > 100 && map.houses.size > 100 && map.forest.isNotEmpty())
        assertTrue(map.pois.any { it.type == "bank" })
        val markers = Markers.stations(places.stations) { map.projection.spot(it.lat, it.lon) }
        assertEquals(13, markers.size)
        assertTrue(markers.map { it.label }.containsAll(listOf("1", "4", "5+6", "8+9", "10", "14+15", "16")))
        for (m in markers) assertTrue(m.label, m.spot.x in map.box[0]..map.box[2] && m.spot.y in map.box[1]..map.box[3])
        // Führer: jeder Verweis auf eine Kartenebene oder einen anderen Führer muss ein Ziel haben
        assertEquals(setOf(Guide.SIGHTS, Guide.HISTORY, Guide.ARRIVAL, Guide.BUS), places.guides.keys)
        for (guide in places.guides.values) for (entry in guide.entries) {
            assertTrue(entry.title, entry.map.isEmpty() || Layer.of(entry.map) != null)
            assertTrue(entry.title, entry.guide.isEmpty() || entry.guide in places.guides)
            assertTrue(entry.title, entry.link?.startsWith("https://") != false)
            assertTrue(entry.title, entry.phone.isEmpty() || Regex("""\+49\d{6,14}""").matches(entry.phone))
        }
        val sights = places.guides.getValue(Guide.SIGHTS).entries
        assertTrue(sights.size >= 4)
        for (e in sights) { val s = map.projection.spot(e.lat!!, e.lon!!); assertTrue(e.title, s.x in map.box[0]..map.box[2] && s.y in map.box[1]..map.box[3]) }
        assertTrue(Places.parse("""{"stationen":[],"troedel":{"titel":"","datum":"","zeit":"","staende":[]}}""").guides.isEmpty())
        assertTrue(map.routes.size >= 3)
        for (r in map.routes) assertTrue(r.name, r.km > 1 && r.parts.isNotEmpty() && r.parts.all { it.size >= 4 && it.size % 2 == 0 })
        assertTrue(map.pois.any { it.type == "bus" })
        for ((lat, lon) in places.market.stands) { val s = map.projection.spot(lat, lon); assertTrue(s.x in map.box[0]..map.box[2] && s.y in map.box[1]..map.box[3]) }
    }
}
