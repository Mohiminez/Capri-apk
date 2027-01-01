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
    fun filters(ctx: Context, source: String): List<Filters.Node> = Filters.read((map(ask(ctx, source, "filters"))["items"] as? List<*>).orEmpty())

    /** [filters] is what [Filters.states] wrote; when given, the source is searched with them, with or without words. */
    fun browse(ctx: Context, source: String, query: String, page: Int, latest: Boolean = false, filters: String = ""): Pair<List<MangaSource.Found>, Boolean> {
        val m = map(ask(ctx, source, "browse", "\"page\":$page,\"latest\":$latest,\"query\":" + q(query) + if (filters.isEmpty()) "" else ",\"filters\":$filters"))
        return listing(m) to (m["next"] == true)
    }

    /** The sandbox's answer as cards. Named on purpose: title and address are both strings, and swapped they still compile. */
    internal fun listing(m: Map<String, Any?>) = items(m, "items").take(200).map {
        MangaSource.Found(title = text(it, "title", 300), ref = link(it) + "\t" + memo(it), cover = text(it, "cover"))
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
        text(m, "genre", 400).takeIf { it.isNotBlank() }?.let { s.genre = it }
        s.status = when ((m["status"] as? Double)?.toInt()) { 1 -> "ongoing"; 2, 4 -> "completed"; 5 -> "cancelled"; 6 -> "hiatus"; else -> "" }
        val chapters = items(m, "chapters").take(5000).map { c ->
            val url = link(c)
            val name = text(c, "name", 300)
            val n = (c["number"] as? Double)?.takeIf { !it.isNaN() && !it.isInfinite() } ?: -1.0
            Shelf.Chapter("c" + ShelfStore.idFor(url), name, if (n >= 0) n else number(name), url + "\t" + memo(c))
        }
        return Got(text(m, "cover"), chapters)
    }

    /** [base] is the site; [page] a series' own page when one was asked for. */
    class About(val base: String, val page: String, val latest: Boolean, val headers: List<Pair<String, String>>)
    private val abouts = java.util.concurrent.ConcurrentHashMap<String, About>()

    fun about(ctx: Context, source: String, ref: String = ""): About {
        if (ref.isEmpty()) abouts[source]?.let { return it }
        val m = map(ask(ctx, source, "about", if (ref.isEmpty()) "" else "\"url\":" + q(Shelf.key(ref)) + ",\"memo\":" + q(ref.substringAfter('\t', ""))))
        val heads = (m["headers"] as? List<*>).orEmpty().mapNotNull { h -> (h as? List<*>)?.let { p -> ((p.getOrNull(0) as? String) ?: return@mapNotNull null) to ((p.getOrNull(1) as? String) ?: return@mapNotNull null) } }
        return About(text(m, "base", 500), text(m, "page"), m["latest"] != false, heads.take(40)).also { if (ref.isEmpty()) abouts[source] = it }
    }

    /** What is known without asking the sandbox; null until the source was asked once. */
    fun known(source: String) = abouts[source]
    fun forgetAbout() = abouts.clear()

    private val PICTURE_HEADERS = setOf("referer", "origin", "user-agent", "accept", "accept-language", "cookie")

    private fun picture(b: ByteArray) = b.size > 12 && (b[0] == 0xFF.toByte() && b[1] == 0xD8.toByte() || b[0] == 0x89.toByte() && b[1] == 'P'.code.toByte() ||
        String(b, 0, 4, Charsets.ISO_8859_1).let { it == "RIFF" || it == "GIF8" } || String(b, 4, 8, Charsets.ISO_8859_1).startsWith("ftyp"))

    /**
     * A cover, asked for straight from Capri with the source's own headers: many sites refuse a picture asked without them, and going this
     * way, many covers can load at once. When that fails the source fetches it itself inside the sandbox.
     */
    fun coverBytes(ctx: Context, source: String, url: String): ByteArray? {
        val about = try { about(ctx, source) } catch (e: Exception) { Swallow.note(e); null }
        if (url.startsWith("http")) {
            val heads = about?.headers.orEmpty().filter { it.first.lowercase() in PICTURE_HEADERS }.toMutableList()
            if (heads.none { it.first.equals("referer", true) }) about?.base?.takeIf { it.isNotEmpty() }?.let { heads.add("Referer" to it.trimEnd('/') + "/") }
            val head = "{\"method\":\"GET\",\"url\":" + q(url) + ",\"headers\":[" + heads.joinToString(",") { "[" + q(it.first) + "," + q(it.second) + "]" } + "]}"
            val got = ExtNet.fetch(ExtWire(head), pass = { SitePass.find(ctx, pkg(source), it) })
            val code = (ModJson.readObject(got.header)?.get("code") as? Double)?.toInt()
            if (code == 200 && picture(got.body)) return got.body
        }
        return cover(ctx, source, url)?.takeIf { it.isNotEmpty() }
    }

    /** One choice a source offers. [type] is "switch", "list", "many" or "text". */
    class Setting(val key: String, val type: String, val title: String, val summary: String, val value: String, val on: Boolean, val chosen: List<String>,
                  val entries: List<String>, val values: List<String>)

    fun settings(ctx: Context, source: String): List<Setting> {
        val m = map(ask(ctx, source, "settings"))
        fun list(x: Map<*, *>, k: String) = (x[k] as? List<*>).orEmpty().filterIsInstance<String>().take(500).map { it.take(500) }
        return items(m, "items").take(100).map { Setting(text(it, "key", 200), text(it, "type", 10), text(it, "title", 300), text(it, "summary", 600), text(it, "value", 2000), it["on"] == true,
            list(it, "chosen"), list(it, "entries"), list(it, "values")) }
    }

    /** Saves one choice and restarts the sandbox, so parts of the source that read it once read it again. */
    fun choose(ctx: Context, source: String, key: String, value: String? = null, on: Boolean? = null, chosen: List<String>? = null) {
        val more = "\"key\":" + q(key) + when {
            on != null -> ",\"on\":$on"
            chosen != null -> ",\"chosen\":[" + chosen.joinToString(",") { q(it) } + "]"
            else -> ",\"value\":" + q(value.orEmpty())
        }
        val answer = ask(ctx, source, "set", more)
        val m = map(answer)
        val saved = m["saved"] as? Map<*, *> ?: return
        ExtStore.keepSettings(ctx, pkg(source), text(m, "file", 100), "{" + saved.entries.joinToString(",") { q(it.key.toString()) + ":" + ExtStore.json(it.value) } + "}")
        ExtClient.forget(ctx); forgetAbout(); NetDns.forget()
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
