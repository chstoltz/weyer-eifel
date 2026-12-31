package de.weyer_eifel.app

import de.weyer_eifel.app.data.Distance
import de.weyer_eifel.app.data.Pages
import de.weyer_eifel.app.data.Projection
import de.weyer_eifel.app.data.ScanTarget
import de.weyer_eifel.app.data.Site
import de.weyer_eifel.app.work.Push
import de.weyer_eifel.app.work.PushNote
import de.weyer_eifel.app.work.PushTarget
import de.weyer_eifel.app.work.Updater
import de.weyer_eifel.app.work.Version
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SiteTest {
    @Test fun eigeneAdressenWerdenErkanntUndVerschluesselt() {
        assertTrue(Site.isOwn("http://weyer-eifel.de"))
        assertTrue(Site.isOwn("https://www.weyer-eifel.de/index.php/termine"))
        assertFalse(Site.isOwn("https://weyer-eifel.de.example.org/"))
        assertFalse(Site.isOwn("https://example.org/?x=weyer-eifel.de"))
        assertFalse(Site.isOwn("ftp://weyer-eifel.de/"))
        assertEquals("https://weyer-eifel.de/a", Site.secure("http://weyer-eifel.de/a"))
        assertEquals("http://example.org/a", Site.secure("http://example.org/a"))
    }

    @Test fun abgerufenWerdenNurDieEigenenQuellen() {
        assertTrue(Site.isSource(Site.FEED))
        for (url in listOf(Site.EVENTS, Site.MENU, Site.PLACES, Site.CLUBS, Site.WASTE)) assertTrue(Site.isSource(url))
        assertEquals("https://api.eifel.cloud/api.php?was=termine", Site.EVENTS)
        assertFalse(Site.isSource("https://api.eifel.cloud/api.php?was=anderes"))
        assertFalse(Site.isSource("https://example.org/api.php?was=abfall"))
    }

    @Test fun verweiseWerdenAufgeloest() {
        assertEquals("https://www.weyer-eifel.de/images/a%20b.jpg", Site.absolute("/images/a b.jpg"))
        assertEquals("https://weyer-eifel.de/index.php/x/z", Site.absolute("z", "https://weyer-eifel.de/index.php/x/y"))
        assertEquals("mailto:beispiel@example.org", Site.absolute("mailto:beispiel@example.org"))
        assertNull(Site.absolute("#oben"))
        assertNull(Site.absolute("javascript:void(0)"))
        assertNull(Site.absolute(""))
    }

    @Test fun startseiteBilderDokumente() {
        assertTrue(Site.isHome("http://weyer-eifel.de"))
        assertTrue(Site.isHome("https://www.weyer-eifel.de/index.php"))
        assertFalse(Site.isHome("https://www.weyer-eifel.de/index.php?format=feed"))
        assertFalse(Site.isHome("https://www.weyer-eifel.de/index.php/ort"))
        assertTrue(Site.isImage("https://weyer-eifel.de/images/Bild%20001.JPG"))
        assertFalse(Site.isImage("https://weyer-eifel.de/"))
        assertTrue(Site.isDocument("https://weyer-eifel.de/images/download/Kalender.pdf"))
        assertEquals("example.org", Site.host("https://www.example.org/x"))
    }

    @Test fun qrCodes() {
        assertEquals(ScanTarget.Home, ScanTarget.of("http://weyer-eifel.de"))
        assertEquals(ScanTarget.Home, ScanTarget.of(" https://www.weyer-eifel.de/ "))
        assertEquals(ScanTarget.Own("https://www.weyer-eifel.de/index.php/dorftroedel/informationen-fuer-besucher"), ScanTarget.of("http://www.weyer-eifel.de/index.php/dorftroedel/informationen-fuer-besucher"))
        assertEquals(ScanTarget.Own("https://weyer-eifel.de/index.php/ort"), ScanTarget.of("weyer-eifel.de/index.php/ort"))
        assertEquals(ScanTarget.Foreign("https://example.org/a"), ScanTarget.of("https://example.org/a"))
        assertEquals(ScanTarget.Foreign("https://www.example.org"), ScanTarget.of("www.example.org"))
        assertEquals(ScanTarget.Text("WIFI:S:Beispiel;;"), ScanTarget.of("WIFI:S:Beispiel;;"))
        assertEquals(ScanTarget.Text("https://example.org/a b"), ScanTarget.of("https://example.org/a b"))
    }

    @Test fun fassungen() {
        assertEquals(BuildConfig.VERSION_CODE, Version.code(BuildConfig.VERSION_NAME))
        assertEquals(261200000, Version.code("2026.12-beta"))
        assertEquals(261200001, Version.code("v2026.12"))
        assertEquals(261200102, Version.code("2026.12.1.1-beta"))
        assertTrue(Version.code("2027.01")!! > Version.code("2026.12.999.49")!!)
        assertNull(Version.code("neu"))
        val json = """{"tag_name":"v2027.01.2","body":" Neu: Beispiel ","assets":[{"name":"quelle.zip","browser_download_url":"https://github.com/chstoltz/weyer-eifel/releases/download/v2027.01.2/quelle.zip"},
            {"name":"weyer-2027.01.2.apk","size":4100000,"digest":"sha256:ABCDEF","browser_download_url":"https://github.com/chstoltz/weyer-eifel/releases/download/v2027.01.2/weyer-2027.01.2.apk"}]}"""
        val r = Updater.parse(json)!!
        assertEquals("2027.01.2", r.name)
        assertEquals(270100201, r.code)
        assertEquals("abcdef", r.sha256)
        assertEquals("Neu: Beispiel", r.notes)
        assertTrue(Updater.isNewer(r, 261200000))
        assertFalse(Updater.isNewer(r, 270100201))
        assertFalse(Updater.isNewer(null, 1))
        assertNull(Updater.parse(json.replace("github.com/chstoltz/weyer-eifel", "example.org/x/y")))
        assertNull(Updater.parse("""{"tag_name":"v2027.01","assets":[]}"""))
        assertNull(Updater.parse(""))
    }

    @Test fun mitteilungen() {
        val n = Push.parse("""{"title":" Dorffest ","body":"Am Samstag","url":"http://weyer-eifel.de/index.php/x"}""")!!
        assertEquals(PushNote("Dorffest", "Am Samstag", "https://weyer-eifel.de/index.php/x"), n)
        assertNull(Push.parse("""{"title":"A","url":"https://example.org/"}""")!!.url)
        assertNull(Push.parse("""{"body":"ohne Titel"}"""))
        assertNull(Push.parse("kein JSON"))
        // Zwischenspeicher der eigenen Schnittstelle
        assertEquals("https://api.eifel.cloud/api.php?was=seite&url=https%3A%2F%2Fweyer-eifel.de%2Findex.php%2Fa%3Fb%3D1", Site.cached("http://weyer-eifel.de/index.php/a?b=1"))
        assertEquals("https://api.eifel.cloud/api.php?was=bild&url=https%3A%2F%2Fwww.weyer-eifel.de%2Fimages%2Fa.JPG", Site.cached("https://www.weyer-eifel.de/images/a.JPG"))
        assertNull(Site.cached("https://www.weyer-eifel.de/images/plan.pdf"))
        assertNull(Site.cached("https://example.org/a.jpg"))
        assertEquals("https://example.org/a.jpg", Site.image("https://example.org/a.jpg"))
        assertEquals("https://www.weyer-eifel.de/index.php/x", Site.image("https://www.weyer-eifel.de/index.php/x"))
        assertEquals("""<a href="https://weyer-eifel.de/a.jpg"><img alt="x" src="https://api.eifel.cloud/api.php?was=bild&amp;url=https%3A%2F%2Fweyer-eifel.de%2Fa.jpg" loading="lazy"></a><img src="https://example.org/b.png">""",
            Pages.cachedImages("""<a href="https://weyer-eifel.de/a.jpg"><img alt="x" src="https://weyer-eifel.de/a.jpg" loading="lazy"></a><img src="https://example.org/b.png">"""))
        val key = "B" + "a".repeat(86)
        assertEquals(key, Push.vapid("""{"app":"weyer","vapid":"$key","kanaele":["meldungen"]}"""))
        assertNull(Push.vapid("""{"vapid":"zu kurz"}"""))
        assertNull(Push.vapid("<html>Wartung"))
        val target = PushTarget("https://push.example.org/abc", "schluessel", "geheimnis")
        val on = JSONObject(Push.message(target, true))
        assertEquals(listOf("weyer", "meldungen", "web", target.url, "schluessel", "geheimnis"), listOf("app", "kanal", "art", "adresse", "p256dh", "auth").map { on.getString(it) })
        val off = JSONObject(Push.message(target, false))
        assertEquals(false, off.getBoolean("an"))
        assertEquals(target.url, off.getString("adresse"))
        assertTrue(!off.has("p256dh") && Site.PUSH.startsWith("https://api.eifel.cloud/"))
    }

    @Test fun lageUndEntfernung() {
        val p = Projection(50.5378, 6.6510)
        val a = p.spot(50.5378, 6.6510)
        val b = p.spot(50.5387, 6.6510)
        assertEquals(0f, a.x, 0.01f)
        assertEquals(99.5f, a.distance(b), 1f)
        assertEquals(50.5387, p.lat(b), 1e-6)
        assertEquals(6.6510, p.lon(b), 1e-6)
        assertEquals("100 m", Distance.text(99.5f))
        assertEquals("1,4 km", Distance.text(1432f))
    }
}
