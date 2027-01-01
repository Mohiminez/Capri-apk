package app.capri.mobile

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Typeface
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import android.util.Base64
import java.io.ByteArrayOutputStream

/**
 * Translates one manga / manhwa page: read the words with ML Kit, group them into bubbles, let her brain translate the whole page at once (with
 * the picture when it can see), wipe the old lettering and write the new one in the bubble. Without a brain the phone translates alone.
 * Everything blocks: call from a worker thread. Keep one engine per chapter so names and context carry over.
 */
class MangaEngine(private val ctx: Context, private val prefs: Prefs, private val book: MangaBook = PrefBook(prefs), private val alive: () -> Boolean = { true }) {
    /** [boxes] = the parts of the picture that changed (l,t,r,b); [problem] = why the brain was not used, when it should have been. */
    class Page(val picture: Bitmap, val lines: List<Pair<String, String>>, val how: String, val boxes: List<IntArray>, val problem: String, val regions: List<Manga.Region>)

    /** Writes a page again from its own original and corrected words; no reading and no brain. */
    fun reletter(page: Bitmap, regions: List<Manga.Region>): Bitmap = letter(page, regions.filter { it.out.isNotBlank() }).first

    private val brain by lazy { Brain(ctx.applicationContext, prefs) }
    private var reader = 0
    private var pictureRefused = 0
    private var say: (String) -> Unit = {}

    val targetName: String get() = prefs.getS("translateTo", "").ifBlank { Translate.defaultTarget(L.ar) }
    /** 0 automatic (online brain, then the model on the phone, then the fast pack), 1 online brain, 2 phone model, 3 fast pack. */
    private val choice get() = prefs.getI("mangaEngine", 0)
    private val useBrain get() = choice <= 1 && !prefs.getB("noAI", false) && (prefs.cur != Providers.LOCAL || prefs.getB("localToCloud", false)) && brain.onlineReady().isNotEmpty()
    private val phoneModel: java.io.File? get() {
        if (choice == 1 || choice == 3 || prefs.getB("noAI", false)) return null
        val name = prefs.getS("localModel", "")
        return LocalLlm.file(ctx, name).takeIf { name.isNotBlank() && it.exists() }
    }
    private val fixes get() = prefs.getS("mangaFixes", "")

    fun translate(page: Bitmap, progress: (String) -> Unit = {}): Page {
        say = progress
        val from = prefs.getS("translateFrom", "")
        val all = ArrayList<Manga.Region>()
        val slices = Manga.slices(page.width, page.height)
        var how = "phone"
        var problem = ""
        for ((n, s) in slices.withIndex()) {
            if (!alive()) break
            if (slices.size > 1) progress("${n + 1}/${slices.size}")
            val (top, bottom) = s
            val tile = if (slices.size == 1) page else Bitmap.createBitmap(page, 0, top, page.width, bottom - top)
            var found = read(tile, from)
            val seen = MangaModels.detect(ctx, tile)
            var grouped = Manga.bubbles(found)
            if (seen != null) grouped = withDetector(tile, seen, found, grouped, from)
            val regions = Manga.order(grouped, Manga.rightToLeft(Lens.tag(from), grouped))
                .filter { r -> Lens.script(r.text).let { it != Lens.Script.LATIN } || r.text.count { it.isLetter() } >= 2 }.take(60)
            var done: List<Manga.Region>? = null
            // words you corrected yourself need no translator
            val mine = regions.filter { r -> MangaText.fixFor(fixes, r.text)?.also { r.out = it } != null }
            val ask = regions - mine.toSet()
            if (useBrain && (ask.isNotEmpty() || regions.isEmpty())) {
                try { done = askBrain(tile, ask); if (done != null) how = if (pictureRefused == 0) "brain+picture" else "brain" }
                catch (e: Exception) { Swallow.note(e); problem = ApiErrors.clean(e, L.ar) }
            }
            if (done == null) {
                val model = phoneModel
                if (model != null && ask.isNotEmpty()) {
                    try { done = onPhone(model.path, ask, from); how = "model" }
                    catch (e: Throwable) { Swallow.note(e); problem = ApiErrors.clean(e, L.ar) }
                }
                if (done == null) done = offline(ask, from)
            }
            val together = done + mine
            for (r in together) {
                // the answer may carry the translator's own reading; a correction made before still wins
                MangaText.fixFor(fixes, r.text)?.let { r.out = it }
                r.t += top; r.b += top
                r.room?.let { it[1] += top; it[3] += top }
                all.add(r)
            }
            if (tile !== page) tile.recycle()
        }
        val lines = Manga.dedupe(all)
        if (lines.isEmpty() && problem.isNotEmpty()) throw Exception(problem)
        if (targetName == "Arabic") for (r in lines) r.out = ArabicFix.polish(r.out)
        book.earlier = (book.earlier + "\n" + lines.joinToString("\n") { it.out }).takeLast(900)
        val (picture, boxes) = letter(page, lines)
        return Page(picture, lines.map { it.text to it.out }, how, boxes, problem, lines)
    }

    // Small letters are what the reader gets wrong most, so a narrow page is enlarged before reading.
    private fun read(bmp: Bitmap, from: String): List<Manga.Region> {
        val k = if (bmp.width < 1100) minOf(2f, 1600f / bmp.width) else 1f
        val big = if (k > 1f) Bitmap.createScaledBitmap(bmp, (bmp.width * k).toInt(), (bmp.height * k).toInt(), true) else bmp
        var best: List<Lens.Block> = emptyList()
        var bestScore = 0
        val last = reader
        for (r in Lens.readers(from, last)) {
            val blocks = OfflineTranslate.recognize(big, r)
            // Latin letters "found" in Korean or Japanese art score low; the right reader finds far more real letters
            val score = blocks.sumOf { b -> b.text.count { it.isLetter() && (r == 0 || it.code > 0x2E80) } * if (r == 0) 1 else 2 }
            if (score > bestScore) { bestScore = score; best = blocks; reader = r }
            if (r == last && r != 0 && score >= 40) break      // the same Asian script as the page before
        }
        if (big !== bmp) big.recycle()
        return best.map { Manga.Region((it.l / k).toInt(), (it.t / k).toInt(), (it.r / k).toInt(), (it.b / k).toInt(), it.text) }
    }

    private fun jpeg(bmp: Bitmap): String {
        val k = minOf(1f, 1280f / maxOf(bmp.width, bmp.height))
        val small = if (k < 1f) Bitmap.createScaledBitmap(bmp, (bmp.width * k).toInt().coerceAtLeast(1), (bmp.height * k).toInt().coerceAtLeast(1), true) else bmp
        val out = ByteArrayOutputStream()
        small.compress(Bitmap.CompressFormat.JPEG, 85, out)
        if (small !== bmp) small.recycle()
        return Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)
    }

    // Free brains allow only so many requests a minute: wait and try again instead of quietly falling back to the weaker phone translator.
    private fun call(system: String, question: String, image: String?): String {
        var attempt = 0
        while (true) {
            try { return brain.completeBlocking(system, question, image) }
            catch (e: Exception) {
                if (attempt >= 3 || !alive() || !Manga.transient((e as? HttpErr)?.code, e.message.orEmpty())) throw e
                val seconds = if ((e as? HttpErr)?.code == 429) 20 else 5
                say(L.t("waiting for her brain (${seconds}s)", "أنتظر العقل ($seconds ثانية)"))
                for (i in 0 until seconds * 2) { if (!alive()) throw e; Thread.sleep(500) }
                attempt++
            }
        }
    }

    // With the picture first; a brain that cannot see gets the text alone. Throws when no brain answers.
    private fun askBrain(tile: Bitmap, regions: List<Manga.Region>): List<Manga.Region>? {
        val sys = Manga.system(targetName, prefs.getI("translateDialect", 0), book.about, book.note)
        val earlier = book.earlier
        val cast = book.cast.lines().filter { it.isNotBlank() }.joinToString("; ")
        val memory = Manga.memoryLine(prefs.getS("translateGlossary", ""), book.names) +
            if (cast.isEmpty()) "" else ". Character genders: $cast"
        var answer: Manga.Answer? = null
        if (!brain.isLocal() && pictureRefused < 2) {
            try {
                val a = Manga.parseAnswer(call(sys, Manga.ask(regions, tile.width, tile.height, true, memory, earlier), jpeg(tile)))
                if (a.items.isNotEmpty()) { answer = a; pictureRefused = 0 } else pictureRefused++
            } catch (e: Exception) {
                if (Manga.transient((e as? HttpErr)?.code, e.message.orEmpty())) throw e     // busy, not blind
                Swallow.note(e); pictureRefused++
            }
        }
        if (answer == null) {
            if (regions.isEmpty()) return emptyList()
            val a = Manga.parseAnswer(call(sys, Manga.ask(regions, tile.width, tile.height, false, memory, earlier), null))
            if (a.items.isEmpty()) return null
            answer = a
        }
        remember(answer)
        val out = Manga.apply(regions, answer, tile.width, tile.height).toMutableList()
        // no bubble is left behind: ask once more for the ones the answer skipped over, then let the phone do them
        var missed = regions.filter { it.out.isBlank() && it.kind != "skip" }
        if (missed.isNotEmpty() && alive()) {
            try {
                val again = Manga.parseAnswer(call(sys, Manga.ask(missed, tile.width, tile.height, false, memory, earlier), null))
                out.addAll(Manga.apply(missed, again, tile.width, tile.height).filter { r -> missed.any { it === r } })
            } catch (e: Exception) { Swallow.note(e) }
            missed = missed.filter { it.out.isBlank() && it.kind != "skip" }
            out.addAll(offline(missed, prefs.getS("translateFrom", "")))
        }
        // the careful way costs one more request per page: the draft is read over by an editor
        if (prefs.getB("mangaCareful", false) && out.isNotEmpty() && alive()) {
            say(L.t("checking the wording", "أراجع الصياغة"))
            try { Manga.review(out, Manga.parseAnswer(call(sys, Manga.reviewAsk(out, memory, earlier), null))) }
            catch (e: Exception) { Swallow.note(e) }
        }
        return out
    }

    private fun remember(answer: Manga.Answer) {
        if (answer.names.isNotEmpty()) book.names = Manga.remember(book.names, answer.names)
        if (answer.genders.isNotEmpty()) book.cast = Manga.remember(book.cast, answer.genders, 40)
    }

    private fun offline(regions: List<Manga.Region>, from: String): List<Manga.Region> {
        val tgt = Lens.tag(targetName) ?: return emptyList()
        val fallback = Lens.tag(from) ?: "en"
        val names = Glossary.parse(book.names).map { it.term }
        val glossary = Glossary.parse(prefs.getS("translateGlossary", "") + "\n" + book.names)
        return regions.filter { r ->
            val src = OfflineTranslate.sourceOf(r.text, fallback)
            if (src == tgt || Lens.alreadyTarget(r.text, tgt)) return@filter false
            val clean = MangaText.prepare(r.text, src, names)
            r.out = (if (glossary.isEmpty()) OfflineTranslate.translate(clean, src, tgt)
                else Glossary.join(Glossary.split(clean, glossary)) { OfflineTranslate.translate(it, src, tgt) }).orEmpty()
            r.out.isNotBlank()
        }
    }

    // The model on the phone: small batches and numbered lines, which small models follow far better than JSON.
    private fun onPhone(path: String, regions: List<Manga.Region>, from: String): List<Manga.Region> {
        val system = MangaText.localSystem(targetName, prefs.getI("translateDialect", 0))
        val memory = Manga.memoryLine(prefs.getS("translateGlossary", ""), book.names)
        var last = book.earlier
        val fallback = Lens.tag(from) ?: "en"
        for ((n, batch) in regions.chunked(6).withIndex()) {
            if (!alive()) break
            say(L.t("phone model ${n + 1}/${(regions.size + 5) / 6}", "موديل الجوال ${n + 1}/${(regions.size + 5) / 6}"))
            val lines = batch.map { MangaText.prepare(it.text, OfflineTranslate.sourceOf(it.text, fallback)) }
            val got = MangaText.localParse(LocalLlm.chat(ctx, path, prefs.getB("gpu", false), system, emptyList(), MangaText.localAsk(lines, memory, last)), batch.size)
            for ((i, t) in got) batch[i].out = t
            last = got.values.joinToString("\n")
        }
        offline(regions.filter { it.out.isBlank() }, from)          // whatever it skipped
        return regions.filter { it.out.isNotBlank() }
    }

    // The bubble detector knows where the lettering is far better than grouping lines by distance; each box is read on its own.
    private fun withDetector(tile: Bitmap, seen: List<MangaVision.Found>, lines: List<Manga.Region>, grouped: List<Manga.Region>, from: String): List<Manga.Region> {
        val boxes = seen.filter { it.kind != MangaVision.BUBBLE }
        val script = lines.joinToString("") { it.text }
        val japanese = from == "Japanese" || (from.isEmpty() && (lines.isEmpty() || Lens.script(script) == Lens.Script.KANA))
        val out = ArrayList<Manga.Region>()
        for (f in boxes) {
            if (!alive()) break
            val inBox = lines.filter { val x = (it.l + it.r) / 2; val y = (it.t + it.b) / 2; x in f.l..f.r && y in f.t..f.b }
            var text = Manga.bubbles(inBox).joinToString(" ") { it.text }
            val pad = 6
            val x0 = maxOf(0, f.l - pad); val y0 = maxOf(0, f.t - pad); val x1 = minOf(tile.width, f.r + pad); val y1 = minOf(tile.height, f.b + pad)
            val crop = Bitmap.createBitmap(tile, x0, y0, x1 - x0, y1 - y0)
            if (japanese) {
                val read = MangaModels.readJapanese(ctx, crop)
                // trust it on a page not said to be Japanese only when it really found Japanese
                if (read != null && (from == "Japanese" || read.any { it.code in 0x3040..0x30FF })) text = read
            }
            // the page reader missed this one: read the box alone, enlarged
            if (text.isBlank()) text = read(crop, from).let { Manga.bubbles(it).joinToString(" ") { r -> r.text } }
            if (crop !== tile) crop.recycle()
            if (text.none { it.isLetter() }) continue
            out.add(Manga.Region(f.l, f.t, f.r, f.b, text).also { r -> r.room = MangaVision.bubbleOf(f, seen)?.let { MangaVision.inside(it) } })
        }
        // keep what only the text reader saw (signs, narration the detector passed over)
        for (g in grouped) if (boxes.none { val x = (g.l + g.r) / 2; val y = (g.t + g.b) / 2; x in it.l..it.r && y in it.t..it.b }) out.add(g)
        return out
    }

    // ---- wiping and lettering ----

    private fun letter(page: Bitmap, regions: List<Manga.Region>): Pair<Bitmap, List<IntArray>> {
        val w = page.width; val h = page.height
        val out = page.copy(Bitmap.Config.ARGB_8888, true)
        val cleaned = ArrayList<Pair<Manga.Region, Cleaner.Result>>()
        // wipe everything first, then write, so one bubble's wiping never eats another's new words
        for (r in regions) {
            // only the pixels around this bubble are loaded: a whole long strip at once would not fit in memory
            val m = maxOf(r.w, r.h) + 16
            val x0 = (r.l - m).coerceAtLeast(0); val y0 = (r.t - m).coerceAtLeast(0)
            val x1 = (r.r + m).coerceAtMost(w); val y1 = (r.b + m).coerceAtMost(h)
            if (x1 - x0 < 8 || y1 - y0 < 8) continue
            val cw = x1 - x0; val ch = y1 - y0
            val px = IntArray(cw * ch)
            out.getPixels(px, 0, cw, x0, y0, cw, ch)
            val c = Cleaner.clean(px, cw, ch, r.l - x0, r.t - y0, r.r - x0, r.b - y0)
            out.setPixels(px, 0, cw, x0, y0, cw, ch)
            val a = c.area
            var area = intArrayOf(a[0] + x0, a[1] + y0, a[2] + x0, a[3] + y0)
            val room = r.room
            if (c.flat && room != null && (room[2] - room[0]).toLong() * (room[3] - room[1]) > (area[2] - area[0]).toLong() * (area[3] - area[1]))
                area = intArrayOf(room[0].coerceIn(0, w), room[1].coerceIn(0, h), room[2].coerceIn(0, w), room[3].coerceIn(0, h))
            cleaned.add(r to Cleaner.Result(c.bg, c.flat, area))
        }
        val canvas = Canvas(out)
        for ((r, c) in cleaned) write(canvas, r, c, w)
        // what a see-through overlay has to draw: the wiped text and the place the new words went
        val boxes = cleaned.map { (r, c) ->
            val pad = maxOf(8, minOf(r.w, r.h) / 8)
            intArrayOf((minOf(r.l, c.area[0]) - pad).coerceAtLeast(0), (minOf(r.t, c.area[1]) - pad).coerceAtLeast(0),
                (maxOf(r.r, c.area[2]) + pad).coerceAtMost(w), (maxOf(r.b, c.area[3]) + pad).coerceAtMost(h))
        }
        return out to boxes
    }

    private fun write(canvas: Canvas, r: Manga.Region, c: Cleaner.Result, pageW: Int) {
        val dark = Cleaner.light(c.bg) < 130
        val ink = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { color = if (dark) 0xFFFFFFFF.toInt() else 0xFF101010.toInt(); typeface = Typeface.create("sans-serif-medium", if (r.kind == "sfx") Typeface.BOLD_ITALIC else Typeface.NORMAL) }
        var l = c.area[0]; var rr = c.area[2]
        // very narrow columns (vertical Japanese with no bubble found) still need room for a word
        val least = minOf(pageW, (pageW * 0.16f).toInt())
        if (rr - l < least) { val mid = (l + rr) / 2; l = (mid - least / 2).coerceIn(0, pageW - least); rr = l + least }
        val boxW = maxOf(20, rr - l - 4); val boxH = maxOf(16, c.area[3] - c.area[1] - 2)
        val minSize = maxOf(11f, pageW / 62f)
        val maxSize = maxOf(minSize, minOf(pageW / 20f, boxH * 0.6f))
        fun build(size: Float): StaticLayout {
            ink.textSize = size
            return StaticLayout.Builder.obtain(r.out, 0, r.out.length, ink, boxW).setAlignment(Layout.Alignment.ALIGN_CENTER).setIncludePad(false).setLineSpacing(0f, 1.02f).build()
        }
        fun fits(size: Float): Boolean {
            val lay = build(size)
            // no word may be cut in the middle
            return lay.height <= boxH && r.out.split(' ', '\n').all { ink.measureText(it) <= boxW }
        }
        var lo = minSize; var hi = maxSize
        repeat(8) { val mid = (lo + hi) / 2; if (fits(mid)) lo = mid else hi = mid }
        val layout = build(lo)
        canvas.save()
        canvas.translate(l + 2f, (c.area[1] + c.area[3] - layout.height) / 2f)
        if (!c.flat || layout.height > boxH) {
            // over artwork (or when it spills out): an outline in the opposite colour keeps it readable
            val fill = ink.color
            ink.style = Paint.Style.STROKE; ink.strokeWidth = maxOf(3f, lo / 5f); ink.strokeJoin = Paint.Join.ROUND; ink.color = if (dark) 0xFF000000.toInt() else 0xFFFFFFFF.toInt()
            layout.draw(canvas)
            ink.style = Paint.Style.FILL; ink.color = fill
        }
        layout.draw(canvas)
        canvas.restore()
    }
}
