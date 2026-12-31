package de.weyer_eifel.app.ui

import android.content.Context
import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Event
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Newspaper
import androidx.compose.material.icons.filled.OpenInBrowser
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import de.weyer_eifel.app.data.MenuItem
import de.weyer_eifel.app.data.Pages
import de.weyer_eifel.app.data.ScanTarget
import de.weyer_eifel.app.data.Site
import de.weyer_eifel.app.data.Store
import de.weyer_eifel.app.work.Updater

/** Was über den vier Reitern geöffnet sein kann. */
sealed interface Screen {
    data class Reader(val url: String) : Screen
    data class Picture(val url: String) : Screen
    data class Karte(val layer: Layer, val focus: String? = null) : Screen
    data object Trail : Screen
    data object Market : Screen
    data object Pickups : Screen
    data class Guide(val key: String) : Screen
    data object Hikes : Screen
    data object Clubs : Screen
    data object Scan : Screen
    data object About : Screen
    data class Section(val title: String, val items: List<MenuItem>) : Screen
}

enum class Tab(val label: String, val icon: ImageVector) {
    News("Aktuelles", Icons.Filled.Newspaper),
    Dates("Termine", Icons.Filled.Event),
    Discover("Entdecken", Icons.Filled.Explore),
    Service("Service", Icons.Filled.Info),
}

/** Wohin es geht: Stapel der geöffneten Ansichten und die Entscheidung, was mit einem Verweis geschieht. */
@Stable
class Nav(private val context: Context) {
    val stack = mutableStateListOf<Screen>()
    var tab by mutableStateOf(Tab.News)
    /** Fremde Adresse, für die gerade gefragt wird, ob sie im Browser geöffnet werden soll. */
    var ask by mutableStateOf<String?>(null)
    /** Text eines QR-Codes, der kein Verweis ist. */
    var note by mutableStateOf<String?>(null)
    /** Art, auf die die Terminliste gerade eingeschränkt ist; leer zeigt alle. */
    var category by mutableStateOf("")

    fun open(screen: Screen) { if (stack.lastOrNull() != screen) stack.add(screen) }
    fun back() { stack.removeLastOrNull() }
    /** Zurück zu einem der vier Bereiche. */
    fun home(to: Tab) { stack.clear(); tab = to }

    /** Verweis aus einer Seite, einer Meldung oder einem QR-Code. Eigene Seiten bleiben in der App, alles Fremde erst nach Rückfrage. */
    fun link(url: String) {
        val extern = Pages.externTarget(url)
        when {
            extern != null -> ask = extern
            url.startsWith(Pages.EXTERN) -> Unit
            url.startsWith("mailto:") -> context.view(url, Intent.ACTION_SENDTO)
            url.startsWith("tel:") -> context.view(url, Intent.ACTION_DIAL)
            !Site.isOwn(url) -> if (url.startsWith("https://") || url.startsWith("http://")) ask = url
            Site.isImage(url) -> open(Screen.Picture(Site.secure(url)))
            Site.isDocument(url) -> context.view(Site.secure(url))
            Site.isHome(url) -> { stack.clear(); tab = Tab.News }
            Site.secure(url).substringBefore('?').trimEnd('/').endsWith("/index.php/termine") -> { stack.clear(); tab = Tab.Dates }
            else -> open(Screen.Reader(Site.secure(url)))
        }
    }

    fun scanned(text: String) {
        back()
        when (val target = ScanTarget.of(text)) {
            ScanTarget.Home -> open(Screen.Trail)             // Diesen Code tragen die Tafeln des Geschichtspfads
            is ScanTarget.Own -> link(target.url)
            is ScanTarget.Foreign -> ask = target.url
            is ScanTarget.Text -> note = target.text
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun App(store: Store, link: String?, start: (Nav) -> Unit = {}, onLinkOpened: () -> Unit) {
    val context = LocalContext.current
    val nav = remember { Nav(context).also(start) }
    var tabName by rememberSaveable { mutableStateOf(nav.tab.name) }
    LaunchedEffect(Unit) { nav.tab = Tab.valueOf(tabName) }
    LaunchedEffect(nav.tab) { tabName = nav.tab.name }
    LaunchedEffect(link) { if (link != null) { nav.link(link); onLinkOpened() } }
    // Einmal am Tag nach einer neuen Fassung sehen; ohne Netz bleibt es still
    LaunchedEffect(Unit) { runCatching { Updater.check(context) } }
    BackHandler(nav.stack.isNotEmpty()) { nav.back() }
    BackHandler(nav.stack.isEmpty() && nav.tab != Tab.News) { nav.tab = Tab.News }

    val top = nav.stack.lastOrNull()
    if (top == Screen.Scan) {
        Scanner(onClose = nav::back, onFound = nav::scanned)
    } else {
        Scaffold(
            topBar = {
                TopAppBar(
                    title = { Text(title(top, nav.tab, store), maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    navigationIcon = { if (top != null) IconButton(onClick = nav::back) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Zurück") } },
                    actions = {
                        if (top is Screen.Reader) {
                            IconButton(onClick = { context.share(top.url) }) { Icon(Icons.Filled.Share, "Teilen") }
                            IconButton(onClick = { context.view(top.url) }) { Icon(Icons.Filled.OpenInBrowser, "Im Browser öffnen") }
                        }
                        if (top == null) IconButton(onClick = { nav.open(Screen.Scan) }) { Icon(Icons.Filled.QrCodeScanner, "QR-Code scannen") }
                    },
                )
            },
            bottomBar = {
                if (top == null) NavigationBar {
                    for (tab in Tab.entries) NavigationBarItem(selected = nav.tab == tab, onClick = { nav.tab = tab }, icon = { Icon(tab.icon, null) }, label = { Text(tab.label) })
                }
            },
        ) { padding ->
            Box(Modifier.fillMaxSize().padding(padding)) {
                when (top) {
                    null -> when (nav.tab) {
                        Tab.News -> News(store, nav)
                        Tab.Dates -> Dates(store, nav)
                        Tab.Discover -> Discover(store, nav)
                        Tab.Service -> Service(store, nav)
                    }
                    is Screen.Reader -> Reader(store, top.url, nav)
                    is Screen.Picture -> Picture(top.url)
                    is Screen.Karte -> MapScreen(store, top.layer, top.focus)
                    Screen.Trail -> Trail(store, nav)
                    Screen.Market -> Market(store, nav)
                    Screen.Pickups -> Pickups(store)
                    is Screen.Guide -> GuideScreen(store, top.key, nav)
                    Screen.Hikes -> Hikes(store, nav)
                    Screen.Clubs -> ClubList(store, nav)
                    Screen.About -> About(store, nav)
                    is Screen.Section -> SectionList(top, nav)
                    Screen.Scan -> Unit
                }
            }
        }
    }

    nav.ask?.let { url ->
        AlertDialog(
            onDismissRequest = { nav.ask = null },
            title = { Text("Im Browser öffnen?") },
            text = { Text("Dieser Verweis führt aus der App hinaus zu ${Site.host(url)}:\n\n$url") },
            confirmButton = { TextButton(onClick = { nav.ask = null; context.view(url) }) { Text("Öffnen") } },
            dismissButton = { TextButton(onClick = { nav.ask = null }) { Text("Abbrechen") } },
        )
    }
    nav.note?.let { text ->
        AlertDialog(
            onDismissRequest = { nav.note = null },
            title = { Text("Inhalt des QR-Codes") },
            text = { Text(text.take(600)) },
            confirmButton = { TextButton(onClick = { nav.note = null }) { Text("Schließen") } },
        )
    }
}

private fun title(top: Screen?, tab: Tab, store: Store): String = when (top) {
    null -> if (tab == Tab.News) "Weyer" else tab.label
    is Screen.Reader -> "Weyer"
    is Screen.Picture -> "Bild"
    is Screen.Karte -> top.layer.title
    Screen.Trail -> "Geschichtspfad"
    Screen.Market -> "Dorftrödel"
    Screen.Pickups -> "Abfallkalender"
    is Screen.Guide -> store.places.guides[top.key]?.title ?: "Weyer"
    Screen.Hikes -> "Wanderwege"
    Screen.Clubs -> "Vereine"
    Screen.About -> "Über die App"
    is Screen.Section -> top.title
    Screen.Scan -> ""
}
