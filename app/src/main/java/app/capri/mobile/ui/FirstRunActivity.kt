package app.capri.mobile

import android.Manifest
import android.app.Activity
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.text.InputType
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast

/**
 * The first thing a new install shows, like the desktop's first-run card: Capri says hello and asks for a brain, connects it,
 * lets you make her yours while a downloaded brain comes down, then voice, screen access, extras and her first job.
 * Every choice is the same setting that lives in the normal tabs, so it can all be changed later.
 */
class FirstRunActivity : Activity() {
    private lateinit var prefs: Prefs
    private lateinit var tfBody: Typeface
    private lateinit var tfBold: Typeface
    private lateinit var tfMono: Typeface
    private lateinit var content: LinearLayout
    private lateinit var bubble: TextView
    private lateinit var nextBtn: TextView
    private lateinit var backBtn: TextView
    private lateinit var stepTag: TextView
    private lateinit var sprite: SpriteView

    private var step = Onboarding.PICK
    private var choice = -1                  // Onboarding.LOCAL / FREE / OWN / NOAI
    private var keyProvider = -1             // provider index being connected
    private var connected = false
    private var status: TextView? = null
    private var dlPercent = -1               // -1 not started, 0..100 downloading, 101 done
    private var dlError: String? = null
    private var jobPicked = 0
    private var jobOwn = ""
    private var tts: android.speech.tts.TextToSpeech? = null

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()
    private fun t(en: String, ar: String) = L.t(en, ar)
    private fun font(name: String, fb: Typeface) = try { Typeface.createFromAsset(assets, "fonts/$name") } catch (e: Exception) { fb }

    override fun onCreate(savedInstanceState: android.os.Bundle?) {
        super.onCreate(savedInstanceState)
        prefs = Prefs(this)
        L.init(prefs)
        Night.useFrom(prefs)
        loadFonts()
        window.statusBarColor = Night.ground
        window.navigationBarColor = Night.ground

        val root = FrameLayout(this)
        root.background = Aurora()
        val col = LinearLayout(this); col.orientation = LinearLayout.VERTICAL
        col.setPadding(dp(16), dp(28), dp(16), dp(12))

        // Capri and her speech bubble
        val top = LinearLayout(this); top.orientation = LinearLayout.HORIZONTAL; top.gravity = Gravity.CENTER_VERTICAL
        val frame = FrameLayout(this)
        frame.background = hud(resources.displayMetrics.density, Night.alpha(Night.cyan, 220), 10f, true, Night.alpha(Night.rose, 80), Night.alpha(Night.ground, 235))
        sprite = SpriteView(this); sprite.glowColor = Night.rose; sprite.play("idle")
        sprite.setOnClickListener { sprite.hop(); sprite.emote("heart") }
        frame.addView(sprite, FrameLayout.LayoutParams(dp(66), dp(104), Gravity.CENTER))
        top.addView(frame, LinearLayout.LayoutParams(dp(78), dp(116)))
        val bcol = LinearLayout(this); bcol.orientation = LinearLayout.VERTICAL
        bcol.setPadding(dp(12), dp(10), dp(12), dp(10))
        bcol.background = hud(resources.displayMetrics.density, Night.alpha(Night.rose, 200), 12f, true)
        stepTag = tag("ARASAKA // CAPRI  ·  FIRST BOOT", Night.alpha(Night.rose, 235))
        bubble = TextView(this); bubble.typeface = tfBold; bubble.textSize = 16f; bubble.setTextColor(Night.white); bubble.setLineSpacing(0f, 1.1f); bubble.accessibilityLiveRegion = View.ACCESSIBILITY_LIVE_REGION_POLITE; bubble.setPadding(0, dp(4), 0, 0)
        bcol.addView(stepTag); bcol.addView(bubble)
        top.addView(bcol, LinearLayout.LayoutParams(0, -2, 1f).apply { marginStart = dp(10) })
        col.addView(top, LinearLayout.LayoutParams(-1, -2))

        content = LinearLayout(this); content.orientation = LinearLayout.VERTICAL; content.setPadding(0, dp(12), 0, dp(12))
        val sv = ScrollView(this); sv.addView(content); sv.isVerticalScrollBarEnabled = false
        col.addView(sv, LinearLayout.LayoutParams(-1, 0, 1f))

        val nav = LinearLayout(this); nav.orientation = LinearLayout.HORIZONTAL
        backBtn = button(t("BACK", "رجوع"), false) { goBack() }
        nextBtn = button(t("NEXT", "التالي"), true) { goNext() }
        nav.addView(backBtn, LinearLayout.LayoutParams(0, -2, 1f).apply { marginEnd = dp(6) })
        nav.addView(nextBtn, LinearLayout.LayoutParams(0, -2, 2f))
        col.addView(nav, LinearLayout.LayoutParams(-1, -2))
        root.addView(col, FrameLayout.LayoutParams(-1, -1))
        setContentView(GlassScreen.wrap(this, root))
        show()
    }

    override fun onResume() { super.onResume(); if (step == Onboarding.ACCESS || step == Onboarding.VOICE) show() }
    private val dlL: () -> Unit = { runOnUiThread {
        if (!isDestroyed) {
            when (DlState.phase) {
                "downloading", "checking" -> {
                    dlPercent = DlState.percent; dlError = null
                    status?.text = if (DlState.phase == "checking") t("Checking my brain is intact... ${DlState.percent}%", "أتأكد إن عقلي سليم... ${DlState.percent}٪") else t("Downloading my brain... ${DlState.percent}%", "أنزّل عقلي... ${DlState.percent}٪")
                }
                "done" -> { dlPercent = 101; dlError = null; show() }
                "error" -> { dlError = DlState.error; dlPercent = -1; show() }
            }
        }
    } }

    override fun onDestroy() { DlState.unlisten(dlL); try { tts?.shutdown() } catch (e: Throwable) { Swallow.note(e) }; super.onDestroy() }
    override fun onBackPressed() { if (step == Onboarding.PICK) skipAll() else goBack() }

    private fun loadFonts() {
        if (L.ar) { tfBody = font("Tajawal-Regular.ttf", Typeface.DEFAULT); tfMono = tfBody; tfBold = font("Tajawal-Bold.ttf", Typeface.DEFAULT_BOLD) }
        else { tfMono = font("ShareTechMono-Regular.ttf", Typeface.MONOSPACE); tfBody = font("BarlowSemiCondensed-Regular.ttf", Typeface.DEFAULT).let { if (Exo.on(prefs)) Exo.load(assets, 420, it) else it }; tfBold = font("BarlowSemiCondensed-SemiBold.ttf", Typeface.DEFAULT_BOLD) }
    }

    // ---------- small pieces ----------

    private fun tag(s: String, c: Int = Night.alpha(Night.cyan, 210)): TextView {
        val v = TextView(this); v.text = s; v.typeface = Typeface.MONOSPACE; v.textSize = 10.5f; v.letterSpacing = 0.14f; v.setTextColor(c); return v
    }

    private fun caption(s: String, size: Float = 14f, c: Int = Night.faint): TextView {
        val v = TextView(this); v.text = s; v.typeface = tfBody; v.textSize = size; v.setTextColor(c); v.setPadding(0, dp(4), 0, dp(4)); content.addView(v); return v
    }

    private fun button(s: String, primary: Boolean, click: () -> Unit): TextView {
        val v = TextView(this); v.text = s; v.typeface = tfBold; v.textSize = 15f; v.gravity = Gravity.CENTER; v.setTextColor(Night.white)
        v.setPadding(dp(14), dp(12), dp(14), dp(12))
        v.background = if (primary) hud(resources.displayMetrics.density, Night.rose, 10f, true, Night.alpha(Night.rose, 85), Night.alpha(Night.ground, 235))
            else hud(resources.displayMetrics.density, Night.alpha(Night.cyan, 150), 10f, false, Night.alpha(Night.field, 245), Night.alpha(Night.ground, 235))
        v.setOnClickListener { click() }
        return v
    }

    private fun addButton(s: String, primary: Boolean = false, click: () -> Unit): TextView {
        val v = button(s, primary, click); content.addView(v, LinearLayout.LayoutParams(-1, -2).apply { setMargins(0, dp(5), 0, dp(5)) }); return v
    }

    // A tile in the desktop's style: bold name, a line under it, an aside on the right, brighter edge when picked.
    private fun tile(name: String, body: String, aside: String?, picked: Boolean, click: () -> Unit): LinearLayout {
        val c = LinearLayout(this); c.orientation = LinearLayout.VERTICAL; c.setPadding(dp(14), dp(11), dp(14), dp(11))
        val d = resources.displayMetrics.density
        c.background = if (picked) hud(d, Night.rose, 10f, true, Night.alpha(Night.rose, 60), Night.alpha(Night.ground, 235)) else hud(d, Night.alpha(Night.cyan, 110), 10f, false)
        val head = LinearLayout(this); head.orientation = LinearLayout.HORIZONTAL
        val n = TextView(this); n.text = name; n.typeface = tfBold; n.textSize = 16f; n.setTextColor(if (picked) Night.white else Night.cyan)
        head.addView(n, LinearLayout.LayoutParams(0, -2, 1f))
        if (aside != null) head.addView(tag(aside, Night.alpha(Night.amber, 230)))
        c.addView(head)
        val b = TextView(this); b.text = body; b.typeface = tfBody; b.textSize = 13f; b.setTextColor(Night.faint); c.addView(b)
        c.setOnClickListener { click() }
        content.addView(c, LinearLayout.LayoutParams(-1, -2).apply { setMargins(0, dp(5), 0, dp(5)) })
        return c
    }

    private fun entry(hint: String, value: String, password: Boolean = false, max: Int = 200, onText: (String) -> Unit): EditText {
        val e = EditText(this); e.hint = hint; e.setText(value); e.typeface = tfBody; e.textSize = 16f; e.setTextColor(Night.white); e.setHintTextColor(Night.faint)
        e.setPadding(dp(12), dp(10), dp(12), dp(10)); e.maxLines = 1; e.setSingleLine(true)
        e.filters = arrayOf(android.text.InputFilter.LengthFilter(max))
        if (password) e.inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
        e.background = hud(resources.displayMetrics.density, Night.alpha(Night.cyan, 130), 8f, false, Night.alpha(Night.well, 255), Night.alpha(Night.well, 255))
        e.addTextChangedListener(object : android.text.TextWatcher {
            override fun afterTextChanged(s: android.text.Editable?) { onText(s?.toString() ?: "") }
            override fun beforeTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
            override fun onTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
        })
        content.addView(e, LinearLayout.LayoutParams(-1, -2).apply { setMargins(0, dp(5), 0, dp(5)) })
        return e
    }

    private fun toast(s: String) = Toast.makeText(this, s, Toast.LENGTH_LONG).show()
    private fun say(s: String) { bubble.text = s; sprite.play("grin", false) { sprite.play("idle") } }

    // ---------- navigation ----------

    private fun goNext() {
        keepTyped()
        when (step) {
            Onboarding.PICK -> { if (choice < 0) { toast(t("Pick one first.", "اختار واحد أول.")); return }; applyChoice() }
            Onboarding.KEY -> if (!connected) { toast(t("Paste a key and I'll connect, or go back and pick another.", "الصق مفتاح وأتصل، أو ارجع واختار غيره.")); return }
            Onboarding.JOB -> { finishAll(); return }
        }
        step = Onboarding.after(step, choice)
        if (step == Onboarding.DONE) { finishAll(); return }
        show()
    }

    private fun goBack() { keepTyped(); step = Onboarding.before(step, choice); show() }

    private fun keepTyped() {
        if (step == Onboarding.JOB) jobOwn = jobOwn.trim()
    }

    private fun skipAll() {
        prefs.putB("firstRunDone", true)
        setResult(RESULT_OK); finish()
    }

    private fun applyChoice() {
        when (choice) {
            Onboarding.LOCAL -> prefs.putI("provider", Providers.LOCAL)
            Onboarding.NOAI -> prefs.putB("noAI", true)
            else -> prefs.putB("noAI", false)
        }
        if (choice != Onboarding.NOAI) prefs.putB("noAI", false)
    }

    private fun finishAll() {
        prefs.putB("firstRunDone", true)
        val job = Onboarding.job(if (jobOwn.isNotEmpty()) jobOwn else Onboarding.jobs(java.util.Calendar.getInstance().get(java.util.Calendar.HOUR_OF_DAY)).getOrNull(jobPicked)?.said)
        if (choice != Onboarding.NOAI && job != null && step == Onboarding.JOB) prefs.putS("firstJob", job)
        if (Settings.canDrawOverlays(this)) try { startForegroundService(Intent(this, CapriService::class.java)) } catch (e: Throwable) { Swallow.note(e) }
        setResult(RESULT_OK); finish()
    }

    // ---------- the screens ----------

    private fun show() {
        content.removeAllViews(); status = null
        val ar = L.ar
        val total = if (choice == Onboarding.NOAI) 6 else 7
        val n = when (step) { Onboarding.PICK -> 1; Onboarding.KEY -> 2; Onboarding.ME -> if (choice == Onboarding.FREE || choice == Onboarding.OWN) 3 else 2
            Onboarding.VOICE -> if (choice == Onboarding.FREE || choice == Onboarding.OWN) 4 else 3; Onboarding.ACCESS -> if (choice == Onboarding.FREE || choice == Onboarding.OWN) 5 else 4
            Onboarding.EXTRAS -> if (choice == Onboarding.FREE || choice == Onboarding.OWN) 6 else 5; else -> if (choice == Onboarding.FREE || choice == Onboarding.OWN) 7 else 6 }
        stepTag.text = "ARASAKA // CAPRI  ·  $n/${if (choice == Onboarding.FREE || choice == Onboarding.OWN) total else total - 1}"
        backBtn.visibility = if (step == Onboarding.PICK) View.INVISIBLE else View.VISIBLE
        nextBtn.text = when (step) { Onboarding.JOB -> t("DO IT", "نفّذ"); Onboarding.EXTRAS -> if (choice == Onboarding.NOAI) t("FINISH", "إنهاء") else t("NEXT", "التالي"); else -> t("NEXT", "التالي") }
        when (step) {
            Onboarding.PICK -> pick()
            Onboarding.KEY -> keyScreen()
            Onboarding.ME -> me()
            Onboarding.VOICE -> voice()
            Onboarding.ACCESS -> access()
            Onboarding.EXTRAS -> extras()
            Onboarding.JOB -> job()
        }
    }

    private fun pick() {
        say(Onboarding.hello(L.ar))
        caption(t("Pick a brain so I can talk back. You can change it any time.", "اختار عقل عشان أرد عليك. تقدر تغيّره بأي وقت."))
        val mi = android.app.ActivityManager.MemoryInfo()
        (getSystemService(ACTIVITY_SERVICE) as android.app.ActivityManager).getMemoryInfo(mi)
        val mb = (mi.totalMem / 1_000_000).toInt()
        tile(t("ON THIS PHONE", "على الجوال"), t("Free and private, works offline. Downloads a model that suits your phone (about 0.6 to 2.6 GB). Needs a fairly recent phone.", "مجاني وخاص ويشتغل بدون نت. ينزّل موديل يناسب جوالك (حوالي ٠.٦ إلى ٢.٦ جيجا). يحتاج جوال حديث."),
            when { LocalTune.capability(mb, android.os.Build.SUPPORTED_ABIS.toList(), android.os.Build.VERSION.SDK_INT).fit == LocalTune.Fit.NO -> t("not for this phone", "مو لهالجوال"); mb >= 4000 -> t("Start with this!", "ابدأ بهذا!"); else -> t("tight on memory", "الذاكرة ضيقة") }, choice == Onboarding.LOCAL) { choice = Onboarding.LOCAL; show() }
        tile(t("FREE KEY", "مفتاح مجاني"), t("A free key from Google AI Studio, Groq, NVIDIA or OpenRouter. Nothing to download. Needs internet.", "مفتاح مجاني من Google AI Studio أو Groq أو NVIDIA أو OpenRouter. ما في شي ينزل. يحتاج نت."),
            t("about 1 min", "حوالي دقيقة"), choice == Onboarding.FREE) { choice = Onboarding.FREE; show() }
        tile(t("MY KEY", "مفتاحي"), t("A paid key (OpenAI, Claude, DeepSeek, Mistral, Grok) or Ollama.", "مفتاح مدفوع (OpenAI أو Claude أو DeepSeek أو Mistral أو Grok) أو Ollama."),
            t("about 1 min", "حوالي دقيقة"), choice == Onboarding.OWN) { choice = Onboarding.OWN; show() }
        tile(t("NO AI", "بدون ذكاء اصطناعي"), t("Nothing to download, nothing sent anywhere. I still open apps and set timers.", "ما في تنزيل وما يطلع شي. أفتح التطبيقات وأضبط المؤقتات."), null, choice == Onboarding.NOAI) { choice = Onboarding.NOAI; show() }
        caption(t("I'll talk in", "أحچي بـ"))
        val langs = listOf(t("Follow my phone", "حسب جوالي"), "English", "العربية")
        val cur = prefs.getI("lang", 0).coerceIn(0, 2)
        val row = LinearLayout(this); row.orientation = LinearLayout.HORIZONTAL
        for (i in langs.indices) {
            val b = button(langs[i], cur == i) { prefs.putI("lang", i); L.init(prefs); loadFonts(); recreate() }
            row.addView(b, LinearLayout.LayoutParams(0, -2, 1f).apply { setMargins(dp(3), 0, dp(3), 0) })
        }
        content.addView(row)
    }

    // ---- connecting the brain ----

    private fun keyScreen() {
        if (choice == Onboarding.LOCAL) { show(); return }
        val ar = L.ar
        say(if (choice == Onboarding.FREE) (if (ar) "سجّل دخول، اضغط Create API key وانسخ المفتاح. بعدين اضغط لصق وأتصل." else "Sign in, press Create API key and copy it. Then press Paste and I'll connect.")
            else (if (ar) "عندك مفتاح؟ اختار المزوّد والصقه وأتصل." else "Got a key of your own? Pick the provider, paste it and I'll plug in."))
        val list = if (choice == Onboarding.FREE) Onboarding.freeKeys.map { it.provider } else Onboarding.ownKeys.map { n -> Providers.all.indexOfFirst { it.name.startsWith(n) } }.filter { it >= 0 }
        if (keyProvider !in list) { keyProvider = list.first(); connected = false }
        for (p in list) {
            val fk = Onboarding.freeKeys.firstOrNull { it.provider == p }
            tile(Providers.all[p].name.substringBefore(" ("), if (fk != null) (if (ar) fk.noteAr else fk.note) else Providers.all[p].model.ifEmpty { "" }, null, keyProvider == p) {
                keyProvider = p; connected = false; show()
            }
        }
        val kp = Providers.all[keyProvider]
        val fk = Onboarding.freeKeys.firstOrNull { it.provider == keyProvider }
        addButton(t("OPEN THE KEY PAGE", "افتح صفحة المفتاح")) {
            if (kp.keyPage.isNotEmpty()) try { startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(kp.keyPage))) } catch (e: Throwable) { toast(kp.keyPage) }
        }
        if (fk != null) caption((if (ar) "الخطوة: " else "Step: ") + (if (ar) fk.stepAr else fk.step) + (if (ar) "، وانسخ المفتاح." else ", then copy the key."))
        addButton(t("PASTE THE KEY", "الصق المفتاح"), true) { pasteKey() }
        val typed = entry(t("Or type it here", "أو اكتبه هنا"), "", true, 300) { }
        addButton(t("CONNECT WITH WHAT I TYPED", "اتصل بالمكتوب")) { connect(typed.text.toString()) }
        val s = caption(if (connected) "✔ " + t("Connected.", "اتصلت.") else "", 15f, Night.cyan); status = s
        if (choice == Onboarding.OWN && kp.name.startsWith("Ollama")) caption(t("Ollama needs no key: open it first, then press CONNECT.", "Ollama ما يحتاج مفتاح: افتحه أول، بعدين اضغط اتصل."))
    }

    private fun pasteKey() {
        val cm = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        val raw = try { cm.primaryClip?.getItemAt(0)?.text?.toString() } catch (e: Throwable) { null }
        if (Onboarding.cleanKey(raw) == null) { problem(t("There's no key on your clipboard yet. Copy it from the page, then press Paste.", "ما في مفتاح بالحافظة. انسخه من الصفحة وبعدين اضغط لصق.")); return }
        connect(raw!!)
    }

    private fun problem(s: String) { status?.setTextColor(Night.hot); status?.text = s }

    private fun connect(raw: String) {
        val ollama = Providers.all[keyProvider].name.startsWith("Ollama")
        val key = Onboarding.cleanKey(raw)
        if (key == null && !ollama) { problem(t("Copy the key from the page, then press Paste.", "انسخ المفتاح من الصفحة وبعدين اضغط لصق.")); return }
        if (key != null) prefs.putKey(keyProvider, key)
        prefs.putI("provider", keyProvider)
        prefs.putB("noAI", false)
        status?.setTextColor(Night.cyan); status?.text = t("Connecting...", "أتصل...")
        val b = Brain(this, prefs)
        b.ask("Say hi in five words.", true, remember = false) { r, e ->
            if (isDestroyed) return@ask
            if (r != null) { connected = true; status?.setTextColor(Night.cyan); status?.text = "✔ " + t("Connected. ", "اتصلت. ") + r.take(80); say(t("I'm in. Now make me yours.", "دخلت. الحين سوّيني على ذوقك.")) }
            else { connected = false; problem(t("That didn't connect: ", "ما اتصل: ") + (e ?: "")) }
        }
    }

    // ---- make me yours ----

    private fun me() {
        say(if (choice == Onboarding.LOCAL && dlPercent in 0..100) Onboarding.whileLine(L.ar) else Onboarding.meLine(L.ar))
        if (choice == Onboarding.LOCAL) localDownload()
        caption(t("All of it changes any time in the app.", "كل شي يتغير بأي وقت من التطبيق."))
        content.addView(tag("// CALL YOU").apply { setPadding(0, dp(8), 0, 0) })
        entry(t("Your name", "اسمك"), prefs.getS("nick", ""), false, 24) { prefs.putS("nick", it.trim().take(30)) }
        content.addView(tag("// VIBE").apply { setPadding(0, dp(10), 0, 0) })
        val vi = Onboarding.vibeOf(prefs.getI("replyLen", 1))
        val vrow = LinearLayout(this); vrow.orientation = LinearLayout.HORIZONTAL
        for (i in Onboarding.vibes.indices) {
            vrow.addView(button(if (L.ar) Onboarding.vibesAr[i] else Onboarding.vibes[i], i == vi) { prefs.putI("replyLen", i); show() },
                LinearLayout.LayoutParams(0, -2, 1f).apply { setMargins(dp(3), dp(4), dp(3), dp(4)) })
        }
        content.addView(vrow)
        caption(if (L.ar) Onboarding.vibeNotesAr[vi] else Onboarding.vibeNotes[vi], 13f)
        content.addView(tag("// LOOK").apply { setPadding(0, dp(8), 0, 0) })
        val now = Onboarding.lookOf(Recolor.slots.map { prefs.getS("col_$it", "") })
        val lrow = LinearLayout(this); lrow.orientation = LinearLayout.HORIZONTAL
        for ((i, lk) in Onboarding.looks.withIndex()) {
            val c = LinearLayout(this); c.orientation = LinearLayout.VERTICAL; c.gravity = Gravity.CENTER; c.setPadding(dp(2), dp(8), dp(2), dp(8))
            c.background = hud(resources.displayMetrics.density, if (now == i) Night.rose else Night.alpha(Night.cyan, 90), 6f, false, if (now == i) Night.alpha(Night.rose, 60) else Night.alpha(Night.field, 238), Night.alpha(Night.ground, 232))
            val sw = LinearLayout(this); sw.orientation = LinearLayout.HORIZONTAL
            val cols = lk.colours ?: listOf("#FF2A6D", "#00E5FF", "#FFD54A", "#FFFFFF", "#3A1B3F")
            for (cc in cols.take(3)) { val v = View(this); v.setBackgroundColor(try { Color.parseColor(cc.ifEmpty { "#444444" }) } catch (e: Exception) { Color.GRAY }); sw.addView(v, LinearLayout.LayoutParams(dp(11), dp(22))) }
            c.addView(sw)
            val nm = TextView(this); nm.text = if (L.ar) lk.nameAr else lk.name; nm.typeface = tfBody; nm.textSize = 10.5f; nm.setTextColor(Night.white); nm.gravity = Gravity.CENTER; nm.setPadding(0, dp(4), 0, 0); nm.maxLines = 1
            c.addView(nm)
            c.setOnClickListener {
                for ((s, slot) in Recolor.slots.withIndex()) prefs.putS("col_$slot", lk.colours?.getOrElse(s) { "" } ?: "")
                SpriteBank.clear(); sprite.invalidate(); show()
            }
            lrow.addView(c, LinearLayout.LayoutParams(0, -2, 1f).apply { setMargins(dp(2), dp(4), dp(2), dp(4)) })
        }
        content.addView(lrow)
        caption(t("More looks and outfits in the Mods tab later.", "ملابس وأشكال أكثر بتبويب المودات بعدين."), 12.5f)
    }

    private fun localDownload() {
        val m = LocalLlm.recommended(this)
        val s = caption("", 14f, Night.amber); status = s
        fun paint() {
            s.text = when {
                dlError != null -> "✖ " + t("Download failed: ", "فشل التنزيل: ") + dlError
                dlPercent == 101 -> "✔ " + t("My brain is in. I'll work offline.", "عقلي دخل. أشتغل بدون نت.")
                dlPercent >= 0 -> t("Downloading my brain... $dlPercent%", "أنزّل عقلي... $dlPercent٪")
                else -> ""
            }
        }
        DlState.unlisten(dlL); DlState.listen(dlL)
        if (DlState.busy) { dlPercent = DlState.percent; dlError = null }
        else if (DlState.phase == "done" && prefs.getS("localModel", "").isNotBlank()) dlPercent = 101
        if (dlPercent == -1 && dlError == null) {
            dlPercent = 0; paint()
            // runs in a background service: it keeps going if you leave, and continues from where it stopped after a cut
            ModelDl.begin(this, m.file, m.url, m.sizeMb) { dlPercent = -1; paint() }
        } else paint()
        if (dlError != null) addButton(t("TRY THE DOWNLOAD AGAIN", "جرّب التنزيل مرة ثانية")) { dlError = null; show() }
    }

    // ---- voice ----

    private fun hasMic() = checkSelfPermission(Manifest.permission.RECORD_AUDIO) == android.content.pm.PackageManager.PERMISSION_GRANTED

    private fun voice() {
        say(Onboarding.voiceLine(L.ar))
        val on = prefs.getB("voice", true)
        tile(t("MY FREE VOICE", "صوتي المجاني"), t("Runs on your phone. No key, no credits.", "يشتغل على جوالك. بدون مفتاح وبدون رصيد."), null, on) { prefs.putB("voice", true); show() }
        tile(t("TEXT ONLY", "نص بس"), t("I type my replies and stay quiet.", "أكتب ردودي وأسكت."), null, !on) { prefs.putB("voice", false); show() }
        val sp = prefs.getI("ttsPitch", 100)
        val cur = Onboarding.styles.indexOfFirst { it.pitch == sp }
        val srow = LinearLayout(this); srow.orientation = LinearLayout.HORIZONTAL
        for ((i, st) in Onboarding.styles.withIndex())
            srow.addView(button(if (L.ar) st.nameAr else st.name, cur == i && on) { prefs.putB("voice", true); prefs.putI("ttsSpeed", st.speed); prefs.putI("ttsPitch", st.pitch); show() },
                LinearLayout.LayoutParams(0, -2, 1f).apply { setMargins(dp(3), dp(6), dp(3), dp(6)) })
        content.addView(srow)
        addButton(t("HEAR ME", "اسمعني")) { hearMe() }
        caption(t("More voices (Kokoro, Arabic, ElevenLabs...) are in the Voice tab.", "أصوات أكثر (Kokoro والعربي وElevenLabs...) بتبويب الصوت."), 12.5f)
        content.addView(tag("// YOUR MIC").apply { setPadding(0, dp(10), 0, 0) })
        val st = caption(if (hasMic()) "✔ " + t("Mic allowed.", "المايك مسموح.") else t("To hear you I need the microphone (and notifications, for reminders).", "عشان أسمعك أحتاج المايك (والإشعارات للتذكيرات)."), 14f, if (hasMic()) Night.cyan else Night.faint)
        if (!hasMic()) addButton(t("ALLOW THE MIC", "اسمح بالمايك")) {
            val perms = arrayListOf(Manifest.permission.RECORD_AUDIO)
            if (Build.VERSION.SDK_INT >= 33) perms.add(Manifest.permission.POST_NOTIFICATIONS)
            requestPermissions(perms.toTypedArray(), 1)
        }
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (step == Onboarding.VOICE) show()
    }

    private fun hearMe() {
        val line = if (L.ar) "هلا، أنا كابري. تسمعني؟" else "Hey, I'm Capri. Can you hear me?"
        try { tts?.shutdown() } catch (e: Throwable) { Swallow.note(e) }
        tts = android.speech.tts.TextToSpeech(this) { st ->
            if (st == android.speech.tts.TextToSpeech.SUCCESS) {
                try {
                    tts?.language = L.locale(prefs)
                    tts?.setSpeechRate(prefs.getI("ttsSpeed", 100) / 100f); tts?.setPitch(prefs.getI("ttsPitch", 100) / 100f)
                    tts?.speak(line, android.speech.tts.TextToSpeech.QUEUE_FLUSH, null, "fr")
                } catch (e: Throwable) { Swallow.note(e) }
            }
        }
        sprite.emote("note")
    }

    // ---- screen access ----

    private fun access() {
        say(Onboarding.accessLine(L.ar))
        val over = Settings.canDrawOverlays(this)
        tile(t("SIT ON MY SCREEN", "اقعد على شاشتي"), if (over) t("✔ Allowed. I can float over your apps.", "✔ مسموح. أقدر أطفو فوق تطبيقاتك.") else t("Allow \"display over other apps\" so I can appear.", "اسمح بـ «الظهور فوق التطبيقات» عشان أطلع."), if (over) null else t("needed", "مطلوب"), over) {
            if (!over) startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName")))
        }
        val pm = getSystemService(Context.POWER_SERVICE) as android.os.PowerManager
        val bat = pm.isIgnoringBatteryOptimizations(packageName)
        tile(t("STAY AWAKE", "خليني صاحية"), if (bat) t("✔ Allowed. Android won't put me to sleep.", "✔ مسموح. أندرويد ما يطفيني.") else t("Stops Android from putting me to sleep in the background (optional).", "يمنع أندرويد من تنويمي بالخلفية (اختياري)."), if (bat) null else t("optional", "اختياري"), bat) {
            if (!bat) try { startActivity(Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, Uri.parse("package:$packageName"))) } catch (e: Throwable) { startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)) }
        }
        val hands = CapriAccess.instance != null
        tile(t("MY HANDS", "يديني"), if (hands) t("✔ On. I can tap, type and scroll for you.", "✔ شغّالة. أضغط وأكتب وأنزل عنك.") else t("Accessibility lets me tap, type and scroll for you. Your call (optional).", "صلاحية الوصول تخليني أضغط وأكتب وأنزل عنك. قرارك (اختياري)."), if (hands) null else t("optional", "اختياري"), hands) {
            if (!hands) startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
        }
        caption(t("Come back here after each one. You can skip any of them.", "ارجع هنا بعد كل واحد. تقدر تتخطى أي وحدة."), 12.5f)
    }

    // ---- extras ----

    private fun extras() {
        say(Onboarding.extrasLine(L.ar))
        caption(t("These start off. Each costs a little or uses your mic.", "هذي تبدأ مطفية. كل وحدة تكلف شوي أو تستخدم المايك."))
        fun sw(name: String, note: String, on: Boolean, set: (Boolean) -> Unit) {
            tile(name, note, if (on) t("ON", "شغّال") else t("OFF", "مطفي"), on) { set(!on); show() }
        }
        sw(t("Watch my screen", "راقبي شاشتي"), t("I glance at your screen and comment. Costs a little on a paid brain.", "أطالع شاشتك وأعلّق. تكلف شوي على عقل مدفوع."), prefs.getB("watch", false)) { prefs.putB("watch", it) }
        sw(t("Comment on my games", "علّقي على ألعابي"), t("I talk about your game as you play. Costs a little on a paid brain.", "أعلّق على لعبتك وانت تلعب. تكلف شوي على عقل مدفوع."), prefs.getI("gameTalk", 1) == 2) { prefs.putI("gameTalk", if (it) 2 else 1) }
        sw(t("Listen for Capri", "اسمعي كلمة كابري"), t("Say \"Capri\" and then what you want. Uses the microphone and some battery while the screen is on.", "قل «كابري» وبعدها اللي تبيه. يستخدم المايك وشوي بطارية والشاشة شغالة."), prefs.getB("wakeWord", false)) { prefs.putB("wakeWord", it) }
        caption(t("Open the app any time for everything else.", "افتح التطبيق بأي وقت لباقي الإعدادات."), 13f, Night.white)
    }

    // ---- first job ----

    private fun job() {
        val ready = try { Brain(this, prefs).anyReady() } catch (e: Throwable) { false }
        say(if (ready) Onboarding.jobLine(L.ar) else Onboarding.jobWaitLine(L.ar))
        caption(if (ready) t("Pick one, or tell me your own. I do it the moment you press Do it.", "اختار واحدة، أو قل لي مهمتك. أسويها لحظة ما تضغط نفّذ.") else t("Pick one now. I'll do it the second my brain's in.", "اختار الحين. أسويها لحظة ما يدخل عقلي."))
        for ((i, j) in Onboarding.jobs(java.util.Calendar.getInstance().get(java.util.Calendar.HOUR_OF_DAY)).withIndex())
            tile((if (L.ar) j.labelAr else j.label).uppercase(), "“" + j.said + "”", null, jobPicked == i && jobOwn.isEmpty()) { jobPicked = i; jobOwn = ""; show() }
        entry(t("Or tell me your own", "أو قل لي مهمتك"), jobOwn, false, 500) { jobOwn = it }
    }
}
