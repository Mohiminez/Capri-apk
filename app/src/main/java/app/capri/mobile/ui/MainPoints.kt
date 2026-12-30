package app.capri.mobile

import android.app.Dialog
import android.graphics.drawable.ColorDrawable
import android.view.View
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView

// The POINTS page: the balance and title, then today's missions, the one-time prizes and what points buy.

internal fun MainActivity.refreshPill(v: TextView) { v.text = "\u25C8 " + PointsStore.state(this).balance }

internal fun MainActivity.pointsPage(pill: TextView) {
    val d = Dialog(this, android.R.style.Theme_DeviceDefault_NoActionBar)
    var at = 0
    fun draw() {
        val s = PointsStore.state(this)
        val box = LinearLayout(this)
        box.orientation = LinearLayout.VERTICAL
        box.setPadding(dp(18), dp(4), dp(14), dp(14))
        btn(box, "\u2039  " + t("HOME", "الرئيسية")) { d.dismiss() }
        body(box, "\u25C8 ${s.balance}", 34f, Mf.CYAN, true)
        body(box, s.title, 18f, Mf.RED, true)
        val next = Points.titles.firstOrNull { it.first > s.lifetime }
        val from = Points.titles.last { s.lifetime >= it.first }.first
        if (next != null) {
            val bar = HudBar(this); bar.scan = false; bar.color = Mf.RED; bar.color2 = Mf.CYAN
            bar.percent = (s.lifetime - from) * 100 / (next.first - from)
            box.addView(bar, LinearLayout.LayoutParams(-1, dp(8)).apply { topMargin = dp(4); bottomMargin = dp(4) })
        }
        note(box, t("Earned in all: ${s.lifetime}.", "كل اللي جمعته: ${s.lifetime}.") + if (next == null) "" else t(" ${next.second} at ${next.first}.", " لقب ${next.second} عند ${next.first}."))
        box.addView(mfChipRow(listOf(t("DAILY", "اليومية"), t("ONE-TIME", "مرة وحدة"), t("REWARDS", "الجوائز")), at) { at = it; draw() },
            LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(10); bottomMargin = dp(8) })
        when (at) {
            0 -> for (m in Points.missions) {
                val paid = s.paid[m.id] ?: 0
                body(box, (if (paid >= m.cap) "\u2713 " else "\u25AB ") + t(m.en, m.ar), 15f, Mf.INK)
                note(box, "+${m.points}" + (if (m.per > 1) " " + t("per ${m.per}", "لكل ${m.per}") + " (${s.counts[m.id] ?: 0}/${m.per})" else "") + "   \u00B7   " + t("today ", "اليوم ") + "$paid/${m.cap}")
            }
            1 -> for (o in Points.onces) body(box, (if (o.id in s.once) "\u2713 " else "\u25AB ") + t(o.en, o.ar) + "   +${o.points}", 15f, if (o.id in s.once) Mf.DIM else Mf.INK)
            else -> {
                if (s.gold) body(box, t("\u2713 Gold frame on the ID card", "\u2713 إطار ذهبي على البطاقة"), 15f, Mf.GOLD)
                else btn(box, t("GOLD FRAME for the ID card: ${Points.GOLD_PRICE} points", "إطار ذهبي للبطاقة: ${Points.GOLD_PRICE} نقطة")) {
                    if (PointsStore.buyGold(this)) { UiSound.play(this, UiSound.SAVED); refreshPill(pill); showTab(tab); draw() }
                    else { UiSound.play(this, UiSound.DENIED); toast(t("Not enough points yet.", "النقاط ما تكفي للحين.")) }
                }
                note(box, t("Titles: ", "الألقاب: ") + Points.titles.joinToString("  \u00B7  ") { "${it.second} ${it.first}" })
                note(box, t("Points stay on this phone.", "النقاط تبقى على هالجوال."))
            }
        }
        val scroll = ScrollView(this)
        scroll.addView(box)
        val root = GlassScreen.wrap(this, scroll as View, t("POINTS", "النقاط"))
        root.fitsSystemWindows = true
        d.setContentView(root)
    }
    draw()
    d.window?.setBackgroundDrawable(ColorDrawable(Mf.BASE))
    d.setOnDismissListener { refreshPill(pill) }
    d.show()
}
