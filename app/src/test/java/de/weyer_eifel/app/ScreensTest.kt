package de.weyer_eifel.app

import android.content.Context
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onRoot
import androidx.test.core.app.ApplicationProvider
import com.github.takahirom.roborazzi.captureRoboImage
import de.weyer_eifel.app.data.Site
import de.weyer_eifel.app.data.Store
import de.weyer_eifel.app.ui.App
import de.weyer_eifel.app.ui.Layer
import de.weyer_eifel.app.ui.Nav
import de.weyer_eifel.app.ui.Screen
import de.weyer_eifel.app.ui.Tab
import de.weyer_eifel.app.ui.WeyerTheme
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Zeichnet die Bildschirme ohne Gerät nach app/build/bilder; im Runner werden sie als Artefakt aufbewahrt.
 * Die gezeigten Meldungen und Termine sind erfunden und liegen als „schon geladen“ auf dem Gerät: Es wird nichts abgerufen.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w411dp-h891dp-normal-long-notround-any-420dpi-keyshidden-nonav")
class ScreensTest {
    @get:Rule val rule = createAndroidComposeRule<ComponentActivity>()
    private lateinit var store: Store

    @Before fun daten() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        store = Store(context)
        // Als wäre gerade nach einer neuen Fassung gesehen worden: Der Test ruft nichts ab
        context.getSharedPreferences("weyer", Context.MODE_PRIVATE).edit().putLong("update-geprueft", System.currentTimeMillis()).commit()
        val day = LocalDate.now()
        fun date(plus: Long) = day.plusDays(plus).format(DateTimeFormatter.ISO_LOCAL_DATE)
        store.put(Site.FEED, """<?xml version="1.0" encoding="utf-8"?><rss version="2.0"><channel>
<item><title>Frühjahrsputz: Gemeinsam für ein sauberes Dorf</title><link>https://weyer-eifel.de/index.php/beispiel-1</link><pubDate>Mon, 28 Dec 2026 07:07:46 +0000</pubDate></item>
<item><title>Neue Bank am Aussichtspunkt eingeweiht</title><link>https://weyer-eifel.de/index.php/beispiel-2</link><pubDate>Sun, 27 Dec 2026 10:00:00 +0000</pubDate></item>
<item><title>Abfallkalender für das neue Jahr</title><link>https://weyer-eifel.de/index.php/beispiel-3</link><pubDate>Sat, 26 Dec 2026 09:00:00 +0000</pubDate></item>
<item><title>Rückblick auf das Dorffest</title><link>https://weyer-eifel.de/index.php/beispiel-4</link><pubDate>Fri, 25 Dec 2026 09:00:00 +0000</pubDate></item>
</channel></rss>""")
        fun event(id: Int, title: String, plus: Long, time: String, venue: String, category: String) = """<li class="jem-event event_id$id"><h4><span itemprop="name">$title</span></h4>
<meta itemprop="startDate" content="${date(plus)}$time" /><div itemprop="location"><span itemprop="name">$venue</span></div><div title="Category: $category">$category</div>
<meta itemprop="url" content="https://weyer-eifel.de/index.php/termine/event/$id:x" /></li>"""
        store.put(Site.EVENTS, "<html><body><ul>" + event(1, "Kneipenabend", 3, "T19:00+00:00", "Bürgerhaus", "Geselliges") + event(2, "Winterwanderung", 9, "T10:30+00:00", "Treffpunkt Kirche", "Sonstiges") +
            event(3, "Karnevalssitzung", 24, "T19:11+00:00", "Bürgerhaus", "Karneval") + event(4, "Dorfputz", 40, "", "Feuerwehrhaus", "Sonstiges") + event(5, "Frühlingskonzert", 75, "T18:00+00:00", "Kirche", "Konzert") + "</ul></body></html>")
        store.put(Site.WASTE, """{"stand":"${date(0)}T04:17:02+01:00","termine":[{"datum":"${date(0)}","art":"Bioabfall"},{"datum":"${date(1)}","art":"Restabfall"},
{"datum":"${date(1)}","art":"Restabfall 4wö"},{"datum":"${date(8)}","art":"Leichtverpackungen"},{"datum":"${date(15)}","art":"Papier Pappe Karton"},{"datum":"${date(40)}","art":"Grünschnitt"}]}""")
        store.put(Site.BASE + "/index.php", """<html><body><div id="sp-menu"><ul class="sp-megamenu-parent">
<li><a href="/index.php/ort">Ort</a><div><ul class="sp-dropdown-items"><li><a href="/index.php/ort/vereine">Vereine</a></li></ul></div></li>
<li><a href="/index.php/geschichte">Geschichte</a></li><li><a href="/index.php/tourismus">Tourismus</a></li></ul></div></body></html>""")
    }

    private fun shot(name: String, wait: String, start: (Nav) -> Unit) {
        rule.setContent { WeyerTheme { App(store, null, start) {} } }
        rule.waitUntil(10_000) { rule.onAllNodesWithText(wait, substring = true).fetchSemanticsNodes().isNotEmpty() }
        rule.waitForIdle()
        rule.onRoot().captureRoboImage("build/bilder/$name.png")
    }

    @Test fun aktuelles() = shot("1-aktuelles", "Frühjahrsputz") {}
    @Test fun termine() = shot("2-termine", "Karnevalssitzung") { it.tab = Tab.Dates }
    @Test fun entdecken() = shot("3-entdecken", "Geschichte") { it.tab = Tab.Discover }
    @Test fun service() = shot("4-service", "Abfallentsorgung") { it.tab = Tab.Service }
    @Test fun geschichtspfad() = shot("5-geschichtspfad", "Matronenstein") { it.open(Screen.Trail) }
    @Test fun karteGeschichtspfad() = shot("6-karte-geschichtspfad", "OpenStreetMap") { it.open(Screen.Karte(Layer.Trail)) }
    @Test fun karteTafel() = shot("7-karte-tafel", "Tafel des Geschichtspfads") { it.open(Screen.Karte(Layer.Trail, "4a")) }
    @Test fun karteBaenke() = shot("8-karte-baenke", "OpenStreetMap") { it.open(Screen.Karte(Layer.Rest)) }
    @Test fun karteTroedel() = shot("9-karte-troedel", "OpenStreetMap") { it.open(Screen.Karte(Layer.Market)) }
    @Test fun troedel() = shot("10-troedel", "Standkarte") { it.open(Screen.Market) }
    @Test fun ueber() = shot("11-ueber", "Datenschutz") { it.open(Screen.About) }
    @Test fun abfallkalender() = shot("14-abfallkalender", "Leichtverpackungen") { it.open(Screen.Pickups) }

    @Config(qualifiers = "+night")
    @Test fun dunkel() = shot("12-termine-dunkel", "Karnevalssitzung") { it.tab = Tab.Dates }

    @Config(qualifiers = "+night")
    @Test fun karteDunkel() = shot("13-karte-dunkel", "OpenStreetMap") { it.open(Screen.Karte(Layer.Trail)) }
}
