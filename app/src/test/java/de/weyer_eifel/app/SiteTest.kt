package de.weyer_eifel.app

import de.weyer_eifel.app.data.Distance
import de.weyer_eifel.app.data.Projection
import de.weyer_eifel.app.data.ScanTarget
import de.weyer_eifel.app.data.Site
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
