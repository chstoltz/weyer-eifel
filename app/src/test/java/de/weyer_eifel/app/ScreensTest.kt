package de.weyer_eifel.app

import android.content.Context
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onRoot
import androidx.test.core.app.ApplicationProvider
import com.github.takahirom.roborazzi.captureRoboImage
import de.weyer_eifel.app.data.Guide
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
        fun event(id: Int, title: String, plus: Long, time: String, venue: String, category: String) =
            """{"id":"$id","titel":"$title","beginn":"${date(plus)}$time","ende":"","ort":"$venue","adresse":"","art":"$category","link":"https://weyer-eifel.de/index.php/termine/event/$id:x","bild":"","vorschau":""}"""
        store.put(Site.EVENTS, """{"stand":"${date(0)}T04:17:02+01:00","termine":[""" + listOf(event(1, "Kneipenabend", 3, "T19:00", "Bürgerhaus", "Geselliges"), event(2, "Winterwanderung", 9, "T10:30", "Treffpunkt Kirche", "Sonstiges"),
            event(3, "Karnevalssitzung", 24, "T19:11", "Bürgerhaus", "Karneval"), event(4, "Dorfputz", 40, "", "Feuerwehrhaus", "Sonstiges"), event(5, "Frühlingskonzert", 75, "T18:00", "Kirche", "Konzert")).joinToString(",") + "]}")
        store.put(Site.WASTE, """{"stand":"${date(0)}T04:17:02+01:00","termine":[{"datum":"${date(0)}","art":"Bioabfall"},{"datum":"${date(1)}","art":"Restabfall"},
{"datum":"${date(1)}","art":"Restabfall 4wö"},{"datum":"${date(8)}","art":"Leichtverpackungen"},{"datum":"${date(15)}","art":"Papier Pappe Karton"},{"datum":"${date(40)}","art":"Grünschnitt"}]}""")
        store.put(Site.CLUBS, """{"stand":"${date(0)}T04:17:02+01:00","vereine":[
{"titel":"Musikverein","link":"https://www.weyer-eifel.de/index.php/ort/vereine/musikverein","bild":"","termine":""},
{"titel":"Karnevalsverein","link":"https://www.weyer-eifel.de/index.php/ort/vereine/karnevalsverein","bild":"","termine":"Karneval"},
{"titel":"Sportverein","link":"https://www.weyer-eifel.de/index.php/ort/vereine/sportverein","bild":"","termine":""}]}""")
        store.put(Site.MENU, """{"stand":"${date(0)}T04:17:02+01:00","menue":[
{"titel":"Ort","url":"https://www.weyer-eifel.de/index.php/ort","unter":[{"titel":"Vereine","url":"https://www.weyer-eifel.de/index.php/ort/vereine","unter":[]}]},
{"titel":"Geschichte","url":"https://www.weyer-eifel.de/index.php/geschichte","unter":[]},{"titel":"Tourismus","url":"https://www.weyer-eifel.de/index.php/tourismus","unter":[]}]}""")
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
    @Test fun sehenswertes() = shot("15-sehenswertes", "Kakushöhle") { it.open(Screen.Guide(Guide.SIGHTS)) }
    @Test fun geschichte() = shot("16-geschichte", "Erste Erwähnung") { it.open(Screen.Guide(Guide.HISTORY)) }
    @Test fun wanderwege() = shot("17-wanderwege", "Rundweg") { it.open(Screen.Hikes) }
    @Test fun karteWanderweg() = shot("18-karte-wanderweg", "OpenStreetMap") { it.open(Screen.Karte(Layer.Hiking, store.map.routes.first().name)) }
    @Test fun karteSehenswertes() = shot("19-karte-sehenswertes", "OpenStreetMap") { it.open(Screen.Karte(Layer.Sights, "Kakushöhle")) }
    @Test fun vereine() = shot("20-vereine", "Karnevalsverein") { it.open(Screen.Clubs) }
    @Test fun bus() = shot("21-bus", "Linie 830") { it.open(Screen.Guide(Guide.BUS)) }
    @Test fun abfallkalender() = shot("14-abfallkalender", "Leichtverpackungen") { it.open(Screen.Pickups) }

    @Config(qualifiers = "+night")
    @Test fun dunkel() = shot("12-termine-dunkel", "Karnevalssitzung") { it.tab = Tab.Dates }

    @Config(qualifiers = "+night")
    @Test fun karteDunkel() = shot("13-karte-dunkel", "OpenStreetMap") { it.open(Screen.Karte(Layer.Trail)) }
}
