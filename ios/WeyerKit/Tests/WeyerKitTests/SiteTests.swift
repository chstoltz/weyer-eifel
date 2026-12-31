import XCTest
@testable import WeyerKit

final class SiteTests: XCTestCase {
    func testEigeneAdressenWerdenErkanntUndVerschluesselt() {
        XCTAssertTrue(Site.isOwn("http://weyer-eifel.de"))
        XCTAssertTrue(Site.isOwn("https://www.weyer-eifel.de/index.php/termine"))
        XCTAssertFalse(Site.isOwn("https://weyer-eifel.de.example.org/"))
        XCTAssertFalse(Site.isOwn("https://example.org/?x=weyer-eifel.de"))
        XCTAssertFalse(Site.isOwn("ftp://weyer-eifel.de/"))
        XCTAssertEqual("https://weyer-eifel.de/a", Site.secure("http://weyer-eifel.de/a"))
        XCTAssertEqual("http://example.org/a", Site.secure("http://example.org/a"))
    }

    func testAbgerufenWerdenNurDieEigenenQuellen() {
        XCTAssertTrue(Site.isSource(Site.feed))
        for url in [Site.events, Site.menu, Site.places, Site.clubs, Site.waste] { XCTAssertTrue(Site.isSource(url)) }
        XCTAssertEqual("https://api.eifel.cloud/api.php?was=termine", Site.events)
        XCTAssertFalse(Site.isSource("https://api.eifel.cloud/api.php?was=anderes"))
        XCTAssertFalse(Site.isSource("https://example.org/api.php?was=abfall"))
    }

    func testVerweiseWerdenAufgeloest() {
        XCTAssertEqual("https://www.weyer-eifel.de/images/a%20b.jpg", Site.absolute("/images/a b.jpg"))
        XCTAssertEqual("https://weyer-eifel.de/index.php/x/z", Site.absolute("z", base: "https://weyer-eifel.de/index.php/x/y"))
        XCTAssertEqual("mailto:beispiel@example.org", Site.absolute("mailto:beispiel@example.org"))
        XCTAssertNil(Site.absolute("#oben"))
        XCTAssertNil(Site.absolute("javascript:void(0)"))
        XCTAssertNil(Site.absolute(""))
    }

    func testStartseiteBilderDokumente() {
        XCTAssertTrue(Site.isHome("http://weyer-eifel.de"))
        XCTAssertTrue(Site.isHome("https://www.weyer-eifel.de/index.php"))
        XCTAssertFalse(Site.isHome("https://www.weyer-eifel.de/index.php?format=feed"))
        XCTAssertFalse(Site.isHome("https://www.weyer-eifel.de/index.php/ort"))
        XCTAssertTrue(Site.isImage("https://weyer-eifel.de/images/Bild%20001.JPG"))
        XCTAssertFalse(Site.isImage("https://weyer-eifel.de/"))
        XCTAssertTrue(Site.isDocument("https://weyer-eifel.de/images/download/Kalender.pdf"))
        XCTAssertEqual("example.org", Site.host("https://www.example.org/x"))
    }

    func testQrCodes() {
        XCTAssertEqual(.home, ScanTarget.of("http://weyer-eifel.de"))
        XCTAssertEqual(.home, ScanTarget.of(" https://www.weyer-eifel.de/ "))
        XCTAssertEqual(.own("https://www.weyer-eifel.de/index.php/dorftroedel/informationen-fuer-besucher"), ScanTarget.of("http://www.weyer-eifel.de/index.php/dorftroedel/informationen-fuer-besucher"))
        XCTAssertEqual(.own("https://weyer-eifel.de/index.php/ort"), ScanTarget.of("weyer-eifel.de/index.php/ort"))
        XCTAssertEqual(.foreign("https://example.org/a"), ScanTarget.of("https://example.org/a"))
        XCTAssertEqual(.foreign("https://www.example.org"), ScanTarget.of("www.example.org"))
        XCTAssertEqual(.text("WIFI:S:Beispiel;;"), ScanTarget.of("WIFI:S:Beispiel;;"))
        XCTAssertEqual(.text("https://example.org/a b"), ScanTarget.of("https://example.org/a b"))
    }

    func testWasMitEinemVerweisGeschieht() {
        XCTAssertEqual(.reader("https://weyer-eifel.de/index.php/ort"), Site.action("http://weyer-eifel.de/index.php/ort"))
        XCTAssertEqual(.picture("https://weyer-eifel.de/images/a.jpg"), Site.action("https://weyer-eifel.de/images/a.jpg"))
        XCTAssertEqual(.document("https://weyer-eifel.de/images/Plan.pdf"), Site.action("https://weyer-eifel.de/images/Plan.pdf"))
        XCTAssertEqual(.home, Site.action("https://www.weyer-eifel.de/"))
        XCTAssertEqual(.dates, Site.action("https://www.weyer-eifel.de/index.php/termine/?x=1"))
        XCTAssertEqual(.reader("https://www.weyer-eifel.de/index.php/termine/event/7:musikabend"), Site.action("https://www.weyer-eifel.de/index.php/termine/event/7:musikabend"))
        XCTAssertEqual(.ask("https://example.org/a"), Site.action("https://example.org/a"))
        XCTAssertEqual(.ask("https://example.org/a?b=1&c=2"), Site.action("weyer-extern:https%3A%2F%2Fexample%2Eorg%2Fa%3Fb%3D1%26c%3D2"))
        XCTAssertEqual(.ignore, Site.action("weyer-extern:http%3A%2F%2Fexample.org"))
        XCTAssertEqual(.ignore, Site.action("file:///etc/passwd"))
        XCTAssertEqual(.mail("mailto:post@example.org"), Site.action("mailto:post@example.org"))
        XCTAssertEqual(.phone("tel:+49123"), Site.action("tel:+49123"))
    }

    func testLageUndEntfernung() {
        let p = Projection(50.5378, 6.6510)
        let a = p.spot(50.5378, 6.6510)
        let b = p.spot(50.5387, 6.6510)
        XCTAssertEqual(0, a.x, accuracy: 0.01)
        XCTAssertEqual(99.5, a.distance(b), accuracy: 1)
        XCTAssertEqual(50.5387, p.lat(b), accuracy: 1e-6)
        XCTAssertEqual(6.6510, p.lon(b), accuracy: 1e-6)
        XCTAssertEqual("100 m", Distance.text(99.5))
        XCTAssertEqual("1,4 km", Distance.text(1432))
    }

    func testKartenausschnitt() {
        let box = [-1000.0, -1000, 1000, 1000]
        var c = Camera()
        c.width = 400; c.height = 800
        c.fit([Spot(-100, 0), Spot(100, 50)], box)
        XCTAssertEqual(0, c.x, accuracy: 0.001)
        XCTAssertEqual(25, c.y, accuracy: 0.001)
        XCTAssertEqual(400.0 / 450, c.scale, accuracy: 0.001)
        // Der Punkt unter dem Finger bleibt beim Vergrößern liegen
        let before = c.screen(Spot(50, 60))
        c.zoom(2, ax: before.x, ay: before.y, box)
        let after = c.screen(Spot(50, 60))
        XCTAssertEqual(before.x, after.x, accuracy: 0.01)
        XCTAssertEqual(before.y, after.y, accuracy: 0.01)
        c.zoom(100, ax: 200, ay: 400, box)
        XCTAssertEqual(Camera.closest, c.scale)
        c.zoom(0.0001, ax: 200, ay: 400, box)
        XCTAssertEqual(0.2, c.scale, accuracy: 0.0001)
        // Norden ist oben
        XCTAssertLessThan(c.screen(Spot(0, 500)).y, c.screen(Spot(0, 0)).y)
    }

    func testZwischenspeicher() {
        XCTAssertEqual("https://api.eifel.cloud/api.php?was=seite&url=https%3A%2F%2Fweyer-eifel.de%2Findex.php%2Fa%3Fb%3D1", Site.cached("http://weyer-eifel.de/index.php/a?b=1"))
        XCTAssertEqual("https://api.eifel.cloud/api.php?was=bild&url=https%3A%2F%2Fwww.weyer-eifel.de%2Fimages%2Fa.JPG", Site.cached("https://www.weyer-eifel.de/images/a.JPG"))
        XCTAssertNil(Site.cached("https://www.weyer-eifel.de/images/plan.pdf"))
        XCTAssertNil(Site.cached("https://example.org/a.jpg"))
        XCTAssertEqual("https://example.org/a.jpg", Site.image("https://example.org/a.jpg"))
        XCTAssertEqual("https://www.weyer-eifel.de/index.php/x", Site.image("https://www.weyer-eifel.de/index.php/x"))
        XCTAssertTrue(Site.cached("https://www.weyer-eifel.de/")?.hasPrefix(Site.service) == true)
        XCTAssertEqual(#"<a href="https://weyer-eifel.de/a.jpg"><img alt="x" src="https://api.eifel.cloud/api.php?was=bild&amp;url=https%3A%2F%2Fweyer-eifel.de%2Fa.jpg" loading="lazy"></a><img src="https://example.org/b.png">"#,
                       Pages.cachedImages(#"<a href="https://weyer-eifel.de/a.jpg"><img alt="x" src="https://weyer-eifel.de/a.jpg" loading="lazy"></a><img src="https://example.org/b.png">"#))
    }

    func testMitteilungen() throws {
        XCTAssertEqual("00ab10ff", Push.token(Data([0x00, 0xab, 0x10, 0xff])))
        let on = try XCTUnwrap(JSONSerialization.jsonObject(with: Push.message(token: "ab12", on: true)) as? [String: Any])
        XCTAssertEqual(["weyer", "meldungen", "apns", "ab12"], ["app", "kanal", "art", "adresse"].map { on[$0] as? String })
        let off = try XCTUnwrap(JSONSerialization.jsonObject(with: Push.message(token: "ab12", on: false)) as? [String: Any])
        XCTAssertEqual(false, off["an"] as? Bool)
        XCTAssertEqual("ab12", off["adresse"] as? String)
        XCTAssertNil(off["kanal"])
        XCTAssertTrue(Site.push.hasPrefix("https://api.eifel.cloud/"))
        XCTAssertEqual("https://weyer-eifel.de/index.php/x", Push.link(["url": "http://weyer-eifel.de/index.php/x"]))
        XCTAssertNil(Push.link(["url": "https://example.org/"]))
        XCTAssertNil(Push.link(["aps": ["alert": "x"]]))
    }
}
