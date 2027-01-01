package app.capri.mobile

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.provider.OpenableColumns
import android.webkit.CookieManager
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

// The library on disk and on the network. Everything here blocks: call from a worker thread.
object ShelfStore {
    private val lock = Any()
    fun home(ctx: Context) = File(ctx.filesDir, "shelf")
    fun dir(ctx: Context, series: String) = File(home(ctx), series)
    fun chapterDir(ctx: Context, series: String, chapter: String) = File(dir(ctx, series), chapter)
    fun done(ctx: Context, series: String, chapter: String) = File(chapterDir(ctx, series, chapter), "done").also { it.mkdirs() }

    /** The translator's memory for this series. */
    fun book(ctx: Context, s: Shelf.Series) = FileBook(dir(ctx, s.id), Manga.about(s.title, s.genre, s.about))

    fun idFor(text: String): String = MessageDigest.getInstance("SHA-1").digest(text.toByteArray()).take(10).joinToString("") { "%02x".format(it.toInt() and 255) }

    fun load(ctx: Context, id: String): Shelf.Series? = synchronized(lock) {
        File(dir(ctx, id), "series.json").takeIf { it.isFile }?.let { Shelf.fromJson(it.readText()) }
    }

    private fun write(ctx: Context, s: Shelf.Series) {
        val d = dir(ctx, s.id).also { it.mkdirs() }
        val part = File(d, "series.part"); part.writeText(Shelf.toJson(s)); part.renameTo(File(d, "series.json"))
    }

    fun save(ctx: Context, s: Shelf.Series) = synchronized(lock) { write(ctx, s) }

    /** Changes a saved series without losing what another screen wrote meanwhile. */
    fun edit(ctx: Context, id: String, change: (Shelf.Series) -> Unit): Shelf.Series? = synchronized(lock) {
        val s = load(ctx, id) ?: return null
        change(s); write(ctx, s); s
    }

    fun all(ctx: Context): List<Shelf.Series> = home(ctx).listFiles().orEmpty().mapNotNull { load(ctx, it.name) }.sortedByDescending { it.opened }

    fun delete(ctx: Context, id: String) = synchronized(lock) { dir(ctx, id).deleteRecursively() }

    fun pages(ctx: Context, series: String, chapter: String): List<File> {
        val d = chapterDir(ctx, series, chapter)
        return File(d, "order.txt").takeIf { it.isFile }?.readLines()?.map { File(d, it) }?.filter { it.isFile }.orEmpty()
    }

    private fun setOrder(d: File, files: List<File>) {
        val part = File(d, "order.part"); part.writeText(files.joinToString("") { it.name + "\n" }); part.renameTo(File(d, "order.txt"))
    }

    fun cover(ctx: Context, s: Shelf.Series) = File(dir(ctx, s.id), "cover.jpg")

    /** A small cover from a picture file. */
    fun setCover(ctx: Context, series: String, from: File) {
        try {
            val o = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(from.path, o)
            if (o.outWidth <= 0) return
            var sample = 1
            while (o.outWidth / sample > 800) sample *= 2
            val whole = BitmapFactory.decodeFile(from.path, BitmapFactory.Options().apply { inSampleSize = sample }) ?: return
            // a long strip gives its top as the cover
            val h = minOf(whole.height, whole.width * 3 / 2)
            val top = if (h < whole.height) Bitmap.createBitmap(whole, 0, 0, whole.width, h) else whole
            val small = Bitmap.createScaledBitmap(top, 400, maxOf(1, 400 * top.height / top.width), true)
            File(dir(ctx, series).also { it.mkdirs() }, "cover.jpg").outputStream().use { small.compress(Bitmap.CompressFormat.JPEG, 88, it) }
        } catch (e: Throwable) { Swallow.note(e) }
    }

    private fun name(ctx: Context, u: Uri): String {
        try {
            ctx.contentResolver.query(u, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c -> if (c.moveToFirst()) return c.getString(0).orEmpty() }
        } catch (e: Exception) { Swallow.note(e) }
        return u.lastPathSegment.orEmpty()
    }

    /** Chapter files join the series their names point to; loose pictures together make one chapter. Returns the series touched. */
    fun import(ctx: Context, uris: List<Uri>, title: String = "", progress: (String) -> Unit = {}): List<Shelf.Series> {
        val named = uris.map { it to name(ctx, it) }
        val (pictures, archives) = named.partition { (u, n) -> n.substringAfterLast('.').lowercase() in setOf("jpg", "jpeg", "png", "webp") || ctx.contentResolver.getType(u)?.startsWith("image/") == true }
        val groups = ArrayList<Pair<String, List<Uri>>>()
        for ((u, n) in archives.sortedBy { Shelf.parseName(it.second).second }) groups.add(n to listOf(u))
        if (pictures.isNotEmpty()) groups.add(pictures.first().second to pictures.map { it.first })
        val touched = LinkedHashMap<String, Shelf.Series>()
        for ((n, group) in groups) {
            // picture names are camera or screenshot names, not titles and chapter numbers
            val loose = group.first() in pictures.map { it.first }
            val (named0, number0) = Shelf.parseName(n)
            val number = if (loose) -1.0 else number0
            val guess = if (loose && Regex("(?i)^(img|screenshot|photo|pxl|dsc|image|page)?[\\s\\-]*\\d*.{0,3}$").matches(named0)) "" else named0
            val wanted = title.ifBlank { guess }.ifBlank { L.t("My manga", "مانجتي") }
            val id = "f" + idFor(wanted.lowercase())
            val s = load(ctx, id) ?: Shelf.Series(id, wanted, "files", "", added = System.currentTimeMillis())
            val cid = "c" + idFor(n + group.size + group.first().toString())
            val d = chapterDir(ctx, id, cid).also { it.deleteRecursively(); it.mkdirs() }
            val files = ArrayList<File>()
            progress(wanted)
            try { for (u in group) PageFiles.add(ctx, u, d, files) } catch (e: Throwable) { Swallow.note(e) }
            if (files.isEmpty()) { d.deleteRecursively(); continue }
            setOrder(d, files)
            s.chapters.removeAll { it.id == cid }
            val at = if (number >= 0) number else (s.chapters.maxOfOrNull { it.number } ?: 0.0) + 1
            s.chapters.add(Shelf.Chapter(cid, "", at, "", pages = files.size))
            s.opened = System.currentTimeMillis()
            if (!cover(ctx, s).isFile) setCover(ctx, id, files.first())
            save(ctx, s); touched[id] = s
        }
        return touched.values.toList()
    }

    fun size(ctx: Context, series: String, chapter: String? = null): Long =
        (if (chapter == null) dir(ctx, series) else chapterDir(ctx, series, chapter)).walkBottomUp().filter { it.isFile }.sumOf { it.length() }

    /** Removes a downloaded chapter's pictures. Chapters that came from your files are the only copy, so they stay. */
    fun freeChapter(ctx: Context, series: String, chapter: String) {
        val s = load(ctx, series) ?: return
        if (s.source == "files") return
        chapterDir(ctx, series, chapter).deleteRecursively()
        edit(ctx, series) { x -> x.chapters.firstOrNull { it.id == chapter }?.let { it.translated = false; it.pages = 0; it.at = 0 } }
    }

    /** The library list, repositories and installed sources. Page pictures are not included. */
    fun backup(ctx: Context, prefs: Prefs): String = "{\"capriManga\":1,\"repos\":" + Shelf.quote(prefs.getS("mangaRepos", "")) + ",\"sources\":" + Shelf.quote(prefs.getS("mangaSources", "")) + ",\"extRepos\":" + Shelf.quote(prefs.getS("mangaExtRepos", "")) +
        ",\"books\":[" + all(ctx).joinToString(",") { s -> val b = book(ctx, s); "[" + listOf(s.id, b.names, b.cast, b.note).joinToString(",") { Shelf.quote(it) } + "]" } +
        "],\"series\":[" + all(ctx).joinToString(",") { Shelf.quote(Shelf.toJson(it)) } + "]}"

    /** Returns how many series came back, or -1 when the file is not a backup. Existing series keep their chapters and gain the reading state. */
    fun restore(ctx: Context, prefs: Prefs, text: String): Int {
        val m = ModJson.readObject(text) ?: return -1
        if (m["capriManga"] == null) return -1
        for (r in (m["repos"] as? String).orEmpty().lines().filter { it.startsWith("http") }) try { addRepo(ctx, prefs, r) } catch (e: Exception) { Swallow.note(e) }
        (m["sources"] as? String).orEmpty().split(',').filter { it.isNotEmpty() }.forEach { setInstalled(prefs, it, true) }
        val stores = (ExtStore.repos(prefs) + (m["extRepos"] as? String).orEmpty().lines().filter { it.startsWith("http") }).distinct()
        prefs.putS("mangaExtRepos", stores.joinToString("\n"))
        var n = 0
        for (entry in (m["series"] as? List<*>).orEmpty()) {
            val s = Shelf.fromJson(entry as? String ?: continue) ?: continue
            val now = load(ctx, s.id)
            if (now == null) {
                // pictures of imported files are not in a backup, so such a series could not be opened
                if (s.source == "files") continue
                s.chapters.forEach { it.translated = false; it.pages = 0 }
                save(ctx, s)
            } else edit(ctx, s.id) { x ->
                for (c in s.chapters) x.chapters.firstOrNull { it.id == c.id }?.let { it.read = it.read || c.read; it.mark = it.mark || c.mark; if (c.opened > it.opened) { it.opened = c.opened; it.at = c.at } }
                if (x.category.isEmpty()) x.category = s.category
            }
            n++
        }
        // the translator's names and notes, only where this phone has none of its own yet
        for (entry in (m["books"] as? List<*>).orEmpty().filterIsInstance<List<*>>()) {
            val p = entry.map { it as? String ?: "" }
            if (p.size < 4) continue
            val s = all(ctx).firstOrNull { it.id == p[0] } ?: continue       // only ids this library really has name a folder
            val b = book(ctx, s)
            if (b.names.isEmpty()) b.names = p[1]
            if (b.cast.isEmpty()) b.cast = p[2]
            if (b.note.isEmpty()) b.note = p[3]
        }
        return n
    }

    // ---- the network ----

    private fun request(ctx: Context, address: String, referer: String, cookies: Boolean = true): ByteArray {
        var at = address
        // redirects are followed by hand, so every step passes the gatekeeper
        repeat(6) {
            NetGate.check(at)
            val url = URL(at)
            val c = url.openConnection() as HttpURLConnection
            c.instanceFollowRedirects = false
            c.connectTimeout = 15000; c.readTimeout = 30000
            val host = url.host.lowercase()
            val dex = listOf("mangadex.org", "mangadex.network").any { host == it || host.endsWith(".$it") }
            // MangaDex asks for an honest name; other sites expect a browser
            c.setRequestProperty("User-Agent", if (dex) "Capri/0.8.2 (Android reader)" else WebSettings.getDefaultUserAgent(ctx))
            if (referer.startsWith("http") && !dex) c.setRequestProperty("Referer", referer)
            if (!dex && cookies) CookieManager.getInstance().getCookie(at)?.let { c.setRequestProperty("Cookie", it) }
            val code = c.responseCode
            if (code in 300..399) {
                val to = c.getHeaderField("Location") ?: throw HttpErr(code, "HTTP $code")
                c.disconnect()
                at = URL(url, to).toString()
            } else {
                if (code !in 200..299) throw HttpErr(code, "HTTP $code")
                return c.inputStream.use { Zips.readCapped(it, PageFiles.MAX_FILE, strict = true) }
            }
        }
        throw java.io.IOException("too many redirects")
    }

    fun bytes(ctx: Context, address: String): ByteArray = request(ctx, address, "", cookies = false)

    fun text(ctx: Context, address: String): String = String(request(ctx, address, ""))

    fun picture(ctx: Context, address: String, referer: String, to: File): Boolean = try {
        val part = File(to.path + ".part"); part.writeBytes(request(ctx, address, referer)); part.renameTo(to)
    } catch (e: Exception) { Swallow.note(e); false }

    /** Loads a page like the browser does (scripts and all), then runs [js] on it. Never call from the main thread. */
    @SuppressLint("SetJavaScriptEnabled")
    fun scrape(ctx: Context, address: String, js: String): String {
        if (!NetGate.allowedUrl(address)) return ""
        val main = Handler(Looper.getMainLooper())
        val latch = CountDownLatch(1)
        var result = ""
        var web: WebView? = null
        main.post {
            try {
                val w = WebView(ctx.applicationContext)
                web = w
                w.settings.javaScriptEnabled = true; w.settings.domStorageEnabled = true
                w.settings.allowFileAccess = false; w.settings.allowContentAccess = false
                w.layout(0, 0, 1080, 2200)
                var asked = false
                w.webViewClient = object : WebViewClient() {
                    override fun onPageFinished(v: WebView, url: String) {
                        if (asked) return
                        asked = true
                        // a moment for the page to fill itself in
                        main.postDelayed({
                            if (web != null) v.evaluateJavascript(js) { raw ->
                                try { result = org.json.JSONArray("[$raw]").getString(0) } catch (e: Exception) { Swallow.note(e) }
                                latch.countDown()
                            }
                        }, 2500L)
                    }
                }
                w.loadUrl(address)
            } catch (e: Throwable) { Swallow.note(e); latch.countDown() }
        }
        latch.await(40, TimeUnit.SECONDS)
        main.post { web?.destroy(); web = null }
        return result
    }

    // ---- repositories ----

    fun repos(prefs: Prefs) = prefs.getS("mangaRepos", "").lines().filter { it.startsWith("http") }
    private fun repoFile(ctx: Context, address: String) = File(ctx.filesDir, "mangaRepo-" + idFor(address) + ".json")

    /** Fetches a repository's list and keeps it. Returns how many sources it holds. */
    fun addRepo(ctx: Context, prefs: Prefs, address: String): Int {
        val body = text(ctx, address)
        val n = MangaSource.parseRepo(body).size
        if (n > 0) { repoFile(ctx, address).writeText(body); prefs.putS("mangaRepos", (repos(prefs) - address + address).joinToString("\n")) }
        return n
    }

    fun removeRepo(ctx: Context, prefs: Prefs, address: String) { repoFile(ctx, address).delete(); prefs.putS("mangaRepos", (repos(prefs) - address).joinToString("\n")) }

    fun available(ctx: Context, prefs: Prefs, address: String? = null): List<MangaSource.Def> =
        (if (address != null) listOf(address) else repos(prefs)).flatMap { r -> repoFile(ctx, r).takeIf { it.isFile }?.let { MangaSource.parseRepo(it.readText()) }.orEmpty() }.distinctBy { it.id }

    fun installed(ctx: Context, prefs: Prefs): List<MangaSource.Def> {
        val on = prefs.getS("mangaSources", "").split(',').toSet()
        return available(ctx, prefs).filter { it.id in on }
    }

    fun setInstalled(prefs: Prefs, id: String, on: Boolean) {
        val now = prefs.getS("mangaSources", "").split(',').filter { it.isNotEmpty() && it != id }
        prefs.putS("mangaSources", (if (on) now + id else now).joinToString(","))
    }

    private fun def(ctx: Context, id: String) = available(ctx, Prefs(ctx)).firstOrNull { it.id == id }

    // ---- series from the network ----

    private fun dexFeed(ctx: Context, ref: String): List<Shelf.Chapter> {
        val id = ref.substringBefore('|'); val lang = ref.substringAfter('|', "en")
        val out = ArrayList<Shelf.Chapter>()
        var offset = 0
        do {
            val body = text(ctx, MangaSource.feedUrl(id, lang, offset))
            out.addAll(MangaSource.parseFeed(body))
            offset += 500
            val more = offset < MangaSource.total(body) && offset < 3000
            if (more) Thread.sleep(300)
        } while (more)
        return out
    }

    private fun webSeries(ctx: Context, source: String, address: String): MangaSource.Page {
        val d = if (source == "web") null else def(ctx, source) ?: throw Exception(L.t("That source was removed.", "هالمصدر انحذف."))
        return MangaSource.parseSeries(scrape(ctx, address, MangaSource.seriesJs(d))) { "c" + idFor(it) }
    }

    /** Adds (or refreshes) a series found online. Null when it has no chapters. */
    fun follow(ctx: Context, source: String, ref: String, title: String, coverUrl: String): Shelf.Series? {
        val ext = source.startsWith("ext:")
        val id = "s" + idFor("$source:${Shelf.key(ref)}")
        val old = load(ctx, id)
        val s = old ?: Shelf.Series(id, title, source, ref, added = System.currentTimeMillis())
        var picture = if (ext) "" else coverUrl       // an extension's addresses are never fetched with the browser's cookies
        var extCover: ByteArray? = null
        val found = if (ext) ExtSeries.read(ctx, source, ref, s).also { got -> if (got.cover.isNotEmpty() && !cover(ctx, s).isFile) extCover = ExtSeries.coverBytes(ctx, source, got.cover) }.chapters
        else if (source == "mangadex") dexFeed(ctx, ref) else webSeries(ctx, source, ref).also { p ->
            if (s.title.isBlank()) s.title = p.title
            if (picture.isBlank()) picture = p.cover
            if (s.about.isBlank()) s.about = p.about
        }.chapters
        // the description and author are a nicety: never fail a follow over them
        if (source == "mangadex" && s.about.isBlank()) try {
            val info = MangaSource.parseInfo(text(ctx, MangaSource.infoUrl(ref.substringBefore('|'))))
            s.about = info.about; s.author = info.author; s.status = info.status
        } catch (e: Exception) { Swallow.note(e) }
        if (found.isEmpty() && old == null) return null
        val stamp = if (old != null) System.currentTimeMillis() else 0L
        val added = Shelf.merge(s, found, stamp, !ext)
        if (ext) Shelf.place(s, found)
        if (old != null) s.fresh += added else s.opened = System.currentTimeMillis()
        if (s.title.isBlank()) s.title = L.t("Untitled", "بدون اسم")
        dir(ctx, id).mkdirs()
        if (!cover(ctx, s).isFile && picture.startsWith("http")) {
            val f = File(dir(ctx, id), "cover.src")
            if (picture(ctx, picture, ref, f)) { setCover(ctx, id, f); f.delete() }
        }
        extCover?.let { val f = File(dir(ctx, id), "cover.src"); f.writeBytes(it); setCover(ctx, id, f); f.delete() }
        synchronized(lock) {
            load(ctx, id)?.let { now ->
                Shelf.merge(now, found, stamp, !ext); if (ext) Shelf.place(now, found); if (old != null) now.fresh = s.fresh
                if (now.about.isBlank()) { now.about = s.about; now.author = s.author; now.status = s.status }
                if (s.genre.isNotEmpty()) now.genre = s.genre
                write(ctx, now); return now
            }
            write(ctx, s)
        }
        return s
    }

    private val pageLocks = java.util.concurrent.ConcurrentHashMap<String, Any>()

    /** A chapter's pages: where each one goes, and how to fetch any one of them. */
    class Pages(val files: List<File>, private val get: (Int) -> Boolean, private val complete: () -> Unit) {
        /** Downloads page [i] if it isn't here yet. */
        fun fetch(i: Int): Boolean = files.getOrNull(i)?.let { f -> synchronized(pageLocks.getOrPut(f.path) { Any() }) { f.isFile || get(i) } } == true

        /** Once every page is here the chapter counts as downloaded. */
        fun finish(): Boolean = (files.isNotEmpty() && files.all { it.isFile }).also { if (it) complete() }
    }

    /** Asks the source which pages a chapter has, without downloading them. Null when there are none. */
    fun open(ctx: Context, series: String, chapter: String): Pages? {
        val have = pages(ctx, series, chapter)
        if (have.isNotEmpty()) return Pages(have, { false }, {})
        val s = load(ctx, series) ?: return null
        val c = s.chapters.firstOrNull { it.id == chapter } ?: return null
        if (s.source == "files") return null
        val ext = if (s.source.startsWith("ext:")) ExtSeries.pages(ctx, s.source, c) else null
        val addresses = (ext?.map { it.image.ifEmpty { it.url } } ?: if (s.source == "mangadex") MangaSource.parsePages(text(ctx, MangaSource.pagesUrl(c.ref)))
            else MangaSource.parsePageList(scrape(ctx, c.ref, MangaSource.pagesJs(if (s.source == "web") null else def(ctx, s.source))))).take(PageFiles.MAX_PAGES)
        if (addresses.isEmpty()) return null
        val d = chapterDir(ctx, series, chapter).also { it.mkdirs() }
        val files = addresses.indices.map { File(d, "w%04d".format(it)) }
        return Pages(files, { n -> if (ext != null) ExtSeries.picture(ctx, s.source, ext[n], files[n]) else picture(ctx, addresses[n], c.ref, files[n]) }) {
            setOrder(d, files)
            edit(ctx, series) { x -> x.chapters.firstOrNull { it.id == chapter }?.pages = files.size }
        }
    }

    /** Downloads a whole chapter: used only when the person asks for it (the download and translation queue). */
    fun ensurePages(ctx: Context, series: String, chapter: String, progress: (Int, Int) -> Unit = { _, _ -> }): List<File> {
        val p = open(ctx, series, chapter) ?: return emptyList()
        var failed = 0
        for (n in p.files.indices) {
            progress(n + 1, p.files.size)
            if (!p.fetch(n)) failed++
        }
        // a chapter with holes is not marked complete: the next try fetches only what is missing
        if (failed > 0) throw Exception(L.t("$failed pages didn't download. Try again.", "$failed صفحة ما تنزلت. جرب مرة ثانية."))
        p.finish()
        return p.files
    }
}
