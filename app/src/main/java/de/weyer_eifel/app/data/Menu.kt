package de.weyer_eifel.app.data

import org.jsoup.Jsoup
import org.jsoup.nodes.Element

/** Ein Eintrag der Seitennavigation. */
data class MenuItem(val title: String, val url: String, val children: List<MenuItem> = emptyList())

/** Hauptmenü der Internetseite: So folgt die App neuen Seiten von selbst. */
object Menu {
    fun parse(html: String, url: String = Site.BASE): List<MenuItem> {
        val root = Jsoup.parse(html, url).selectFirst("#sp-menu ul.sp-megamenu-parent") ?: return emptyList()
        return items(root, url)
    }

    private fun items(list: Element, base: String): List<MenuItem> = list.children().filter { it.tagName() == "li" }.mapNotNull { li ->
        val a = li.children().firstOrNull { it.tagName() == "a" } ?: return@mapNotNull null
        val title = a.text().trim()
        val target = Site.absolute(a.attr("href"), base)
        val below = li.children().firstOrNull { it.tagName() == "div" }?.selectFirst("ul.sp-dropdown-items")?.let { items(it, base) }.orEmpty()
        if (title.isEmpty() || (target == null && below.isEmpty())) null else MenuItem(title, target ?: base, below)
    }

    /** Falls die Seite nicht erreichbar ist und noch nie geladen wurde. */
    val fallback = listOf(
        MenuItem("Ort", "${Site.BASE}/index.php/ort"),
        MenuItem("Geschichte", "${Site.BASE}/index.php/geschichte"),
        MenuItem("Tourismus", "${Site.BASE}/index.php/tourismus"),
        MenuItem("Kontakt", "${Site.BASE}/index.php/kontakt"),
    )
}
