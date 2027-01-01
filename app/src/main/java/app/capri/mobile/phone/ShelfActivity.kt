package app.capri.mobile

import android.os.Build
import android.animation.ObjectAnimator
import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.text.InputType
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.animation.AlphaAnimation
import android.view.animation.AnimationSet
import android.view.animation.DecelerateInterpolator
import android.view.animation.LayoutAnimationController
import android.view.animation.TranslateAnimation
import android.widget.BaseAdapter
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.GridView
import android.widget.HorizontalScrollView
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ListView
import android.widget.ProgressBar
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import java.io.File
import java.util.concurrent.Executors

/** The manga library: your series, what is new in them, what you read last, finding new ones, and the downloads and settings. */
class ShelfActivity : Activity() {
    private val prefs by lazy { Prefs(this) }
    private lateinit var head: LinearLayout
    private lateinit var nav: LinearLayout
    private lateinit var body: FrameLayout
    private lateinit var status: TextView
    private var tab = LIBRARY
    private var browsingSources = false       // inside Browse: the extensions screen instead of the sources
    private var query = ""                    // the library's search box
    private var category = ""
    private var unreadOnly = false
    private val selected = LinkedHashSet<String>()   // chapters picked on the series page
    private var chapterFilter = 0             // 0 all, 1 unread, 2 bookmarked, 3 downloaded
    private var aboutOpen = false
    private var listFor = ""
    private var listAt = 0
    private var listTop = 0
    private var chapterList: ListView? = null
    private var open: String? = null          // the series being looked at
    private var from = ""                     // the source being browsed; empty shows the list of sources
    private var round = 0
    private val loader = Executors.newFixedThreadPool(3)
    private val main = Handler(Looper.getMainLooper())
    private val covers = object : android.util.LruCache<String, Bitmap>((Runtime.getRuntime().maxMemory() / 10).toInt()) {
        override fun sizeOf(key: String, value: Bitmap) = value.byteCount
    }

    private class Card(val title: String, val note: String, val file: File?, val url: String, val progress: Int, val click: () -> Unit, val hold: () -> Unit = {}, val badge: Int = 0, val ext: String = "")

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()
    private fun toast(s: String) = Toast.makeText(this, s, Toast.LENGTH_LONG).show()
    private fun box(fill: Int, edge: Int, radius: Int) = GradientDrawable().apply { cornerRadius = dp(radius).toFloat(); setColor(fill); setStroke(dp(1), edge) }

    private fun press(v: View) {
        v.setOnTouchListener { x, e ->
            when (e.actionMasked) {
                MotionEvent.ACTION_DOWN -> x.animate().scaleX(0.95f).scaleY(0.95f).setDuration(90).start()
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> x.animate().scaleX(1f).scaleY(1f).setDuration(160).start()
            }
            false
        }
    }

    private fun pill(label: String, strong: Boolean = false, click: () -> Unit) = TextView(this).apply {
        text = label; textSize = 13f; gravity = Gravity.CENTER; setPadding(dp(14), dp(9), dp(14), dp(9))
        setTextColor(if (strong) Night.ground else Night.cyan)
        background = if (strong) box(Night.cyan, Night.cyan, 18) else box(Night.field, Night.rule, 18)
        setOnClickListener { click() }; press(this)
    }

    private fun words(t: String, size: Float, color: Int, bold: Boolean = false) = TextView(this).apply {
        text = t; textSize = size; setTextColor(color); if (bold) setTypeface(typeface, Typeface.BOLD)
    }

    // items slide up one after another when a screen appears
    private fun entrance(): LayoutAnimationController {
        val set = AnimationSet(true)
        set.addAnimation(AlphaAnimation(0f, 1f))
        set.addAnimation(TranslateAnimation(0f, 0f, dp(28).toFloat(), 0f))
        set.duration = 260; set.interpolator = DecelerateInterpolator()
        return LayoutAnimationController(set, 0.08f)
    }

    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        L.init(prefs); Night.useFrom(prefs)
        window.statusBarColor = Night.ground; window.navigationBarColor = Night.ground
        val root = LinearLayout(this); root.orientation = LinearLayout.VERTICAL; root.setBackgroundColor(Night.ground); root.fitsSystemWindows = true
        head = LinearLayout(this); head.gravity = Gravity.CENTER_VERTICAL; head.setPadding(dp(14), dp(10), dp(10), dp(6))
        root.addView(head)
        status = words("", 12f, Night.faint); status.setPadding(dp(14), 0, dp(14), dp(4))
        root.addView(status)
        body = FrameLayout(this)
        root.addView(body, LinearLayout.LayoutParams(-1, 0, 1f))
        nav = LinearLayout(this); nav.setBackgroundColor(Night.field); nav.setPadding(dp(4), dp(4), dp(4), dp(6))
        root.addView(nav)
        setContentView(root)
        take(intent)
        UpdateNotice.onOpen(this)
    }

    override fun onNewIntent(i: Intent) { super.onNewIntent(i); intent = i; take(i) }
    override fun onResume() { super.onResume(); if (tab != BROWSE || open != null) show(); main.post(tick) }
    override fun onPause() { super.onPause(); main.removeCallbacks(tick) }
    override fun onDestroy() { round++; loader.shutdownNow(); super.onDestroy() }

    // the background translator's progress, shown while this screen is up
    private var wasBusy = false
    private val tick: Runnable = object : Runnable {
        override fun run() {
            val busy = MangaWorkService.current != null
            if (busy) status.text = MangaWorkService.progress
            else if (wasBusy) { status.text = ""; if (tab != BROWSE || open != null) show() }
            wasBusy = busy
            main.postDelayed(this, 1500L)
        }
    }

    @Suppress("DEPRECATION")
    private fun take(i: Intent) {
        val uris = ArrayList<Uri>()
        try {
            if (i.action == Intent.ACTION_SEND_MULTIPLE) i.getParcelableArrayListExtra<Uri>(Intent.EXTRA_STREAM)?.let { uris.addAll(it) }
            else if (i.action == Intent.ACTION_SEND || i.action == Intent.ACTION_VIEW) (i.getParcelableExtra<Uri>(Intent.EXTRA_STREAM) ?: i.data)?.let { uris.add(it) }
        } catch (e: Exception) { Swallow.note(e) }
        uris.removeAll { it.scheme != "content" }        // another app may not point us at our own private files
        if (uris.isNotEmpty()) { i.action = null; add(uris) }
        show()
        followPage?.let { followPage = null; follow("web", it, "", "") }
    }

    @Deprecated("Deprecated in Java")
    override fun onBackPressed() {
        if (selected.isNotEmpty()) { selected.clear(); show() }
        else if (open == null && tab == BROWSE && extOpen.isNotEmpty()) { extOpen = ""; show() }
        else if (open == null && tab == BROWSE && !browsingSources && from.isNotEmpty()) leaveSource()
        else if (open == null && tab == BROWSE && !browsingSources && everywhere.isNotEmpty()) leaveEverywhere()
        else if (open != null) { open = null; show() }
        else if (tab != LIBRARY) { tab = LIBRARY; show() }
        else super.onBackPressed()
    }

    private fun show() {
        // keep the place in the chapter list across redraws
        chapterList?.let { listAt = it.firstVisiblePosition; listTop = it.getChildAt(0)?.top ?: 0 }
        chapterList = null
        head.removeAllViews(); body.removeAllViews(); nav.removeAllViews()
        val series = open?.let { ShelfStore.load(this, it) }
        if (series != null) { nav.visibility = View.GONE; showSeries(series); return }
        open = null; selected.clear()
        nav.visibility = View.VISIBLE
        buildNav()
        val title = listOf(L.t("Library", "المكتبة"), L.t("Updates", "التحديثات"), L.t("History", "السجل"), L.t("Browse", "تصفح"), L.t("More", "المزيد"))[tab]
        head.addView(words(title, 20f, Night.white, true), LinearLayout.LayoutParams(0, -2, 1f))
        when (tab) { LIBRARY -> library(); UPDATES -> updates(); HISTORY -> history(); BROWSE -> browse(); else -> more() }
    }

    private fun buildNav() {
        val items = listOf("manga" to L.t("Library", "المكتبة"), "updates" to L.t("Updates", "التحديثات"), "history" to L.t("History", "السجل"),
            "browser" to L.t("Browse", "تصفح"), "more" to L.t("More", "المزيد"))
        for ((n, item) in items.withIndex()) {
            val on = n == tab
            val cell = LinearLayout(this); cell.orientation = LinearLayout.VERTICAL; cell.gravity = Gravity.CENTER
            val icon = ImageView(this); icon.setImageDrawable(IconDrawable(item.first, if (on) Night.cyan else Night.faint)); icon.setPadding(0, dp(5), 0, dp(5))
            if (on) icon.background = box(Night.ground, Night.rule, 16)
            cell.addView(icon, LinearLayout.LayoutParams(dp(52), dp(30)))
            cell.addView(words(item.second, 10.5f, if (on) Night.cyan else Night.faint).apply { gravity = Gravity.CENTER })
            cell.setOnClickListener { if (tab != n) { tab = n; round++; status.text = ""; show() } }
            press(cell)
            nav.addView(cell, LinearLayout.LayoutParams(0, -2, 1f))
        }
    }

    private fun choose(title: String, entries: List<Pair<String, () -> Unit>>) {
        darkDialog(AlertDialog.Builder(this).setTitle(title).setItems(entries.map { it.first }.toTypedArray()) { _, i -> entries[i].second() }.create())
    }

    private fun ask(title: String, hint: String, value: String, ok: (String) -> Unit) {
        val field = EditText(this); field.setText(value); field.hint = hint; field.setTextColor(Night.white); field.setHintTextColor(Night.faint)
        field.inputType = InputType.TYPE_CLASS_TEXT
        darkDialog(AlertDialog.Builder(this).setTitle(title).setView(field).setPositiveButton(L.t("OK", "تمام")) { _, _ -> ok(field.text.toString().trim()) }
            .setNegativeButton(L.t("Cancel", "إلغاء"), null).create())
    }

    // ---- the library ----

    private fun emptyNote(icon: String, text: String, action: String = "", click: () -> Unit = {}) {
        val empty = LinearLayout(this); empty.orientation = LinearLayout.VERTICAL; empty.gravity = Gravity.CENTER; empty.setPadding(dp(32), dp(20), dp(32), dp(60))
        empty.addView(words(icon, 54f, Night.cyan).apply { gravity = Gravity.CENTER })
        empty.addView(words(text, 14f, Night.faint).apply { gravity = Gravity.CENTER; setPadding(0, dp(8), 0, dp(18)) })
        if (action.isNotEmpty()) empty.addView(pill(action, true) { click() }, LinearLayout.LayoutParams(-2, -2))
        body.addView(empty, -1, -1)
        ObjectAnimator.ofFloat(empty, "alpha", 0f, 1f).setDuration(350).start()
    }

    private fun sortName(k: String) = when (k) { "title" -> L.t("Name", "الاسم"); "unread" -> L.t("Unread", "غير المقروء"); "added" -> L.t("Date added", "تاريخ الإضافة"); else -> L.t("Last read", "آخر قراءة") }

    private fun library() {
        head.addView(pill(L.t("+ Add", "+ إضافة"), true) { addMenu() })
        val all = ShelfStore.all(this)
        if (all.isEmpty()) {
            emptyNote("\u25A4", L.t("Your library is empty.\nGive me a manga file and I'll translate it and keep it here.", "مكتبتك فاضية.\nعطني ملف مانجا وأترجمه وأحفظه هنا."), L.t("+ Add manga", "+ أضف مانجا")) { addMenu() }
            return
        }
        val column = LinearLayout(this); column.orientation = LinearLayout.VERTICAL
        val shown = FrameLayout(this)
        fun refill() {
            shown.removeAllViews()
            val list = Shelf.view(all, query, category, unreadOnly, prefs.getS("mangaSort", "read"))
            if (list.isEmpty()) { shown.addView(words(L.t("Nothing matches.", "ما في شي مطابق."), 13f, Night.faint).apply { gravity = Gravity.CENTER; setPadding(dp(20), dp(40), dp(20), 0) }, -1, -2); return }
            grid(list.map { s ->
                val read = s.chapters.size - s.unread
                val note = (if (s.fresh > 0) L.t("${s.fresh} new", "${s.fresh} جديد") + "  \u2022 " else "") + L.t("${s.chapters.size} chapters", "${s.chapters.size} فصل")
                Card(s.title, note, ShelfStore.cover(this, s), "", if (s.chapters.isEmpty()) 0 else read * 100 / s.chapters.size, { openSeries(s.id) }, { seriesMenu(s) }, s.unread)
            }, shown)
        }
        val search = EditText(this); search.hint = L.t("Search your library", "دوّر بمكتبتك"); search.setText(query); search.setSingleLine(); search.textSize = 14f
        search.setTextColor(Night.white); search.setHintTextColor(Night.faint)
        search.addTextChangedListener(object : android.text.TextWatcher {
            override fun beforeTextChanged(t: CharSequence?, a: Int, b: Int, c: Int) {}
            override fun onTextChanged(t: CharSequence?, a: Int, b: Int, c: Int) {}
            override fun afterTextChanged(t: android.text.Editable?) { val now = t?.toString().orEmpty(); if (now != query) { query = now; refill() } }
        })
        column.addView(search, LinearLayout.LayoutParams(-1, -2).apply { setMargins(dp(12), 0, dp(12), 0) })
        val chips = LinearLayout(this); chips.setPadding(dp(12), dp(2), dp(12), dp(4))
        fun chip(label: String, on: Boolean, click: () -> Unit) = chips.addView(pill(label, on) { click() }, LinearLayout.LayoutParams(-2, -2).apply { setMargins(0, 0, dp(6), 0) })
        chip("\u21C5 " + sortName(prefs.getS("mangaSort", "read")), false) {
            choose(L.t("Order by", "رتّب حسب"), listOf("read", "title", "unread", "added").map { k -> sortName(k) to { prefs.putS("mangaSort", k); show() } })
        }
        chip(L.t("Unread only", "غير المقروء"), unreadOnly) { unreadOnly = !unreadOnly; show() }
        val names = Shelf.categories(all)
        if (category !in names) category = ""
        if (names.isNotEmpty()) {
            chip(L.t("All", "الكل"), category.isEmpty()) { category = ""; show() }
            for (n in names) chip(n, category == n) { category = n; show() }
        }
        column.addView(HorizontalScrollView(this).apply { isHorizontalScrollBarEnabled = false; addView(chips) })
        column.addView(shown, LinearLayout.LayoutParams(-1, 0, 1f))
        body.addView(column, -1, -1)
        refill()
    }

    private fun openSeries(id: String) { if (listFor != id) { listFor = id; listAt = 0; listTop = 0; chapterFilter = 0; aboutOpen = false }; selected.clear(); open = id; show() }

    private fun setCategory(s: Shelf.Series) {
        val entries = ArrayList<Pair<String, () -> Unit>>()
        fun put(name: String) { ShelfStore.edit(this, s.id) { it.category = name }; show() }
        for (n in Shelf.categories(ShelfStore.all(this))) entries.add(n to { put(n) })
        entries.add(L.t("+ New category", "+ تصنيف جديد") to { ask(L.t("Category name", "اسم التصنيف"), "", "") { put(it.take(30)) } })
        if (s.category.isNotEmpty()) entries.add(L.t("No category", "بدون تصنيف") to { put("") })
        choose(L.t("Category", "التصنيف"), entries)
    }

    // ---- updates and history ----

    private fun ago(at: Long): String = android.text.format.DateUtils.getRelativeTimeSpanString(at, System.currentTimeMillis(), android.text.format.DateUtils.MINUTE_IN_MILLIS).toString()

    private fun rows(items: List<Pair<Shelf.Series, Shelf.Chapter>>, note: (Shelf.Chapter) -> String, hold: (Shelf.Series, Shelf.Chapter) -> Unit) {
        val list = ListView(this); list.divider = null; list.dividerHeight = 0
        list.adapter = object : BaseAdapter() {
            override fun getCount() = items.size
            override fun getItem(p: Int) = items[p]
            override fun getItemId(p: Int) = p.toLong()
            override fun getView(p: Int, old: View?, parent: ViewGroup?): View {
                val (s, c) = items[p]
                val row = LinearLayout(this@ShelfActivity); row.gravity = Gravity.CENTER_VERTICAL; row.setPadding(dp(14), dp(8), dp(10), dp(8))
                val cover = ImageView(this@ShelfActivity); cover.scaleType = ImageView.ScaleType.CENTER_CROP; cover.background = box(Night.field, Night.rule, 8); cover.clipToOutline = true
                row.addView(cover, LinearLayout.LayoutParams(dp(46), dp(64)))
                show(cover, ShelfStore.cover(this@ShelfActivity, s).takeIf { it.isFile }, "")
                cover.setOnClickListener { openSeries(s.id) }
                val text = LinearLayout(this@ShelfActivity); text.orientation = LinearLayout.VERTICAL; text.setPadding(dp(12), 0, dp(8), 0)
                text.addView(words(s.title, 14.5f, if (c.read) Night.faint else Night.white).apply { maxLines = 1; ellipsize = android.text.TextUtils.TruncateAt.END })
                text.addView(words(chapterTitle(c), 12f, Night.cyan).apply { maxLines = 1 })
                text.addView(words(note(c), 11f, Night.faint))
                row.addView(text, LinearLayout.LayoutParams(0, -2, 1f))
                row.addView(pill("\u25B6") { read(s, c) }.apply { isFocusable = false })
                return row
            }
        }
        list.setOnItemClickListener { _, _, i, _ -> read(items[i].first, items[i].second) }
        list.setOnItemLongClickListener { _, _, i, _ -> hold(items[i].first, items[i].second); true }
        list.layoutAnimation = entrance()
        body.addView(list, -1, -1)
    }

    private fun updates() {
        head.addView(pill(if (checking) L.t("Checking...", "أشيّك...") else L.t("\u21BB Check now", "\u21BB شيّك"), true) { checkAll() })
        val items = Shelf.updates(ShelfStore.all(this))
        if (items.isEmpty()) { emptyNote("\u2726", L.t("New chapters of the series you follow show up here.", "الفصول الجديدة للمانجا اللي تتابعها تطلع هنا.")); return }
        rows(items, { ago(it.found) }) { s, c ->
            choose(s.title, listOf(
                L.t("Download", "نزّل") to { MangaWorkService.add(applicationContext, s.id, listOf(c.id), false) },
                L.t("Download and translate", "نزّل وترجم") to { translate(s, listOf(c)) },
                L.t("Mark as read", "علّمه مقروء") to { ShelfStore.edit(this, s.id) { x -> x.chapters.firstOrNull { it.id == c.id }?.read = true }; show() },
                L.t("Open the series", "افتح المانجا") to { openSeries(s.id) }))
        }
    }

    private fun checkAll() {
        if (checking) return
        val followed = ShelfStore.all(this).filter { it.source != "files" }
        if (followed.isEmpty()) { toast(L.t("Follow a series from Browse first.", "تابع مانجا من تصفح أول.")); return }
        checking = true; show()
        val app = applicationContext
        bg("shelf-updates", app) {
            var found = 0
            var failed = 0
            try {
                for ((n, s) in followed.withIndex()) {
                    main.post { if (!isDestroyed) status.text = L.t("Checking ${n + 1}/${followed.size}: ${s.title}", "أشيّك ${n + 1}/${followed.size}: ${s.title}") }
                    try {
                        val before = s.chapters.size
                        val now = ShelfStore.follow(app, s.source, s.ref, s.title, "")
                        if (now == null) failed++ else found += maxOf(0, now.chapters.size - before)
                    } catch (e: Throwable) { Swallow.note(e); failed++ }
                }
            } finally {
                checking = false
                main.post {
                    if (isDestroyed) return@post
                    status.text = L.t("$found new chapters.", "$found فصل جديد.") + if (failed > 0) L.t(" $failed series couldn't be checked.", " وما قدرت أشيّك على $failed.") else ""
                    if (open == null) show()
                }
            }
        }
    }

    private fun history() {
        val items = Shelf.history(ShelfStore.all(this))
        if (items.isEmpty()) { emptyNote("\u25F7", L.t("What you read shows up here.", "اللي تقراه يطلع هنا.")); return }
        rows(items, { c -> ago(c.opened) + (if (c.at > 0) L.t("  \u2022 page ${c.at + 1}", "  \u2022 صفحة ${c.at + 1}") else "") }) { s, _ ->
            choose(s.title, listOf(
                L.t("Open the series", "افتح المانجا") to { openSeries(s.id) },
                L.t("Remove from history", "شيله من السجل") to { ShelfStore.edit(this, s.id) { x -> x.chapters.forEach { it.opened = 0 } }; show() }))
        }
    }

    private fun addMenu() = choose(L.t("Add manga", "أضف مانجا"), listOf(
        L.t("Chapter files (CBZ, ZIP, PDF) - pick as many as you like", "ملفات فصول (CBZ أو ZIP أو PDF) - اختر كم ما تريد") to { pick("*/*") },
        L.t("Pictures (one chapter)", "صور (فصل واحد)") to { pick("image/*") },
        L.t("Find online", "دوّر بالنت") to { tab = BROWSE; browsingSources = false; show() },
        L.t("A series page address", "رابط صفحة المانجا") to {
            ask(L.t("Address of the series page", "رابط صفحة المانجا"), "https://", "") { a -> if (a.startsWith("http")) follow("web", a, "", "") }
        },
        L.t("Translate single pages without saving", "ترجم صفحات بدون حفظ") to { startActivity(Intent(this, MangaActivity::class.java)); Unit }))

    private fun pick(type: String) {
        val i = Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType(type).putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true)
        try { startActivityForResult(i, PICK) } catch (e: Exception) { toast(L.t("No file picker on this phone.", "ما في منتقي ملفات.")) }
    }

    override fun onActivityResult(request: Int, result: Int, data: Intent?) {
        super.onActivityResult(request, result, data)
        if (result != RESULT_OK) return
        if (request == CHECK) { afterCheck?.also { afterCheck = null }?.invoke(); return }
        if (request == BACKUP) { data?.data?.let { backup(it) }; return }
        if (request == RESTORE) { data?.data?.let { restore(it) }; return }
        if (request != PICK) return
        val uris = ArrayList<Uri>()
        val clip = data?.clipData
        if (clip != null) for (k in 0 until clip.itemCount) uris.add(clip.getItemAt(k).uri) else data?.data?.let { uris.add(it) }
        if (uris.isNotEmpty()) add(uris)
    }

    private fun add(uris: List<Uri>) {
        status.text = L.t("Adding...", "أضيف...")
        val app = applicationContext
        bg("shelf-import", app) {
            val touched = try { ShelfStore.import(app, uris) { t -> main.post { status.text = L.t("Adding $t...", "أضيف $t...") } } } catch (e: Throwable) { Swallow.note(e); emptyList() }
            main.post {
                if (isDestroyed) return@post
                status.text = ""
                if (touched.isEmpty()) { toast(L.t("I couldn't find pages in that.", "ما لقيت صفحات بالملف.")); return@post }
                tab = LIBRARY; openSeries(touched.first().id)
                val s = touched.first()
                darkDialog(AlertDialog.Builder(this).setTitle(s.title)
                    .setMessage(L.t("Added. Translate everything now? It runs in the background and you can start reading any time.", "انضافت. أترجمها كلها هسه؟ تشتغل بالخلفية وتكدر تبدأ تقرا أي وقت."))
                    .setPositiveButton(L.t("Translate all", "ترجم الكل")) { _, _ -> for (x in touched) translate(x, x.chapters.filter { !it.translated }) }
                    .setNeutralButton(L.t("Change the name", "غيّر الاسم")) { _, _ -> rename(s) }
                    .setNegativeButton(L.t("Later", "بعدين"), null).create())
            }
        }
    }

    private fun translate(s: Shelf.Series, chapters: List<Shelf.Chapter>) {
        if (chapters.isEmpty()) { toast(L.t("Already translated.", "مترجمة من قبل.")); return }
        MangaWorkService.add(applicationContext, s.id, Shelf.sorted(chapters).map { it.id })
        status.text = L.t("Translating in the background...", "أترجم بالخلفية...")
    }

    private fun downloadAhead(s: Shelf.Series) {
        fun get(count: Int) {
            val wanted = Shelf.ahead(s, s.chapters.size).filter { !downloaded(s, it) }.take(count)
            if (wanted.isEmpty()) { toast(L.t("Nothing left to download.", "ما بقى شي ينتزل.")); return }
            MangaWorkService.add(applicationContext, s.id, wanted.map { it.id }, false)
            status.text = L.t("Downloading ${wanted.size} in the background...", "أنزّل ${wanted.size} بالخلفية...")
        }
        choose(L.t("From where you are", "من وين ما وصلت"), listOf(
            L.t("Next chapter", "الفصل الجاي") to { get(1) }, L.t("Next 5", "الخمسة الجاية") to { get(5) },
            L.t("Next 10", "العشرة الجاية") to { get(10) }, L.t("All unread", "كل غير المقروء") to { get(Int.MAX_VALUE) }))
    }

    /** What the translator remembers about this series, yours to correct. */
    private fun translationNotes(s: Shelf.Series) {
        val book = ShelfStore.book(this, s)
        val column = LinearLayout(this); column.orientation = LinearLayout.VERTICAL; column.setPadding(dp(18), dp(6), dp(18), 0)
        fun field(label: String, value: String, hint: String, lines: Int): EditText {
            column.addView(words(label, 12.5f, Night.cyan).apply { setPadding(0, dp(10), 0, 0) })
            return EditText(this).apply { setText(value); this.hint = hint; textSize = 14f; setTextColor(Night.white); setHintTextColor(Night.faint); minLines = lines; gravity = Gravity.TOP; column.addView(this) }
        }
        val names = field(L.t("Names, one per line", "الأسماء، كل اسم بسطر"), book.names, "Jin-Woo = جين وو", 3)
        val cast = field(L.t("Who is male or female", "جنس الشخصيات"), book.cast, "جين وو = male", 2)
        val note = field(L.t("Anything the translator should know", "أي شي تريد المترجم يعرفه"), book.note, L.t("e.g. the hero talks rudely", "مثلاً: البطل حچيه خشن"), 2)
        val careful = android.widget.CheckBox(this).apply {
            text = L.t("Careful translation (checks each page twice, all series; uses more of your brain's quota)", "ترجمة متأنية (يراجع كل صفحة مرتين، لكل المانجات، وتستهلك حصة أكثر)")
            setTextColor(Night.white); textSize = 13f; isChecked = prefs.getB("mangaCareful", false)
        }
        column.addView(careful)
        darkDialog(AlertDialog.Builder(this).setTitle(s.title).setView(android.widget.ScrollView(this).apply { addView(column) })
            .setPositiveButton(L.t("Save", "احفظ")) { _, _ ->
                book.names = names.text.toString(); book.cast = cast.text.toString(); book.note = note.text.toString(); prefs.putB("mangaCareful", careful.isChecked)
                toast(L.t("Used for the pages translated from now on.", "تنطبق على الصفحات الي تنترجم من هسه."))
            }.setNegativeButton(L.t("Cancel", "إلغاء"), null).create())
    }

    private fun rename(s: Shelf.Series) = ask(L.t("Name", "الاسم"), s.title, s.title) { t ->
        if (t.isNotEmpty()) { ShelfStore.edit(this, s.id) { it.title = t }; show() }
    }

    private fun seriesMenu(s: Shelf.Series) {
        val entries = ArrayList<Pair<String, () -> Unit>>()
        entries.add(L.t("Translate all chapters", "ترجم كل الفصول") to { translate(s, s.chapters.filter { !it.translated }) })
        if (s.source != "files") entries.add(L.t("Check for new chapters", "شيّك على فصول جديدة") to { refresh(s) })
        if (s.source != "files") entries.add(L.t("Download the next ones", "نزّل الفصول الجاية") to { downloadAhead(s) })
        if (s.source.startsWith("ext:")) entries.add(L.t("Open on the site (and verify)", "افتحها بالموقع (وتحقق)") to {
            val app = applicationContext
            status.text = L.t("Opening the site...", "أفتح الموقع...")
            bg("shelf-site", app) {
                val page = try { ExtSeries.about(app, s.source, s.ref).let { it.page.ifEmpty { it.base } } } catch (e: Throwable) { Swallow.note(e); "" }
                main.post { if (!isDestroyed) { status.text = ""; openCheck(s.source, page) { refresh(s) } } }
            }
            Unit
        })
        if (s.source != "files") entries.add(L.t("Look for it in other sources", "دوّر عليها بمصادر ثانية") to {
            open = null; tab = BROWSE; browsingSources = false; from = ""; searchEverywhere(s.title)
        })
        entries.add(L.t("Translation: names and style", "الترجمة: الأسماء والأسلوب") to { translationNotes(s) })
        entries.add(L.t("Change the name", "غيّر الاسم") to { rename(s) })
        entries.add(L.t("Category", "التصنيف") to { setCategory(s) })
        entries.add(L.t("Mark all as unread", "علّم الكل غير مقروء") to { ShelfStore.edit(this, s.id) { x -> x.chapters.forEach { it.read = false; it.at = 0 } }; show() })
        entries.add(L.t("Delete from the library", "احذف من المكتبة") to {
            darkDialog(AlertDialog.Builder(this).setMessage(L.t("Delete ${s.title} and its pages?", "تحذف ${s.title} وصفحاتها؟"))
                .setPositiveButton(L.t("Delete", "احذف")) { _, _ -> ShelfStore.delete(this, s.id); open = null; selected.clear(); show() }
                .setNegativeButton(L.t("Cancel", "إلغاء"), null).create())
        })
        choose(s.title, entries)
    }

    // ---- one series ----

    private fun chapterTitle(c: Shelf.Chapter) =
        listOf(if (c.number >= 0) L.t("Chapter ", "الفصل ") + Shelf.label(c.number) else "", c.name).filter { it.isNotBlank() }.joinToString(" \u00B7 ")

    private fun downloaded(s: Shelf.Series, c: Shelf.Chapter) = File(ShelfStore.chapterDir(this, s.id, c.id), "order.txt").isFile

    private fun showSeries(s: Shelf.Series) {
        val ascending = prefs.getB("mangaAscending", true)
        val every = Shelf.sorted(s.chapters).let { if (ascending) it else it.reversed() }
        val chapters = every.filter { c -> when (chapterFilter) { 1 -> !c.read; 2 -> c.mark; 3 -> downloaded(s, c); else -> true } }
        selected.retainAll(chapters.map { it.id }.toSet())
        if (selected.isEmpty()) {
            head.addView(pill("\u2190") { open = null; show() })
            head.addView(words(s.title, 17f, Night.white, true).apply { maxLines = 2; setPadding(dp(10), 0, dp(10), 0) }, LinearLayout.LayoutParams(0, -2, 1f))
            head.addView(pill("\u22EE") { seriesMenu(s) })
        } else {
            head.addView(pill("\u2715") { selected.clear(); show() })
            head.addView(words(L.t("${selected.size} selected", "محدد ${selected.size}"), 17f, Night.white, true).apply { setPadding(dp(10), 0, dp(10), 0) }, LinearLayout.LayoutParams(0, -2, 1f))
            head.addView(pill(L.t("All", "الكل")) { selected.addAll(chapters.map { it.id }); show() })
        }

        val top = LinearLayout(this); top.orientation = LinearLayout.VERTICAL; top.setPadding(dp(14), dp(6), dp(14), dp(6))
        val upper = LinearLayout(this)
        val cover = ImageView(this); cover.scaleType = ImageView.ScaleType.CENTER_CROP; cover.background = box(Night.field, Night.rule, 10); cover.clipToOutline = true
        upper.addView(cover, LinearLayout.LayoutParams(dp(110), dp(160)))
        show(cover, ShelfStore.cover(this, s).takeIf { it.isFile }, "")
        val side = LinearLayout(this); side.orientation = LinearLayout.VERTICAL; side.setPadding(dp(14), 0, 0, 0)
        if (s.author.isNotEmpty()) side.addView(words(s.author, 13f, Night.white))
        val state = when (s.status) { "ongoing" -> L.t("Ongoing", "مستمرة"); "completed" -> L.t("Completed", "مكتملة"); "hiatus" -> L.t("On hiatus", "متوقفة مؤقتاً"); "cancelled" -> L.t("Cancelled", "ملغية"); else -> s.status }
        if (state.isNotEmpty()) side.addView(words(state, 12.5f, Night.cyan))
        side.addView(words(L.t("${s.chapters.size - s.unread} of ${s.chapters.size} read", "قريت ${s.chapters.size - s.unread} من ${s.chapters.size}"), 13f, Night.faint))
        side.addView(words(L.t("${s.chapters.count { it.translated }} translated", "${s.chapters.count { it.translated }} مترجم") + (if (s.category.isNotEmpty()) "  \u2022 " + s.category else ""), 13f, Night.faint))
        val next = Shelf.resume(s)
        if (next != null) side.addView(pill("\u25B6 " + (if (next.opened > 0) L.t("Continue", "كمّل") else L.t("Start reading", "ابدأ القراءة")) + " " + Shelf.label(next.number), true) { read(s, next) },
            LinearLayout.LayoutParams(-1, -2).apply { setMargins(0, dp(10), 0, 0) })
        side.addView(pill(L.t("Translate all", "ترجم الكل")) { translate(s, s.chapters.filter { !it.translated }) }, LinearLayout.LayoutParams(-1, -2).apply { setMargins(0, dp(8), 0, 0) })
        if (s.source != "files") side.addView(pill(L.t("\u21BB New chapters", "\u21BB فصول جديدة")) { refresh(s) }, LinearLayout.LayoutParams(-1, -2).apply { setMargins(0, dp(8), 0, 0) })
        upper.addView(side, LinearLayout.LayoutParams(0, -2, 1f))
        // the cover again, very small stretched very wide, is a soft wash behind the header
        val stage = FrameLayout(this)
        val wash = ImageView(this); wash.scaleType = ImageView.ScaleType.CENTER_CROP; wash.alpha = 0.3f
        ShelfStore.cover(this, s).takeIf { it.isFile }?.let { f -> wash.setImageBitmap(BitmapFactory.decodeFile(f.path, BitmapFactory.Options().apply { inSampleSize = 24 })) }
        stage.addView(wash, FrameLayout.LayoutParams(-1, 0))
        upper.setPadding(dp(8), dp(10), dp(8), dp(10))
        stage.addView(upper, -1, -2)
        upper.addOnLayoutChangeListener { _, _, t, _, b, _, _, _, _ -> if (wash.layoutParams.height != b - t) { wash.layoutParams = FrameLayout.LayoutParams(-1, b - t); wash.post { wash.requestLayout() } } }
        top.addView(stage)
        val tags = s.genre.split(',').map { it.trim() }.filter { it.isNotEmpty() }.distinct().take(20)
        if (tags.isNotEmpty()) {
            val line = LinearLayout(this); line.setPadding(0, dp(10), 0, 0)
            for (tag in tags) line.addView(words(tag, 11.5f, Night.cyan).apply { background = box(Night.field, Night.rule, 10); setPadding(dp(10), dp(4), dp(10), dp(4)) },
                LinearLayout.LayoutParams(-2, -2).apply { marginEnd = dp(6) })
            top.addView(HorizontalScrollView(this).apply { isHorizontalScrollBarEnabled = false; addView(line) })
        }
        if (s.about.isNotEmpty()) top.addView(words(s.about, 12.5f, Night.faint).apply {
            setPadding(0, dp(10), 0, 0); ellipsize = android.text.TextUtils.TruncateAt.END; maxLines = if (aboutOpen) 100 else 3
            setOnClickListener { aboutOpen = !aboutOpen; maxLines = if (aboutOpen) 100 else 3 }
        })
        val chips = LinearLayout(this); chips.setPadding(0, dp(10), 0, 0)
        fun chip(label: String, on: Boolean, click: () -> Unit) = chips.addView(pill(label, on) { click() }, LinearLayout.LayoutParams(-2, -2).apply { setMargins(0, 0, dp(6), 0) })
        chip(if (ascending) L.t("\u2191 Oldest first", "\u2191 الأقدم أول") else L.t("\u2193 Newest first", "\u2193 الأحدث أول"), false) { prefs.putB("mangaAscending", !ascending); listAt = 0; listTop = 0; chapterList = null; show() }
        if (chapters.size > 20) chip(L.t("Go to chapter", "روح لفصل"), false) {
            ask(L.t("Chapter number", "رقم الفصل"), "", "") { typed ->
                // digits typed on an Arabic keyboard count too
                val number = typed.map { if (it.isDigit()) Character.digit(it, 10).toString() else it.toString() }.joinToString("").replace('\u066B', '.').toDoubleOrNull()
                val at = number?.let { Shelf.nearest(chapters, it) } ?: -1
                if (at < 0) toast(L.t("No such chapter.", "ما لقيت هالرقم.")) else { listAt = at + 1; listTop = 0; chapterList = null; show() }
            }
        }
        for ((n, label) in listOf(L.t("All", "الكل"), L.t("Unread", "غير مقروء"), L.t("Bookmarked", "المعلّمة"), L.t("Downloaded", "المنزّلة")).withIndex())
            chip(label, chapterFilter == n) { chapterFilter = n; show() }
        top.addView(HorizontalScrollView(this).apply { isHorizontalScrollBarEnabled = false; addView(chips) })

        val list = ListView(this); list.divider = null; list.dividerHeight = 0
        list.addHeaderView(top, null, false)
        list.adapter = object : BaseAdapter() {
            override fun getCount() = chapters.size
            override fun getItem(p: Int) = chapters[p]
            override fun getItemId(p: Int) = p.toLong()
            override fun getView(p: Int, old: View?, parent: ViewGroup?): View {
                val c = chapters[p]
                val row = LinearLayout(this@ShelfActivity); row.gravity = Gravity.CENTER_VERTICAL; row.setPadding(dp(14), dp(12), dp(8), dp(12))
                if (c.id in selected) row.setBackgroundColor(Night.field)
                val text = LinearLayout(this@ShelfActivity); text.orientation = LinearLayout.VERTICAL
                text.addView(words((if (c.mark) "\u2605 " else "") + chapterTitle(c), 14.5f, if (c.read) Night.faint else Night.white))
                val state = listOfNotNull(
                    if (c.translated) L.t("translated \u2713", "مترجم \u2713") else if (MangaWorkService.waiting(s.id, c.id)) L.t("in the queue", "بالانتظار") else null,
                    if (s.source != "files" && downloaded(s, c)) L.t("downloaded", "منزّل") else null,
                    if (c.at > 0) L.t("page ${c.at + 1}", "صفحة ${c.at + 1}") else null).joinToString("  \u2022  ")
                if (state.isNotEmpty()) text.addView(words(state, 11.5f, Night.cyan))
                row.addView(text, LinearLayout.LayoutParams(0, -2, 1f))
                if (!c.translated && selected.isEmpty()) row.addView(pill("\u6587A") { translate(s, listOf(c)); notifyDataSetChanged() }.apply { isFocusable = false })
                return row
            }
        }
        fun toggle(c: Shelf.Chapter) { if (!selected.remove(c.id)) selected.add(c.id); show() }
        list.setOnItemClickListener { _, _, i, _ -> chapters.getOrNull(i - list.headerViewsCount)?.let { if (selected.isEmpty()) read(s, it) else toggle(it) } }
        list.setOnItemLongClickListener { _, _, i, _ -> chapters.getOrNull(i - list.headerViewsCount)?.let { toggle(it) }; true }
        list.setSelectionFromTop(listAt, listTop)
        chapterList = list
        val column = LinearLayout(this); column.orientation = LinearLayout.VERTICAL
        column.addView(list, LinearLayout.LayoutParams(-1, 0, 1f))
        if (selected.isNotEmpty()) column.addView(selectionBar(s))
        body.addView(column, -1, -1)
    }

    private fun selectionBar(s: Shelf.Series): View {
        val row = LinearLayout(this); row.setPadding(dp(10), dp(8), dp(10), dp(8))
        val picked = selected.toSet()
        fun add(label: String, click: () -> Unit) = row.addView(pill(label) { click() }, LinearLayout.LayoutParams(-2, -2).apply { setMargins(0, 0, dp(6), 0) })
        fun change(what: (Shelf.Chapter) -> Unit) { ShelfStore.edit(this, s.id) { x -> x.chapters.filter { it.id in picked }.forEach(what) }; selected.clear(); show() }
        add(L.t("Read", "مقروء")) { change { it.read = true; it.at = 0 } }
        add(L.t("Unread", "غير مقروء")) { change { it.read = false; it.at = 0 } }
        add(L.t("Translate", "ترجم")) { selected.clear(); translate(s, s.chapters.filter { it.id in picked && !it.translated }); show() }
        if (s.source != "files") {
            add(L.t("Download", "نزّل")) { MangaWorkService.add(applicationContext, s.id, Shelf.sorted(s.chapters.filter { it.id in picked }).map { it.id }, false); selected.clear(); show() }
            add(L.t("Delete download", "احذف التنزيل")) {
                MangaWorkService.queued().filter { it.series == s.id && it.chapter in picked }.forEach { MangaWorkService.drop(it) }
                val busy = MangaWorkService.current?.takeIf { it.series == s.id }?.chapter
                picked.filter { it != busy }.forEach { ShelfStore.freeChapter(this, s.id, it) }
                selected.clear(); show()
            }
        }
        add(L.t("Bookmark", "علّم")) { change { it.mark = !it.mark } }
        if (picked.size == 1) add(L.t("Read up to here", "مقروء لحد هنا")) {
            val order = Shelf.sorted(s.chapters)
            val upTo = order.take(order.indexOfFirst { it.id in picked } + 1).map { it.id }.toSet()
            ShelfStore.edit(this, s.id) { x -> x.chapters.filter { it.id in upTo }.forEach { it.read = true; it.at = 0 } }; selected.clear(); show()
        }
        return HorizontalScrollView(this).apply { isHorizontalScrollBarEnabled = false; setBackgroundColor(Night.field); addView(row) }
    }

    private fun read(s: Shelf.Series, c: Shelf.Chapter) =
        startActivity(Intent(this, ReaderActivity::class.java).putExtra("shelf", s.id).putExtra("chapter", c.id))

    private fun refresh(s: Shelf.Series) = follow(s.source, s.ref, s.title, "")

    // ---- covers ----

    /** [ext] names the extension source a cover address came from: it is asked for the way that source asks. */
    private fun show(view: ImageView, file: File?, url: String, ext: String = "") {
        val key = if (file != null) file.path + file.lastModified() else url
        view.tag = key
        covers.get(key)?.let { view.setImageBitmap(it); return }
        view.setImageBitmap(null)
        if (key.isEmpty()) return
        val app = applicationContext
        try {
            loader.execute {
                try {
                    var f = file
                    if (f == null) {
                        f = File(File(cacheDir, "covers").also { it.mkdirs() }, ShelfStore.idFor(url))
                        // addresses given by an extension are fetched without the browser's cookies
                        if (!f.isFile) {
                            if (ext == BARE) f.writeBytes(ShelfStore.bytes(app, url))
                            else if (ext.isNotEmpty()) { val got = ExtSeries.coverBytes(app, ext, url) ?: return@execute; val part = File(f.path + ".part"); part.writeBytes(got); part.renameTo(f) }
                            else if (!ShelfStore.picture(app, url, url, f)) return@execute
                        }
                    }
                    val o = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                    BitmapFactory.decodeFile(f.path, o)
                    var sample = 1
                    while (o.outWidth / sample > 600) sample *= 2
                    val bmp = BitmapFactory.decodeFile(f.path, BitmapFactory.Options().apply { inSampleSize = sample }) ?: return@execute
                    main.post {
                        covers.put(key, bmp)
                        if (view.tag == key) { view.setImageBitmap(bmp); view.alpha = 0f; view.animate().alpha(1f).setDuration(220).start() }
                    }
                } catch (e: Throwable) { Swallow.note(e) }
            }
        } catch (e: Exception) { Swallow.note(e) }
    }

    private fun grid(cards: List<Card>, into: ViewGroup = body): GridView {
        val g = GridView(this)
        g.numColumns = GridView.AUTO_FIT; g.columnWidth = dp(108); g.stretchMode = GridView.STRETCH_COLUMN_WIDTH
        g.horizontalSpacing = dp(10); g.verticalSpacing = dp(14); g.setPadding(dp(12), dp(6), dp(12), dp(20)); g.clipToPadding = false
        g.adapter = object : BaseAdapter() {
            override fun getCount() = cards.size
            override fun getItem(p: Int) = cards[p]
            override fun getItemId(p: Int) = p.toLong()
            override fun getView(p: Int, old: View?, parent: ViewGroup?): View {
                val c = cards[p]
                val card = LinearLayout(this@ShelfActivity); card.orientation = LinearLayout.VERTICAL
                val picture = ImageView(this@ShelfActivity); picture.scaleType = ImageView.ScaleType.CENTER_CROP
                val frame = FrameLayout(this@ShelfActivity)
                frame.background = box(Night.field, Night.rule, 12); frame.clipToOutline = true
                frame.addView(picture, -1, -1)
                // the name sits on the picture, over a shade that keeps it readable on any cover
                val name = words(c.title, 12f, android.graphics.Color.WHITE, true).apply {
                    maxLines = 2; ellipsize = android.text.TextUtils.TruncateAt.END; setPadding(dp(7), dp(18), dp(7), dp(6))
                    background = GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, intArrayOf(0x00000000, 0xE6000000.toInt()))
                    setShadowLayer(3f, 0f, 1f, android.graphics.Color.BLACK)
                }
                frame.addView(name, FrameLayout.LayoutParams(-1, -2, Gravity.BOTTOM))
                if (c.badge > 0) frame.addView(words(c.badge.toString(), 11f, Night.ground, true).apply { background = box(Night.cyan, Night.cyan, 8); setPadding(dp(6), dp(1), dp(6), dp(1)) },
                    FrameLayout.LayoutParams(-2, -2, Gravity.TOP or Gravity.START).apply { setMargins(dp(6), dp(6), dp(6), 0) })
                card.addView(frame, LinearLayout.LayoutParams(-1, dp(172)))
                show(picture, c.file?.takeIf { it.isFile }, c.url, c.ext)
                if (c.progress > 0) card.addView(ProgressBar(this@ShelfActivity, null, android.R.attr.progressBarStyleHorizontal).apply {
                    max = 100; progress = c.progress; progressTintList = android.content.res.ColorStateList.valueOf(Night.cyan)
                }, LinearLayout.LayoutParams(-1, dp(5)))
                if (c.note.isNotEmpty()) card.addView(words(c.note, 11f, Night.faint).apply { setPadding(dp(2), 0, 0, 0) })
                return card
            }
        }
        g.setOnItemClickListener { _, v, i, _ ->
            v.animate().scaleX(0.94f).scaleY(0.94f).setDuration(70).withEndAction { v.scaleX = 1f; v.scaleY = 1f; cards[i].click() }.start()
        }
        g.setOnItemLongClickListener { _, _, i, _ -> cards[i].hold(); true }
        g.layoutAnimation = entrance()
        into.addView(g, if (into is LinearLayout) LinearLayout.LayoutParams(-1, 0, 1f) else FrameLayout.LayoutParams(-1, -1))
        return g
    }

    // ---- browse: the sources, and what is in them ----

    private fun browse() {
        head.addView(pill(L.t("Sources", "المصادر"), !browsingSources) { browsingSources = false; extOpen = ""; from = ""; everywhere = ""; everyRound++; show() })
        head.addView(pill(L.t("Extensions", "الإضافات"), browsingSources) { browsingSources = true; round++; status.text = ""; show() }, LinearLayout.LayoutParams(-2, -2).apply { setMargins(dp(8), 0, 0, 0) })
        if (browsingSources) { if (extOpen.isNotEmpty()) extensions() else sources() }
        else if (from.isNotEmpty() && browsable().any { it.key == from }) discover()
        else { from = ""; if (everywhere.isNotEmpty()) searchedEverywhere() else sourceList() }
    }

    private var lastQuery = ""
    private var extOpen = ""                  // the Mihon store whose extensions are listed
    private var extQuery = ""
    private var page = 1
    private var more = false
    private var results: List<MangaSource.Found> = emptyList()
    private var latest = false                // browsing what is new instead of what is popular
    private var loadingRound = -1             // the round a next page is on its way for
    private var trouble: Trouble? = null      // why the source being browsed gave nothing
    private val everyChecks = HashMap<String, String>()     // in the all-sources search: who asked for a check, and where
    private var afterCheck: (() -> Unit)? = null

    private var filters: List<Filters.Node> = emptyList()     // the source's own search filters, as last chosen
    private var filtersFor = ""
    private var filtering = ""                                 // the chosen states while results are filtered; empty otherwise

    private class Trouble(val source: String, val why: String, val url: String?)
    private var addCards: ((List<MangaSource.Found>) -> Unit)? = null
    private var everywhere = ""               // a search across the sources; empty when there is none
    private var everyRound = 0
    private val everyFound = LinkedHashMap<String, Pair<String, List<MangaSource.Found>>>()   // source -> (word about it, what it found)
    private val everyRows = HashMap<String, LinearLayout>()
    private val refreshed = HashSet<String>() // stores already re-read for their icons while this screen lives

    private class From(val key: String, val name: String, val lang: String, val icon: String, val adult: Boolean)

    private fun catalog() = ExtStore.repos(prefs).flatMap { ExtStore.cached(this, it)?.list.orEmpty() }.associateBy { it.pkg }

    /** Everything that can be browsed: the installed extensions' sources first, then the site descriptions, then MangaDex. */
    private fun browsable(): List<From> {
        val known = catalog()
        val ext = ExtStore.installed(this).flatMap { e ->
            val info = known[e.pkg]
            e.sources.map { From(ExtSeries.sourceKey(e.pkg, it.id), it.name, it.lang, info?.icon.orEmpty(), info?.adult == true) }
        }.sortedWith(compareBy({ ExtIndex.rank(it.lang.lowercase(), L.ar) }, { it.name.lowercase() }))
        return ext + ShelfStore.installed(this, prefs).map { From(it.id, it.name, it.lang, "", false) } + From("mangadex", "MangaDex", "all", "", false)
    }

    private fun openSource(key: String) {
        from = key; prefs.putS("mangaFrom", key); latest = false; everyRound++; results = emptyList(); more = false; lastQuery = ""; page = 1; round++; status.text = ""; show()
        // like Mihon: opening a source shows its popular titles straight away (site descriptions can only search)
        if (key.startsWith("ext:") || key == "mangadex") search("")
    }

    private fun leaveSource() { from = ""; results = emptyList(); more = false; round++; status.text = ""; show() }

    /** A picture for a source: its own icon when the store gives one, its first letter until then. */
    private fun icon(name: String, url: String): View {
        val box = FrameLayout(this); box.background = box(Night.ground, Night.rule, 10); box.clipToOutline = true
        box.addView(words(name.trim().take(1).uppercase(), 18f, Night.cyan, true).apply { gravity = Gravity.CENTER }, -1, -1)
        if (url.startsWith("http")) {
            val picture = ImageView(this); picture.scaleType = ImageView.ScaleType.FIT_CENTER
            box.addView(picture, -1, -1)
            show(picture, null, url, BARE)
        }
        return box
    }

    private fun adultMark() = words("+18", 11f, android.graphics.Color.WHITE, true).apply {
        background = box(0xFFD32F2F.toInt(), 0xFFFF8A80.toInt(), 6); setPadding(dp(6), dp(1), dp(6), dp(1))
    }

    /** One line in the lists: icon, name, what is known about it, the 18+ mark, and a button. */
    private fun entry(name: String, note: String, url: String, adult: Boolean, action: String, strong: Boolean, act: () -> Unit, open: () -> Unit): View {
        val row = LinearLayout(this); row.gravity = Gravity.CENTER_VERTICAL; row.background = box(Night.field, Night.rule, 12); row.setPadding(dp(10), dp(9), dp(8), dp(9))
        row.addView(icon(name, url), LinearLayout.LayoutParams(dp(42), dp(42)))
        val text = LinearLayout(this); text.orientation = LinearLayout.VERTICAL; text.setPadding(dp(11), 0, dp(6), 0)
        val line = LinearLayout(this); line.gravity = Gravity.CENTER_VERTICAL
        line.addView(words(name, 14.5f, Night.white).apply { maxLines = 1; ellipsize = android.text.TextUtils.TruncateAt.END; maxWidth = dp(170) })
        if (adult) line.addView(adultMark(), LinearLayout.LayoutParams(-2, -2).apply { marginStart = dp(7) })
        text.addView(line)
        text.addView(words(note, 11.5f, Night.faint).apply { maxLines = 2 })
        row.addView(text, LinearLayout.LayoutParams(0, -2, 1f))
        if (action.isNotEmpty()) row.addView(pill(action, strong) { act() }.apply { isFocusable = false })
        row.setOnClickListener { open() }; press(row)
        return row
    }

    private fun header(t: String) = words(t, 12f, Night.cyan, true).apply { setPadding(dp(2), dp(12), dp(2), dp(6)) }
    private fun spaced() = LinearLayout.LayoutParams(-1, -2).apply { setMargins(0, 0, 0, dp(7)) }

    private fun sourceList() {
        val column = LinearLayout(this); column.orientation = LinearLayout.VERTICAL; column.setPadding(dp(12), 0, dp(12), dp(24))
        val all = browsable()
        val pins = pinned()
        fun add(f: From) {
            val row = entry(f.name, ExtIndex.langName(f.lang, L.ar) + (if (f.key == "mangadex") "  \u2022 " + L.t("built in", "مدمج") else ""),
                f.icon, f.adult, if (f.key in pins) "\u2605" else "\u2606", f.key in pins, { togglePin(f.key) }) { openSource(f.key) }
            column.addView(row, spaced())
        }
        val find = EditText(this); find.hint = L.t("Search all your sources at once", "دوّر بكل مصادرك مرة وحدة"); find.setSingleLine(); find.textSize = 14f
        find.setTextColor(Night.white); find.setHintTextColor(Night.faint)
        find.imeOptions = android.view.inputmethod.EditorInfo.IME_ACTION_SEARCH
        find.setOnEditorActionListener { v, _, _ -> searchEverywhere(v.text.toString()); true }
        if (all.size > 1) column.addView(find, spaced())
        if (all.size == 1) column.addView(pill(L.t("Get sources from a repository", "نزّل مصادر من مستودع"), true) { browsingSources = true; show() }, spaced())
        all.firstOrNull { it.key == prefs.getS("mangaFrom", "") && it.key !in pins }?.let { column.addView(header(L.t("Last used", "آخر استخدام"))); add(it) }
        val kept = all.filter { it.key in pins }
        if (kept.isNotEmpty()) { column.addView(header(L.t("Pinned", "المثبتة"))); kept.forEach(::add) }
        var group = ""
        for (f in all) {
            val name = if (f.key == "mangadex") L.t("Built in", "المدمج") else ExtIndex.langName(f.lang, L.ar)
            if (name != group) { group = name; column.addView(header(name)) }
            add(f)
        }
        val scroll = ScrollView(this); scroll.addView(column)
        body.addView(scroll, -1, -1)
    }

    private fun pinned() = prefs.getS("mangaPins", "").split(',').filter { it.isNotEmpty() }.toSet()
    private fun togglePin(key: String) { val now = pinned(); prefs.putS("mangaPins", (if (key in now) now - key else now + key).joinToString(",")); show() }

    // ---- one search across the sources ----

    private fun leaveEverywhere() { everywhere = ""; everyRound++; status.text = ""; show() }

    private fun searchEverywhere(q: String) {
        val wanted = q.trim()
        if (wanted.isEmpty()) return
        val pins = pinned()
        val last = prefs.getS("mangaFrom", "")
        val adult = prefs.getB("mangaAdult", false)
        // the pinned and the last used first, then the languages a reader here is likely to read; twelve is enough to wait for
        val asked = browsable().filter { it.key in pins || it.key == last || it.key == "mangadex" || (it.lang.lowercase() in setOf("ar", "en", "all", "multi") && (adult || !it.adult)) }
            .sortedBy { if (it.key in pins) 0 else if (it.key == last) 1 else 2 }.take(12)
        everywhere = wanted; everyFound.clear(); everyChecks.clear()
        for (f in asked) everyFound[f.key] = L.t("waiting...", "بالانتظار...") to emptyList()
        val mine = ++everyRound
        status.text = ""; show()
        val app = applicationContext
        val defs = ShelfStore.installed(this, prefs).associateBy { it.id }
        bg("shelf-everywhere", app) {
            for (f in asked) {
                if (mine != everyRound) return@bg
                main.post { if (mine == everyRound) foundIn(f.key, L.t("searching...", "أدوّر..."), emptyList()) }
                var why = ""
                val def = defs[f.key]
                val found = try {
                    if (f.key.startsWith("ext:")) ExtSeries.browse(app, f.key, wanted, 1).first
                    else if (def == null) MangaSource.parseSearch(ShelfStore.text(app, MangaSource.searchUrl(wanted)))
                    else MangaSource.parseItems(ShelfStore.scrape(app, MangaSource.searchAddress(def, wanted), MangaSource.searchJs(def)))
                } catch (e: Throwable) { Swallow.note(e); why = failure(f.key, e); if (e is SitePass.Needed) main.post { if (mine == everyRound) everyChecks[f.key] = e.url }; emptyList() }
                main.post { if (mine == everyRound) foundIn(f.key, why.ifEmpty { if (found.isEmpty()) L.t("nothing", "ما في شي") else "" }, found.take(15)) }
            }
        }
    }

    /** Ends a running search across the sources; what has not answered says so instead of waiting for ever. */
    private fun stopEverywhere() {
        everyRound++
        val pending = setOf(L.t("waiting...", "بالانتظار..."), L.t("searching...", "أدوّر..."))
        for (key in everyFound.keys.toList()) if (everyFound[key]?.first in pending) foundIn(key, L.t("stopped", "توقف"), emptyList())
    }

    private fun foundIn(key: String, word: String, found: List<MangaSource.Found>) {
        everyFound[key] = word to found
        everyRows[key]?.let { fill(it, key) }
    }

    private fun fill(box: LinearLayout, key: String) {
        val (word, found) = everyFound[key] ?: return
        box.removeAllViews()
        if (word.isNotEmpty()) box.addView(words(word, 12f, Night.faint).apply { maxLines = 3 })
        everyChecks[key]?.let { url -> box.addView(pill(L.t("Open in the browser and verify", "افتح المتصفح وتحقق"), true) { stopEverywhere(); openCheck(key, url) { searchEverywhere(everywhere) } }, LinearLayout.LayoutParams(-2, -2)) }
        if (found.isEmpty()) return
        val row = LinearLayout(this)
        val have = ShelfStore.all(this).map { it.id }.toSet()
        for (f in found) {
            val card = LinearLayout(this); card.orientation = LinearLayout.VERTICAL
            val picture = ImageView(this); picture.scaleType = ImageView.ScaleType.CENTER_CROP; picture.background = box(Night.field, Night.rule, 10); picture.clipToOutline = true
            card.addView(picture, LinearLayout.LayoutParams(-1, dp(146)))
            show(picture, null, f.cover, if (key.startsWith("ext:")) key else "")
            card.addView(words(f.title, 12f, Night.white).apply { maxLines = 2; ellipsize = android.text.TextUtils.TruncateAt.END })
            if (inLibrary(have, key, f)) card.addView(words(L.t("in your library", "بمكتبتك"), 11f, Night.cyan))
            card.setOnClickListener { stopEverywhere(); follow(key, refOf(key, f), f.title, f.cover) }; press(card)
            row.addView(card, LinearLayout.LayoutParams(dp(102), -2).apply { marginEnd = dp(9) })
        }
        box.addView(HorizontalScrollView(this).apply { isHorizontalScrollBarEnabled = false; addView(row) })
    }

    private fun searchedEverywhere() {
        val column = LinearLayout(this); column.orientation = LinearLayout.VERTICAL; column.setPadding(dp(12), 0, dp(12), dp(24))
        val top = LinearLayout(this); top.gravity = Gravity.CENTER_VERTICAL
        top.addView(pill("\u2190") { leaveEverywhere() })
        top.addView(words(everywhere, 15f, Night.white, true).apply { maxLines = 1; setPadding(dp(10), 0, 0, 0) })
        column.addView(top)
        val names = browsable().associate { it.key to it.name + "  (" + ExtIndex.langName(it.lang, L.ar) + ")" }
        everyRows.clear()
        for (key in everyFound.keys) {
            column.addView(header(names[key] ?: continue))
            val box = LinearLayout(this); box.orientation = LinearLayout.VERTICAL
            everyRows[key] = box; fill(box, key)
            column.addView(box)
        }
        val scroll = ScrollView(this); scroll.addView(column)
        body.addView(scroll, -1, -1)
    }

    private fun refOf(source: String, f: MangaSource.Found) = if (source == "mangadex") f.ref + "|" + prefs.getS("mangaDexLang", "en") else f.ref
    private fun inLibrary(have: Set<String>, source: String, f: MangaSource.Found) = "s" + ShelfStore.idFor("$source:${Shelf.key(refOf(source, f))}") in have

    private fun discover() {
        val column = LinearLayout(this); column.orientation = LinearLayout.VERTICAL
        val here = browsable().first { it.key == from }
        val top = LinearLayout(this); top.gravity = Gravity.CENTER_VERTICAL; top.setPadding(dp(12), 0, dp(12), dp(6))
        top.addView(pill("\u2190") { leaveSource() })
        top.addView(icon(here.name, here.icon), LinearLayout.LayoutParams(dp(30), dp(30)).apply { marginStart = dp(8) })
        top.addView(words(here.name, 15f, Night.white, true).apply { maxLines = 1; setPadding(dp(8), 0, dp(8), 0) }, LinearLayout.LayoutParams(0, -2, 1f))
        if (here.adult) top.addView(adultMark())
        if (from.startsWith("ext:")) top.addView(pill("\u2699") { sourceSettings(from) }, LinearLayout.LayoutParams(-2, -2).apply { marginStart = dp(8) })
        // the site itself, in a browser screen: to pass its check, or just to look
        if (from.startsWith("ext:")) top.addView(pill("\uD83C\uDF10") { openCheck(from, null) { search(lastQuery) } }, LinearLayout.LayoutParams(-2, -2).apply { marginStart = dp(8) })
        if (from == "mangadex") top.addView(pill(L.t("Chapters: ", "الفصول: ") + prefs.getS("mangaDexLang", "en")) {
            choose(L.t("Chapter language", "لغة الفصول"), listOf("en" to "English", "ar" to "العربية", "ja" to "日本語", "ko" to "한국어", "zh" to "中文")
                .map { (tag, n) -> n to { prefs.putS("mangaDexLang", tag); show() } })
        }, LinearLayout.LayoutParams(-2, -2).apply { marginStart = dp(8) })
        column.addView(top)
        val bar = LinearLayout(this); bar.gravity = Gravity.CENTER_VERTICAL; bar.setPadding(dp(12), 0, dp(12), dp(6))
        val field = EditText(this); field.hint = L.t("Search by name", "دوّر بالاسم"); field.setText(lastQuery); field.setSingleLine()
        field.setTextColor(Night.white); field.setHintTextColor(Night.faint); field.textSize = 14f
        field.imeOptions = android.view.inputmethod.EditorInfo.IME_ACTION_SEARCH
        field.setOnEditorActionListener { v, _, _ -> search(v.text.toString()); true }
        bar.addView(field, LinearLayout.LayoutParams(0, -2, 1f))
        bar.addView(pill(L.t("Search", "بحث"), true) { search(field.text.toString()) })
        if (from.startsWith("ext:")) bar.addView(pill(L.t("Filters", "فلاتر") + if (filtering.isNotEmpty() && filtersFor == from) " \u2713" else "", filtering.isNotEmpty() && filtersFor == from) { openFilters(from) },
            LinearLayout.LayoutParams(-2, -2).apply { marginStart = dp(6) })
        column.addView(bar)
        if (from.startsWith("ext:")) {
            val which = LinearLayout(this); which.setPadding(dp(12), 0, dp(12), dp(4))
            fun choice(label: String, newest: Boolean) = which.addView(pill(label, latest == newest && lastQuery.isEmpty() && filtering.isEmpty()) { latest = newest; filtering = ""; results = emptyList(); search("") },
                LinearLayout.LayoutParams(-2, -2).apply { marginEnd = dp(8) })
            choice(L.t("Popular", "المشهورة"), false)
            if (ExtSeries.known(from)?.latest != false) choice(L.t("Latest", "الأحدث"), true)
            column.addView(which)
        }
        body.addView(column, -1, -1)
        addCards = null
        val wrong = trouble?.takeIf { it.source == from }
        if (results.isEmpty() && wrong != null) column.addView(troublePanel(wrong))
        else if (results.isEmpty()) {
            column.addView(words(L.t("Type a name, or press Search with nothing for popular titles.", "اكتب اسم، أو اضغط بحث فاضي للمشهورة."), 13f, Night.faint).apply { setPadding(dp(16), dp(20), dp(16), 0) })
        } else {
            val source = from
            val have = ShelfStore.all(this).map { it.id }.toSet()
            fun card(f: MangaSource.Found) = Card(f.title, if (inLibrary(have, source, f)) L.t("\u2713 in your library", "\u2713 بمكتبتك") else "", null, f.cover, 0,
                { follow(source, refOf(source, f), f.title, f.cover) }, ext = if (source.startsWith("ext:")) source else "")
            val cards = results.map(::card).toMutableList()
            val g = grid(cards, column)
            addCards = { fresh -> cards.addAll(fresh.map(::card)); (g.adapter as BaseAdapter).notifyDataSetChanged() }
            g.setOnScrollListener(object : android.widget.AbsListView.OnScrollListener {
                override fun onScrollStateChanged(v: android.widget.AbsListView?, state: Int) {}
                override fun onScroll(v: android.widget.AbsListView?, first: Int, visible: Int, total: Int) {
                    if (more && loadingRound != round && total > 0 && visible > 0 && first + visible >= total - 6) search(lastQuery, page + 1)
                }
            })
            if (source == "mangadex") column.addView(words("MangaDex.org \u00B7 " + L.t("chapters by their scanlation groups", "الفصول من فرق الترجمة أصحابها"), 10.5f, Night.faint).apply { gravity = Gravity.CENTER; setPadding(0, dp(4), 0, dp(4)) })
        }
    }

    private fun search(q: String, wanted: Int = 1) {
        lastQuery = q.trim()
        val mine = ++round
        val source = from
        val app = applicationContext
        val def = ShelfStore.installed(this, prefs).firstOrNull { it.id == source }
        val query = lastQuery
        if (def != null && lastQuery.isEmpty()) { toast(L.t("Type a name first.", "اكتب اسم أول.")); return }
        status.text = L.t("Searching...", "أدوّر...")
        trouble = null
        if (filtersFor != source) filtering = ""
        val chosen = filtering
        val newest = latest
        loadingRound = mine
        bg("shelf-search", app) {
            var why = ""
            var next = false
            var check: String? = null
            val found = try {
                if (source.startsWith("ext:")) ExtSeries.browse(app, source, query, wanted, newest, chosen).also { next = it.second }.first
                else if (def == null) MangaSource.parseSearch(ShelfStore.text(app, MangaSource.searchUrl(query)))
                else MangaSource.parseItems(ShelfStore.scrape(app, MangaSource.searchAddress(def, query), MangaSource.searchJs(def)))
            } catch (e: Throwable) { Swallow.note(e); why = failure(source, e); check = (e as? SitePass.Needed)?.url; emptyList() }
            main.post {
                if (mine != round || isDestroyed) return@post
                loadingRound = -1
                if (wanted > 1) {        // the next page joins the list, which stays where the finger left it
                    val known = results.map { Shelf.key(it.ref) }.toSet()        // the note after the address may differ between pages
                    val fresh = found.filter { Shelf.key(it.ref) !in known }
                    results = results + fresh; page = wanted; more = next && fresh.isNotEmpty()
                    status.text = why
                    addCards?.invoke(fresh)
                    check?.let { url -> askToCheck(source, why, url) { search(query, wanted) } }
                } else {
                    results = found; page = wanted; more = next
                    status.text = if (why.isNotEmpty()) "" else if (found.isEmpty()) L.t("Nothing found.", "ما لقيت شي.") else ""
                    if (why.isNotEmpty()) trouble = Trouble(source, why, check)
                    if (tab == BROWSE && !browsingSources && open == null) show()
                }
            }
        }
    }

    /** An extension's own words say more about what went wrong than a general message. */
    private fun failure(source: String, e: Throwable): String = (if (source.startsWith("ext:")) e.message?.take(300) else null) ?: ApiErrors.clean(e, L.ar)

    private fun follow(source: String, ref: String, title: String, cover: String) {
        val mine = ++round
        val app = applicationContext
        status.text = L.t("Getting the chapters...", "أجيب الفصول...")
        bg("shelf-follow", app) {
            var why = ""
            var check: String? = null
            val s = try { ShelfStore.follow(app, source, ref, title, cover) } catch (e: Throwable) { Swallow.note(e); why = failure(source, e); check = (e as? SitePass.Needed)?.url; null }
            main.post {
                if (mine != round || isDestroyed) return@post
                if (s == null && source.startsWith("ext:") && why.isNotEmpty()) {
                    status.text = ""
                    askToCheck(source, why, check) { follow(source, ref, title, cover) }
                    return@post
                }
                if (s == null) {
                    status.text = why.ifEmpty { if (source == "mangadex") L.t("MangaDex has no chapters in this language. Try another one.", "مانجا دكس ما بيها فصول بهاللغة. جرب لغة ثانية.")
                        else L.t("This source returned no chapters. Try another source, or update the extension.", "هالمصدر ما رجّع فصول. جرب مصدر ثاني أو حدّث الإضافة.") }
                    return@post
                }
                status.text = if (s.fresh > 0) L.t("${s.fresh} new chapters.", "${s.fresh} فصل جديد.") else ""
                tab = LIBRARY; openSeries(s.id)
            }
        }
    }

    // ---- the source's search filters ----

    private fun openFilters(source: String) {
        if (filtersFor == source && filters.isNotEmpty()) { showFilters(source); return }
        val app = applicationContext
        status.text = L.t("Reading the filters...", "أقرا الفلاتر...")
        bg("shelf-filters", app) {
            var why = ""
            val list = try { ExtSeries.filters(app, source) } catch (e: Throwable) { Swallow.note(e); why = failure(source, e); null }
            main.post {
                if (isDestroyed || from != source) return@post
                status.text = why
                if (list == null) return@post
                if (list.isEmpty()) { toast(L.t("This source has no filters.", "هالمصدر ما عنده فلاتر.")); return@post }
                filters = list; filtersFor = source; filtering = ""
                showFilters(source)
            }
        }
    }

    private fun showFilters(source: String) {
        val column = LinearLayout(this); column.orientation = LinearLayout.VERTICAL; column.setPadding(dp(18), dp(8), dp(18), dp(8))
        filters.forEach { addFilter(column, it) }
        val scroll = ScrollView(this); scroll.addView(column)
        darkDialog(AlertDialog.Builder(this).setTitle(L.t("Filters", "الفلاتر")).setView(scroll)
            .setPositiveButton(L.t("Apply", "طبّق")) { _, _ -> if (from == source) { filtering = Filters.states(filters); results = emptyList(); search(lastQuery) } }
            .setNeutralButton(L.t("Reset", "صفّر")) { _, _ -> filters = emptyList(); filtering = ""; results = emptyList(); search(lastQuery) }
            .setNegativeButton(L.t("Cancel", "إلغاء"), null).create())
    }

    private fun addFilter(into: LinearLayout, f: Filters.Node) {
        fun row(v: View) = into.addView(v, LinearLayout.LayoutParams(-1, -2).apply { setMargins(0, dp(4), 0, dp(4)) })
        fun tappable(label: () -> String, click: (TextView) -> Unit) = words(label(), 14f, Night.white).apply { setPadding(0, dp(7), 0, dp(7)); setOnClickListener { click(this); text = label() } }
        when (f.type) {
            "header" -> row(words(f.name, 12.5f, Night.faint))
            "separator" -> into.addView(View(this).apply { setBackgroundColor(Night.rule) }, LinearLayout.LayoutParams(-1, dp(1)).apply { setMargins(0, dp(8), 0, dp(8)) })
            "check" -> row(tappable({ (if (f.state == true) "\u2611  " else "\u2610  ") + f.name }) { f.state = f.state != true })
            "tri" -> row(tappable({ (when (f.state) { 1 -> "\u2705  "; 2 -> "\u274C  "; else -> "\u2610  " }) + f.name }) { f.state = (((f.state as? Int) ?: 0) + 1) % 3 })
            "text" -> {
                val field = EditText(this); field.hint = f.name; field.setText(f.state as? String ?: ""); field.setSingleLine(); field.textSize = 14f
                field.setTextColor(Night.white); field.setHintTextColor(Night.faint)
                field.addTextChangedListener(object : android.text.TextWatcher {
                    override fun beforeTextChanged(t: CharSequence?, a: Int, b: Int, c: Int) {}
                    override fun onTextChanged(t: CharSequence?, a: Int, b: Int, c: Int) {}
                    override fun afterTextChanged(t: android.text.Editable?) { f.state = t?.toString().orEmpty() }
                })
                row(field)
            }
            "select" -> {
                lateinit var shown: TextView
                shown = words("", 14f, Night.cyan)
                fun label() = f.name + ":  " + f.values.getOrElse((f.state as? Int) ?: 0) { "-" } + "  \u25BE"
                shown.text = label(); shown.setPadding(0, dp(7), 0, dp(7))
                shown.setOnClickListener { choose(f.name, f.values.mapIndexed { i, v -> v to { f.state = i; shown.text = label() } }) }
                row(shown)
            }
            "sort" -> {
                row(words(f.name, 12.5f, Night.faint))
                val lines = ArrayList<TextView>()
                fun label(i: Int): String { val s = f.state as? Pair<*, *>; return (if (s?.first == i) (if (s.second == true) "\u2191  " else "\u2193  ") else "     ") + f.values[i] }
                for (i in f.values.indices) {
                    val line = words(label(i), 14f, Night.white); line.setPadding(0, dp(7), 0, dp(7))
                    line.setOnClickListener {
                        val s = f.state as? Pair<*, *>
                        f.state = i to (s?.first == i && s.second != true)
                        lines.forEachIndexed { n, t -> t.text = label(n) }
                    }
                    lines.add(line); row(line)
                }
            }
            "group" -> {
                val inside = LinearLayout(this); inside.orientation = LinearLayout.VERTICAL; inside.setPadding(dp(10), 0, dp(10), 0); inside.visibility = View.GONE
                // built when first opened: some groups hold hundreds of genres
                row(tappable({ (if (inside.visibility == View.VISIBLE) "\u25BE  " else "\u25B8  ") + f.name }) {
                    if (inside.childCount == 0) f.children.forEach { c -> addFilter(inside, c) }
                    inside.visibility = if (inside.visibility == View.VISIBLE) View.GONE else View.VISIBLE
                }.apply { setTextColor(Night.cyan) })
                into.addView(inside)
            }
        }
    }

    // ---- a source's own settings (its address, language, picture quality and so on) ----

    private fun sourceSettings(source: String) {
        val app = applicationContext
        status.text = L.t("Reading the source's settings...", "أقرا إعدادات المصدر...")
        bg("shelf-settings", app) {
            var why = ""
            val list = try { ExtSeries.settings(app, source) } catch (e: Throwable) { Swallow.note(e); why = failure(source, e); null }
            main.post {
                if (isDestroyed) return@post
                status.text = why
                if (list == null) return@post
                if (list.isEmpty()) { toast(L.t("This source has no settings.", "هالمصدر ما عنده إعدادات.")); return@post }
                choose(L.t("Source settings", "إعدادات المصدر"), list.map { s -> (s.title.ifEmpty { s.key } + settingNow(s)) to { change(source, s) } })
            }
        }
    }

    private fun settingNow(s: ExtSeries.Setting) = "\n" + when (s.type) {
        "switch" -> if (s.on) L.t("On", "شغّال") else L.t("Off", "مطفي")
        "list" -> s.entries.getOrNull(s.values.indexOf(s.value)) ?: s.value
        "many" -> s.values.indices.filter { s.values[it] in s.chosen }.mapNotNull { s.entries.getOrNull(it) }.joinToString("، ").ifEmpty { "-" }
        else -> s.value.ifEmpty { "-" }
    }.take(80)

    private fun change(source: String, s: ExtSeries.Setting) {
        fun send(value: String? = null, on: Boolean? = null, chosen: List<String>? = null) {
            val app = applicationContext
            status.text = L.t("Saving...", "أحفظ...")
            bg("shelf-settings", app) {
                var why = ""
                try { ExtSeries.choose(app, source, s.key, value, on, chosen) } catch (e: Throwable) { Swallow.note(e); why = failure(source, e) }
                main.post {
                    if (isDestroyed) return@post
                    status.text = why
                    if (why.isEmpty()) { results = emptyList(); trouble = null; search(lastQuery) }
                }
            }
        }
        val title = s.title.ifEmpty { s.key }
        when (s.type) {
            "switch" -> send(on = !s.on)
            "list" -> choose(title, s.values.indices.map { i -> (s.entries.getOrNull(i) ?: s.values[i]) to { send(value = s.values[i]) } })
            "many" -> {
                val ticked = BooleanArray(s.values.size) { s.values[it] in s.chosen }
                darkDialog(AlertDialog.Builder(this).setTitle(title)
                    .setMultiChoiceItems(Array(s.values.size) { s.entries.getOrNull(it) ?: s.values[it] }, ticked) { _, i, on -> ticked[i] = on }
                    .setPositiveButton(L.t("Save", "احفظ")) { _, _ -> send(chosen = s.values.filterIndexed { i, _ -> ticked[i] }) }
                    .setNegativeButton(L.t("Cancel", "إلغاء"), null).create())
            }
            else -> ask(title, s.summary.take(120), s.value) { send(value = it) }
        }
    }

    // ---- when a source is stopped ----

    /** Opens the source's site (the page that asked for a check, when known) for the person, then carries on with [then]. */
    private fun openCheck(source: String, url: String?, then: () -> Unit) {
        val pkg = source.split(':').getOrElse(1) { "" }
        fun go(address: String) {
            if (!NetGate.allowedUrl(address)) { toast(L.t("This source didn't say where its site is.", "هالمصدر ما گال وين موقعه.")); return }
            afterCheck = then
            startActivityForResult(VerifyActivity.intent(this, pkg, address), CHECK)
        }
        if (url != null) { go(url); return }
        val app = applicationContext
        status.text = L.t("Opening the site...", "أفتح الموقع...")
        bg("shelf-site", app) {
            val base = try { ExtSeries.about(app, source).base } catch (e: Throwable) { Swallow.note(e); "" }
            main.post { if (!isDestroyed) { status.text = ""; go(base) } }
        }
    }

    private fun askToCheck(source: String, why: String, url: String?, again: () -> Unit) {
        darkDialog(AlertDialog.Builder(this).setMessage(why)
            .setPositiveButton(L.t("Open in the browser and verify", "افتح المتصفح وتحقق")) { _, _ -> openCheck(source, url, again) }
            .setNeutralButton(L.t("Try again", "أعد المحاولة")) { _, _ -> again() }
            .setNegativeButton(L.t("Close", "سدّها"), null).create())
    }

    private fun troublePanel(t: Trouble): View {
        val panel = LinearLayout(this); panel.orientation = LinearLayout.VERTICAL; panel.gravity = Gravity.CENTER_HORIZONTAL; panel.setPadding(dp(24), dp(36), dp(24), dp(12))
        panel.addView(words(t.why, 13.5f, Night.white).apply { gravity = Gravity.CENTER })
        fun add(label: String, strong: Boolean, click: () -> Unit) = panel.addView(pill(label, strong) { click() }, LinearLayout.LayoutParams(-1, -2).apply { setMargins(0, dp(12), 0, 0) })
        if (t.source.startsWith("ext:")) add(L.t("Open in the browser and verify", "افتح المتصفح وتحقق"), true) { openCheck(t.source, t.url) { search(lastQuery) } }
        add(L.t("Try again", "أعد المحاولة"), false) { search(lastQuery) }
        return panel
    }

    // ---- sources and repositories ----

    private fun sources() {
        val column = LinearLayout(this); column.orientation = LinearLayout.VERTICAL; column.setPadding(dp(12), 0, dp(12), dp(30))
        val known = catalog()
        val mine = ExtStore.installed(this)
        if (mine.isNotEmpty()) column.addView(header(L.t("Installed", "المنزّلة")))
        for (e in mine) {
            val info = known[e.pkg]
            val newer = info != null && info.code > e.code
            val langs = e.sources.map { ExtIndex.langName(it.lang, L.ar) }.distinct()
            column.addView(entry(e.name, langs.take(4).joinToString("، ") + (if (langs.size > 4) " +${langs.size - 4}" else "") + "  \u2022 " + e.version, info?.icon.orEmpty(), info?.adult == true,
                if (newer) L.t("Update", "حدّث") else L.t("Remove", "شيل"), newer,
                { if (newer) install(ExtStore.repos(prefs).firstNotNullOf { r -> ExtStore.cached(this, r)?.takeIf { repo -> repo.list.any { it.pkg == e.pkg } } }, info!!) else { ExtStore.uninstall(this, e.pkg); show() } },
                { choose(e.name, listOf(L.t("Browse it", "تصفحها") to { e.sources.firstOrNull()?.let { browsingSources = false; openSource(ExtSeries.sourceKey(e.pkg, it.id)) } ?: Unit },
                    L.t("Remove", "شيلها") to { ExtStore.uninstall(this, e.pkg); show() })) }), spaced())
        }
        column.addView(header(L.t("Repositories", "المستودعات")))
        for (r in ExtStore.repos(prefs)) {
            val repo = ExtStore.cached(this, r)
            val count = repo?.list.orEmpty().count { ExtIndex.supported(it) }
            column.addView(entry(repo?.name?.ifEmpty { null } ?: L.t("Repository", "مستودع"), L.t("$count extensions", "$count إضافة") + "  \u2022 " + r.substringAfter("//").take(60), "", false,
                L.t("Open", "افتح"), true, { extOpen = r; extQuery = ""; show() }) { extOpen = r; extQuery = ""; show() }, spaced())
        }
        column.addView(pill(L.t("+ Add a Mihon repository link", "+ أضف رابط مستودع Mihon"), true) { addExtRepo() }, spaced())
        // Capri's own site descriptions, for those who have them
        column.addView(header(L.t("Site descriptions (Capri)", "أوصاف المواقع (كابري)")))
        val on = ShelfStore.installed(this, prefs).map { it.id }.toSet()
        for (d in ShelfStore.available(this, prefs)) column.addView(entry(d.name, ExtIndex.langName(d.lang, L.ar) + "  \u2022 " + BrowserKit.shown(d.base), "", false,
            if (d.id in on) L.t("Remove", "شيل") else L.t("Install", "نزّل"), d.id !in on, { ShelfStore.setInstalled(prefs, d.id, d.id !in on); show() }) {}, spaced())
        for (r in ShelfStore.repos(prefs)) column.addView(entry(L.t("Repository", "مستودع"), r, "", false, L.t("Delete", "احذف"), false, { ShelfStore.removeRepo(this, prefs, r); show() }) {}, spaced())
        column.addView(pill(L.t("+ Add a description list", "+ أضف قائمة أوصاف")) { addRepo() }, spaced())
        column.addView(words(L.t("Add repositories you trust, and only read what you have the right to read. Mihon extensions are programs: they run in a locked process with no permissions and none of your files.",
            "أضف المستودعات اللي تثق بيها، واقرا اللي يحق لك تقراه. إضافات Mihon برامج: تشتغل بعملية مقفلة بدون صلاحيات ولا وصول لملفاتك."), 11.5f, Night.faint).apply { setPadding(0, dp(10), 0, 0) })
        val scroll = ScrollView(this); scroll.addView(column)
        body.addView(scroll, -1, -1)
    }

    private fun install(repo: ExtStore.Repo, e: ExtIndex.Ext) = work(L.t("Installing ${e.name}...", "أنزّل ${e.name}...")) { app ->
        ExtStore.install(app, repo, e)
        L.t("${e.name} is ready. You'll find it under Sources.", "${e.name} جاهزة. تلقاها بالمصادر.")
    }

    private fun addRepo() = ask(L.t("Repository address (a .json list)", "رابط المستودع (ملف .json)"), "https://", "") { a ->
        if (!a.startsWith("http")) return@ask
        status.text = L.t("Reading the repository...", "أقرا المستودع...")
        val app = applicationContext
        bg("shelf-repo", app) {
            var why = ""
            val n = try { ShelfStore.addRepo(app, prefs, a) } catch (e: Throwable) { Swallow.note(e); why = ApiErrors.clean(e, L.ar); 0 }
            main.post {
                if (isDestroyed) return@post
                status.text = why.ifEmpty { if (n == 0) L.t("No sources in that file. Capri reads its own source lists, not Mihon extension indexes.", "ما في مصادر بهالملف. كابري تقرا قوائم مصادرها، مو فهارس إضافات Mihon.") else L.t("$n sources added. Install the ones you want.", "انضاف $n مصدر. نزّل اللي تريده.") }
                if (tab == BROWSE && browsingSources && open == null) show()
            }
        }
    }

    // ---- Mihon extension stores ----

    private fun addExtRepo() = ask(L.t("Mihon repository link", "رابط مستودع Mihon"), "https://", "") { a ->
        if (!a.startsWith("http")) return@ask
        work(L.t("Reading the repository...", "أقرا المستودع...")) { app ->
            val n = ExtStore.add(app, prefs, a)
            L.t("$n extensions work with Capri. Open the repository to install.", "$n إضافة تشتغل بكابري. افتح المستودع ونزّل.")
        }
    }

    /** Runs a slow job and shows what it returns, or why it failed. */
    private fun work(start: String, job: (android.content.Context) -> String) {
        status.text = start
        val app = applicationContext
        bg("shelf-ext", app) {
            val said = try { job(app) } catch (e: Throwable) { Swallow.note(e); e.message?.take(300) ?: ApiErrors.clean(e, L.ar) }
            main.post {
                if (isDestroyed) return@post
                status.text = said
                if (tab == BROWSE && browsingSources && open == null) show()
            }
        }
    }

    private fun extensions() {
        val repo = ExtStore.cached(this, extOpen)
        val address = extOpen
        // a list saved by an older Capri has no icons: read it again once
        if (repo != null && repo.list.isNotEmpty() && repo.list.all { it.icon.isEmpty() } && refreshed.add(address))
            work(L.t("Reading the repository...", "أقرا المستودع...")) { app -> ExtStore.add(app, prefs, address); "" }
        val column = LinearLayout(this); column.orientation = LinearLayout.VERTICAL; column.setPadding(dp(12), 0, dp(12), 0)
        val bar = LinearLayout(this); bar.setPadding(0, 0, 0, dp(6))
        fun add(label: String, strong: Boolean = false, click: () -> Unit) = bar.addView(pill(label, strong) { click() }, LinearLayout.LayoutParams(-2, -2).apply { setMargins(0, 0, dp(6), 0) })
        val adult = prefs.getB("mangaAdult", false)
        val usable = repo?.list.orEmpty().filter { ExtIndex.supported(it) }
        val every = usable.filter { adult || !it.adult }.sortedBy { it.name.lowercase() }
        val langs = every.flatMap { e -> e.sources.map { it.lang.lowercase() } }.distinct().sortedBy { ExtIndex.rank(it, L.ar) }
        val lang = prefs.getS("mangaExtLang", "")
        add("\u2190") { extOpen = ""; show() }
        add((if (lang.isEmpty()) L.t("All languages", "كل اللغات") else ExtIndex.langName(lang, L.ar)) + " \u25BE", lang.isNotEmpty()) {
            choose(L.t("Language", "اللغة"), listOf("") .plus(langs).map { l -> (if (l.isEmpty()) L.t("All languages", "كل اللغات") else ExtIndex.langName(l, L.ar)) to { prefs.putS("mangaExtLang", l); show() } })
        }
        val hidden = usable.count { it.adult }
        add(if (adult) L.t("+18 shown", "+18 ظاهرة") else L.t("+18 hidden ($hidden)", "+18 مخفية ($hidden)"), adult) { prefs.putB("mangaAdult", !adult); show() }
        add(L.t("Refresh", "حدّث")) { work(L.t("Reading the repository...", "أقرا المستودع...")) { app -> ExtStore.add(app, prefs, address); "" } }
        add(L.t("Delete", "احذف")) { ExtStore.remove(this, prefs, address); extOpen = ""; show() }
        column.addView(HorizontalScrollView(this).apply { isHorizontalScrollBarEnabled = false; addView(bar) })
        val search = EditText(this); search.hint = L.t("Search by name", "دوّر بالاسم"); search.setText(extQuery); search.setSingleLine(); search.textSize = 14f
        search.setTextColor(Night.white); search.setHintTextColor(Night.faint)
        column.addView(search)
        val have = ExtStore.installed(this).associateBy { it.pkg }
        var shown: List<Any> = emptyList()       // a heading (text) or an extension
        fun arrange() {
            val q = extQuery.trim().lowercase()
            val match = every.filter { e -> (q.isEmpty() || q in e.name.lowercase()) && (lang.isEmpty() || e.sources.any { it.lang.lowercase() == lang }) }
            val out = ArrayList<Any>()
            fun part(title: String, list: List<ExtIndex.Ext>) { if (list.isNotEmpty()) { out.add("$title  (${list.size})"); out.addAll(list) } }
            part(L.t("Updates", "إلها تحديث"), match.filter { e -> have[e.pkg]?.let { e.code > it.code } == true })
            part(L.t("Installed", "المنزّلة"), match.filter { e -> have[e.pkg]?.let { e.code <= it.code } == true })
            match.filter { it.pkg !in have }.groupBy { ExtIndex.group(it) }.toList().sortedBy { ExtIndex.rank(it.first, L.ar) }
                .forEach { (code, list) -> part(ExtIndex.langName(code, L.ar), list) }
            shown = out
        }
        val adapter = object : BaseAdapter() {
            override fun getCount() = shown.size
            override fun getItem(p: Int) = shown[p]
            override fun getItemId(p: Int) = p.toLong()
            override fun getView(p: Int, old: View?, parent: ViewGroup?): View {
                val item = shown[p]
                if (item !is ExtIndex.Ext) return header(item.toString())
                val mine = have[item.pkg]
                val needed = mine == null || item.code > mine.code
                val names = item.sources.map { ExtIndex.langName(it.lang, L.ar) }.distinct()
                val row = entry(item.name, names.take(4).joinToString("، ") + (if (names.size > 4) " +${names.size - 4}" else "") + "  \u2022 " + item.version, item.icon, item.adult,
                    when { mine == null -> L.t("Install", "نزّل"); needed -> L.t("Update", "حدّث"); else -> L.t("Remove", "شيل") }, needed,
                    { if (needed) install(repo!!, item) else { ExtStore.uninstall(this@ShelfActivity, item.pkg); show() } },
                    { if (names.size > 4) toast(names.joinToString("، ")) })
                return FrameLayout(this@ShelfActivity).apply { setPadding(0, 0, 0, dp(7)); addView(row, -1, -2) }
            }
        }
        search.addTextChangedListener(object : android.text.TextWatcher {
            override fun beforeTextChanged(t: CharSequence?, a: Int, b: Int, c: Int) {}
            override fun onTextChanged(t: CharSequence?, a: Int, b: Int, c: Int) {}
            override fun afterTextChanged(t: android.text.Editable?) { extQuery = t?.toString().orEmpty(); arrange(); adapter.notifyDataSetChanged() }
        })
        arrange()
        if (every.isEmpty()) column.addView(words(L.t("Nothing to show. Press Refresh.", "ما في شي. اضغط حدّث."), 13f, Night.faint))
        val list = ListView(this); list.adapter = adapter; list.divider = null; list.dividerHeight = 0
        column.addView(list, LinearLayout.LayoutParams(-1, 0, 1f))
        body.addView(column, -1, -1)
    }

    // ---- more: the queue, backup and reading settings ----

    private fun more() {
        val column = LinearLayout(this); column.orientation = LinearLayout.VERTICAL; column.setPadding(dp(14), dp(4), dp(14), dp(30))
        fun label(t: String) = column.addView(words(t, 12f, Night.cyan, true).apply { setPadding(dp(2), dp(12), 0, dp(6)) })
        fun item(title: String, sub: String, action: String = "", click: () -> Unit) {
            val row = LinearLayout(this); row.gravity = Gravity.CENTER_VERTICAL; row.background = box(Night.field, Night.rule, 12); row.setPadding(dp(14), dp(12), dp(10), dp(12))
            val text = LinearLayout(this); text.orientation = LinearLayout.VERTICAL
            text.addView(words(title, 14.5f, Night.white)); if (sub.isNotEmpty()) text.addView(words(sub, 11.5f, Night.faint))
            row.addView(text, LinearLayout.LayoutParams(0, -2, 1f))
            if (action.isNotEmpty()) row.addView(pill(action) { click() }) else { row.setOnClickListener { click() }; press(row) }
            column.addView(row, LinearLayout.LayoutParams(-1, -2).apply { setMargins(0, 0, 0, dp(8)) })
        }

        label(L.t("Downloads and translation queue", "التنزيلات وطابور الترجمة"))
        val names = HashMap<String, Shelf.Series?>()
        fun describe(j: MangaWorkService.Job): Pair<String, String> {
            val s = names.getOrPut(j.series) { ShelfStore.load(this, j.series) }
            return (s?.title ?: "?") to (s?.chapters?.firstOrNull { it.id == j.chapter }?.let { chapterTitle(it) }.orEmpty() + "  \u2022 " + (if (j.translate) L.t("translate", "ترجمة") else L.t("download", "تنزيل")))
        }
        val now = MangaWorkService.current
        val waiting = MangaWorkService.queued()
        if (now == null && waiting.isEmpty()) column.addView(words(L.t("Nothing is running.", "ما في شي شغال."), 12.5f, Night.faint))
        now?.let { val (t, d) = describe(it); item(t, d + "\n" + MangaWorkService.progress, L.t("Stop all", "وقف الكل")) { MangaWorkService.stop(); main.postDelayed({ if (!isDestroyed && open == null && tab == MORE) show() }, 400L) } }
        for (j in waiting.take(30)) { val (t, d) = describe(j); item(t, d, "\u2715") { MangaWorkService.drop(j); show() } }
        if (waiting.size > 30) column.addView(words(L.t("and ${waiting.size - 30} more", "و ${waiting.size - 30} غيرها"), 12f, Night.faint))

        label(L.t("Reading", "القراءة"))
        val mode = ReaderKit.mode("", prefs.getS("readerMode", ReaderKit.WEBTOON))
        fun modeName(m: String) = when (m) { ReaderKit.RTL -> L.t("Right to left (manga)", "من اليمين (مانجا)"); ReaderKit.LTR -> L.t("Left to right", "من اليسار"); else -> L.t("Scroll up and down", "نزول وصعود") }
        item(L.t("Default reading mode", "طريقة القراءة الافتراضية"), modeName(mode)) {
            choose(L.t("Default reading mode", "طريقة القراءة الافتراضية"), listOf(ReaderKit.WEBTOON, ReaderKit.RTL, ReaderKit.LTR).map { m -> modeName(m) to { prefs.putS("readerMode", m); show() } })
        }
        val auto = prefs.getB("readerAuto", false)
        item(L.t("Translate automatically while reading", "ترجم تلقائي وأنا أقرا"), if (auto) L.t("On", "شغّال") else L.t("Off. Use the Translate button in the reader.", "مطفي. استعمل زر ترجم بالقارئ.")) { prefs.putB("readerAuto", !auto); show() }
        item(L.t("Translation engines and single pages", "محركات الترجمة والصفحات المفردة"), L.t("Offline setup, self test, translate loose pages", "تجهيز الأوفلاين والفحص وترجمة صفحات بدون حفظ")) {
            startActivity(Intent(this, MangaActivity::class.java))
        }

        val news = MangaNews.on(prefs)
        item(L.t("Tell me about new chapters", "علمني بالفصول الجديدة"), if (news) L.t("On. Checked a few times a day, even with the app closed.", "شغّال. يشيّك كم مرة باليوم حتى لو التطبيق مسدود.") else L.t("Off", "مطفي")) {
            prefs.putB("mangaNews", !news); MangaNews.schedule(applicationContext)
            if (!news && Build.VERSION.SDK_INT >= 33 && checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) != android.content.pm.PackageManager.PERMISSION_GRANTED)
                requestPermissions(arrayOf(android.Manifest.permission.POST_NOTIFICATIONS), 12)
            show()
        }

        label(L.t("Connection", "الاتصال"))
        val dns = prefs.getB("mangaDns", true)
        item(L.t("Encrypted address lookup (DNS over HTTPS)", "بحث مشفر عن العناوين (DNS over HTTPS)"),
            if (dns) L.t("On. Only when your network can't find a source's site, Cloudflare or Google is asked for its address.", "شغّال. بس لما شبكتك ما تلكى موقع المصدر، ينسأل Cloudflare أو Google عن عنوانه.") else L.t("Off", "مطفي")) {
            prefs.putB("mangaDns", !dns); NetDns.fallback = !dns; NetDns.forget(); show()
        }

        label(L.t("Backup", "النسخ الاحتياطي"))
        item(L.t("Back up the library", "انسخ المكتبة احتياطياً"), L.t("The list, your reading places and sources. Page pictures are not included.", "القائمة وأماكن قراءتك والمصادر. صور الصفحات مو ضمنها.")) {
            val i = Intent(Intent.ACTION_CREATE_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("application/json").putExtra(Intent.EXTRA_TITLE, "capri-manga-backup.json")
            try { startActivityForResult(i, BACKUP) } catch (e: Exception) { toast(L.t("No file picker on this phone.", "ما في منتقي ملفات.")) }
        }
        item(L.t("Restore a backup", "استرجع نسخة"), "") {
            val i = Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("*/*")
            try { startActivityForResult(i, RESTORE) } catch (e: Exception) { toast(L.t("No file picker on this phone.", "ما في منتقي ملفات.")) }
        }
        val scroll = ScrollView(this); scroll.addView(column)
        body.addView(scroll, -1, -1)
    }

    private fun backup(to: Uri) {
        val app = applicationContext
        bg("shelf-backup", app) {
            val ok = try { app.contentResolver.openOutputStream(to, "wt")?.use { it.write(ShelfStore.backup(app, prefs).toByteArray()) } != null } catch (e: Exception) { Swallow.note(e); false }
            main.post { toast(if (ok) L.t("Backup saved.", "انحفظت النسخة.") else L.t("Couldn't save the backup.", "ما قدرت أحفظ النسخة.")) }
        }
    }

    private fun restore(from: Uri) {
        status.text = L.t("Restoring...", "أسترجع...")
        val app = applicationContext
        bg("shelf-restore", app) {
            val n = try { app.contentResolver.openInputStream(from)?.use { ShelfStore.restore(app, prefs, String(Zips.readCapped(it, 8 * 1024 * 1024, true), Charsets.UTF_8)) } ?: -1 } catch (e: Throwable) { Swallow.note(e); -1 }
            main.post {
                if (isDestroyed) return@post
                status.text = if (n < 0) L.t("That isn't a Capri manga backup.", "هذا مو ملف نسخة مانجا من كابري.") else L.t("Restored $n series.", "انرجعت $n مانجا.")
                if (open == null) show()
            }
        }
    }

    companion object {
        /** a series page sent over by her browser (not an intent extra, so another app cannot send one) */
        @Volatile var followPage: String? = null
        private const val PICK = 701
        private const val BACKUP = 702
        private const val RESTORE = 703
        private const val LIBRARY = 0
        private const val UPDATES = 1
        private const val HISTORY = 2
        private const val BROWSE = 3
        private const val CHECK = 71
        private const val BARE = "-"
        private const val MORE = 4
        @Volatile private var checking = false
    }
}
