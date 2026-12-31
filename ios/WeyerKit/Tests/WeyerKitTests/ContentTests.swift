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
    {"stand":"2026-12-31T04:17:02+01:00","termine":[
    {"id":"7","titel":"Musikabend","beginn":"2027-01-08T19:00","ende":"","ort":"Dorfsaal","adresse":"Musterweg 1, 12345 Musterort","art":"Konzert",
     "link":"https://weyer-eifel.de/index.php/termine/event/7:musikabend","bild":"https://weyer-eifel.de/images/jem/events/plakat.jpg","vorschau":"https://weyer-eifel.de/images/jem/events/small/plakat.jpg"},
    {"id":"3","titel":"Wandertag","beginn":"2027-01-03","ende":"","ort":"","adresse":"","art":"","link":"","bild":"","vorschau":"/index.php/kein-bild"},
    {"id":"9","titel":"Ohne Datum","beginn":""}]}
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
        XCTAssertTrue(Events.matches(e, "") && Events.matches(e, "musik DORFSAAL") && Events.matches(e, " konzert "))
        XCTAssertFalse(Events.matches(e, "musik kirche"))
        XCTAssertNil(events[0].link)
        XCTAssertNil(events[0].thumb)
        XCTAssertThrowsError(try Events.parse("<html><body>Wartung"))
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
        {"stand":"2026-12-31T04:17:02+01:00","menue":[
        {"titel":"Ort","url":"http://www.weyer-eifel.de/index.php/ort","unter":[
         {"titel":"Erstens","url":"https://www.weyer-eifel.de/index.php/ort/a","unter":[{"titel":"Tiefer","url":"https://www.weyer-eifel.de/index.php/ort/a/b","unter":[]}]},
         {"titel":"Plan","url":"https://www.weyer-eifel.de/images/download/Plan.pdf"}]},
        {"titel":"Kontakt","url":"https://www.weyer-eifel.de/index.php/kontakt","unter":[]},{"titel":"","url":"https://www.weyer-eifel.de/"},{"titel":"Ohne Ziel","url":""}]}
        """)
        XCTAssertEqual(["Ort", "Kontakt"], menu.map(\.title))
        XCTAssertEqual("https://www.weyer-eifel.de/index.php/ort", menu[0].url)
        XCTAssertEqual(["Erstens", "Plan"], menu[0].children.map(\.title))
        XCTAssertEqual(["Tiefer"], menu[0].children[0].children.map(\.title))
        XCTAssertEqual(["Übersicht", "Erstens", "Plan"], SiteMenu.below(menu[0]).map(\.title))
        XCTAssertTrue(try SiteMenu.parse(#"{"menue":[]}"#).isEmpty)
        XCTAssertThrowsError(try SiteMenu.parse("<p>nichts</p>"))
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
        XCTAssertEqual(["Leichtverpackungen"], Waste.tomorrow(list, today: today, hidden: []))
        XCTAssertTrue(Waste.tomorrow(list, today: today, hidden: ["Leichtverpackungen"]).isEmpty)
        XCTAssertTrue(Waste.tomorrow(list, today: today.adding(days: 1), hidden: []).isEmpty)
        // Mittags am 7.: Die Abfuhr vom 7. ist vorbei, an die vom 8. wird heute um 18 Uhr erinnert
        let reminders = Waste.reminders(list, now: Moment(today, 12, 0).date, hidden: [])
        XCTAssertEqual([Moment(today, 18, 0)], reminders.map(\.at))
        XCTAssertEqual([["Leichtverpackungen"]], reminders.map(\.kinds))
        XCTAssertTrue(Waste.reminders(list, now: Moment(today, 18, 0).date, hidden: []).isEmpty)
        XCTAssertTrue(try Waste.parse(#"{"stand":null,"termine":[]}"#).isEmpty)
        XCTAssertThrowsError(try Waste.parse(#"{"fehler":"Daten zurzeit nicht verfügbar"}"#))
        XCTAssertThrowsError(try Waste.parse("<html>Wartung"))
    }

    func testVereine() throws {
        let clubs = try Clubs.parse("""
        {"stand":"2026-12-31T04:17:02+01:00","vereine":[
        {"titel":"Musikverein","link":"https://www.weyer-eifel.de/index.php/ort/vereine/musikverein","bild":"https://www.weyer-eifel.de/images/Vereine/musik.jpg","termine":""},
        {"titel":"Karnevalsverein","link":"http://www.weyer-eifel.de/index.php/ort/vereine/karnevalsverein","bild":"https://example.org/fremd.jpg","termine":"Karneval"},
        {"titel":"Fremd","link":"https://example.org/verein","bild":"","termine":""},{"titel":"","link":"https://www.weyer-eifel.de/x"}]}
        """)
        XCTAssertEqual(["Musikverein", "Karnevalsverein"], clubs.map(\.title))
        XCTAssertEqual("https://www.weyer-eifel.de/images/Vereine/musik.jpg", clubs[0].picture)
        XCTAssertEqual("https://www.weyer-eifel.de/index.php/ort/vereine/karnevalsverein", clubs[1].link)
        XCTAssertNil(clubs[1].picture)
        XCTAssertEqual("Karneval", clubs[1].category)
        XCTAssertThrowsError(try Clubs.parse("<html>Wartung"))
    }

    func testWanderwege() {
        XCTAssertEqual("7,8 km · etwa 2 Std. · Rundweg", Route(name: "A", km: 7.8, round: true, parts: []).label)
        XCTAssertEqual("9,2 km · etwa 2 Std. 15 Min.", Route(name: "B", km: 9.2, round: false, parts: []).label)
        XCTAssertEqual("2,0 km · etwa 30 Min.", Route(name: "C", km: 2.0, round: false, parts: []).label)
        XCTAssertEqual("119,6 km · Fernwanderweg in Etappen", Route(name: "D", km: 119.6, round: false, parts: []).label)
        XCTAssertEqual([Spot(1, 2)], Route(name: "E", km: 1, round: false, parts: [[1, 2, 50, 2]]).spots(in: [0, 0, 10, 10]))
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
        // Führer: jeder Verweis auf eine Kartenebene oder einen anderen Führer muss ein Ziel haben
        XCTAssertEqual(Set([Guide.sights, Guide.history, Guide.arrival, Guide.bus]), Set(places.guides.keys))
        for guide in places.guides.values {
            for entry in guide.entries {
                XCTAssertTrue(entry.map.isEmpty || Layer.of(entry.map) != nil, entry.title)
                XCTAssertTrue(entry.guide.isEmpty || places.guides[entry.guide] != nil, entry.title)
                XCTAssertTrue(entry.link?.hasPrefix("https://") ?? true, entry.title)
                XCTAssertTrue(entry.phone.isEmpty || Pattern.groups(#"^\+49\d{6,14}$"#, in: entry.phone) != nil, entry.title)
            }
        }
        let sights = Markers.of(places, map, .sights).filter { $0.kind == .sight }
        XCTAssertEqual(places.guides[Guide.sights]?.entries.count, sights.count)
        XCTAssertTrue(sights.count >= 4)
        XCTAssertTrue(sights.contains { $0.ids == ["Kakushöhle"] && $0.text.hasSuffix(".") && !$0.text.hasSuffix("..") })
        XCTAssertTrue(Markers.of(places, map, .bus).contains { $0.kind == .stop })
        XCTAssertTrue(Markers.of(places, map, .hiking).allSatisfy { $0.kind == .parking })
        XCTAssertTrue(try Places.parse(Data(#"{"stationen":[],"troedel":{"titel":"","datum":"","zeit":"","staende":[]}}"#.utf8)).guides.isEmpty)
        XCTAssertTrue(map.routes.count >= 3)
        for r in map.routes { XCTAssertTrue(r.km > 1 && !r.parts.isEmpty && r.parts.allSatisfy { $0.count >= 4 && $0.count % 2 == 0 }, r.name) }
        let labels = map.labels
        XCTAssertTrue(labels.contains { $0.name == "Burgring" })
        XCTAssertEqual(labels.count, Set(labels.map(\.name)).count)
        for l in labels { XCTAssertTrue(l.angle >= -90 && l.angle <= 90 && l.length > 0, l.name) }
    }
}
