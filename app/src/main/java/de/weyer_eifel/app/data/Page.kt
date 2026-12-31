package de.weyer_eifel.app.data

import java.net.URLDecoder
import java.net.URLEncoder
import java.util.Base64
import org.jsoup.Jsoup
import org.jsoup.nodes.Element

/** Eine Seite von weyer-eifel.de, für die Anzeige in der App aufbereitet: Überschrift und bereinigter Inhalt. */
data class Page(val title: String, val body: String)

/** Farben der App für die Seitenanzeige, als #RRGGBB. */
data class PageColors(val text: String, val background: String, val link: String, val line: String, val card: String)

/**
 * Holt aus einer Seite der Internetseite den Inhalt heraus: ohne Kopf, Menü, Skripte und fremde Einbettungen.
 * Fremde Inhalte (Karten, Videos, Wetter) werden nie von selbst geladen; an ihrer Stelle steht ein Verweis,
 * den die App erst nach Rückfrage im Browser öffnet (Adressen mit [EXTERN]).
 */
object Pages {
    const val EXTERN = "weyer-extern:"

    private const val REMOVE = "script, style, link, meta, noscript, form, input, button, select, textarea, object, embed, svg, canvas, audio, video, " +
        "#system-message-container, .article-info, .icons, .sigplus-download, .copyright, .jem-sort, .jem-removebutton, .pagination-wrapper, .visually-hidden, .sr-only, [class*=redim-cc], a[href*=\"rCH=\"]"

    fun parse(html: String, url: String): Page {
        val doc = Jsoup.parse(html, url)
        val area = doc.selectFirst("#sp-component") ?: doc.body()
        val article = area.select("[itemprop=articleBody]").singleOrNull()
        val heading = area.selectFirst("h2[itemprop=name], h2[itemprop=headline], h1[itemprop=name], h1[itemprop=headline], .page-header h1, .page-header h2, h1")
        val title = heading?.text()?.trim().orEmpty().ifEmpty { doc.title().substringBefore(" - ").trim() }
        val root = article ?: area
        if (article == null) heading?.remove()

        galleries(root, url)
        mails(root)
        embeds(root, url)
        root.select(REMOVE).remove()
        images(root, url)
        links(root, url)
        for (e in root.allElements) {
            for (a in e.attributes().asList().map { it.key }) {
                val keep = a in KEEP || (a == "class" && e.className().startsWith("x-"))
                if (!keep) e.removeAttr(a)
            }
        }
        for (table in root.select("table")) if (table.parents().none { it.tagName() == "table" }) table.wrap("<div class=\"x-scroll\"></div>")
        for (p in root.select("p, div, span")) if (p.children().isEmpty() && p.text().isBlank()) p.remove()
        return Page(title, root.html())
    }

    private val KEEP = setOf("href", "src", "alt", "title", "colspan", "rowspan", "id", "datetime", "start", "loading")

    /** Bildergalerien (sigplus) stehen in der Seite nur für Browser ohne Skripte; daraus wird ein einfaches Raster. */
    private fun galleries(root: Element, url: String) {
        for (gallery in root.select("div.sigplus-gallery")) {
            var source: Element = gallery
            if (gallery.select("a.sigplus-image").isEmpty()) {
                val hidden = gallery.select("noscript").joinToString("") { n -> if (n.children().isNotEmpty()) n.html() else n.data().ifEmpty { n.wholeText() } }
                source = Jsoup.parseBodyFragment(hidden, url).body()
            }
            val grid = Element("div").addClass("x-galerie")
            for (a in source.select("a.sigplus-image")) {
                val full = Site.absolute(a.attr("href"), url) ?: continue
                val img = a.selectFirst("img")
                val preview = img?.attr("srcset")?.split(',')?.map { it.trim() }?.firstOrNull { it.endsWith(" 400w") }?.substringBefore(' ')
                    ?: img?.attr("src").orEmpty()
                val small = Site.absolute(preview, url) ?: full
                val caption = img?.attr("alt")?.trim().orEmpty()
                val summary = a.parent()?.selectFirst(".sigplus-summary")?.text()?.trim().orEmpty()
                val item = grid.appendElement("a").attr("href", full).addClass("x-bild")
                item.appendElement("img").attr("src", small).attr("alt", caption).attr("loading", "lazy")
                if (caption.isNotEmpty()) item.appendElement("span").addClass("x-titel").text(caption)
                if (summary.isNotEmpty()) item.appendElement("small").addClass("x-text").text(summary)
            }
            if (grid.children().isEmpty()) gallery.remove() else gallery.replaceWith(grid)
        }
    }

    /** Joomla versteckt E-Mail-Adressen vor Sammlern; ohne Skripte bliebe nur ein Hinweistext. */
    private fun mails(root: Element) {
        for (m in root.select("joomla-hidden-mail")) {
            val address = runCatching {
                val first = String(Base64.getDecoder().decode(m.attr("first")), Charsets.UTF_8)
                val last = String(Base64.getDecoder().decode(m.attr("last")), Charsets.UTF_8)
                "$first@$last"
            }.getOrNull()?.takeIf { Regex("""[^\s@<>"']+@[^\s@<>"']+\.[^\s@<>"']+""").matches(it) }
            if (address == null) m.remove() else m.replaceWith(Element("a").attr("href", "mailto:$address").text(address))
        }
    }

    /** Einbettungen fremder Dienste durch einen Verweis ersetzen. */
    private fun embeds(root: Element, url: String) {
        for (frame in root.select("iframe")) {
            val src = Site.absolute(frame.attr("src").ifEmpty { frame.attr("data-src") }, url)
            if (src == null || !src.startsWith("https://")) { frame.remove(); continue }
            val video = Regex("""youtube(?:-nocookie)?\.com/embed/([\w-]{6,})""").find(src)?.groupValues?.get(1)
            if (video != null) frame.replaceWith(extern("https://www.youtube.com/watch?v=$video", "Video bei YouTube ansehen"))
            else frame.replaceWith(extern(src, "Inhalt von ${Site.host(src)} im Browser öffnen"))
        }
        val shown = mutableSetOf<String>()
        for (script in root.select("script[src]")) {
            val src = Site.absolute(script.attr("src"), url) ?: continue
            if (Site.isOwn(src) || !src.startsWith("https://")) continue
            val tour = Regex("""^(https://[\w.-]*outdooractive\.com/(?:[\w-]+/)?[a-z]{2})/embed/(\d+)/""").find(src)
            if (tour != null) {
                script.replaceWith(extern("${tour.groupValues[1]}/r/${tour.groupValues[2]}", "Tour mit Karte bei Outdooractive öffnen"))
            } else if (shown.add(Site.host(src))) {
                // Der Inhalt entsteht erst im Browser: dorthin führt der Verweis auf die Seite selbst
                script.replaceWith(extern(url, "Hier zeigt die Internetseite einen Inhalt von ${Site.host(src)}. Seite im Browser öffnen"))
            }
        }
    }

    private fun extern(target: String, text: String): Element =
        Element("p").addClass("x-extern").appendChild(Element("a").attr("href", EXTERN + URLEncoder.encode(target, "UTF-8")).text(text))

    /** Ziel eines Verweises aus [extern], sonst null. */
    fun externTarget(href: String): String? =
        if (href.startsWith(EXTERN)) runCatching { URLDecoder.decode(href.removePrefix(EXTERN), "UTF-8") }.getOrNull()?.takeIf { it.startsWith("https://") } else null

    private fun images(root: Element, url: String) {
        for (img in root.select("img")) {
            val src = Site.absolute(img.attr("data-src").ifEmpty { img.attr("src") }, url)
            // Nur verschlüsselt; eigene Adressen ohne Bildendung sind auf der Seite Platzhalter ohne Bild
            if (src == null || !src.startsWith("https://") || (Site.isOwn(src) && !Site.isImage(src))) { img.remove(); continue }
            img.attr("src", src).attr("loading", "lazy")
            if (img.parents().none { it.tagName() == "a" } && Site.isOwn(src)) {
                img.wrap("<a></a>")
                img.parent()?.attr("href", src)?.addClass("x-bild")
            }
        }
    }

    private fun links(root: Element, url: String) {
        for (a in root.select("a")) {
            val href = a.attr("href")
            if (href.startsWith(EXTERN)) continue
            val target = Site.absolute(href, url)
            val allowed = target != null && (target.startsWith("https://") || target.startsWith("http://") || target.startsWith("mailto:") || target.startsWith("tel:"))
            if (allowed) a.attr("href", target!!) else a.unwrap()
        }
    }

    /** Vollständiges Dokument für die Anzeige: eigenes Aussehen, keine Skripte, nur Bilder über verschlüsselte Verbindungen. */
    fun document(page: Page, c: PageColors): String = """<!doctype html>
<html lang="de"><head><meta charset="utf-8">
<meta name="viewport" content="width=device-width, initial-scale=1">
<meta http-equiv="Content-Security-Policy" content="default-src 'none'; img-src https:; style-src 'unsafe-inline'">
<style>
body{margin:0;padding:16px 16px 32px;font:17px/1.55 sans-serif;color:${c.text};background:${c.background};overflow-wrap:break-word}
h1{font-size:1.45em;line-height:1.25;margin:.1em 0 .7em}
h2{font-size:1.25em;line-height:1.3;margin:1.2em 0 .5em}
h3,h4,h5,h6{font-size:1.1em;line-height:1.3;margin:1.1em 0 .4em}
p{margin:.6em 0}
img{max-width:100%;height:auto;border-radius:10px}
a{color:${c.link}}
ul,ol{padding-left:1.3em}
hr{border:0;border-top:1px solid ${c.line}}
table{border-collapse:collapse}
td,th{padding:6px 8px;border:1px solid ${c.line};vertical-align:top;text-align:left}
.x-scroll{overflow-x:auto}
.x-galerie{display:grid;grid-template-columns:repeat(auto-fill,minmax(140px,1fr));gap:12px;margin:1em 0}
.x-galerie a{display:block;text-decoration:none;color:inherit;font-size:.85em;line-height:1.3}
.x-galerie img{width:100%;aspect-ratio:1;object-fit:cover;display:block;margin-bottom:4px}
.x-titel{display:block;font-weight:600}
.x-text{display:block;opacity:.75}
.x-extern{border:1px solid ${c.line};border-radius:12px;padding:12px 14px;background:${c.card}}
</style></head><body>
${if (page.title.isEmpty()) "" else "<h1>" + escape(page.title) + "</h1>"}
${cachedImages(page.body)}
</body></html>"""

    private val picture = Regex("""(<img\b[^>]*?\ssrc=")([^"]+)(")""")

    /** Bilder der Internetseite über den Zwischenspeicher laden ([Site.image]); Verweise auf das große Bild bleiben, wie sie sind. */
    fun cachedImages(body: String): String = picture.replace(body) { m ->
        m.groupValues[1] + Site.image(m.groupValues[2].replace("&amp;", "&")).replace("&", "&amp;") + m.groupValues[3]
    }

    private fun escape(text: String) = text.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")
}
