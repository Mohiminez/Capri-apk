package app.capri.mobile

import android.Manifest
import android.app.Activity
import android.app.AlertDialog
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.text.Editable
import android.text.InputType
import android.text.TextWatcher
import android.text.util.Linkify
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.AdapterView
import android.widget.ArrayAdapter
import android.widget.EditText
import android.widget.HorizontalScrollView
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.ScrollView
import android.widget.SeekBar
import android.widget.Spinner
import android.widget.Switch
import android.widget.TextView
import android.widget.Toast
import org.json.JSONObject

// The settings screen, styled like the desktop "Mainframe": dark, mono labels, a red edge, cyan outlines.
class MainActivity : Activity() {
    internal lateinit var prefs: Prefs
    internal var freshInstall = false
    internal lateinit var page: LinearLayout
    internal lateinit var tabBar: LinearLayout
    internal var tab = 0
    internal val refreshers = ArrayList<() -> Unit>()
    internal lateinit var statusDot: TextView
    internal lateinit var scroller: ScrollView
    internal lateinit var searchBar: EditText
    internal var searchIdx: List<SearchHit>? = null
    internal var pendingJump: String? = null

    class SearchHit(val tab: Int, val tabName: String, val raw: String, val title: String, val text: String)

    internal var urlE: EditText? = null
    internal var keyE: EditText? = null
    internal var modelE: EditText? = null
    internal var voiceNameE: EditText? = null
    internal var voiceModelE: EditText? = null
    internal var voiceUrlE: EditText? = null
    internal var sttUrlE: EditText? = null
    internal var sttModelE: EditText? = null
    internal var dlStatus: TextView? = null
    internal var dlBar: HudBar? = null
    internal var heroSprite: SpriteView? = null
    // the Glass Mainframe (Mainframe.kt)
    internal var mainframe = false
    internal var mfU = 1f
    internal var mfTitle: TextView? = null
    internal var mfPts: TextView? = null
    internal var mfStrip: FrameLayout? = null
    internal var mfSel = ""

    // palette
    internal val bg = Night.ground
    internal val panel = Night.field
    internal val edge = Night.edge
    internal val cyan = Night.cyan
    internal val yellow = Night.amber
    internal val text = Night.white
    internal val muted = Night.faint
    internal val accent get() = Themes.accent(prefs)

    internal lateinit var tfTitle: Typeface
    internal lateinit var tfMono: Typeface
    internal lateinit var tfBody: Typeface
    internal lateinit var tfBold: Typeface

    internal fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()
    internal fun t(en: String, ar: String) = L.t(en, ar)
    internal fun font(name: String, fallback: Typeface) = try { Typeface.createFromAsset(assets, "fonts/$name") } catch (e: Exception) { fallback }

    internal val tabNames get() = listOf(t("HOME", "الرئيسية"), t("BRAIN", "العقل"), t("VOICE", "الصوت"), t("HER", "هي"), t("GAMES", "الألعاب"), t("HANDS", "اليدين"), t("MORE", "المزيد"))

    // brain tiers, like the desktop's NORMAL / HIGHER / MAX
    internal val tier1 = listOf(0, 1, 2, 3, 4, 11, 16, 17, 18)
    internal val tier2 = listOf(5, 6, 7, 8, 9, 10, 12, 13, 19, 20, 21, 22, 23, 24)
    internal val tierOwn = listOf(15, 25, 26)
    internal fun tierOf(i: Int) = when {
        i == Providers.LOCAL -> 0
        i in tier1 -> 1
        i in tier2 -> 2
        else -> 3
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        prefs = Prefs(this)
        freshInstall = prefs.isEmpty()
        val firstRun = Onboarding.needed(prefs.getB("firstRunDone", false), prefs.raw("provider") != null || prefs.raw("noAI") != null || prefs.getS("localModel", "").isNotEmpty() || Providers.all.indices.any { prefs.key(it).isNotEmpty() }, prefs.getI("newsSeen", 0))
        safeNeeded = SafeMode.needed(CrashLog.recentFatal(this, SafeMode.WINDOW_MS))
        Reminders.syncPrayer(this)
        Stockfish.prepare(this)
        L.init(prefs)
        tfTitle = font("CapriMainframe-Bold.ttf", Typeface.DEFAULT_BOLD)
        if (L.ar) {
            tfBody = font("Tajawal-Regular.ttf", Typeface.DEFAULT)
            tfMono = tfBody
            tfBold = font("Tajawal-Bold.ttf", Typeface.DEFAULT_BOLD)
        } else {
            tfMono = font("ShareTechMono-Regular.ttf", Typeface.MONOSPACE)
            tfBody = font("BarlowSemiCondensed-Regular.ttf", Typeface.DEFAULT).let { if (Exo.on(prefs)) Exo.load(assets, 420, it) else it }
            tfBold = font("BarlowSemiCondensed-SemiBold.ttf", Typeface.DEFAULT_BOLD).let { if (Exo.on(prefs)) Exo.load(assets, 700, it) else it }
        }
        mainframe = !prefs.getB("legacyUi", false)
        tab = prefs.getI("lastTab", 0).coerceIn(0, if (mainframe) MF_MODS else 6)
        window.statusBarColor = Night.ground
        // the White look needs dark status bar icons
        @Suppress("DEPRECATION") if (Night.look == 2) window.decorView.systemUiVisibility = window.decorView.systemUiVisibility or View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR
        window.navigationBarColor = Night.ground

        val rootCol = LinearLayout(this)
        rootCol.orientation = LinearLayout.VERTICAL
        rootCol.background = Aurora()
        rootCol.layoutDirection = if (L.ar) View.LAYOUT_DIRECTION_RTL else View.LAYOUT_DIRECTION_LTR

        val head = LinearLayout(this)
        head.orientation = LinearLayout.HORIZONTAL
        head.gravity = Gravity.CENTER_VERTICAL
        head.setPadding(dp(18), dp(24), dp(18), dp(8))
        val title = TextView(this)
        title.text = "CAPRI"
        title.typeface = tfTitle
        title.textSize = 30f
        title.letterSpacing = 0.14f
        title.setTextColor(Night.white)
        head.addView(title)
        title.post { Fx.glitch(title, resources.displayMetrics.density, 150L, 420L) }
        title.setOnClickListener { Fx.glitch(title, resources.displayMetrics.density, 0L, 420L); title.performHapticFeedback(android.view.HapticFeedbackConstants.CONFIRM.takeIf { Build.VERSION.SDK_INT >= 30 } ?: android.view.HapticFeedbackConstants.VIRTUAL_KEY) }
        val pill = TextView(this)
        pill.text = t("Settings", "الإعدادات")
        pill.typeface = tfMono
        pill.textSize = 11f
        pill.setTextColor(Night.cyan)
        pill.setPadding(dp(12), dp(4), dp(12), dp(4))
        pill.background = GradientDrawable().apply { cornerRadius = dp(14).toFloat(); setColor(Night.deep); setStroke(dp(1), Night.deepEdge) }
        val ver = TextView(this)
        ver.text = "v" + Updater.current(this)
        ver.typeface = tfMono
        ver.textSize = 11f
        ver.setTextColor(Night.cyan)
        ver.setPadding(dp(9), dp(2), dp(9), dp(2))
        ver.background = hud(resources.displayMetrics.density, Night.alpha(Night.rose, 200), 5f)
        head.addView(ver, LinearLayout.LayoutParams(-2, -2).apply { marginStart = dp(10) })
        head.addView(View(this), LinearLayout.LayoutParams(0, 1, 1f))
        val magnifier = TextView(this)
        magnifier.text = "\u2315"
        magnifier.textSize = 20f
        magnifier.gravity = Gravity.CENTER
        magnifier.setTextColor(Night.cyan)
        magnifier.background = hud(resources.displayMetrics.density, Night.alpha(Night.cyan, 170), 9f)
        magnifier.setOnClickListener {
            if (searchBar.visibility == View.VISIBLE) { closeSearch() }
            else { searchIdx = null; searchBar.visibility = View.VISIBLE; searchBar.requestFocus(); (getSystemService(INPUT_METHOD_SERVICE) as android.view.inputmethod.InputMethodManager).showSoftInput(searchBar, 0) }
        }
        head.addView(magnifier, LinearLayout.LayoutParams(dp(40), dp(40)).apply { marginEnd = dp(8) })
        statusDot = TextView(this)
        statusDot.typeface = tfMono
        statusDot.textSize = 12f
        head.addView(statusDot)
        rootCol.addView(head)
        searchBar = EditText(this)
        searchBar.hint = t("Search settings...", "ابحث في الإعدادات...")
        searchBar.typeface = tfMono
        searchBar.textSize = 14f
        searchBar.setTextColor(Night.white)
        searchBar.setHintTextColor(muted)
        searchBar.setSingleLine(true)
        searchBar.setPadding(dp(14), dp(8), dp(14), dp(8))
        UiKit.focusRing(searchBar, dp(1), Night.alpha(Night.cyan, 150), Night.cyan, Night.well, 14)
        searchBar.visibility = View.GONE
        searchBar.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
            override fun onTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
            override fun afterTextChanged(e: Editable?) { if (!searchMute) showSearch(e?.toString()?.trim() ?: "") }
        })
        rootCol.addView(searchBar, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { setMargins(dp(16), dp(2), dp(16), dp(6)) })

        tabBar = LinearLayout(this)
        tabBar.orientation = LinearLayout.HORIZONTAL
        tabBar.background = hud(resources.displayMetrics.density, Night.alpha(Night.rose, 190), 14f, true, Night.alpha(Night.band, 250), Night.alpha(Night.ground, 250))
        tabBar.setPadding(dp(4), dp(2), dp(4), dp(2))
        tabBar.elevation = dp(10).toFloat()

        val scroll = ScrollView(this)
        scroller = scroll
        page = LinearLayout(this)
        page.orientation = LinearLayout.VERTICAL
        page.setPadding(dp(14), dp(8), dp(12), dp(48))
        scroll.addView(page)
        rootCol.addView(scroll, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f))
        rootCol.addView(tabBar, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { setMargins(dp(10), dp(4), dp(10), dp(8)) })
        if (mainframe) {
            // the same search box and page, inside the Mainframe instead of the old header and tab bar
            val parts = listOf(searchBar as View, scroll as View).map { it to it.layoutParams as LinearLayout.LayoutParams }
            rootCol.removeAllViews()
            setContentView(mfRoot(parts))
        } else {
            rootCol.setPadding(dp(4), 0, dp(4), dp(3))
            setContentView(neonWrap(this, rootCol))
        }
        if (firstRun) startActivityForResult(Intent(this, FirstRunActivity::class.java), 99)
        showTab(tab)
    }

    override fun attachBaseContext(base: android.content.Context) {
        val f = try { UiKit.fontFactor(Prefs(base).getI("uiScale", 0)) } catch (e: Throwable) { 1f }
        if (f == 1f) { super.attachBaseContext(base); return }
        val c = android.content.res.Configuration(base.resources.configuration)
        c.fontScale = c.fontScale * f
        super.attachBaseContext(base.createConfigurationContext(c))
    }

    internal val tabTitles = ArrayList<String>()

    internal fun showTab(i: Int) {
        tab = i
        prefs.putI("lastTab", i)
        tabBar.removeAllViews()
        val glyphs = listOf("\u2302", "\u2726", "\u266A", "\u263A\uFE0E", "\u25B6\uFE0E", "\u2725", "\u2630")
        for ((n, name) in tabNames.withIndex()) {
            val col = LinearLayout(this)
            col.orientation = LinearLayout.VERTICAL
            col.gravity = Gravity.CENTER_HORIZONTAL
            col.setPadding(dp(1), dp(6), dp(1), dp(6))
            val g = TextView(this)
            g.text = glyphs[n]
            g.textSize = 18f
            g.gravity = Gravity.CENTER
            g.setTextColor(if (n == i) Night.white else muted)
            g.setPadding(dp(16), dp(3), dp(16), dp(3))
            if (n == i) g.background = hud(resources.displayMetrics.density, Night.alpha(Night.rose, 230), 7f, false, Night.alpha(Night.rose, 70), Night.alpha(Night.ground, 240))
            col.addView(g, LinearLayout.LayoutParams(-2, -2).apply { bottomMargin = dp(2) })
            val v = TextView(this)
            v.text = name
            v.typeface = if (n == i) tfBold else tfMono
            v.textSize = 9.5f
            v.maxLines = 1
            v.gravity = Gravity.CENTER
            v.setTextColor(if (n == i) Night.white else muted)
            col.addView(v)
            col.foreground = android.graphics.drawable.RippleDrawable(ColorStateList.valueOf(Night.alpha(Night.white, 50)), null, null)
            col.contentDescription = name
            col.isSelected = n == i
            col.setOnClickListener { if (n != tab) showTab(n) else scroller.smoothScrollTo(0, 0) }
            tabBar.addView(col, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        }
        if (mainframe) mfHead(i)
        page.removeAllViews()
        tabTitles.clear()
        refreshers.clear()
        urlE = null; keyE = null; modelE = null; heroSprite = null
        if (mainframe && i != 0 && i != 2 && i != MF_MODS) mfSettingsBar(i)
        when (i) {
            MF_MODS -> { characterCard(); modsGallery() }
            0 -> if (mainframe) { mfHome(); buildHome(); mfFooter() } else buildHome()
            1 -> buildBrain()
            2 -> buildVoice()
            3 -> buildBehavior()
            4 -> buildGames()
            5 -> buildHands()
            else -> buildMore()
        }
        if (i != 0 && tabTitles.size > 3) foldRow()
        refresh()
        val side = UiKit.sideInset(resources.displayMetrics.widthPixels, resources.displayMetrics.density)
        page.setPadding(dp(14) + side, dp(8), dp(12) + side, dp(48))
        if (UiKit.motionOk(this)) {
            page.alpha = 0f
            page.translationY = dp(10).toFloat()
            page.animate().alpha(1f).translationY(0f).setDuration(180).withEndAction { Fx.glitch(page, resources.displayMetrics.density, 0L, 220L) }.start()
        } else { page.alpha = 1f; page.translationY = 0f }
        val jump = pendingJump
        if (jump != null) {
            pendingJump = null
            page.post {
                for (k in 0 until page.childCount) {
                    val outer = page.getChildAt(k) as? LinearLayout ?: continue
                    val hd = (outer.getChildAt(0) as? LinearLayout)?.getChildAt(0)
                    if (hd?.tag == jump) { scroller.smoothScrollTo(0, (outer.top - dp(8)).coerceAtLeast(0)); break }
                }
            }
        }
    }

    // ---- settings search: builds every tab off-screen once, then matches the words on it ----

    internal var searchMute = false

    internal fun closeSearch() {
        searchMute = true
        searchBar.setText("")
        searchMute = false
        searchBar.visibility = View.GONE
        (getSystemService(INPUT_METHOD_SERVICE) as android.view.inputmethod.InputMethodManager).hideSoftInputFromWindow(searchBar.windowToken, 0)
        showTab(tab)
    }

    internal fun collectText(v: View, sb: StringBuilder) {
        if (v is TextView) { sb.append(v.text).append('\n'); if (v is EditText && !v.hint.isNullOrEmpty()) sb.append(v.hint).append('\n') }
        if (v is ViewGroup) for (i in 0 until v.childCount) collectText(v.getChildAt(i), sb)
    }

    internal fun buildIndex(): List<SearchHit> {
        val savedPage = page
        val savedRefreshers = ArrayList(refreshers)
        val out = ArrayList<SearchHit>()
        try {
            for (n in 0..6) {
                val tmp = LinearLayout(this)
                page = tmp
                refreshers.clear()
                when (n) { 0 -> buildHome(); 1 -> buildBrain(); 2 -> buildVoice(); 3 -> buildBehavior(); 4 -> buildGames(); 5 -> buildHands(); else -> buildMore() }
                for (i in 0 until tmp.childCount) {
                    val outer = tmp.getChildAt(i) as? LinearLayout ?: continue
                    val col = outer.getChildAt(0) as? LinearLayout ?: continue
                    val head = col.getChildAt(0) as? TextView ?: continue
                    val raw = head.tag as? String ?: continue
                    val sb = StringBuilder()
                    collectText(col, sb)
                    out.add(SearchHit(n, tabNames[n], raw, head.text.toString().removeSuffix("  +").removeSuffix("  \u25BE"), sb.toString()))
                }
            }
        } catch (e: Throwable) {
            Diag.log("search", e.toString())
        } finally {
            page = savedPage
            refreshers.clear(); refreshers.addAll(savedRefreshers)
        }
        return out
    }

    internal fun showSearch(q: String) {
        if (q.isEmpty()) { page.removeAllViews(); refreshers.clear(); showTab(tab); return }
        val idx = searchIdx ?: buildIndex().also { searchIdx = it }
        page.removeAllViews()
        refreshers.clear()
        val words = q.lowercase().split(" ").filter { it.isNotEmpty() }
        val hits = idx.filter { h -> val low = (h.title + "\n" + h.text).lowercase(); words.all { low.contains(it) } }.take(30)
        val box = section(t("RESULTS", "النتائج") + " (" + hits.size + ")")
        if (hits.isEmpty()) note(box, t("Nothing matches. Try another word.", "ما لقيت شي. جرّب كلمة ثانية."))
        for (h in hits) {
            val line = h.text.split('\n').firstOrNull { l -> words.any { l.lowercase().contains(it) } && l.isNotBlank() && !l.equals(h.title, true) } ?: h.text.lineSequence().firstOrNull { it.isNotBlank() && !it.equals(h.title, true) } ?: ""
            val row = LinearLayout(this)
            row.orientation = LinearLayout.VERTICAL
            row.setPadding(dp(4), dp(8), dp(4), dp(8))
            val a = TextView(this); a.text = h.tabName + "  \u203A  " + h.title; a.typeface = tfBold; a.textSize = 13f; a.setTextColor(Night.amber)
            row.addView(a)
            val b = TextView(this); b.text = line.take(110); b.typeface = tfBody; b.textSize = 13f; b.setTextColor(muted)
            row.addView(b)
            row.setOnClickListener {
                pendingJump = h.raw
                prefs.putB("fold_" + h.raw, false)
                tab = h.tab
                closeSearch()
            }
            box.addView(row)
        }
    }

    // ---- building blocks ----

    // A panel with the red edge and a yellow "TITLE >" label, like the desktop.
    // "Simple settings" hides the sections most people never need (they are one switch away). Matched by title, English or Arabic.
    internal val advancedSections = setOf(
        "CHECK",
        "CLAUDE CODE LINK",
        "CLOUD VOICES (OPTIONAL, NEED A KEY)",
        "CREDITS",
        "DATA",
        "EFFECTS",
        "ENGLISH: THE WINDOWS VOICE (KOKORO)",
        "EXTRAS",
        "GAME CLIPS",
        "HER EARS",
        "HER LIBRARY",
        "HER PERSONALITY",
        "HER TONE",
        "MODS",
        "NEVER GO SILENT",
        "NO AI MODE",
        "TOOLS SHE MAY USE",
        "WAKE MY PC",
        "WATCHING",
        "WHAT SHE DID",
        "YOUR OWN COMMANDS",
        "أذنها",
        "أسلوبها",
        "أصوات سحابية (اختياري، تحتاج مفتاح)",
        "أوامرك الخاصة",
        "إضافات",
        "إيقاظ الكمبيوتر",
        "الأدوات المسموحة لها",
        "الإنجليزي: صوت الويندوز (Kokoro)",
        "البيانات",
        "الشكر",
        "المؤثرات",
        "المراقبة",
        "المودات",
        "رابط كلود كود",
        "شخصيتها",
        "فحص",
        "ما تسكت أبداً",
        "مقاطع الألعاب",
        "مكتبتها",
        "وش سوّت على جوالك",
        "وضع بدون ذكاء اصطناعي")

    internal fun section(title: String?, open: Boolean = true): LinearLayout {
        val outer = LinearLayout(this)
        outer.orientation = LinearLayout.HORIZONTAL
        outer.background = hud(resources.displayMetrics.density, Night.alpha(Night.cyan, 80), 14f)
        val bar = View(this)
        val col = LinearLayout(this)
        col.orientation = LinearLayout.VERTICAL
        col.setPadding(dp(16), dp(14), dp(14), dp(12))
        outer.addView(col, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        val lp = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        lp.setMargins(dp(2), dp(7), dp(2), dp(7))
        page.addView(outer, lp)
        val motion = UiKit.motionOk(this)
        if (motion) { outer.alpha = 0f; outer.translationY = dp(14).toFloat() }
        if (title != null && title in advancedSections && prefs.getB("simpleUi", false)) outer.visibility = View.GONE
        if (motion) outer.animate().alpha(1f).translationY(0f).setStartDelay((page.childCount * 45L).coerceAtMost(400L)).setDuration(320).start()
        if (title != null) {
            val h = heading(col, title)
            h.tag = title
            val peek = TextView(this)
            peek.typeface = tfBody; peek.textSize = 12f; peek.setTextColor(Night.alpha(Night.white, 120)); peek.maxLines = 1
            peek.ellipsize = android.text.TextUtils.TruncateAt.END; peek.visibility = View.GONE
            col.addView(peek)
            tabTitles.add(title)
            Fx.glitch(h, resources.displayMetrics.density, 120L + (page.childCount * 45L).coerceAtMost(400L), 300L)
            val base = h.text.toString()
            val key = "fold_" + title
            fun paint(folded: Boolean) {
                h.text = base + (if (folded) "  \u25BE" else "  \u25B4")
                h.setTextColor(if (folded) Night.alpha(Night.rose, 235) else Night.rose)
                for (k in 2 until col.childCount) col.getChildAt(k).visibility = if (folded) View.GONE else View.VISIBLE
                // a closed card stays slim and says what is inside, so a tab is not a wall of empty boxes
                col.setPadding(dp(16), if (folded) dp(10) else dp(14), dp(14), if (folded) dp(8) else dp(12))
                h.setPadding(0, dp(2), 0, if (folded) dp(2) else dp(8))
                var hint = ""
                if (folded) for (k in 2 until col.childCount) { val tv = col.getChildAt(k) as? TextView; if (tv != null && tv.text.length > 6) { hint = tv.text.toString().replace("\n", " ").trim(); break } }
                outer.background = hud(resources.displayMetrics.density, if (folded) Night.alpha(Night.cyan, 80) else Night.alpha(Night.rose, 170), 14f)
                peek.text = hint.take(70)
                peek.visibility = if (folded && hint.isNotEmpty()) View.VISIBLE else View.GONE
            }
            h.setOnClickListener {
                val now = !prefs.getB(key, !open)
                prefs.putB(key, now)
                paint(now)
            }
            col.post { paint(prefs.getB(key, !open)) }
        }
        return col
    }

    // A grid of big tap targets, two per row.
    // At the end of every long settings tab: fold every section to a heading, or open them all.
    internal fun foldRow() {
        val row = LinearLayout(this)
        row.orientation = LinearLayout.HORIZONTAL
        row.gravity = Gravity.CENTER
        for ((label, fold) in listOf(t("FOLD ALL", "طوي الكل") to true, t("OPEN ALL", "افتح الكل") to false)) {
            val v = TextView(this)
            v.text = label; v.typeface = tfMono; v.textSize = 12f; v.setTextColor(accent); v.gravity = Gravity.CENTER
            v.setPadding(dp(18), dp(12), dp(18), dp(12)); v.minHeight = dp(48)
            v.background = hud(resources.displayMetrics.density, Night.alpha(Night.cyan, 120), 8f)
            UiKit.press(v)
            v.setOnClickListener { for (ti in tabTitles) prefs.putB("fold_" + ti, fold); showTab(tab) }
            row.addView(v, LinearLayout.LayoutParams(0, -2, 1f).apply { setMargins(dp(6), dp(10), dp(6), dp(4)) })
        }
        page.addView(row, LinearLayout.LayoutParams(-1, -2))
    }

    internal fun tiles(p: LinearLayout, items: List<Triple<String, String, () -> Unit>>) {
        var row: LinearLayout? = null
        for ((i, it) in items.withIndex()) {
            if (i % 2 == 0) {
                row = LinearLayout(this)
                row.orientation = LinearLayout.HORIZONTAL
                p.addView(row, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
            }
            val tile = LinearLayout(this)
            tile.orientation = LinearLayout.VERTICAL
            tile.gravity = Gravity.CENTER
            tile.setPadding(dp(8), dp(16), dp(8), dp(14))
            tile.minimumHeight = dp(92)
            tile.background = hud(resources.displayMetrics.density, Night.alpha(Night.cyan, 130), 10f, true)
            tile.foreground = android.graphics.drawable.RippleDrawable(ColorStateList.valueOf(Night.alpha(Night.cyan, 60)), null, null)
            val g = TextView(this)
            g.text = it.first; g.textSize = 28f; g.gravity = Gravity.CENTER; g.setTextColor(Night.cyan)
            tile.addView(g)
            val l = TextView(this)
            l.text = it.second; l.typeface = tfMono; l.textSize = 12f; l.gravity = Gravity.CENTER; l.setTextColor(Night.white)
            tile.addView(l)
            tile.setOnClickListener { _ -> tile.performHapticFeedback(android.view.HapticFeedbackConstants.VIRTUAL_KEY); it.third() }
            row!!.addView(tile, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { setMargins(dp(4), dp(4), dp(4), dp(4)) })
        }
    }

    internal fun heading(p: LinearLayout, s: String): TextView {
        val v = TextView(this)
        v.text = (if (L.ar) s else s.uppercase())
        v.typeface = tfBold
        v.textSize = 15f
        if (!L.ar) v.letterSpacing = 0.12f
        v.setTextColor(Night.rose)
        v.setPadding(0, 0, 0, dp(8))
        p.addView(v)
        return v
    }

    internal fun body(p: LinearLayout, s: String, size: Float = 15f, color: Int = text, bold: Boolean = false): TextView {
        val v = TextView(this)
        v.text = s
        v.typeface = if (bold) tfBold else tfBody
        v.textSize = size
        v.setTextColor(color)
        v.setPadding(0, dp(3), 0, dp(3))
        p.addView(v)
        return v
    }

    internal fun note(p: LinearLayout, s: String) = body(p, s, 13f, muted)

    internal fun dots(p: LinearLayout) {
        val v = TextView(this)
        v.text = "\u25AA \u25AA \u25AA \u25AA \u25AA \u25AA \u25AA \u25AA \u25AA \u25AA \u25AA \u25AA \u25AA \u25AA \u25AA \u25AA \u25AA \u25AA"
        v.setTextColor(edge)
        v.textSize = 10f
        v.setPadding(0, dp(6), 0, dp(6))
        v.maxLines = 1
        p.addView(v)
    }

    internal fun btn(p: LinearLayout?, s: String, primary: Boolean = false, click: () -> Unit): TextView {
        val v = TextView(this)
        v.text = s
        v.typeface = tfMono
        v.textSize = 13f
        v.gravity = Gravity.CENTER
        v.setTextColor(Night.white)
        v.setPadding(dp(16), dp(12), dp(16), dp(12))
        if (!L.ar) v.letterSpacing = 0.08f
        v.background = if (primary) hud(resources.displayMetrics.density, Night.rose, 10f, true, Night.alpha(Night.rose, 85), Night.alpha(Night.ground, 235))
            else hud(resources.displayMetrics.density, Night.alpha(Night.cyan, 150), 10f, false, Night.alpha(Night.field, 245), Night.alpha(Night.ground, 235))
        v.minHeight = dp(48)
        v.foreground = android.graphics.drawable.RippleDrawable(ColorStateList.valueOf(Night.alpha(Night.white, 60)), null, null)
        v.setOnClickListener { click() }
        UiKit.press(v)
        v.isClickable = true
        val lp = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        lp.setMargins(0, dp(5), 0, dp(5))
        p?.addView(v, lp)
        return v
    }

    internal fun edit(p: LinearLayout, hint: String, value: String, password: Boolean = false, multiline: Boolean = false, onChange: (String) -> Unit): EditText {
        val e = EditText(this)
        e.hint = hint
        e.setText(value)
        e.typeface = tfMono
        e.setTextColor(Night.white)
        e.setHintTextColor(muted)
        e.textSize = 14f
        e.setPadding(dp(12), dp(10), dp(12), dp(10))
        UiKit.focusRing(e, dp(1), Night.deepEdge, Night.cyan, Night.well)
        if (!multiline) e.imeOptions = android.view.inputmethod.EditorInfo.IME_ACTION_DONE
        e.inputType = when {
            password -> InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
            multiline -> InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_MULTI_LINE
            else -> InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_URI
        }
        if (multiline) { e.minLines = 4; e.gravity = Gravity.TOP }
        e.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
            override fun onTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
            override fun afterTextChanged(s: Editable?) { onChange(s?.toString() ?: "") }
        })
        val lp = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        lp.setMargins(0, dp(5), 0, dp(5))
        p.addView(e, lp)
        return e
    }

    internal fun toggle(p: LinearLayout, s: String, k: String, default: Boolean, extra: ((Boolean) -> Unit)? = null) {
        val row = LinearLayout(this)
        row.orientation = LinearLayout.HORIZONTAL
        row.gravity = Gravity.CENTER_VERTICAL
        row.minimumHeight = dp(52)
        row.setPadding(0, dp(4), 0, dp(4))
        val label = TextView(this)
        label.text = s
        label.typeface = tfBody
        label.textSize = 15f
        label.setTextColor(text)
        row.addView(label, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        val sw = Switch(this)
        sw.isChecked = prefs.getB(k, default)
        sw.thumbTintList = ColorStateList(arrayOf(intArrayOf(android.R.attr.state_checked), intArrayOf()), intArrayOf(Night.cyan, Night.alpha(Night.white, 200)))
        sw.trackTintList = ColorStateList(arrayOf(intArrayOf(android.R.attr.state_checked), intArrayOf()), intArrayOf(Night.alpha(Night.cyan, 110), Night.alpha(Night.white, 50)))
        sw.setOnCheckedChangeListener { v, on -> v.performHapticFeedback(android.view.HapticFeedbackConstants.CLOCK_TICK); prefs.putB(k, on); UiSound.play(this, if (on) UiSound.PRESS else UiSound.OFF); extra?.invoke(on) }
        row.addView(sw)
        row.setOnClickListener { sw.toggle() }
        p.addView(row)
    }

    // One tap for "accessibility is currently unavailable": revive it, or explain the one-time step that lets her do it herself from then on.
    // The strongest chess engine needs one 40 MB file. It downloads by itself, but this shows what is happening and lets you start it by hand.
    internal fun strongEngine() {
        Stockfish.prepare(this)
        val st = Stockfish.netStatus(this)
        val msg = when {
            st == "ready" -> t("The strong engine (Stockfish 16 NNUE) is installed. She plays at full strength.\n\nIf the check still says Stockfish 11, your phone is not 64-bit (arm64); that one can only run the older engine.", "المحرك القوي (Stockfish 16 NNUE) منزّل. تلعب بأقصى قوة.\n\nإذا الفحص لسه يقول Stockfish 11 فجوالك مب 64-بت (arm64) وما يشغّل غير الأقدم.")
            st.startsWith("downloading") -> t("Downloading the strong engine: ${st.substringAfter(' ')}. Keep the app open and stay online. Until it finishes she plays with Stockfish 11.", "جاري تنزيل المحرك القوي: ${st.substringAfter(' ')}. خلي التطبيق مفتوح وخلك متصل بالنت. لحد ما يخلص تلعب بـ Stockfish 11.")
            else -> t("The strong engine is one 40 MB file that is not on the phone yet" + (if (st.startsWith("failed")) " ($st)" else "") + ".\n\nTap DOWNLOAD (Wi-Fi recommended). It fetches the official Stockfish network from GitHub, once. Until then she plays with Stockfish 11, which is already good.", "المحرك القوي ملف واحد حجمه 40 ميغا وما نزل على الجوال للحين" + (if (st.startsWith("failed")) " ($st)" else "") + ".\n\nاضغط تنزيل (يفضل واي فاي). ينزل شبكة Stockfish الرسمية من GitHub مرة وحدة. لحد ذاك تلعب بـ Stockfish 11 وهو قوي أصلاً.")
        }
        val d = android.app.AlertDialog.Builder(this).setTitle(t("Strong engine", "المحرك القوي")).setMessage(msg).setNegativeButton("OK", null)
        if (st != "ready" && !st.startsWith("downloading")) d.setPositiveButton(t("DOWNLOAD", "تنزيل")) { _, _ ->
            Stockfish.startFetch(); toast(t("Downloading... tap this tile again to see progress.", "ينزل... اضغط الزر مرة ثانية تشوف التقدم."))
        }
        d.show()
    }

    internal fun fixAccess() {
        if (CapriAccess.instance != null) { toast(t("Accessibility is working.", "صلاحية الوصول شغّالة.")); return }
        if (CapriAccess.revive(this)) { toast(t("Reviving... give it a few seconds.", "أنعشها... انتظر ثواني.")); page.postDelayed({ refresh() }, 3500); return }
        if (!CapriAccess.canWriteSecure(this)) {
            val cmd = CapriAccess.grantCommand(this)
            android.app.AlertDialog.Builder(this).setTitle(t("One-time step", "خطوة وحدة بس"))
                .setMessage(t("Android blocks apps from fixing this alone. Give Capri the permission once and she will revive her own accessibility whenever it breaks, with no more switching it off and on.\n\nFrom a computer:\n$cmd\n\nOn a rooted phone, tap ROOT.", "أندرويد يمنع التطبيقات تصلح هذا لحالها. عطِ كابري هالصلاحية مرة وحدة وبعدها تنعش صلاحيتها بنفسها كل ما تخرب، بدون ما تطفي وتشغّل.\n\nمن الكمبيوتر:\n$cmd\n\nإذا جوالك مروّت اضغط ROOT."))
                .setPositiveButton("ROOT") { _, _ -> Thread { val ok = CapriAccess.grantWithRoot(this); runOnUiThread { toast(if (ok) t("Done. Tap FIX again.", "تم. اضغط إصلاح مرة ثانية.") else t("No root access.", "ما فيه صلاحية روت.")) } }.start() }
                .setNeutralButton(t("COPY", "نسخ")) { _, _ -> (getSystemService(CLIPBOARD_SERVICE) as android.content.ClipboardManager).setPrimaryClip(android.content.ClipData.newPlainText("cmd", cmd)); toast(t("Copied.", "اننسخ.")) }
                .setNegativeButton("OK", null).show()
        } else { CapriAccess.rebind(this); toast(t("Trying to reconnect...", "أحاول أعيد الاتصال...")) }
    }

    internal fun slider(p: LinearLayout, s: String, k: String, min: Int, max: Int, default: Int) {
        val l = body(p, "$s: ${prefs.getI(k, default)}", 14f, muted)
        val sb = SeekBar(this)
        sb.max = max - min
        sb.progress = prefs.getI(k, default) - min
        sb.progressTintList = ColorStateList.valueOf(accent)
        sb.thumbTintList = ColorStateList.valueOf(cyan)
        sb.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(x: SeekBar?, v: Int, fromUser: Boolean) { prefs.putI(k, min + v); l.text = "$s: ${min + v}" }
            override fun onStartTrackingTouch(x: SeekBar?) {}
            override fun onStopTrackingTouch(x: SeekBar?) {}
        })
        p.addView(sb)
    }

    internal fun spin(p: LinearLayout, items: List<String>, selected: Int, onPick: (Int) -> Unit): Spinner {
        val sp = Spinner(this)
        sp.adapter = ArrayAdapter(this, android.R.layout.simple_spinner_dropdown_item, items)
        sp.setSelection(selected.coerceIn(0, maxOf(0, items.size - 1)))
        sp.backgroundTintList = ColorStateList.valueOf(cyan)
        var first = true
        sp.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onItemSelected(a: AdapterView<*>?, v: View?, pos: Int, id: Long) {
                if (first) { first = false; return }
                onPick(pos)
            }
            override fun onNothingSelected(a: AdapterView<*>?) {}
        }
        val box = LinearLayout(this)
        box.setPadding(dp(8), dp(2), dp(8), dp(2))
        box.background = hud(resources.displayMetrics.density, Night.alpha(Night.cyan, 110), 8f)
        box.addView(sp, LinearLayout.LayoutParams(-1, -2))
        p.addView(box, LinearLayout.LayoutParams(-1, -2).apply { setMargins(0, dp(4), 0, dp(4)) })
        return sp
    }

    class Opt(val label: String, val desc: String = "", val tag: String = "")

    // One-of-many list: a cyan dot, a yellow name, a grey explanation.
    internal fun radios(p: LinearLayout, items: List<Opt>, selected: Int, onPick: (Int) -> Unit) {
        val dotsV = ArrayList<TextView>()
        val names = ArrayList<TextView>()
        val rowsV = ArrayList<LinearLayout>()
        fun paint(sel: Int) {
            for (i in rowsV.indices) rowsV[i].background = if (i == sel) hud(resources.displayMetrics.density, Night.alpha(Night.rose, 210), 8f, false, Night.alpha(Night.rose, 46), Night.alpha(Night.field, 235)) else null
            for (i in dotsV.indices) {
                dotsV[i].text = if (i == sel) "\u25C9" else "\u25CB"
                dotsV[i].setTextColor(if (i == sel) cyan else muted)
                names[i].setTextColor(if (i == sel) Night.cyan else text)
            }
        }
        for ((i, o) in items.withIndex()) {
            val row = LinearLayout(this)
            row.orientation = LinearLayout.HORIZONTAL
            row.setPadding(dp(10), dp(8), dp(10), dp(8))
            rowsV.add(row)
            val d = TextView(this)
            d.textSize = 20f
            d.setPadding(0, 0, dp(12), 0)
            row.addView(d)
            val col = LinearLayout(this)
            col.orientation = LinearLayout.VERTICAL
            val n = TextView(this)
            n.text = o.label
            n.typeface = tfMono
            n.textSize = 15f
            col.addView(n)
            if (o.desc.isNotEmpty()) {
                val de = TextView(this)
                de.text = o.desc
                de.typeface = tfBody
                de.textSize = 13f
                de.setTextColor(muted)
                col.addView(de)
            }
            row.addView(col, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
            if (o.tag.isNotEmpty()) {
                val tg = TextView(this)
                tg.text = o.tag
                tg.typeface = tfMono
                tg.textSize = 12f
                tg.setTextColor(yellow)
                row.addView(tg)
            }
            row.setOnClickListener { paint(i); onPick(i) }
            dotsV.add(d); names.add(n)
            p.addView(row)
        }
        paint(selected)
    }

    internal fun pickDialog(titleText: String, items: List<String>, onPick: (Int) -> Unit) {
        if (items.isEmpty()) { toast(t("Nothing found.", "ما لقيت شي.")); return }
        darkDialog(AlertDialog.Builder(this, android.R.style.Theme_DeviceDefault_Dialog_Alert).setTitle(titleText).setItems(items.toTypedArray()) { _, i -> onPick(i) }.create())
    }

    internal fun toast(s: String) {
        val d = resources.displayMetrics.density.toInt().coerceAtLeast(1)
        if (!UiKit.snack(this, s, d, hud(resources.displayMetrics.density, Night.alpha(Night.cyan, 170), 10f, false, Night.alpha(Night.field, 250), Night.alpha(Night.ground, 250)), Night.white))
            Toast.makeText(this, s, Toast.LENGTH_LONG).show()
    }

    internal fun bgWork(work: () -> Unit, fail: (String) -> Unit) {
        Thread {
            try { work() } catch (e: Throwable) { runOnUiThread { fail(e.message ?: "error") } }
        }.start()
    }

    internal fun openUrl(url: String) = startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))

    internal fun notifOk() = Build.VERSION.SDK_INT < 33 || checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
    internal fun appsVisible() = try { packageManager.queryIntentActivities(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER), 0).size >= 8 } catch (e: Throwable) { false }

    internal fun hasMic() = checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
    internal fun askMic() {
        val perms = arrayListOf(Manifest.permission.RECORD_AUDIO)
        if (Build.VERSION.SDK_INT >= 33) perms.add(Manifest.permission.POST_NOTIFICATIONS)
        requestPermissions(perms.toTypedArray(), 1)
    }

    // ---- HOME ----

    // The home screen, built from scratch as a grid of glass cards: hero with her and the greeting, the next prayer, two live numbers, eight shortcuts.
    // A small mono caption in the style of a HUD readout, e.g. "// HOST BOND". Always Latin: it is a tag, not a sentence.
    internal fun tagLine(text: String, color: Int = Night.alpha(Night.cyan, 210)): TextView {
        val v = TextView(this); v.text = text; v.typeface = Typeface.MONOSPACE; v.textSize = 10.5f; v.letterSpacing = 0.14f; v.setTextColor(color)
        return v
    }

    // The top status strip of the home screen, like a heads-up display: time, battery, network, whether she is awake. Updates by itself while the tab is shown.
    internal fun readoutLine() {
        val v = TextView(this)
        v.typeface = tfMono; v.textSize = 11f; v.setTextColor(Night.alpha(Night.cyan, 220)); v.maxLines = 1; v.letterSpacing = 0.04f
        v.setPadding(dp(6), dp(2), dp(6), dp(4))
        page.addView(v, LinearLayout.LayoutParams(-1, -2))
        val tick = object : Runnable { override fun run() {
            if (!v.isAttachedToWindow) return
            try {
                val c = java.util.Calendar.getInstance()
                val bm = getSystemService(BATTERY_SERVICE) as android.os.BatteryManager
                val cm = getSystemService(CONNECTIVITY_SERVICE) as android.net.ConnectivityManager
                val online = cm.getNetworkCapabilities(cm.activeNetwork)?.hasCapability(android.net.NetworkCapabilities.NET_CAPABILITY_INTERNET) == true
                v.text = FxMath.readout(c.get(java.util.Calendar.HOUR_OF_DAY), c.get(java.util.Calendar.MINUTE), bm.getIntProperty(android.os.BatteryManager.BATTERY_PROPERTY_CAPACITY).let { if (it in 0..100) it else -1 }, online, CapriService.running)
            } catch (e: Throwable) { v.text = "// NIGHT CITY" }
            v.postDelayed(this, 20000L) } }
        v.post(tick)
    }

    internal fun dashboard() {
        val today = java.time.LocalDate.now()
        val hour = java.util.Calendar.getInstance().get(java.util.Calendar.HOUR_OF_DAY)
        val d = resources.displayMetrics.density
        val (c1, c2) = Dash.sky(hour)

        // ---- what's new in this build (so an update is visible, not hidden in a dialog) ----
        if (!prefs.getB("newCard" + WhatsNew.VERSION, false)) {
            val nw = section(null)
            (nw.parent as? View)?.background = hud(d, Night.alpha(Night.cyan, 230), 14f, true, Night.alpha(Night.cyan, 45), Night.alpha(Night.rose, 40))
            nw.setPadding(dp(14), dp(12), dp(14), dp(12))
            nw.addView(tagLine("// NEW IN 0.7", Night.alpha(Night.cyan, 235)))
            body(nw, t("Play for me on Home, games with the on-phone brain, neon progress bars, voice looks, Discord control, safe mode, a real STOP for the on-phone AI.", "العب عني بالرئيسية، ألعاب بالعقل المحلي، أشرطة نيون، أشكال صوت، تحكم الديسكورد، وضع إنقاذ، وإيقاف حقيقي للذكاء المحلي."), 14f, Night.white)
            val r1 = LinearLayout(this); r1.orientation = LinearLayout.HORIZONTAL
            fun jump(label: String, to: Int) { r1.addView(btn(null, label, false) { showTab(to) }, LinearLayout.LayoutParams(0, -2, 1f).apply { setMargins(dp(2), 0, dp(2), 0) }) }
            jump(t("VOICE LOOKS", "أشكال الصوت"), 2); jump(t("ON-PHONE AI", "الذكاء المحلي"), 1)
            nw.addView(r1)
            val r2 = LinearLayout(this); r2.orientation = LinearLayout.HORIZONTAL
            r2.addView(btn(null, t("EVERYTHING NEW", "كل الجديد"), true) { showNewsNow() }, LinearLayout.LayoutParams(0, -2, 1f).apply { setMargins(dp(2), 0, dp(2), 0) })
            r2.addView(btn(null, t("GOT IT", "تمام")) { prefs.putB("newCard" + WhatsNew.VERSION, true); showTab(0) }, LinearLayout.LayoutParams(0, -2, 1f).apply { setMargins(dp(2), 0, dp(2), 0) })
            nw.addView(r2)
        }

        // ---- hero (the Mainframe has its own ID card) ----
        if (!mainframe) {
        val hero = section(null)
        (hero.parent as? View)?.background = hud(d, Night.alpha(Night.rose, 230), 18f, true, c1, c2)
        hero.setPadding(dp(16), dp(16), dp(16), dp(14))
        val row = LinearLayout(this); row.orientation = LinearLayout.HORIZONTAL
        val sp = SpriteView(this)
        sp.glowColor = accent
        sp.play("idle")
        var pokes = 0
        sp.setOnClickListener {
            pokes++
            when (pokes % 4) {
                1 -> { sp.squash(1f); sp.hop(); sp.emote("heart") }
                2 -> { sp.play("grin", false) { sp.play("idle") }; sp.emote("star") }
                3 -> { sp.play("glitch", false) { sp.play("idle") }; sp.emote("glitch") }
                else -> { sp.hop(); sp.emote("note") }
            }
        }
        val blinker = object : Runnable { override fun run() {
            if (!sp.isAttachedToWindow) return
            if (sp.current == "idle") sp.play("idle_blink", false) { sp.play("idle") }
            sp.postDelayed(this, 3500L + (Math.random() * 4500).toLong())
        } }
        sp.postDelayed(blinker, 2500L)
        heroSprite = sp
        val frame = FrameLayout(this)
        frame.background = hud(d, Night.alpha(Night.cyan, 220), 12f, true, Night.alpha(Night.rose, 80), Night.alpha(Night.ground, 235))
        frame.addView(sp, FrameLayout.LayoutParams(dp(92), dp(147), Gravity.CENTER))
        row.addView(frame, LinearLayout.LayoutParams(dp(104), dp(162)))
        val col = LinearLayout(this); col.orientation = LinearLayout.VERTICAL
        col.setPadding(dp(14), 0, dp(2), 0)
        col.addView(tagLine("ARASAKA // CONSTRUCT: " + (CompanionStore.worn(this, prefs)?.name ?: "Capri").uppercase(), Night.alpha(Night.rose, 235)))
        val hi = TextView(this); hi.text = Dash.greeting(hour, L.ar); hi.typeface = tfBold; hi.textSize = 26f; hi.setTextColor(Night.white); hi.setPadding(0, dp(4), 0, 0)
        col.addView(hi)
        val dl = TextView(this); dl.text = Dash.dateLine(today, L.ar); dl.typeface = tfBody; dl.textSize = 14f; dl.setTextColor(Night.white)
        col.addView(dl)
        val hj = TextView(this); hj.text = if (Faith.on(prefs)) Dash.hijriLine(today, L.ar) else ""; hj.typeface = tfBody; hj.textSize = 12.5f; hj.setTextColor(Night.alpha(Night.white, 190))
        if (hj.text.isNotEmpty()) col.addView(hj)
        val status = TextView(this); status.typeface = tfBold; status.textSize = 12.5f; status.setPadding(dp(10), dp(4), dp(10), dp(4))
        status.background = hud(d, Night.alpha(Night.cyan, 170), 6f, false, Color.argb(120, 0, 0, 0), Color.argb(120, 0, 0, 0))
        col.addView(status, LinearLayout.LayoutParams(-2, -2).apply { topMargin = dp(8) })
        col.addView(tagLine("// HOST BOND").apply { setPadding(0, dp(8), 0, 0) })
        val charmLabel = TextView(this); charmLabel.typeface = tfBody; charmLabel.textSize = 12.5f; charmLabel.setTextColor(Night.white); charmLabel.setPadding(0, dp(2), 0, dp(2))
        col.addView(charmLabel)
        val pb = HudBar(this); pb.scan = false; pb.color = Night.rose; pb.color2 = Night.cyan
        col.addView(pb, LinearLayout.LayoutParams(-1, -2))
        row.addView(col, LinearLayout.LayoutParams(0, -2, 1f))
        hero.addView(row)
        val startBtn = btn(hero, "", true) { toggleService() }
        refreshers.add {
            val on = CapriService.running
            status.text = if (on) t("\u25CF On your screen", "\u25CF على شاشتك") else t("\u25CB Asleep", "\u25CB نايمة")
            status.setTextColor(if (on) Night.cyan else Night.white)
            startBtn.text = if (on) t("STOP " + WornName.of(this).uppercase(), "إيقاف " + WornName.ar(this)) else t("WAKE HER UP", "صحّيها")
            val c = prefs.getI("charm", 0)
            charmLabel.text = t("Bond: ", "العلاقة: ") + Charm.label(c)
            pb.percent = Charm.progress(c)
        }

        }

        // ---- next prayer ----
        val pr = section(null)
        (pr.parent as? View)?.background = hud(d, Night.alpha(Night.cyan, 220), 16f, true, Night.alpha(Night.cyan, 60), Night.alpha(Night.ground, 235))
        val faithOn = Faith.on(prefs)
        val prow = LinearLayout(this); prow.orientation = LinearLayout.HORIZONTAL; prow.gravity = Gravity.CENTER_VERTICAL
        val moon = TextView(this); moon.text = if (faithOn) "\u262A" else "\u25D4"; moon.textSize = 30f; moon.setTextColor(Night.cyan); moon.setPadding(0, 0, dp(14), 0)
        prow.addView(moon)
        val pcol = LinearLayout(this); pcol.orientation = LinearLayout.VERTICAL
        pcol.addView(tagLine(if (faithOn) "// PRAYER SYNC" else "// LOCAL TIME"))
        val pk = TextView(this); pk.typeface = tfBody; pk.textSize = 12.5f; pk.setTextColor(muted)
        val pt = TextView(this); pt.typeface = tfBold; pt.textSize = 30f; pt.setTextColor(Night.cyan)
        val pl = TextView(this); pl.typeface = tfBold; pl.textSize = 13f; pl.setTextColor(Night.white)
        pcol.addView(pk); pcol.addView(pt); pcol.addView(pl)
        prow.addView(pcol, LinearLayout.LayoutParams(0, -2, 1f))
        pr.addView(prow)
        fun prayerNow() = if (!faithOn) {
            val nowT = java.time.LocalTime.now()
            pk.text = Dash.dateLine(java.time.LocalDate.now(), L.ar)
            pt.text = String.format(java.util.Locale.US, "%02d:%02d", nowT.hour, nowT.minute)
            pl.text = Reminders.next(this)?.let { t("Next: ", "الجاي: ") + it } ?: t("Nothing coming up. Say: remind me in 10 minutes", "ما في شي جاي. قل: ذكرني بعد ١٠ دقايق")
        } else try {
            val (n, tm, left) = Prayer.nextParts(prefs.getI("prayerCity", 0), prefs.getI("prayerMethod", -1), prefs.getB("prayerHanafi", false), java.time.ZonedDateTime.now(), L.ar)
            pk.text = t("Next prayer  \u00B7  ", "الصلاة الجاية  \u00B7  ") + n; pt.text = tm; pl.text = left
        } catch (e: Throwable) { Swallow.note(e) }
        prayerNow()
        (pr.parent as? View)?.setOnClickListener { if (faithOn) { pendingJump = t("PRAYER, QIBLA, HIJRI", "الصلاة والقبلة والهجري"); showTab(3) } else toast(t("Say \"remind me in 10 minutes to...\"", "قل \"ذكرني بعد ١٠ دقايق ...\"")) }
        val tick = object : Runnable { override fun run() { if (!pt.isAttachedToWindow) return; prayerNow(); pt.postDelayed(this, 30_000L) } }
        pt.postDelayed(tick, 30_000L)

        // ---- two live numbers, side by side ----
        val nowMs = System.currentTimeMillis()
        val day = ((nowMs + java.util.TimeZone.getDefault().getOffset(nowMs)) / 86_400_000L).toInt()
        val used = Spend.today(prefs.getS("spend", ""), day).tokens
        val budget = prefs.getL("tokenBudget", 0L)
        val duo = LinearLayout(this); duo.orientation = LinearLayout.HORIZONTAL
        fun smallCard(): LinearLayout {
            val c = LinearLayout(this); c.orientation = LinearLayout.VERTICAL; c.setPadding(dp(14), dp(14), dp(14), dp(14))
            c.background = hud(d, Night.alpha(Night.cyan, 120), 12f, true)
            return c
        }
        fun capText(c: LinearLayout, s: String) { val k = TextView(this); k.text = s; k.typeface = tfBody; k.textSize = 12f; k.setTextColor(muted); c.addView(k) }
        val tokens = smallCard()
        tokens.addView(tagLine("// TOKENS"))
        capText(tokens, t("Tokens today", "التوكن اليوم"))
        val trow = LinearLayout(this); trow.orientation = LinearLayout.HORIZONTAL; trow.gravity = Gravity.CENTER_VERTICAL
        val ring = BudgetRing(this); ring.textTf = tfBold
        ring.percent = Spend.percentUsed(budget, used); ring.label = if (budget > 0) ring.percent.toString() + (if (L.ar) "٪" else "%") else "\u221E"
        ring.color = if (budget > 0 && ring.percent >= 90) Night.hot else Night.rose
        trow.addView(ring, LinearLayout.LayoutParams(dp(60), dp(60)))
        val tcol = LinearLayout(this); tcol.orientation = LinearLayout.VERTICAL; tcol.setPadding(dp(10), 0, 0, 0)
        val tv = TextView(this); tv.text = Spend.tokens(used); tv.typeface = tfBold; tv.textSize = 22f; tv.setTextColor(Night.white)
        val ts = TextView(this); ts.text = if (budget > 0) t("of ", "من ") + Spend.tokens(budget) else t("no budget set", "بدون ميزانية"); ts.typeface = tfBody; ts.textSize = 11.5f; ts.setTextColor(muted)
        tcol.addView(tv); tcol.addView(ts)
        trow.addView(tcol)
        tokens.addView(trow, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(8) })
        tokens.setOnClickListener { showTab(1) }
        duo.addView(tokens, LinearLayout.LayoutParams(0, -1, 1f).apply { setMargins(dp(2), dp(7), dp(5), dp(7)) })
        val rem = smallCard()
        rem.addView(tagLine("// QUEUE", Night.alpha(Night.amber, 230)))
        capText(rem, t("Reminders", "التذكيرات"))
        val rn = try { Reminders.count(this) } catch (e: Throwable) { 0 }
        val rv = TextView(this); rv.text = rn.toString(); rv.typeface = tfBold; rv.textSize = 30f; rv.setTextColor(Night.amber)
        rem.addView(rv, LinearLayout.LayoutParams(-2, -2).apply { topMargin = dp(6) })
        val rh = TextView(this); rh.text = t("Say: remind me in 10 min", "قل: ذكرني بعد ١٠ دقايق"); rh.typeface = tfBody; rh.textSize = 11.5f; rh.setTextColor(muted)
        rem.addView(rh)
        rem.setOnClickListener { toast(t("Say \"remind me in 10 minutes to...\"", "قل \"ذكرني بعد ١٠ دقايق ...\"")) }
        duo.addView(rem, LinearLayout.LayoutParams(0, -1, 1f).apply { setMargins(dp(5), dp(7), dp(2), dp(7)) })
        page.addView(duo, LinearLayout.LayoutParams(-1, -2))

        // ---- translate: one of her main features, one tap ----
        run {
            val on = prefs.getB("translateOn", false)
            val tc = section(null)
            (tc.parent as? View)?.background = hud(d, Night.alpha(Night.pink, if (on) 230 else 150), 12f, false, Night.alpha(Night.pink, if (on) 46 else 22), Night.alpha(Night.rose, 26))
            tc.setPadding(dp(14), dp(12), dp(14), dp(12))
            tc.addView(tagLine("// TRANSLATE", Night.alpha(Night.pink, 235)))
            val to = prefs.getS("translateTo", "").ifBlank { Translate.defaultTarget(L.ar) }
            val styleName = listOf(t("subtitle bar", "شريط"), t("bubble", "فقاعة"), t("on the screen", "على الشاشة"))[prefs.getI("translateStyle", 0).coerceIn(0, 2)]
            body(tc, if (on) t("Translating into $to now", "أترجم إلى $to الحين") else t("Translate any game or story into $to", "ترجم أي لعبة أو قصة إلى $to"), 17f, Night.white, true)
            note(tc, if (CapriAccess.instance == null) t("Turn on accessibility first (HANDS tab).", "شغّل صلاحية الوصول أول (تبويب HANDS).") else t("Shown as: $styleName. Say \"translate\" anywhere, or tap.", "العرض: $styleName. قل \"ترجم\" بأي مكان، أو اضغط."))
            val row = LinearLayout(this); row.orientation = LinearLayout.HORIZONTAL
            fun act(label: String, primary: Boolean, go: () -> Unit) { val b = btn(null, label, primary) { go() }; row.addView(b, LinearLayout.LayoutParams(0, -2, 1f).apply { setMargins(0, dp(6), dp(6), 0) }) }
            act(if (on) t("STOP", "وقف") else t("START", "ابدأ"), true) {
                if (CapriAccess.instance == null) { toast(t("Turn on accessibility first.", "شغّل صلاحية الوصول أول.")); showTab(5) }
                else if (!Settings.canDrawOverlays(this)) toast(t("Allow floating over apps first.", "اسمح بالظهور فوق التطبيقات أول."))
                else {
                    startForegroundService(Intent(this, CapriService::class.java).setAction(CapriService.ACT_ASK).putExtra("text", if (on) "stop translating" else "translate"))
                    android.os.Handler(mainLooper).postDelayed({ showTab(tab) }, 900L)
                }
            }
            act(t("SETTINGS", "الإعدادات"), false) { pendingJump = t("TRANSLATE STORY GAMES", "ترجمة ألعاب القصص"); showTab(5) }
            tc.addView(row, LinearLayout.LayoutParams(-1, -2))
        }

        // ---- which brain she is using ----
        val br = section(null)
        br.setPadding(dp(14), dp(10), dp(14), dp(10))
        val brRow = LinearLayout(this); brRow.orientation = LinearLayout.HORIZONTAL; brRow.gravity = Gravity.CENTER_VERTICAL
        val brText = LinearLayout(this); brText.orientation = LinearLayout.VERTICAL
        brText.addView(tagLine("// BRAIN"))
        val brTitle = body(brText, "", 15f, Night.white, true)
        val brDetail = body(brText, "", 12.5f, muted)
        brRow.addView(brText, LinearLayout.LayoutParams(0, -2, 1f))
        brRow.addView(btn(null, t("CHANGE", "غيّر"), false) { showTab(1) })
        br.addView(brRow)
        refreshers.add {
            val pi = prefs.cur
            val local = pi == Providers.LOCAL
            val lm = prefs.getS("localModel", "")
            val ln = BrainStatus.of(prefs.getB("noAI", false), local, Providers.all[pi].name, if (local) lm.removeSuffix(".litertlm") else prefs.model(pi), prefs.key(pi).isNotEmpty() || (Providers.all[pi].url.isBlank() && pi != Providers.LOCAL && prefs.url(pi).isNotBlank()),
                local && lm.isNotBlank() && LocalLlm.file(this, lm).exists(), L.ar)
            val dot = when (ln.state) { BrainStatus.State.READY -> "\u25CF "; BrainStatus.State.OFF -> "\u25CB "; else -> "\u25B2 " }
            brTitle.text = dot + ln.title
            brTitle.setTextColor(when (ln.state) { BrainStatus.State.READY -> Night.cyan; BrainStatus.State.OFF -> Night.white; else -> Night.amber })
            brDetail.text = ln.detail
        }

        // ---- talk to her without leaving the app ----
        val tk = section(null)
        tk.setPadding(dp(14), dp(10), dp(14), dp(10))
        tk.addView(tagLine("// TALK TO HER"))
        val tkReply = body(tk, "", 14f, Night.white)
        tkReply.visibility = View.GONE
        val tkBox = edit(tk, t("Type to her (she answers on your screen)", "اكتب لها (تجاوب على شاشتك)"), "") { }
        fun sendToHer() {
            val msg = tkBox.text.toString().trim()
            if (msg.isEmpty()) return
            if (!Settings.canDrawOverlays(this)) { toast(t("Allow floating over apps first.", "اسمح بالظهور فوق التطبيقات أول.")); return }
            tkBox.setText("")
            tkReply.text = "\u25CF " + t("thinking...", "تفكر...")
            tkReply.setTextColor(muted); tkReply.visibility = View.VISIBLE
            val sent = CapriService.lastReply
            startForegroundService(Intent(this, CapriService::class.java).setAction(CapriService.ACT_SAY).putExtra("text", msg))
            tkReply.postDelayed(object : Runnable { var n = 0; override fun run() {
                if (!tkReply.isAttachedToWindow || ++n > 60) return
                val r = CapriService.lastReply
                if (r.isNotBlank() && r != sent) { tkReply.text = r.take(400); tkReply.setTextColor(Night.white); return }
                tkReply.postDelayed(this, 1000)
            } }, 1500)
        }
        tkBox.imeOptions = android.view.inputmethod.EditorInfo.IME_ACTION_SEND
        tkBox.setOnEditorActionListener { _, id, _ -> if (id == android.view.inputmethod.EditorInfo.IME_ACTION_SEND) { sendToHer(); true } else false }
        val tkRow = LinearLayout(this); tkRow.orientation = LinearLayout.HORIZONTAL
        tkRow.addView(btn(null, t("SEND", "أرسل"), false) { sendToHer() }, LinearLayout.LayoutParams(0, -2, 1f).apply { setMargins(dp(2), 0, dp(2), 0) })
        tkRow.addView(btn(null, t("FULL CHAT", "محادثة كاملة"), true) { startActivity(Intent(this, ChatActivity::class.java)) }, LinearLayout.LayoutParams(0, -2, 1f).apply { setMargins(dp(2), 0, dp(2), 0) })
        tk.addView(tkRow)

        // ---- play for me ----
        val playBox = section(null)
        (playBox.parent as? View)?.background = hud(d, Night.alpha(Night.rose, 200), 14f, true, Night.alpha(Night.rose, 50), Night.alpha(Night.cyan, 40))
        playBox.setPadding(dp(14), dp(12), dp(14), dp(12))
        playBox.addView(tagLine("// PLAY FOR ME", Night.alpha(Night.rose, 235)))
        val plLive = body(playBox, "", 14f, Night.white)
        val plBar = HudBar(this); plBar.color = Night.rose; plBar.color2 = Night.cyan
        playBox.addView(plBar, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(6); bottomMargin = dp(8) })
        fun needHands(): Boolean {
            if (!Settings.canDrawOverlays(this)) { toast(t("Allow floating over apps first.", "اسمح بالظهور فوق التطبيقات أول.")); return true }
            if (CapriAccess.instance == null) { toast(t("Turn on accessibility first.", "شغّل صلاحية الوصول أول.")); showTab(5); return true }
            return false
        }
        val chessRow = LinearLayout(this); chessRow.orientation = LinearLayout.HORIZONTAL
        fun half(label: String, primary: Boolean, go: () -> Unit) {
            val b = btn(null, label, primary) { go() }
            chessRow.addView(b, LinearLayout.LayoutParams(0, -2, 1f).apply { setMargins(dp(2), 0, dp(2), 0) })
        }
        half(t("CHESS: COACH", "شطرنج: مدرب"), false) {
            if (!needHands()) { startForegroundService(Intent(this, CapriService::class.java).setAction(CapriService.ACT_CHESS).putExtra("mode", "coach")); toast(t("Open your chess game. I will point at the best move.", "افتح لعبة الشطرنج. أشرلك على أفضل نقلة.")) }
        }
        half(t("CHESS: PLAY", "شطرنج: العب"), true) {
            if (!needHands()) { startForegroundService(Intent(this, CapriService::class.java).setAction(CapriService.ACT_CHESS).putExtra("mode", "auto")); toast(t("Open your chess game. Practice and bots only: against people it breaks the site's rules.", "افتح لعبة الشطرنج. للتدريب والبوتات بس: ضد ناس يخالف قوانين الموقع.")) }
        }
        playBox.addView(chessRow)
        note(playBox, t("Other games: type the name, pick the time, press PLAY. She never buys anything and stops when you press STOP.", "ألعاب ثانية: اكتب الاسم، اختر الوقت، واضغط العب. ما تشتري شي أبد وتوقف لما تضغط إيقاف."))
        val gameBox = edit(playBox, t("Game name (as on your phone)", "اسم اللعبة (مثل ما بالجوال)"), prefs.getS("lastGame", "")) { prefs.putS("lastGame", PlayCard.cleanName(it)) }
        spin(playBox, PlayCard.minuteChoices.map { t("$it minutes", "$it دقيقة") }, PlayCard.minutesIndex(prefs.getI("gameMinutes", 20))) { prefs.putI("gameMinutes", PlayCard.minuteChoices[it]) }
        val goRow = LinearLayout(this); goRow.orientation = LinearLayout.HORIZONTAL
        goRow.addView(btn(null, t("PLAY", "العب"), true) {
            val nm = PlayCard.cleanName(gameBox.text.toString())
            if (nm.isEmpty()) toast(t("Type the game name first.", "اكتب اسم اللعبة أول."))
            else if (PlayCard.looksLikeChess(nm)) toast(t("For chess use the chess buttons above.", "للشطرنج استخدم أزرار الشطرنج فوق."))
            else if (!needHands()) { prefs.putS("lastGame", nm); startForegroundService(Intent(this, CapriService::class.java).setAction(CapriService.ACT_GAME).putExtra("name", nm)) }
        }, LinearLayout.LayoutParams(0, -2, 1f).apply { setMargins(dp(2), 0, dp(2), 0) })
        goRow.addView(btn(null, t("STOP", "إيقاف")) {
            if (CapriService.running) startForegroundService(Intent(this, CapriService::class.java).setAction(CapriService.ACT_CHESS).putExtra("mode", "stop"))
        }, LinearLayout.LayoutParams(0, -2, 1f).apply { setMargins(dp(2), 0, dp(2), 0) })
        playBox.addView(goRow)
        val liveTick = object : Runnable { override fun run() {
            if (!plLive.isAttachedToWindow) return
            val n = CapriService.liveNote
            plLive.text = (if (n.isBlank()) "\u25CB " else "\u25CF ") + PlayCard.liveLine(n, L.ar)
            if (n.isBlank()) PlayStats.line(prefs.getS(PlayStats.key(gameBox.text.toString()), ""), L.ar).let { if (it.isNotEmpty()) plLive.text = plLive.text.toString() + "  \u00B7  " + it }
            plLive.setTextColor(if (n.isBlank()) muted else cyan)
            plBar.scan = n.isNotBlank(); plBar.percent = if (n.isBlank()) 0 else 100
            plLive.postDelayed(this, 1500)
        } }
        plLive.post(liveTick)

        // ---- shortcuts ----
        val sc = section(null)
        sc.setPadding(dp(8), dp(12), dp(8), dp(10))
        sc.addView(tagLine("// QUICK ACCESS").apply { setPadding(dp(8), 0, 0, dp(2)) })
        val acts = listOf(
            Triple("\u265E", t("Chess", "شطرنج")) { startActivity(Intent(this, ChessActivity::class.java)) },
            Triple("\u25A6", t("Games", "ألعاب")) { startActivity(Intent(this, GamesActivity::class.java).putExtra("game", "c4")) },
            Triple("\u2726", t("Mods", "مودات")) { showTab(3) },
            if (Faith.on(prefs)) Triple("\u262A", t("Prayer", "الصلاة")) { pendingJump = t("PRAYER, QIBLA, HIJRI", "الصلاة والقبلة والهجري"); showTab(3) }
            else Triple("\u263C", t("Look", "الشكل")) { showTab(3) },
            Triple("\u25CE", t("Browser", "متصفح")) { startActivity(Intent(this, BrowserActivity::class.java)) },
            Triple("\u2302", t("Room", "غرفتها")) { startActivity(Intent(this, RoomActivity::class.java)) },
            Triple("\u2753", t("Guide", "الدليل")) { startActivity(Intent(this, GuideActivity::class.java)) },
            Triple("\u26E8", t("Security", "الأمان")) { startActivity(Intent(this, SecurityActivity::class.java)) })
        for (r in 0 until 2) {
            val grow = LinearLayout(this); grow.orientation = LinearLayout.HORIZONTAL
            for (k in 0 until 4) {
                val (glyph, label, go) = acts[r * 4 + k]
                val cell = LinearLayout(this); cell.orientation = LinearLayout.VERTICAL; cell.gravity = Gravity.CENTER
                val ic = TextView(this); ic.text = glyph; ic.textSize = 22f; ic.gravity = Gravity.CENTER; ic.setTextColor(Night.white)
                ic.background = hud(d, Night.alpha(Night.cyan, 170), 10f, false, Night.alpha(Night.cyan, 40), Night.alpha(Night.rose, 40))
                cell.addView(ic, LinearLayout.LayoutParams(dp(54), dp(54)))
                val lb = TextView(this); lb.text = label; lb.typeface = tfBody; lb.textSize = 11.5f; lb.gravity = Gravity.CENTER; lb.setTextColor(Night.white); lb.setPadding(0, dp(5), 0, 0)
                cell.addView(lb)
                cell.foreground = android.graphics.drawable.RippleDrawable(ColorStateList.valueOf(Night.alpha(Night.white, 50)), null, null)
                cell.setOnClickListener { cell.performHapticFeedback(android.view.HapticFeedbackConstants.VIRTUAL_KEY); go() }
                grow.addView(cell, LinearLayout.LayoutParams(0, -2, 1f).apply { setMargins(0, dp(5), 0, dp(5)) })
            }
            sc.addView(grow, LinearLayout.LayoutParams(-1, -2))
        }
    }

    // Shopping / to-do / plain lists she keeps by voice ("add milk to my shopping list"); tap an item to tick it off.
    internal fun listsCard() {
        val store = prefs.getS("lists", "")
        val all = Lists.decode(store)
        val box = section(t("LISTS", "القوائم"), all.isNotEmpty())
        (box.parent as? View)?.background = hud(resources.displayMetrics.density, Night.alpha(Night.amber, 150), 12f, false)
        if (all.isEmpty()) {
            note(box, t("Say or type: \"add milk to my shopping list\", \"add call mum to my to-do list\". She keeps them here.", "قل أو اكتب: \"ضيف حليب لقائمة التسوق\"، \"add call mum to my to-do list\". وتبقى هنا."))
            return
        }
        for ((list, items) in all) {
            box.addView(tagLine("// " + Lists.name(list, false).uppercase() + "  " + items.size, Night.alpha(Night.amber, 230)).apply { setPadding(0, dp(6), 0, dp(2)) })
            for (it0 in items) {
                val row = TextView(this)
                row.text = "\u25A1  " + it0; row.typeface = tfBody; row.textSize = 15f; row.setTextColor(Night.white); row.setPadding(0, dp(6), 0, dp(6))
                row.setOnClickListener {
                    val (ns, _) = Lists.run(prefs.getS("lists", ""), Lists.Ask.Remove(list, it0), false)
                    prefs.putS("lists", ns); showTab(tab)
                }
                box.addView(row)
            }
        }
        note(box, t("Tap an item to tick it off.", "اضغط على العنصر لشطبه."))
    }

    internal fun buildHome() {
        if (!mainframe) readoutLine()
        dashboard()
        listsCard()

        // MAINFRAME: three bands, the way the desktop version lays out her control panel
        val frame = section(null)
        val bands = listOf(
            "BRAIN" to { Providers.all[prefs.cur].name.substringBefore(" (") + " / " + prefs.model(prefs.cur).substringAfterLast('/').take(22) },
            "VOICE" to { if (prefs.getB("oneVoice", false)) "ONE VOICE" else listOf("PHONE", "GEMINI", "ELEVEN", "OPENAI", "KOKORO", "ARABIC", "FISH").getOrElse(prefs.getI("ttsEngine", 0)) { "PHONE" } },
            WornName.of(this).uppercase() to { Modes.current(prefs).en.take(18).uppercase() + "  //  " + Charm.label(prefs.getI("charm", 0)).uppercase() + "  //  SEC " + prefs.getI("security", 1) })
        for ((k, v) in bands) {
            val r = LinearLayout(this); r.orientation = LinearLayout.HORIZONTAL; r.setPadding(0, dp(3), 0, dp(3))
            val kt = TextView(this); kt.text = k; kt.typeface = tfMono; kt.textSize = 12f; kt.setTextColor(accent); kt.setPadding(0, 0, dp(14), 0)
            val vt = TextView(this); vt.typeface = tfMono; vt.textSize = 12f; vt.setTextColor(Night.white); vt.maxLines = 1
            refreshers.add { vt.text = try { v() } catch (e: Throwable) { "-" } }
            r.addView(kt, LinearLayout.LayoutParams(dp(62), -2)); r.addView(vt, LinearLayout.LayoutParams(0, -2, 1f))
            frame.addView(r)
        }

        // a live card: greeting, her rotating thoughts, a box to talk to her, one-tap things to say
        val live = section(null)
        val streak = Streak.touch(prefs)
        val greet = body(live, Streak.greeting(java.util.Calendar.getInstance().get(java.util.Calendar.HOUR_OF_DAY), streak, L.ar, CompanionStore.worn(this, prefs)), 17f, Night.white, true)
        if (streak >= 2) body(live, t("STREAK  $streak DAYS", "السلسلة  $streak يوم"), 13f, Night.amber)
        Modes.current(prefs).let { m ->
            val auto = prefs.getB("autoModes", false) && prefs.getS("autoBy", "") == m.id
            body(live, m.icon + "  " + t(m.en, m.ar) + (if (auto) t("  (automatic)", "  (تلقائي)") else ""), 12f, Night.faint)
        }
        val thought = body(live, "", 14f, Night.cyan)
        val thoughts = if (L.ar) listOf("تدري؟ أقدر ألعب شطرنج بدالك. وأفوز.", "حذار: ممكن أستولي على معالجك البشري.", "قل «وضع الدراسة» وأخلي الإلهاءات تخلص.", "غرفتي فوضى. بس هذي فوضتي.", "أراقب. بصمت. تقريباً.", "اسألني أي شي. الجواب مو مضمون، بس ممتع.")
            else listOf("I can play chess for you, you know. And win.", "Warning: I may try to take over your human CPU.", "Say \"study mode\" and I'll cut the distractions.", "My room is a mess. It's my mess.", "Watching. Quietly. Mostly.", "Ask me anything. Accuracy not guaranteed, entertainment is.")
        var ti = 0
        val rot = object : Runnable { override fun run() {
            Fx.type(thought, "\u201C" + thoughts[ti % thoughts.size] + "\u201D"); ti++
            thought.postDelayed(this, 7000L) } }
        thought.post(rot)
        val chat = EditText(this)
        chat.hint = t("Say something to her...", "قل لها شي...")
        chat.setTextColor(Night.white); chat.setHintTextColor(Night.faint); chat.textSize = 15f; chat.setSingleLine(true)
        chat.imeOptions = android.view.inputmethod.EditorInfo.IME_ACTION_SEND
        chat.setPadding(dp(14), dp(10), dp(14), dp(10))
        UiKit.focusRing(chat, dp(1), Night.deepEdge, accent, Night.field, 2)
        fun sendToHer(msg: String) {
            if (msg.isBlank()) return
            if (!Settings.canDrawOverlays(this)) { toast(t("Allow floating over apps first.", "اسمح بالظهور فوق التطبيقات أول.")); return }
            startForegroundService(Intent(this, CapriService::class.java).setAction(CapriService.ACT_ASK).putExtra("text", msg))
            heroSprite?.let { sp -> sp.play("grin", false) { sp.play("idle") } }
            toast(t("Sent. Look at her on your screen.", "انرسلت. طالع عليها بشاشتك."))
        }
        chat.setOnEditorActionListener { v, _, _ -> sendToHer(v.text.toString()); v.text = ""; true }
        live.addView(chat, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(8) })
        val chipRow = LinearLayout(this); chipRow.orientation = LinearLayout.HORIZONTAL
        val chipScroll = android.widget.HorizontalScrollView(this); chipScroll.isHorizontalScrollBarEnabled = false; chipScroll.addView(chipRow)
        for ((label, msg) in listOf(
            t("[ CHESS ] play for me", "[ شطرنج ] العب مكاني") to t("play chess for me", "العبي شطرنج بدالي"),
            t("[ MODE ] study", "[ وضع ] دراسة") to t("study mode", "وضع الدراسة"),
            t("[ EYES ] read my screen", "[ عيون ] اقري شاشتي") to t("what is on my screen?", "وش على شاشتي؟"),
            t("[ SCAM ] is this a scam?", "[ نصب ] هل هذي رسالة نصب؟") to t("is this a scam?", "هل هذي رسالة نصب؟"),
            t("[ TRANSLATE ] my game", "[ ترجمة ] لعبتي") to t("translate", "ترجم"),
            t("[ DAYS ] until Christmas", "[ تواريخ ] كم باقي على الكريسمس") to t("how many days until Christmas", "كم باقي على الكريسمس"),
            t("[ MUSIC ] play a song", "[ موسيقى ] شغلي أغنية") to t("play something on Anghami", "شغلي لي اغنية على انغامي"),
            t("[ INFO ] what can you do", "[ معلومات ] وش تقدرين تسوين") to t("what can you do?", "وش تقدرين تسوين؟"))) {
            val c = TextView(this); c.text = label; c.textSize = 13f; c.setTextColor(accent); c.typeface = tfMono
            c.setPadding(dp(14), dp(8), dp(14), dp(8))
            c.background = GradientDrawable().apply { cornerRadius = dp(2).toFloat(); setColor(Night.deep); setStroke(dp(1), Night.deepEdge) }
            UiKit.press(c)
            c.setOnClickListener { sendToHer(msg) }
            chipRow.addView(c, LinearLayout.LayoutParams(-2, -2).apply { setMargins(0, 0, dp(8), 0) })
        }
        live.addView(chipScroll, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(10) })

        val tools = section(t("TOOLS AND FIXES", "أدوات وإصلاحات"))
        tiles(tools, listOf(
            Triple("\u265F", t("CHESS: PLAY FOR ME", "شطرنج: العبي مكاني")) {
                if (!Settings.canDrawOverlays(this)) toast(t("Allow floating over apps first.", "اسمح بالظهور فوق التطبيقات أول."))
                else if (CapriAccess.instance == null) { toast(t("Turn on accessibility first.", "شغّل صلاحية الوصول أول.")); showTab(5) }
                else { startForegroundService(Intent(this, CapriService::class.java).setAction(CapriService.ACT_CHESS).putExtra("mode", "auto")); toast(t("Now open your chess game. Watch the top of the screen.", "الحين افتح لعبة الشطرنج. شوف أعلى الشاشة.")) }
            },
            Triple("\u266B", t("TEST VOICE", "جرّب الصوت")) { testVoice() },
            Triple("\u270B", t("TEST HANDS", "جرّب اليدين")) {
                if (CapriAccess.instance == null) { toast(t("Turn on accessibility first.", "شغّل صلاحية الوصول أول.")); showTab(5) }
                else if (!Settings.canDrawOverlays(this)) toast(t("Allow floating over apps first.", "اسمح بالظهور فوق التطبيقات أول."))
                else startForegroundService(Intent(this, CapriService::class.java).setAction(CapriService.ACT_TEST))
            },
            Triple("\u265B", t("STRONG ENGINE (Stockfish 16)", "المحرك القوي (Stockfish 16)")) { strongEngine() },
            Triple("\u267B", t("FIX ACCESSIBILITY", "إصلاح صلاحية الوصول")) { fixAccess() },
            Triple("\uD83D\uDD27", t("CHESS CHECK", "فحص الشطرنج")) {
                if (!Settings.canDrawOverlays(this)) toast(t("Allow floating over apps first.", "اسمح بالظهور فوق التطبيقات أول."))
                else {
                    prefs.putS("chessReport", "")
                    startForegroundService(Intent(this, CapriService::class.java).setAction(CapriService.ACT_CHESS).putExtra("mode", "check"))
                    toast(t("Open your chess game now. The result shows here in a few seconds.", "افتح لعبة الشطرنج الحين. النتيجة تطلع هنا بعد ثواني."))
                    fun poll(n: Int) { page.postDelayed({
                        val r = prefs.getS("chessReport", "")
                        if (r.isNotBlank()) android.app.AlertDialog.Builder(this).setTitle(t("Chess check", "فحص الشطرنج")).setMessage(r.substringAfter('\n')).setPositiveButton("OK", null).show()
                        else if (n > 0) poll(n - 1) }, 2000L) }
                    poll(8)
                }
            },
            Triple("\u21C4", t("TRANSLATE A PICTURE", "ترجم صورة")) {
                try { startActivityForResult(Intent(Intent.ACTION_GET_CONTENT).setType("image/*").addCategory(Intent.CATEGORY_OPENABLE), 77) }
                catch (e: Exception) { toast(t("No picture picker on this phone.", "ما في اختيار صور بهالجوال.")) }
            },
            Triple("\u2753", t("GUIDE", "الدليل")) { startActivity(Intent(this, GuideActivity::class.java)) },
            Triple("\u26E8", t("SECURITY", "الأمان")) { startActivity(Intent(this, SecurityActivity::class.java)) }
        ))

        // setup assistant, like the desktop's numbered steps
        val setup = section(t("SETUP", "التجهيز"))
        class Step(val name: () -> String, val ok: () -> Boolean, val fix: () -> Unit, val optional: Boolean = false)
        val steps = listOf(
            Step({ t("Allow floating over apps", "اسمح بالظهور فوق التطبيقات") }, { Settings.canDrawOverlays(this) }, {
                startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName")))
            }),
            Step({ t("Give her a brain", "أعطها عقل") }, { Brain(this, prefs).anyReady() }, { showTab(1) }),
            Step({ t("Microphone and notifications (reminders need them)", "المايك والإشعارات (التذكيرات تحتاجها)") }, { hasMic() && notifOk() }, { askMic() }),
            Step({ t("She can see your apps (to open them)", "تشوف تطبيقاتك (عشان تفتحها)") }, { appsVisible() },
                { toast(t("Open Permissions and allow \"Installed apps\" if it is there.", "افتح الصلاحيات وفعّل «التطبيقات المثبتة» إذا موجودة.")); startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:$packageName"))) }, true),
            Step({ t("Her hands: accessibility (optional)", "اليدين: صلاحية الوصول (اختياري)") }, { CapriAccess.instance != null }, { showTab(5) }, true),
            Step({ t("Keep her alive in the background (battery)", "خلّها تشتغل بالخلفية (البطارية)") },
                { (getSystemService(POWER_SERVICE) as android.os.PowerManager).isIgnoringBatteryOptimizations(packageName) },
                { try { startActivity(Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, Uri.parse("package:$packageName"))) } catch (e: Exception) { startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)) } }, true),
            Step({ t("Wake her up", "صحّيها") }, { CapriService.running }, { toggleService() })
        )
        val setupBar = HudBar(this); setupBar.scan = false
        setup.addView(setupBar, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(10) })
        val stepViews = steps.map { body(setup, "", 15f) }
        dots(setup)
        val next = btn(setup, "", true) { }
        btn(setup, t("RUN THE FIRST-TIME SETUP AGAIN", "شغّل التجهيز الأول من جديد")) { prefs.putB("firstRunDone", false); startActivityForResult(Intent(this, FirstRunActivity::class.java), 99) }
        refreshers.add {
            val firstTodo = steps.indexOfFirst { !it.ok() && !it.optional }
            setupBar.percent = HudBarMath.pct(steps.count { it.ok() }, steps.size)
            for ((i, s) in steps.withIndex()) {
                val done = s.ok()
                stepViews[i].text = (if (done) "\u2713 " else "${i + 1} ") + s.name()
                stepViews[i].setTextColor(if (done) cyan else if (i == firstTodo) Night.white else muted)
                stepViews[i].typeface = if (i == firstTodo) tfBold else tfBody
            }
            if (firstTodo < 0) {
                next.text = t("All set", "كل شي جاهز")
                next.setOnClickListener { }
            } else {
                next.text = t("Next: ", "التالي: ") + steps[firstTodo].name()
                next.setOnClickListener { steps[firstTodo].fix() }
            }
        }

        val modes = section(t("MODE", "الوضع"))
        val curMode = Modes.current(prefs)
        radios(modes, Modes.all.map { Opt(t(it.en, it.ar), t(it.descEn, it.descAr), if (it.id == "game") t("needs hands", "تحتاج اليدين") else "") }, Modes.all.indexOfFirst { it.id == curMode.id }.coerceAtLeast(0)) {
            val md = Modes.all[it]
            Modes.apply(prefs, md)
            if (CapriService.running) startForegroundService(Intent(this, CapriService::class.java).setAction(CapriService.ACT_MODE).putExtra("mode", md.id))
        }

        toggle(modes, t("Native tool calls (experimental): the provider returns her actions as structured data instead of text tags. Turns itself off for a provider that refuses it. Needs a provider that supports tools; the answer then appears at once instead of streaming.", "نداء الأدوات الرسمي (تجريبي): المزود يرجّع أوامرها كبيانات منظمة بدل علامات نصية. يوقف نفسه مع المزود اللي يرفضه. يحتاج مزود يدعم الأدوات، والرد يطلع مرة وحدة بدل البث."), "nativeTools", false)
        toggle(modes, t("Simple settings: hide the advanced sections (voice engines, mods, library, tools, data...)", "إعدادات مبسّطة: تخفي الأقسام المتقدمة (محركات الصوت، المودات، المكتبة، الأدوات، البيانات...)"), "simpleUi", false) { recreate() }
        toggle(modes, t("Switch modes by herself: Driving when Maps opens, Meeting in Zoom/Meet/Teams, Battery saver when low, Night late at night, and back to yours after", "تبدّل الوضع لحالها: سواقة لمن تفتح الخرائط، اجتماع بزوم/ميت/تيمز، توفير بطارية لمن توطي، وليل بالليل، وترجع وضعك بعدها"), "autoModes", false)

        val look = section(t("LOOK AND FEEL", "الشكل والإحساس"), false)
        toggle(look, t("Legacy UI: the old tabs instead of the Mainframe", "الواجهة القديمة: التبويبات السابقة بدل الماينفريم"), "legacyUi", false) { prefs.putI("lastTab", 0); recreate() }
        val sizeNames = mapOf(0 to t("as the phone says", "مثل الجوال"), 1 to t("large", "كبير"), 2 to t("extra large", "كبير جدا"), -1 to t("small", "صغير"))
        btn(look, t("TEXT SIZE IN THIS APP: ", "حجم الخط بالتطبيق: ") + sizeNames[prefs.getI("uiScale", 0)]) { tryNextTextSize() }
        val motions = listOf(t("AUTO (as the phone says)", "تلقائي (مثل الجوال)"), t("FULL", "كاملة"), t("LIGHT (no glitches)", "خفيفة (بدون غلتش)"), t("OFF", "بدون"))
        btn(look, t("MOTION: ", "الحركة: ") + motions[prefs.getI("motionMode", 0).coerceIn(0, 3)]) { prefs.putI("motionMode", (prefs.getI("motionMode", 0) + 1) % 4); recreate() }
        toggle(look, t("Sound: small clicks and chimes in this app", "الصوت: نقرات ونغمات خفيفة بالتطبيق"), "uiSounds", true)
        toggle(look, t("Soft clicks: a light vibration when you press a button", "نقرات ناعمة: اهتزاز خفيف لما تضغط زر"), "touchTicks", true)
        toggle(look, t("Calm mode: no sliding or fading animations in this app", "الوضع الهادئ: بدون حركات انزلاق وتلاشي بالتطبيق"), "calmUi", false) { recreate() }
        note(look, t("Tip: tap the tab you are on to jump back to the top. FOLD ALL / OPEN ALL are at the bottom of each settings tab.", "نصيحة: اضغط على التبويب اللي أنت فيه ترجع لفوق. وزر طوي الكل / افتح الكل بآخر كل تبويب إعدادات."))

        val sec = section(t("SECURITY", "الأمان"))
        // levels: 0 lockdown, 3 ask every time, 1 guarded, 2 trusted
        val order = listOf(0, 3, 1, 2)
        radios(sec, listOf(
            Opt(t("LOCKDOWN", "إغلاق كامل"), t("Chat only. She never touches the phone", "سوالف بس. ما تلمس الجوال أبداً")),
            Opt(t("ASK EVERY TIME", "تسأل كل مرة"), t("Even your own orders wait for a Yes", "حتى أوامرك تنتظر منك «نعم»")),
            Opt(t("GUARDED", "حذر"), t("She asks first for her own ideas; your direct orders just run", "تسأل أول عن أفكارها، وأوامرك المباشرة تنفّذ على طول"), t("default", "الافتراضي")),
            Opt(t("TRUSTED", "موثوق"), t("She does what's asked without asking again", "تسوي المطلوب بدون ما تسأل مرة ثانية"))
        ), order.indexOf(prefs.getI("security", 1)).coerceAtLeast(0)) { prefs.putI("security", order[it]) }

        val hands = section(t("TRY HER HANDS", "جرّب يدينها"), false)
        note(hands, t("Say or type: \"open WhatsApp and type hi\", \"scroll down\", \"tap Send\", \"go back\", \"take a screenshot\".",
            "قل أو اكتب: \"افتح واتساب واكتب مرحبا\"، \"انزل\"، \"اضغط إرسال\"، \"ارجع\"، \"لقطة شاشة\"."))
        btn(hands, t("TEST HER HANDS", "اختبار اليدين")) {
            if (CapriAccess.instance == null) {
                toast(t("Turn on accessibility first.", "شغّل صلاحية الوصول أول."))
                showTab(5)
            } else if (!Settings.canDrawOverlays(this)) {
                toast(t("Allow floating over apps first.", "اسمح بالظهور فوق التطبيقات أول."))
            } else {
                startForegroundService(Intent(this, CapriService::class.java).setAction(CapriService.ACT_TEST))
            }
        }
    }

    // ---- BRAIN ----

    internal fun usageSection() {
        val u = section(t("AI USAGE (TOKENS)", "استهلاك الذكاء (التوكن)"))
        val now = System.currentTimeMillis()
        val day = ((now + java.util.TimeZone.getDefault().getOffset(now)) / 86_400_000L).toInt()
        val total = prefs.getS("spend", "")
        val today = Spend.today(total, day)
        body(u, Spend.line(total, day, L.ar), 14f, Night.white)
        note(u, t("Counted from what each provider reports for every answer (chat, games, phone jobs, translation); when one doesn't report, it's estimated at about 4 letters per token. Offline model use is free and isn't counted.",
            "محسوب من اللي يرجّعه كل مزوّد مع كل رد (محادثة، ألعاب، مهام الجوال، ترجمة)؛ وإذا المزوّد ما يقول، يتقدّر بحوالي ٤ حروف للتوكن. استخدام الموديل المحلي مجاني وما ينحسب."))
        // per provider, this week
        val rows = Providers.all.indices.filter { it != Providers.LOCAL }.mapNotNull { i ->
            val w = Spend.week(prefs.getS("spendP$i", ""), day)
            if (w.asks > 0) Triple(i, w, Spend.today(prefs.getS("spendP$i", ""), day)) else null
        }.sortedByDescending { it.second.tokens }
        for ((i, w, td) in rows) {
            body(u, Providers.all[i].name + ":  " + t("today ", "اليوم ") + Spend.tokens(td.tokens) + "  \u00B7  " + t("7 days ", "٧ أيام ") + Spend.tokens(w.tokens) + " (" + w.asks + t(" asks)", " طلب)"), 13f, Night.white)
            Spend.quotaRead(prefs.getS("quota$i", ""))?.let { note(u, Spend.quotaLine(it, Providers.all[i].name, now, L.ar)) }
        }
        if (rows.isEmpty()) note(u, t("Nothing used yet. Numbers appear after her first online answer.", "ما استخدمتي شي للحين. الأرقام تطلع بعد أول رد أونلاين."))
        note(u, t("\"Left\" comes from the provider itself and only some send it (Groq, OpenAI, Mistral...). Gemini's and others' free allowances aren't reported, so set your own daily budget below to see what's left.",
            "\"المتبقي\" يجي من المزوّد نفسه وبعضهم بس يرسله (Groq وOpenAI وMistral...). مخصصات Gemini المجانية وغيرها ما تنرسل، فحدد ميزانيتك اليومية تحت عشان تشوف المتبقي."))
        val budget = prefs.getL("tokenBudget", 0L)
        edit(u, t("Daily token budget (0 = none)", "الميزانية اليومية بالتوكن (0 = بدون)"), if (budget > 0) budget.toString() else "") {
            prefs.putL("tokenBudget", (it.filter { c -> c.isDigit() }.take(10).toLongOrNull() ?: 0L))
        }
        btn(u, t("SAVE BUDGET", "احفظ الميزانية")) { toast(t("Saved.", "انحفظت.")); showTab(tab) }
        body(u, Spend.budgetLine(budget, today.tokens, L.ar), 14f, if (budget > 0 && Spend.percentUsed(budget, today.tokens) >= 90) Night.hot else Night.white)
        if (budget > 0) {
            val pb = HudBar(this); pb.scan = false; pb.percent = Spend.percentUsed(budget, today.tokens)
            if (pb.percent >= 90) { pb.color = Night.hot; pb.color2 = Night.hot }
            u.addView(pb, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, -2).apply { topMargin = dp(6) })
        }
        btn(u, t("RESET THE COUNTERS", "صفّر العدادات")) {
            prefs.remove("spend"); for (i in Providers.all.indices) { prefs.remove("spendP$i"); prefs.remove("quota$i") }
            showTab(tab)
        }
    }



    internal fun downloadModel(name: String, link: String, sizeMb: Int = 0) {
        dlStatus?.text = t("Starting...", "جاري البدء...")
        ModelDl.begin(this, name, link, sizeMb) { dlStatus?.text = "" }
        DlState.unlisten(dlListener); DlState.listen(dlListener)
    }

    internal val dlListener: () -> Unit = { runOnUiThread { if (!isDestroyed) { paintDl(); if (DlState.phase == "done") refresh() } } }

    // The download keeps running in a background service, so whenever this screen is shown it just reads where it is.
    internal fun paintDl() {
        val s = dlStatus ?: return
        dlBar?.let { b -> val on = DlState.phase == "downloading" || DlState.phase == "checking"; b.visibility = if (on) View.VISIBLE else View.GONE; b.percent = DlState.percent }
        s.text = when (DlState.phase) {
            "downloading" -> t("Downloading ${DlState.name}... ${DlState.percent}%  (you can leave the app, it keeps going)", "جاري تنزيل ${DlState.name}... ${DlState.percent}٪  (تقدر تطلع من التطبيق وهو يكمل)")
            "checking" -> t("Checking the file is intact... ${DlState.percent}%", "أتأكد إن الملف سليم... ${DlState.percent}٪")
            "done" -> t("Ready. She will use it offline.", "جاهز. بتشتغل بدون إنترنت.")
            "error" -> t("Stopped: ", "وقف: ") + (DlState.error ?: "") + "\n" + t("Press download again to continue from where it stopped.", "اضغط تنزيل مرة ثانية يكمل من حيث وقف.")
            else -> ""
        }
    }

    override fun onDestroy() { DlState.unlisten(dlListener); super.onDestroy() }

    // ---- VOICE ----


    internal fun voiceKeyOf(engine: Int) = when (engine) { Voice.ELEVEN -> "voiceId"; Voice.FISH -> "fishId"; Voice.KOKORO -> "kokoroVoice"; else -> "voiceName" }

    internal fun pickVoice() {
        when (prefs.getI("ttsEngine", 0)) {
            Voice.KOKORO -> {
                val list = Kokoro.voices(this)
                if (list.isEmpty()) toast(t("Download the Kokoro voice first (button above).", "نزّل صوت Kokoro أول (الزر فوق)."))
                else pickDialog(t("Pick a voice", "اختر صوتاً"), list) { voiceNameE?.setText(list[it]) }
            }
            Voice.GEMINI -> pickDialog(t("Pick a Gemini voice", "اختر صوت Gemini"), Voice.geminiVoices) { voiceNameE?.setText(Voice.geminiVoices[it]) }
            Voice.OPENAI -> {
                val v = if ((voiceUrlE?.text?.toString() ?: "").contains("groq")) Voice.groqVoices else listOf("nova", "shimmer", "alloy", "echo", "fable", "onyx")
                pickDialog(t("Pick a voice", "اختر صوتاً"), v) { voiceNameE?.setText(v[it]) }
            }
            Voice.FISH -> toast(t("Paste your voice model's id (on fish.audio, open the model: the id is in its address).", "الصق رقم موديل الصوت (بموقع fish.audio افتح الموديل والرقم بعنوانه)."))
            Voice.ELEVEN -> bgWork({
                val k = prefs.getSecret("voiceKey").ifEmpty { prefs.key(prefs.cur) }
                val list = Voice.elevenVoices(k)
                runOnUiThread { pickDialog(t("Pick a voice", "اختر صوتاً"), list.map { it.label }) { i -> voiceNameE?.setText(list[i].id) } }
            }, { e -> toast(e) })
            else -> toast(t("The phone voice is chosen in Android's own text-to-speech settings.", "صوت الجوال تختاره من إعدادات تحويل النص إلى كلام في أندرويد."))
        }
    }

    internal fun testVoice() {
        val line = if (L.ar) "هلا يا خوي. هذا صوتي. مو بطّال، صح؟" else "Hi choom. This is my voice. Not bad, right?"
        toast(t("Generating...", "جاري التوليد..."))
        Thread {
            val err = Voice.speak(this, prefs, line) { }
            if (err != null) runOnUiThread {
                toast(if (err == "phone") t("The phone voice is tested from Capri herself, start her and talk.", "صوت الجوال يتجرّب من كابري نفسها: شغّلها وكلّمها.") else err)
            }
        }.start()
    }

    // ---- BEHAVIOR ----

    // ---- who she is ----

    internal fun chip(p: LinearLayout, text: String, color: Int) {
        val c = TextView(this)
        c.text = text; c.typeface = tfMono; c.textSize = 10f; c.setTextColor(color)
        c.setPadding(dp(8), dp(3), dp(8), dp(3))
        c.background = GradientDrawable().apply { cornerRadius = dp(2).toFloat(); setColor(Color.argb(30, Color.red(color), Color.green(color), Color.blue(color))); setStroke(dp(1), Color.argb(140, Color.red(color), Color.green(color), Color.blue(color))) }
        p.addView(c, LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { setMargins(0, dp(3), dp(6), dp(3)) })
    }

    internal fun characterCard() {
        val box = section(t("WHO SHE IS", "من هي"))
        val card = LinearLayout(this)
        card.orientation = LinearLayout.VERTICAL
        card.setPadding(dp(16), dp(14), dp(16), dp(14))
        card.background = CardDrawable(resources.displayMetrics.density, Themes.accent(prefs))
        val nm = TextView(this); nm.text = "CAPRI"; nm.typeface = tfTitle; nm.textSize = 30f; nm.letterSpacing = 0.1f; nm.setTextColor(Themes.accent(prefs))
        card.addView(nm)
        val sub = TextView(this); sub.text = "PROJECT CAPRICORN  \u00B7  CYBERPUNK: EDGERUNNERS 2"; sub.typeface = tfMono; sub.textSize = 10f; sub.setTextColor(muted)
        card.addView(sub)
        val ul = View(this); ul.setBackgroundColor(Themes.accent(prefs))
        card.addView(ul, LinearLayout.LayoutParams(dp(26), dp(3)).apply { topMargin = dp(6); bottomMargin = dp(8) })
        val d = TextView(this)
        d.text = t("A personality construct: dozens of digitized human minds rolled into one. Arasaka built her, King's Crew stole her, Kyoko got her back, and she slipped out. Now she lives on your phone as a small glitchy companion. She teases you, gets bored fast, loves explosions and big plays, hates corpos, and never talks like an assistant.",
            "كيان شخصية: عشرات العقول البشرية الرقمية في عقل واحد. أراساكا بنتها، وكينغز كرو سرقتها، وكيوكو رجّعتها، وهربت. الحين تعيش في جوالك كرفيقة صغيرة فيها قلتش. تمزح معك وتمل بسرعة وتحب الانفجارات واللقطات الكبيرة، وتكره الشركات، وما تتكلم أبداً مثل المساعد.")
        d.typeface = tfBody; d.textSize = 13f; d.setTextColor(Night.white); d.setLineSpacing(0f, 1.15f)
        card.addView(d)
        val chips = LinearLayout(this); chips.orientation = LinearLayout.HORIZONTAL
        val chips2 = LinearLayout(this); chips2.orientation = LinearLayout.HORIZONTAL
        chip(chips, t("PLAYFUL", "مشاكسة"), Night.pink); chip(chips, t("TEASING", "تمزح"), Night.amber); chip(chips, t("LOYAL", "وفية"), Night.cyan)
        chip(chips2, t("GLITCHY", "قلتش"), Night.sCyan); chip(chips2, t("HATES CORPOS", "تكره الشركات"), Night.hot)
        card.addView(chips, LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = dp(10) })
        card.addView(chips2)
        val pts = prefs.getI("charm", 0)
        val bond = TextView(this)
        bond.text = t("BOND  ", "العلاقة  ") + Charm.label(pts) + "  " + Charm.progress(pts) + "%"
        bond.typeface = tfMono; bond.textSize = 11f; bond.setTextColor(Night.amber); bond.setPadding(0, dp(10), 0, 0)
        card.addView(bond)
        box.addView(card, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { setMargins(0, dp(4), 0, dp(6)) })
        val tone = listOf(t("Normal", "عادي"), t("Calm and gentle", "هادية ولطيفة"), t("Professional", "رسمية"), t("Wild", "مجنونة"), t("Romantic", "رومانسية"))
        body(box, t("How she talks to you", "كيف تكلمك"), 14f, muted)
        spin(box, tone, prefs.getI("tone", 0)) { prefs.putI("tone", it) }
        edit(box, t("What she calls you (nickname)", "وش تناديك (لقب)"), prefs.getS("nick", "")) { prefs.putS("nick", it.trim().take(30)) }
        note(box, t("Her full personality text is under More > Her personality. Mods below can add lines to it.", "نص شخصيتها الكامل تحت: المزيد > شخصيتها. المودات تحت تقدر تضيف عليه."))
    }

    // ---- mods ----

    internal fun modCard(box: LinearLayout, m: Mod, isActive: Boolean) {
        val edgeC = try { Color.parseColor(m.accent.ifEmpty { m.colors["hair"].orEmpty().ifEmpty { "#E84246" } }) } catch (e: Exception) { Night.hot }
        val card = LinearLayout(this)
        card.orientation = LinearLayout.VERTICAL
        card.setPadding(dp(16), dp(14), dp(16), dp(14))
        card.background = CardDrawable(resources.displayMetrics.density, edgeC)
        val head = LinearLayout(this); head.orientation = LinearLayout.HORIZONTAL; head.gravity = Gravity.CENTER_VERTICAL
        val nm = TextView(this); nm.text = m.title(L.ar).let { if (L.ar) it else it.uppercase() }; nm.typeface = if (L.ar) tfBold else tfTitle; nm.textSize = 22f; nm.setTextColor(edgeC)
        head.addView(nm, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        if (isActive) { val on = TextView(this); on.text = "\u25CF " + t("ACTIVE", "مفعّل"); on.typeface = tfMono; on.textSize = 11f; on.setTextColor(Night.cyan); head.addView(on) }
        card.addView(head)
        val ul = View(this); ul.setBackgroundColor(edgeC)
        card.addView(ul, LinearLayout.LayoutParams(dp(26), dp(3)).apply { topMargin = dp(4); bottomMargin = dp(6) })
        val who = TextView(this)
        who.text = (if (m.builtin) t("BUILT IN", "جاهز") else t("BY ", "من ") + m.author.ifEmpty { "?" }) + "  \u00B7  " + t("SETTINGS MOD", "مود إعدادات")
        who.typeface = tfMono; who.textSize = 10f; who.setTextColor(muted)
        card.addView(who)
        if (m.about(L.ar).isNotEmpty()) {
            val d = TextView(this); d.text = m.about(L.ar); d.typeface = tfBody; d.textSize = 13f; d.setTextColor(Night.white); d.setPadding(0, dp(6), 0, dp(4))
            card.addView(d)
        }
        run { val e = TextView(this); e.text = Mods.effects(m, L.ar); e.typeface = tfBody; e.textSize = 12f; e.setTextColor(muted); e.setPadding(0, 0, 0, dp(4)); card.addView(e) }
        if (m.colors.isNotEmpty() || m.accent.isNotEmpty()) {
            val sw = LinearLayout(this); sw.orientation = LinearLayout.HORIZONTAL; sw.setPadding(0, dp(4), 0, dp(4))
            for (hx in (listOf(m.accent) + Mods.colorSlots.map { m.colors[it].orEmpty() }).distinct().filter { it.isNotEmpty() }) {
                val v = View(this); v.setBackgroundColor(try { Color.parseColor(hx) } catch (e: Exception) { Color.GRAY })
                sw.addView(v, LinearLayout.LayoutParams(dp(18), dp(18)).apply { marginEnd = dp(6) })
            }
            card.addView(sw)
        }
        val tags = LinearLayout(this); tags.orientation = LinearLayout.HORIZONTAL
        if (m.colors.isNotEmpty() || m.accent.isNotEmpty()) chip(tags, t("COLORS", "ألوان"), Night.pink)
        if (m.persona.isNotEmpty() || m.nickname.isNotEmpty() || m.tone != null) chip(tags, t("PERSONALITY", "شخصية"), Night.amber)
        if (m.voice.isNotEmpty()) chip(tags, t("VOICE", "صوت"), Night.sCyan)
        if (m.settings.isNotEmpty()) chip(tags, t("SETTINGS", "إعدادات"), Night.dim)
        card.addView(tags)
        val row = LinearLayout(this); row.orientation = LinearLayout.HORIZONTAL
        row.addView(btn(null, if (isActive) t("TURN OFF", "إيقاف") else t("TURN ON", "تفعيل"), !isActive) {
            if (isActive) Mods.disable(prefs) else Mods.enable(prefs, m)
            toast(if (isActive) t("Mod off. Your old settings are back.", "انطفى المود. رجعت إعداداتك.") else t("Mod on: ", "اشتغل المود: ") + m.title(L.ar) + t(" (colours show next time she starts)", " (الألوان تبان عند التشغيل الجاي)"))
            showTab(tab)
        }, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        if (!m.builtin) row.addView(btn(null, t("DELETE", "حذف")) {
            if (isActive) Mods.disable(prefs)
            Mods.delete(this, m.id); showTab(tab)
        }, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        card.addView(row)
        box.addView(card, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { setMargins(0, dp(6), 0, dp(6)) })
    }

    // The mod directory, like the browser in capri-desktop's Mods window: the capri-mods repository, searchable, with one-press install.
    internal var dirList: ModDirectory.Parsed? = null
    internal var dirSearch = ""
    internal var dirKind = ""
    internal var dirBusy: String? = null
    internal var dirError: String? = null

    internal fun modBrowser() {
        val box = section(t("MOD BROWSER (capri-mods)", "متصفح المودات (capri-mods)"), dirList != null)
        note(box, t("The same community mod list the PC version browses. Skins and settings mods work here; code mods, tools and companions need the PC, so they are hidden. Nothing installs until you press Install.",
            "نفس قائمة مودات الناس اللي في نسخة البيسي. السكنات ومودات الإعدادات تشتغل هنا، ومودات الكود والأدوات تحتاج البيسي فمخفية. ما ينزل شي إلا لما تضغط تثبيت."))
        val list = dirList
        if (list == null) {
            dirError?.let { note(box, t("Couldn't load the list: ", "ما قدرت أحمّل القائمة: ") + it) }
            btn(box, if (dirBusy == "list") t("LOADING...", "جاري التحميل...") else t("LOAD THE MOD LIST", "حمّل قائمة المودات"), true) {
                if (dirBusy != null) return@btn
                dirBusy = "list"; dirError = null; showTab(tab)
                Thread {
                    var got: ModDirectory.Parsed? = null; var err: String? = null
                    try { got = ModDirectory.fetchIndex() } catch (e: Throwable) { err = e.message ?: e.javaClass.simpleName }
                    runOnUiThread { dirBusy = null; dirList = got; dirError = err; showTab(tab) }
                }.start()
            }
            return
        }
        edit(box, t("Search mods", "ابحث عن مود"), dirSearch) { dirSearch = it }
        spin(box, listOf(t("All", "الكل"), t("Skins", "سكنات"), t("Settings mods", "مودات إعدادات"), t("Companions", "رفقاء")), when (dirKind) { "skin" -> 1; "settings" -> 2; "companion" -> 3; else -> 0 }) {
            val k = when (it) { 1 -> "skin"; 2 -> "settings"; else -> "" }
            if (k != dirKind) { dirKind = k; showTab(tab) }
        }
        btn(box, t("SEARCH", "بحث")) { showTab(tab) }
        val shown = ModDirectory.filter(list.usable, dirSearch, dirKind)
        note(box, t("${shown.size} of ${list.usable.size} shown", "${shown.size} من ${list.usable.size}") +
            (if (list.hidden > 0) t("  \u00B7  ${list.hidden} PC-only hidden", "  \u00B7  ${list.hidden} للبيسي فقط مخفية") else ""))
        val have = Skins.installed(this).map { it.id }.toSet() + Mods.installed(this).map { it.id }.toSet()
        for (l in shown.take(40)) {
            val id = Mods.slug(l.file.substringBeforeLast('.'))
            val installed = id in have || l.folder in have
            val busy = dirBusy == l.folder
            val card = LinearLayout(this); card.orientation = LinearLayout.VERTICAL; card.setPadding(dp(14), dp(12), dp(14), dp(12))
            card.background = CardDrawable(resources.displayMetrics.density, if (l.kind == "skin") Night.pink else if (l.kind == "companion") Night.amber else Night.cyan)
            if (l.kind != "companion") {
                val iv = ImageView(this); iv.visibility = View.GONE; iv.adjustViewBounds = true; iv.scaleType = ImageView.ScaleType.FIT_CENTER
                card.addView(iv, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(170)).apply { bottomMargin = dp(8) })
                loadPreview(iv, l.preview)
            }
            body(card, l.name, 16f, Night.white, true)
            note(card, ModDirectory.kindLabel(l.kind, L.ar) + (if (l.author.isNotEmpty()) "  \u00B7  " + t("by ", "من ") + l.author else ""))
            body(card, ModDirectory.explain(l.kind, L.ar), 13f, Night.white)
            if (l.about.isNotEmpty()) {
                val tr = dirAr[l.folder]
                if (L.ar && tr != null) { note(card, tr) }
                else {
                    note(card, l.about.take(220))
                    if (L.ar) btn(card, if (dirTrBusy == l.folder) "جاري الترجمة..." else "ترجم الوصف للعربي") { translateAbout(l) }
                }
            }
            note(card, ModDirectory.whereAfter(l.kind, L.ar))
            btn(card, if (busy) t("INSTALLING...", "جاري التثبيت...") else if (installed) t("REINSTALL", "إعادة تثبيت") else t("INSTALL", "تثبيت"), !installed) { installFromDirectory(l) }
            box.addView(card, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { setMargins(0, dp(6), 0, dp(6)) })
        }
        if (shown.size > 40) note(box, t("Showing the first 40. Search to narrow it down.", "يعرض أول ٤٠. استخدم البحث للتضييق."))
        btn(box, t("OPEN THE REPOSITORY (previews and readmes)", "افتح المستودع (صور وشرح)")) {
            try { startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(ModDirectory.PAGE))) } catch (e: Exception) { toast(ModDirectory.PAGE) }
        }
    }

    internal val prevCache = HashMap<String, android.graphics.Bitmap?>()
    internal val prevPool = java.util.concurrent.Executors.newFixedThreadPool(3)
    internal val dirAr = HashMap<String, String>()
    internal var dirTrBusy: String? = null

    internal fun loadPreview(iv: ImageView, url: String) {
        if (prevCache.containsKey(url)) { prevCache[url]?.let { iv.setImageBitmap(it); iv.visibility = View.VISIBLE }; return }
        prevPool.execute {
            val bmp = try {
                ModDirectory.fetchPreview(url)?.let { bytes ->
                    val o = android.graphics.BitmapFactory.Options(); o.inJustDecodeBounds = true
                    android.graphics.BitmapFactory.decodeByteArray(bytes, 0, bytes.size, o)
                    var sample = 1; while (o.outWidth / sample > 900 || o.outHeight / sample > 900) sample *= 2
                    android.graphics.BitmapFactory.decodeByteArray(bytes, 0, bytes.size, android.graphics.BitmapFactory.Options().apply { inSampleSize = sample })
                }
            } catch (e: Throwable) { null }
            runOnUiThread { prevCache[url] = bmp; if (bmp != null) { iv.setImageBitmap(bmp); iv.visibility = View.VISIBLE } }
        }
    }

    // Puts a mod's English description into Arabic with her own brain, only when you press the button.
    internal fun translateAbout(l: ModDirectory.Listing) {
        if (dirTrBusy != null) return
        dirTrBusy = l.folder; showTab(tab)
        Thread {
            val r = try {
                Brain(this, prefs).completeBlocking("You translate short app descriptions into clear Gulf-friendly Modern Standard Arabic. Reply with only the translation, no quotes.", l.about.take(300), null).trim()
            } catch (e: Throwable) { "" }
            runOnUiThread {
                dirTrBusy = null
                if (r.isNotEmpty() && !r.startsWith("[")) dirAr[l.folder] = r else toast("ما قدرت أترجم. تأكد إن عندها عقل شغال بتبويب العقل.")
                showTab(tab)
            }
        }.start()
    }

    internal fun installFromDirectory(l: ModDirectory.Listing) {
        if (dirBusy != null) { toast(t("One install at a time.", "تثبيت واحد كل مرة.")); return }
        dirBusy = l.folder; showTab(tab)
        Thread {
            var msg: String; var restart = false
            val file = java.io.File(cacheDir, "dl/" + l.file)
            try {
                ModDirectory.download(l, file) { }
                if (l.kind == "companion") {
                    val pk = file.inputStream().use { CompanionStore.install(this, it) }
                    msg = t("Companion added: ", "انضاف الرفيق: ") + pk.name + t(". Wear it under COMPANIONS.", ". البسه من الرفقاء.")
                } else if (l.kind == "skin") {
                    val name = file.inputStream().use { Skins.install(this, prefs, it) }
                    msg = if (name != null) { restart = true; t("Skin on: ", "انلبس السكن: ") + name } else t("That skin has no skin.json.", "السكن ما فيه skin.json.")
                } else {
                    val txt = file.readText().take(20_000)
                    val mod = Mods.parse(txt)
                    msg = if (mod != null && Mods.save(this, mod, txt)) t("Mod added: ", "انضاف المود: ") + mod.name + t(". Turn it on in the list.", ". فعّله من القائمة.") else t("That isn't a valid mod file.", "هذا مو ملف مود صحيح.")
                }
            } catch (e: Throwable) {
                msg = t("Install failed: ", "فشل التثبيت: ") + (e.message ?: e.javaClass.simpleName)
            }
            file.delete()
            runOnUiThread {
                dirBusy = null
                toast(msg)
                if (restart && CapriService.running) { stopService(Intent(this, CapriService::class.java)); page.postDelayed({ startForegroundService(Intent(this, CapriService::class.java)) }, 700) }
                showTab(tab)
            }
        }.start()
    }

    // ---- companions: who she talks as (personality only; the sprite stays Capri)
    internal fun shardBytes(): ByteArray {
        val st = LinkedHashMap<String, Any>()
        for (k in Shard.SETTINGS) when (val v = prefs.raw(k)) { is Boolean, is Int, is String -> st[k] = v!!; else -> {} }
        val packs = CompanionStore.installed(this).mapNotNull { p -> CompanionStore.zip(this, p.id)?.let { p.id to it } }.toMap()
        return Shard.make(st, prefs.getS("notes", ""), prefs.getS("personality", ""), packs, java.time.LocalDate.now().toString())
    }

    internal fun saveDownload(name: String, bytes: ByteArray): Boolean {
        if (android.os.Build.VERSION.SDK_INT < 29) { toast(t("Saving to Downloads needs Android 10 or newer.", "الحفظ بالتنزيلات يحتاج أندرويد 10 أو أحدث.")); return false }
        return try {
            val cv = android.content.ContentValues().apply {
                put(android.provider.MediaStore.Downloads.DISPLAY_NAME, name)
                put(android.provider.MediaStore.Downloads.MIME_TYPE, "application/zip")
                put(android.provider.MediaStore.Downloads.RELATIVE_PATH, android.os.Environment.DIRECTORY_DOWNLOADS)
            }
            val u = contentResolver.insert(android.provider.MediaStore.Downloads.EXTERNAL_CONTENT_URI, cv)
            if (u == null) { toast(t("Couldn't save it.", "ما قدرت أحفظه.")); false } else { contentResolver.openOutputStream(u)?.use { it.write(bytes) }; true }
        } catch (e: Exception) { toast(t("Couldn't save it.", "ما قدرت أحفظه.")); false }
    }

    internal fun exportShard() {
        val name = "capri-" + java.time.LocalDate.now() + Shard.EXT
        if (saveDownload(name, shardBytes())) toast(t("Saved in Downloads: ", "انحفظ بالتنزيلات: ") + name)
    }

    internal fun askShard(bytes: ByteArray) {
        val c = try { Shard.read(bytes) } catch (e: Shard.Bad) { toast(e.message ?: ""); return }
        val msg = t("Put this shard on her? Her notes about you, personality, voice and look settings and companions are replaced with the shard's. Your keys, accounts and the rest of this phone's settings stay as they are. Who she is now is saved first in the app, so you can go back.",
            "تحط هالشارد عليها؟ ملاحظاتها عنك وشخصيتها وإعدادات الصوت والشكل والرفقاء تنبدل بالي بالشارد. مفاتيحك وحساباتك وباقي إعدادات الجوال تبقى. وقبلها يتحفظ نسخة منها الحين بالتطبيق عشان ترجع.")
        AlertDialog.Builder(this, android.R.style.Theme_DeviceDefault_Dialog_Alert).setTitle(t("Shard", "الشارد")).setMessage(msg)
            .setPositiveButton(t("PUT IT ON", "طبّقه")) { _, _ -> applyShard(c) }.setNegativeButton(t("Cancel", "إلغاء"), null).show()
    }

    internal fun applyShard(c: Shard.Contents) {
        try {
            val dir = java.io.File(filesDir, "shards").also { it.mkdirs() }
            java.io.File(dir, "before-import-" + System.currentTimeMillis() + Shard.EXT).writeBytes(shardBytes())
            dir.listFiles()?.sortedBy { it.name }?.dropLast(5)?.forEach { it.delete() }
            for ((k, v) in c.settings) when (v) { is Boolean -> prefs.putB(k, v); is Int -> prefs.putI(k, v); is String -> prefs.putS(k, v) }
            prefs.putS("notes", c.notes); prefs.putS("personality", c.personality)
            var n = 0
            for ((_, b) in c.companions) try { CompanionStore.install(this, java.io.ByteArrayInputStream(b)); n++ } catch (e: Exception) {}
            CompanionStore.applyWake(this, prefs)
            toast(t("Shard on her.", "انلبست الشارد.") + (if (n > 0) " " + t("$n companion(s) added.", "انضاف $n رفيق.") else ""))
            if (CapriService.running) { stopService(Intent(this, CapriService::class.java)); page.postDelayed({ startForegroundService(Intent(this, CapriService::class.java)) }, 700) }
            showTab(tab)
        } catch (e: Exception) { toast(t("Couldn't put the shard on her.", "ما قدرت أطبق الشارد.")) }
    }

    internal fun shardSection(parent: LinearLayout) {
        val box = section(t("SHARD: CARRY HER TO ANOTHER DEVICE", "الشارد: انقلها لجهاز ثاني"))
        note(box, t("One .capri-shard file holds her notes about you, personality, voice and look settings and your companions. Keys, accounts and tokens never go in. Open the file from here (or from MODS > import) on another phone to put her on it. The PC app's shards open here too.",
            "ملف .capri-shard واحد يشيل ملاحظاتها عنك وشخصيتها وإعدادات صوتها وشكلها ورفقاءك. المفاتيح والحسابات والتوكنات ما تدخل أبداً. افتحه على جوال ثاني عشان تنقلها. وشاردات تطبيق البيسي تنفتح هنا بعد."))
        btn(box, t("EXPORT SHARD TO DOWNLOADS", "صدّر الشارد للتنزيلات"), true) { exportShard() }
    }

    internal fun prayer(parent: LinearLayout) {
        val box = section(t("PRAYER, QIBLA, HIJRI", "الصلاة والقبلة والهجري"))
        note(box, t("Offline: no internet and no location. Pick your city and method, then ask her \"prayer times\", \"next prayer\", \"qibla\" or \"hijri date\". It is calculated from the sun, usually within a couple of minutes of the official table, so check your local mosque for the exact time.",
            "بدون نت وبدون موقع. اختار مدينتك والطريقة، بعدين اسألها \"مواقيت الصلاة\" أو \"الصلاة الجاية\" أو \"القبلة\" أو \"التاريخ الهجري\". الحساب من الشمس وغالباً يفرق دقيقتين عن الجدول الرسمي، فتأكد من مسجدك للوقت الدقيق."))
        val cityIdx = prefs.getI("prayerCity", 0).coerceIn(0, Prayer.cities.size - 1)
        spin(box, Prayer.cities.map { if (L.ar) it.ar else it.name }, cityIdx) { prefs.putI("prayerCity", it); Reminders.syncPrayer(this); showTab(tab) }
        val mi = prefs.getI("prayerMethod", -1)
        spin(box, listOf(t("Method: usual for the city", "الطريقة: المعتادة للمدينة")) + Prayer.methods.map { if (L.ar) it.ar else it.name }, mi + 1) { prefs.putI("prayerMethod", it - 1); Reminders.syncPrayer(this); showTab(tab) }
        toggle(box, t("Hanafi Asr (later Asr)", "العصر حنفي (متأخر)"), "prayerHanafi", false) { Reminders.syncPrayer(this); showTab(tab) }
        toggle(box, t("Remind me at each prayer (notification + she says it)", "ذكّرني عند كل صلاة (إشعار وتقولها)"), "prayerRemind", false) { Reminders.syncPrayer(this); showTab(tab) }
        if (prefs.getB("prayerRemind", false)) spin(box, listOf(t("At the time", "بوقت الأذان"), t("5 minutes before", "قبل 5 دقايق"), t("10 minutes before", "قبل 10 دقايق"), t("15 minutes before", "قبل 15 دقيقة")),
            listOf(0, 5, 10, 15).indexOf(prefs.getI("prayerEarly", 0)).coerceAtLeast(0)) { prefs.putI("prayerEarly", listOf(0, 5, 10, 15)[it]); Reminders.syncPrayer(this); showTab(tab) }
        val now = java.time.ZonedDateTime.now()
        body(box, Prayer.answer(Prayer.Ask.TIMES, cityIdx, mi, prefs.getB("prayerHanafi", false), now, L.ar), 14f, Night.white)
        body(box, Prayer.answer(Prayer.Ask.QIBLA, cityIdx, mi, false, now, L.ar), 14f, Night.white)
        body(box, Prayer.answer(Prayer.Ask.HIJRI, cityIdx, mi, false, now, L.ar), 14f, Night.white)
    }

    internal fun companions(parent: LinearLayout) {
        val box = section(t("CHARACTERS", "الشخصيات"))
        note(box, t("A companion is a different character to talk to: its own name, personality, greetings and wake names. Her safety lines still apply, and a pack is data only. On the phone her picture is Capri, or Johnny in 3D when you wear him. Packs made on the PC (.capri-companion) work here too.",
            "الرفيق شخصية ثانية تحكي وياها: اسمها وشخصيتها وتحياتها وأسماء النداء. خطوط الأمان تبقى شغالة والحزمة بيانات فقط. على الجوال شكلها كابري، أو جوني ثلاثي الأبعاد لما تلبسه. حزم البيسي (.capri-companion) تشتغل هنا بعد."))
        val wornPack = CompanionStore.worn(this, prefs)
        note(box, t("Each character keeps its own chat and notes: what you tell one, the others never read. Switching saves the one you leave and brings back the one you pick.", "كل شخصية تحتفظ بمحادثتها وملاحظاتها: اللي تقوله لوحدة ما تقرأه الثانية. التبديل يحفظ اللي تتركها ويرجع اللي تختارها."))
        if (!Characters.JOHNNY_READY) body(box, t("COMING SOON: Johnny, a second character with his own personality. Being finished.", "قريباً: جوني، شخصية ثانية بشخصيتها. قيد التجهيز."), 14f, Night.rose)
        note(box, t("Each character also keeps its own voice (pitch, speed, effects, chosen voices): change them while you wear him and they stay his. Johnny starts lower and slower; pick any voice you own or are licensed to use in the Voice tab.", "كل شخصية تحتفظ بصوتها بعد (النبرة والسرعة والمؤثرات والأصوات المختارة): غيّرها وهو لابسته وتبقى له. جوني يبدأ بصوت أخشن وأبطأ؛ واختار أي صوت تملكه أو مرخّص لك في تبويب الصوت."))
        val johnnyFace = try { android.graphics.BitmapFactory.decodeStream(assets.open("looks/johnny/portrait.webp")) } catch (e: Throwable) { null }
        val capriAbout = t("The original. Warm, playful, yours.", "الأساسية. دافية ومرحة وإلج.")
        characterCard(box, "Capri", capriAbout, standingPicture(""), wornPack == null) {
            if (wornPack != null) shelfPreview("", "Capri", capriAbout, null) { CharacterSetup.wear(this, prefs, ""); toast(t("Capri is back.", "رجعت كابري.")); showTab(tab) }
        }
        val johnnyAbout = t("Loud, blunt, loyal. Has his own voice and a 3D body.", "صاخب وصريح ووفي. له صوته وجسمه ثلاثي الأبعاد.")
        if (Characters.JOHNNY_READY) characterCard(box, "Johnny", johnnyAbout, johnnyFace, wornPack?.id == Characters.JOHNNY_ID) {
            if (wornPack?.id != Characters.JOHNNY_ID) {
                val johnny = CompanionStore.installed(this).firstOrNull { it.id == Characters.JOHNNY_ID }
                shelfPreview(Characters.JOHNNY_ID, "Johnny", johnnyAbout, johnny) { CharacterSetup.wear(this, prefs, Characters.JOHNNY_ID); toast(t("Johnny is here instead of Capri.", "جوني هنا بدل كابري.")); showTab(tab) }
            }
        }
        if (wornPack?.id == Characters.JOHNNY_ID) {
            btn(box, t("OPEN JOHNNY IN 3D", "افتح جوني ثلاثي الأبعاد"), true) { startActivity(Intent(this, Johnny3DActivity::class.java)) }
            Johnny3D.moveLight(prefs)
            note(box, t("3D detail (Auto takes High on a strong phone; on Auto the floating body stays at Medium) and smoothness", "دقة الثلاثي الأبعاد (التلقائي ياخذ العالية على الجوال القوي؛ وعلى التلقائي الجسم العايم يبقى متوسط) والسلاسة"))
            val details = listOf("auto", "low", "medium", "high")
            spin(box, listOf(t("Auto", "تلقائي"), t("Low", "منخفضة"), t("Medium", "متوسطة"), t("High", "عالية")), details.indexOf(prefs.getS("j3dQuality", "auto")).coerceAtLeast(0)) { prefs.putS("j3dQuality", details[it]) }
            note(box, t("Size of the floating 3D body", "حجم الجسم العايم"))
            spin(box, listOf(t("Normal", "عادي"), t("Large", "كبير"), t("Very large", "كبير جدا")), prefs.getI("j3dSize", 0).coerceIn(0, 2)) { prefs.putI("j3dSize", it) }
            val fpsList = listOf(12, 24, 30)
            spin(box, fpsList.map { "$it FPS" }, fpsList.indexOf(prefs.getI("j3dFps", 24)).coerceAtLeast(0)) { prefs.putI("j3dFps", fpsList[it]) }
            toggle(box, t("Sunglasses on", "النظارة لابسها"), "j3dGlasses", true)
            toggle(box, t("He plays guitar while idle", "يعزف جيتار وهو واقف"), "j3dGuitar", false)
            toggle(box, t("A gesture now and then while idle", "يتحرك حركة كل شوي وهو واقف"), "j3dIdle", true)
            note(box, t("Lighting", "الإضاءة"))
            spin(box, listOf(t("Cinema", "سينمائية"), t("Studio", "استوديو"), t("Neon (matches the app)", "نيون (يناسب التطبيق)"), t("Sunset", "غروب"), t("Moonlight", "ضوء القمر")), prefs.getI("j3dLight", 0).coerceIn(0, 4)) { prefs.putI("j3dLight", it) }
            toggle(box, t("Floating Johnny is the 3D body (off = the flat picture)", "جوني العايم يكون الجسم الثلاثي الأبعاد (إذا طافي: الصورة المسطحة)"), "j3dFloat", true) {
                try { if (CapriService.running) startForegroundService(Intent(this, CapriService::class.java).setAction(CapriService.ACT_CHARACTER).putExtra("hello", false)) } catch (e: Throwable) { Swallow.note(e) }
            }
        }
        for (p in CompanionStore.installed(this).filter { it.id != Characters.JOHNNY_ID || !Characters.JOHNNY_READY }) {
            characterCard(box, p.name, p.about, standingPicture(p.id), wornPack?.id == p.id) {
                if (wornPack?.id != p.id) shelfPreview(p.id, p.name, p.about, p) {
                    CharacterSetup.wear(this, prefs, p.id)
                    toast(p.name + t(" is here instead of Capri.", " بدل كابري.")); showTab(tab)
                }
            }
            btn(box, t("SAVE ", "احفظ ") + p.name + t(" TO DOWNLOADS", " بالتنزيلات")) { exportCompanion(p) }
            btn(box, t("REMOVE ", "احذف ") + p.name) {
                if (wornPack?.id == p.id) { CharacterSetup.wear(this, prefs, "") }
                CompanionStore.delete(this, p.id); showTab(tab)
            }
        }
        for (s in Companions.samples) {
            val sp = Companions.parse(s.json, s.personality)
            if (CompanionStore.installed(this).none { it.id == sp.id }) btn(box, t("ADD THE SAMPLE: ", "أضف النموذج: ") + sp.name) {
                CompanionStore.save(this, sp, s.json, s.personality); showTab(tab)
            }
        }
        btn(box, t("MAKE A COMPANION", "سوّ رفيق"), true) { companionMaker() }
    }

    /** A character as a card: picture, name, a line about it, and a clear WORN / WEAR mark (like the PC version's character list). */
    private fun characterCard(box: LinearLayout, name: String, about: String, portrait: android.graphics.Bitmap?, worn: Boolean, wear: () -> Unit) {
        val row = LinearLayout(this); row.orientation = LinearLayout.HORIZONTAL; row.gravity = Gravity.CENTER_VERTICAL
        row.setPadding(dp(10), dp(10), dp(10), dp(10))
        row.background = android.graphics.drawable.GradientDrawable().apply {
            setColor(Night.alpha(Night.ground, 235)); setStroke(dp(if (worn) 2 else 1), Night.alpha(if (worn) Night.cyan else Night.rose, if (worn) 255 else 120)); cornerRadius = dp(10).toFloat()
        }
        val face = android.widget.ImageView(this)
        face.contentDescription = t("Portrait of $name", "صورة $name")
        face.scaleType = android.widget.ImageView.ScaleType.FIT_CENTER
        if (portrait != null) face.setImageBitmap(portrait) else face.setBackgroundColor(Night.alpha(Night.rose, 90))
        row.addView(face, LinearLayout.LayoutParams(dp(64), dp(64)))
        val col = LinearLayout(this); col.orientation = LinearLayout.VERTICAL; col.setPadding(dp(12), 0, dp(8), 0)
        val n = TextView(this); n.text = name.uppercase(); n.typeface = tfBold; n.textSize = 17f; n.setTextColor(Night.white)
        val a = TextView(this); a.text = about; a.textSize = 12f; a.setTextColor(Night.alpha(Night.white, 190))
        col.addView(n); col.addView(a)
        row.addView(col, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        val mark = TextView(this); mark.text = if (worn) t("WORN", "لابسها") else t("LOOK", "شوف"); mark.typeface = tfBold; mark.textSize = 12f
        mark.setTextColor(if (worn) Night.cyan else Night.white); mark.setPadding(dp(10), dp(8), dp(10), dp(8))
        row.addView(mark)
        row.setOnClickListener { wear() }
        box.addView(row, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { setMargins(0, dp(6), 0, dp(6)) })
    }

    internal fun exportCompanion(p: Companions.Pack) {
        val bytes = CompanionStore.zip(this, p.id)
        if (bytes == null) { toast(t("Couldn't read it.", "ما قدرت أقرأه.")); return }
        if (android.os.Build.VERSION.SDK_INT < 29) { toast(t("Saving to Downloads needs Android 10 or newer.", "الحفظ بالتنزيلات يحتاج أندرويد 10 أو أحدث.")); return }
        try {
            val cv = android.content.ContentValues().apply {
                put(android.provider.MediaStore.Downloads.DISPLAY_NAME, p.id + Companions.EXT)
                put(android.provider.MediaStore.Downloads.MIME_TYPE, "application/zip")
                put(android.provider.MediaStore.Downloads.RELATIVE_PATH, android.os.Environment.DIRECTORY_DOWNLOADS)
            }
            val u = contentResolver.insert(android.provider.MediaStore.Downloads.EXTERNAL_CONTENT_URI, cv)
            if (u == null) { toast(t("Couldn't save it.", "ما قدرت أحفظه.")); return }
            contentResolver.openOutputStream(u)?.use { it.write(bytes) }
            toast(t("Saved in Downloads: ", "انحفظ بالتنزيلات: ") + p.id + Companions.EXT)
        } catch (e: Exception) { toast(t("Couldn't save it.", "ما قدرت أحفظه.")) }
    }

    internal fun companionMaker() {
        fun field(hint: String, text: String, multi: Boolean = false) = EditText(this).apply {
            setHint(hint); setText(text); setTextColor(Night.white); setHintTextColor(Night.faint); textSize = 14f
            if (multi) { setSingleLine(false); minLines = 4; gravity = Gravity.TOP }
        }
        val col = LinearLayout(this); col.orientation = LinearLayout.VERTICAL; col.setPadding(dp(18), dp(8), dp(18), 0)
        val tpl = Companions.templates
        val name = field(t("Name", "الاسم"), "")
        val wake = field(t("Other names that wake it (commas)", "أسماء ثانية تناديه (بفواصل)"), "")
        val kind = Spinner(this)
        kind.adapter = ArrayAdapter(this, android.R.layout.simple_spinner_dropdown_item, tpl.map { if (L.ar) it.nameAr else it.name })
        val g = tpl[0].greetings.map { field(t("Greeting", "تحية"), it) }
        val text = field(t("Personality", "الشخصية"), tpl[0].text, true)
        kind.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onItemSelected(a: AdapterView<*>?, v: View?, i: Int, id: Long) { text.setText(tpl[i].text); for (k in 0..2) g[k].setText(tpl[i].greetings[k]) }
            override fun onNothingSelected(a: AdapterView<*>?) {}
        }
        for (v in listOf<View>(name, wake, kind) + g + text) col.addView(v)
        val sv = ScrollView(this); sv.addView(col)
        AlertDialog.Builder(this, android.R.style.Theme_DeviceDefault_Dialog_Alert).setTitle(t("Make a companion", "سوّ رفيق")).setView(sv)
            .setNegativeButton(t("Cancel", "إلغاء"), null)
            .setPositiveButton(t("Make and wear", "سوّه والبسه")) { _, _ ->
                try {
                    val n = name.text.toString().trim()
                    val personality = text.text.toString().replace("{name}", n)
                    val json = Companions.json(n, wake.text.toString().split(',', '\u060C').map { it.trim() }.filter { it.isNotEmpty() }, g.map { it.text.toString().trim() }, 2, 1.1)
                    val p = Companions.parse(json, personality)
                    CompanionStore.save(this, p, json, personality)
                    CharacterSetup.wear(this, prefs, p.id)
                    toast(p.name + t(" is here instead of Capri.", " بدل كابري.")); showTab(tab)
                } catch (e: Companions.Bad) { toast(e.message ?: "") }
            }.show()
    }

    // Everything installed in one place, so anything you do not want can be taken off and anything you want stays.
    internal fun myLibrary(parent: LinearLayout) {
        val box = section(t("MY LIBRARY (installed)", "مكتبتي (المثبّت)"))
        val mods = Mods.installed(this)
        val skins = Skins.installed(this)
        val packs = CompanionStore.installed(this)
        val act = Mods.active(prefs)
        val onSkins = Skins.on(prefs)
        val worn = CompanionStore.worn(this, prefs)
        if (mods.isEmpty() && skins.isEmpty() && packs.isEmpty()) {
            note(box, t("Nothing installed yet. Mods, skins and companions you add show up here, with a button to remove each one.", "ما في شي مثبّت للحين. اللي تضيفه من مودات وسكنات ورفقاء يطلع هنا وجنبه زر حذف."))
            return
        }
        note(box, t("Press REMOVE on what you do not want. What you leave stays installed. Turn things on or off in the cards below.", "اضغط حذف على اللي ما تبيه، واللي تتركه يبقى. التشغيل والإيقاف من البطاقات تحت."))
        fun row(kind: String, name: String, status: String, remove: () -> Unit) {
            val r = LinearLayout(this); r.orientation = LinearLayout.HORIZONTAL; r.gravity = Gravity.CENTER_VERTICAL; r.setPadding(0, dp(4), 0, dp(4))
            val c = LinearLayout(this); c.orientation = LinearLayout.VERTICAL
            val n = TextView(this); n.text = name; n.typeface = tfBold; n.textSize = 14f; n.setTextColor(Night.white)
            val k = tagLine(kind + (if (status.isNotEmpty()) "  \u00B7  " + status else ""), if (status.isNotEmpty()) Night.alpha(Night.rose, 235) else Night.alpha(Night.cyan, 200))
            c.addView(n); c.addView(k)
            r.addView(c, LinearLayout.LayoutParams(0, -2, 1f))
            val b = btn(null, t("REMOVE", "حذف")) {
                darkDialog(AlertDialog.Builder(this, android.R.style.Theme_DeviceDefault_Dialog_Alert).setTitle(t("Remove it?", "تحذفه؟")).setMessage(name)
                    .setPositiveButton(t("REMOVE", "حذف")) { _, _ -> remove(); toast(t("Removed: ", "انحذف: ") + name); showTab(tab) }.setNegativeButton(t("KEEP", "خلّه"), null).create())
            }
            r.addView(b, LinearLayout.LayoutParams(-2, -2))
            box.addView(r)
        }
        for (m in mods) row(t("SETTINGS MOD", "مود إعدادات"), m.title(L.ar), if (m.id == act) t("ON", "شغّال") else "") { if (m.id == act) Mods.disable(prefs); Mods.delete(this, m.id) }
        for (s in skins) row(if (s.accessory) t("ACCESSORY", "إكسسوار") else t("SKIN", "سكن"), s.name, if (s.id in onSkins) t("ON", "شغّال") else "") { Skins.remove(this, prefs, s.id) }
        for (p in packs) row(t("COMPANION", "رفيق"), p.name, if (worn?.id == p.id) t("WORN", "ملبوس") else "") {
            if (worn?.id == p.id) { CharacterSetup.wear(this, prefs, "") }
            CompanionStore.delete(this, p.id)
        }
        if (mods.size + skins.size + packs.size > 1) btn(box, t("REMOVE EVERYTHING THAT IS OFF", "احذف كل اللي مو شغّال")) {
            darkDialog(AlertDialog.Builder(this, android.R.style.Theme_DeviceDefault_Dialog_Alert).setTitle(t("Remove all that are off?", "تحذف كل اللي مو شغّال؟"))
                .setMessage(t("Mods, skins and companions that are not on or worn are deleted. The ones in use stay.", "المودات والسكنات والرفقاء اللي مو شغّالين تنحذف، واللي بالاستعمال يبقون."))
                .setPositiveButton(t("REMOVE", "حذف")) { _, _ ->
                    for (m in mods) if (m.id != act) Mods.delete(this, m.id)
                    for (s in skins) if (s.id !in onSkins) Skins.remove(this, prefs, s.id)
                    for (p in packs) if (worn?.id != p.id) CompanionStore.delete(this, p.id)
                    showTab(tab)
                }.setNegativeButton(t("CANCEL", "إلغاء"), null).create())
        }
    }

    // Her GIFs (the desktop's Mainframe > HABITS > Her GIFs): saved ones play in her speech bubble when she sends one.
    internal fun gifsSection(parent: LinearLayout) {
        val box = section(t("HER GIFS", "جيفاتها"))
        val dir = java.io.File(filesDir, "gifs")
        val have = Gifs.names(dir)
        note(box, t("GIFs you save here play in her speech bubble. Say \"send me a gif\" or \"send the cat gif\", or she picks one herself now and then. Up to ${Gifs.MOST}, 8 MB each.", "الجيفات اللي تحفظها هنا تتحرك داخل فقاعة كلامها. قل \"ارسل جيف\" أو \"send the cat gif\"، أو هي تختار واحد من وقت لوقت. لين ${Gifs.MOST}، وكل واحد لين ٨ ميجا."))
        for (n in have) {
            val r = LinearLayout(this); r.orientation = LinearLayout.HORIZONTAL; r.gravity = Gravity.CENTER_VERTICAL
            val tv = TextView(this); tv.text = n; tv.typeface = tfBold; tv.textSize = 14f; tv.setTextColor(Night.white)
            r.addView(tv, LinearLayout.LayoutParams(0, -2, 1f))
            r.addView(btn(null, t("SEND", "ارسل")) { if (CapriService.running) startService(Intent(this, CapriService::class.java).setAction(CapriService.ACT_SAY).putExtra("text", "send the $n gif")) else toast(t("Wake her first (the START button on HOME).", "صحّيها أول (زر البدء بالرئيسية).")) }, LinearLayout.LayoutParams(-2, -2))
            r.addView(btn(null, t("REMOVE", "حذف")) { Gifs.remove(dir, n); showTab(tab) }, LinearLayout.LayoutParams(-2, -2))
            box.addView(r)
        }
        btn(box, t("ADD A GIF", "أضف جيف")) {
            startActivityForResult(Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("image/gif"), 21)
        }
    }

    internal fun modsGallery() {
        val box = section(t("MODS", "المودات"))
        note(box, t("A mod changes how she looks, sounds and talks, and turning it off puts your old settings back. Mods are data only: they can never carry code, keys or permissions. One mod is on at a time.",
            "المود يغيّر شكلها وصوتها وطريقة كلامها، وإذا طفّيته ترجع إعداداتك القديمة. المودات بيانات فقط: ما تحمل كود ولا مفاتيح ولا صلاحيات. مود واحد يشتغل بنفس الوقت."))
        toggle(box, t("Prayer times, qibla and Hijri date (optional)", "مواقيت الصلاة والقبلة والتاريخ الهجري (اختياري)"), "faith", Faith.on(prefs)) { on ->
            if (!on) Reminders.syncPrayer(this)
            showTab(tab)
        }
        if (Faith.on(prefs)) prayer(box)
        myLibrary(box)
        gifsSection(box)
        shardSection(box)
        companions(box)
        val act = Mods.active(prefs)
        if (act.isNotEmpty()) note(box, t("Mod on: ", "المود المفعّل: ") + (Mods.all(this).firstOrNull { it.id == act }?.title(L.ar) ?: act))
        for (m in Mods.all(this)) modCard(box, m, m.id == act)
        btn(box, t("IMPORT A MOD, LOOK OR SKIN (.json / .capri / .capri-skin)", "استيراد مود أو شكل أو سكن (.json / .capri / .capri-skin)"), true) {
            startActivityForResult(Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("*/*"), 7)
        }
        btn(box, t("COPY A MOD TEMPLATE TO MAKE MY OWN", "انسخ قالب مود أسوي مودي")) { clip(Mods.template()); toast(t("Copied. Edit it, save it as a .json file, then import it.", "تم النسخ. عدّله واحفظه ملف .json وبعدين استورده.")) }
        modBrowser()
        val skins = Skins.installed(this)
        if (skins.isNotEmpty()) {
            val onList = Skins.on(prefs)
            note(box, t("Skins stack, newest on top. Turn one off and on again to move it to the top. Restart her to see changes.", "السكنات تتراكم، الأحدث فوق. طفّيه وشغّله عشان ينتقل فوق. أعد تشغيلها عشان تبان التغييرات."))
            for (sk in skins) {
                val pos = onList.indexOf(sk.id)
                val label = (if (pos >= 0) "[" + (pos + 1) + "] " else "[ ] ") + sk.name + (if (sk.accessory) t("  (accessory)", "  (إكسسوار)") else "")
                btn(box, label, pos >= 0) { Skins.toggle(this, prefs, sk.id); toast(t("Done. Restart her to see it.", "تم. أعد تشغيلها عشان تشوفه.")); showTab(tab) }
                    .setOnLongClickListener { Skins.remove(this, prefs, sk.id); toast(t("Skin removed.", "انحذف السكن.")); showTab(tab); true }
            }
            note(box, t("Hold a skin's button to remove it.", "اضغط مطوّلاً على زر السكن لحذفه."))
        }
        if (CustomLook.active(this)) {
            note(box, t("Custom look in use: ", "شكل مخصص مستخدم: ") + CustomLook.name(this))
            btn(box, t("REMOVE THE CUSTOM LOOK", "احذف الشكل المخصص")) { CustomLook.remove(this); toast(t("Look removed. Restart her.", "انحذف الشكل. أعد تشغيلها.")); showTab(tab) }
        }
    }


    // ---- GAMES ----


    // ---- HANDS ----


    // ---- MORE ----

    internal val brainLast: String get() = CapriService.lastBrain


    internal fun clip(s: String) {
        (getSystemService(CLIPBOARD_SERVICE) as ClipboardManager).setPrimaryClip(ClipData.newPlainText("Capri settings", s))
    }

    // ---- start / stop and bits ----

    internal fun toggleService() {
        if (CapriService.running) {
            stopService(Intent(this, CapriService::class.java))
        } else {
            if (!Settings.canDrawOverlays(this)) {
                toast(t("Allow floating over apps first.", "اسمح بالظهور فوق التطبيقات أول."))
                startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName")))
                return
            }
            startForegroundService(Intent(this, CapriService::class.java))
        }
        page.postDelayed({ refresh() }, 800)
    }

    internal fun refresh() {
        for (r in refreshers) r()
        val on = CapriService.running
        statusDot.text = if (on) "\u25CF " + t("AWAKE", "صاحية") else "\u25CB " + t("ASLEEP", "نايمة")
        statusDot.setTextColor(if (on) Night.cyan else muted)
        if ((statusDot.getTag(0x7f0a0002) != null) != on) Fx.heartbeat(statusDot, on)
    }

    internal var autoRebindTried = false

    // Once after an update: what is new, in a dialog (the same text lives under Settings > WHAT'S NEW).
    internal var safeNeeded = false
    // The app died several times in a row: offer to put the ordinary settings aside (keys and choices stay), like the PC version's recovery.
    internal fun offerSafeMode(): Boolean {
        if (!safeNeeded || isFinishing) return false
        safeNeeded = false
        android.app.AlertDialog.Builder(this)
            .setTitle(t("Capri keeps crashing", "كابري يتعطل كل شوي"))
            .setMessage(t("She closed on you several times in a row. I can put your ordinary settings aside (saved to a backup file) and start clean. Your keys, provider and language stay.", "سكّر عليك كذا مرة ورا بعض. أقدر أحط إعداداتك العادية على جنب (تنحفظ بملف نسخة احتياطية) وأبدأ نظيف. مفاتيحك والمزوّد واللغة تبقى."))
            .setPositiveButton(t("START CLEAN", "ابدأ نظيف")) { _, _ -> val n = prefs.safeReset(this); CrashLog.forgetLoop(this); toast(t("Done: $n settings put aside.", "تم: $n إعداد انحطّ على جنب.")); recreate() }
            .setNegativeButton(t("KEEP SETTINGS", "خلّ الإعدادات")) { _, _ -> CrashLog.forgetLoop(this) }
            .show()
        return true
    }

    internal fun showNewsOnce() {
        val seen = prefs.getI("newsSeen", 0)
        val due = WhatsNew.due(seen, freshInstall)
        if (seen != WhatsNew.VERSION) prefs.putI("newsSeen", WhatsNew.VERSION)
        if (!due || isFinishing) return
        showNewsNow()
    }

    internal fun showNewsNow() {
        if (isFinishing) return
        val tv = TextView(this); tv.text = WhatsNew.text(L.ar); tv.typeface = tfBody; tv.textSize = 14f; tv.setTextColor(text)
        tv.setPadding(dp(20), dp(8), dp(20), dp(8)); tv.setLineSpacing(0f, 1.15f)
        val sv = ScrollView(this); sv.addView(tv)
        try {
            android.app.AlertDialog.Builder(this, android.R.style.Theme_DeviceDefault_Dialog_Alert).setTitle(t("What's new", "الجديد في التحديث"))
                .setView(sv).setPositiveButton(t("Got it", "تمام"), null).show()
        } catch (e: Exception) { Swallow.note(e) }
    }

    override fun onResume() {
        super.onResume()
        refresh()
        page.post { if (!offerSafeMode()) showNewsOnce() }
        page.post { checkTextSizeTrial() }
        page.post { sendFirstJob() }
        // switched on in settings but never connected (after an update, or a stopped service): reconnect by itself
        if (!autoRebindTried && CapriAccess.instance == null && CapriAccess.enabledInSettings(this)) {
            autoRebindTried = true   // once per launch, and only after giving Android a few seconds to connect it on its own
            page.postDelayed({ if (CapriAccess.instance == null) { CapriAccess.rebind(this); page.postDelayed({ refresh() }, 2500) } }, 6000)
        }
        val crash = CrashLog.unseen(this)
        if (crash != null) {
            CrashLog.markSeen(this)
            android.app.AlertDialog.Builder(this, android.R.style.Theme_DeviceDefault_Dialog_Alert)
                .setTitle(t("Capri hit a problem last time", "كابري واجه مشكلة المرة الماضية"))
                .setMessage(crash.take(1500))
                .setPositiveButton(t("Copy", "نسخ")) { _, _ -> clip(crash); toast(t("Copied.", "تم النسخ.")) }
                .setNegativeButton(t("Close", "إغلاق"), null).show()
        }
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        refresh()
    }

    @Deprecated("Deprecated in Java")
    // The job picked at the end of the first-run screens: done once her brain is ready and she is on screen.
    internal fun sendFirstJob() {
        val job = prefs.getS("firstJob", "")
        if (job.isBlank() || !CapriService.running) return
        if (!(try { Brain(this, prefs).anyReady() } catch (e: Throwable) { false })) return
        prefs.putS("firstJob", "")
        startService(Intent(this, CapriService::class.java).setAction(CapriService.ACT_SAY).putExtra("text", job))
    }

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == 99) { recreate(); return }
        if (requestCode == 31) {
            val u = if (resultCode == RESULT_OK) data?.data else null
            if (u != null) {
                try { contentResolver.takePersistableUriPermission(u, Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION) } catch (e: Exception) { Swallow.note(e) }
                prefs.putS("codeTree", u.toString()); toast(t("Project folder saved.", "انحفظ مجلد المشروع.")); showTab(tab)
            }
            return
        }
        if (requestCode == 41) { if (resultCode == RESULT_OK) data?.data?.let { miniAppPicked(it) }; return }
        if (requestCode == 77) {
            val u = if (resultCode == RESULT_OK) data?.data else null
            if (u != null) startActivity(Intent(this, MangaActivity::class.java).setAction(Intent.ACTION_SEND).setType("image/*").putExtra(Intent.EXTRA_STREAM, u).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION))
            return
        }
        if (requestCode == 21 && resultCode == RESULT_OK) {
            val u = data?.data ?: return
            try {
                var shown = "gif.gif"
                contentResolver.query(u, arrayOf(android.provider.OpenableColumns.DISPLAY_NAME), null, null, null)?.use { if (it.moveToFirst()) shown = it.getString(0) ?: shown }
                val bytes = contentResolver.openInputStream(u)?.use { it.readBytes().takeIf { b -> b.size <= Gifs.MOST_BYTES + 1 } }
                if (bytes == null) { toast(shown + t(" is over 8 MB.", " أكبر من ٨ ميجا.")); return }
                val r = Gifs.save(java.io.File(filesDir, "gifs"), shown, bytes)
                toast(if (r.name != null) t("Saved: ", "انحفظ: ") + r.name else r.why ?: "")
                showTab(tab)
            } catch (e: Exception) { toast(t("I couldn't read that file.", "ما قدرت أقرأ الملف.")) }
            return
        }
        if (requestCode == 9 && resultCode == RESULT_OK) {
            val u = data?.data ?: return
            try { contentResolver.openOutputStream(u)?.use { it.write(prefs.dump(false).toByteArray()) }; toast(t("Backup saved.", "انحفظت النسخة.")) } catch (e: Exception) { toast(t("Couldn't save it.", "ما قدرت أحفظ.")) }
            return
        }
        if (requestCode == 10 && resultCode == RESULT_OK) {
            val u = data?.data ?: return
            try {
                val txt = contentResolver.openInputStream(u)?.bufferedReader()?.use { it.readText().take(200_000) } ?: return
                prefs.restore(txt); toast(t("Settings loaded.", "انحمّلت الإعدادات.")); showTab(tab)
            } catch (e: Exception) { toast(t("That isn't a Capri backup.", "هذا مو ملف نسخة من كابري.")) }
            return
        }
        if (requestCode == 8 && resultCode == RESULT_OK) {
            val u = data?.data ?: return
            try {
                val name = contentResolver.query(u, arrayOf(android.provider.OpenableColumns.DISPLAY_NAME), null, null, null)?.use { if (it.moveToFirst()) it.getString(0) else null } ?: "notes"
                val txt = DocText.read(this, u, name) ?: return
                GameSkills.add(this, txt)?.let { sn -> toast(t("Game skill added: $sn", "انضافت مهارة لعبة: $sn")); showTab(tab); return }
                val n = Knowledge.add(this, name.take(40), txt)
                toast(if (n > 0) t("Added: $name", "انضاف: $name") else t("That file has no text, or I couldn't lock it.", "الملف ما فيه نص، أو ما قدرت أقفله."))
                showTab(tab)
            } catch (e: Exception) { toast(t("Couldn't read that file.", "ما قدرت أقرأ الملف.")) }
            return
        }
        if (requestCode != 7 || resultCode != RESULT_OK) return
        val uri = data?.data ?: return
        try {
            val head = contentResolver.openInputStream(uri)?.use { val b = ByteArray(2); if (it.read(b) == 2) String(b, Charsets.ISO_8859_1) else "" } ?: ""
            if (head == "PK") {
                val all = contentResolver.openInputStream(uri)!!.use { it.readBytes() }
                if (all.size <= Shard.MAX_FILE && Shard.isShard(all)) { askShard(all); return }
                try {
                    val pk = contentResolver.openInputStream(uri)!!.use { CompanionStore.install(this, it) }
                    toast(t("Companion added: ", "انضاف الرفيق: ") + pk.name); showTab(tab); return
                } catch (e: Companions.Bad) { if (e.message?.contains("missing") != true) { toast(e.message ?: ""); return } }
                // a .capri-skin (skin.json + strips) goes on her as a layer; otherwise it is a .capri look made in the desktop editor
                val skin = Skins.install(this, prefs, uri)
                if (skin != null) {
                    toast(t("Skin on: ", "انلبس السكن: ") + skin)
                    if (CapriService.running) { stopService(Intent(this, CapriService::class.java)); page.postDelayed({ startForegroundService(Intent(this, CapriService::class.java)) }, 700) }
                    showTab(tab)
                    return
                }
                val n = CustomLook.install(this, uri)
                toast(t("Look loaded: ", "انحمّل الشكل: ") + n + t(" (restart her to see it)", " (أعد تشغيلها عشان يبان)"))
                if (CapriService.running) { stopService(Intent(this, CapriService::class.java)); page.postDelayed({ startForegroundService(Intent(this, CapriService::class.java)) }, 700) }
                showTab(tab)
                return
            }
            val txt = contentResolver.openInputStream(uri)?.bufferedReader()?.use { val buf = CharArray(20_001); val n = it.read(buf); String(buf, 0, n.coerceAtLeast(0)) } ?: return
            val mod = Mods.parse(txt)
            if (mod == null || !Mods.save(this, mod, txt)) { toast(t("That isn't a valid mod file.", "هذا مو ملف مود صحيح.")); return }
            toast(t("Mod added: ", "انضاف المود: ") + mod.name + t(". Turn it on in the list.", ". فعّله من القائمة."))
            showTab(tab)
            showTab(tab)
        } catch (e: Exception) {
            toast(t("That isn't a valid mod file.", "هذا مو ملف مود صحيح."))
        }
    }
}
