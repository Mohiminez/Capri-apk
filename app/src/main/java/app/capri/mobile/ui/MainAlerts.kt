package app.capri.mobile

import android.app.AlertDialog
import android.text.InputType
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView

// WEBSITE ALERTS: the list, and the form for a new page, topic or stock watch.

internal fun MainActivity.websiteAlerts() {
    val box = section(t("WEBSITE ALERTS", "تنبيهات المواقع"))
    note(box, t("She checks while she is awake and tells you only when something changes. Up to ${WebWatch.MOST}. Page and topic text goes to your current brain when there is a condition to judge. Only public https pages.",
        "تفحص وهي صاحية وتخبرك بس لما يتغير شي. لغاية ${WebWatch.MOST}. نص الصفحة أو الموضوع يروح لعقلك الحالي لما يكون في شرط يحكم عليه. صفحات https العامة فقط."))
    val list = WatchStore.load(this)
    for (w in list) {
        val kind = when (w.kind) { "stock" -> t("STOCK", "سهم"); "topic" -> t("TOPIC", "موضوع"); else -> t("PAGE", "صفحة") }
        body(box, w.name + "  \u00B7  " + kind + if (w.paused) t("  \u00B7  PAUSED", "  \u00B7  موقوف") else "", 15f, Night.white, true)
        note(box, (if (w.result.isEmpty()) t("Not checked yet.", "ما انفحص بعد.") else w.result) +
            (if (w.after.isNotEmpty()) "\n" + t("Before: ", "قبل: ") + w.before + "\n" + t("After: ", "بعد: ") + w.after else ""))
        btn(box, t("CHECK NOW: ", "افحص الآن: ") + w.name) { checkWatch(w.id) }
        btn(box, (if (w.paused) t("RESUME: ", "كمّل: ") else t("PAUSE: ", "وقّف: ")) + w.name) { WatchStore.pause(this, w.id, !w.paused); showTab(tab) }
        btn(box, t("REMOVE: ", "احذف: ") + w.name) { WatchStore.remove(this, w.id); showTab(tab) }
    }
    if (list.size < WebWatch.MOST) {
        btn(box, t("WATCH A PAGE", "راقب صفحة"), true) { watchForm("page") }
        btn(box, t("WATCH A TOPIC", "راقب موضوع"), true) { watchForm("topic") }
        btn(box, t("STOCK ALERT", "تنبيه سهم"), true) { watchForm("stock") }
    }
}

private var lastManual = 0L

private fun MainActivity.checkWatch(id: String) {
    if (System.currentTimeMillis() - lastManual < 12_000L) { toast(t("Give it a few seconds.", "انتظر كم ثانية.")); return }
    lastManual = System.currentTimeMillis()
    val w = WatchStore.load(this).firstOrNull { it.id == id } ?: return
    if (!WatchRunner.claim()) { toast(t("Already checking. Try again in a moment.", "أفحص هسه. جرّب بعد شوي.")); return }
    toast(t("Checking...", "دا أفحص..."))
    val brain = Brain(applicationContext, Prefs(applicationContext))
    Thread {
        val found = try { WatchRunner.check(applicationContext, w) { sys, user -> brain.completeBlocking(sys, user, null) } } catch (e: Throwable) { Swallow.note(e); false }
        try { WatchStore.update(applicationContext, w) } finally { WatchRunner.release() }
        runOnUiThread { if (!isFinishing) { toast(if (found) w.name + ": " + w.after else w.result); showTab(tab) } }
    }.start()
}

private fun MainActivity.watchForm(kind: String) {
    val col = LinearLayout(this)
    col.orientation = LinearLayout.VERTICAL
    col.setPadding(dp(18), dp(8), dp(18), dp(8))
    fun field(hint: String, secret: Boolean = false): EditText {
        val e = EditText(this)
        e.hint = hint
        e.textSize = 14f
        e.inputType = InputType.TYPE_CLASS_TEXT or if (secret) InputType.TYPE_TEXT_VARIATION_PASSWORD else InputType.TYPE_TEXT_FLAG_MULTI_LINE
        col.addView(e, LinearLayout.LayoutParams(-1, -2))
        return e
    }
    val name = field(t("Name (optional)", "الاسم (اختياري)"))
    val url = if (kind == "page") field("https://example.com/page") else null
    val symbol = if (kind == "stock") field(t("US ticker, e.g. MSFT", "رمز السهم الأمريكي، مثل MSFT")) else null
    val drop = if (kind == "stock") field(t("Smallest drop in % (blank = any fall)", "أقل نزول بالمئة (فاضي = أي نزول)")) else null
    val key = if (kind == "stock") field(t("Your Finnhub key (finnhub.io, free)", "مفتاح Finnhub مالك (مجاني من finnhub.io)"), true) else null
    val focus = when (kind) {
        "page" -> field(t("Only near these words (optional)", "بس حوالي هالكلمات (اختياري)"))
        "topic" -> field(t("Search words (optional)", "كلمات البحث (اختياري)"))
        else -> null
    }
    val condition = field(when (kind) {
        "page" -> t("Tell me only when... (optional)", "خبرني بس لما... (اختياري)")
        "topic" -> t("What should I watch for?", "شنو أراقب؟")
        else -> t("Condition, e.g. 2 drops in a row (optional)", "شرط، مثل: نزولين ورا بعض (اختياري)")
    })
    var hours = 2
    if (kind != "stock") {
        note(col, t("How often", "كل قد ايش"))
        spin(col, listOf(t("Every hour", "كل ساعة"), t("Every 4 hours", "كل ٤ ساعات"), t("Every 12 hours", "كل ١٢ ساعة"), t("Every day", "كل يوم"), t("Every week", "كل أسبوع")), 1) { hours = it + 1 }
    } else note(col, t("Stocks are checked every 15 minutes while the market is open.", "الأسهم تنفحص كل ١٥ دقيقة والسوق مفتوح."))
    val scroll = ScrollView(this)
    scroll.addView(col)
    val d = AlertDialog.Builder(this, android.R.style.Theme_DeviceDefault_Dialog_Alert)
        .setTitle(t("New alert", "تنبيه جديد")).setView(scroll)
        .setPositiveButton(t("SAVE", "احفظ"), null).setNegativeButton(t("CANCEL", "إلغاء"), null).create()
    d.setOnShowListener {
        // stays open when something is wrong, so what you typed is not lost
        d.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
            try {
                val w = WebWatch.make(java.util.UUID.randomUUID().toString().take(8), kind, name.text.toString(), url?.text?.toString() ?: "",
                    focus?.text?.toString() ?: "", condition.text.toString(), WebWatch.HOURS[(hours - 1).coerceIn(0, 4)],
                    symbol?.text?.toString() ?: "", drop?.text?.toString() ?: "", key?.text?.toString() ?: "")
                if (w.key.isNotEmpty()) w.key = Secret.enc(w.key)
                if (!WatchStore.add(this, w)) toast(t("The list is full.", "القائمة مليانة."))
                d.dismiss(); showTab(tab)
            } catch (e: WebWatch.Bad) { toast(e.message ?: "") }
        }
    }
    darkDialog(d)
}
