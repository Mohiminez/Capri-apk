package app.capri.mobile

import android.app.AlertDialog
import android.graphics.Canvas
import android.graphics.Paint
import android.view.Gravity
import android.view.View
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView

// The two interfaces: the choice between them (asked once after an update, and any time later), and the tool list in the old one.

/** A small drawing of each layout, so the choice is made by looking. */
private class Sketch(a: MainActivity, private val fresh: Boolean) : View(a) {
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    override fun onDraw(c: Canvas) {
        val w = width.toFloat(); val h = height.toFloat()
        fun box(x: Float, y: Float, x2: Float, y2: Float, color: Int) { p.color = color; c.drawRoundRect(x * w, y * h, x2 * w, y2 * h, w * .02f, w * .02f, p) }
        val card = Night.alpha(Night.rose, 90); val hi = Night.cyan; val line = Night.alpha(Night.white, 120)
        box(0f, 0f, 1f, 1f, Night.ground)
        box(.08f, .05f, .5f, .11f, if (fresh) Night.rose else Night.white)
        box(.08f, .15f, .92f, .40f, card)
        box(.13f, .19f, .34f, .36f, Night.alpha(hi, 130))
        if (fresh) {
            for (r in 0 until 3) for (k in 0 until 3) box(.08f + k * .29f, .45f + r * .13f, .34f + k * .29f, .55f + r * .13f, card)
            for (k in 0 until 4) box(.12f + k * .22f, .92f, .22f + k * .22f, .95f, if (k == 0) hi else line)
        } else {
            for (r in 0 until 3) box(.08f, .45f + r * .13f, .92f, .55f + r * .13f, card)
            for (k in 0 until 7) box(.07f + k * .128f, .91f, .15f + k * .128f, .96f, if (k == 0) hi else line)
        }
    }
}

/** Asked once: after an update, or after the first-time setup. True when the question is on screen. */
internal fun MainActivity.offerInterface(): Boolean {
    if (setupOpen || isFinishing) return false
    if (prefs.getB("uiChosen", false)) return false
    chooseInterface(first = true)
    return true
}

internal fun MainActivity.chooseInterface(first: Boolean = false) {
    if (choosing || isFinishing) return
    val box = LinearLayout(this)
    box.orientation = LinearLayout.VERTICAL
    box.setPadding(dp(16), dp(18), dp(16), dp(12))
    box.setBackgroundColor(Night.field)
    box.layoutDirection = if (L.ar) View.LAYOUT_DIRECTION_RTL else View.LAYOUT_DIRECTION_LTR
    fun words(s: String, size: Float, color: Int, bold: Boolean = false) = TextView(this).apply {
        text = s; textSize = size; setTextColor(color); typeface = if (bold) tfBold else tfBody; gravity = Gravity.CENTER
    }
    box.addView(words(t("Choose your interface", "اختار واجهتك"), 21f, Night.white, true))
    box.addView(words(t("Both have every feature. You can change it any time.", "الثنتين بيها كل المزايا، وتكدر تغيّرها بأي وقت."), 13f, Night.faint).apply { setPadding(0, dp(4), 0, dp(12)) })
    val row = LinearLayout(this)
    row.orientation = LinearLayout.HORIZONTAL
    box.addView(row)
    val now = !prefs.getB("legacyUi", false)
    var dialog: AlertDialog? = null
    fun option(fresh: Boolean, name: String, about: String) {
        val card = LinearLayout(this)
        card.orientation = LinearLayout.VERTICAL
        card.setPadding(dp(8), dp(8), dp(8), dp(10))
        card.background = android.graphics.drawable.GradientDrawable().apply {
            cornerRadius = dp(10).toFloat(); setColor(Night.deep)
            setStroke(dp(if (fresh == now) 2 else 1), if (fresh == now) Night.cyan else Night.deepEdge)
        }
        card.addView(Sketch(this, fresh), LinearLayout.LayoutParams(-1, dp(190)))
        card.addView(words(name, 16f, Night.cyan, true).apply { setPadding(0, dp(8), 0, dp(2)) })
        card.addView(words(about, 12f, Night.white))
        card.isClickable = true
        card.contentDescription = name
        card.setOnClickListener {
            prefs.putB("uiChosen", true)
            prefs.putB("legacyUi", !fresh)
            dialog?.dismiss()
            if (fresh != now) { prefs.putI("lastTab", 0); recreate() } else if (first) showNewsOnce()
        }
        row.addView(card, LinearLayout.LayoutParams(0, -1, 1f).apply { setMargins(dp(5), 0, dp(5), 0) })
    }
    option(true, t("New", "الجديدة"), t("Mainframe: four tabs and a grid of tools", "الماينفريم: أربع تبويبات وشبكة أدوات"))
    option(false, t("Classic", "القديمة"), t("Cards and seven tabs, as before", "بطاقات وسبع تبويبات، مثل قبل"))
    val scroll = ScrollView(this)
    scroll.addView(box)
    try {
        val d = AlertDialog.Builder(this, android.R.style.Theme_DeviceDefault_Dialog_Alert).setView(scroll).create()
        dialog = d
        d.setCancelable(!first)
        d.setOnDismissListener { choosing = false }
        choosing = true
        d.show()
    } catch (e: Exception) { choosing = false; Swallow.note(e) }
}

/** Holding a tool keeps it at the front, in both interfaces. */
internal fun MainActivity.pinTool(tool: MfTools.Tool) {
    val pins = MfTools.togglePin(prefs.getS("mfPins", ""), tool.id)
    prefs.putS("mfPins", pins)
    toast(if (MfTools.pinned(pins, tool.id)) t("Pinned to the front.", "تثبتت بالأول.") else t("Unpinned.", "انشال التثبيت."))
}

/** The old interface's card of tools: the same list as the new one, so nothing is missing from it. */
internal fun MainActivity.legacyTools() {
    val card = section(null)
    card.setPadding(dp(8), dp(12), dp(8), dp(10))
    fun fill() {
        card.removeAllViews()
        card.addView(tagLine("// QUICK ACCESS").apply { setPadding(dp(8), 0, 0, dp(2)) })
        val pins = prefs.getS("mfPins", "")
        val all = MfTools.list(0, 2, prefs.getS("mfUse", ""), L.ar, pins)
        val open = prefs.getB("legacyAllTools", false)
        for (line in (if (open) all else all.take(12)).chunked(4)) {
            val row = LinearLayout(this); row.orientation = LinearLayout.HORIZONTAL
            for (k in 0 until 4) {
                val cell = LinearLayout(this); cell.orientation = LinearLayout.VERTICAL; cell.gravity = Gravity.CENTER_HORIZONTAL
                val tool = line.getOrNull(k)
                if (tool != null) {
                    val ic = View(this)
                    ic.background = android.graphics.drawable.LayerDrawable(arrayOf(
                        hud(resources.displayMetrics.density, Night.alpha(Night.cyan, 170), 10f, false, Night.alpha(Night.cyan, 40), Night.alpha(Night.rose, 40)),
                        IconDrawable(tool.id, if (MfTools.pinned(pins, tool.id)) Night.amber else Night.white, 0.5f)))
                    cell.addView(ic, LinearLayout.LayoutParams(dp(56), dp(56)))
                    val lb = TextView(this); lb.text = t(tool.en, tool.ar); lb.typeface = tfBody; lb.textSize = 12f; lb.gravity = Gravity.CENTER; lb.maxLines = 2
                    lb.setTextColor(Night.white); lb.setPadding(0, dp(5), 0, 0)
                    cell.addView(lb)
                    cell.contentDescription = t(tool.en, tool.ar)
                    cell.foreground = android.graphics.drawable.RippleDrawable(android.content.res.ColorStateList.valueOf(Night.alpha(Night.white, 50)), null, null)
                    cell.setOnClickListener { cell.performHapticFeedback(android.view.HapticFeedbackConstants.VIRTUAL_KEY); mfGo(tool) }
                    cell.setOnLongClickListener { pinTool(tool); fill(); true }
                }
                row.addView(cell, LinearLayout.LayoutParams(0, -2, 1f).apply { setMargins(dp(2), dp(6), dp(2), dp(6)) })
            }
            card.addView(row)
        }
        btn(card, if (open) t("SHOW LESS", "اعرض أقل") else t("SHOW ALL ", "اعرض الكل ") + "(" + all.size + ")") { prefs.putB("legacyAllTools", !open); fill() }
    }
    fill()
}
