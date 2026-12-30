package app.capri.mobile

import android.app.AlertDialog
import android.content.Intent
import android.widget.LinearLayout

// Lite mode, the error history and the "keep this text size?" question.

/** choices are only staged here; APPLY writes them */
private var staged: LiteChoices? = null

private fun MainActivity.current() = LiteChoices(
    prefs.getB("lowPower", false), prefs.getI("motionMode", 0) == 3, prefs.getB("noAI", false), prefs.getB("voice", true),
    prefs.getB("vision", false), prefs.getI("wanderPace", 1).coerceIn(0, 3), prefs.getB("liteOffline", false))

internal fun MainActivity.liteSection() {
    val box = section(t("LITE MODE", "الوضع الخفيف"), false)
    note(box, t("For an older phone or a low battery. Pick a preset or change the lines, then APPLY. Nothing changes before that.", "لجوال قديم أو بطارية واطية. اختر جاهز أو غيّر الأسطر، بعدين طبّق. ما يتغير شي قبلها."))
    val rows = LinearLayout(this)
    rows.orientation = LinearLayout.VERTICAL
    fun draw() {
        rows.removeAllViews()
        val c = staged ?: current()
        fun on(b: Boolean) = if (b) t("ON", "شغال") else t("OFF", "مطفي")
        fun row(label: String, value: String, next: LiteChoices) { btn(rows, "$label: $value") { staged = next; draw() } }
        row(t("Power saving", "توفير الطاقة"), on(c.lowPower), c.copy(lowPower = !c.lowPower))
        row(t("Art and motion", "الرسوم والحركة"), if (c.stillArt) t("still", "ثابتة") else t("moving", "متحركة"), c.copy(stillArt = !c.stillArt))
        row(t("Brain (AI)", "العقل"), on(!c.noBrain), c.copy(noBrain = !c.noBrain))
        row(t("Voice", "الصوت"), on(c.voice), c.copy(voice = !c.voice))
        row(t("Screenshots to the AI", "لقطات الشاشة للعقل"), on(c.watch), c.copy(watch = !c.watch))
        row(t("Walking", "التمشي"), listOf(t("stays", "ثابتة"), t("a little", "شوي"), t("normal", "عادي"), t("a lot", "وايد"))[c.walk], c.copy(walk = (c.walk + 1) % 4))
        row(t("Online", "الإنترنت"), if (c.offlineOnly) t("offline model only", "الموديل المحلي بس") else t("allowed", "مسموح"), c.copy(offlineOnly = !c.offlineOnly))
    }
    draw()
    box.addView(rows)
    btn(box, t("PRESET: LITE", "جاهز: خفيف")) { staged = LiteChoices.LITE.copy(noBrain = current().noBrain, offlineOnly = current().offlineOnly); draw() }
    btn(box, t("PRESET: FULL", "جاهز: كامل")) { staged = LiteChoices.FULL.copy(noBrain = current().noBrain); draw() }
    btn(box, t("APPLY", "طبّق"), true) {
        val c = staged ?: return@btn
        for ((k, v) in c.writes(prefs.getI("motionMode", 0), prefs.getB("liteOffline", false), prefs.cur, prefs.getI("liteProvider", -1), Providers.LOCAL)) {
            when (v) { is Boolean -> prefs.putB(k, v); is Int -> prefs.putI(k, v) }
        }
        staged = null
        UiSound.play(this, UiSound.SAVED)
        toast(if (c.offlineOnly && prefs.getS("localModel", "").isBlank()) t("Applied. Download an offline model in BRAIN, or she has nothing to think with.", "تطبّق. نزّل موديل محلي من العقل، وإلا ما عندها شي تفكر فيه.") else t("Applied.", "تطبّق."))
        if (CapriService.running) startForegroundService(Intent(this, CapriService::class.java).setAction(CapriService.ACT_MODE))
        recreate()
    }
}

internal fun MainActivity.errorHistoryRows(box: LinearLayout) {
    val all = CrashLog.history(this)
    if (all.isEmpty()) return
    fun clean(s: String) = ErrorHistory.scrub(s, listOf(prefs.getS("nick", "")))
    fun head(e: String) = e.lineSequence().filter { it.startsWith("When: ") || it.startsWith("Where: ") }.joinToString("  ") { it.substringAfter(": ") }
    note(box, t("Last errors (newest first): ", "آخر الأخطاء (الأحدث أول): ") + all.size + "\n" + all.take(5).joinToString("\n") { clean(head(it)) })
    btn(box, t("SHOW ALL ERRORS", "اعرض كل الأخطاء")) {
        AlertDialog.Builder(this, android.R.style.Theme_DeviceDefault_Dialog_Alert).setTitle(t("Errors", "الأخطاء"))
            .setMessage(clean(all.joinToString("\n\n"))).setNegativeButton("OK", null).show()
    }
    btn(box, t("COPY ALL ERRORS (names, paths, keys removed)", "انسخ كل الأخطاء (بدون أسماء ومسارات ومفاتيح)")) { clip(clean(all.joinToString("\n\n"))); toast(t("Copied.", "تم النسخ.")) }
}

internal fun MainActivity.tryNextTextSize() {
    val now = prefs.getI("uiScale", 0)
    // tapping on through sizes during a trial still goes back to the last size that was kept
    if (prefs.getI("uiScalePrev", SizeTrial.NONE) == SizeTrial.NONE) prefs.putI("uiScalePrev", now)
    prefs.putS("uiScaleTrial", System.currentTimeMillis().toString())
    prefs.putI("uiScale", UiKit.nextScale(now))
    recreate()
}

private var trialDialog: AlertDialog? = null

internal fun MainActivity.checkTextSizeTrial() {
    // coming back to the screen must not stack a second question on the first
    trialDialog?.let { if (it.isShowing && it.ownerActivity === this) return }
    val prev = prefs.getI("uiScalePrev", SizeTrial.NONE)
    if (prev == SizeTrial.NONE) return
    val started = prefs.getS("uiScaleTrial", "").toLongOrNull() ?: 0L
    fun keep() { prefs.putI("uiScalePrev", SizeTrial.NONE) }
    fun revert() { prefs.putI("uiScale", prev); keep(); recreate() }
    if (SizeTrial.expired(prev, started, System.currentTimeMillis()) != null) { revert(); return }
    fun text() = t("Going back in ${SizeTrial.secondsLeft(started, System.currentTimeMillis())} seconds.", "يرجع بعد ${SizeTrial.secondsLeft(started, System.currentTimeMillis())} ثواني.")
    val d = AlertDialog.Builder(this, android.R.style.Theme_DeviceDefault_Dialog_Alert).setTitle(t("Keep this text size?", "تبقي حجم الخط هذا؟"))
        .setMessage(text()).setCancelable(false)
        .setPositiveButton(t("KEEP", "أبقه")) { _, _ -> keep() }
        .setNegativeButton(t("GO BACK", "رجّعه")) { _, _ -> revert() }.create()
    val handler = android.os.Handler(android.os.Looper.getMainLooper())
    val tick = object : Runnable {
        override fun run() {
            if (isFinishing || isDestroyed || !d.isShowing) return
            if (SizeTrial.expired(prev, started, System.currentTimeMillis()) != null) { d.dismiss(); revert() }
            else { d.setMessage(text()); handler.postDelayed(this, 500) }
        }
    }
    d.setOwnerActivity(this)
    trialDialog = d
    d.setOnDismissListener { if (trialDialog === d) trialDialog = null }
    d.show()
    handler.post(tick)
}
