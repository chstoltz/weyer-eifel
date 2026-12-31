import XCTest
@testable import WeyerKit

/// Aufbereitung der Inhalte; alle Beispiele sind erfunden und bilden nur den Aufbau der Internetseite nach.
final class ContentTests: XCTestCase {
    func testFeed() throws {
        let posts = try Feed.parse("""
        <?xml version="1.0" encoding="utf-8"?>
        <rss version="2.0" xmlns:atom="http://www.w3.org/2005/Atom"><channel><title>Beispiel</title>
        <item><title>Sommerfest &amp; Musik</title><link>https://weyer-eifel.de/index.php/sommerfest</link>
        <description><![CDATA[<p><img src="https://weyer-eifel.de/images/Aktuelles/fest.png" alt="" width="10"></p>]]></description>
        <pubDate>Wed, 30 Dec 2026 06:06:39 +0000</pubDate></item>
        <item><title>Ohne Bild</title><link>/index.php/ohne-bild</link><description><![CDATA[<p><img src="https://weyer-eifel.de/" alt=""></p>]]></description><pubDate>kaputt</pubDate></item>
        <item><title>Fremd</title><link>https://example.org/x</link></item>
        <item><title></title><link>https://weyer-eifel.de/index.php/leer</link></item>
        </channel></rss>
        """)
        XCTAssertEqual(2, posts.count)
        XCTAssertEqual("Sommerfest & Musik", posts[0].title)
        XCTAssertEqual("https://weyer-eifel.de/images/Aktuelles/fest.png", posts[0].image)
        XCTAssertEqual(1798610799, posts[0].date?.timeIntervalSince1970)
        XCTAssertEqual("https://www.weyer-eifel.de/index.php/ohne-bild", posts[1].link)
        XCTAssertNil(posts[1].image)
        XCTAssertNil(posts[1].date)
        XCTAssertThrowsError(try Feed.parse("<html><body>Wartung"))
    }

    private let list = """
    <html><body><ul class="eventlist">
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
    </ul></body></html>
    """

    func testTermine() throws {
        let events = try Events.parse(list)
        XCTAssertEqual(["Wandertag", "Musikabend"], events.map(\.title))
        let e = events[1]
        XCTAssertEqual("7", e.id)
        XCTAssertEqual(Day(2027, 1, 8), e.day)
        XCTAssertEqual(Moment(Day(2027, 1, 8), 19, 0), e.time)
        XCTAssertEqual("Dorfsaal", e.venue)
        XCTAssertEqual("Musterweg 1, 12345 Musterort", e.address)
        XCTAssertEqual("Konzert", e.category)
        XCTAssertEqual("https://weyer-eifel.de/index.php/termine/event/7:musikabend", e.link)
        XCTAssertEqual("https://weyer-eifel.de/images/jem/events/plakat.jpg", e.image)
        XCTAssertEqual("https://weyer-eifel.de/images/jem/events/small/plakat.jpg", e.thumb)
        XCTAssertNil(events[0].time)
        XCTAssertEqual("", events[0].venue)
    }

    func testErinnerung() throws {
        let e = try Events.parse(list)[1]
        XCTAssertEqual("Freitag, 8. Januar, 19:00 Uhr · Dorfsaal", Reminder.text(e))
        let day = Day(2027, 1, 7)
        XCTAssertEqual(Moment(day, 18, 0).date, Reminder.date(e, now: Moment(day, 12, 0).date))
        XCTAssertEqual(6 * 3600, Moment(day, 18, 0).date.timeIntervalSince(Moment(day, 12, 0).date))
        let late = Moment(Day(2027, 1, 8), 9, 0).date
        XCTAssertEqual(late, Reminder.date(e, now: late))
        XCTAssertNil(Reminder.date(e, now: Moment(Day(2027, 1, 8), 19, 0).date))
        XCTAssertEqual(Moment(Day(2027, 1, 8), 21, 0).date, Reminder.end(e))
        // 19 Uhr am Ort ist im Winter 18 Uhr Weltzeit
        XCTAssertEqual(1799431200, e.start.timeIntervalSince1970)
        XCTAssertEqual(Day(2027, 3, 1), Day(2027, 2, 28).adding(days: 1))
        XCTAssertNil(Day("2027-13-01"))
    }

    func testMenue() throws {
        let menu = try SiteMenu.parse("""
        <div id="sp-menu"><ul class="sp-megamenu-parent">
        <li class="sp-menu-item sp-has-child"><a href="/index.php/ort">Ort</a><div class="sp-dropdown"><div class="sp-dropdown-inner"><ul class="sp-dropdown-items">
         <li class="sp-menu-item sp-has-child"><a href="/index.php/ort/a">Erstens</a><div class="sp-dropdown sp-dropdown-sub"><div><ul class="sp-dropdown-items"><li class="sp-menu-item"><a href="/index.php/ort/a/b">Tiefer</a></li></ul></div></div></li>
         <li class="sp-menu-item"><a href="/images/download/Plan.pdf" target="_blank">Plan</a></li></ul></div></div></li>
        <li class="sp-menu-item"><a href="/index.php/kontakt">Kontakt</a></li><li class="sp-menu-item"><a href="#"></a></li></ul></div>
        """)
        XCTAssertEqual(["Ort", "Kontakt"], menu.map(\.title))
        XCTAssertEqual("https://www.weyer-eifel.de/index.php/ort", menu[0].url)
        XCTAssertEqual(["Erstens", "Plan"], menu[0].children.map(\.title))
        XCTAssertEqual(["Tiefer"], menu[0].children[0].children.map(\.title))
        XCTAssertEqual(["Übersicht", "Erstens", "Plan"], SiteMenu.below(menu[0]).map(\.title))
        XCTAssertTrue(try SiteMenu.parse("<p>nichts</p>").isEmpty)
    }

    private func b64(_ text: String) -> String { Data(text.utf8).base64EncodedString() }

    func testSeite() throws {
        let url = "https://weyer-eifel.de/index.php/ort/beispiel"
        let page = try Pages.parse("""
        <html><head><title>Beispiel - Ort</title><script src="/media/a.js"></script></head><body>
        <nav id="sp-menu"><a href="/index.php">Menü</a></nav>
        <div id="sp-component"><article class="item item-page"><div class="entry-header"><dl class="article-info"><dd>1. Januar</dd></dl><h2 itemprop="name"> Ein Beispiel </h2></div>
        <div itemprop="articleBody">
        <p style="color:red" onclick="x()" class="isSelectedEnd">Hallo <a href="/index.php/ort/zwei" target="_blank">weiter</a> und <a href="javascript:x()">nichts</a>. <a href="/index.php/ort/beispiel?rCH=2">A+</a></p>
        <p><img style="float:left" src="/images/a.jpg" width="900" data-path="x"><img src="https://weyer-eifel.de/" alt=""><img src="http://example.org/b.png"></p>
        <p><joomla-hidden-mail is-link="1" is-email="1" first="\(b64("post"))" last="\(b64("example.org"))" text="x">Diese E-Mail-Adresse ist geschützt.</joomla-hidden-mail></p>
        <script type="text/javascript" src="https://www.outdooractive.com/de/embed/123456/js?mw=false"></script>
        <script src="https://widget.example.net/w.js"></script><script src="https://widget.example.net/w.js"></script><script>alert(1)</script>
        <iframe src="https://www.youtube-nocookie.com/embed/abcDEF12345?si=x"></iframe><iframe src="https://wetter.example.com/karte?a=1&amp;b=2"></iframe>
        <div id="sigplus_1" class="sigplus-gallery"><noscript class="sigplus-gallery"><ul><li><a class="sigplus-image" href="/images/g/Platz.jpg"><img class="sigplus-preview" src="/administrator/cache/preview/k.jpg" alt="Am Platz" srcset="/administrator/cache/preview/g.jpg 400w, /administrator/cache/preview/k.jpg 200w"></a><div class="sigplus-summary">Pate: Beispielverein</div><a class="sigplus-download" href="https://weyer-eifel.de/x?sigplus=1"></a></li></ul></noscript></div>
        <table><tr><td>Zelle</td></tr></table><p> </p><form><input name="q"></form>
        </div></article></div><footer>Fuß</footer></body></html>
        """, url: url)
        XCTAssertEqual("Ein Beispiel", page.title)
        let b = page.body
        for gone in ["script", "alert", "onclick", "style=", "isSelectedEnd", "javascript", "Menü", "Fuß", "1. Januar", "example.org/b.png", "data-path", "width=", "<form", "geschützt", "sigplus", "noscript", "iframe", "target=", "rCH", "A+"] {
            XCTAssertFalse(b.contains(gone), "\(gone) in \(b)")
        }
        XCTAssertTrue(b.contains(#"<a href="https://weyer-eifel.de/index.php/ort/zwei">weiter</a>"#), b)
        XCTAssertTrue(b.contains(#"<a href="https://weyer-eifel.de/images/a.jpg" class="x-bild"><img src="https://weyer-eifel.de/images/a.jpg" loading="lazy" /></a>"#), b)
        XCTAssertTrue(b.contains(#"<a href="mailto:post@example.org">post@example.org</a>"#), b)
        XCTAssertTrue(b.contains("https://weyer-eifel.de/administrator/cache/preview/g.jpg"), b)
        XCTAssertTrue(b.contains(#"href="https://weyer-eifel.de/images/g/Platz.jpg""#), b)
        XCTAssertTrue(b.contains("Am Platz") && b.contains("Pate: Beispielverein"), b)
        XCTAssertTrue(b.contains(#"<div class="x-scroll">"#), b)
        var links: [String] = []
        var rest = b[...]
        while let r = rest.range(of: "href=\"weyer-extern:") {
            let tail = rest[r.upperBound...]
            let end = tail.firstIndex(of: "\"") ?? tail.endIndex
            links.append(Pages.externTarget("weyer-extern:" + tail[..<end]) ?? "")
            rest = tail[end...]
        }
        XCTAssertEqual(["https://www.outdooractive.com/de/r/123456", url, "https://www.youtube.com/watch?v=abcDEF12345", "https://wetter.example.com/karte?a=1&b=2"].sorted(), links.sorted())
        XCTAssertNil(Pages.externTarget("weyer-extern:http%3A%2F%2Fexample.org"))
        XCTAssertNil(Pages.externTarget("https://example.org"))
        let html = Pages.document(Page(title: "A < B", body: "<p>x</p>"), PageColors(text: "#111111", background: "#FFFFFF", link: "#0A4190", line: "#D0D6E3", card: "#F0F3FA"))
        XCTAssertTrue(html.contains("<h1>A &lt; B</h1>") && html.contains("default-src 'none'") && html.contains("a{color:#0A4190}"))
    }

    func testSeiteOhneArtikel() throws {
        let page = try Pages.parse("""
        <html><head><title>Ort - Weyer</title></head><body><div id="sp-component"><div class="blog"><div class="page-header"><h1>Ort</h1></div>
        <div class="item"><h2><a href="/index.php/ort/a">Erster</a></h2><div itemprop="articleBody">Text eins</div></div><div class="item"><div itemprop="articleBody">Text zwei</div></div></div></div></body></html>
        """, url: "https://weyer-eifel.de/index.php/ort")
        XCTAssertEqual("Ort", page.title)
        XCTAssertTrue(page.body.contains("Text eins") && page.body.contains("Text zwei") && page.body.contains("Erster"))
        XCTAssertFalse(page.body.contains("<h1>"))
    }

    func testAbfallkalender() throws {
        let list = try Waste.parse("""
        {"stand":"2027-01-01T04:17:02+01:00","termine":[
        {"datum":"2027-01-08","art":"Leichtverpackungen"},{"datum":"2027-01-07","art":"Restabfall"},{"datum":"2027-01-07","art":"Bioabfall"},
        {"datum":"2027-01-07","art":"Restabfall"},{"datum":"kaputt","art":"Restabfall"},{"datum":"2027-01-09","art":" "},"unsinn"]}
        """)
        XCTAssertEqual(2, list.count)
        XCTAssertEqual(Day(2027, 1, 7), list[0].day)
        XCTAssertEqual(["Bioabfall", "Restabfall"], list[0].kinds)
        XCTAssertEqual(["Bioabfall", "Leichtverpackungen", "Restabfall"], Waste.kinds(list))
        let today = Day(2027, 1, 7)
        XCTAssertEqual([["Bioabfall"], ["Leichtverpackungen"]], Waste.coming(list, today: today, hidden: ["Restabfall"]).map(\.kinds))
        XCTAssertEqual(1, Waste.coming(list, today: today, hidden: ["Restabfall", "Bioabfall"]).count)
        XCTAssertEqual(1, Waste.coming(list, today: today.adding(days: 1), hidden: []).count)
        XCTAssertEqual(["Heute", "Morgen", ""], [0, 1, 2].map { Waste.soon(today.adding(days: $0), today: today) })
        XCTAssertTrue(try Waste.parse(#"{"stand":null,"termine":[]}"#).isEmpty)
        XCTAssertThrowsError(try Waste.parse(#"{"fehler":"Daten zurzeit nicht verfügbar"}"#))
        XCTAssertThrowsError(try Waste.parse("<html>Wartung"))
    }

    /// Die mitgelieferten Daten (dieselben Dateien wie in der Android-App) müssen lesbar und in sich stimmig sein.
    func testMitgelieferteDaten() throws {
        let assets = URL(fileURLWithPath: #filePath).deletingLastPathComponent().appendingPathComponent("../../../../app/src/main/assets").standardizedFileURL
        let places = try Places.parse(Data(contentsOf: assets.appendingPathComponent("orte.json")))
        let map = try MapData.parse(Data(contentsOf: assets.appendingPathComponent("karte.json")))
        XCTAssertEqual(19, places.stations.count)
        XCTAssertEqual(19, Set(places.stations.map(\.nr)).count)
        XCTAssertGreaterThan(places.market.stands.count, 10)
        XCTAssertTrue(map.ways.count > 100 && map.houses.count > 100 && !map.forest.isEmpty)
        XCTAssertTrue(map.pois.contains { $0.type == "bank" })
        let markers = Markers.stations(places.stations, map.projection)
        XCTAssertEqual(13, markers.count)
        XCTAssertTrue(Set(["1", "4", "5+6", "8+9", "10", "14+15", "16"]).isSubset(of: Set(markers.map(\.label))))
        for m in markers { XCTAssertTrue(map.contains(m.spot), m.label) }
        for s in places.market.stands { XCTAssertTrue(map.contains(map.projection.spot(s.lat, s.lon))) }
        XCTAssertEqual(13, Markers.of(places, map, .trail).filter { $0.kind == .station }.count)
        XCTAssertTrue(Markers.of(places, map, .rest).contains { $0.kind == .bench })
        XCTAssertEqual(places.market.stands.count, Markers.of(places, map, .market).filter { $0.kind == .stand }.count)
        let labels = map.labels
        XCTAssertTrue(labels.contains { $0.name == "Burgring" })
        XCTAssertEqual(labels.count, Set(labels.map(\.name)).count)
        for l in labels { XCTAssertTrue(l.angle >= -90 && l.angle <= 90 && l.length > 0, l.name) }
    }
}
