package app.capri.mobile

import android.app.Activity
import android.app.AlertDialog
import android.content.ContentValues
import android.graphics.Bitmap
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.provider.MediaStore
import android.view.Gravity
import android.view.KeyEvent
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.widget.AbsListView
import android.widget.BaseAdapter
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ListView
import android.widget.SeekBar
import android.widget.TextView
import android.widget.Toast
import java.io.File

/**
 * Reads a chapter from the library: one long scroll (the default), right-to-left or left-to-right, full screen, with zoom. Pages are
 * downloaded around the one in front of you and shown as they arrive. Translation runs only when asked for.
 */
class ReaderActivity : Activity() {
    private val prefs by lazy { Prefs(this) }
    private var series = ""
    private var chapter = ""
    private var files: List<File> = emptyList()
    private var mode = ReaderKit.WEBTOON
    private var source: ShelfStore.Pages? = null
    private val broken: MutableSet<Int> = java.util.concurrent.ConcurrentHashMap.newKeySet<Int>()   // pages that didn't download
    private var loading = -1                          // the chapter a download worker is running for
    private var asked: Boolean? = null                // the translate button, for as long as this screen is open
    private lateinit var nextButton: TextView
    @Volatile private var at = 0
    @Volatile private var session = 0              // the chapter on screen
    @Volatile private var working = 0              // the translating worker that counts
    private var translating = false
    private val failed = java.util.concurrent.ConcurrentHashMap<Int, String>()
    private val ready = java.util.concurrent.ConcurrentHashMap<Int, File>()

    private lateinit var holder: FrameLayout
    private lateinit var zoom: ZoomView
    private lateinit var strip: ZoomList
    private lateinit var top: LinearLayout
    private lateinit var bottom: LinearLayout
    private lateinit var title: TextView
    private lateinit var status: TextView
    private lateinit var seek: SeekBar
    private lateinit var number: TextView
    private lateinit var modeButton: TextView
    private lateinit var languageButton: TextView
    private val cache = object : android.util.LruCache<String, Bitmap>((Runtime.getRuntime().maxMemory() / 4).toInt()) {
        override fun sizeOf(key: String, value: Bitmap) = value.byteCount
    }

    private val arts = object : android.util.LruCache<String, PageArt>((Runtime.getRuntime().maxMemory() / 3).toInt()) {
        override fun sizeOf(key: String, value: PageArt) = value.bytes
    }
    private lateinit var help: LinearLayout
    private class Ready(val chapter: String, val pages: ShelfStore.Pages, val at: Long)
    @Volatile private var prepared: Ready? = null      // the next chapter, asked for before it is needed
    private var preparing = ""

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()
    private fun toast(s: String) = Toast.makeText(this, s, Toast.LENGTH_SHORT).show()
    private fun button(label: String, click: () -> Unit) = TextView(this).apply {
        text = label; textSize = 16f; setTextColor(Color.WHITE); gravity = Gravity.CENTER; setPadding(dp(14), dp(12), dp(14), dp(12)); setOnClickListener { click() }
    }

    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        L.init(prefs); Night.useFrom(prefs)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        window.statusBarColor = Color.BLACK; window.navigationBarColor = Color.BLACK
        if (Build.VERSION.SDK_INT >= 28) window.attributes = window.attributes.apply { layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES }
        val root = FrameLayout(this); root.setBackgroundColor(Color.BLACK)
        holder = FrameLayout(this); root.addView(holder, -1, -1)
        zoom = ZoomView(this)
        zoom.onTap = { x -> act(ReaderKit.tap(x, zoom.width, mode)) }
        zoom.onSwipe = { dx -> act(ReaderKit.swipe(dx, mode)) }
        zoom.onHold = { pageMenu(at) }
        strip = ZoomList(this); strip.divider = null; strip.dividerHeight = 0; strip.isVerticalScrollBarEnabled = false
        nextButton = button(L.t("Next chapter  \u2193", "الفصل التالي  \u2193")) { step(1) }
        nextButton.setPadding(dp(14), dp(28), dp(14), dp(56))
        strip.addFooterView(nextButton)
        strip.adapter = webtoon
        strip.setOnItemClickListener { _, _, i, _ -> if (i in broken) { broken.remove(i); status.text = ""; fill(i); load() } else bars(top.visibility != View.VISIBLE) }
        strip.setOnItemLongClickListener { _, _, i, _ -> pageMenu(i); true }
        strip.setOnScrollListener(object : AbsListView.OnScrollListener {
            override fun onScrollStateChanged(v: AbsListView?, state: Int) {}
            override fun onScroll(v: AbsListView?, first: Int, visible: Int, total: Int) {
                if (mode != ReaderKit.WEBTOON || files.isEmpty()) return
                // the last page counts once its picture is really on the screen, not while empty placeholders fill it
                val end = (v?.getChildAt(files.size - 1 - first) as? PageView)?.let { it.hasArt && it.bottom <= v.height } == true
                val page = if (end) files.size - 1 else first.coerceAtMost(files.size - 1)
                if (page != at) { at = page; progress(); load(); translate() }
            }
        })
        holder.addView(zoom, -1, -1); holder.addView(strip, -1, -1)
        // night comfort: laid over the page only, touches pass through
        dimmer = View(this); warmer = View(this); root.addView(warmer, -1, -1); root.addView(dimmer, -1, -1); comfort()

        top = LinearLayout(this); top.setBackgroundColor(0xDD101018.toInt()); top.gravity = Gravity.CENTER_VERTICAL; top.fitsSystemWindows = true
        top.addView(button("\u2190") { finish() })
        title = TextView(this); title.setTextColor(Color.WHITE); title.textSize = 14f; title.maxLines = 2
        top.addView(title, LinearLayout.LayoutParams(0, -2, 1f))
        languageButton = button("") { translating = !translating; asked = translating; if (!translating) { working++; status.text = "" }; refresh() }
        top.addView(languageButton)
        top.addView(button("\u22EE") { pageMenu(at) })
        root.addView(top, FrameLayout.LayoutParams(-1, -2, Gravity.TOP))

        bottom = LinearLayout(this); bottom.orientation = LinearLayout.VERTICAL; bottom.setBackgroundColor(0xDD101018.toInt()); bottom.fitsSystemWindows = true
        status = TextView(this); status.setTextColor(0xFFB9B9C9.toInt()); status.textSize = 12f; status.gravity = Gravity.CENTER
        bottom.addView(status)
        val row = LinearLayout(this); row.gravity = Gravity.CENTER_VERTICAL; row.layoutDirection = View.LAYOUT_DIRECTION_LTR
        row.addView(button("\u23EE") { step(if (mode == ReaderKit.RTL) 1 else -1) })
        seek = SeekBar(this)
        seek.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(s: SeekBar?, value: Int, byUser: Boolean) { if (byUser) go(value) }
            override fun onStartTrackingTouch(s: SeekBar?) {}
            override fun onStopTrackingTouch(s: SeekBar?) {}
        })
        row.addView(seek, LinearLayout.LayoutParams(0, -2, 1f))
        number = TextView(this); number.setTextColor(Color.WHITE); number.textSize = 12f; row.addView(number)
        row.addView(button("\u23ED") { step(if (mode == ReaderKit.RTL) -1 else 1) })
        bottom.addView(row)
        modeButton = button("") { chooseMode() }
        bottom.addView(modeButton)
        root.addView(bottom, FrameLayout.LayoutParams(-1, -2, Gravity.BOTTOM))
        help = LinearLayout(this); help.orientation = LinearLayout.VERTICAL; help.gravity = Gravity.CENTER_HORIZONTAL
        help.setPadding(dp(24), dp(20), dp(24), dp(20)); help.setBackgroundColor(0xF0101018.toInt()); help.visibility = View.GONE; help.isClickable = true
        root.addView(help, FrameLayout.LayoutParams(-1, -2, Gravity.CENTER))
        glideBar = LinearLayout(this); glideBar.setBackgroundColor(0xCC101018.toInt()); glideBar.gravity = Gravity.CENTER_VERTICAL; glideBar.layoutDirection = View.LAYOUT_DIRECTION_LTR
        glideBar.addView(button("\u2212") { speed(-1) })
        glideButton = button("") { gliding(!glide) }; glideBar.addView(glideButton)
        glideBar.addView(button("+") { speed(1) })
        glideBar.addView(button("\u2715") { gliding(false); glideBar.visibility = View.GONE })
        glideBar.visibility = View.GONE
        root.addView(glideBar, FrameLayout.LayoutParams(-2, -2, Gravity.BOTTOM or Gravity.END).apply { setMargins(0, 0, dp(12), dp(140)) })
        setContentView(root)
        bars(false)
        open(intent.getStringExtra("shelf").orEmpty(), intent.getStringExtra("chapter").orEmpty())
    }

    override fun onPause() { super.onPause(); hush(); gliding(false); keep() }
    override fun onDestroy() { session++; working++; try { tts?.shutdown() } catch (e: Exception) { Swallow.note(e) }; super.onDestroy() }

    override fun onKeyDown(code: Int, e: KeyEvent?): Boolean {
        if (code == KeyEvent.KEYCODE_VOLUME_DOWN || code == KeyEvent.KEYCODE_VOLUME_UP) {
            val forward = code == KeyEvent.KEYCODE_VOLUME_DOWN
            if (mode == ReaderKit.WEBTOON) strip.smoothScrollBy((if (forward) 1 else -1) * strip.height * 3 / 4, 250) else act(if (forward) ReaderKit.Act.NEXT else ReaderKit.Act.PREVIOUS)
            return true
        }
        return super.onKeyDown(code, e)
    }

    @Suppress("DEPRECATION")
    private fun bars(show: Boolean) {
        top.visibility = if (show) View.VISIBLE else View.GONE; bottom.visibility = top.visibility
        window.decorView.systemUiVisibility = if (show) View.SYSTEM_UI_FLAG_LAYOUT_STABLE or View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
            else View.SYSTEM_UI_FLAG_FULLSCREEN or View.SYSTEM_UI_FLAG_HIDE_NAVIGATION or View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY or View.SYSTEM_UI_FLAG_LAYOUT_STABLE or View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
    }

    private fun open(id: String, wanted: String) {
        keep()
        val s = ShelfStore.load(this, id) ?: run { finish(); return }
        val c = s.chapters.firstOrNull { it.id == wanted } ?: Shelf.resume(s) ?: run { finish(); return }
        val mine = ++session
        working++
        hush()
        series = id; chapter = c.id; files = emptyList(); source = null; nextButton.visibility = View.INVISIBLE; strip.reset(); broken.clear(); translating = asked ?: (c.translated || prefs.getB("readerAuto", false)); failed.clear(); ready.clear(); cache.evictAll(); arts.evictAll(); help.visibility = View.GONE
        mode = ReaderKit.mode(s.mode, prefs.getS("readerMode", ReaderKit.WEBTOON))
        title.text = s.title + "\n" + L.t("Chapter ", "الفصل ") + Shelf.label(c.number) + (if (c.name.isEmpty()) "" else " \u00B7 " + c.name)
        zoom.set(null); webtoon.notifyDataSetChanged()
        status.text = L.t("Opening...", "أفتح..."); bars(true)
        // page addresses often carry a short-lived key: an old answer is asked again
        val early = prepared?.takeIf { it.chapter == c.id && System.currentTimeMillis() - it.at < 10 * 60_000 }?.pages
        prepared = null
        bg("reader-open", applicationContext) {
            var why = ""
            var check: String? = null
            val found = early ?: try { ShelfStore.open(applicationContext, id, c.id) } catch (e: Throwable) { Swallow.note(e); why = e.message?.take(300) ?: ApiErrors.clean(e, L.ar); check = (e as? SitePass.Needed)?.url; null }
            runOnUiThread {
                if (mine != session || isDestroyed) return@runOnUiThread
                if (found == null) { status.text = ""; showHelp(why.ifEmpty { L.t("This chapter has no pages here.", "هالفصل ما بيه صفحات.") }, check) { open(id, c.id) }; return@runOnUiThread }
                source = found; files = found.files
                status.text = ""
                at = c.at.coerceIn(0, files.size - 1)
                seek.max = files.size - 1
                ShelfStore.edit(this, id) { x -> x.opened = System.currentTimeMillis(); x.fresh = 0; x.chapters.firstOrNull { it.id == c.id }?.opened = System.currentTimeMillis() }
                bars(false); refresh(); load()
            }
        }
    }

    // ---- downloading, a few pages around the one on screen ----

    private fun nextMissing() = ReaderKit.nextToFetch(at, files.size) { files.getOrNull(it)?.isFile == true || it in broken }

    private fun load() {
        val pages = source ?: return
        val now = session
        if (loading == now) return
        if (nextMissing() < 0) { prepare(); return }
        loading = now
        bg("reader-load", applicationContext) {
            while (now == session) {
                val i = nextMissing()
                if (i < 0) break
                val ok = try { pages.fetch(i) } catch (e: Throwable) { Swallow.note(e); false }
                if (!ok) broken.add(i)
                runOnUiThread { if (now == session && !isDestroyed) arrived(i, ok) }
            }
            if (now == session) try { pages.finish() } catch (e: Exception) { Swallow.note(e) }
            runOnUiThread { if (loading == now) { loading = -1; if (now == session && !isDestroyed) load() } }
        }
    }

    private fun arrived(i: Int, ok: Boolean) {
        if (!ok) {
            if (i == at) {
                status.text = L.t("Page ${i + 1} didn't download. Tap it to try again.", "صفحة ${i + 1} ما تنزلت. اضغطها حتى أعيد المحاولة.")
                ExtClient.lastCheck?.takeIf { it.pkg == pkg() }?.let { need -> showHelp(need.message.orEmpty(), need.url) { broken.clear(); load() } }
            }
            if (mode == ReaderKit.WEBTOON) fill(i); return
        }
        if (mode == ReaderKit.WEBTOON) fill(i) else if (i == at) { status.text = ""; draw(false, 0) }
        translate()
    }

    /** Redraws one page of the long scroll, if it is on screen. */
    private fun fill(i: Int) {
        val child = strip.getChildAt(i - strip.firstVisiblePosition) as? PageView ?: return
        webtoon.getView(i, child, strip)
    }

    private fun keep() {
        if (files.isEmpty()) return
        val page = at; val count = files.size; val open = chapter
        val end = page >= count - 1
        ShelfStore.edit(this, series) { s -> s.chapters.firstOrNull { it.id == open }?.let { c -> c.at = if (end) 0 else page; c.pages = count; c.opened = System.currentTimeMillis(); if (end) c.read = true } }
    }

    private fun refresh() {
        languageButton.text = if (translating) L.t("Original", "الأصلي") else L.t("Translate", "ترجم")
        modeButton.text = L.t("Reading: ", "القراءة: ") + modeName(mode)
        zoom.visibility = if (mode == ReaderKit.WEBTOON) View.GONE else View.VISIBLE
        strip.visibility = if (mode == ReaderKit.WEBTOON) View.VISIBLE else View.GONE
        seek.scaleX = if (mode == ReaderKit.RTL) -1f else 1f
        if (mode == ReaderKit.WEBTOON) { webtoon.notifyDataSetChanged(); strip.setSelection(at) } else { gliding(false); glideBar.visibility = View.GONE; draw(false, 0) }
        nextButton.visibility = if (files.isEmpty()) View.INVISIBLE else View.VISIBLE
        progress(); load(); translate()
    }

    private fun progress() {
        seek.progress = at
        number.text = if (files.isEmpty()) "" else "${at + 1}/${files.size}"
    }

    private fun shownFile(i: Int): File? = files.getOrNull(i)?.let { if (translating) ready[i] ?: it else it }

    private fun bitmap(f: File): Bitmap? = cache.get(f.path) ?: MangaCache.decode(f)?.also { cache.put(f.path, it) }

    // Paged modes: the page is decoded off the screen thread, then slides in from the side it came from.
    private var drawing = 0
    private fun draw(keepZoom: Boolean, from: Int) {
        val f = shownFile(at) ?: return
        val mine = ++drawing
        if (!f.isFile) { zoom.set(null); status.text = L.t("Loading page ${at + 1}...", "أحمّل صفحة ${at + 1}..."); return }
        val now = session
        bg("reader-page", applicationContext) {
            val b = bitmap(f)
            runOnUiThread {
                if (mine != drawing || now != session || isDestroyed) return@runOnUiThread
                zoom.set(b, keepZoom)
                if (from != 0) { zoom.translationX = from * zoom.width * 0.25f; zoom.alpha = 0.3f; zoom.animate().translationX(0f).alpha(1f).setDuration(180).start() }
                if (b == null) status.text = L.t("This page didn't open.", "هالصفحة ما انفتحت.")
            }
        }
    }

    private fun go(i: Int, from: Int = 0) {
        if (files.isEmpty()) return
        at = i.coerceIn(0, files.size - 1)
        broken.remove(at)
        status.text = ""
        progress()
        if (mode == ReaderKit.WEBTOON) strip.setSelection(at) else draw(false, from)
        if (at == files.size - 1) keep()
        load(); translate()
    }

    private fun act(a: ReaderKit.Act) {
        if (a == ReaderKit.Act.MENU) { bars(top.visibility != View.VISIBLE); return }
        val by = if (a == ReaderKit.Act.NEXT) 1 else -1
        if (files.isEmpty()) return
        if (at + by < 0 || at + by >= files.size) { step(by); return }
        go(at + by, if (mode == ReaderKit.RTL) -by else by)
    }

    private fun step(by: Int) {
        val s = ShelfStore.load(this, series) ?: return
        val next = Shelf.step(s, chapter, by)
        if (next == null) { toast(if (by > 0) L.t("That was the last chapter.", "هذا آخر فصل.") else L.t("That is the first chapter.", "هذا أول فصل.")); return }
        toast(L.t("Chapter ", "الفصل ") + Shelf.label(next.number))
        open(series, next.id)
    }

    // ---- translating while you read ----

    private var running = false
    private var runningFor = -1

    /** The page you are on, then three ahead. */
    private fun wanted(): Int {
        for (i in at..minOf(at + 3, files.size - 1)) if (i >= 0 && !ready.containsKey(i) && !failed.containsKey(i) && files[i].isFile) return i
        return -1
    }

    private fun translate() {
        if (!translating || files.isEmpty() || wanted() < 0 || (running && runningFor == working)) return
        val mine = working
        running = true; runningFor = mine
        val list = files
        val done = ShelfStore.done(this, series, chapter)
        val setup = MangaCache.settings(this, prefs)
        val id = series
        bg("reader-translate", applicationContext) {
            val book = ShelfStore.load(applicationContext, id)?.let { ShelfStore.book(applicationContext, it) }
            val engine = MangaEngine(applicationContext, prefs, book ?: PrefBook(prefs)) { mine == working }
            while (mine == working) {
                val i = wanted()
                if (i < 0) break
                val f = list.getOrNull(i) ?: break
                try {
                    val key = MangaCache.key(f, setup)
                    if (MangaCache.lines(done, key) == null) {
                        runOnUiThread { if (mine == working) status.text = L.t("Translating page ${i + 1}...", "أترجم صفحة ${i + 1}...") }
                        val bmp = MangaCache.decode(f) ?: throw Exception("not a picture")
                        val out = engine.translate(bmp) { s -> runOnUiThread { if (mine == working) status.text = L.t("Page ${i + 1}: ", "صفحة ${i + 1}: ") + s } }
                        if (mine != working) break
                        // a rough page is kept under another name: shown now, tried again next time
                        MangaCache.store(done, if (out.problem.isEmpty()) key else "$key-rough", out.picture, out.lines, out.regions)
                        if (out.problem.isNotEmpty()) failed[i] = out.problem
                        ready[i] = MangaCache.picture(done, if (out.problem.isEmpty()) key else "$key-rough")
                        bmp.recycle(); out.picture.recycle()
                    } else ready[i] = MangaCache.picture(done, key)
                    runOnUiThread {
                        if (mine != working || isDestroyed) return@runOnUiThread
                        status.text = failed[i].orEmpty()
                        if (mode == ReaderKit.WEBTOON) webtoon.notifyDataSetChanged() else if (i == at) draw(true, 0)
                    }
                } catch (e: Throwable) {
                    Swallow.note(e)
                    if (mine != working) break
                    failed[i] = if (e is OutOfMemoryError) L.t("the page is too big", "الصفحة كبيرة هواي") else ApiErrors.clean(e, L.ar)
                    runOnUiThread { if (mine == working) status.text = L.t("Page ${i + 1}: ", "صفحة ${i + 1}: ") + failed[i] }
                }
            }
            runOnUiThread { if (runningFor == mine) { running = false; translate() } }
        }
    }

    // ---- webtoon ----

    private val webtoon = object : BaseAdapter() {
        override fun getCount() = files.size
        override fun getItem(p: Int) = files[p]
        override fun getItemId(p: Int) = p.toLong()
        override fun getView(p: Int, old: View?, parent: ViewGroup?): View {
            val v = old as? PageView ?: PageView(this@ReaderActivity)
            v.minimumHeight = dp(320)
            v.layoutParams = AbsListView.LayoutParams(-1, -2)
            val f = shownFile(p) ?: return v
            v.tag = f.path
            val have = arts.get(f.path)
            if (have != null) { v.set(have); return v }
            v.set(null)
            if (!f.isFile) return v
            val now = session
            bg("reader-strip", applicationContext) {
                val art = try { arts.get(f.path) ?: PageArt.load(f)?.also { arts.put(f.path, it) } } catch (e: OutOfMemoryError) { arts.evictAll(); Swallow.note(e); null }
                runOnUiThread { if (now == session && v.tag == f.path) v.set(art) }
            }
            return v
        }
    }

    // ---- the next chapter, and a source that stops ----

    /** Near the end of a chapter that is all here: ask for the next one's first pages, so it opens at once. */
    private fun prepare() {
        if (files.isEmpty() || at < files.size - 4 || preparing == chapter) return
        preparing = chapter
        val id = series; val here = chapter; val now = session
        bg("reader-next", applicationContext) {
            try {
                val s = ShelfStore.load(applicationContext, id) ?: return@bg
                val next = Shelf.step(s, here, 1) ?: return@bg
                val pages = ShelfStore.open(applicationContext, id, next.id) ?: return@bg
                if (now != session) return@bg
                prepared = Ready(next.id, pages, System.currentTimeMillis())
                for (i in 0 until minOf(3, pages.files.size)) if (now == session) pages.fetch(i)
            } catch (e: Throwable) { Swallow.note(e) }
        }
    }

    private fun source(): String = ShelfStore.load(this, series)?.source.orEmpty()
    private fun pkg() = source().takeIf { it.startsWith("ext:") }?.split(':')?.getOrNull(1).orEmpty()

    private var afterCheck: (() -> Unit)? = null

    /** What went wrong, in the middle of the page, with what can be done about it. */
    private fun showHelp(why: String, check: String?, again: () -> Unit) {
        help.removeAllViews()
        help.addView(TextView(this).apply { text = why; textSize = 14f; setTextColor(Color.WHITE); gravity = Gravity.CENTER })
        fun add(label: String, click: () -> Unit) = help.addView(button(label) { click() }.apply {
            setTextColor(Night.cyan)
            background = android.graphics.drawable.GradientDrawable().apply { cornerRadius = dp(18).toFloat(); setColor(Night.field); setStroke(dp(1), Night.rule) }
        }, LinearLayout.LayoutParams(-1, -2).apply { setMargins(0, dp(10), 0, 0) })
        val from = source()
        if (from.startsWith("ext:")) add(L.t("Open in the browser and verify", "افتح المتصفح وتحقق")) {
            val app = applicationContext
            val name = pkg()
            bg("reader-site", app) {
                val address = check ?: try { ExtSeries.about(app, from).base } catch (e: Throwable) { Swallow.note(e); "" }
                runOnUiThread {
                    if (isDestroyed) return@runOnUiThread
                    if (!NetGate.allowedUrl(address)) { toast(L.t("This source didn't say where its site is.", "هالمصدر ما گال وين موقعه.")); return@runOnUiThread }
                    afterCheck = { help.visibility = View.GONE; again() }
                    startActivityForResult(VerifyActivity.intent(this, name, address), 71)
                }
            }
        }
        add(L.t("Try again", "أعد المحاولة")) { help.visibility = View.GONE; again() }
        add(L.t("Close", "سدّها")) { help.visibility = View.GONE }
        help.visibility = View.VISIBLE
    }

    @Deprecated("Deprecated in Java")
    override fun onActivityResult(request: Int, result: Int, data: android.content.Intent?) {
        super.onActivityResult(request, result, data)
        if (request == 71 && result == RESULT_OK) afterCheck?.also { afterCheck = null }?.invoke()
    }

    // ---- menus ----

    private fun modeName(m: String) = when (m) { ReaderKit.RTL -> L.t("right to left (manga)", "من اليمين (مانجا)"); ReaderKit.LTR -> L.t("left to right", "من اليسار"); else -> L.t("scroll up and down", "نزول وصعود") }

    private fun chooseMode() {
        val all = listOf(ReaderKit.WEBTOON, ReaderKit.RTL, ReaderKit.LTR)
        darkDialog(AlertDialog.Builder(this).setTitle(L.t("Reading mode for this series", "طريقة القراءة لهالمانجا")).setItems(all.map { modeName(it) }.toTypedArray()) { _, i ->
            mode = all[i]; prefs.putS("readerMode", mode); ShelfStore.edit(this, series) { it.mode = all[i] }; refresh()
        }.create())
    }

    private fun pageMenu(i: Int) {
        val f = shownFile(i)?.takeIf { it.isFile } ?: return
        val items = arrayOf(L.t("Translate this page again", "ترجم هالصفحة من جديد"), L.t("Save this page", "احفظ هالصفحة"), L.t("Use as the cover", "خليها الغلاف"), L.t("Bookmark this chapter", "علّم هالفصل"),
            L.t("The page's words (see and correct)", "كلام الصفحة (شوف وصحّح)"), if (speaking()) L.t("Stop reading", "وقف القراءة") else L.t("Read it to me", "اقريها الي"),
            L.t("What happened so far?", "شصار لحد هسه؟"), L.t("Scroll by itself", "تمرير تلقائي"), L.t("Night comfort (dim and warm)", "راحة العين (تعتيم ودفء)"))
        darkDialog(AlertDialog.Builder(this).setItems(items) { _, k ->
            when (k) {
                4 -> words(i)
                5 -> if (speaking()) hush() else readAloud(i)
                6 -> recap(i)
                7 -> if (mode != ReaderKit.WEBTOON) toast(L.t("For the up-and-down reading mode.", "يشتغل بطريقة القراءة نزول وصعود.")) else { bars(false); glideBar.visibility = View.VISIBLE; gliding(true) }
                8 -> comfortDialog()
                0 -> {
                    val source = files.getOrNull(i) ?: return@setItems
                    val done = ShelfStore.done(this, series, chapter)
                    val key = MangaCache.key(source, MangaCache.settings(this, prefs))
                    File(done, "$key.txt").delete(); ready.remove(i); failed.remove(i); cache.evictAll(); arts.evictAll()
                    translating = true; working++; refresh()
                }
                1 -> save(f)
                2 -> { ShelfStore.setCover(this, series, f); toast(L.t("Cover changed.", "تغيّر الغلاف.")) }
                else -> { ShelfStore.edit(this, series) { s -> s.chapters.firstOrNull { it.id == chapter }?.let { it.mark = !it.mark } }; toast(L.t("Done.", "تم.")) }
            }
        }.create())
    }

    // ---- scrolling by itself ----

    private lateinit var glideBar: LinearLayout
    private lateinit var glideButton: TextView
    private var glide = false
    private var glidedAt = 0L
    private val glider = ReaderKit.Glide()
    private val level get() = prefs.getI("readerGlide", 4).coerceIn(1, 10)
    private val tick = object : Runnable {
        override fun run() {
            if (!glide || isDestroyed) return
            val now = android.os.SystemClock.uptimeMillis()
            val by = glider.step(level, resources.displayMetrics.density, now - glidedAt)
            glidedAt = now
            if (by > 0) strip.scrollListBy(by)
            strip.postDelayed(this, 16)
        }
    }

    private fun gliding(on: Boolean) {
        if (!::glideBar.isInitialized) return
        glide = on
        glideButton.text = (if (on) "\u23F8 " else "\u25B6 ") + level
        strip.removeCallbacks(tick)
        if (on) { glidedAt = android.os.SystemClock.uptimeMillis(); strip.postDelayed(tick, 16) }
    }

    private fun speed(by: Int) { prefs.putI("readerGlide", (level + by).coerceIn(1, 10)); gliding(glide) }

    // ---- night comfort ----

    private lateinit var dimmer: View
    private lateinit var warmer: View
    private fun comfort() {
        dimmer.setBackgroundColor(Color.argb(prefs.getI("readerDim", 0).coerceIn(0, 75) * 255 / 100, 0, 0, 0))
        warmer.setBackgroundColor(Color.argb(prefs.getI("readerWarm", 0).coerceIn(0, 100) * 80 / 100, 255, 130, 0))
    }

    private fun comfortDialog() {
        val column = LinearLayout(this); column.orientation = LinearLayout.VERTICAL; column.setPadding(dp(18), dp(8), dp(18), dp(8))
        fun slider(label: String, key: String, top: Int) {
            column.addView(TextView(this).apply { text = label; setTextColor(Night.white); textSize = 13f; setPadding(0, dp(10), 0, 0) })
            column.addView(SeekBar(this).apply {
                max = top; progress = prefs.getI(key, 0)
                setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                    override fun onProgressChanged(s: SeekBar?, value: Int, byUser: Boolean) { if (byUser) { prefs.putI(key, value); comfort() } }
                    override fun onStartTrackingTouch(s: SeekBar?) {}
                    override fun onStopTrackingTouch(s: SeekBar?) {}
                })
            })
        }
        slider(L.t("Dim the page", "تعتيم الصفحة"), "readerDim", 75)
        slider(L.t("Warm colour (less blue)", "لون دافي (أزرق أقل)"), "readerWarm", 100)
        darkDialog(AlertDialog.Builder(this).setView(column).setPositiveButton(L.t("OK", "تمام"), null).create())
    }

    // ---- the words of a page ----

    /** The kept translation of a page: its folder and name, or null when the page is not translated. */
    private fun kept(i: Int): Pair<File, String>? = ready[i]?.let { f -> f.parentFile?.let { it to f.nameWithoutExtension } }

    private fun words(i: Int) {
        val (dir, key) = kept(i) ?: run { toast(L.t("Translate the page first.", "ترجم الصفحة أول.")); return }
        val lines = MangaCache.lines(dir, key).orEmpty()
        if (lines.isEmpty()) { toast(L.t("No words on this page.", "ما بهالصفحة كلام.")); return }
        darkDialog(AlertDialog.Builder(this).setTitle(L.t("Tap one to correct it", "اضغط على وحدة حتى تصححها"))
            .setItems(lines.map { it.second + "\n" + it.first }.toTypedArray()) { _, k -> correct(i, k, lines[k].first, lines[k].second) }.create())
    }

    private fun correct(i: Int, k: Int, original: String, translated: String) {
        val box = android.widget.EditText(this)
        box.setText(translated); box.setTextColor(Night.white)
        darkDialog(AlertDialog.Builder(this).setTitle(original).setView(box)
            .setPositiveButton(L.t("Save", "احفظ")) { _, _ -> rewrite(i, k, original, box.text.toString().trim()) }
            .setNeutralButton(L.t("Copy", "انسخ")) { _, _ -> (getSystemService(CLIPBOARD_SERVICE) as android.content.ClipboardManager).setPrimaryClip(android.content.ClipData.newPlainText("translation", "$original\n$translated")) }
            .setNegativeButton(L.t("Cancel", "إلغاء"), null).create())
    }

    private fun rewrite(i: Int, k: Int, original: String, text: String) {
        prefs.putS("mangaFixes", MangaText.addFix(prefs.getS("mangaFixes", ""), original, text))      // the same words come out your way from now on
        val (dir, key) = kept(i) ?: return
        val source = files.getOrNull(i) ?: return
        val regions = MangaCache.regions(dir, key)
        if (regions == null || k !in regions.indices) {       // an older page with no places saved: translate it again
            File(dir, "$key.txt").delete(); ready.remove(i); failed.remove(i); cache.evictAll(); arts.evictAll(); translating = true; working++; refresh(); return
        }
        regions[k].out = text
        val now = session
        bg("reader-rewrite", applicationContext) {
            val ok = try {
                val bmp = MangaCache.decode(source) ?: throw Exception("not a picture")
                val out = MangaEngine(applicationContext, prefs).reletter(bmp, regions)
                MangaCache.store(dir, key, out, regions.map { it.text to it.out }, regions)
                out.recycle(); bmp.recycle(); true
            } catch (e: Throwable) { Swallow.note(e); false }
            runOnUiThread {
                if (now != session || isDestroyed) return@runOnUiThread
                if (ok) { cache.evictAll(); arts.evictAll(); refresh() } else toast(L.t("Couldn't rewrite the page.", "ما قدرت أعيد كتابة الصفحة."))
            }
        }
    }

    private var tts: android.speech.tts.TextToSpeech? = null
    private fun speaking() = tts?.isSpeaking == true
    private fun hush() { try { tts?.stop() } catch (e: Exception) { Swallow.note(e) } }

    private fun readAloud(i: Int) {
        val lines = kept(i)?.let { (dir, key) -> MangaCache.lines(dir, key) }?.map { it.second }?.filter { it.isNotBlank() }.orEmpty()
        if (lines.isEmpty()) { toast(L.t("Translate the page first.", "ترجم الصفحة أول.")); return }
        fun go() {
            val engine = tts ?: return
            Lens.tag(prefs.getS("translateTo", "").ifBlank { Translate.defaultTarget(L.ar) })?.let { engine.language = java.util.Locale.forLanguageTag(it) }
            engine.setSpeechRate(prefs.getI("ttsSpeed", 100) / 100f)
            for ((n, line) in lines.withIndex()) engine.speak(line, if (n == 0) android.speech.tts.TextToSpeech.QUEUE_FLUSH else android.speech.tts.TextToSpeech.QUEUE_ADD, null, "p$n")
        }
        if (tts != null) { go(); return }
        tts = android.speech.tts.TextToSpeech(this) { st ->
            if (st == android.speech.tts.TextToSpeech.SUCCESS) go() else toast(L.t("This phone has no voice for reading.", "هالجوال ما بيه صوت للقراءة."))
        }
    }

    /** A reminder of the story from the pages already translated, up to the one you are on, so nothing ahead is given away. */
    private fun recap(i: Int) {
        if (prefs.getB("noAI", false)) { toast(L.t("AI is turned off in the settings.", "الذكاء مطفي بالإعدادات.")); return }
        val id = series; val here = chapter; val upTo = files.take(i + 1); val now = session
        val setup = MangaCache.settings(this, prefs)
        status.text = L.t("Gathering the story...", "ألملم القصة...")
        bg("reader-recap", applicationContext) {
            val app = applicationContext
            var answer = ""
            var why = ""
            try {
                val s = ShelfStore.load(app, id) ?: throw Exception("gone")
                fun said(c: String, pages: List<File>): List<String> {
                    val done = ShelfStore.done(app, id, c)
                    return pages.filter { it.isFile }.flatMap { f -> MangaCache.lines(done, MangaCache.key(f, setup))?.map { it.second }.orEmpty() }
                }
                var lines = said(here, upTo)
                var before = Shelf.step(s, here, -1)
                var chapters = 0
                while (before != null && chapters < 3 && lines.sumOf { it.length } < 6000) {
                    lines = said(before.id, ShelfStore.pages(app, id, before.id)) + lines
                    before = Shelf.step(s, before.id, -1); chapters++
                }
                if (lines.isEmpty()) why = L.t("Translate some pages first; I tell the story from them.", "ترجم كم صفحة أول، أني أحچي القصة منها.")
                else answer = Brain(app, prefs).completeBlocking(Manga.recapSystem(prefs.getS("translateTo", "").ifBlank { Translate.defaultTarget(L.ar) }, prefs.getI("translateDialect", 0)),
                    Manga.recapAsk(Manga.about(s.title, s.genre, s.about), lines), null).trim()
            } catch (e: Exception) { Swallow.note(e); why = ApiErrors.clean(e, L.ar) }
            runOnUiThread {
                if (now != session || isDestroyed) return@runOnUiThread
                status.text = ""
                darkDialog(AlertDialog.Builder(this).setTitle(L.t("So far", "لحد هسه")).setMessage(answer.ifEmpty { why }).setPositiveButton(L.t("OK", "تمام"), null).create())
            }
        }
    }

    private fun save(f: File) {
        if (Build.VERSION.SDK_INT < 29 && checkSelfPermission(android.Manifest.permission.WRITE_EXTERNAL_STORAGE) != android.content.pm.PackageManager.PERMISSION_GRANTED) {
            requestPermissions(arrayOf(android.Manifest.permission.WRITE_EXTERNAL_STORAGE), 9); toast(L.t("Allow storage, then save again.", "اسمح بالتخزين واحفظ مرة ثانية.")); return
        }
        bg("reader-save", applicationContext) {
            val ok = try {
                val name = "Capri-page-" + System.currentTimeMillis() + ".jpg"
                if (Build.VERSION.SDK_INT >= 29) {
                    val v = ContentValues().apply { put(MediaStore.Images.Media.DISPLAY_NAME, name); put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg"); put(MediaStore.Images.Media.RELATIVE_PATH, Environment.DIRECTORY_PICTURES + "/Capri") }
                    contentResolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, v)?.let { u -> contentResolver.openOutputStream(u)?.use { o -> f.inputStream().use { it.copyTo(o) } } } != null
                } else {
                    @Suppress("DEPRECATION")
                    val d = File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES), "Capri").also { it.mkdirs() }
                    f.copyTo(File(d, name), overwrite = true)
                    android.media.MediaScannerConnection.scanFile(applicationContext, arrayOf(File(d, name).path), null, null); true
                }
            } catch (e: Exception) { Swallow.note(e); false }
            runOnUiThread { toast(if (ok) L.t("Saved to Pictures.", "انحفظت بالصور.") else L.t("Couldn't save it.", "ما قدرت أحفظها.")) }
        }
    }
}
