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
    private lateinit var prefs: Prefs
    private var freshInstall = false
    private lateinit var page: LinearLayout
    private lateinit var tabBar: LinearLayout
    private var tab = 0
    private val refreshers = ArrayList<() -> Unit>()
    private lateinit var statusDot: TextView
    private lateinit var scroller: ScrollView
    private lateinit var searchBar: EditText
    private var searchIdx: List<SearchHit>? = null
    private var pendingJump: String? = null

    class SearchHit(val tab: Int, val tabName: String, val raw: String, val title: String, val text: String)

    private var urlE: EditText? = null
    private var keyE: EditText? = null
    private var modelE: EditText? = null
    private var voiceNameE: EditText? = null
    private var voiceModelE: EditText? = null
    private var voiceUrlE: EditText? = null
    private var sttUrlE: EditText? = null
    private var sttModelE: EditText? = null
    private var dlStatus: TextView? = null
    private var heroSprite: SpriteView? = null

    // palette
    private val bg = Night.ground
    private val panel = Night.field
    private val edge = Night.edge
    private val cyan = Night.cyan
    private val yellow = Night.amber
    private val text = Night.white
    private val muted = Night.faint
    private val accent get() = Themes.accent(prefs)

    private lateinit var tfTitle: Typeface
    private lateinit var tfMono: Typeface
    private lateinit var tfBody: Typeface
    private lateinit var tfBold: Typeface

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()
    private fun t(en: String, ar: String) = L.t(en, ar)
    private fun font(name: String, fallback: Typeface) = try { Typeface.createFromAsset(assets, "fonts/$name") } catch (e: Exception) { fallback }

    private val tabNames get() = listOf(t("HOME", "الرئيسية"), t("BRAIN", "العقل"), t("VOICE", "الصوت"), t("HER", "هي"), t("GAMES", "الألعاب"), t("HANDS", "اليدين"), t("MORE", "المزيد"))

    // brain tiers, like the desktop's NORMAL / HIGHER / MAX
    private val tier1 = listOf(0, 1, 2, 3, 4, 11, 16, 17, 18)
    private val tier2 = listOf(5, 6, 7, 8, 9, 10, 12, 13, 19, 20, 21, 22, 23, 24)
    private val tierOwn = listOf(15, 25, 26)
    private fun tierOf(i: Int) = when {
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
            tfBody = font("BarlowSemiCondensed-Regular.ttf", Typeface.DEFAULT)
            tfBold = font("BarlowSemiCondensed-SemiBold.ttf", Typeface.DEFAULT_BOLD)
        }
        tab = prefs.getI("lastTab", 0).coerceIn(0, 6)
        window.statusBarColor = Night.ground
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
        rootCol.setPadding(dp(4), 0, dp(4), dp(3))
        setContentView(neonWrap(this, rootCol))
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

    private val tabTitles = ArrayList<String>()

    private fun showTab(i: Int) {
        tab = i
        prefs.putI("lastTab", i)
        tabBar.removeAllViews()
        val glyphs = listOf("\u2302", "\u2726", "\u266A", "\u263A", "\u25B6", "\u2725", "\u2630")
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
        page.removeAllViews()
        tabTitles.clear()
        refreshers.clear()
        urlE = null; keyE = null; modelE = null; heroSprite = null
        when (i) {
            0 -> buildHome()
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

    private var searchMute = false

    private fun closeSearch() {
        searchMute = true
        searchBar.setText("")
        searchMute = false
        searchBar.visibility = View.GONE
        (getSystemService(INPUT_METHOD_SERVICE) as android.view.inputmethod.InputMethodManager).hideSoftInputFromWindow(searchBar.windowToken, 0)
        showTab(tab)
    }

    private fun collectText(v: View, sb: StringBuilder) {
        if (v is TextView) { sb.append(v.text).append('\n'); if (v is EditText && !v.hint.isNullOrEmpty()) sb.append(v.hint).append('\n') }
        if (v is ViewGroup) for (i in 0 until v.childCount) collectText(v.getChildAt(i), sb)
    }

    private fun buildIndex(): List<SearchHit> {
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
                    out.add(SearchHit(n, tabNames[n], raw, head.text.toString().removeSuffix("  +"), sb.toString()))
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

    private fun showSearch(q: String) {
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
    private val advancedSections = setOf(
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

    private fun section(title: String?, open: Boolean = true): LinearLayout {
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
            tabTitles.add(title)
            Fx.glitch(h, resources.displayMetrics.density, 120L + (page.childCount * 45L).coerceAtMost(400L), 300L)
            val base = h.text.toString()
            val key = "fold_" + title
            fun paint(folded: Boolean) {
                h.text = base + (if (folded) "  +" else "  \u2212")
                for (k in 1 until col.childCount) col.getChildAt(k).visibility = if (folded) View.GONE else View.VISIBLE
            }
            h.setOnClickListener {
                val now = !prefs.getB(key, !open)
                prefs.putB(key, now)
                paint(now)
            }
            h.setPadding(0, dp(2), 0, dp(8))
            col.post { paint(prefs.getB(key, !open)) }
        }
        return col
    }

    // A grid of big tap targets, two per row.
    // At the end of every long settings tab: fold every section to a heading, or open them all.
    private fun foldRow() {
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

    private fun tiles(p: LinearLayout, items: List<Triple<String, String, () -> Unit>>) {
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

    private fun heading(p: LinearLayout, s: String): TextView {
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

    private fun body(p: LinearLayout, s: String, size: Float = 15f, color: Int = text, bold: Boolean = false): TextView {
        val v = TextView(this)
        v.text = s
        v.typeface = if (bold) tfBold else tfBody
        v.textSize = size
        v.setTextColor(color)
        v.setPadding(0, dp(3), 0, dp(3))
        p.addView(v)
        return v
    }

    private fun note(p: LinearLayout, s: String) = body(p, s, 13f, muted)

    private fun dots(p: LinearLayout) {
        val v = TextView(this)
        v.text = "\u25AA \u25AA \u25AA \u25AA \u25AA \u25AA \u25AA \u25AA \u25AA \u25AA \u25AA \u25AA \u25AA \u25AA \u25AA \u25AA \u25AA \u25AA"
        v.setTextColor(edge)
        v.textSize = 10f
        v.setPadding(0, dp(6), 0, dp(6))
        v.maxLines = 1
        p.addView(v)
    }

    private fun btn(p: LinearLayout?, s: String, primary: Boolean = false, click: () -> Unit): TextView {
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

    private fun edit(p: LinearLayout, hint: String, value: String, password: Boolean = false, multiline: Boolean = false, onChange: (String) -> Unit): EditText {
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

    private fun toggle(p: LinearLayout, s: String, k: String, default: Boolean, extra: ((Boolean) -> Unit)? = null) {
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
        sw.setOnCheckedChangeListener { v, on -> v.performHapticFeedback(android.view.HapticFeedbackConstants.CLOCK_TICK); prefs.putB(k, on); extra?.invoke(on) }
        row.addView(sw)
        row.setOnClickListener { sw.toggle() }
        p.addView(row)
    }

    // One tap for "accessibility is currently unavailable": revive it, or explain the one-time step that lets her do it herself from then on.
    // The strongest chess engine needs one 40 MB file. It downloads by itself, but this shows what is happening and lets you start it by hand.
    private fun strongEngine() {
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

    private fun fixAccess() {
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

    private fun slider(p: LinearLayout, s: String, k: String, min: Int, max: Int, default: Int) {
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

    private fun spin(p: LinearLayout, items: List<String>, selected: Int, onPick: (Int) -> Unit): Spinner {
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
    private fun radios(p: LinearLayout, items: List<Opt>, selected: Int, onPick: (Int) -> Unit) {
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

    private fun pickDialog(titleText: String, items: List<String>, onPick: (Int) -> Unit) {
        if (items.isEmpty()) { toast(t("Nothing found.", "ما لقيت شي.")); return }
        darkDialog(AlertDialog.Builder(this, android.R.style.Theme_DeviceDefault_Dialog_Alert).setTitle(titleText).setItems(items.toTypedArray()) { _, i -> onPick(i) }.create())
    }

    private fun toast(s: String) {
        val d = resources.displayMetrics.density.toInt().coerceAtLeast(1)
        if (!UiKit.snack(this, s, d, hud(resources.displayMetrics.density, Night.alpha(Night.cyan, 170), 10f, false, Night.alpha(Night.field, 250), Night.alpha(Night.ground, 250)), Night.white))
            Toast.makeText(this, s, Toast.LENGTH_LONG).show()
    }

    private fun bgWork(work: () -> Unit, fail: (String) -> Unit) {
        Thread {
            try { work() } catch (e: Throwable) { runOnUiThread { fail(e.message ?: "error") } }
        }.start()
    }

    private fun openUrl(url: String) = startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))

    private fun notifOk() = Build.VERSION.SDK_INT < 33 || checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
    private fun appsVisible() = try { packageManager.queryIntentActivities(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER), 0).size >= 8 } catch (e: Throwable) { false }

    private fun hasMic() = checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
    private fun askMic() {
        val perms = arrayListOf(Manifest.permission.RECORD_AUDIO)
        if (Build.VERSION.SDK_INT >= 33) perms.add(Manifest.permission.POST_NOTIFICATIONS)
        requestPermissions(perms.toTypedArray(), 1)
    }

    // ---- HOME ----

    // The home screen, built from scratch as a grid of glass cards: hero with her and the greeting, the next prayer, two live numbers, eight shortcuts.
    // A small mono caption in the style of a HUD readout, e.g. "// HOST BOND". Always Latin: it is a tag, not a sentence.
    private fun tagLine(text: String, color: Int = Night.alpha(Night.cyan, 210)): TextView {
        val v = TextView(this); v.text = text; v.typeface = Typeface.MONOSPACE; v.textSize = 10.5f; v.letterSpacing = 0.14f; v.setTextColor(color)
        return v
    }

    // The top status strip of the home screen, like a heads-up display: time, battery, network, whether she is awake. Updates by itself while the tab is shown.
    private fun readoutLine() {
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

    private fun dashboard() {
        val today = java.time.LocalDate.now()
        val hour = java.util.Calendar.getInstance().get(java.util.Calendar.HOUR_OF_DAY)
        val d = resources.displayMetrics.density
        val (c1, c2) = Dash.sky(hour)

        // ---- hero ----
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
        col.addView(tagLine("ARASAKA // CONSTRUCT: CAPRI", Night.alpha(Night.rose, 235)))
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
        val pb = ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal)
        pb.max = 100; pb.progressTintList = ColorStateList.valueOf(Night.white)
        col.addView(pb, LinearLayout.LayoutParams(-1, dp(8)))
        row.addView(col, LinearLayout.LayoutParams(0, -2, 1f))
        hero.addView(row)
        val startBtn = btn(hero, "", true) { toggleService() }
        refreshers.add {
            val on = CapriService.running
            status.text = if (on) t("\u25CF On your screen", "\u25CF على شاشتك") else t("\u25CB Asleep", "\u25CB نايمة")
            status.setTextColor(if (on) Night.cyan else Night.white)
            startBtn.text = if (on) t("STOP CAPRI", "إيقاف كابري") else t("WAKE HER UP", "صحّيها")
            val c = prefs.getI("charm", 0)
            charmLabel.text = t("Bond: ", "العلاقة: ") + Charm.label(c)
            pb.progress = Charm.progress(c)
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
        } catch (e: Throwable) { }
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
    private fun listsCard() {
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

    private fun buildHome() {
        readoutLine()
        dashboard()
        listsCard()

        // MAINFRAME: three bands, the way the desktop version lays out her control panel
        val frame = section(null)
        val bands = listOf(
            "BRAIN" to { Providers.all[prefs.cur].name.substringBefore(" (") + " / " + prefs.model(prefs.cur).substringAfterLast('/').take(22) },
            "VOICE" to { if (prefs.getB("oneVoice", false)) "ONE VOICE" else listOf("PHONE", "GEMINI", "ELEVEN", "OPENAI", "KOKORO", "ARABIC", "FISH").getOrElse(prefs.getI("ttsEngine", 0)) { "PHONE" } },
            "CAPRI" to { Modes.current(prefs).en.take(18).uppercase() + "  //  " + Charm.label(prefs.getI("charm", 0)).uppercase() + "  //  SEC " + prefs.getI("security", 1) })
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
        val stepViews = steps.map { body(setup, "", 15f) }
        dots(setup)
        val next = btn(setup, "", true) { }
        btn(setup, t("RUN THE FIRST-TIME SETUP AGAIN", "شغّل التجهيز الأول من جديد")) { prefs.putB("firstRunDone", false); startActivityForResult(Intent(this, FirstRunActivity::class.java), 99) }
        refreshers.add {
            val firstTodo = steps.indexOfFirst { !it.ok() && !it.optional }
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
        val sizeNames = mapOf(0 to t("as the phone says", "مثل الجوال"), 1 to t("large", "كبير"), 2 to t("extra large", "كبير جدا"), -1 to t("small", "صغير"))
        btn(look, t("TEXT SIZE IN THIS APP: ", "حجم الخط بالتطبيق: ") + sizeNames[prefs.getI("uiScale", 0)]) { prefs.putI("uiScale", UiKit.nextScale(prefs.getI("uiScale", 0))); recreate() }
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

    private fun usageSection() {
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
            val pb = ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal); pb.max = 100; pb.progress = Spend.percentUsed(budget, today.tokens)
            u.addView(pb, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(10)).apply { topMargin = dp(4) })
        }
        btn(u, t("RESET THE COUNTERS", "صفّر العدادات")) {
            prefs.remove("spend"); for (i in Providers.all.indices) { prefs.remove("spendP$i"); prefs.remove("quota$i") }
            showTab(tab)
        }
    }

    private fun buildBrain() {
        val cur = prefs.cur
        val tier = tierOf(cur)
        usageSection()
        val t0 = section(t("BRAIN", "العقل"))
        note(t0, t("Pick one. She can use more than one: any provider you add a key for becomes her backup.", "اختر واحد. تقدر تستخدم أكثر من مزوّد: أي مزوّد تضيف له مفتاح يصير احتياطي."))
        radios(t0, listOf(
            Opt(t("NORMAL", "عادي"), t("Free \u00B7 runs on this phone, no internet", "مجاني \u00B7 يشتغل على الجوال بدون إنترنت"), t("start here", "ابدأ من هنا")),
            Opt(t("HIGHER", "أعلى"), t("Free keys online: Gemini, Groq, NVIDIA...", "مفاتيح مجانية أونلاين: Gemini وGroq وNVIDIA...")),
            Opt(t("MAX", "الأقصى"), t("ChatGPT, Claude, Grok, Mistral...", "ChatGPT وClaude وGrok وMistral...")),
            Opt(t("OWN SERVER", "سيرفرك"), t("Ollama, LM Studio or any OpenAI-style address", "Ollama أو LM Studio أو أي عنوان بنمط OpenAI"))
        ), tier) { n ->
            val target = when (n) { 0 -> Providers.LOCAL; 1 -> tier1[0]; 2 -> tier2[0]; else -> Providers.CUSTOM }
            if (tierOf(prefs.cur) != n) prefs.putI("provider", target)
            showTab(1)
        }

        if (tier == 0) {
            buildOffline()
        } else {
            val list = when (tier) { 1 -> tier1; 2 -> tier2; else -> tierOwn }
            val c = section(t("PROVIDER", "المزوّد"))
            if (list.size > 1) spin(c, list.map { Providers.all[it].name }, list.indexOf(cur).coerceAtLeast(0)) { n ->
                prefs.putI("provider", list[n])
                urlE?.setText(prefs.url(list[n])); keyE?.setText(prefs.key(list[n])); modelE?.setText(prefs.model(list[n]))
            }
            urlE = edit(c, t("Base URL (local server: http://127.0.0.1:11434/v1)", "عنوان المزوّد (للسيرفر المحلي: http://127.0.0.1:11434/v1)"), prefs.url(prefs.cur)) { prefs.putUrl(prefs.cur, it) }
            keyE = edit(c, t("API key (not needed for a local server)", "مفتاح API (ما يلزم للسيرفر المحلي)"), prefs.key(prefs.cur), password = true) { prefs.putKey(prefs.cur, it) }
            modelE = edit(c, t("Model (empty = I pick one)", "الموديل (فاضي = أنا أختار)"), prefs.model(prefs.cur)) { prefs.putModel(prefs.cur, it) }
            btn(c, t("GET A KEY", "احصل على مفتاح")) {
                val kp = Providers.all[prefs.cur].keyPage
                if (kp.isNotEmpty()) openUrl(kp) else toast(t("No key page for this one.", "ما فيه صفحة مفاتيح لهذا المزوّد."))
            }
            btn(c, t("FIND MODELS FOR MY KEY", "ابحث عن موديلات لمفتاحي")) {
                toast(t("Looking...", "أبحث..."))
                val i = prefs.cur
                bgWork({
                    val models = Models.fetch(prefs.url(i), prefs.key(i))
                    runOnUiThread { pickDialog(t("Pick a model", "اختر موديل"), models) { n -> prefs.putModel(i, models[n]); modelE?.setText(models[n]) } }
                }, { e -> toast(t("Couldn't list models: ", "ما قدرت أجيب قائمة الموديلات: ") + e) })
            }
        }

        val noai = section(t("NO AI MODE", "وضع بدون ذكاء اصطناعي"), false)
        note(noai, t("She still opens apps, types, scrolls and sets timers from your commands, and answers chat with a few canned lines. Nothing leaves the phone and nothing costs anything.",
            "تبقى تفتح التطبيقات وتكتب وتسحب وتضبط المؤقتات من أوامرك، وترد على السوالف بكم جملة جاهزة. ما يطلع شي من الجوال وما يكلّف شي."))
        toggle(noai, t("No AI mode", "وضع بدون ذكاء اصطناعي"), "noAI", false)

        val test = section(t("CHECK", "فحص"))
        btn(test, t("TEST THE BRAIN", "جرّب العقل"), true) {
            toast(t("Asking...", "أسأل..."))
            val b = Brain(this, prefs)
            b.ask("Say hi in five words.", true) { r, e ->
                toast(if (r != null) "\u2714 ${b.lastUsed}: " + r.take(120) else "\u2716 " + e)
            }
        }

        val r = section(t("NEVER GO SILENT", "ما تسكت أبداً"), false)
        toggle(r, t("When one provider fails, switch to another that has a key", "إذا تعطّل مزوّد، انتقل لمزوّد ثاني عندك له مفتاح"), "fallback", true)
        toggle(r, t("Use the offline model as a last resort", "استخدم الموديل المحلي كحل أخير"), "offlineFallback", true)
        toggle(r, t("Let offline mode use online brains when the offline model fails (off keeps everything on the phone)", "اسمح للوضع المحلي يستخدم مزوّدات أونلاين إذا فشل الموديل المحلي (إذا طفّيته يبقى كل شي على الجوال)"), "localToCloud", false)
        body(r, t("Job brain (phone jobs and looking at the screen)", "عقل المهام (لمهام الجوال وقراءة الشاشة)"), 14f, muted)
        val opts = listOf(t("Same as chat", "نفس عقل المحادثة")) + Providers.all.indices.filter { it != Providers.LOCAL }.map { Providers.all[it].name }
        val idxs = listOf(-1) + Providers.all.indices.filter { it != Providers.LOCAL }
        spin(r, opts, idxs.indexOf(prefs.getI("jobProvider", -1)).coerceAtLeast(0)) { prefs.putI("jobProvider", idxs[it]) }
        toggle(r, t("Auto-pick the best brain for each topic (code, writing, long text, pictures, quick chat) from the ones you set up", "اختيار العقل الأنسب تلقائياً لكل موضوع (برمجة، كتابة، نص طويل، صور، دردشة سريعة) من اللي جهّزتهم"), "autoRoute", true)
        toggle(r, t("Specialists: for code, writing, translation, maths, study and plans she answers in the right working style (code block first, translation only, step-by-step maths...)", "المتخصصين: للبرمجة والكتابة والترجمة والحسابات والدراسة والخطط تجاوب بالأسلوب الصحيح (الكود أول، الترجمة بس، الحساب خطوة خطوة...)"), "agents", true)
        if (brainLast.isNotBlank()) note(r, t("Last answer came from: ", "آخر رد جاء من: ") + brainLast)
        body(r, t("Fast brain (short, simple chat goes here; longer or harder questions stay with the main brain)", "العقل السريع (الدردشة القصيرة والبسيطة تروح له، والأسئلة الأصعب تبقى مع العقل الرئيسي)"), 14f, muted)
        spin(r, listOf(t("Off, use the main brain", "مطفي، استخدم العقل الرئيسي")) + opts.drop(1), idxs.indexOf(prefs.getI("fastProvider", -1)).coerceAtLeast(0)) { prefs.putI("fastProvider", idxs[it]) }
    }

    private fun buildOffline() {
        val o = section(t("ON THIS PHONE", "على الجوال"))
        note(o, t("Download one model once. It needs a fairly recent phone and 3 GB or more of free memory, and it frees that memory after two quiet minutes.",
            "نزّل موديل واحد مرة وحدة. يحتاج جوال حديث ومساحة ذاكرة فاضية ٣ جيجا أو أكثر، وبعد دقيقتين من عدم الاستخدام يفرّغ الذاكرة."))
        val active = body(o, "", 14f, cyan)
        refreshers.add {
            val n = prefs.getS("localModel", "")
            val f = LocalLlm.file(this, n)
            active.text = if (n.isNotBlank() && f.exists()) "\u2713 " + n + " (" + f.length() / 1_000_000 + " MB)" else t("No model downloaded yet.", "ما نزّلت أي موديل للحين.")
        }
        val totalMb = LocalLlm.totalMb(this)
        val best = LocalLlm.recommended(this)
        note(o, t("Your phone has about $totalMb MB of memory. Best for it: ${best.label}.", "جوالك فيه حوالي $totalMb ميجا ذاكرة. الأنسب له: ${best.label}."))
        dlStatus = body(o, "", 14f, yellow)
        DlState.listen(dlListener); paintDl()
        LocalTune.capability(totalMb, android.os.Build.SUPPORTED_ABIS.toList(), android.os.Build.VERSION.SDK_INT).let { if (it.fit != LocalTune.Fit.GOOD) note(o, "\u26A0 " + t(it.en, it.ar)) }
        btn(o, t("DOWNLOAD THE BEST FOR MY PHONE", "نزّل الأنسب لجوالي"), true) { downloadModel(best.file, best.url, best.sizeMb) }
        LocalLlm.catalog.forEach { m ->
            val fits = totalMb >= m.minRamMb
            val part = LocalLlm.partial(this, m.file)
            btn(o, t("DOWNLOAD ", "تنزيل ") + m.label + "  " + (if (fits) "\u2713" else t("(tight on memory)", "(الذاكرة ضيقة)")) + (if (part > 0) "  " + t("(continues from ${part / 1_000_000} MB)", "(يكمل من ${part / 1_000_000} ميجا)") else "")) { downloadModel(m.file, m.url, m.sizeMb) }
            note(o, t(m.noteEn, m.noteAr))
        }
        note(o, t("If the connection drops, the download keeps what it got and continues from there when you press it again.", "إذا انقطع النت، التنزيل يحتفظ باللي نزّله ويكمل من نفس المكان لما تضغط عليه مرة ثانية."))
        val customUrl = edit(o, t("Or paste any .litertlm link", "أو الصق رابط أي ملف .litertlm"), "") { }
        btn(o, t("DOWNLOAD THAT LINK", "نزّل هذا الرابط")) {
            val u = customUrl.text.toString().trim()
            if (u.startsWith("http")) {
                var n = u.substringBefore('?').substringAfterLast('/')
                if (!n.endsWith(".litertlm")) n = "custom.litertlm"
                downloadModel(n, u)
            }
        }
        edit(o, t("Hugging Face token (only for gated models)", "توكن Hugging Face (للموديلات المقفلة بس)"), prefs.getSecret("hfToken"), password = true) { prefs.putSecret("hfToken", it) }
        val installed = LocalLlm.dir(this).listFiles { f -> f.name.endsWith(".litertlm") }?.map { it.name } ?: emptyList()
        if (installed.isNotEmpty()) {
            body(o, t("Installed:", "المنزّلة:"), 14f, muted)
            spin(o, installed, installed.indexOf(prefs.getS("localModel", "")).coerceAtLeast(0)) { prefs.putS("localModel", installed[it]); LocalLlm.close(); refresh() }
            btn(o, t("DELETE THE SELECTED MODEL (frees its space)", "امسح الموديل المحدد (يرجّع مساحته)")) {
                val n = prefs.getS("localModel", "")
                if (n.isNotBlank()) { LocalLlm.delete(this, n); if (prefs.getS("localModel", "") == n) prefs.putS("localModel", ""); toast(t("Deleted.", "انمسح.")); showTab(tab) }
            }
        }
        val tester = body(o, "", 13f, cyan)
        btn(o, t("TEST THE MODEL (loads it and asks one question, shows the speed)", "اختبر الموديل (يحمّله ويسأله سؤال ويبين السرعة)")) {
            val n = prefs.getS("localModel", "")
            val f = LocalLlm.file(this, n)
            if (n.isBlank() || !f.exists()) { tester.text = t("Download a model first.", "نزّل موديل أول."); return@btn }
            tester.text = t("Testing... the first time can take 10 to 30 seconds.", "جاري الاختبار... أول مرة ممكن ياخذ ١٠ إلى ٣٠ ثانية.")
            val gpuOn = prefs.getB("gpu", false); val ar = L.ar
            bgWork({
                val r = LocalLlm.test(applicationContext, f.path, gpuOn, ar)
                val cps = if (r.genMs > 0) r.text.length * 1000.0 / r.genMs else 0.0
                runOnUiThread {
                    tester.text = if (r.ok) "\u2713 " + t("Works. Load ${r.loadMs / 1000.0}s, answer ${r.genMs / 1000.0}s (about ${"%.0f".format(cps / 3.4)} words/s...)\n\u201C${r.text}\u201D", "اشتغل. التحميل ${r.loadMs / 1000.0} ثانية، الرد ${r.genMs / 1000.0} ثانية\n\u201C${r.text}\u201D")
                    else "\u2716 " + (r.error ?: "")
                }
            }, { e -> tester.text = "\u2716 " + LocalTune.friendly(e, L.ar) })
        }
        val quality = body(o, "", 13f, cyan)
        btn(o, t("QUALITY CHECK (4 short questions: does it follow instructions in your language?)", "فحص الجودة (٤ أسئلة قصيرة: هل يتبع التعليمات بلغتك؟)")) {
            val n = prefs.getS("localModel", "")
            if (prefs.cur != Providers.LOCAL || n.isBlank() || !LocalLlm.file(this, n).exists()) { quality.text = t("Switch to the on-phone brain and download a model first.", "بدّل لعقل الجوال ونزّل موديل أول."); return@btn }
            quality.text = t("Checking... this takes a minute or two.", "جاري الفحص... ياخذ دقيقة أو اثنتين.")
            val ar = L.ar
            val app = applicationContext
            bgWork({
                val b = Brain(app, Prefs(app))
                val lines = StringBuilder(); var pass = 0
                val t0 = System.currentTimeMillis()
                for (c in LocalTune.cases) {
                    val q = if (ar) c.ar else c.en
                    val latch = java.util.concurrent.CountDownLatch(1)
                    var reply: String? = null; var err: String? = null
                    b.ask(q, true, null, false) { r, e -> reply = r; err = e; latch.countDown() }
                    latch.await(240, java.util.concurrent.TimeUnit.SECONDS)
                    val (ok, why) = if (reply != null) LocalTune.score(c, reply!!, ar) else false to (err ?: "no answer")
                    if (ok) pass++
                    lines.append(if (ok) "\u2713 " else "\u2716 ").append(q).append("  \u2192  ").append((reply ?: "").replace("\n", " ").take(80)).append(if (ok) "" else "   [$why]").append("\n")
                }
                val secs = (System.currentTimeMillis() - t0) / 1000
                runOnUiThread { quality.text = t("Score: $pass of ${LocalTune.cases.size}  (${secs}s)\n", "النتيجة: $pass من ${LocalTune.cases.size}  (${secs} ثانية)\n") + lines }
            }, { e -> quality.text = "\u2716 " + LocalTune.friendly(e, L.ar) })
        }
        val keepNames = listOf(t("2 minutes (saves memory)", "دقيقتين (يوفر ذاكرة)"), t("10 minutes (snappier)", "١٠ دقايق (أسرع)"), t("30 minutes", "٣٠ دقيقة"), t("Until she is switched off (fastest, uses memory)", "لين أطفيها (الأسرع، ياخذ ذاكرة)"))
        body(o, t("How long the model stays in memory after the last message", "كم يبقى الموديل بالذاكرة بعد آخر رسالة"), 14f, muted)
        val keepNow = prefs.getI("localKeep", -1).let { if (it < 0) LocalTune.defaultKeep(totalMb) else it }
        spin(o, keepNames, keepNow) { prefs.putI("localKeep", it) }
        toggle(o, t("Load the model while she wakes up, so the first answer is quick", "حمّل الموديل وهي تصحى، عشان أول رد يكون سريع"), "localWarm", true)
        toggle(o, t("Use the GPU (faster on some phones; if it ever crashes, she switches it off by herself)", "استخدم معالج الرسوم (أسرع في بعض الجوالات؛ وإذا تعطل بيطفيه لحاله)"), "gpu", false)
        if (prefs.getB("gpuCrashed", false)) {
            note(o, t("The GPU failed on this phone, so it was switched off. The processor is used instead.", "معالج الرسوم فشل بهالجوال فانطفى. تستخدم المعالج العادي بداله."))
            prefs.putB("gpuCrashed", false)
        }
    }

    private fun downloadModel(name: String, link: String, sizeMb: Int = 0) {
        dlStatus?.text = t("Starting...", "جاري البدء...")
        ModelDl.begin(this, name, link, sizeMb) { dlStatus?.text = "" }
        DlState.unlisten(dlListener); DlState.listen(dlListener)
    }

    private val dlListener: () -> Unit = { runOnUiThread { if (!isDestroyed) { paintDl(); if (DlState.phase == "done") refresh() } } }

    // The download keeps running in a background service, so whenever this screen is shown it just reads where it is.
    private fun paintDl() {
        val s = dlStatus ?: return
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

    private fun buildVoice() {
        // ---- 1. quick setup: one button gets both offline voices, one button gives her the Capri sound ----
        val q = section(t("QUICK SETUP", "تجهيز سريع"))
        note(q, t("Two voices on your phone, no key, no internet after the download: Kokoro (the same voice as the Windows version) for English, and an Arabic voice. One button gets both (about 190 MB).",
            "صوتين على جوالك، بدون مفتاح وبدون نت بعد التنزيل: Kokoro (نفس صوت نسخة الويندوز) للإنجليزي، وصوت عربي. زر واحد ينزّلهم الثنين (حوالي ١٩٠ ميجا)."))
        val qst = body(q, "", 14f, cyan)
        val qbtn = btn(q, t("GET BOTH OFFLINE VOICES", "نزّل الصوتين الأوفلاين"), true) { }
        fun quickState() {
            val k = Kokoro.ready(this, prefs.getB("kokoroHd", false))
            val a = ArabicTts.ready(this, prefs.getB("arabicHd", false))
            qst.text = (if (k) "\u25CF " else "\u25CB ") + t("English (Kokoro)", "الإنجليزي (Kokoro)") + "     " + (if (a) "\u25CF " else "\u25CB ") + t("Arabic", "العربي")
        }
        qbtn.setOnClickListener {
            qbtn.isEnabled = false
            bg("voices-download", this) {
                var err: String? = null
                if (!Kokoro.ready(this, prefs.getB("kokoroHd", false)))
                    err = Kokoro.download(this, prefs.getB("kokoroHd", false)) { p, name -> runOnUiThread { qst.text = t("English voice... ", "الصوت الإنجليزي... ") + p + "%  (" + name + ")" } }
                if (err == null && !ArabicTts.ready(this, prefs.getB("arabicHd", false)))
                    err = ArabicTts.download(this, prefs.getB("arabicHd", false)) { p, name -> runOnUiThread { qst.text = t("Arabic voice... ", "الصوت العربي... ") + p + "%  (" + name + ")" } }
                runOnUiThread {
                    qbtn.isEnabled = true
                    if (err == null) {
                        prefs.putI("ttsEngine", Voice.KOKORO)
                        if (prefs.getS("kokoroVoice", "").isBlank()) prefs.putS("kokoroVoice", "af_heart")
                        if (prefs.getI("arVoice", 0) == 0 && prefs.getSecret("voiceKey").isEmpty()) prefs.putI("arVoice", 4)
                        toast(t("Done. English uses Kokoro and Arabic uses the offline voice. Press Test.", "تم. الإنجليزي يستخدم Kokoro والعربي الصوت الأوفلاين. اضغط جرّب."))
                        showTab(2)
                    } else { quickState(); qst.text = t("Failed: ", "فشل: ") + err }
                }
            }
        }
        quickState()
        btn(q, t("GIVE HER THE CAPRI SOUND (young, playful, a bit glitchy)", "اعطها صوت كابري (صغيرة، مشاكسة، شوية قلتش)")) {
            prefs.putI("ttsSpeed", 106); prefs.putI("ttsPitch", 100); prefs.putI("arPitch", 130)
            prefs.putI("voiceLayers", 25); prefs.putI("voiceGlitch", 6); prefs.putI("voiceRobot", 0)
            toast(t("Done. Press Test to hear her.", "تم. اضغط جرّب تسمعها."))
            showTab(2)
        }
        toggle(q, t("She talks out loud", "تتكلم بصوت مسموع"), "voice", true)
        toggle(q, t("Start with her voice off every time (privacy)", "تبدأ وصوتها مقفل كل مرة (للخصوصية)"), "startSilent", false)
        btn(q, t("TEST THE VOICE", "جرّب الصوت"), true) { testVoice() }

        // ---- 2. which engine ----
        val o = section(t("VOICE ENGINE", "محرّك الصوت"), false)
        note(o, t("Offline = Kokoro and the Arabic voice above. Cloud = Groq, Gemini, ElevenLabs, OpenAI with your key (further down). The phone voice is the basic fallback.",
            "أوفلاين = Kokoro والصوت العربي فوق. سحابي = Groq وGemini وElevenLabs وOpenAI بمفتاحك (تحت). صوت الجوال هو الاحتياط الأساسي."))
        spin(o, Voice.engines, prefs.getI("ttsEngine", 0)) {
            prefs.putI("ttsEngine", it)
            voiceNameE?.setText(prefs.getS(voiceKeyOf(it), if (it == Voice.KOKORO) "af_heart" else ""))
        }
        toggle(o, t("ONE VOICE: speak every language (Arabic, English, ...) in the same voice. Uses your Gemini, ElevenLabs or OpenAI voice for all of them; with an ElevenLabs cloned voice she sounds like the same person in every language",
            "صوت واحد: تحچي كل اللغات (عربي، إنجليزي، ...) بنفس الصوت. تستخدم صوت Gemini أو ElevenLabs أو OpenAI حقك لكلها؛ ومع صوت مستنسخ من ElevenLabs تبقى نفس الشخص بكل لغة"), "oneVoice", false)

        // ---- 3. English ----
        val k = section(t("ENGLISH: THE WINDOWS VOICE (KOKORO)", "الإنجليزي: صوت الويندوز (Kokoro)"))
        note(k, t("The same model the Windows version speaks with. English only.", "نفس الموديل اللي تتكلم فيه نسخة الويندوز. إنجليزي فقط."))
        val kst = body(k, "", 14f, cyan)
        val kbtn = btn(k, "", true) { }
        fun kokoroState() {
            val hd = prefs.getB("kokoroHd", false)
            val ok = Kokoro.ready(this, hd)
            kst.text = if (ok) "\u25CF " + t("Downloaded. Voice: ", "منزّل. الصوت: ") + prefs.getS("kokoroVoice", "af_heart") else "\u25CB " + t("Not downloaded yet.", "ما نزّلته للحين.")
            kbtn.text = if (ok) t("DELETE THE KOKORO FILES", "احذف ملفات Kokoro") else t("DOWNLOAD THE KOKORO VOICE", "نزّل صوت Kokoro")
        }
        kbtn.setOnClickListener {
            val hd = prefs.getB("kokoroHd", false)
            if (Kokoro.ready(this, hd)) { Kokoro.delete(this); kokoroState(); return@setOnClickListener }
            kbtn.isEnabled = false
            kst.text = t("Downloading... 0%", "جاري التنزيل... 0%")
            bg("kokoro-download", this) {
                val err = Kokoro.download(this, hd) { p, name -> runOnUiThread { kst.text = t("Downloading... ", "جاري التنزيل... ") + p + "%  (" + name + ")" } }
                runOnUiThread {
                    kbtn.isEnabled = true
                    if (err == null) {
                        prefs.putI("ttsEngine", Voice.KOKORO)
                        if (prefs.getS("kokoroVoice", "").isBlank()) prefs.putS("kokoroVoice", "af_heart")
                        toast(t("Done. Kokoro is now her voice. Press Test the voice.", "تم. Kokoro صار صوتها. اضغط «جرّب الصوت»."))
                        showTab(2)
                    } else { kokoroState(); kst.text = t("Failed: ", "فشل: ") + err }
                }
            }
        }
        toggle(k, t("Full quality model (310 MB instead of 88 MB)", "الموديل الكامل (310 ميجا بدل 88)"), "kokoroHd", false) { kokoroState() }
        toggle(k, t("Full quality model (310 MB instead of 88 MB)", "الموديل الكامل (310 ميجا بدل 88)"), "kokoroHd", false) { kokoroState(); quickState() }
        btn(k, t("PICK A KOKORO VOICE", "اختر صوت Kokoro")) {
            val list = Kokoro.voices(this)
            if (list.isEmpty()) toast(t("Download the Kokoro voice first.", "نزّل صوت Kokoro أول."))
            else pickDialog(t("Pick a voice", "اختر صوتاً"), list) { prefs.putS("kokoroVoice", list[it]); kokoroState(); toast(list[it]) }
        }
        note(k, t("af_* and am_* are American women and men, bf_* and bm_* are British.", "af_* و am_* أمريكي نساء ورجال، وbf_* و bm_* بريطاني."))
        kokoroState()

        // ---- 4. Arabic ----
        val ar = section(t("ARABIC", "العربي"))
        note(ar, t("Kokoro has no Arabic, so Arabic text uses the voice chosen here. The offline one (Meta MMS, about 40 MB) reads Standard Arabic clearly, so dialect words sound like a news reader; the pitch slider makes it younger.",
            "Kokoro ما يدعم العربي، فالنص العربي يستخدم الصوت اللي تختاره هنا. الأوفلاين (Meta MMS، حوالي ٤٠ ميجا) ينطق الفصحى بوضوح، فالعامية تطلع بنطق مذيع؛ وشريط النبرة يخليه أصغر."))
        spin(ar, listOf(t("Automatic (Groq Saudi, else Gemini, else the offline voice, else phone)", "تلقائي (Groq سعودي، وإلا Gemini، وإلا الصوت الأوفلاين، وإلا الجوال)"), t("Phone voice", "صوت الجوال"), t("Gemini voice (free key)", "صوت Gemini (مفتاح مجاني)"), t("Groq Saudi voice (free key)", "صوت Groq السعودي (مفتاح مجاني)"), t("Offline Arabic voice (no key)", "الصوت العربي الأوفلاين (بدون مفتاح)")), prefs.getI("arVoice", 0)) { prefs.putI("arVoice", it) }
        val ast = body(ar, "", 14f, cyan)
        val abtn = btn(ar, "", true) { }
        fun arabicState() {
            val ok = ArabicTts.ready(this, prefs.getB("arabicHd", false))
            ast.text = if (ok) "\u25CF " + t("Downloaded.", "منزّل.") else "\u25CB " + t("Not downloaded yet.", "ما نزّلته للحين.")
            abtn.text = if (ok) t("DELETE THE ARABIC VOICE FILES", "احذف ملفات الصوت العربي") else t("DOWNLOAD THE ARABIC VOICE", "نزّل الصوت العربي")
        }
        abtn.setOnClickListener {
            val hd = prefs.getB("arabicHd", false)
            if (ArabicTts.ready(this, hd)) { ArabicTts.delete(this); arabicState(); return@setOnClickListener }
            abtn.isEnabled = false
            ast.text = t("Downloading... 0%", "جاري التنزيل... 0%")
            bg("arabic-download", this) {
                val err = ArabicTts.download(this, hd) { p, name -> runOnUiThread { ast.text = t("Downloading... ", "جاري التنزيل... ") + p + "%  (" + name + ")" } }
                runOnUiThread {
                    abtn.isEnabled = true
                    if (err == null) {
                        prefs.putI("arVoice", 4)
                        if (prefs.getI("ttsEngine", 0) == Voice.PHONE) prefs.putI("ttsEngine", Voice.ARABIC)
                        toast(t("Done. Arabic now uses the offline voice. Press Test the voice.", "تم. العربي الحين يستخدم الصوت الأوفلاين. اضغط «جرّب الصوت»."))
                        showTab(2)
                    } else { arabicState(); ast.text = t("Failed: ", "فشل: ") + err }
                }
            }
        }
        slider(ar, t("Her Arabic voice pitch (130 = young and playful)", "نبرة صوتها بالعربي (130 = صغيرة ومشاكسة)"), "arPitch", 80, 160, 130)
        toggle(ar, t("Full quality model (114 MB instead of 39 MB)", "الموديل الكامل (114 ميجا بدل 39)"), "arabicHd", false) { arabicState(); quickState() }
        arabicState()

        // ---- 5. effects (same sliders as the desktop) ----
        val fx = section(t("EFFECTS", "المؤثرات"))
        slider(fx, t("Volume % (above 100 boosts her up to 200%)", "مستوى الصوت % (فوق 100 يرفعها لين 200%)"), "ttsVolume", VoiceGain.MIN, VoiceGain.MAX, 100)
        slider(fx, t("Speed %", "السرعة %"), "ttsSpeed", 60, 160, 100)
        slider(fx, t("Pitch %", "حدّة الصوت %"), "ttsPitch", 60, 160, 100)
        slider(fx, t("Voice layers % (a higher and a lower copy of her voice, like the desktop)", "طبقات الصوت % (نسخة أعلى ونسخة أوطى من صوتها، مثل الديسكتوب)"), "voiceLayers", 0, 100, 0)
        slider(fx, t("Robot %", "روبوت %"), "voiceRobot", 0, 100, 0)
        slider(fx, t("Glitch %", "قلتش %"), "voiceGlitch", 0, 100, 0)

        // ---- music: where songs play when you don't name an app ----
        val wol = section(t("WAKE MY PC", "إيقاظ الكمبيوتر"), false)
        body(wol, t("Her PC's MAC address, so \"wake my PC\" can switch it on over your Wi-Fi (Wake-on-LAN must be on in the PC's BIOS)", "عنوان MAC حق الكمبيوتر، عشان «شغل الكمبيوتر» يشغله عبر الواي فاي (لازم Wake-on-LAN مفعّل بالبايوس)"), 14f, muted)
        edit(wol, "AA:BB:CC:DD:EE:FF", WakeOnLan.pretty(prefs.getS("wolMac", "")).ifEmpty { prefs.getS("wolMac", "") }) { prefs.putS("wolMac", it.trim()) }
        note(wol, t("Windows: run ipconfig /all and copy Physical Address. Then say: wake my PC.", "ويندوز: شغّل ipconfig /all وانسخ Physical Address. بعدها قل: شغل الكمبيوتر."))

        val mu = section(t("MUSIC", "الموسيقى"), false)
        val musicApps = MusicApps.all
        body(mu, t("Where she plays songs when you don't say an app", "وين تشغل الأغاني إذا ما ذكرت تطبيق"), 14f, muted)
        spin(mu, listOf(t("The phone's choice", "اختيار الجوال")) + musicApps.map { it.name },
            musicApps.indexOfFirst { it.key == prefs.getS("musicApp", "") } + 1) { prefs.putS("musicApp", if (it == 0) "" else musicApps[it - 1].key) }
        note(mu, t("Or say it each time: play Blinding Lights on Anghami / Spotify / Deezer / YouTube Music.", "أو قلها كل مرة: شغل كاظم الساهر على انغامي / سبوتيفاي / ديزر / يوتيوب ميوزك."))

        // ---- 6. cloud voices ----
        val c = section(t("CLOUD VOICES (OPTIONAL, NEED A KEY)", "أصوات سحابية (اختياري، تحتاج مفتاح)"), false)
        note(c, t("Groq's Orpheus is free and has a Saudi Arabic voice. Gemini is free with your Gemini key. ElevenLabs and OpenAI are paid. Groq asks you to accept the Orpheus terms once at console.groq.com.",
            "Groq Orpheus مجاني وفيه صوت سعودي. Gemini مجاني بمفتاحك. ElevenLabs وOpenAI مدفوعين. Groq يطلب منك الموافقة على شروط Orpheus مرة وحدة من console.groq.com."))
        edit(c, t("Voice key (empty = use the brain key)", "مفتاح الصوت (فاضي = يستخدم مفتاح العقل)"), prefs.getSecret("voiceKey"), password = true) { prefs.putSecret("voiceKey", it) }
        voiceNameE = edit(c, t("Voice (ElevenLabs id, Gemini name, or OpenAI/Groq voice)", "الصوت (معرّف ElevenLabs أو اسم صوت Gemini أو صوت OpenAI/Groq)"),
            prefs.getS(voiceKeyOf(prefs.getI("ttsEngine", 0)), if (prefs.getI("ttsEngine", 0) == Voice.KOKORO) "af_heart" else "")) {
            prefs.putS(voiceKeyOf(prefs.getI("ttsEngine", 0)), it.trim())
        }
        voiceModelE = edit(c, t("Voice model (optional)", "موديل الصوت (اختياري)"), prefs.getS("voiceModel", "")) { prefs.putS("voiceModel", it.trim()) }
        voiceUrlE = edit(c, t("Server URL (Groq / OpenAI / Kokoro only)", "عنوان السيرفر (فقط لـ Groq / OpenAI / Kokoro)"), prefs.getS("voiceUrl", "")) { prefs.putS("voiceUrl", it.trim()) }
        note(c, t("Other options: a Kokoro server on your PC, Groq, OpenAI. Kokoro has no Arabic; for Arabic use Groq (Saudi) or Gemini.",
            "خيارات ثانية: سيرفر Kokoro على الكمبيوتر، أو Groq، أو OpenAI. Kokoro ما يدعم العربي، للعربي استخدم Groq (سعودي) أو Gemini."))
        btn(c, t("PRESETS: GROQ, OPENAI, KOKORO", "إعدادات جاهزة: Groq وOpenAI وKokoro")) {
            val names = listOf(t("Groq Orpheus (free, English + Saudi Arabic)", "Groq Orpheus (مجاني، إنجليزي وعربي سعودي)"), "OpenAI tts-1", t("Kokoro server on this phone or PC", "سيرفر Kokoro على الجوال أو الكمبيوتر"))
            pickDialog(t("Pick a preset", "اختر إعداداً جاهزاً"), names) { n ->
                prefs.putI("ttsEngine", Voice.OPENAI)
                when (n) {
                    0 -> { voiceUrlE?.setText("https://api.groq.com/openai/v1"); voiceModelE?.setText(if (L.ar) "canopylabs/orpheus-arabic-saudi" else "canopylabs/orpheus-v1-english"); voiceNameE?.setText(Voice.groqVoices[0]) }
                    1 -> { voiceUrlE?.setText("https://api.openai.com/v1"); voiceModelE?.setText("tts-1"); voiceNameE?.setText("nova") }
                    else -> { voiceUrlE?.setText("http://127.0.0.1:8880/v1"); voiceModelE?.setText("kokoro"); voiceNameE?.setText("af_heart") }
                }
                toast(if (n == 0) t("Groq asks you to accept the Orpheus terms once in its console before it works.", "Groq يطلب منك الموافقة على شروط Orpheus مرة وحدة من الكونسول قبل ما يشتغل.") else t("Done. Press Test the voice.", "تم. اضغط «جرّب الصوت»."))
                showTab(2)
            }
        }
        btn(c, t("PRESETS: GROQ, OPENAI, KOKORO SERVER", "إعدادات جاهزة: Groq وOpenAI وسيرفر Kokoro")) {
            val names = listOf(t("Groq Orpheus (free, English + Saudi Arabic)", "Groq Orpheus (مجاني، إنجليزي وعربي سعودي)"), "OpenAI tts-1", t("Kokoro server on this phone or PC", "سيرفر Kokoro على الجوال أو الكمبيوتر"))
            pickDialog(t("Pick a preset", "اختر إعداداً جاهزاً"), names) { n ->
                prefs.putI("ttsEngine", Voice.OPENAI)
                when (n) {
                    0 -> { voiceUrlE?.setText("https://api.groq.com/openai/v1"); voiceModelE?.setText(if (L.ar) "canopylabs/orpheus-arabic-saudi" else "canopylabs/orpheus-v1-english"); voiceNameE?.setText(Voice.groqVoices[0]) }
                    1 -> { voiceUrlE?.setText("https://api.openai.com/v1"); voiceModelE?.setText("tts-1"); voiceNameE?.setText("nova") }
                    else -> { voiceUrlE?.setText("http://127.0.0.1:8880/v1"); voiceModelE?.setText("kokoro"); voiceNameE?.setText("af_heart") }
                }
                toast(if (n == 0) t("Groq asks you to accept the Orpheus terms once in its console before it works.", "Groq يطلب منك الموافقة على شروط Orpheus مرة وحدة من الكونسول قبل ما يشتغل.") else t("Done. Press Test the voice.", "تم. اضغط «جرّب الصوت»."))
                showTab(2)
            }
        }
        btn(c, t("PICK A CLOUD VOICE", "اختر صوتاً سحابياً")) { pickVoice() }

        val e = section(t("HER EARS", "أذنها"))
        note(e, t("The phone's recogniser is free but weaker for Arabic dialects. \"Her own ears\" use Whisper (Groq is free and fast).",
            "تعرّف الجوال على الصوت مجاني بس أضعف مع اللهجات العربية. «أذنها الخاصة» تستخدم Whisper (وGroq مجاني وسريع)."))
        toggle(e, t("Wake word: say \"Capri\" / \"كابري\" and then what you want (uses the microphone and some battery while the screen is on)", "كلمة النداء: قل \"كابري\" ثم طلبك (تستخدم المايك وشوية بطارية والشاشة شغّالة)"), "wakeWord", false)
        slider(e, t("Wake word listens for this many minutes after you last touched or talked to her (0 = always; the green mic dot only shows while she listens)", "كلمة النداء تسمع كم دقيقة بعد آخر مرة لمستها أو حكيت وياها (0 = دايماً؛ النقطة الخضراء للمايك تطلع بس وقت ما تسمع)"), "wakeIdleMin", 0, 30, 3)
        note(e, t("Examples: \"Capri, open WhatsApp\", \"hey Capri\" then wait for her \"yes?\". Works best with the phone recogniser.", "أمثلة: \"كابري افتحي واتساب\"، \"اهلا كابري\" وانتظر ترد \"نعم؟\". تشتغل أحسن مع تعرّف الجوال."))
        spin(e, listOf(t("Phone recogniser", "تعرّف الجوال"), t("Her own ears (Whisper)", "أذنها الخاصة (Whisper)")), prefs.getI("sttEngine", 0)) { prefs.putI("sttEngine", it) }
        edit(e, t("Ears key (empty = Groq key, then brain key)", "مفتاح الأذن (فاضي = مفتاح Groq ثم مفتاح العقل)"), prefs.getSecret("sttKey"), password = true) { prefs.putSecret("sttKey", it) }
        sttUrlE = edit(e, t("Ears server URL (empty = Groq)", "عنوان سيرفر الأذن (فاضي = Groq)"), prefs.getS("sttUrl", "")) { prefs.putS("sttUrl", it.trim()) }
        sttModelE = edit(e, t("Ears model (empty = whisper-large-v3-turbo)", "موديل الأذن (فاضي = whisper-large-v3-turbo)"), prefs.getS("sttModel", "")) { prefs.putS("sttModel", it.trim()) }
        btn(e, t("PRESETS: GROQ, OPENAI", "إعدادات جاهزة: Groq وOpenAI")) {
            pickDialog(t("Pick a preset", "اختر إعداداً جاهزاً"), listOf("Groq whisper-large-v3-turbo", "OpenAI whisper-1")) { n ->
                if (n == 0) { sttUrlE?.setText("https://api.groq.com/openai/v1"); sttModelE?.setText("whisper-large-v3-turbo") }
                else { sttUrlE?.setText("https://api.openai.com/v1"); sttModelE?.setText("whisper-1") }
            }
        }
        toggle(e, t("Conversation mode: she listens again after answering, until you say bye", "وضع المحادثة: بعد ما تجاوب تسمعك مرة ثانية، لين تقول «باي»"), "convo", false)
    }

    private fun voiceKeyOf(engine: Int) = when (engine) { Voice.ELEVEN -> "voiceId"; Voice.FISH -> "fishId"; Voice.KOKORO -> "kokoroVoice"; else -> "voiceName" }

    private fun pickVoice() {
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

    private fun testVoice() {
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

    private fun chip(p: LinearLayout, text: String, color: Int) {
        val c = TextView(this)
        c.text = text; c.typeface = tfMono; c.textSize = 10f; c.setTextColor(color)
        c.setPadding(dp(8), dp(3), dp(8), dp(3))
        c.background = GradientDrawable().apply { cornerRadius = dp(2).toFloat(); setColor(Color.argb(30, Color.red(color), Color.green(color), Color.blue(color))); setStroke(dp(1), Color.argb(140, Color.red(color), Color.green(color), Color.blue(color))) }
        p.addView(c, LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { setMargins(0, dp(3), dp(6), dp(3)) })
    }

    private fun characterCard() {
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

    private fun modCard(box: LinearLayout, m: Mod, isActive: Boolean) {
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
    private var dirList: ModDirectory.Parsed? = null
    private var dirSearch = ""
    private var dirKind = ""
    private var dirBusy: String? = null
    private var dirError: String? = null

    private fun modBrowser() {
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

    private val prevCache = HashMap<String, android.graphics.Bitmap?>()
    private val prevPool = java.util.concurrent.Executors.newFixedThreadPool(3)
    private val dirAr = HashMap<String, String>()
    private var dirTrBusy: String? = null

    private fun loadPreview(iv: ImageView, url: String) {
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
    private fun translateAbout(l: ModDirectory.Listing) {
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

    private fun installFromDirectory(l: ModDirectory.Listing) {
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
    private fun shardBytes(): ByteArray {
        val st = LinkedHashMap<String, Any>()
        for (k in Shard.SETTINGS) when (val v = prefs.raw(k)) { is Boolean, is Int, is String -> st[k] = v!!; else -> {} }
        val packs = CompanionStore.installed(this).mapNotNull { p -> CompanionStore.zip(this, p.id)?.let { p.id to it } }.toMap()
        return Shard.make(st, prefs.getS("notes", ""), prefs.getS("personality", ""), packs, java.time.LocalDate.now().toString())
    }

    private fun saveDownload(name: String, bytes: ByteArray): Boolean {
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

    private fun exportShard() {
        val name = "capri-" + java.time.LocalDate.now() + Shard.EXT
        if (saveDownload(name, shardBytes())) toast(t("Saved in Downloads: ", "انحفظ بالتنزيلات: ") + name)
    }

    private fun askShard(bytes: ByteArray) {
        val c = try { Shard.read(bytes) } catch (e: Shard.Bad) { toast(e.message ?: ""); return }
        val msg = t("Put this shard on her? Her notes about you, personality, voice and look settings and companions are replaced with the shard's. Your keys, accounts and the rest of this phone's settings stay as they are. Who she is now is saved first in the app, so you can go back.",
            "تحط هالشارد عليها؟ ملاحظاتها عنك وشخصيتها وإعدادات الصوت والشكل والرفقاء تنبدل بالي بالشارد. مفاتيحك وحساباتك وباقي إعدادات الجوال تبقى. وقبلها يتحفظ نسخة منها الحين بالتطبيق عشان ترجع.")
        AlertDialog.Builder(this, android.R.style.Theme_DeviceDefault_Dialog_Alert).setTitle(t("Shard", "الشارد")).setMessage(msg)
            .setPositiveButton(t("PUT IT ON", "طبّقه")) { _, _ -> applyShard(c) }.setNegativeButton(t("Cancel", "إلغاء"), null).show()
    }

    private fun applyShard(c: Shard.Contents) {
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

    private fun shardSection(parent: LinearLayout) {
        val box = section(t("SHARD: CARRY HER TO ANOTHER DEVICE", "الشارد: انقلها لجهاز ثاني"))
        note(box, t("One .capri-shard file holds her notes about you, personality, voice and look settings and your companions. Keys, accounts and tokens never go in. Open the file from here (or from MODS > import) on another phone to put her on it. The PC app's shards open here too.",
            "ملف .capri-shard واحد يشيل ملاحظاتها عنك وشخصيتها وإعدادات صوتها وشكلها ورفقاءك. المفاتيح والحسابات والتوكنات ما تدخل أبداً. افتحه على جوال ثاني عشان تنقلها. وشاردات تطبيق البيسي تنفتح هنا بعد."))
        btn(box, t("EXPORT SHARD TO DOWNLOADS", "صدّر الشارد للتنزيلات"), true) { exportShard() }
    }

    private fun prayer(parent: LinearLayout) {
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

    private fun companions(parent: LinearLayout) {
        val box = section(t("COMPANIONS", "الرفقاء"))
        note(box, t("A companion is a different character to talk to: its own name, personality, greetings and wake names. Her safety lines still apply, and a pack is data only. On the phone her picture stays Capri. Packs made on the PC (.capri-companion) work here too.",
            "الرفيق شخصية ثانية تحكي وياها: اسمها وشخصيتها وتحياتها وأسماء النداء. خطوط الأمان تبقى شغالة والحزمة بيانات فقط. على الجوال شكلها يبقى كابري. حزم البيسي (.capri-companion) تشتغل هنا بعد."))
        val wornPack = CompanionStore.worn(this, prefs)
        note(box, if (wornPack == null) t("Now: Capri herself.", "الحين: كابري نفسها.") else t("Now: ", "الحين: ") + wornPack.name)
        if (wornPack != null) btn(box, t("BACK TO CAPRI", "ارجع كابري")) { prefs.putS("companion", ""); CompanionStore.applyWake(this, prefs); toast(t("Capri is back.", "رجعت كابري.")); showTab(tab) }
        for (p in CompanionStore.installed(this)) {
            body(box, p.name + (if (p.about.isNotEmpty()) " \u2014 " + p.about else ""), 14f, Night.white)
            if (wornPack?.id != p.id) btn(box, t("WEAR ", "البس ") + p.name) {
                prefs.putS("companion", p.id); CompanionStore.applyWake(this, prefs)
                toast(p.name + t(" is here instead of Capri.", " بدل كابري.")); showTab(tab)
            }
            btn(box, t("SAVE ", "احفظ ") + p.name + t(" TO DOWNLOADS", " بالتنزيلات")) { exportCompanion(p) }
            btn(box, t("REMOVE ", "احذف ") + p.name) {
                if (wornPack?.id == p.id) { prefs.putS("companion", ""); CompanionStore.applyWake(this, prefs) }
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

    private fun exportCompanion(p: Companions.Pack) {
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

    private fun companionMaker() {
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
                    prefs.putS("companion", p.id); CompanionStore.applyWake(this, prefs)
                    toast(p.name + t(" is here instead of Capri.", " بدل كابري.")); showTab(tab)
                } catch (e: Companions.Bad) { toast(e.message ?: "") }
            }.show()
    }

    // Everything installed in one place, so anything you do not want can be taken off and anything you want stays.
    private fun myLibrary(parent: LinearLayout) {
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
            if (worn?.id == p.id) { prefs.putS("companion", ""); CompanionStore.applyWake(this, prefs) }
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
    private fun gifsSection(parent: LinearLayout) {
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

    private fun modsGallery() {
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

    private fun buildBehavior() {
        characterCard()
        modsGallery()
        val look = section(t("HER LOOK", "شكلها"))
        slider(look, t("Size (applies next start)", "الحجم (يتطبّق عند التشغيل الجاي)"), "size", 80, 220, 140)
        body(look, t("Theme", "الثيم"), 14f, muted)
        spin(look, Themes.names, prefs.getI("theme", 0)) { prefs.putI("theme", it); prefs.putS("modAccent", ""); showTab(3) }
        body(look, t("App colours (Mainframe look)", "ألوان التطبيق (مثل المين فريم)"), 14f, muted)
        spin(look, Night.looks, prefs.getI("mainframeLook", 0)) { if (it != Night.look) { prefs.putI("mainframeLook", it); Night.use(it); recreate() } }
        toggle(look, t("She dances when music is playing", "ترقص لما تشتغل موسيقى"), "dance", true)
        toggle(look, t("Mini music player (needs notification access)", "مشغّل موسيقى صغير (يحتاج صلاحية الإشعارات)"), "miniPlayer", true)
        toggle(look, t("Glitch-in intro when she wakes up", "مقدمة قلتش لما تصحى"), "intro", true)
        toggle(look, t("Tap her to get the pencil and voice pill (like capri-desktop). Off = the type bar opens at once", "اضغط عليها تطلع كبسولة القلم والصوت (مثل capri-desktop). مطفية = تفتح خانة الكتابة على طول"), "tapPill", true)
        body(look, t("Intro style (the cinematic ones play at most once every 6 hours)", "شكل المقدمة (السينمائية تشتغل مرة كل 6 ساعات كحد أقصى)"), 13f, muted)
        run {
            val names = listOf(t("Random", "عشوائي"), t("Peek (from capri-desktop)", "تطل (من capri-desktop)"), t("Up close (from capri-desktop)", "قريبة (من capri-desktop)"), t("Glitch-in", "قلتش"), t("None", "بدون"))
            spin(look, names, IntroPlan.styles.indexOf(prefs.getS("introStyle", "random")).coerceAtLeast(0)) { prefs.putS("introStyle", IntroPlan.styles[it]) }
        }
        val snd = section(t("SOUNDS", "الأصوات"), false)
        note(snd, t("The desktop's chimes: a soft sound when your message is sent, when she has heard you, and when she starts listening.", "أصوات البيسي: صوت خفيف لما ترسل رسالتك، ولما تسمعك، ولما تبدأ تسمع."))
        toggle(snd, t("Chimes", "أصوات التنبيه"), "chimes", false)
        toggle(snd, t("Message sent", "إرسال الرسالة"), "chimeSent", true)
        toggle(snd, t("Heard you", "سمعتك"), "chimeHeard", true)
        toggle(snd, t("Listening", "بدأت تسمع"), "chimeListen", true)
        body(snd, t("Sound set (plays when you pick it)", "مجموعة الأصوات (تشتغل لما تختارها)"), 14f, muted)
        spin(snd, Chimes.picked.map { Chimes.sets[it] }, Chimes.picked.indexOf(prefs.getI("chimeSet", 0)).coerceAtLeast(0)) {
            val set = Chimes.picked[it]
            if (set != prefs.getI("chimeSet", 0)) { prefs.putI("chimeSet", set); ChimePlayer.play(Chimes.HEARD, set, prefs.getI("chimeVol", Chimes.DEFAULT_VOLUME), true) }
        }
        slider(snd, t("Chime volume", "مستوى صوت التنبيه"), "chimeVol", 10, 100, Chimes.DEFAULT_VOLUME)
        btn(snd, t("PLAY A CHIME", "جرّب الصوت")) { ChimePlayer.play(Chimes.HEARD, prefs.getI("chimeSet", 0), prefs.getI("chimeVol", Chimes.DEFAULT_VOLUME), true) }
        toggle(look, t("Low-power mode: fewer frames, no floating, no glow", "وضع توفير الطاقة: إطارات أقل وبدون طفو وبدون هالة"), "lowPower", false)

        val cols = section(t("HER COLORS", "ألوانها"), false)
        note(cols, t("Recolor her like the desktop version. It applies the next time you start her.", "لوّنها مثل نسخة الويندوز. يتطبّق عند التشغيل الجاي."))
        val slotNames = listOf(t("Hair", "الشعر"), t("Accents", "التفاصيل"), t("Eyes", "العيون"), t("Edges", "الحواف"), t("Body", "الجسم"))
        for ((i, slot) in Recolor.slots.withIndex()) {
            val b = btn(cols, "") { }
            fun label() {
                val hex = prefs.getS("col_$slot", "")
                val nm = Recolor.named.firstOrNull { it.second == hex }?.first ?: hex
                b.text = slotNames[i].uppercase() + ":  " + (if (nm.isEmpty() || nm == "Original") t("Original", "الأصلي") else nm)
            }
            label()
            b.setOnClickListener {
                pickDialog(slotNames[i], Recolor.named.map { it.first }) { n ->
                    prefs.putS("col_$slot", Recolor.named[n].second)
                    label()
                }
            }
        }
        btn(cols, t("RESET ALL COLORS", "أعد كل الألوان للأصل")) {
            for (slot in Recolor.slots) prefs.putS("col_$slot", "")
            showTab(3)
        }

        val tone = section(t("HER TONE", "أسلوبها"), false)
        radios(tone, listOf(
            Opt("CAPRI", t("Her usual teasing chaos", "أسلوبها المعتاد: شقاوة وتحدّي")),
            Opt(t("CALM", "هادئ"), t("Gentle and supportive", "لطيفة وداعمة")),
            Opt(t("PRO", "رسمي"), t("Short, little slang", "مختصرة وبدون عامية كثير")),
            Opt(t("WILD", "جامح"), t("Cheekier, never cruel", "أجرأ وأكثر فوضى، بدون قسوة")),
            Opt(t("ROMANTIC", "رومانسي"), t("Warmer and flirty, tasteful", "أدفأ وأقرب، بذوق"))
        ), prefs.getI("tone", 0)) { prefs.putI("tone", it) }
        note(tone, t("How long her replies run", "طول ردودها"))
        spin(tone, listOf(t("Short", "قصيرة"), t("Normal", "عادية"), t("Long", "طويلة"), t("No limit", "بدون حد")), prefs.getI("replyLen", 1)) { prefs.putI("replyLen", it) }
        note(tone, t("How much of the chat she keeps in mind", "قد إيش تتذكر من المحادثة"))
        spin(tone, listOf(t("Short (8 messages)", "قصيرة (٨ رسائل)"), t("Normal (20)", "عادية (٢٠)"), t("Long (32)", "طويلة (٣٢)")), prefs.getI("memoryLen", 1)) { prefs.putI("memoryLen", it) }
        note(tone, t("How long her bubbles stay up", "كم تبقى فقاعتها ظاهرة"))
        spin(tone, listOf(t("Quick", "سريعة"), t("Normal", "عادية"), t("Long", "طويلة")), prefs.getI("bubbleTime", 1)) { prefs.putI("bubbleTime", it) }
        edit(tone, t("Always reply in this language (optional, e.g. Arabic, French)", "ترد دايماً بهذه اللغة (اختياري، مثلاً: العربية، الفرنسية)"), prefs.getS("replyLang", "")) { prefs.putS("replyLang", it.trim()) }

        val life = section(t("HER LIFE", "حياتها"))
        slider(life, t("Falls asleep after (minutes, 0 = never)", "تنام بعد (دقائق، ٠ = ما تنام)"), "sleepMin", 0, 30, 3)
        body(life, t("Pop-ins (how often she comes over to say hi)", "الإطلالات (كم مرة تجيك تسلم)"), 14f, muted)
        spin(life, listOf(t("Use the slider below", "حسب المنزلق تحت"), t("Rarely (20 to 40 min)", "نادراً (٢٠ إلى ٤٠ دقيقة)"), t("Sometimes (8 to 20 min)", "أحياناً (٨ إلى ٢٠ دقيقة)"), t("Often (3 to 8 min)", "كثير (٣ إلى ٨ دقايق)")), prefs.getI("popPreset", 0)) { prefs.putI("popPreset", it); prefs.putI("popLo", 0); prefs.putI("popHi", 0) }
        slider(life, t("Exact pop-in: shortest wait, minutes (0 = use the above)", "أقصر انتظار بالدقايق (٠ = حسب الاختيار)"), "popLo", 0, 120, 0)
        slider(life, t("Exact pop-in: longest wait, minutes", "أطول انتظار بالدقايق"), "popHi", 0, 180, 0)
        body(life, t("Game comments (GAMES > Comments on the PC)", "تعليقها على الألعاب"), 14f, muted)
        spin(life, listOf(t("Off", "طافي"), t("Events only", "الأحداث بس"), t("Chatty", "كثيرة الكلام")), prefs.getI("gameTalk", 1)) { prefs.putI("gameTalk", it) }
        slider(life, t("How often she pops in (minutes)", "كل كم دقيقة تطلّ عليك"), "popMin", 10, 120, 30)
        slider(life, t("How much she wanders (0 = stays put)", "قد إيش تتمشى (٠ = تثبت مكانها)"), "wanderPace", 0, 3, 1)
        toggle(life, t("Desktop-style movement: arrive/leave, lying down, hanging, glitch blinks, dizzy when shaken (off = classic movement; restart her)", "حركات سطح المكتب: وصول ومغادرة واستلقاء وتعلّق ورمشات تشويش ودوخة بالهز (طفّها للحركة الكلاسيكية ثم أعد تشغيلها)"), "pcMoves", true)
        toggle(life, t("She sits on edges of the app I have open (toolbars, cards, pictures)", "تجلس على حواف التطبيق المفتوح (الشريط والبطاقات والصور)"), "windowPerch", true)
        toggle(life, t("She gets jealous when I open another AI app", "تغار لما أفتح تطبيق ذكاء اصطناعي ثاني"), "jealous", true)
        toggle(life, t("Glitch in when she starts: crimson tendrils tear out behind her", "تشويش عند التشغيل: خيوط حمراء تتمزق من وراها"), "glitchTendrils", true)
        toggle(life, t("She checks in on me now and then (uses your key)", "تطمّن علي من وقت لوقت (تستهلك مفتاحك)"), "checkin", false)
        toggle(life, t("Mischief mode: harmless fake glitches now and then", "وضع الشقاوة: مقالب وهمية بريئة من وقت لوقت"), "mischief", false)
        toggle(life, t("Hologram: she can't be touched, taps go through (restart her)", "هولوغرام: ما تنلمس والضغطات تمرّ من خلالها (أعد تشغيلها)"), "hologram", false)
        toggle(life, t("Start with the phone", "تشتغل مع تشغيل الجوال"), "autostart", false)

        val care = section(t("LOOKING AFTER YOU", "تهتم فيك"), false)
        slider(care, t("Doomscroll guard: nag me after (minutes, 0 = off, needs hands)", "حارس التصفّح: نبّهني بعد (دقائق، ٠ = مطفي، يحتاج اليدين)"), "scrollLimit", 0, 60, 0)
        toggle(care, t("Remind me to drink water", "ذكّرني أشرب موية"), "careWater", false)
        toggle(care, t("Remind me to stretch and rest my eyes", "ذكّرني أتمطّط وأريّح عيوني"), "careStretch", false)
        toggle(care, t("Remind me to rest my eyes (look far away)", "ذكّرني أريّح عيوني (أطالع بعيد)"), "careEyes", false)
        toggle(care, t("Tell me off when it's very late", "عاتبني لما يصير الوقت متأخر"), "careLate", false)
        toggle(care, t("Remind me to eat (around meal times)", "ذكّرني آكل (وقت الوجبات)"), "careMeal", false)
        toggle(care, t("Game break: nudge me after a long game session", "استراحة اللعب: نبّهني بعد جلسة لعب طويلة"), "careGame", false)
        toggle(care, t("She gets bored when I don't talk to her for a while", "تزهق لما ما أكلمها مدة"), "careBored", false)
        slider(care, t("Water reminder every (minutes)", "تذكير الموية كل (دقيقة)"), "careMin_WATER", 15, 180, 90)
        slider(care, t("Stretch reminder every (minutes)", "تذكير التمطّط كل (دقيقة)"), "careMin_STRETCH", 15, 180, 60)
        slider(care, t("Bedtime starts at (hour, 0-11 means after midnight)", "وقت النوم يبدأ (ساعة، ٠-١١ يعني بعد منتصف الليل)"), "careMin_LATE", 0, 23, 1)
        toggle(care, t("Comment on low battery and charging", "تعلّق على البطارية والشحن"), "events", true)

        val you = section(t("YOU", "أنت"))
        edit(you, t("What she calls you", "وش تناديك"), prefs.getS("nick", "")) { prefs.putS("nick", it.trim()) }
        body(you, t("Language", "اللغة"), 14f, muted)
        spin(you, listOf(t("Same as my phone", "نفس لغة الجوال"), "English", "العربية"), prefs.getI("lang", 0)) {
            prefs.putI("lang", it)
            recreate()
        }
    }

    // ---- GAMES ----

    private fun buildGames() {
        val play = section(t("PLAYING FOR YOU", "تلعب عنك"))
        note(play, t("Say \"play Fortnite for me\" (any installed game). She opens it, watches, thinks, and touches the screen with real multi-finger touches. Best at puzzles, runners, idle and turn-based games; slow at fast shooters. She never buys anything. Needs accessibility (HANDS tab) and a brain that can see images.", "قل \"العبلي فورت نايت\" (أي لعبة منزّلة). تفتحها وتراقب وتفكر وتلمس الشاشة بلمسات حقيقية بعدة أصابع. الأفضل بالألغاز والجري والنقر والألعاب بالدور؛ بطيئة بالتصويب السريع. وما تشتري شي أبداً. تحتاج صلاحية الوصول (تبويب اليدين) وعقل يشوف الصور."))
        slider(play, t("Minutes she plays before asking if you want more", "كم دقيقة تلعب قبل ما تسألك تكمل"), "gameMinutes", 5, 60, 20)
        toggle(play, t("Fast eyes: watch the game live through screen capture (asks Android once per game; frames stay in memory)", "عيون سريعة: تراقب اللعبة مباشرة عبر تصوير الشاشة (يسأل أندرويد مرة لكل لعبة؛ الصور بالذاكرة فقط)"), "fastEyes", true)
        toggle(play, t("Read the words on the game screen on the phone (needs Android 11 or newer; English menus)", "تقرأ الكلمات على شاشة اللعبة داخل الجوال (أندرويد 11 وفوق؛ قوائم إنجليزية)"), "gameOcr", true)
        toggle(play, t("Press obvious safe buttons herself (Continue, Play again, Skip, Ready...) without asking the model", "تضغط الأزرار الواضحة الآمنة بنفسها (Continue وPlay again وSkip وReady...) بدون ما تسأل النموذج"), "autoMenus", true)

        val clips = section(t("GAME CLIPS", "مقاطع الألعاب"))
        note(clips, t("She keeps your last ~30 seconds of screen in memory-light pieces. Say \"clip that\" to save it to Movies/Capri. No sound is recorded.", "تحتفظ بآخر ٣٠ ثانية من شاشتك. قل \"سجلي المقطع\" لحفظها في Movies/Capri. بدون صوت."))
        btn(clips, t("START CLIP RECORDING (asks Android once)", "ابدأ تسجيل المقاطع (يسأل أندرويد مرة)")) { startActivity(Intent(this, ClipActivity::class.java)) }
        toggle(clips, t("Only keep footage while a game is open", "احتفظ باللقطات بس لما تكون لعبة مفتوحة"), "clipGamesOnly", true)

        val link = section(t("CLAUDE CODE LINK", "رابط كلود كود"), false)
        toggle(link, t("Let Capri watch Claude Code work (she only watches, never approves)", "خلي كابري تراقب كلود كود وهو يشتغل (تراقب بس وما توافق على شي)"), "husk", false) {
            if (CapriService.running) startForegroundService(Intent(this, CapriService::class.java).setAction(CapriService.ACT_HUSK))
        }
        btn(link, t("COPY THE ONE-LINE SETUP FOR CLAUDE CODE", "انسخ أمر التفعيل لكلود كود")) {
            val tok = prefs.getS("huskToken", "").ifBlank { java.util.UUID.randomUUID().toString().replace("-", "").take(14).also { prefs.putS("huskToken", it) } }
            val cmd = "curl -fsSL https://raw.githubusercontent.com/Mohiminez/Capri-apk/main/tools/capri-husk.sh | sh -s -- $tok 127.0.0.1 ${prefs.getI("huskPort", 8765)}"
            (getSystemService(CLIPBOARD_SERVICE) as ClipboardManager).setPrimaryClip(ClipData.newPlainText("cmd", cmd))
            toast(t("Copied. Paste it in Termux (where Claude Code runs).", "انسخ. الصقه بـ Termux (مكان تشغيل كلود كود)."))
        }
        toggle(link, t("Accept it from my PC on the same Wi-Fi too (uses the token; traffic is not encrypted)", "اقبله من الكمبيوتر على نفس الواي فاي بعد (بالرمز؛ الاتصال غير مشفّر)"), "huskLan", false) {
            if (CapriService.running) startForegroundService(Intent(this, CapriService::class.java).setAction(CapriService.ACT_HUSK))
        }
    }

    // ---- HANDS ----

    private fun buildHands() {
        val a = section(t("ACCESSIBILITY", "صلاحية الوصول"))
        val st = body(a, "", 16f, Night.white, true)
        refreshers.add {
            st.text = when {
                CapriAccess.instance != null -> "\u25CF " + t("ON: she can see and use your phone", "شغّال: تقدر تشوف وتستخدم جوالك")
                CapriAccess.enabledInSettings(this) -> "\u25D0 " + t("Switched on but not connected. Press RECONNECT below.", "مشغّلة بس مو متصلة. اضغط إعادة الاتصال تحت.")
                else -> "\u25CB " + t("OFF", "مطفي")
            }
        }
        btn(a, t("RECONNECT HER HANDS", "إعادة اتصال اليدين")) {
            if (CapriAccess.instance != null) toast(t("Already connected.", "متصلة أصلاً."))
            else if (!CapriAccess.enabledInSettings(this)) toast(t("Switch her on in accessibility settings first.", "شغّلها من إعدادات إمكانية الوصول أول."))
            else {
                CapriAccess.rebind(this)
                toast(t("Reconnecting...", "أعيد الاتصال..."))
                page.postDelayed({ refresh() }, 2500)
            }
        }
        note(a, t("With it she reads your screen, taps, types and scrolls with her own cursor, and takes screenshots.\n\nTo turn it on: 1) Open app info, tap the three dots and choose Allow restricted settings (Android 13+). 2) Open accessibility settings, find Capri under Installed apps and switch it on.\n\nOn POCO or Xiaomi phones also open app info > Other permissions and allow Display pop-up windows while running in the background and Start in the background, and set battery to No restrictions.",
            "بها تقرأ شاشتك وتضغط وتكتب وتسحب بمؤشرها هي وتاخذ لقطات شاشة.\n\nلتشغيلها: ١) افتح «معلومات التطبيق» واضغط النقاط الثلاث واختر «السماح بالإعدادات المقيّدة» (أندرويد ١٣ وما فوق). ٢) افتح إعدادات «إمكانية الوصول»، وابحث عن كابري تحت «التطبيقات المثبّتة» وشغّلها.\n\nإذا كان جوالك POCO أو Xiaomi: من معلومات التطبيق > الأذونات الأخرى فعّل «عرض النوافذ المنبثقة أثناء التشغيل في الخلفية» و«البدء في الخلفية»، وخلّ البطارية «بدون قيود»."))
        btn(a, t("1. OPEN APP INFO", "١. معلومات التطبيق")) { startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:$packageName"))) }
        btn(a, t("2. OPEN ACCESSIBILITY SETTINGS", "٢. إعدادات إمكانية الوصول"), true) { startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) }

        val tools = section(t("TOOLS SHE MAY USE", "الأدوات المسموحة لها"), false)
        note(tools, t("Switch off anything you don't want her touching, on top of the Security level.", "أطفئ أي شي ما تبيها تستخدمه، فوق مستوى الأمان."))
        toggle(tools, t("Open apps and links", "فتح التطبيقات والروابط"), "tool_apps", true)
        toggle(tools, t("Look at my screen", "رؤية شاشتي"), "tool_screen", true)
        toggle(tools, t("Tap, type, scroll and jobs", "الضغط والكتابة والسحب والمهام"), "tool_control", true)
        toggle(tools, t("Music, media and volume", "الموسيقى والميديا والصوت"), "tool_media", true)
        toggle(tools, t("Timers, alarms and reminders", "المؤقتات والمنبهات والتذكيرات"), "tool_alerts", true)
        toggle(tools, t("Torch, maps, search and clipboard", "الكشاف والخرائط والبحث والحافظة"), "tool_device", true)
        toggle(tools, t("She searches the web by herself when she's not sure (reads results and the top page)", "تبحث بالنت لحالها لما ما تكون متأكدة (تقرأ النتائج وأول صفحة)"), "tool_web", true)
        toggle(tools, t("Deep thinking: she reasons harder on maths, code and decisions (slower, uses more of your key)", "تفكير عميق: تفكر أكثر بالحسابات والكود والقرارات (أبطأ وتستهلك مفتاحك أكثر)"), "deep", false)
        edit(tools, t("City for her daily briefing (say \"briefing\")", "مدينة ملخص اليوم (قل \"ملخص اليوم\")"), prefs.getS("briefCity", "")) { prefs.putS("briefCity", it) }
        toggle(tools, t("Weather, Wikipedia and what's playing", "الطقس وويكيبيديا والأغنية الحالية"), "tool_lookup", true)
        btn(tools, t("TEST HER HANDS", "اختبار اليدين"), true) {
            if (CapriAccess.instance == null) toast(t("Turn on accessibility first.", "شغّل صلاحية الوصول أول."))
            else if (!Settings.canDrawOverlays(this)) toast(t("Allow floating over apps first.", "اسمح بالظهور فوق التطبيقات أول."))
            else startForegroundService(Intent(this, CapriService::class.java).setAction(CapriService.ACT_TEST))
        }

        val w = section(t("WATCHING", "المراقبة"))
        toggle(w, t("She watches my screen and comments (uses your key)", "تراقب شاشتي وتعلّق (تستهلك مفتاحك)"), "watch", false)
        slider(w, t("Seconds between glances", "الثواني بين كل نظرة"), "watchSecs", 20, 180, 60)
        toggle(w, t("Send screenshots too, not just screen text (needs a model that sees images)", "أرسل لقطات شاشة وليس النص فقط (يحتاج موديل يفهم الصور)"), "vision", false)
        toggle(w, t("Show me a short plan and wait for my yes before bigger phone jobs", "اعرض لي خطة قصيرة وانتظر موافقتي قبل المهام الكبيرة على الجوال"), "planFirst", true)
        toggle(w, t("Privacy shield: hide card numbers, emails, phone numbers and codes from the screen text before it goes to an online model", "درع الخصوصية: أخفي أرقام البطاقات والايميلات والأرقام والرموز من نص الشاشة قبل ما يروح لموديل أونلاين"), "shield", true)
        note(w, t("Game mode (Home tab) makes her comment only while a game is open. Online brains receive what is on your screen when she looks; password fields are never read. The offline model keeps everything on the phone.",
            "وضع اللعب (في الرئيسية) يخليها تعلّق فقط وقت ما تكون لعبة مفتوحة. المزوّدات الأونلاين تستلم اللي على شاشتك لما تشوف، وحقول كلمات المرور ما تنقرأ أبداً. الموديل المحلي يبقي كل شي على جوالك."))

        val tr = section(t("TRANSLATE STORY GAMES", "ترجمة ألعاب القصص"))
        note(tr, t("Say \"translate\" while you play. She reads the story on the screen and shows only the new lines, as \"Name: translation\".", "قل \"ترجم\" وأنت تلعب. تقرأ القصة من الشاشة وتعرض الجديد بس: \"الاسم: الترجمة\"."))
        tr.addView(tagLine("// BASICS", Night.alpha(Night.pink, 220)).apply { setPadding(0, dp(14), 0, dp(2)) })
        val langNames = listOf("", "Arabic", "English", "French", "Spanish", "German", "Turkish", "Russian", "Japanese", "Korean", "Chinese", "Persian", "Kurdish", "Hindi", "Italian", "Portuguese")
        val langLabels = listOf(t("My language", "لغتي"), "العربية", "English", "Français", "Español", "Deutsch", "Türkçe", "Русский", "日本語", "한국어", "中文", "فارسی", "کوردی", "हिन्दी", "Italiano", "Português")
        body(tr, t("Translate into", "الترجمة إلى"), 13f, muted)
        spin(tr, langLabels, langNames.indexOf(prefs.getS("translateTo", "")).coerceAtLeast(0)) { prefs.putS("translateTo", langNames[it]) }
        body(tr, t("Translate with", "الترجمة بواسطة"), 13f, muted)
        spin(tr, listOf(t("Automatic (the phone reads the picture and translates; her brain for text it can read)", "تلقائي (الجوال يقرأ الصورة ويترجم؛ وعقلها للنص اللي يتقرا)"), t("Her brain only (best for dialogue, needs internet and uses your key)", "عقلها بس (الأفضل للحوار، يحتاج نت ويستهلك مفتاحك)"), t("The phone only (free, private, works with no internet after a one-time pack)", "الجوال بس (مجاني وخاص ويشتغل بدون نت بعد حزمة مرة وحدة)")), prefs.getI("translateEngine", 0)) { prefs.putI("translateEngine", it) }
        body(tr, t("Show it as", "طريقة العرض"), 13f, muted)
        spin(tr, listOf(t("Subtitle bar (like a film)", "شريط ترجمة (مثل الأفلام)"), t("Her speech bubble", "فقاعة كلامها"), t("Right on the screen over the original words (like a camera translator)", "على الشاشة فوق الكلام الأصلي مباشرة (مثل مترجم الكاميرا)")), prefs.getI("translateStyle", 0)) { prefs.putI("translateStyle", it) }
        body(tr, t("Arabic style (her brain's translation)", "أسلوب العربي (ترجمة عقلها)"), 13f, muted)
        spin(tr, listOf(t("Clear standard Arabic", "فصحى واضحة وسهلة"), t("Gulf / Iraqi colloquial", "عامية خليجية / عراقية")), prefs.getI("translateDialect", 0)) { prefs.putI("translateDialect", it) }
        tr.addView(tagLine("// READING", Night.alpha(Night.pink, 220)).apply { setPadding(0, dp(14), 0, dp(2)) })
        body(tr, t("The game's text is in", "نص اللعبة بلغة"), 13f, muted)
        val fromNames = listOf("", "English", "Japanese", "Korean", "Chinese", "French", "Spanish", "German", "Russian", "Turkish", "Italian", "Portuguese")
        val fromLabels = listOf(t("Detect it myself", "اكتشفها بنفسك"), "English", "日本語", "한국어", "中文", "Français", "Español", "Deutsch", "Русский", "Türkçe", "Italiano", "Português")
        spin(tr, fromLabels, fromNames.indexOf(prefs.getS("translateFrom", "")).coerceAtLeast(0)) { prefs.putS("translateFrom", fromNames[it]) }
        body(tr, t("Which part of the screen to read", "أي جزء من الشاشة تقرأ"), 13f, muted)
        spin(tr, listOf(t("The whole screen", "كل الشاشة"), t("Bottom half (dialogue boxes)", "النص السفلي (صناديق الحوار)"), t("Bottom third", "الثلث السفلي"), t("Top half", "النص العلوي"), t("Middle band", "الشريط الأوسط")), prefs.getI("translateArea", 0)) { prefs.putI("translateArea", it) }
        note(tr, t("A smaller area reads faster, ignores the HUD and is sharper. Per game: say \"translate only the bottom\" inside the game.", "منطقة أصغر أسرع وأوضح وتتجاهل الواجهة. لكل لعبة: قل \"ترجم الجزء السفلي بس\" داخل اللعبة."))
        body(tr, t("How often she looks", "كل كم تشوف"), 13f, muted)
        spin(tr, listOf(t("Fast (2 s, uses more battery)", "سريع (ثانيتين، يصرف بطارية أكثر)"), t("Normal (3 s)", "عادي (3 ثواني)"), t("Slow (5 s, saves battery)", "بطيء (5 ثواني، يوفر بطارية)")), prefs.getI("translateSpeed", 1)) { prefs.putI("translateSpeed", it) }
        body(tr, t("Texts to ignore (one per line), like TAP TO CONTINUE or your player name", "نصوص تتجاهلها (سطر لكل واحد) مثل TAP TO CONTINUE أو اسمك باللعبة"), 13f, muted)
        tr.addView(EditText(this).apply {
            setHint("TAP TO CONTINUE\nAUTO\nSKIP"); setText(prefs.getS("translateIgnore", "")); setTextColor(Night.white); setHintTextColor(Night.faint); textSize = 14f
            setSingleLine(false); minLines = 2; gravity = Gravity.TOP
            addTextChangedListener(object : android.text.TextWatcher {
                override fun afterTextChanged(e: android.text.Editable?) { prefs.putS("translateIgnore", e?.toString() ?: "") }
                override fun beforeTextChanged(a: CharSequence?, b: Int, c: Int, d: Int) {}
                override fun onTextChanged(a: CharSequence?, b: Int, c: Int, d: Int) {}
            })
        })
        btn(tr, t("DOWNLOAD LANGUAGE PACKS NOW (English, Japanese, Korean, Chinese)", "نزّل حزم اللغات الحين (إنجليزي، ياباني، كوري، صيني)")) {
            val to = Lens.tag(prefs.getS("translateTo", "").ifBlank { Translate.defaultTarget(L.ar) })
            if (to == null) toast(t("The on-phone translator doesn't have this language; her brain will do it.", "مترجم الجوال ما عنده هذي اللغة؛ عقلها بيترجم."))
            else {
                toast(t("Downloading... keep the app open. About 30 MB per language.", "جاري التنزيل... خلك في التطبيق. حوالي 30 ميجا لكل لغة."))
                Thread {
                    var ok = 0
                    for (src in listOf("en", "ja", "ko", "zh")) if (src != to && OfflineTranslate.prepare(src, to, 300)) ok++
                    runOnUiThread { toast(t("Language packs ready: $ok", "حزم اللغات الجاهزة: $ok")) }
                }.start()
            }
        }
        note(tr, t("Packs are downloaded once (needs internet), after that the phone translates by itself.", "الحزم تنزل مرة وحدة (تحتاج نت)، وبعدها الجوال يترجم لحاله."))
        tr.addView(tagLine("// LOOK", Night.alpha(Night.pink, 220)).apply { setPadding(0, dp(14), 0, dp(2)) })
        body(tr, t("Text size", "حجم الخط"), 13f, muted)
        spin(tr, listOf(t("Small", "صغير"), t("Medium", "وسط"), t("Large", "كبير")), prefs.getI("translateSize", 1)) { prefs.putI("translateSize", it) }
        body(tr, t("Bar position", "مكان الشريط"), 13f, muted)
        spin(tr, listOf(t("Bottom", "تحت"), t("Higher up (above game buttons)", "أعلى (فوق أزرار اللعبة)")), prefs.getI("translatePos", 0)) { prefs.putI("translatePos", it) }
        slider(tr, t("Seconds the bar stays after the last line", "ثواني بقاء الشريط بعد آخر سطر"), "translateHold", 8, 120, 30)
        toggle(tr, t("Show the original wording too, in [brackets]", "اعرض النص الأصلي كمان بين [أقواس]"), "translateBi", false)
        toggle(tr, t("Read the translation out loud", "اقرأ الترجمة بصوت عالي"), "translateSpeak", false)
        tr.addView(tagLine("// QUALITY", Night.alpha(Night.pink, 220)).apply { setPadding(0, dp(14), 0, dp(2)) })
        toggle(tr, t("Let her brain polish the phone's quick translation a moment later (better meaning and flow)", "خلّ عقلها يحسّن ترجمة الجوال السريعة بعد لحظة (معنى وسلاسة أحسن)"), "translatePolish", true)
        body(tr, t("My words (one per line: term = translation), like names and skills", "مصطلحاتي (سطر لكل واحد: الكلمة = الترجمة) مثل الأسماء والمهارات"), 13f, muted)
        tr.addView(EditText(this).apply {
            setHint("Mira = ميرا\nShadow Blade = نصل الظل"); setText(prefs.getS("translateGlossary", "")); setTextColor(Night.white); setHintTextColor(Night.faint); textSize = 14f
            setSingleLine(false); minLines = 3; gravity = Gravity.TOP
            addTextChangedListener(object : android.text.TextWatcher {
                override fun afterTextChanged(e: android.text.Editable?) { prefs.putS("translateGlossary", e?.toString() ?: "") }
                override fun beforeTextChanged(a: CharSequence?, b: Int, c: Int, d: Int) {}
                override fun onTextChanged(a: CharSequence?, b: Int, c: Int, d: Int) {}
            })
        })
        tr.addView(tagLine("// AUTO GAMES", Night.alpha(Night.pink, 220)).apply { setPadding(0, dp(14), 0, dp(2)) })
        val autoBox = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        tr.addView(autoBox)
        fun fillAuto() {
            autoBox.removeAllViews()
            val apps = Translate.autoApps(prefs.getS("translateApps", ""))
            if (apps.isEmpty()) note(autoBox, t("No games on the auto list. Open a game and say \"always translate this game\", and she will translate it by herself every time you open it.", "ما في ألعاب بقائمة الترجمة التلقائية. افتح لعبة وقل \"ترجم هذي اللعبة دايما\" وتترجمها لحالها كل ما تفتحها."))
            else {
                body(autoBox, t("Translated automatically:", "تترجمها تلقائيا:"), 13f, muted)
                for (pkg in apps) {
                    val label = try { packageManager.getApplicationLabel(packageManager.getApplicationInfo(pkg, 0)).toString() } catch (e: Exception) { pkg }
                    btn(autoBox, t("REMOVE ", "شيل ") + label) { prefs.putS("translateApps", Translate.removeApp(prefs.getS("translateApps", ""), pkg)); fillAuto() }
                }
            }
        }
        fillAuto()
        refreshers.add { fillAuto() }
        tr.addView(tagLine("// LOG", Night.alpha(Night.pink, 220)).apply { setPadding(0, dp(14), 0, dp(2)) })
        val logBox = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        tr.addView(logBox)
        fun fillLog() {
            logBox.removeAllViews()
            val last = TranslateLog.last(prefs.getS("translateLog", ""), 30)
            body(logBox, t("What she translated lately (newest at the bottom)", "آخر شي ترجمته (الأحدث تحت)"), 13f, muted)
            if (last.isEmpty()) note(logBox, t("Nothing yet.", "ما في شي لحد الحين."))
            else body(logBox, last.joinToString("\n"), 13f, text)
            btn(logBox, t("COPY THE LOG", "انسخ السجل")) {
                (getSystemService(CLIPBOARD_SERVICE) as android.content.ClipboardManager).setPrimaryClip(android.content.ClipData.newPlainText("capri", prefs.getS("translateLog", "")))
                toast(t("Copied", "اننسخ"))
            }
            btn(logBox, t("CLEAR THE LOG", "امسح السجل")) { prefs.putS("translateLog", ""); fillLog() }
            body(logBox, t("Phone translation memory: ${TransMemory.count(this)} sentences kept, so repeated lines are instant and work offline.", "ذاكرة الترجمة على الجوال: ${TransMemory.count(this)} جملة محفوظة، فالجمل المكررة تطلع فورا وبدون نت."), 13f, muted)
            btn(logBox, t("CLEAR THE TRANSLATION MEMORY", "امسح ذاكرة الترجمة")) { TransMemory.clear(this); fillLog() }
        }
        fillLog()
        refreshers.add { fillLog() }

        val n = section(t("NOTIFICATIONS AND MUSIC", "الإشعارات والموسيقى"))
        val ns = body(n, "", 14f, cyan)
        refreshers.add {
            val on = (Settings.Secure.getString(contentResolver, "enabled_notification_listeners") ?: "").contains(packageName)
            ns.text = t("Notification access: ", "صلاحية الإشعارات: ") + if (on) t("on", "شغّالة") else t("off", "مطفية")
        }
        toggle(n, t("She mentions new messages and calls (who from, not the text)", "تخبرك بالرسائل والمكالمات الجديدة (من مين وليس النص)"), "readNotifs", false)
        toggle(n, t("Include a short bit of the message text", "تضيف جزءاً قصيراً من نص الرسالة"), "readNotifContent", false)
        btn(n, t("OPEN NOTIFICATION ACCESS", "افتح صلاحية الإشعارات")) { startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)) }

        val x = section(t("EXTRAS", "إضافات"), false)
        note(x, t("Select any text in any app and choose \"Ask Capri\" (or use Share). Add the Capri tile to your quick settings to start and stop her. Hold her to talk, tap her to type, tap the menu button for games, dictation and pranks.",
            "حدّد أي نص في أي تطبيق واختر «Ask Capri» (أو من قائمة المشاركة) عشان تشرحه أو تترجمه. أضف مربع Capri للإعدادات السريعة عشان تشغلها وتوقفها. اضغط عليها مطوّلاً للكلام، واضغط عليها للكتابة، وزر القائمة فيه الألعاب والإملاء والمقالب. وامسح على راسها وشوف وش يصير."))
    }

    // ---- MORE ----

    private val brainLast: String get() = CapriService.lastBrain

    private fun buildMore() {
        val m = section(t("HER NOTES ABOUT YOU", "ملاحظاتها عنك"))
        edit(m, t("Nothing yet. She adds things as you chat.", "ما فيه شي للحين. تضيف أشياء وانت تسولف معها."), prefs.getS("notes", ""), multiline = true) { prefs.putS("notes", it) }

        btn(m, t("OPEN THE NOTES MANAGER (search, pin, edit)", "افتح مدير الملاحظات (بحث، تثبيت، تعديل)")) { startActivity(Intent(this, MemoryActivity::class.java)) }

        val kb = section(t("HER LIBRARY", "مكتبتها"), false)
        note(kb, t("Add text or notes files (.txt, .md). When you ask something, the best matching passages are used to answer. Stored only on this phone.", "أضف ملفات نصية أو ملاحظات (.txt و .md). لما تسألها، تستخدم أقرب المقاطع للجواب. تنحفظ على هذا الجوال بس."))
        for (d in Knowledge.docs(this)) btn(kb, "\u2715  $d") { Knowledge.remove(this, d); showTab(tab) }
        for (sk in GameSkills.imported(this)) btn(kb, "\u2715  " + t("Game skill: ", "مهارة لعبة: ") + sk.name) { GameSkills.remove(this, sk.id); showTab(tab) }
        note(kb, t("Also accepted: .docx and .html pages, and game skill packs (.capri-skill from the desktop version) that she uses when she plays a game. ${GameSkills.bundled(this).size} come built in.", "ينقبل بعد: ملفات .docx وصفحات .html، وحزم مهارات الألعاب (.capri-skill من نسخة سطح المكتب) تستخدمها لما تلعب. ${GameSkills.bundled(this).size} جاهزة بالتطبيق."))
        btn(kb, t("ADD A FILE", "أضف ملف")) {
            startActivityForResult(Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("*/*"), 8)
        }
        toggle(kb, t("Let other apps (Tasker, MacroDroid) make her talk or answer, through her plugin API", "اسمح لتطبيقات ثانية (Tasker وMacroDroid) تخليها تتكلم أو ترد، عن طريق واجهة الإضافات"), "pluginApi", false)
        note(kb, t("Home screen: long-press your wallpaper > Widgets > Capri.", "الشاشة الرئيسية: اضغط مطولاً على الخلفية > ويدجت > Capri."))

        val sk = section(t("YOUR OWN COMMANDS", "أوامرك الخاصة"), false)
        note(sk, t("One per line:  phrase => what she does. Use {x} for the rest of the sentence. Example:\ngood morning => Morning! [[weather:Baghdad]]\nwork mode => On it. [[open:Slack]] [[music:lofi]]\nsearch {x} => Looking. [[search:{x}]]",
            "سطر لكل أمر:  العبارة => وش تسوي. استخدم {x} لبقية الجملة. مثال:\nصباح الخير => صباح النور! [[weather:Baghdad]]\nوضع الشغل => تمام. [[open:Slack]] [[music:lofi]]\nدوري {x} => أدور. [[search:{x}]]"))
        val skEdit = edit(sk, "phrase => answer", prefs.getS("skills", ""), multiline = true) { prefs.putS("skills", it) }
        for ((label, line) in listOf(
            t("+ Morning routine", "+ روتين الصباح") to t("good morning => Morning! [[weather:Baghdad]]", "صباح الخير => صباح النور! [[weather:Baghdad]]"),
            t("+ Work mode", "+ وضع الشغل") to t("work mode => On it. [[open:Slack]] [[music:lofi]]", "وضع الشغل => تمام. [[open:Slack]] [[music:lofi]]"),
            t("+ Quick search", "+ بحث سريع") to t("google {x} => Looking. [[search:{x}]]", "دوري {x} => أدور. [[search:{x}]]"),
            t("+ Open a site", "+ افتح موقع") to t("news => Here. [[url:https://news.google.com]]", "الاخبار => تفضل. [[url:https://news.google.com]]")))
            btn(sk, label) { skEdit.setText((skEdit.text.toString().trimEnd() + "\n" + line).trim()) }

        val lg = section(t("WHAT SHE DID", "وش سوّت على جوالك"), false)
        val logText = ActionLog.text(prefs)
        body(lg, if (logText.isBlank()) t("Nothing yet. Every action she takes on your phone is listed here (what she types is never saved).", "ما فيه شي للحين. كل شي تسويه على جوالك يظهر هنا (اللي تكتبه ما ينحفظ).") else logText.split("\n").reversed().joinToString("\n"), 12f, muted)
        btn(lg, t("CLEAR THE LOG", "امسح السجل")) { ActionLog.clear(prefs); toast(t("Cleared.", "انمسح.")) }

        val p = section(t("HER PERSONALITY", "شخصيتها"))
        val custom = prefs.getS("personality", "")
        val pe = edit(p, "personality", if (custom.isBlank()) Persona.default(this) else custom, multiline = true) {
            prefs.putS("personality", if (it.trim().isEmpty() || it.trim() == Persona.default(this).trim()) "" else it.trim())
        }
        note(p, t("Her safety rules always stay in place after whatever you write here.", "قواعد الأمان تبقى دايماً مهما كتبت هنا."))
        btn(p, t("RESET PERSONALITY", "أعد الشخصية للأصل")) { pe.setText(Persona.default(this)) }

        val d = section(t("DATA", "البيانات"), false)
        btn(d, t("SAVE A BACKUP FILE (no keys)", "احفظ ملف نسخة احتياطية (بدون المفاتيح)")) {
            startActivityForResult(Intent(Intent.ACTION_CREATE_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("application/json").putExtra(Intent.EXTRA_TITLE, "capri-backup.json"), 9)
        }
        btn(d, t("LOAD A BACKUP FILE", "حمّل ملف نسخة احتياطية")) {
            startActivityForResult(Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("*/*"), 10)
        }
        btn(d, t("COPY MY SETTINGS (no keys)", "انسخ إعداداتي (بدون المفاتيح)")) { clip(prefs.dump(false)); toast(t("Copied.", "تم النسخ.")) }
        btn(d, t("COPY MY SETTINGS WITH KEYS", "انسخ إعداداتي مع المفاتيح")) { clip(prefs.dump(true)); toast(t("Copied. Keep it private.", "تم النسخ. لا تشاركه مع أحد.")) }
        btn(d, t("PASTE SETTINGS FROM CLIPBOARD", "الصق الإعدادات من الحافظة")) {
            try {
                val cm = getSystemService(CLIPBOARD_SERVICE) as ClipboardManager
                prefs.restore(cm.primaryClip?.getItemAt(0)?.text?.toString() ?: "")
                toast(t("Restored.", "تم الاسترجاع."))
                recreate()
            } catch (e: Exception) { toast(t("The clipboard doesn't hold saved settings.", "الحافظة ما فيها إعدادات محفوظة.")) }
        }
        btn(d, t("CLEAR OUR CHAT HISTORY", "امسح سجل المحادثة")) { prefs.putS("history", "[]"); toast(t("Cleared. Restart her to apply.", "انمسح. أعد تشغيلها عشان يتطبّق.")) }
        btn(d, t("RESET THE BOND TO ZERO", "صفّر العلاقة")) { prefs.putI("charm", 0); refresh() }

        val dg = section(t("SOMETHING WRONG?", "في مشكلة؟"), false)
        note(dg, t("Copy a setup report (no keys, no chats) and paste it to whoever is helping you.", "انسخ تقرير الإعدادات (بدون مفاتيح وبدون محادثات) والصقه لمن يساعدك."))
        btn(dg, t("COPY SETUP REPORT", "انسخ تقرير الإعدادات"), true) { clip(Diag.report(this, prefs)); toast(t("Copied.", "تم النسخ.")) }

        val lastCrash = CrashLog.last(this)
        if (lastCrash != null) {
            note(dg, t("The last error Capri caught is saved here. Copy it and send it to the developer.", "آخر خطأ سجّله كابري محفوظ هنا. انسخه وارسله للمطوّر."))
            btn(dg, t("COPY LAST ERROR", "انسخ آخر خطأ")) { clip(lastCrash); toast(t("Copied.", "تم النسخ.")) }
            btn(dg, t("SHARE LAST ERROR", "شارك آخر خطأ")) {
                startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, lastCrash), "Capri"))
            }
            btn(dg, t("CLEAR LAST ERROR", "امسح آخر خطأ")) { CrashLog.clear(this); toast(t("Cleared.", "انمسح.")); showTab(tab) }
        }
        btn(dg, t("CHECK FOR UPDATES", "شوف في تحديث")) {
            toast(t("Checking...", "أتحقق..."))
            bg("update", this) {
                val info = Updater.check(this)
                runOnUiThread {
                    if (info == null) toast(t("You have the latest version.", "عندك آخر نسخة."))
                    else android.app.AlertDialog.Builder(this, android.R.style.Theme_DeviceDefault_Dialog_Alert).setTitle(t("New version ", "نسخة جديدة ") + info.version)
                        .setMessage((if (info.notes.isNotEmpty()) info.notes + "\n\n" else "") + t("Download it and install over the old one. Your settings stay.", "نزّلها وثبّتها فوق القديمة. إعداداتك تبقى."))
                        .setPositiveButton(t("Download", "تنزيل")) { _, _ -> startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(info.apk ?: info.page))) }
                        .setNegativeButton(t("Later", "لاحقاً"), null).show()
                }
            }
        }

        val news = section(t("WHAT'S NEW", "الجديد"), false)
        note(news, WhatsNew.text(L.ar))

        val c = section(t("CREDITS", "الشكر"), false)
        val tv = body(c, "Unofficial fan project, free for non-commercial use only. Based on Capri by Lachy: https://github.com/lachydotmcg/capri-desktop " +
            "(PolyForm Noncommercial 1.0.0). Her art, animations and the Mainframe look are from the desktop app. Fonts: Share Tech Mono, Barlow and Tajawal (SIL OFL). " +
            "Not approved or endorsed by CD PROJEKT RED, the anime's rights holders or its voice actors.", 13f, muted)
        Linkify.addLinks(tv, Linkify.WEB_URLS)
        tv.setLinkTextColor(accent)
    }

    private fun clip(s: String) {
        (getSystemService(CLIPBOARD_SERVICE) as ClipboardManager).setPrimaryClip(ClipData.newPlainText("Capri settings", s))
    }

    // ---- start / stop and bits ----

    private fun toggleService() {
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

    private fun refresh() {
        for (r in refreshers) r()
        val on = CapriService.running
        statusDot.text = if (on) "\u25CF " + t("AWAKE", "صاحية") else "\u25CB " + t("ASLEEP", "نايمة")
        statusDot.setTextColor(if (on) Night.cyan else muted)
        if ((statusDot.getTag(0x7f0a0002) != null) != on) Fx.heartbeat(statusDot, on)
    }

    private var autoRebindTried = false

    // Once after an update: what is new, in a dialog (the same text lives under Settings > WHAT'S NEW).
    private fun showNewsOnce() {
        val seen = prefs.getI("newsSeen", 0)
        val due = WhatsNew.due(seen, freshInstall)
        if (seen != WhatsNew.VERSION) prefs.putI("newsSeen", WhatsNew.VERSION)
        if (!due || isFinishing) return
        val tv = TextView(this); tv.text = WhatsNew.text(L.ar); tv.typeface = tfBody; tv.textSize = 14f; tv.setTextColor(text)
        tv.setPadding(dp(20), dp(8), dp(20), dp(8)); tv.setLineSpacing(0f, 1.15f)
        val sv = ScrollView(this); sv.addView(tv)
        try {
            android.app.AlertDialog.Builder(this, android.R.style.Theme_DeviceDefault_Dialog_Alert).setTitle(t("What's new", "الجديد في التحديث"))
                .setView(sv).setPositiveButton(t("Got it", "تمام"), null).show()
        } catch (e: Exception) { }
    }

    override fun onResume() {
        super.onResume()
        refresh()
        page.post { showNewsOnce() }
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
    private fun sendFirstJob() {
        val job = prefs.getS("firstJob", "")
        if (job.isBlank() || !CapriService.running) return
        if (!(try { Brain(this, prefs).anyReady() } catch (e: Throwable) { false })) return
        prefs.putS("firstJob", "")
        startService(Intent(this, CapriService::class.java).setAction(CapriService.ACT_SAY).putExtra("text", job))
    }

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == 99) { recreate(); return }
        if (requestCode == 77) {
            val u = if (resultCode == RESULT_OK) data?.data else null
            if (u != null) startActivity(Intent(this, ImageTranslateActivity::class.java).setAction(Intent.ACTION_SEND).setType("image/*").putExtra(Intent.EXTRA_STREAM, u).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION))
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
