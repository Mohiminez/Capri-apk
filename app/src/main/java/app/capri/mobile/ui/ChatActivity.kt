package app.capri.mobile

import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Intent
import android.graphics.Typeface
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.view.inputmethod.EditorInfo
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast

/**
 * A full chat with her inside the app: your messages and hers as bubbles, her answer appearing as she writes it, a saved history,
 * long-press a bubble to copy it, share the whole chat, clear it. It uses the brain you picked, so it is also the easiest place to try the
 * on-phone AI. Actions she adds ([[open:..]], timers) run as usual; she answers in the chat instead of on the screen.
 */
class ChatActivity : Activity() {
    private val prefs by lazy { Prefs(this) }
    private lateinit var brain: Brain
    private lateinit var col: LinearLayout
    private lateinit var scroll: ScrollView
    private lateinit var input: EditText
    private lateinit var sendBtn: TextView
    private var msgs: List<ChatStore.Msg> = emptyList()
    private var waiting = false
    private lateinit var tfBody: Typeface
    private lateinit var tfBold: Typeface
    private lateinit var tfMono: Typeface

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()
    private fun font(n: String, fb: Typeface) = try { Typeface.createFromAsset(assets, "fonts/$n") } catch (e: Exception) { fb }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        L.init(prefs)
        Night.useFrom(prefs)
        if (L.ar) { tfBody = font("Tajawal-Regular.ttf", Typeface.DEFAULT); tfBold = font("Tajawal-Bold.ttf", Typeface.DEFAULT_BOLD); tfMono = tfBody }
        else { tfBody = font("BarlowSemiCondensed-Regular.ttf", Typeface.DEFAULT).let { if (Exo.on(prefs)) Exo.load(assets, 420, it) else it }; tfBold = font("BarlowSemiCondensed-SemiBold.ttf", Typeface.DEFAULT_BOLD).let { if (Exo.on(prefs)) Exo.load(assets, 700, it) else it }; tfMono = font("ShareTechMono-Regular.ttf", Typeface.MONOSPACE) }
        window.statusBarColor = Night.ground; window.navigationBarColor = Night.ground
        window.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE)
        brain = Brain(applicationContext, prefs)
        msgs = ChatStore.decode(prefs.getS("chatLog", ""))

        val root = LinearLayout(this); root.orientation = LinearLayout.VERTICAL; root.background = Aurora()
        root.setPadding(dp(10), dp(30), dp(10), dp(8))

        // header: title, which brain, share and clear
        val head = LinearLayout(this); head.orientation = LinearLayout.HORIZONTAL; head.gravity = Gravity.CENTER_VERTICAL
        val titles = LinearLayout(this); titles.orientation = LinearLayout.VERTICAL
        titles.addView(TextView(this).apply { text = "// CAPRI CHAT"; typeface = Typeface.MONOSPACE; textSize = 11f; letterSpacing = 0.14f; setTextColor(Night.alpha(Night.cyan, 220)) })
        ctxLine = TextView(this).apply { typeface = Typeface.MONOSPACE; textSize = 10f; letterSpacing = 0.06f; setTextColor(Night.alpha(Night.cyan, 170)) }
        ctxBar = HudBar(this)
        val brainLine = TextView(this).apply { typeface = tfBold; textSize = 15f; setTextColor(Night.white) }
        titles.addView(brainLine)
        titles.addView(ctxLine)
        titles.addView(ctxBar, LinearLayout.LayoutParams(dp(150), dp(6)).apply { topMargin = dp(3) })
        head.addView(titles, LinearLayout.LayoutParams(0, -2, 1f))
        head.addView(small(L.t("FIND", "ابحث")) { findDialog() })
        head.addView(small(L.t("SHARE", "شارك")) { share() })
        head.addView(small(L.t("CLEAR", "امسح")) { confirmClear() })
        root.addView(head, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(6) })

        scroll = ScrollView(this); scroll.isFillViewport = true; scroll.clipToPadding = false
        col = LinearLayout(this); col.orientation = LinearLayout.VERTICAL; col.setPadding(0, dp(4), 0, dp(8))
        scroll.addView(col, -1, -2)
        root.addView(scroll, LinearLayout.LayoutParams(-1, 0, 1f))

        // input row
        val row = LinearLayout(this); row.orientation = LinearLayout.HORIZONTAL; row.gravity = Gravity.CENTER_VERTICAL
        row.background = hud(resources.displayMetrics.density, Night.alpha(Night.cyan, 150), 10f)
        row.setPadding(dp(10), dp(4), dp(6), dp(4))
        input = EditText(this)
        input.hint = L.t("Say something to her...", "قول لها شي...")
        input.setHintTextColor(Night.alpha(Night.white, 110)); input.setTextColor(Night.white); input.typeface = tfBody; input.textSize = 16f
        input.background = null; input.maxLines = 5
        input.imeOptions = EditorInfo.IME_ACTION_SEND; input.inputType = android.text.InputType.TYPE_CLASS_TEXT or android.text.InputType.TYPE_TEXT_FLAG_MULTI_LINE or android.text.InputType.TYPE_TEXT_FLAG_CAP_SENTENCES
        input.setOnEditorActionListener { _, id, _ -> if (id == EditorInfo.IME_ACTION_SEND) { send(); true } else false }
        row.addView(input, LinearLayout.LayoutParams(0, -2, 1f))
        row.addView(small("\uD83D\uDCCE") { pick() })
        sendBtn = small(L.t("SEND", "أرسل")) { send() }
        row.addView(sendBtn)
        chip = TextView(this).apply { typeface = tfMono; textSize = 11f; setTextColor(Night.amber); visibility = View.GONE; setPadding(dp(6), dp(2), dp(6), dp(4))
            setOnClickListener { dropAttachment() } }
        root.addView(chip)
        root.addView(row, LinearLayout.LayoutParams(-1, -2))
        setContentView(neonWrap(this, root))

        val pi = prefs.cur
        val local = pi == Providers.LOCAL
        val lm = prefs.getS("localModel", "")
        val st = BrainStatus.of(prefs.getB("noAI", false), local, Providers.all[pi].name, if (local) lm.removeSuffix(".litertlm") else prefs.model(pi),
            prefs.key(pi).isNotEmpty(), local && lm.isNotBlank() && LocalLlm.file(this, lm).exists(), L.ar)
        brainLine.text = (if (st.state == BrainStatus.State.READY) "\u25CF " else "\u25B2 ") + st.title + (if (st.detail.isNotBlank()) "  \u00B7  " + st.detail else "")
        brainLine.setTextColor(if (st.state == BrainStatus.State.READY) Night.cyan else Night.amber)

        if (msgs.isEmpty()) hello() else render()
        intent.getStringExtra("text")?.let { if (it.isNotBlank()) { input.setText(it); send() } }
    }

    private fun small(label: String, go: () -> Unit): TextView {
        val b = TextView(this); b.text = label; b.typeface = Typeface.MONOSPACE; b.textSize = 11.5f; b.letterSpacing = 0.1f
        b.setTextColor(Night.cyan); b.gravity = Gravity.CENTER
        b.background = hud(resources.displayMetrics.density, Night.alpha(Night.cyan, 150), 6f)
        b.setPadding(dp(12), dp(8), dp(12), dp(8))
        b.setOnClickListener { UiKit.press(b); go() }
        b.layoutParams = LinearLayout.LayoutParams(-2, -2).apply { setMargins(dp(3), 0, dp(3), 0) }
        return b
    }

    private var findQ = ""

    private fun findDialog() {
        val box = EditText(this); box.setText(findQ); box.setSingleLine(true); box.setTextColor(Night.white); box.typeface = tfBody
        box.hint = L.t("Search this chat", "ابحث بالمحادثة")
        darkDialog(android.app.AlertDialog.Builder(this).setView(box)
            .setPositiveButton(L.t("FIND", "ابحث")) { _, _ -> findQ = box.text.toString().trim(); render() }
            .setNegativeButton(L.t("Cancel", "إلغاء"), null).create())
    }

    private fun hello() {
        val line = L.t("Hey choom. Type anything. I'm right here.", "هلا ويّاك. اكتب أي شي. أنا هنا.")
        msgs = ChatStore.add(msgs, ChatStore.Msg(false, line, System.currentTimeMillis()))
        render()
    }

    private fun render() {
        col.removeAllViews()
        var prev: Long? = null
        val off = java.util.TimeZone.getDefault().getOffset(System.currentTimeMillis()).toLong()
        val shown = ChatSearch.filter(msgs, { it.text }, findQ)
        if (findQ.isNotBlank()) day(L.t("${shown.size} found for \"$findQ\" (FIND again to change, empty to clear)", "${shown.size} نتيجة لـ \"$findQ\" (اضغط ابحث لتغيّر، أو فاضي لتمسح)"))
        for (m in shown) {
            if (ChatStore.newDay(prev, m.at, off)) day(ChatStore.dayLabel(m.at, System.currentTimeMillis(), L.ar, off))
            col.addView(bubble(m.mine, m.text, m.at))
            prev = m.at
        }
        down()
    }

    private fun day(label: String) {
        val v = TextView(this); v.text = "\u2500\u2500  $label  \u2500\u2500"; v.typeface = Typeface.MONOSPACE; v.textSize = 10.5f
        v.setTextColor(Night.alpha(Night.white, 110)); v.gravity = Gravity.CENTER; v.setPadding(0, dp(8), 0, dp(4))
        col.addView(v, LinearLayout.LayoutParams(-1, -2))
    }

    private fun bubble(mine: Boolean, text: String, at: Long): View {
        val wrap = LinearLayout(this); wrap.orientation = LinearLayout.HORIZONTAL
        wrap.gravity = if (mine) Gravity.END else Gravity.START
        val tv = TextView(this); tv.text = text; tv.typeface = tfBody; tv.textSize = 16f; tv.setTextColor(Night.white)
        tv.setLineSpacing(0f, 1.12f)
        tv.maxWidth = (resources.displayMetrics.widthPixels * 0.82f).toInt()
        val edge = if (mine) Night.alpha(Night.cyan, 190) else Night.alpha(Night.rose, 200)
        tv.background = hud(resources.displayMetrics.density, edge, 9f, false, if (mine) Night.alpha(Night.deep, 235) else Night.alpha(Night.field, 238), Night.alpha(Night.ground, 232))
        tv.setPadding(dp(14), dp(9), dp(14), dp(9))
        tv.setOnLongClickListener { copy(text); true }
        wrap.addView(tv, LinearLayout.LayoutParams(-2, -2).apply { setMargins(if (mine) dp(40) else 0, dp(4), if (mine) 0 else dp(40), dp(4)) })
        return wrap
    }

    private lateinit var ctxLine: TextView
    private lateinit var ctxBar: HudBar
    /** How full her reading window is: the messages that would go with the next request, as a share of the brain's window. */
    private fun ctxUpdate() {
        val local = prefs.cur == Providers.LOCAL
        val n = Limits.memory(prefs.getI("memoryLen", 1), local)
        val cap = if (local) 3000 else 24000
        var total = 0
        val sizes = ArrayList<Int>()
        for (m in msgs.asReversed()) { if (sizes.size >= n) break; if (sizes.isNotEmpty() && total + m.text.length > cap) break; total += m.text.length; sizes.add(m.text.length) }
        val used = CtxMeter.used(sizes)
        val win = CtxMeter.window(local)
        ctxLine.text = CtxMeter.label(used, win)
        ctxBar.percent = CtxMeter.percent(used, win)
    }

    private fun down() { ctxUpdate(); scroll.post { scroll.fullScroll(View.FOCUS_DOWN) } }

    private fun copy(text: String) {
        try { (getSystemService(CLIPBOARD_SERVICE) as ClipboardManager).setPrimaryClip(ClipData.newPlainText("capri", text)); Toast.makeText(this, L.t("Copied", "اننسخ"), Toast.LENGTH_SHORT).show() } catch (e: Exception) { Swallow.note(e) }
    }

    private fun share() {
        if (msgs.size < 2) return
        val i = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, ChatStore.export(msgs, L.ar))
        startActivity(Intent.createChooser(i, L.t("Share the chat", "شارك المحادثة")))
    }

    private fun confirmClear() {
        darkDialog(android.app.AlertDialog.Builder(this).setMessage(L.t("Clear this chat?", "أمسح المحادثة؟"))
            .setPositiveButton(L.t("CLEAR", "امسح")) { _, _ -> msgs = emptyList(); prefs.putS("chatLog", ""); hello() }
            .setNegativeButton(L.t("Cancel", "إلغاء"), null).create())
    }

    private fun save() { prefs.putS("chatLog", ChatStore.encode(msgs)) }

    // ---- attachments: a picture (to a brain that can see) or a text file (handed over as quoted data) ----
    private lateinit var chip: TextView
    private var attImage: String? = null
    private var attText = ""
    private var attName = ""

    private fun pick() {
        try { startActivityForResult(Intent.createChooser(Intent(Intent.ACTION_GET_CONTENT).setType("*/*").addCategory(Intent.CATEGORY_OPENABLE), L.t("Attach", "إرفاق")), 77) }
        catch (e: Exception) { Swallow.note(e); Toast.makeText(this, L.t("No file picker on this phone.", "ما في منتقي ملفات بهالجوال."), Toast.LENGTH_SHORT).show() }
    }

    private fun dropAttachment() { attImage = null; attText = ""; attName = ""; chip.visibility = View.GONE }

    @Deprecated("Deprecated in Java")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        val uri = data?.data ?: return
        if (requestCode != 77 || resultCode != RESULT_OK) return
        try {
            var name = "file"; var size = -1L
            contentResolver.query(uri, null, null, null, null)?.use { c ->
                if (c.moveToFirst()) {
                    val ni = c.getColumnIndex(android.provider.OpenableColumns.DISPLAY_NAME); if (ni >= 0) name = c.getString(ni) ?: name
                    val si = c.getColumnIndex(android.provider.OpenableColumns.SIZE); if (si >= 0 && !c.isNull(si)) size = c.getLong(si)
                }
            }
            val kind = Attach.kind(contentResolver.getType(uri), name)
            if (size >= 0 && Attach.tooBig(size)) { Toast.makeText(this, L.t("That file is too big (max 8 MB).", "الملف كبير (الحد 8 ميغا)."), Toast.LENGTH_LONG).show(); return }
            when (kind) {
                Attach.Kind.IMAGE -> {
                    if (brain.isLocal()) { Toast.makeText(this, L.t("The on-phone brain can't see pictures yet. Pick an online brain.", "عقل الجوال ما يشوف صور للحين. اختر عقل أونلاين."), Toast.LENGTH_LONG).show(); return }
                    val o = android.graphics.BitmapFactory.Options().apply { inJustDecodeBounds = true }
                    contentResolver.openInputStream(uri)?.use { android.graphics.BitmapFactory.decodeStream(it, null, o) }
                    val o2 = android.graphics.BitmapFactory.Options().apply { inSampleSize = Attach.sample(o.outWidth, o.outHeight) }
                    val bmp = contentResolver.openInputStream(uri)?.use { android.graphics.BitmapFactory.decodeStream(it, null, o2) } ?: throw Exception("cannot read picture")
                    val (w, h) = Attach.fit(bmp.width, bmp.height)
                    val sc = if (w != bmp.width || h != bmp.height) android.graphics.Bitmap.createScaledBitmap(bmp, w, h, true) else bmp
                    val bos = java.io.ByteArrayOutputStream(); sc.compress(android.graphics.Bitmap.CompressFormat.JPEG, 80, bos)
                    attImage = android.util.Base64.encodeToString(bos.toByteArray(), android.util.Base64.NO_WRAP); attText = ""
                }
                Attach.Kind.TEXT -> {
                    val bytes = contentResolver.openInputStream(uri)?.use { it.readBytes() } ?: throw Exception("cannot read file")
                    if (Attach.looksBinary(bytes)) { Toast.makeText(this, L.t("That looks like a binary file, not text.", "يبين ملف ثنائي مو نص."), Toast.LENGTH_LONG).show(); return }
                    attText = Attach.textBlock(name, String(bytes, Charsets.UTF_8)); attImage = null
                }
                Attach.Kind.OTHER -> { Toast.makeText(this, L.t("I can read pictures and text files (txt, md, csv, json, code).", "أقدر أقرأ صور وملفات نصية (txt, md, csv, json, كود)."), Toast.LENGTH_LONG).show(); return }
            }
            attName = name
            chip.text = Attach.chip(name, kind) + "   \u2715"; chip.visibility = View.VISIBLE
        } catch (e: Throwable) { Swallow.note(e); Toast.makeText(this, L.t("Couldn't read that file.", "ما قدرت أقرأ الملف."), Toast.LENGTH_LONG).show() }
    }

    private fun send() {
        val typed = input.text.toString().trim()
        val hasAtt = attImage != null || attText.isNotEmpty()
        if ((typed.isEmpty() && !hasAtt) || waiting) return
        val shown = if (hasAtt) (Attach.chip(attName, if (attImage != null) Attach.Kind.IMAGE else Attach.Kind.TEXT) + (if (typed.isNotEmpty()) "\n" else "") + typed) else typed
        val text = if (typed.isEmpty() && hasAtt) (if (attImage != null) "What is in this picture?" else "Here is a file.") else typed
        val sendImage = attImage
        val withFile = text + attText
        dropAttachment()
        input.setText("")
        msgs = ChatStore.add(msgs, ChatStore.Msg(true, shown, System.currentTimeMillis())); save(); render()
        if (Crisis.means(text)) { reply(Crisis.line(java.util.Locale.getDefault().country, L.ar)); return }
        Workflow.handle(text, prefs.getS("skills", ""), L.ar) { prefs.putS("skills", it) }?.let { reply(it); return }
        val quick = if (sendImage != null || withFile != text) null else (Skills.match(prefs.getS("skills", ""), text) ?: QuickAsks.match(text))
        if (quick != null) { reply(Actions.run(this, prefs, quick, null, true)); return }
        if (!brain.anyReady()) { reply(L.t("I need a brain first. Pick one in the BRAIN tab.", "أحتاج عقل أول. اختر واحد من تبويب العقل.")); return }
        waiting = true; sendBtn.alpha = 0.4f
        val live = bubble(false, "\u25CF \u25CF \u25CF", System.currentTimeMillis())
        col.addView(live); down()
        val liveText = ((live as LinearLayout).getChildAt(0)) as TextView
        brain.ask(withFile, false, sendImage, true, { partial -> liveText.text = Actions.strip(partial).ifBlank { "\u25CF \u25CF \u25CF" }; down() }) { r, err ->
            waiting = false; sendBtn.alpha = 1f
            if (r != null) reply(Actions.run(this, prefs, r, null)) else { Diag.log("chat", err ?: "?"); reply(L.t("Signal lost: ", "انقطعت الإشارة: ") + (err ?: "")) }
        }
    }

    private fun reply(text: String) {
        msgs = ChatStore.add(msgs, ChatStore.Msg(false, text.ifBlank { "..." }, System.currentTimeMillis())); save(); render()
    }
}
