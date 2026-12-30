package app.capri.mobile

import android.app.Activity
import android.app.AlertDialog
import android.content.ContentValues
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.MediaStore
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.webkit.CookieManager
import android.widget.BaseAdapter
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ListView
import android.widget.TextView
import android.widget.Toast
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

/**
 * The manga / manhwa reader: pick or share pages (pictures, a CBZ or ZIP chapter, a PDF, or the pages of a site open in her browser) and read them
 * translated, one after another. Tap a page to see the original. Also takes single shared pictures: a sign, a menu, a chat screenshot.
 */
class MangaActivity : Activity() {
    private class Page(val source: File) {
        var originals: List<File> = emptyList()
        var translated: List<File> = emptyList()
        var lines: List<Pair<String, String>> = emptyList()
        var showOriginal = false
        var note = ""
        @Volatile var done = false
        @Volatile var failed = false
        var again = false                      // asked to translate afresh, not from what was kept
    }

    private val prefs by lazy { Prefs(this) }
    private val pages = java.util.concurrent.CopyOnWriteArrayList<Page>()
    private val rows = ArrayList<Pair<Int, Int>>()          // (page, chunk): long pages are shown in pieces the screen can draw
    private lateinit var status: TextView
    private lateinit var list: ListView
    private lateinit var chips: LinearLayout
    private lateinit var welcome: View
    @Volatile private var session = 0          // which translating run is current
    @Volatile private var opening = 0          // which set of pages is being opened
    @Volatile private var loading = false
    @Volatile private var working = false
    @Volatile private var reading = 0          // the page on screen: it is translated first
    private var nextChapter = ""
    private var dir: File? = null
    private val home get() = File(filesDir, "manga")
    private val cache0: File get() = File(cacheDir, "mangaPages").also { it.mkdirs() }

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()
    private fun toast(s: String) = Toast.makeText(this, s, Toast.LENGTH_LONG).show()

    private fun pill(label: String, click: () -> Unit) = TextView(this).apply {
        text = label; textSize = 12.5f; setTextColor(Night.cyan); gravity = Gravity.CENTER; setPadding(dp(12), dp(8), dp(12), dp(8))
        background = GradientDrawable().apply { cornerRadius = dp(16).toFloat(); setColor(Night.field); setStroke(dp(1), Night.rule) }
        setOnClickListener { click() }
    }

    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        L.init(prefs); Night.useFrom(prefs)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        window.statusBarColor = Night.ground; window.navigationBarColor = Night.ground
        val root = LinearLayout(this); root.orientation = LinearLayout.VERTICAL; root.setBackgroundColor(Night.ground); root.fitsSystemWindows = true
        if (!prefs.getB("mangaAI", true)) { prefs.putI("mangaEngine", 3); prefs.putB("mangaAI", true) }      // the old on/off switch
        chips = LinearLayout(this); chips.orientation = LinearLayout.HORIZONTAL; chips.gravity = Gravity.CENTER_VERTICAL; chips.setPadding(dp(10), dp(8), dp(8), dp(6))
        root.addView(chips)
        status = TextView(this); status.textSize = 12f; status.setTextColor(Night.faint); status.setPadding(dp(12), 0, dp(12), dp(4))
        root.addView(status)
        list = ListView(this); list.divider = null; list.dividerHeight = 0; list.adapter = adapter
        list.setOnItemClickListener { _, _, i, _ -> val p = pages[rows[i].first]; if (p.translated.isNotEmpty()) { p.showOriginal = !p.showOriginal; relist() } }
        list.setOnItemLongClickListener { _, _, i, _ -> pageMenu(rows[i].first); true }
        list.setOnScrollListener(object : android.widget.AbsListView.OnScrollListener {
            override fun onScrollStateChanged(view: android.widget.AbsListView?, state: Int) {}
            override fun onScroll(view: android.widget.AbsListView?, first: Int, visible: Int, total: Int) { rows.getOrNull(first)?.let { reading = it.first } }
        })
        val body = android.widget.FrameLayout(this)
        body.addView(list, -1, -1)
        welcome = android.widget.ScrollView(this).apply { addView(welcomePanel()) }
        body.addView(welcome, -1, -1)
        root.addView(body, LinearLayout.LayoutParams(-1, 0, 1f))
        setContentView(root)
        buildChips()
        take(intent)
    }

    override fun onNewIntent(i: Intent) { super.onNewIntent(i); intent = i; take(i) }

    private fun langName(tag: String) = when (tag) { "Japanese" -> L.t("Japanese", "ياباني"); "Korean" -> L.t("Korean", "كوري"); "Chinese" -> L.t("Chinese", "صيني"); "English" -> L.t("English", "إنجليزي"); "Arabic" -> L.t("Arabic", "عربي"); else -> L.t("Auto", "تلقائي") }

    // The top bar: the few things you need while reading. Everything else is behind the gear.
    private fun buildChips() {
        chips.removeAllViews()
        val title = TextView(this).apply { text = L.t("Manga", "المانجا"); textSize = 18f; setTypeface(typeface, android.graphics.Typeface.BOLD); setTextColor(Night.white) }
        chips.addView(title, LinearLayout.LayoutParams(0, -2, 1f))
        fun add(v: View) = chips.addView(v, LinearLayout.LayoutParams(-2, -2).apply { setMargins(dp(6), 0, 0, 0) })
        if (nextChapter.isNotEmpty()) add(pill(L.t("Next \u25B6", "الجاي \u25C0")) {
            BrowserActivity.nextComic = nextChapter
            startActivity(Intent(this, BrowserActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP))
            finish()
        })
        add(pill(L.t("+ Add", "+ إضافة")) { addMenu() })
        add(pill(L.t("Library", "مكتبتي")) { startActivity(Intent(this, ShelfActivity::class.java)) })
        add(pill("\u2699") { settingsMenu() })
    }

    private fun addMenu() = choose(L.t("Add", "إضافة"), listOf(
        L.t("Pictures", "صور") to { pick("image/*", true, PICK_IMAGES) },
        L.t("A chapter file (CBZ, ZIP, PDF)", "ملف فصل (CBZ أو ZIP أو PDF)") to { pick("*/*", false, PICK_FILE) },
        L.t("From a website (her browser)", "من موقع (متصفحها)") to { startActivity(Intent(this, BrowserActivity::class.java)); Unit }))

    private fun choose(title: String, entries: List<Pair<String, () -> Unit>>) {
        darkDialog(AlertDialog.Builder(this).setTitle(title).setItems(entries.map { it.first }.toTypedArray()) { _, i -> entries[i].second() }.create())
    }

    private fun welcomePanel(): View {
        val box = LinearLayout(this); box.orientation = LinearLayout.VERTICAL; box.setPadding(dp(16), dp(12), dp(16), dp(24))
        fun card(head: String, sub: String, click: () -> Unit) {
            val c = LinearLayout(this); c.orientation = LinearLayout.VERTICAL; c.setPadding(dp(16), dp(14), dp(16), dp(14))
            c.background = GradientDrawable().apply { cornerRadius = dp(14).toFloat(); setColor(Night.field); setStroke(dp(1), Night.rule) }
            c.addView(TextView(this).apply { text = head; textSize = 16f; setTextColor(Night.cyan) })
            c.addView(TextView(this).apply { text = sub; textSize = 12.5f; setTextColor(Night.faint) })
            c.setOnClickListener { click() }
            box.addView(c, LinearLayout.LayoutParams(-1, -2).apply { setMargins(0, 0, 0, dp(10)) })
        }
        card(L.t("Add pages or a chapter", "أضف صفحات أو فصل"), L.t("Pictures, CBZ, ZIP or PDF. You can also share them to Capri.", "صور أو CBZ أو ZIP أو PDF. وتكدر تشاركها لكابري.")) { addMenu() }
        card(L.t("Recent pages", "آخر الصفحات"), L.t("What you opened here lately.", "اللي فتحته هنا مؤخراً.")) { library() }
        card(L.t("Read over another app", "اقرا فوق تطبيق ثاني"), L.t("A floating button that translates as you scroll.", "زر عائم يترجم وأنت تسحب.")) {
            val live = CapriService.live
            if (live == null) toast(L.t("Wake her first, then tap again.", "صحّيها أول وبعدين اضغط."))
            else { live.translate("manga", ""); if (CapriAccess.instance != null) moveTaskToBack(true) }
        }
        card(L.t("Set up offline translation", "جهّز الترجمة بدون نت"), L.t("Bubble finder, Japanese manga reader, language packs, phone model.", "كاشف الفقاعات وقارئ المانجا الياباني وحزم اللغة وموديل الجوال.")) { offline() }
        return box
    }

    // ---- settings ----

    private fun settingsMenu() {
        val from = prefs.getS("translateFrom", "")
        val to = prefs.getS("translateTo", "").ifBlank { Translate.defaultTarget(L.ar) }
        val dialect = prefs.getI("translateDialect", 0)
        val engines = listOf(L.t("Automatic (best available)", "تلقائي (أحسن المتوفر)"), L.t("Online brain", "عقل أونلاين"), L.t("Model on the phone", "موديل على الجوال"), L.t("Fast offline pack", "حزمة سريعة بدون نت"))
        val engine = prefs.getI("mangaEngine", 0).coerceIn(0, 3)
        val entries = ArrayList<Pair<String, () -> Unit>>()
        entries.add(L.t("Comic language: ", "لغة المانجا: ") + langName(from) to { val o = listOf("", "Japanese", "Korean", "Chinese", "English"); prefs.putS("translateFrom", o[(o.indexOf(from) + 1) % o.size]); settingsMenu() })
        entries.add(L.t("Translate into: ", "ترجم إلى: ") + langName(to) to { prefs.putS("translateTo", if (to == "Arabic") "English" else "Arabic"); settingsMenu() })
        if (to == "Arabic") entries.add((L.t("Style: ", "الأسلوب: ") + if (dialect == 1) L.t("Iraqi/Gulf", "عامية عراقية/خليجية") else L.t("Standard", "فصحى")) to { prefs.putI("translateDialect", 1 - dialect); settingsMenu() })
        entries.add(L.t("Translator: ", "المترجم: ") + engines[engine] to { prefs.putI("mangaEngine", (engine + 1) % 4); settingsMenu() })
        entries.add(L.t("Offline setup", "تجهيز الأوفلاين") to { offline() })
        entries.add(L.t("Character names", "أسماء الشخصيات") to { names() })
        if (pages.isNotEmpty()) {
            entries.add(L.t("Translate again with these settings", "ترجم من جديد بهالإعدادات") to { again(0) })
            entries.add(L.t("Save all pictures", "احفظ كل الصور") to { save(pages.indices.toList()) })
            entries.add(L.t("Export the chapter as CBZ", "صدّر الفصل كملف CBZ") to { exportChapter() })
        }
        choose(L.t("Settings", "الإعدادات"), entries)
    }

    // ---- offline ----

    private fun offline() {
        fun state(ready: Boolean, mb: Int) = if (ready) L.t("ready \u2713", "جاهز \u2713") else L.t("download $mb MB", "نزّل $mb ميجا")
        val model = LocalLlm.recommended(this)
        val haveModel = prefs.getS("localModel", "").let { it.isNotBlank() && LocalLlm.file(this, it).exists() }
        val entries = ArrayList<Pair<String, () -> Unit>>()
        entries.add(L.t("Bubble finder: ", "كاشف الفقاعات: ") + state(MangaPack.has(this, MangaPack.detector), MangaPack.mb(MangaPack.detector)) to { fetch(MangaPack.detector) })
        entries.add(L.t("Japanese manga reader: ", "قارئ المانجا الياباني: ") + state(MangaPack.has(this, MangaPack.japanese), MangaPack.mb(MangaPack.japanese)) to { fetch(MangaPack.japanese) })
        entries.add(L.t("Language packs (Japanese, Korean, Chinese, English)", "حزم اللغات (ياباني وكوري وصيني وإنجليزي)") to { packs() })
        entries.add(L.t("Smart translator on the phone: ", "مترجم ذكي على الجوال: ") + state(haveModel, model.sizeMb) to { if (!haveModel) phoneModel(model) else toast(L.t("Ready. It is used when there is no internet.", "جاهز. يشتغل لما ما يكون في نت.")) })
        entries.add(L.t("Test what works offline", "اختبر الأوفلاين") to { selfTest() })
        entries.add(L.t("Delete the downloaded comic models", "احذف موديلات المانجا") to { MangaPack.remove(this); toast(L.t("Deleted.", "انحذفت.")) })
        choose(L.t("Offline translation (needs internet once)", "الترجمة بدون نت (تحتاج النت مرة وحدة)"), entries)
    }

    // one download at a time; it keeps going if you leave this screen
    private fun job(work: ((String) -> Unit) -> String?) {
        if (downloading) { toast(L.t("A download is already running.", "في تنزيل شغّال.")); return }
        downloading = true
        bg("manga-download", applicationContext) {
            val why = try { work { s -> runOnUiThread { if (!isDestroyed) status.text = L.t("Downloading ", "أنزّل ") + s } } }
                catch (e: Throwable) { Swallow.note(e); e.message ?: "failed" }
            downloading = false
            runOnUiThread {
                if (isDestroyed) return@runOnUiThread
                status.text = if (why == null) L.t("Downloaded. It works without internet now.", "نزلت. صارت تشتغل بدون نت.")
                    else L.t("The download stopped (press it again to continue): ", "التنزيل وقف (اضغطه مرة ثانية يكمل): ") + why
            }
        }
    }

    private fun fetch(parts: List<MangaPack.Part>) {
        if (MangaPack.has(this, parts)) { toast(L.t("Already downloaded.", "منزّلة من قبل.")); return }
        val app = applicationContext
        job { progress -> MangaPack.download(app, parts, progress) }
    }

    private fun packs() {
        val target = Lens.tag(prefs.getS("translateTo", "").ifBlank { Translate.defaultTarget(L.ar) }) ?: return
        job { progress ->
            var failed: String? = null
            for (src in listOf("ja", "ko", "zh", "en")) { progress(src); if (!OfflineTranslate.prepare(src, target)) failed = src }
            failed
        }
    }

    private fun phoneModel(model: LocalModel) {
        val app = applicationContext
        val prefs = prefs
        darkDialog(AlertDialog.Builder(this).setMessage(L.t("Download ${model.label}? It is big: use Wi-Fi.", "تنزّل ${model.label}؟ حجمه كبير: استخدم واي فاي."))
            .setPositiveButton(L.t("Download", "نزّل")) { _, _ ->
                job { progress -> LocalLlm.download(app, model.url, model.file, "", {}, { progress("$it%") }).also { if (it == null) prefs.putS("localModel", model.file) } }
            }.setNegativeButton(L.t("Cancel", "إلغاء"), null).create())
    }

    // Draws known words and runs them through the offline chain, so you see what really works on this phone.
    private fun selfTest() {
        status.text = L.t("Testing...", "أختبر...")
        val app = applicationContext
        val target = Lens.tag(prefs.getS("translateTo", "").ifBlank { Translate.defaultTarget(L.ar) }) ?: "ar"
        bg("manga-test", app) {
            fun drawn(text: String): Bitmap {
                val b = Bitmap.createBitmap(640, 640, Bitmap.Config.ARGB_8888)
                val c = android.graphics.Canvas(b); c.drawColor(0xFFFFFFFF.toInt())
                val p = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF000000.toInt(); textSize = 64f; textAlign = android.graphics.Paint.Align.CENTER }
                c.drawText(text, 320f, 340f, p)
                return b
            }
            val report = StringBuilder()
            fun line(name: String, ok: Boolean, detail: String = "") { report.append(if (ok) "\u2713 " else "\u2717 ").append(name); if (detail.isNotEmpty()) report.append(": ").append(detail); report.append('\n') }
            MangaModels.lastError = ""
            val english = drawn("HELLO FRIEND")
            line(L.t("Bubble finder", "كاشف الفقاعات"), MangaModels.detect(app, english) != null)
            val japanese = drawn("こんにちは")
            val read = MangaModels.readJapanese(app, Bitmap.createBitmap(japanese, 120, 250, 400, 130))
            line(L.t("Japanese manga reader", "قارئ المانجا الياباني"), read?.contains("こんにちは") == true, read.orEmpty())
            val page = OfflineTranslate.recognize(english, 0).joinToString(" ") { it.text }
            line(L.t("Built-in reader", "القارئ المدمج"), page.isNotBlank(), page)
            val said = OfflineTranslate.translate(MangaText.prepare("HELLO FRIEND", "en"), "en", target)
            line(L.t("Language pack", "حزمة اللغة"), said != null, said.orEmpty())
            if (MangaModels.lastError.isNotEmpty()) report.append('\n').append(MangaModels.lastError)
            runOnUiThread {
                if (isDestroyed) return@runOnUiThread
                status.text = ""
                darkDialog(AlertDialog.Builder(this).setMessage(report.toString()).setPositiveButton(L.t("Close", "سكّر"), null).create())
            }
        }
    }

    // ---- the library: the last chapters, each with your place in it ----

    private fun chapters(): List<File> = home.listFiles()?.filter { File(it, "order.txt").isFile }?.sortedByDescending { it.name }.orEmpty()

    private fun library() {
        val all = chapters()
        if (all.isEmpty()) { toast(L.t("No chapters yet.", "ما في فصول للحين.")); return }
        val format = java.text.SimpleDateFormat("MM-dd HH:mm", java.util.Locale.US)
        choose(L.t("Your chapters", "فصولك"), all.map { d ->
            val count = File(d, "order.txt").readLines().size
            val at = File(d, "at.txt").takeIf { it.isFile }?.readText()?.toIntOrNull() ?: 0
            (format.format(java.util.Date(d.name.drop(1).toLongOrNull() ?: 0L)) + "\n" + L.t("page ${at + 1} of $count", "صفحة ${at + 1} من $count")) to { openChapter(d) }
        })
    }

    private fun openChapter(d: File) {
        keepPlace()
        session++; opening++; working = false; loading = false
        pages.clear(); relist()
        prefs.putS("mangaLast", d.name)
        resume()
    }

    private fun keepPlace() {
        val d = dir ?: return
        if (pages.isEmpty() || !d.isDirectory) return
        File(d, "at.txt").writeText(reading.toString())
    }

    private fun exportChapter() {
        if (pages.none { it.translated.isNotEmpty() }) { toast(L.t("Nothing translated to save yet.", "ما في شي مترجم للحين.")); return }
        val i = Intent(Intent.ACTION_CREATE_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("application/zip").putExtra(Intent.EXTRA_TITLE, "capri-chapter.cbz")
        try { startActivityForResult(i, EXPORT) } catch (e: Exception) { toast(L.t("No file picker on this phone.", "ما في منتقي ملفات.")) }
    }

    private fun writeChapter(to: Uri) {
        val files = pages.flatMap { it.translated }
        bg("manga-export", applicationContext) {
            val ok = try {
                contentResolver.openOutputStream(to)?.use { raw ->
                    java.util.zip.ZipOutputStream(raw).use { z ->
                        for ((n, f) in files.withIndex()) { z.putNextEntry(java.util.zip.ZipEntry("%04d.jpg".format(n))); f.inputStream().use { it.copyTo(z) }; z.closeEntry() }
                    }
                } != null
            } catch (e: Exception) { Swallow.note(e); false }
            runOnUiThread { if (!isDestroyed) toast(if (ok) L.t("Chapter saved.", "انحفظ الفصل.") else L.t("Couldn't save it.", "ما قدرت أحفظه.")) }
        }
    }

    // ---- correcting a translation ----

    private fun correct(i: Int) {
        val p = pages[i]
        if (p.lines.isEmpty()) { toast(L.t("Not translated yet.", "لسه ما انترجمت.")); return }
        choose(L.t("Which one?", "أي وحدة؟"), p.lines.map { (original, translated) ->
            "$translated\n$original" to {
                val box = android.widget.EditText(this)
                box.setText(translated); box.setTextColor(Night.white)
                darkDialog(AlertDialog.Builder(this).setTitle(original).setView(box)
                    .setPositiveButton(L.t("Save", "احفظ")) { _, _ ->
                        prefs.putS("mangaFixes", MangaText.addFix(prefs.getS("mangaFixes", ""), original, box.text.toString()))
                        session++; working = false; p.done = false; p.again = true; reading = i; work()
                    }.setNegativeButton(L.t("Cancel", "إلغاء"), null).create())
                Unit
            }
        })
    }

    private fun pick(type: String, many: Boolean, code: Int) {
        val i = Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType(type).putExtra(Intent.EXTRA_ALLOW_MULTIPLE, many)
        try { startActivityForResult(i, code) } catch (e: Exception) { toast(L.t("No file picker on this phone.", "ما في منتقي ملفات.")) }
    }

    override fun onActivityResult(request: Int, result: Int, data: Intent?) {
        super.onActivityResult(request, result, data)
        if (result == RESULT_OK && request == EXPORT) { data?.data?.let { writeChapter(it) }; return }
        if (result != RESULT_OK || (request != PICK_IMAGES && request != PICK_FILE)) return
        val uris = ArrayList<Uri>()
        val clip = data?.clipData
        if (clip != null) for (k in 0 until clip.itemCount) uris.add(clip.getItemAt(k).uri) else data?.data?.let { uris.add(it) }
        if (uris.isNotEmpty()) load(uris)
    }

    @Suppress("DEPRECATION")
    private fun take(i: Intent) {
        if (i.getBooleanExtra("fromBrowser", false)) {
            val got = handoff; handoff = null
            if (got != null) { nextChapter = next.orEmpty(); next = null; buildChips(); fromWeb(got.first, got.second) }
            else if (pages.isEmpty()) resume()                // the system rebuilt this screen
            return
        }
        val shot = i.getStringExtra("shot")
        if (shot != null) {
            val f = File(shot)
            if (f.isFile && f.canonicalPath.startsWith(cacheDir.canonicalPath)) load(listOf(Uri.fromFile(f)))
            return
        }
        val uris = ArrayList<Uri>()
        try {
            if (i.action == Intent.ACTION_SEND_MULTIPLE) i.getParcelableArrayListExtra<Uri>(Intent.EXTRA_STREAM)?.let { uris.addAll(it) }
            else (i.getParcelableExtra<Uri>(Intent.EXTRA_STREAM) ?: i.data)?.let { uris.add(it) }
        } catch (e: Exception) { Swallow.note(e) }
        // another app may not point us at our own private files
        uris.removeAll { it.scheme != "content" }
        if (uris.isNotEmpty()) load(uris)
        else if (pages.isEmpty() && !resume()) status.text = L.t("Add pages: pictures, a CBZ/ZIP chapter or a PDF. You can also share them to Capri from any app.", "أضف صفحات: صور أو فصل CBZ/ZIP أو PDF. وتكدر تشاركها لكابري من أي تطبيق.")
    }

    // ---- getting the pages ----

    // The last chapter stays on the phone until another one is opened, with the place you stopped at.
    private fun resume(): Boolean {
        val d = File(home, prefs.getS("mangaLast", "-"))
        val files = File(d, "order.txt").takeIf { it.isFile }?.readLines()?.map { File(d, it) }?.filter { it.isFile }.orEmpty()
        if (files.isEmpty()) return false
        dir = d
        nextChapter = File(d, "next.txt").takeIf { it.isFile }?.readText().orEmpty(); buildChips()
        files.forEach { pages.add(Page(it)) }
        relist()
        val at = File(d, "at.txt").takeIf { it.isFile }?.readText()?.toIntOrNull() ?: 0
        reading = at
        list.post { val row = rows.indexOfFirst { it.first == at }; if (row > 0) list.setSelection(row) }
        work()
        return true
    }

    override fun onPause() {
        super.onPause()
        keepPlace()
    }

    // Pages are handed over one by one, so the first can be translated while the rest are still downloading.
    private fun start(collect: (File, Int, (File) -> Unit) -> Unit) {
        keepPlace()
        val mine = ++opening
        session++; working = false; loading = true; reading = 0
        pages.clear(); relist()
        status.text = L.t("Opening...", "أفتح...")
        val d = File(home, "s" + System.currentTimeMillis()).also { it.mkdirs() }; dir = d
        prefs.putS("mangaLast", d.name); File(d, "next.txt").writeText(nextChapter)
        bg("manga-open", applicationContext) {
            // the newest chapters are kept, as long as they are not too big together
            var size = 0L
            home.listFiles()?.sortedByDescending { it.name }?.forEachIndexed { n, old ->
                size += old.walkBottomUp().filter { it.isFile }.sumOf { it.length() }
                if (old.name != d.name && (n >= 8 || size > MAX_LIBRARY)) old.deleteRecursively()
            }
            try {
                collect(d, mine) { f ->
                    File(d, "order.txt").appendText(f.name + "\n")
                    runOnUiThread { if (mine == opening && !isDestroyed) { pages.add(Page(f)); relist(); work() } }
                }
            } catch (e: Throwable) { Swallow.note(e) }
            runOnUiThread {
                if (mine != opening || isDestroyed) return@runOnUiThread
                loading = false
                relist()
                if (pages.isEmpty()) status.text = L.t("I couldn't find any pages in that.", "ما لقيت صفحات.")
            }
        }
    }

    private fun load(uris: List<Uri>) {
        nextChapter = ""; buildChips()
        open(uris)
    }

    private fun open(uris: List<Uri>) = start { d, mine, emit ->
        val out = ArrayList<File>()
        var given = 0
        for (u in uris.take(MAX_PAGES)) {
            if (mine != opening) break
            PageFiles.add(applicationContext, u, d, out)
            while (given < out.size) emit(out[given++])
        }
    }

    // the pages of the chapter open in her browser: fetched like the browser would (same cookies, same referring page)
    private fun fromWeb(urls: List<String>, referer: String) = start { d, mine, emit ->
        var count = 0
        var total = 0L
        for ((n, u) in urls.take(MAX_PAGES).withIndex()) {
            if (mine != opening || total >= MAX_TOTAL) break
            runOnUiThread { if (mine == opening && !working) status.text = L.t("Downloading page ${n + 1} of ${urls.size}...", "أنزّل صفحة ${n + 1} من ${urls.size}...") }
            try {
                if (!u.startsWith("http://") && !u.startsWith("https://")) continue
                val c = URL(u).openConnection() as HttpURLConnection
                c.connectTimeout = 15000; c.readTimeout = 30000
                if (referer.startsWith("http")) c.setRequestProperty("Referer", referer)
                CookieManager.getInstance().getCookie(u)?.let { c.setRequestProperty("Cookie", it) }
                c.setRequestProperty("User-Agent", android.webkit.WebSettings.getDefaultUserAgent(this))
                if (c.responseCode !in 200..299) continue
                val bytes = c.inputStream.use { Zips.readCapped(it, MAX_FILE) }
                val o = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeByteArray(bytes, 0, bytes.size, o)
                if (o.outWidth < 300 || o.outHeight < 200) continue
                total += bytes.size
                val f = File(d, "w%04d".format(count++)); f.writeBytes(bytes); emit(f)
            } catch (e: Exception) { Swallow.note(e) }
        }
    }

    // ---- translating ----

    private fun chunks(bmp: Bitmap, d: File, name: String): List<File> {
        val step = 2000
        return (0 until bmp.height step step).map { top ->
            val part = Bitmap.createBitmap(bmp, 0, top, bmp.width, minOf(step, bmp.height - top))
            val f = File(d, "$name-$top.jpg")
            f.outputStream().use { part.compress(Bitmap.CompressFormat.JPEG, 92, it) }
            if (part !== bmp) part.recycle()
            f
        }
    }

    private fun again(first: Int) {
        if (pages.isEmpty()) return
        session++; working = false
        for (i in first until pages.size) { pages[i].done = false; pages[i].again = true }
        reading = first
        work()
    }

    /** One worker: it always takes the page you are on, then the ones after it. */
    private fun work() {
        if (working) return
        working = true
        val mine = ++session
        val d = dir ?: return
        val engine = MangaEngine(applicationContext, prefs) { mine == session }
        val setup = MangaCache.settings(this, prefs)
        bg("manga-translate", applicationContext) {
            while (mine == session) {
                val i = Manga.next(pages.map { it.done }, reading)
                if (i < 0) {
                    if (!loading) break
                    Thread.sleep(300); continue
                }
                val page = pages.getOrNull(i) ?: continue
                translatePage(engine, page, i, d, setup, mine)
            }
            runOnUiThread { if (mine == session) { working = false

                if (Manga.next(pages.map { it.done }, reading) >= 0) work() } }
        }
    }

    private fun translatePage(engine: MangaEngine, page: Page, i: Int, d: File, setup: String, mine: Int) {
        fun count() = L.t("${pages.count { it.done }}/${pages.size} ready", "${pages.count { it.done }}/${pages.size} جاهزة")
        val say = { s: String -> runOnUiThread { if (mine == session) status.text = L.t("Page ${i + 1} ", "صفحة ${i + 1} ") + s + " \u00B7 " + count() } }
        say("...")
        try {
            var bmp: Bitmap? = null
            val originals = page.originals.ifEmpty { bmp = MangaCache.decode(page.source); chunks(bmp ?: throw Exception(L.t("not a picture", "مو صورة")), d, "o$i") }
            runOnUiThread { if (page.originals.isEmpty()) { page.originals = originals; relist() } }
            val key = MangaCache.key(page.source, setup)
            var lines = if (page.again) null else MangaCache.lines(cache0, key)
            var how = L.t("kept from before", "محفوظة من قبل")
            var problem = ""
            val shown: List<File>
            val have = if (lines == null) null else BitmapFactory.decodeFile(MangaCache.picture(cache0, key).path)
            if (have != null) {
                shown = chunks(have, d, "t$i-$mine"); have.recycle()
            } else {
                val source = bmp ?: MangaCache.decode(page.source) ?: throw Exception(L.t("not a picture", "مو صورة"))
                bmp = source
                val out = engine.translate(source) { say("($it)") }
                if (mine != session) return
                lines = out.lines; problem = out.problem
                shown = chunks(out.picture, d, "t$i-$mine")
                // a page the phone had to translate because the brain failed is not kept: it is tried again next time
                if (problem.isEmpty()) {
                    MangaCache.store(cache0, key, out.picture, out.lines)
                    MangaCache.trim(cache0)
                }
                out.picture.recycle()
                how = when (out.how) { "phone" -> L.t("on the phone", "على الجوال"); "model" -> L.t("by the phone model", "بموديل الجوال"); "brain" -> L.t("by her brain", "بعقلها"); else -> L.t("by her brain, from the picture", "بعقلها من الصورة") }
            }
            bmp?.recycle()
            val done = lines.orEmpty()
            page.done = true; page.again = false; page.failed = problem.isNotEmpty()
            runOnUiThread {
                if (mine != session) return@runOnUiThread
                page.translated = shown; page.lines = done; page.showOriginal = false
                page.note = if (problem.isNotEmpty()) problem else if (done.isEmpty()) L.t("no text found", "ما لقيت نص") else ""
                relist()
                status.text = L.t("Page ${i + 1}: ${done.size} bubbles, $how", "صفحة ${i + 1}: ${done.size} فقاعة، $how") + " \u00B7 " + count() +
                    (if (problem.isNotEmpty()) "\n" + L.t("Her brain didn't answer: ", "العقل ما رد: ") + problem else "")
            }
        } catch (e: Throwable) {
            if (mine != session) return
            Swallow.note(e)
            page.failed = true
            page.done = true                       // do not loop on it; "translate again" retries
            val why = if (e is OutOfMemoryError) L.t("the page is too big", "الصفحة كبيرة هواي") else ApiErrors.clean(e, L.ar)
            runOnUiThread { if (mine == session) { page.note = why; status.text = L.t("Page ${i + 1} failed: ", "صفحة ${i + 1} ما زبطت: ") + why; relist() } }
        }
    }

    // ---- showing ----

    private fun filesOf(p: Page) = if (p.translated.isNotEmpty() && !p.showOriginal) p.translated else p.originals

    private fun relist() {
        rows.clear()
        pages.forEachIndexed { i, p -> for (k in 0 until maxOf(1, filesOf(p).size)) rows.add(i to k) }
        adapter.notifyDataSetChanged()
        welcome.visibility = if (pages.isEmpty() && !loading) View.VISIBLE else View.GONE
    }

    private val cache = object : android.util.LruCache<String, Bitmap>((Runtime.getRuntime().maxMemory() / 8).toInt()) {
        override fun sizeOf(key: String, value: Bitmap) = value.byteCount
    }

    private val adapter: BaseAdapter = object : BaseAdapter() {
        override fun getCount() = rows.size
        override fun getItem(position: Int): Any = rows[position]
        override fun getItemId(position: Int) = position.toLong()
        override fun getView(position: Int, old: View?, parent: ViewGroup?): View {
            val iv = old as? ImageView ?: ImageView(this@MangaActivity).apply { adjustViewBounds = true; layoutParams = android.widget.AbsListView.LayoutParams(-1, -2) }
            val (i, k) = rows[position]
            val f = filesOf(pages[i]).getOrNull(k)
            val bmp = f?.let { cache.get(it.path) ?: BitmapFactory.decodeFile(it.path)?.also { b -> cache.put(f.path, b) } }
            iv.minimumHeight = if (bmp == null) dp(220) else 0
            iv.setImageBitmap(bmp)
            return iv
        }
    }

    private fun pageMenu(i: Int) {
        val p = pages[i]
        val items = arrayOf(L.t("Text (original and translation)", "النص (الأصل والترجمة)"), L.t("Save this page", "احفظ هالصفحة"), L.t("Share this page", "شارك هالصفحة"), L.t("Translate from here again", "ترجم من هنا مرة ثانية"), L.t("Correct a translation", "صحّح ترجمة"))
        darkDialog(AlertDialog.Builder(this).setItems(items) { _, k ->
            when (k) { 0 -> text(p); 1 -> save(listOf(i)); 2 -> save(listOf(i), share = true); 3 -> again(i); else -> correct(i) }
        }.create())
    }

    private fun text(p: Page) {
        val body = p.lines.joinToString("\n\n") { it.first + "\n\u2190 " + it.second }.ifBlank { p.note.ifBlank { L.t("Not translated yet.", "لسه ما انترجمت.") } }
        darkDialog(AlertDialog.Builder(this).setMessage(body)
            .setPositiveButton(L.t("Copy", "انسخ")) { _, _ -> (getSystemService(CLIPBOARD_SERVICE) as android.content.ClipboardManager).setPrimaryClip(android.content.ClipData.newPlainText("translation", body)) }
            .setNegativeButton(L.t("Close", "سكّر"), null).create())
    }

    private fun names() {
        val box = android.widget.EditText(this)
        box.setText(prefs.getS("mangaNames", "")); box.setTextColor(Night.white); box.minLines = 6; box.gravity = Gravity.TOP
        box.hint = "Jin-Woo = جين وو"; box.setHintTextColor(Night.faint)
        darkDialog(AlertDialog.Builder(this).setTitle(L.t("Names kept across pages (one per line)", "الأسماء الثابتة بين الصفحات (كل اسم بسطر)")).setView(box)
            .setPositiveButton(L.t("Save", "احفظ")) { _, _ -> prefs.putS("mangaNames", box.text.toString()) }
            .setNeutralButton(L.t("New series (clear)", "سلسلة جديدة (امسح)")) { _, _ -> prefs.putS("mangaNames", ""); prefs.putS("mangaCast", "") }
            .setNegativeButton(L.t("Cancel", "إلغاء"), null).create())
    }

    private fun save(which: List<Int>, share: Boolean = false) {
        if (Build.VERSION.SDK_INT < 29) { toast(L.t("Saving needs Android 10 or newer.", "الحفظ يحتاج أندرويد 10 أو أحدث.")); return }
        val files = which.flatMap { pages.getOrNull(it)?.translated.orEmpty() }
        if (files.isEmpty()) { toast(L.t("Nothing translated to save yet.", "ما في شي مترجم للحين.")); return }
        bg("manga-save", applicationContext) {
            val uris = ArrayList<Uri>()
            val stamp = System.currentTimeMillis()
            for ((n, f) in files.withIndex()) try {
                val cv = ContentValues().apply {
                    put(MediaStore.Images.Media.DISPLAY_NAME, "capri_%d_%04d.jpg".format(stamp, n))
                    put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg")
                    put(MediaStore.Images.Media.RELATIVE_PATH, "Pictures/Capri")
                }
                val u = contentResolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, cv) ?: continue
                contentResolver.openOutputStream(u)?.use { o -> f.inputStream().use { it.copyTo(o) } }
                uris.add(u)
            } catch (e: Exception) { Swallow.note(e) }
            runOnUiThread {
                if (isDestroyed) return@runOnUiThread
                if (share && uris.isNotEmpty()) {
                    val send = Intent(if (uris.size == 1) Intent.ACTION_SEND else Intent.ACTION_SEND_MULTIPLE).setType("image/jpeg").addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    if (uris.size == 1) send.putExtra(Intent.EXTRA_STREAM, uris[0]) else send.putParcelableArrayListExtra(Intent.EXTRA_STREAM, uris)
                    startActivity(Intent.createChooser(send, null))
                } else toast(L.t("Saved ${uris.size} in Pictures/Capri", "انحفظت ${uris.size} في Pictures/Capri"))
            }
        }
    }

    override fun onDestroy() {
        session++; opening++
        super.onDestroy()
    }

    companion object {
        /** page addresses and the referring page, from her browser only (not an intent extra, so another app cannot send any) */
        @Volatile var handoff: Pair<List<String>, String>? = null
        /** the address of the chapter after it, when the site shows one */
        @Volatile var next: String? = null
        private const val PICK_IMAGES = 601
        private const val PICK_FILE = 602
        private const val EXPORT = 603
        private const val MAX_LIBRARY = 600_000_000L
        @Volatile private var downloading = false
        private const val MAX_PAGES = 250
        private const val MAX_FILE = 25_000_000
        private const val MAX_TOTAL = 300_000_000L
    }
}
