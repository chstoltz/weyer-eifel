package de.weyer_eifel.app

import de.weyer_eifel.app.data.Event
import de.weyer_eifel.app.data.Events
import de.weyer_eifel.app.data.Feed
import de.weyer_eifel.app.data.MapData
import de.weyer_eifel.app.data.Menu
import de.weyer_eifel.app.data.Pages
import de.weyer_eifel.app.data.Places
import de.weyer_eifel.app.data.Waste
import de.weyer_eifel.app.ui.Markers
import de.weyer_eifel.app.work.Reminders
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

    private val list = """<html><body><ul class="eventlist">
<li class="jem-event jem-row jem-odd1 event_id7 venue_id3" itemscope itemtype="https://schema.org/Event">
 <div class="jem-list-img"><div class="flyerimage"><a href="https://weyer-eifel.de/images/jem/events/plakat.jpg" class="flyermodal flyerimage"><img itemprop="image" src="https://weyer-eifel.de/images/jem/events/small/plakat.jpg" alt="x"></a></div></div>
 <div class="jem-event-details"><h4 title="Title: Musikabend"><span itemprop="name">Musikabend</span></h4>
 <div class="jem-list-row"><div class="jem-event-info" title="Date: 08.01.27, 19:00 Uhr"><span class="jem_date-1">08.01.27</span><meta itemprop="startDate" content="2027-01-08T19:00+00:00" /></div>
 <div class="jem-event-info" title="Venue: Dorfsaal" itemprop="location" itemscope itemtype="https://schema.org/Place"><span itemprop="name">Dorfsaal</span>
  <div itemprop="address" hidden><meta itemprop="streetAddress" content="Musterweg 1" /><meta itemprop="postalCode" content="12345" /><meta itemprop="addressLocality" content="Musterort" /></div></div>
 <div class="jem-event-info" title="Category: Konzert"><i class="fa fa-tag"></i> Konzert </div></div></div>
 <meta itemprop="url" content="https://weyer-eifel.de/index.php/termine/event/7:musikabend" /></li>
<li class="jem-event event_id3"><h4><span itemprop="name">Wandertag</span></h4><meta itemprop="startDate" content="2027-01-03" /></li>
<li class="jem-event event_id9"><h4><span itemprop="name">Ohne Datum</span></h4></li>
</ul></body></html>"""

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
    }

    @Test fun erinnerung() {
        val e = Events.parse(list)[1]
        assertEquals("Freitag, 8. Januar, 19:00 Uhr · Dorfsaal", Reminders.text(e))
        assertEquals(Duration.ofHours(6), Reminders.delay(e, LocalDateTime.of(2027, 1, 7, 12, 0)))
        assertEquals(Duration.ZERO, Reminders.delay(e, LocalDateTime.of(2027, 1, 8, 9, 0)))
        assertNull(Reminders.delay(e, LocalDateTime.of(2027, 1, 8, 19, 0)))
    }

    @Test fun menue() {
        val menu = Menu.parse("""<div id="sp-menu"><ul class="sp-megamenu-parent">
<li class="sp-menu-item sp-has-child"><a href="/index.php/ort">Ort</a><div class="sp-dropdown"><div class="sp-dropdown-inner"><ul class="sp-dropdown-items">
 <li class="sp-menu-item sp-has-child"><a href="/index.php/ort/a">Erstens</a><div class="sp-dropdown sp-dropdown-sub"><div><ul class="sp-dropdown-items"><li class="sp-menu-item"><a href="/index.php/ort/a/b">Tiefer</a></li></ul></div></div></li>
 <li class="sp-menu-item"><a href="/images/download/Plan.pdf" target="_blank">Plan</a></li></ul></div></div></li>
<li class="sp-menu-item"><a href="/index.php/kontakt">Kontakt</a></li><li class="sp-menu-item"><a href="#"></a></li></ul></div>""")
        assertEquals(listOf("Ort", "Kontakt"), menu.map { it.title })
        assertEquals("https://www.weyer-eifel.de/index.php/ort", menu[0].url)
        assertEquals(listOf("Erstens", "Plan"), menu[0].children.map { it.title })
        assertEquals("Tiefer", menu[0].children[0].children.single().title)
        assertTrue(Menu.parse("<p>nichts</p>").isEmpty())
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
        assertTrue(Waste.parse("""{"stand":null,"termine":[]}""").isEmpty())
        assertTrue(runCatching { Waste.parse("""{"fehler":"Daten zurzeit nicht verfügbar"}""") }.isFailure)
        assertTrue(runCatching { Waste.parse("<html>Wartung") }.isFailure)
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
        for ((lat, lon) in places.market.stands) { val s = map.projection.spot(lat, lon); assertTrue(s.x in map.box[0]..map.box[2] && s.y in map.box[1]..map.box[3]) }
    }
}
