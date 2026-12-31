package app.capri.mobile

import android.content.Context
import java.io.File

// What the library asks an installed extension: a series with its chapters, a chapter's pages, a picture. "ext:package:sourceId" names
// the source. It blocks: worker threads only.
object ExtSeries {
    class Got(val cover: String, val chapters: List<Shelf.Chapter>)
    class Page(val index: Int, val url: String, val image: String)

    fun sourceKey(pkg: String, id: String) = "ext:$pkg:$id"
    private fun pkg(source: String) = source.split(':').getOrElse(1) { "" }
    private fun id(source: String) = source.substringAfterLast(':')
    private fun q(s: String) = Shelf.quote(s)

    private fun ask(ctx: Context, source: String, op: String, more: String = "") =
        ExtClient.ask(ctx, pkg(source), "{\"op\":\"$op\",\"source\":" + q(id(source)) + (if (more.isEmpty()) "" else ",$more") + "}")

    private fun map(w: ExtWire) = ModJson.readObject(w.header) ?: throw Exception("bad answer")
    private fun items(m: Map<String, Any?>, key: String) = (m[key] as? List<*>).orEmpty().mapNotNull { it as? Map<*, *> }
    // what comes out of the sandbox is kept short: it ends up in the library file and on screen
    private fun text(m: Map<*, *>, key: String, max: Int = 2000) = (m[key] as? String ?: "").take(max)
    /** A note the source wants back. Cutting it would break it, so an oversized one is left out. */
    private fun memo(m: Map<*, *>) = (m["memo"] as? String ?: "").takeIf { it.length <= 4000 && '\t' !in it } ?: ""
    private fun link(m: Map<*, *>) = text(m, "url").replace("\t", "")

    /** An empty [query] asks for the popular ones. The second value says whether there is another page. */
    fun browse(ctx: Context, source: String, query: String, page: Int, latest: Boolean = false): Pair<List<MangaSource.Found>, Boolean> {
        val m = map(ask(ctx, source, "browse", "\"page\":$page,\"latest\":$latest,\"query\":" + q(query)))
        return items(m, "items").take(200).map { MangaSource.Found(link(it) + "\t" + memo(it), text(it, "title", 300), text(it, "cover")) } to (m["next"] == true)
    }

    /** The number in a name like "Vol.2 Ch.13.5", for sources that do not say it. */
    fun number(name: String): Double {
        val after = Regex("(?i)(?:chapter|ch\\.|ch |episode|ep\\.|الفصل|فصل|#)\\s*(\\d+(?:\\.\\d+)?)").find(name)?.groupValues?.get(1)
        return (after ?: Regex("\\d+(?:\\.\\d+)?").findAll(name).lastOrNull()?.value)?.toDoubleOrNull() ?: -1.0
    }

    fun read(ctx: Context, source: String, ref: String, s: Shelf.Series): Got {
        val m = map(ask(ctx, source, "series", "\"url\":" + q(Shelf.key(ref)) + ",\"memo\":" + q(ref.substringAfter('\t', "")) + ",\"title\":" + q(s.title)))
        if (s.title.isBlank()) s.title = text(m, "title", 300)
        if (s.about.isBlank()) s.about = text(m, "about", 1500)
        if (s.author.isBlank()) s.author = text(m, "author", 120)
        s.status = when ((m["status"] as? Double)?.toInt()) { 1 -> "ongoing"; 2, 4 -> "completed"; 5 -> "cancelled"; 6 -> "hiatus"; else -> "" }
        val chapters = items(m, "chapters").take(5000).map { c ->
            val url = link(c)
            val name = text(c, "name", 300)
            val n = (c["number"] as? Double)?.takeIf { !it.isNaN() && !it.isInfinite() } ?: -1.0
            Shelf.Chapter("c" + ShelfStore.idFor(url), name, if (n >= 0) n else number(name), url + "\t" + memo(c))
        }
        return Got(text(m, "cover"), chapters)
    }

    fun cover(ctx: Context, source: String, url: String): ByteArray? = try { ask(ctx, source, "cover", "\"url\":" + q(url)).body } catch (e: Exception) { Swallow.note(e); null }

    fun pages(ctx: Context, source: String, c: Shelf.Chapter): List<Page> {
        val m = map(ask(ctx, source, "pages", "\"url\":" + q(Shelf.key(c.ref)) + ",\"memo\":" + q(c.ref.substringAfter('\t', "")) + ",\"name\":" + q(c.name)))
        return items(m, "pages").take(PageFiles.MAX_PAGES).map { Page((it["index"] as? Double)?.toInt() ?: 0, text(it, "url", 8000), text(it, "image", 8000)) }
    }

    fun picture(ctx: Context, source: String, page: Page, to: File): Boolean = try {
        val bytes = ask(ctx, source, "image", "\"index\":${page.index},\"url\":" + q(page.url) + ",\"image\":" + q(page.image)).body
        val part = File(to.path + ".part"); part.writeBytes(bytes); bytes.isNotEmpty() && part.renameTo(to)
    } catch (e: Exception) { Swallow.note(e); false }
}
