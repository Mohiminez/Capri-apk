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

// The BRAIN, OFFLINE and GAMES tabs
// Moved out of MainActivity.kt so each file stays a size a person can hold in their head; they are extensions of MainActivity.

internal fun MainActivity.buildOffline() {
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
    dlBar = HudBar(this).also { it.visibility = View.GONE; o.addView(it, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(8) }) }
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

internal fun MainActivity.buildBrain() {
    val cur = prefs.cur
    val tier = tierOf(cur)
    usageSection()
    val t0 = section(t("BRAIN", "العقل"))
    note(t0, t("Pick one. She can use more than one: any provider you add a key for becomes her backup.", "اختر واحد. تقدر تستخدم أكثر من مزوّد: أي مزوّد تضيف له مفتاح يصير احتياطي."))
    radios(t0, listOf(
        MainActivity.Opt(t("NORMAL", "عادي"), t("Free \u00B7 runs on this phone, no internet", "مجاني \u00B7 يشتغل على الجوال بدون إنترنت"), t("start here", "ابدأ من هنا")),
        MainActivity.Opt(t("HIGHER", "أعلى"), t("Free keys online: Gemini, Groq, NVIDIA...", "مفاتيح مجانية أونلاين: Gemini وGroq وNVIDIA...")),
        MainActivity.Opt(t("MAX", "الأقصى"), t("ChatGPT, Claude, Grok, Mistral...", "ChatGPT وClaude وGrok وMistral...")),
        MainActivity.Opt(t("OWN SERVER", "سيرفرك"), t("Ollama, LM Studio or any OpenAI-style address", "Ollama أو LM Studio أو أي عنوان بنمط OpenAI"))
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

    btn(test, t("RACE ALL MY BRAINS (find the fastest)", "سباق كل عقولي (اعرف الأسرع)"), false) {
        val b = Brain(this, prefs)
        val ids = b.onlineReady()
        if (ids.isEmpty()) { toast(t("No online brain is set up.", "ما عندك عقل أونلاين جاهز.")) } else {
            toast(t("Racing ${ids.size} brains...", "سباق ${ids.size} عقول..."))
            Thread {
                val res = java.util.Collections.synchronizedList(ArrayList<RaceResult>())
                val ts = ids.map { i -> Thread { res.add(b.probe(i)) }.also { it.start() } }
                ts.forEach { try { it.join(45_000) } catch (e: Exception) { Swallow.note(e) } }
                val msg = BrainRace.summary(res.toList(), L.ar)
                runOnUiThread { android.app.AlertDialog.Builder(this).setTitle(t("Brain race", "سباق العقول")).setMessage(msg + "\n\n" + t("The auto brain now knows who is fast.", "العقل التلقائي الحين يعرف مين السريع.")).setPositiveButton("OK", null).show() }
            }.start()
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

internal fun MainActivity.buildGames() {
    val play = section(t("PLAYING FOR YOU", "تلعب عنك"))
    note(play, t("Say \"play Fortnite for me\" (any installed game). She opens it, watches, thinks, and touches the screen with real multi-finger touches. Best at puzzles, runners, idle and turn-based games; slow at fast shooters. She never buys anything. Needs accessibility (HANDS tab) and a brain that can see images.", "قل \"العبلي فورت نايت\" (أي لعبة منزّلة). تفتحها وتراقب وتفكر وتلمس الشاشة بلمسات حقيقية بعدة أصابع. الأفضل بالألغاز والجري والنقر والألعاب بالدور؛ بطيئة بالتصويب السريع. وما تشتري شي أبداً. تحتاج صلاحية الوصول (تبويب اليدين) وعقل يشوف الصور."))
    slider(play, t("Minutes she plays before asking if you want more", "كم دقيقة تلعب قبل ما تسألك تكمل"), "gameMinutes", 5, 60, 20)
    toggle(play, t("Fast eyes: watch the game live through screen capture (asks Android once per game; frames stay in memory)", "عيون سريعة: تراقب اللعبة مباشرة عبر تصوير الشاشة (يسأل أندرويد مرة لكل لعبة؛ الصور بالذاكرة فقط)"), "fastEyes", true)
    toggle(play, t("Read the words on the game screen on the phone (needs Android 11 or newer; English menus)", "تقرأ الكلمات على شاشة اللعبة داخل الجوال (أندرويد 11 وفوق؛ قوائم إنجليزية)"), "gameOcr", true)
    toggle(play, t("Press obvious safe buttons herself (Continue, Play again, Skip, Ready...) without asking the model", "تضغط الأزرار الواضحة الآمنة بنفسها (Continue وPlay again وSkip وReady...) بدون ما تسأل النموذج"), "autoMenus", true)

    val ar = section(t("CHESS ARROW LOOK", "شكل سهم الشطرنج"), false)
    note(ar, t("How the best-move arrow is drawn on the board (like CapriCore's arrow settings). Applies to the next arrow.", "كيف ينرسم سهم أفضل نقلة على الرقعة (مثل إعدادات السهم بـ CapriCore). يتطبق على السهم الجاي."))
    body(ar, t("Route", "المسار"), 14f, muted)
    spin(ar, ArrowStyle.routes, prefs.getI("arrowRoute", 0)) { prefs.putI("arrowRoute", it) }
    body(ar, t("Line", "الخط"), 14f, muted)
    spin(ar, ArrowStyle.patterns, prefs.getI("arrowPattern", 0)) { prefs.putI("arrowPattern", it) }
    body(ar, t("Head", "الرأس"), 14f, muted)
    spin(ar, ArrowStyle.heads, prefs.getI("arrowHead", 0)) { prefs.putI("arrowHead", it) }
    body(ar, t("Colour", "اللون"), 14f, muted)
    spin(ar, ArrowStyle.colours.map { it.first }, ArrowStyle.colours.indexOfFirst { it.second == prefs.getS("arrowColor", "") }.coerceAtLeast(0)) { prefs.putS("arrowColor", ArrowStyle.colours[it].second) }
    slider(ar, t("Thickness (%)", "السماكة (%)"), "arrowThick", 50, 200, 100)
    toggle(ar, t("Glow", "توهج"), "arrowGlow", true)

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
        (getSystemService(android.content.Context.CLIPBOARD_SERVICE) as ClipboardManager).setPrimaryClip(ClipData.newPlainText("cmd", cmd))
        toast(t("Copied. Paste it in Termux (where Claude Code runs).", "انسخ. الصقه بـ Termux (مكان تشغيل كلود كود)."))
    }
    toggle(link, t("Accept it from my PC on the same Wi-Fi too (uses the token; traffic is not encrypted)", "اقبله من الكمبيوتر على نفس الواي فاي بعد (بالرمز؛ الاتصال غير مشفّر)"), "huskLan", false) {
        if (CapriService.running) startForegroundService(Intent(this, CapriService::class.java).setAction(CapriService.ACT_HUSK))
    }
}
