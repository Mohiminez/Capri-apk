package app.capri.mobile

import android.app.Activity
import android.app.AlertDialog
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Intent
import android.os.Bundle
import android.widget.TextView
import android.widget.Toast

/**
 * "Capri tools" in the text-selection menu of every app and in the Share sheet. Pick what to do with the words (translate, explain, summarise,
 * fix, shorten, polite, casual, Gulf Arabic, reply); in a text box the result can replace the selection. Translating uses the phone's own
 * translator when it can (instant, free, private), the brain otherwise. Everything else uses the brain you already set up.
 */
class WriteActivity : Activity() {
    private val prefs by lazy { Prefs(this) }
    private var readOnly = true
    private var working: AlertDialog? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        L.init(prefs)
        var text = (intent.getCharSequenceExtra(Intent.EXTRA_PROCESS_TEXT)?.toString() ?: intent.getStringExtra(Intent.EXTRA_TEXT) ?: "").trim()
        if (text.isEmpty() && intent.getBooleanExtra("clip", false)) {         // from the tile: work on whatever you last copied
            text = try { (getSystemService(CLIPBOARD_SERVICE) as ClipboardManager).primaryClip?.getItemAt(0)?.coerceToText(this)?.toString()?.trim() ?: "" } catch (e: Exception) { "" }
            if (text.isEmpty()) Toast.makeText(this, L.t("Nothing copied yet. Copy some text first.", "ما في شي منسوخ. انسخ نص أول."), Toast.LENGTH_LONG).show()
        }
        readOnly = intent.action != Intent.ACTION_PROCESS_TEXT || intent.getBooleanExtra(Intent.EXTRA_PROCESS_TEXT_READONLY, false)
        if (text.isEmpty()) { finish(); return }
        val tools = TextTools.all
        AlertDialog.Builder(this, android.R.style.Theme_DeviceDefault_Dialog_Alert)
            .setTitle(L.t("Capri tools", "أدوات كابري"))
            .setItems(tools.map { if (L.ar) it.ar else it.en }.toTypedArray()) { _, i -> run(tools[i], text) }
            .setOnCancelListener { finish() }
            .show()
    }

    private fun targetName() = prefs.getS("translateTo", "").ifBlank { Translate.defaultTarget(L.ar) }
    private fun uiName() = if (L.ar) "Arabic" else "English"

    private fun run(tool: TextTools.Tool, text: String) {
        working = AlertDialog.Builder(this, android.R.style.Theme_DeviceDefault_Dialog_Alert).setMessage(L.t("Working on it...", "شغّال عليها...")).setCancelable(false).show()
        val app = applicationContext
        bg("text-tools", app) {
            var result: String? = null; var error: String? = null
            if (tool.id == "translate") result = offline(text)
            if (result == null) {
                val latch = java.util.concurrent.CountDownLatch(1)
                try {
                    Brain(app, Prefs(app)).ask(TextTools.prompt(tool.id, text, targetName(), uiName()), true, null, false) { reply, err ->
                        if (reply != null && err == null) result = TextTools.clean(reply).ifBlank { null } else error = err
                        latch.countDown()
                    }
                    latch.await(60, java.util.concurrent.TimeUnit.SECONDS)
                } catch (e: Throwable) { error = e.message }
            }
            runOnUiThread { working?.dismiss(); show(tool, text, result, error) }
        }
    }

    /** The phone's own translator: text -> your language (or the other way round when it already is in your language). null = not possible, use the brain. */
    private fun offline(text: String): String? {
        val tgt0 = Lens.tag(targetName()) ?: return null
        val from = Lens.tag(prefs.getS("translateFrom", "")) ?: "en"
        var src = OfflineTranslate.sourceOf(text, from)
        var tgt = tgt0
        if (src == tgt || Lens.alreadyTarget(text, tgt)) { tgt = TextTools.otherTarget(tgt0); if (src == tgt) return null }
        val g = Glossary.parse(prefs.getS("translateGlossary", ""))
        return TransMemory.translate(this, text, src, tgt, prefs.getS("translateGlossary", "").hashCode()) {
            if (g.isEmpty()) OfflineTranslate.translate(text, src, tgt) else Glossary.join(Glossary.split(text, g)) { OfflineTranslate.translate(it, src, tgt) }
        }
    }

    private fun show(tool: TextTools.Tool, original: String, result: String?, error: String?) {
        val b = AlertDialog.Builder(this, android.R.style.Theme_DeviceDefault_Dialog_Alert)
        if (result == null) {
            b.setTitle(L.t("Couldn't do it", "ما قدرت")).setMessage(error ?: L.t("Nothing came back. Check your brain in the Capri app.", "ما رجع شي. تأكد من عقلها في تطبيق كابري."))
        } else {
            val tv = TextView(this).apply { text = result; textSize = 17f; setTextIsSelectable(true); setPadding(48, 32, 48, 8); setTextColor(0xFFFFFFFF.toInt()) }
            b.setTitle(if (L.ar) tool.ar else tool.en).setView(tv)
            if (tool.writes && !readOnly) b.setPositiveButton(L.t("Replace", "استبدل")) { _, _ -> setResult(RESULT_OK, Intent().putExtra(Intent.EXTRA_PROCESS_TEXT, result)); finish() }
            b.setNeutralButton(L.t("Copy", "انسخ")) { _, _ ->
                (getSystemService(CLIPBOARD_SERVICE) as ClipboardManager).setPrimaryClip(ClipData.newPlainText("capri", result))
                Toast.makeText(this, L.t("Copied", "اننسخ"), Toast.LENGTH_SHORT).show(); finish()
            }
        }
        b.setNegativeButton(L.t("Close", "سكّر")) { _, _ -> finish() }.setOnCancelListener { finish() }.show()
    }
}
