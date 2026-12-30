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
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ListView
import android.widget.SeekBar
import android.widget.TextView
import android.widget.Toast
import java.io.File

/**
 * Reads a chapter from the library: right-to-left, left-to-right or one long webtoon scroll, full screen, with zoom. With translation on,
 * the page in front of you is translated first and the next ones are prepared while you read.
 */
class ReaderActivity : Activity() {
    private val prefs by lazy { Prefs(this) }
    private var series = ""
    private var chapter = ""
    private var files: List<File> = emptyList()
    private var mode = ReaderKit.RTL
    @Volatile private var at = 0
    @Volatile private var session = 0              // the chapter on screen
    @Volatile private var working = 0              // the translating worker that counts
    private var translating = true
    private val failed = java.util.concurrent.ConcurrentHashMap<Int, String>()
    private val ready = java.util.concurrent.ConcurrentHashMap<Int, File>()

    private lateinit var holder: FrameLayout
    private lateinit var zoom: ZoomView
    private lateinit var strip: ListView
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
        translating = prefs.getB("readerTranslate", true)
        val root = FrameLayout(this); root.setBackgroundColor(Color.BLACK)
        holder = FrameLayout(this); root.addView(holder, -1, -1)
        zoom = ZoomView(this)
        zoom.onTap = { x -> act(ReaderKit.tap(x, zoom.width, mode)) }
        zoom.onSwipe = { dx -> act(ReaderKit.swipe(dx, mode)) }
        zoom.onHold = { pageMenu(at) }
        strip = ListView(this); strip.divider = null; strip.dividerHeight = 0; strip.isVerticalScrollBarEnabled = false
        strip.adapter = webtoon
        strip.setOnItemClickListener { _, _, _, _ -> bars(top.visibility != View.VISIBLE) }
        strip.setOnItemLongClickListener { _, _, i, _ -> pageMenu(i); true }
        strip.setOnScrollListener(object : AbsListView.OnScrollListener {
            override fun onScrollStateChanged(v: AbsListView?, state: Int) {}
            override fun onScroll(v: AbsListView?, first: Int, visible: Int, total: Int) {
                if (mode != ReaderKit.WEBTOON || files.isEmpty()) return
                // the last page counts once its picture is really on the screen, not while empty placeholders fill it
                val end = first + visible >= total && total > 0 && v?.getChildAt(visible - 1)?.let { (it as? ImageView)?.drawable != null && it.bottom <= v.height } == true
                val page = if (end) files.size - 1 else first.coerceAtMost(files.size - 1)
                if (page != at) { at = page; progress(); translate() }
            }
        })
        holder.addView(zoom, -1, -1); holder.addView(strip, -1, -1)

        top = LinearLayout(this); top.setBackgroundColor(0xDD101018.toInt()); top.gravity = Gravity.CENTER_VERTICAL; top.fitsSystemWindows = true
        top.addView(button("\u2190") { finish() })
        title = TextView(this); title.setTextColor(Color.WHITE); title.textSize = 14f; title.maxLines = 2
        top.addView(title, LinearLayout.LayoutParams(0, -2, 1f))
        languageButton = button("") { translating = !translating; if (!translating) { working++; status.text = "" }; prefs.putB("readerTranslate", translating); refresh() }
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
        setContentView(root)
        bars(false)
        open(intent.getStringExtra("shelf").orEmpty(), intent.getStringExtra("chapter").orEmpty())
    }

    override fun onPause() { super.onPause(); keep() }
    override fun onDestroy() { session++; working++; super.onDestroy() }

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
        series = id; chapter = c.id; files = emptyList(); failed.clear(); ready.clear(); cache.evictAll()
        mode = ReaderKit.mode(s.mode, prefs.getS("readerMode", ReaderKit.RTL))
        title.text = s.title + "\n" + L.t("Chapter ", "الفصل ") + Shelf.label(c.number) + (if (c.name.isEmpty()) "" else " \u00B7 " + c.name)
        zoom.set(null); webtoon.notifyDataSetChanged()
        status.text = L.t("Opening...", "أفتح..."); bars(true)
        bg("reader-open", applicationContext) {
            var why = ""
            val found = try {
                ShelfStore.ensurePages(applicationContext, id, c.id) { n, of -> runOnUiThread { if (mine == session) status.text = L.t("Downloading page $n of $of...", "أنزّل صفحة $n من $of...") } }
            } catch (e: Throwable) { Swallow.note(e); why = ApiErrors.clean(e, L.ar); emptyList() }
            runOnUiThread {
                if (mine != session || isDestroyed) return@runOnUiThread
                files = found
                if (found.isEmpty()) { status.text = why.ifEmpty { L.t("This chapter has no pages here.", "هالفصل ما بيه صفحات.") }; return@runOnUiThread }
                status.text = ""
                at = c.at.coerceIn(0, found.size - 1)
                seek.max = found.size - 1
                ShelfStore.edit(this, id) { x -> x.opened = System.currentTimeMillis(); x.fresh = 0; x.chapters.firstOrNull { it.id == c.id }?.opened = System.currentTimeMillis() }
                bars(false); refresh()
            }
        }
    }

    private fun keep() {
        if (files.isEmpty()) return
        val page = at; val count = files.size; val open = chapter
        val end = page >= count - 1
        ShelfStore.edit(this, series) { s -> s.chapters.firstOrNull { it.id == open }?.let { c -> c.at = if (end) 0 else page; c.pages = count; c.opened = System.currentTimeMillis(); if (end) c.read = true } }
    }

    private fun refresh() {
        languageButton.text = if (translating) L.t("Translated", "مترجم") else L.t("Original", "الأصلي")
        modeButton.text = L.t("Reading: ", "القراءة: ") + modeName(mode)
        zoom.visibility = if (mode == ReaderKit.WEBTOON) View.GONE else View.VISIBLE
        strip.visibility = if (mode == ReaderKit.WEBTOON) View.VISIBLE else View.GONE
        seek.scaleX = if (mode == ReaderKit.RTL) -1f else 1f
        if (mode == ReaderKit.WEBTOON) { webtoon.notifyDataSetChanged(); strip.setSelection(at) } else draw(false, 0)
        progress(); translate()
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
        progress()
        if (mode == ReaderKit.WEBTOON) strip.setSelection(at) else draw(false, from)
        if (at == files.size - 1) keep()
        translate()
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
        for (i in at..minOf(at + 3, files.size - 1)) if (i >= 0 && !ready.containsKey(i) && !failed.containsKey(i)) return i
        return -1
    }

    private fun translate() {
        if (!translating || files.isEmpty() || wanted() < 0 || (running && runningFor == working)) return
        val mine = working
        running = true; runningFor = mine
        val list = files
        val done = ShelfStore.done(this, series, chapter)
        val setup = MangaCache.settings(this, prefs)
        bg("reader-translate", applicationContext) {
            val engine = MangaEngine(applicationContext, prefs) { mine == working }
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
                        if (out.problem.isEmpty()) MangaCache.store(done, key, out.picture, out.lines)
                        else {                       // shown, but not kept: it is tried again next time
                            MangaCache.picture(done, "$key-rough").outputStream().use { out.picture.compress(Bitmap.CompressFormat.JPEG, 92, it) }
                            failed[i] = out.problem
                        }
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
            val v = old as? ImageView ?: ImageView(this@ReaderActivity).apply { adjustViewBounds = true; scaleType = ImageView.ScaleType.FIT_CENTER; minimumHeight = dp(320) }
            v.layoutParams = AbsListView.LayoutParams(-1, -2)
            val f = shownFile(p) ?: return v
            v.tag = f.path
            val have = cache.get(f.path)
            if (have != null) { v.setImageBitmap(have); return v }
            v.setImageDrawable(null)
            val now = session
            bg("reader-strip", applicationContext) {
                val b = bitmap(f)
                runOnUiThread { if (now == session && v.tag == f.path) v.setImageBitmap(b) }
            }
            return v
        }
    }

    // ---- menus ----

    private fun modeName(m: String) = when (m) { ReaderKit.RTL -> L.t("right to left (manga)", "من اليمين (مانجا)"); ReaderKit.LTR -> L.t("left to right", "من اليسار"); else -> L.t("long scroll (manhwa)", "تمرير طويل (مانهوا)") }

    private fun chooseMode() {
        val all = listOf(ReaderKit.RTL, ReaderKit.LTR, ReaderKit.WEBTOON)
        darkDialog(AlertDialog.Builder(this).setTitle(L.t("Reading mode for this series", "طريقة القراءة لهالمانجا")).setItems(all.map { modeName(it) }.toTypedArray()) { _, i ->
            mode = all[i]; prefs.putS("readerMode", mode); ShelfStore.edit(this, series) { it.mode = all[i] }; refresh()
        }.create())
    }

    private fun pageMenu(i: Int) {
        val f = shownFile(i) ?: return
        val items = arrayOf(L.t("Translate this page again", "ترجم هالصفحة من جديد"), L.t("Save this page", "احفظ هالصفحة"), L.t("Use as the cover", "خليها الغلاف"), L.t("Bookmark this chapter", "علّم هالفصل"))
        darkDialog(AlertDialog.Builder(this).setItems(items) { _, k ->
            when (k) {
                0 -> {
                    val source = files.getOrNull(i) ?: return@setItems
                    val done = ShelfStore.done(this, series, chapter)
                    val key = MangaCache.key(source, MangaCache.settings(this, prefs))
                    File(done, "$key.txt").delete(); ready.remove(i); failed.remove(i); cache.evictAll()
                    translating = true; working++; refresh()
                }
                1 -> save(f)
                2 -> { ShelfStore.setCover(this, series, f); toast(L.t("Cover changed.", "تغيّر الغلاف.")) }
                else -> { ShelfStore.edit(this, series) { s -> s.chapters.firstOrNull { it.id == chapter }?.let { it.mark = !it.mark } }; toast(L.t("Done.", "تم.")) }
            }
        }.create())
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
