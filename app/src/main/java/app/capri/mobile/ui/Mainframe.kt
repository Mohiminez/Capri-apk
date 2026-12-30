package app.capri.mobile

import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Typeface
import android.net.Uri
import android.text.InputType
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView

// The Glass Mainframe interface. The old six-page interface is still there behind the "Legacy UI" switch (pref legacyUi).
// Pages: 0..6 are the old pages (0 = HOME, 2 = CALLS, the others are sections of SETTINGS), 7 is MODS.

const val MF_MODS = 7

private fun Activity.versionName(): String = "v" + Updater.current(this)

/** unit for this screen: the spine (30) and the gap (6) take their share of the width too */
private fun Activity.mfUnit(): Float {
    val m = resources.displayMetrics
    return Mf.unit((m.widthPixels * Mf.DESIGN_W / (Mf.DESIGN_W + 36f)).toInt(), m.density)
}

/** spine on the left, the glass panel to its right with [content] inside */
private fun Activity.mfShell(content: View, u: Float): View {
    val row = LinearLayout(this)
    row.orientation = LinearLayout.HORIZONTAL
    row.layoutDirection = View.LAYOUT_DIRECTION_LTR
    row.setBackgroundColor(Mf.BASE)
    row.setPadding((4 * u).toInt(), (6 * u).toInt(), (4 * u).toInt(), (6 * u).toInt())
    val spine = View(this)
    spine.background = MfSpine(u, versionName())
    row.addView(spine, LinearLayout.LayoutParams((30 * u).toInt(), -1))
    val panel = FrameLayout(this)
    panel.background = MfPanel(u)
    panel.layoutDirection = if (L.ar) View.LAYOUT_DIRECTION_RTL else View.LAYOUT_DIRECTION_LTR
    panel.setPadding((2 * u).toInt(), (2 * u).toInt(), (8 * u).toInt(), (6 * u).toInt())
    panel.addView(content, FrameLayout.LayoutParams(-1, -1))
    row.addView(panel, LinearLayout.LayoutParams(0, -1, 1f).apply { leftMargin = (6 * u).toInt() })
    return row
}

/** The frame every other screen uses: the same spine and panel, a MAINFRAME tag and the title. */
object GlassScreen {
    fun wrap(a: Activity, content: View, title: String = "", legacy: (View) -> View = { it }): View {
        if (Prefs(a).getB("legacyUi", false)) return legacy(content)
        content.background = null   // the glass panel shows through
        val u = a.mfUnit()
        val col = LinearLayout(a)
        col.orientation = LinearLayout.VERTICAL
        val tag = TextView(a)
        tag.text = "\u25AE MAINFRAME" + if (title.isEmpty()) "" else "  //  " + title
        tag.textSize = 11f
        tag.letterSpacing = if (L.ar) 0f else 0.14f
        tag.setTextColor(Mf.HEAD)
        tag.maxLines = 1
        tag.setPadding((16 * u).toInt(), (10 * u).toInt(), (28 * u).toInt(), (6 * u).toInt())
        col.addView(tag)
        col.addView(content, LinearLayout.LayoutParams(-1, 0, 1f))
        return a.mfShell(col, u)
    }
}

/** version, CAPRI, a rule, a block and MAINFRAME */
private class MfHeader(a: Activity, private val u: Float, private val titleFace: Typeface) : View(a) {
    private val version = a.versionName()
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    override fun onMeasure(w: Int, h: Int) = setMeasuredDimension(MeasureSpec.getSize(w), (70 * u).toInt())
    override fun onDraw(c: Canvas) {
        p.typeface = Typeface.MONOSPACE; p.color = Mf.DIM; p.textSize = 12 * u
        c.drawText(version, 16 * u, 16 * u, p)
        p.typeface = titleFace; p.color = Mf.RED; p.textSize = 46 * u; p.letterSpacing = 0.1f
        c.drawText("CAPRI", 14 * u, 62 * u, p)
        val after = 14 * u + p.measureText("CAPRI") + 14 * u
        p.letterSpacing = 0f; p.color = Mf.BORDER
        c.drawRect(after, 46 * u, width - 20 * u, 48 * u, p)
        c.drawRect(width - 176 * u, 22 * u, width - 132 * u, 34 * u, p)
        p.typeface = titleFace; p.textSize = 14 * u; p.color = Mf.INK
        c.drawText("MAINFRAME", width - 124 * u, 33 * u, p)
    }
}

/** four tabs with Q and E keys, a cyan bar that slides under the open one, a ruler and a line */
private class MfTabs(a: Activity, private val u: Float, private val face: Typeface, private val names: List<String>,
                     private val selected: Int, from: Float, private val pick: (Int) -> Unit) : View(a) {
    private val glyphs = listOf("\u2302", "\u260E", "\u2756", "\u2699")
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    var barAt = from
        private set

    init {
        contentDescription = names.joinToString(", ") + ". " + names[selected]
        if (UiKit.motionOk(a) && from != selected.toFloat()) {
            val run = android.animation.ValueAnimator.ofFloat(from, selected.toFloat())
            run.duration = 220
            run.addUpdateListener { barAt = it.animatedValue as Float; invalidate() }
            run.start()
        } else barAt = selected.toFloat()
    }

    override fun onMeasure(w: Int, h: Int) = setMeasuredDimension(MeasureSpec.getSize(w), (68 * u).toInt())

    private fun left() = (width - 4 * 86 * u) / 2

    private fun key(c: Canvas, x: Float, label: String) {
        p.style = Paint.Style.STROKE; p.strokeWidth = u; p.color = Mf.FAINT
        c.drawRect(x, 16 * u, x + 20 * u, 36 * u, p)
        p.style = Paint.Style.FILL; p.textSize = 12 * u; p.color = Mf.DIM
        c.drawText(label, x + 10 * u, 30 * u, p)
    }

    override fun onDraw(c: Canvas) {
        p.textAlign = Paint.Align.CENTER
        p.typeface = face
        val l = left()
        if (l >= 24 * u) { key(c, l - 22 * u, "Q"); key(c, l + 4 * 86 * u + 2 * u, "E") }
        for (i in 0 until 4) {
            val x = l + i * 86 * u + 43 * u
            p.color = if (i == selected) Mf.WHITE else Mf.DIM
            p.textSize = 20 * u
            c.drawText(glyphs[i], x, 26 * u, p)
            p.textSize = 12 * u
            p.letterSpacing = if (L.ar) 0f else 0.16f
            c.drawText(names[i], x, 46 * u, p)
            p.letterSpacing = 0f
        }
        val bx = l + barAt * 86 * u + 16 * u
        p.color = Mf.CYAN
        p.setShadowLayer(8 * u, 0f, 0f, Mf.CYAN)
        c.drawRect(bx, 52 * u, bx + 54 * u, 54 * u, p)
        p.clearShadowLayer()
        p.color = Mf.FAINT
        var x = 12 * u
        while (x < width - 12 * u) { c.drawRect(x, 60 * u, x + u, 64 * u, p); x += 24 * u }
        p.color = Mf.BORDER
        c.drawRect(12 * u, 65 * u, width - 12 * u, 66 * u, p)
    }

    override fun onTouchEvent(e: android.view.MotionEvent): Boolean {
        if (e.action == android.view.MotionEvent.ACTION_UP) {
            val i = ((e.x - left()) / (86 * u)).toInt()
            if (e.x >= left() && i in 0..3) { performClick(); pick(i) }
        }
        return true
    }

    override fun performClick(): Boolean = super.performClick()
}

private fun mfTabOf(page: Int) = when (page) { 0 -> 0; 2 -> 1; MF_MODS -> 2; else -> 3 }

private fun MainActivity.mfIcon(glyph: String, label: String, u: Float, click: () -> Unit): TextView {
    val v = TextView(this)
    v.text = glyph
    v.textSize = 15f
    v.gravity = Gravity.CENTER
    v.setTextColor(Mf.INK)
    v.background = MfChip(u, false)
    v.contentDescription = label
    v.setOnClickListener { click() }
    return v
}

/** Builds the Mainframe around the search box and the scrolling page that the activity already made. */
internal fun MainActivity.mfRoot(body: List<Pair<View, LinearLayout.LayoutParams>>): View {
    val u = mfUnit()
    mfU = u
    val col = LinearLayout(this)
    col.orientation = LinearLayout.VERTICAL
    col.addView(MfHeader(this, u, tfTitle), LinearLayout.LayoutParams(-1, -2))

    val row = LinearLayout(this)
    row.orientation = LinearLayout.HORIZONTAL
    row.gravity = Gravity.CENTER_VERTICAL
    row.setPadding((14 * u).toInt(), (4 * u).toInt(), (16 * u).toInt(), (2 * u).toInt())
    val title = TextView(this)
    title.typeface = tfTitle
    title.textSize = 19f
    title.setTextColor(Mf.HEAD)
    title.maxLines = 1
    mfTitle = title
    row.addView(title, LinearLayout.LayoutParams(0, -2, 1f))
    val pill = TextView(this)
    pill.typeface = tfMono; pill.textSize = 11.5f; pill.setTextColor(Mf.CYAN); pill.maxLines = 1
    pill.background = MfChip(u, true)
    pill.setPadding(dp(8), dp(6), dp(8), dp(6))
    pill.setOnClickListener { pointsPage(pill) }
    pill.contentDescription = t("Points", "النقاط")
    refreshPill(pill)
    mfPts = pill
    row.addView(pill, LinearLayout.LayoutParams(-2, -2).apply { marginEnd = dp(6) })
    statusDot = TextView(this)
    statusDot.typeface = tfMono
    statusDot.textSize = 11f
    row.addView(statusDot)
    val size = (38 * u).toInt()
    fun add(v: View) = row.addView(v, LinearLayout.LayoutParams(size, size).apply { marginStart = (8 * u).toInt() })
    add(mfIcon("\u2315", t("Search settings", "بحث بالإعدادات"), u) {
        if (searchBar.visibility == View.VISIBLE) closeSearch()
        else { searchIdx = null; searchBar.visibility = View.VISIBLE; searchBar.requestFocus(); (getSystemService(Activity.INPUT_METHOD_SERVICE) as android.view.inputmethod.InputMethodManager).showSoftInput(searchBar, 0) }
    })
    add(mfIcon("\u2013", t("Hide", "إخفاء"), u) { moveTaskToBack(true) })
    add(mfIcon("\u2715", t("Close", "إغلاق"), u) { finish() })
    col.addView(row)
    val rule = View(this)
    rule.setBackgroundColor(Mf.BORDER)
    rule.alpha = 0.75f
    col.addView(rule, LinearLayout.LayoutParams(-1, (1.5f * u).toInt().coerceAtLeast(1)).apply { setMargins((12 * u).toInt(), 0, (12 * u).toInt(), 0) })

    val strip = FrameLayout(this)
    mfStrip = strip
    col.addView(strip, LinearLayout.LayoutParams(-1, -2))
    for ((v, lp) in body) col.addView(v, lp)
    return mfShell(col, u)
}

/** called by showTab: title and tab bar for the page [i] */
internal fun MainActivity.mfHead(i: Int) {
    val names = listOf(t("HOME", "الرئيسية"), t("CALLS", "المكالمات"), t("MODS", "المودات"), t("SETTINGS", "الإعدادات"))
    val sel = mfTabOf(i)
    mfTitle?.text = names[sel]
    mfPts?.let { refreshPill(it) }
    val strip = mfStrip ?: return
    val from = (strip.getChildAt(0) as? MfTabs)?.barAt ?: sel.toFloat()
    strip.removeAllViews()
    strip.addView(MfTabs(this, mfU, tfMono, names, sel, from) { n ->
        val to = when (n) { 0 -> 0; 1 -> 2; 2 -> MF_MODS; else -> prefs.getI("mfSection", 1) }
        if (mfTabOf(tab) == n) scroller.smoothScrollTo(0, 0) else showTab(to)
    })
}

internal fun MainActivity.mfChipRow(labels: List<String>, selected: Int, pick: (Int) -> Unit): View {
    val row = LinearLayout(this)
    row.orientation = LinearLayout.HORIZONTAL
    for ((i, s) in labels.withIndex()) {
        val v = TextView(this)
        v.text = s
        v.typeface = if (i == selected) tfBold else tfMono
        v.textSize = 11.5f
        v.gravity = Gravity.CENTER
        v.maxLines = 1
        v.setTextColor(if (i == selected) Mf.CYAN else Mf.INK)
        v.background = MfChip(mfU, i == selected)
        v.setPadding(dp(10), dp(9), dp(10), dp(9))
        v.isSelected = i == selected
        v.setOnClickListener { pick(i) }
        row.addView(v, LinearLayout.LayoutParams(-2, -2).apply { marginEnd = dp(6) })
    }
    val h = android.widget.HorizontalScrollView(this)
    h.isHorizontalScrollBarEnabled = false
    h.addView(row)
    return h
}

/** top of SETTINGS: the old pages as sections, and Simple / Advanced */
internal fun MainActivity.mfSettingsBar(i: Int) {
    val pages = listOf(1, 3, 4, 5, 6)
    val names = listOf(tabNames[1], tabNames[3], tabNames[4], tabNames[5], tabNames[6], t("HELP", "المساعدة"))
    val sel = pages.indexOf(i)
    page.addView(mfChipRow(names, sel) { n ->
        if (n == 5) startActivity(Intent(this, GuideActivity::class.java))
        else { prefs.putI("mfSection", pages[n]); showTab(pages[n]) }
    }, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(8) })
    val simple = prefs.getB("simpleUi", false)
    page.addView(mfChipRow(listOf(t("SIMPLE", "مبسّطة"), t("ADVANCED", "متقدمة")), if (simple) 0 else 1) { n -> prefs.putB("simpleUi", n == 0); showTab(i) },
        LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(4) })
}

/** open the tile: a screen, a settings section or a tab */
private fun MainActivity.mfGo(tool: MfTools.Tool) {
    prefs.putS("mfUse", MfTools.used(prefs.getS("mfUse", ""), tool.id))
    val to = tool.go.substringAfter(':')
    when (tool.go.substringBefore(':')) {
        "act" -> startActivity(Intent().setClassName(this, "app.capri.mobile.${to}Activity"))
        "tab" -> showTab(if (to == "mods") MF_MODS else 2)
        else -> {
            val title = t(tool.sectionEn, tool.sectionAr)
            val page = MfTools.sections.indexOf(to) + 1
            prefs.putB("fold_$title", false)
            if (title in advancedSections && prefs.getB("simpleUi", false)) prefs.putB("simpleUi", false)
            pendingJump = title
            if (page != 2) prefs.putI("mfSection", page)
            showTab(page)
        }
    }
}

/** HOME: the ID card, TOOLS with sorting, chips and tiles, the OPEN bar. The old home cards follow it. */
internal fun MainActivity.mfHome() {
    mfIdCard()
    val box = LinearLayout(this)
    box.orientation = LinearLayout.VERTICAL
    page.addView(box, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(10) })
    mfGrid(box)
}

private fun MainActivity.mfGrid(box: LinearLayout) {
    box.removeAllViews()
    val cat = prefs.getI("mfCat", 0).coerceIn(0, MfTools.cats.size - 1)
    val sort = prefs.getI("mfSort", 0).coerceIn(0, 2)
    val tools = MfTools.list(cat, sort, prefs.getS("mfUse", ""), L.ar)
    val head = LinearLayout(this)
    head.orientation = LinearLayout.HORIZONTAL
    head.gravity = Gravity.CENTER_VERTICAL
    val h = TextView(this)
    h.text = t("TOOLS", "الأدوات") + " [" + tools.size + "]"
    h.typeface = tfTitle
    h.textSize = 16f
    h.setTextColor(Mf.HEAD)
    head.addView(h, LinearLayout.LayoutParams(0, -2, 1f))
    val by = TextView(this)
    by.text = "\u21C5 " + listOf(t("CATEGORY", "التصنيف"), t("A-Z", "أبجدي"), t("MOST USED", "الأكثر استخداما"))[sort]
    by.typeface = tfMono
    by.textSize = 11.5f
    by.setTextColor(Mf.CYAN)
    by.background = MfChip(mfU, false)
    by.setPadding(dp(10), dp(8), dp(10), dp(8))
    by.setOnClickListener { prefs.putI("mfSort", (sort + 1) % 3); mfGrid(box) }
    head.addView(by)
    box.addView(head)
    box.addView(mfChipRow(if (L.ar) MfTools.catAr else MfTools.cats, cat) { prefs.putI("mfCat", it); mfGrid(box) },
        LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(8); bottomMargin = dp(6) })

    val picked = tools.firstOrNull { it.id == mfSel }
    for (line in tools.chunked(3)) {
        val row = LinearLayout(this)
        row.orientation = LinearLayout.HORIZONTAL
        for (k in 0 until 3) {
            val cell = FrameLayout(this)
            val tool = line.getOrNull(k)
            if (tool != null) {
                val on = tool.id == picked?.id
                cell.background = MfTile(mfU, on)
                val tag = TextView(this)
                tag.text = if (L.ar) MfTools.catAr[MfTools.cats.indexOf(tool.cat)] else tool.cat
                tag.typeface = tfMono
                tag.textSize = 8.5f
                tag.setTextColor(Mf.DIM)
                cell.addView(tag, FrameLayout.LayoutParams(-2, -2, Gravity.TOP or Gravity.START).apply { setMargins(dp(6), dp(4), dp(6), 0) })
                val glyph = TextView(this)
                glyph.text = tool.glyph + "\uFE0E"
                glyph.textSize = 28f
                glyph.setTextColor(Mf.CYAN)
                glyph.setShadowLayer(12f, 0f, 0f, Mf.CYAN)
                cell.addView(glyph, FrameLayout.LayoutParams(-2, -2, Gravity.CENTER))
                val name = TextView(this)
                name.text = t(tool.en, tool.ar)
                name.typeface = tfBold
                name.textSize = 12f
                name.maxLines = 1
                name.setTextColor(Mf.WHITE)
                cell.addView(name, FrameLayout.LayoutParams(-2, -2, Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL).apply { bottomMargin = dp(5) })
                cell.contentDescription = t(tool.en, tool.ar)
                cell.isSelected = on
                // first tap picks, second tap (or the OPEN bar) opens
                cell.setOnClickListener { if (on) mfGo(tool) else { mfSel = tool.id; mfGrid(box) } }
            }
            row.addView(cell, LinearLayout.LayoutParams(0, dp(92), 1f).apply { setMargins(dp(3), dp(3), dp(3), dp(3)) })
        }
        box.addView(row)
    }

    val open = TextView(this)
    open.text = if (picked == null) t("PICK A TOOL", "اختر أداة") else t("OPEN ", "افتح ") + t(picked.en, picked.ar) + "  \u25B8"
    open.typeface = tfBold
    open.textSize = 14f
    open.gravity = Gravity.CENTER
    open.setTextColor(if (picked == null) Mf.FAINT else Mf.CYAN)
    open.background = MfChip(mfU, picked != null)
    open.setPadding(dp(12), dp(13), dp(12), dp(13))
    open.setOnClickListener { if (picked != null) mfGo(picked) }
    box.addView(open, LinearLayout.LayoutParams(-1, -2).apply { setMargins(dp(3), dp(6), dp(3), 0) })
}

/** portrait, title, bond, what she runs on, motion, setup, wake / stop, battery / RAM / net */
private fun MainActivity.mfIdCard() {
    val card = LinearLayout(this)
    card.orientation = LinearLayout.VERTICAL
    card.background = MfTile(mfU, false)
    card.setPadding(dp(12), dp(12), dp(12), dp(10))
    page.addView(card, LinearLayout.LayoutParams(-1, -2))
    val row = LinearLayout(this)
    row.orientation = LinearLayout.HORIZONTAL
    val sp = SpriteView(this)
    sp.glowColor = Mf.CYAN
    sp.play("idle")
    sp.setOnClickListener { sp.hop(); sp.emote("heart") }
    sp.contentDescription = WornName.of(this)
    heroSprite = sp
    val frame = FrameLayout(this)
    frame.background = MfChip(mfU, true)
    frame.addView(sp, FrameLayout.LayoutParams(dp(78), dp(125), Gravity.CENTER))
    val points = PointsStore.state(this)
    if (points.gold) frame.foreground = android.graphics.drawable.GradientDrawable().apply { setStroke(dp(2), Mf.GOLD) }
    row.addView(frame, LinearLayout.LayoutParams(dp(90), dp(138)))
    val col = LinearLayout(this)
    col.orientation = LinearLayout.VERTICAL
    col.setPadding(dp(12), 0, dp(2), 0)
    row.addView(col, LinearLayout.LayoutParams(0, -2, 1f))
    card.addView(row)

    fun line(face: Typeface, size: Float, color: Int): TextView {
        val v = TextView(this)
        v.typeface = face; v.textSize = size; v.setTextColor(color); v.maxLines = 1
        v.ellipsize = android.text.TextUtils.TruncateAt.END
        col.addView(v)
        return v
    }
    line(tfTitle, 18f, Mf.WHITE).text = if (L.ar) WornName.ar(this) else WornName.of(this).uppercase()
    line(tfMono, 11f, Mf.CYAN).text = "\u25C8 " + points.title
    val bond = line(tfMono, 11f, Mf.GOLD)
    val bar = HudBar(this); bar.scan = false; bar.color = Mf.RED; bar.color2 = Mf.CYAN
    col.addView(bar, LinearLayout.LayoutParams(-1, -2))
    fun fact(en: String, ar: String, value: () -> String) {
        val v = line(tfMono, 11f, Mf.INK)
        refreshers.add { v.text = t(en, ar) + "  " + try { value() } catch (e: Throwable) { Swallow.note(e); "-" } }
    }
    fact("BRAIN", "العقل") { if (prefs.getB("noAI", false)) t("OFF", "مطفي") else Providers.all[prefs.cur].name.substringBefore(" (") }
    fact("VOICE", "الصوت") { if (!prefs.getB("voice", true)) t("OFF", "مطفي") else listOf("PHONE", "GEMINI", "ELEVEN", "OPENAI", "KOKORO", "ARABIC", "FISH").getOrElse(prefs.getI("ttsEngine", 0)) { "PHONE" } }
    fact("HEARING", "السمع") { if (hasMic()) t("READY", "جاهز") else t("NO MICROPHONE", "بدون مايك") }
    fact("SECURITY", "الأمان") { listOf(t("LOCKDOWN", "إغلاق"), t("GUARDED", "حذر"), t("TRUSTED", "موثوق"), t("ASK", "تسأل")).getOrElse(prefs.getI("security", 1)) { "-" } }

    val motions = listOf(t("AUTO", "تلقائي"), t("FULL", "كاملة"), t("LIGHT", "خفيفة"), t("OFF", "بدون"))
    val buttons = LinearLayout(this)
    buttons.orientation = LinearLayout.HORIZONTAL
    fun button(click: () -> Unit): TextView {
        val v = TextView(this)
        v.typeface = tfMono; v.textSize = 11.5f; v.gravity = Gravity.CENTER; v.maxLines = 1
        v.setTextColor(Mf.WHITE)
        v.background = MfChip(mfU, false)
        v.setPadding(dp(6), dp(12), dp(6), dp(12))
        v.setOnClickListener { click() }
        buttons.addView(v, LinearLayout.LayoutParams(0, -2, 1f).apply { setMargins(dp(3), dp(8), dp(3), 0) })
        return v
    }
    val motion = prefs.getI("motionMode", 0).coerceIn(0, 3)
    button { prefs.putI("motionMode", (motion + 1) % 4); recreate() }.text = t("Motion: ", "الحركة: ") + motions[motion]
    button { startActivityForResult(Intent(this, FirstRunActivity::class.java), 99) }.text = t("SETUP", "التجهيز")
    val wake = button { toggleService() }
    refreshers.add {
        val on = CapriService.running
        wake.text = if (on) t("STOP", "إيقاف") else t("WAKE", "صحّيها")
        wake.setTextColor(if (on) Mf.RED else Mf.CYAN)
        val c = prefs.getI("charm", 0)
        bond.text = t("BOND  ", "العلاقة  ") + Charm.label(c)
        bar.percent = Charm.progress(c)
    }
    card.addView(buttons)

    val sys = TextView(this)
    sys.typeface = tfMono; sys.textSize = 10.5f; sys.setTextColor(Mf.DIM); sys.setPadding(dp(3), dp(8), dp(3), 0)
    sys.textDirection = View.TEXT_DIRECTION_LTR
    refreshers.add {
        sys.text = try {
            val bm = getSystemService(Activity.BATTERY_SERVICE) as android.os.BatteryManager
            val mi = android.app.ActivityManager.MemoryInfo()
            (getSystemService(Activity.ACTIVITY_SERVICE) as android.app.ActivityManager).getMemoryInfo(mi)
            val cm = getSystemService(Activity.CONNECTIVITY_SERVICE) as android.net.ConnectivityManager
            val online = cm.getNetworkCapabilities(cm.activeNetwork)?.hasCapability(android.net.NetworkCapabilities.NET_CAPABILITY_INTERNET) == true
            "BAT " + bm.getIntProperty(android.os.BatteryManager.BATTERY_PROPERTY_CAPACITY) + "%   RAM " +
                ((mi.totalMem - mi.availMem) * 100 / mi.totalMem.coerceAtLeast(1)) + "%   NET " + if (online) "OK" else "--"
        } catch (e: Throwable) { Swallow.note(e); "" }
    }
    card.addView(sys)
}

/** bottom of HOME: HIDE, BRING HERE, HOLOGRAM and the links */
internal fun MainActivity.mfFooter() {
    fun running(): Boolean {
        if (!CapriService.running) toast(t("Wake her first.", "صحّيها أول."))
        return CapriService.running
    }
    val holo = prefs.getB("hologram", false)
    page.addView(mfChipRow(listOf(t("HIDE", "اخفيها"), t("BRING HERE", "جيبيها هنا"), t("HOLOGRAM", "هولوغرام")), if (holo) 2 else -1) { n ->
        when (n) {
            0 -> if (running()) toggleService()
            1 -> if (running()) try { startForegroundService(Intent(this, CapriService::class.java).setAction(CapriService.ACT_PREVIEW).putExtra("kind", "bring").putExtra("name", "")) } catch (e: Exception) { Swallow.note(e) }
            else -> { prefs.putB("hologram", !holo); toast(t("Takes effect when she is woken again.", "يتطبّق لما تصحّيها من جديد.")); showTab(0) }
        }
    }, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(12) })
    page.addView(mfChipRow(listOf(t("Support", "الدعم"), t("Help", "المساعدة"), t("Legacy UI", "الواجهة القديمة"), t("Quit", "خروج")), -1) { n ->
        when (n) {
            0 -> try { startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://github.com/Mohiminez/Capri-apk/issues"))) } catch (e: Exception) { Swallow.note(e) }
            1 -> startActivity(Intent(this, GuideActivity::class.java))
            2 -> { prefs.putB("legacyUi", true); prefs.putI("lastTab", 0); recreate() }
            else -> AlertDialog.Builder(this, android.R.style.Theme_DeviceDefault_Dialog_Alert)
                .setTitle(t("Quit Capri?", "تطلع من كابري؟"))
                .setMessage(t("She leaves the screen and stops listening until you wake her again.", "تختفي من الشاشة وتوقف تسمعك لين تصحّيها من جديد."))
                .setPositiveButton(t("Quit", "خروج")) { _, _ -> if (CapriService.running) toggleService(); finishAndRemoveTask() }
                .setNegativeButton(t("Stay", "خلّيها"), null).show()
        }
    }, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(8) })
}
