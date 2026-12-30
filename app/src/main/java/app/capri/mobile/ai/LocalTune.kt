package app.capri.mobile

/**
 * The thinking behind the on-phone model, kept pure so it is tested: which model suits a phone, how to fit a conversation into a small context,
 * how to clean what a small model says, how to resume a download, and how to explain failures in plain words.
 */
object LocalTune {
    // ---------- which model ----------
    class Pick(val minRamMb: Int, val balanced: Boolean)

    /** The best model that suits [totalMb] of phone memory: [models] are given strongest first, each with the least memory it is comfortable on. */
    fun recommend(totalMb: Int, minRam: List<Int>, balanced: List<Boolean>): Int {
        val ok = minRam.indices.filter { minRam[it] <= totalMb }
        if (ok.isEmpty()) return minRam.indices.lastOrNull() ?: 0
        return ok.firstOrNull { balanced[it] } ?: ok.first()
    }

    // ---------- sampling and context ----------
    /** (topK, topP, temperature) for a model file name: Gemma likes to be warmer, the small Qwen models need to be kept calm or they ramble. */
    fun sampler(file: String): Triple<Int, Double, Double> {
        val f = file.lowercase()
        return when { f.contains("gemma") -> Triple(64, 0.95, 0.8); f.contains("0.6b") -> Triple(20, 0.8, 0.5); else -> Triple(30, 0.9, 0.65) }
    }

    /** How many tokens of conversation the runtime is set up for (the Qwen files are built for 4096, Gemma 4 comfortably takes more). */
    fun ctxTokens(file: String): Int = if (file.lowercase().contains("gemma")) 8192 else 4096

    fun tokens(s: String): Int {
        if (s.isEmpty()) return 0
        val arabic = s.count { it in '؀'..'ۿ' }
        val per = if (arabic * 3 > s.length) 2.0 else 3.4        // Arabic and other non-Latin text costs far more tokens per character
        return (s.length / per).toInt() + 1
    }

    class Fitted(val system: String, val turns: List<Pair<String, String>>, val user: String, val dropped: Int, val cut: Boolean)

    /** Makes sure instructions + history + the new message leave room for an answer; the oldest turns go first, then the middle of the instructions, last the new message. */
    fun fit(system: String, turns: List<Pair<String, String>>, user: String, ctx: Int, reply: Int = 450): Fitted {
        val budget = (ctx - reply).coerceAtLeast(600)
        var t = turns
        var dropped = 0
        fun total() = tokens(system) + t.sumOf { tokens(it.second) + 4 } + tokens(user) + 8
        var cut = false
        while (t.isNotEmpty() && total() > budget) { t = t.drop(1); dropped++; while (t.isNotEmpty() && t.first().first != "user") { t = t.drop(1); dropped++ } }
        var sys = system
        var usr = user
        if (total() > budget) {
            val maxUser = (budget * 0.4).toInt()
            if (tokens(usr) > maxUser) { usr = usr.take((maxUser * 2.6).toInt()); cut = true }
            val allowTok = budget - tokens(usr) - 30
            if (tokens(sys) > allowTok) {
                val chars = (allowTok * 2.6).toInt().coerceAtLeast(300)
                val head = (chars * 0.65).toInt(); val tail = chars - head
                sys = sys.take(head).trimEnd() + "\n" + sys.takeLast(tail).trimStart()
                cut = true
            }
        }
        return Fitted(sys, t, usr, dropped, cut)
    }

    private fun norm(s: String) = s.replace(Regex("\\[\\[.*?]]"), "").replace(Regex("\\s+"), " ").trim().lowercase()
    private fun same(a: Pair<String, String>, b: Pair<String, String>): Boolean {
        if (a.first != b.first) return false
        val x = norm(a.second); val y = norm(b.second)
        if (x == y) return true
        val n = minOf(24, x.length, y.length)
        return n >= 3 && x.take(n) == y.take(n)
    }

    /** Is the conversation the model already holds the same one the app is continuing? Then it keeps its warmed-up memory and only reads the new message. */
    fun continues(held: List<Pair<String, String>>, turns: List<Pair<String, String>>): Boolean {
        if (turns.isEmpty() || held.size < turns.size) return false
        val tail = held.takeLast(turns.size)
        return tail.indices.all { same(tail[it], turns[it]) }
    }

    // ---------- cleaning what a small model says ----------
    private val specials = Regex("<\\|im_end\\|>|<\\|im_start\\|>|<\\|endoftext\\|>|<end_of_turn>|<start_of_turn>|<eos>|<bos>|<\\|assistant\\|>|<\\|end\\|>|<turn\\|>|<\\|turn>(?:model|user)?")

    fun clean(raw: String): String {
        var s = raw
        s = s.replace(Regex("(?s)<think>.*?</think>"), "")
        if (s.contains("</think>")) s = s.substringAfter("</think>")
        if (s.trimStart().startsWith("<think>")) s = ""              // it started thinking and never finished: nothing usable
        s = specials.replace(s, "")
        s = s.replace(Regex("^\\s*(?:assistant|model|capri)\\s*[:\\n]\\s*", RegexOption.IGNORE_CASE), "")
        s = s.replace(Regex("\\*{1,2}([^*\\n]+)\\*{1,2}"), "\$1")      // she must not stage actions with asterisks
        s = collapseLoops(s.trim())
        return s.trim()
    }

    /** Small models sometimes loop ("Heh. Heh. Heh. Heh."): keep a sentence once it has repeated, and stop a runaway at a sensible length. */
    fun collapseLoops(s: String): String {
        val parts = s.split(Regex("(?<=[.!?؟۔])\\s+"))
        if (parts.size < 3) return capLength(s)
        val out = ArrayList<String>()
        val seen = HashMap<String, Int>()
        for (p in parts) {
            val k = p.trim().lowercase()
            val n = (seen[k] ?: 0) + 1; seen[k] = n
            if (n <= 1 || k.length < 4 && n <= 2) out.add(p)
        }
        return capLength(out.joinToString(" "))
    }

    private fun capLength(s: String, max: Int = 1400): String {
        if (s.length <= max) return s
        val cut = s.take(max)
        val end = maxOf(cut.lastIndexOf('.'), cut.lastIndexOf('!'), cut.lastIndexOf('?'), cut.lastIndexOf('؟'))
        return if (end > max / 2) cut.take(end + 1) else cut
    }

    // ---------- downloads that can be resumed ----------
    fun rangeHeader(have: Long): String? = if (have > 0) "bytes=$have-" else null

    /** The whole file size from a Content-Range header ("bytes 100-999/1000"); -1 when it isn't there. */
    fun contentRangeTotal(h: String?): Long = Regex("/(\\d+)\\s*$").find(h?.trim() ?: "")?.groupValues?.get(1)?.toLongOrNull() ?: -1L

    /** Storage needed before a download starts: what is still missing plus 300 MB of breathing room. */
    fun spaceNeededBytes(total: Long, have: Long): Long = (total - have).coerceAtLeast(0) + 300_000_000L

    // ---------- keeping the model in memory ----------
    /** Milliseconds the model stays loaded after the last message. Level 0 = 2 min, 1 = 10 min, 2 = 30 min, 3 = until she is switched off. */
    fun keepMs(level: Int): Long = when (level) { 1 -> 600_000L; 2 -> 1_800_000L; 3 -> Long.MAX_VALUE / 4; else -> 120_000L }
    fun defaultKeep(totalMb: Int): Int = if (totalMb >= 6000) 1 else 0

    /** Is there enough free memory to load a model file of [modelMb]? Weights are mapped, not copied, so a bit under the full size is enough. */
    fun memoryOk(availMb: Int, modelMb: Int): Boolean = availMb >= (modelMb * 0.6).toInt()

    // ---------- explaining failures ----------
    fun friendly(raw: String?, ar: Boolean): String {
        val m = (raw ?: "").lowercase()
        fun t(en: String, a: String) = if (ar) a else en
        return when {
            m.startsWith("no offline model") -> raw ?: ""
            m.contains("not enough free memory") -> raw ?: ""
            m.contains("memory") || m.contains("alloc") || m.contains("mmap") || m.contains("oom") || m.contains("bad_alloc") ->
                t("The phone ran out of memory loading the model. Close other apps, or pick a smaller model in the Capri app (ON THIS PHONE).", "الجوال خلصت ذاكرته وهو يحمّل الموديل. سكّر التطبيقات الثانية أو اختر موديل أصغر من تطبيق كابري (على الجوال).")
            m.contains("opencl") || m.contains("gpu") || m.contains("delegate") ->
                t("The GPU didn't work for this model, so I switched it off. Try again, she'll use the processor.", "معالج الرسوم ما اشتغل مع هالموديل فطفيته. جرّب مرة ثانية وبتستخدم المعالج العادي.")
            m.contains("magic") || m.contains("corrupt") || m.contains("invalid") || m.contains("parse") || m.contains("deserial") || m.contains("not a valid") || m.contains("failed to open") ->
                t("The model file looks damaged or incomplete. Delete it in the Capri app and download it again.", "ملف الموديل شكله تالف أو ناقص. امسحه من تطبيق كابري ونزّله من جديد.")
            m.contains("version") || m.contains("unsupported") || m.contains("not supported") || m.contains("min_runtime") ->
                t("This model file needs a newer version of the on-phone engine than this app has. Pick another model.", "ملف هالموديل يحتاج نسخة أحدث من المحرك مما بالتطبيق. اختر موديل ثاني.")
            else -> t("The on-phone model failed: ", "الموديل على الجوال فشل: ") + (raw ?: "unknown").take(140)
        }
    }

    /** A graphics-chip crash kills the whole process, so the app writes "trying GPU" first and clears it after a good answer. Still set at the next start = it crashed: use the processor. */
    fun useGpu(want: Boolean, triedAndNeverFinished: Boolean): Boolean = want && !triedAndNeverFinished

    // ---------- who can run it at all ----------
    enum class Fit { GOOD, TIGHT, NO }
    class Capability(val fit: Fit, val en: String, val ar: String)

    /** Can this phone run an on-phone model? Needs a 64-bit ARM processor and enough memory; says why in plain words when not. */
    fun capability(totalMb: Int, abis: List<String>, sdk: Int): Capability = when {
        abis.none { it == "arm64-v8a" } -> Capability(Fit.NO, "This phone's processor type isn't supported by the on-phone engine (it needs a 64-bit ARM chip). Use an online brain instead; there are free ones.", "نوع معالج هالجوال ما يدعمه محرك الموديلات (يحتاج معالج ARM بـ٦٤ بت). استخدم عقل أونلاين بداله، وفيه مجاني.")
        sdk < 26 -> Capability(Fit.NO, "This Android version is too old for the on-phone engine. Use an online brain instead.", "إصدار أندرويد قديم على المحرك. استخدم عقل أونلاين بداله.")
        totalMb < 2500 -> Capability(Fit.NO, "This phone has only about $totalMb MB of memory, too little for an on-phone model. Use an online brain instead; there are free ones.", "هالجوال ذاكرته حوالي $totalMb ميجا بس، قليلة على موديل محلي. استخدم عقل أونلاين بداله، وفيه مجاني.")
        totalMb < 3500 -> Capability(Fit.TIGHT, "Memory is tight on this phone: only the smallest model will run, and only for short chats.", "الذاكرة ضيقة بهالجوال: بس أصغر موديل يشتغل، ولدردشة قصيرة.")
        else -> Capability(Fit.GOOD, "", "")
    }

    // ---------- downloads you can trust ----------
    /** Hugging Face sends the SHA-256 of a big file in the x-linked-etag header, in quotes. null when it isn't one. */
    fun parseEtag(h: String?): String? {
        val s = h?.trim()?.removePrefix("W/")?.trim('"')?.lowercase() ?: return null
        return if (Regex("[0-9a-f]{64}").matches(s)) s else null
    }

    /** The same file path on a mirror, for when huggingface.co is blocked or unreachable; null for any other host. */
    fun mirror(url: String): String? = if (Regex("^https://huggingface\\.co/").containsMatchIn(url)) url.replaceFirst("https://huggingface.co/", "https://hf-mirror.com/") else null

    /** Which address to use for attempt number [attempt] (1-based): the first two on the original host, then the mirror if there is one. */
    fun addressFor(url: String, attempt: Int): String = if (attempt >= 3) (mirror(url) ?: url) else url

    /** The phone is hot enough that the system asks apps to back off (Android's thermal status 4 = severe or worse). */
    fun tooHot(thermalStatus: Int): Boolean = thermalStatus >= 4

    // ---------- small models and tags ----------
    private val known = listOf("open", "url", "music", "media", "timer", "alarm", "remind", "flash", "volume", "nav", "search", "web", "weather", "look", "do", "remember", "translate")
    private val names = known.joinToString("|")

    /** Small models often write the action tags slightly wrong ([open:X], [[open: X]], {{open:X}}, a missing bracket, a cut-off tag): put them right so the action still happens. */
    fun repairTags(raw: String): String {
        var s = raw.replace("\uFF3B\uFF3B", "[[").replace("\uFF3D\uFF3D", "]]").replace("\u3010\u3010", "[[").replace("\u3011\u3011", "]]")
        s = Regex("\\{\\{\\s*($names)\\s*:(.*?)\\}\\}", RegexOption.IGNORE_CASE).replace(s) { "[[" + it.groupValues[1].lowercase() + ":" + it.groupValues[2].trim() + "]]" }
        s = Regex("\\[\\[\\s*($names)\\s*:\\s*([^\\[\\]\\n]*?)\\s*]]", RegexOption.IGNORE_CASE).replace(s) { "[[" + it.groupValues[1].lowercase() + ":" + it.groupValues[2] + "]]" }
        s = Regex("(?<!\\[)\\[($names):([^\\[\\]\\n]{1,120})](?!])", RegexOption.IGNORE_CASE).replace(s) { "[[" + it.groupValues[1].lowercase() + ":" + it.groupValues[2].trim() + "]]" }
        s = Regex("\\[\\[($names):([^\\[\\]\\n]{1,120})](?!])", RegexOption.IGNORE_CASE).replace(s) { "[[" + it.groupValues[1].lowercase() + ":" + it.groupValues[2].trim() + "]]" }
        s = Regex("\\[\\[($names):[^\\[\\]\\n]*$", RegexOption.IGNORE_CASE).replace(s, "")        // a tag cut off at the very end: drop it, never half-run it
        // the same tag twice is one tag
        val seen = HashSet<String>()
        s = Regex("\\[\\[[a-z]+:[^\\]]*]]").replace(s) { if (seen.add(it.value.lowercase())) it.value else "" }
        return s.replace(Regex("[ \\t]{2,}"), " ").trim()
    }

    /** Of the models on the phone, which one to run now: the preferred one if it fits in the free memory, else the biggest one that does, else the preferred one (so the real reason is shown). */
    fun pickFitting(availMb: Int, preferred: String, installed: Map<String, Int>): String {
        val want = installed[preferred]
        if (want != null && memoryOk(availMb, want)) return preferred
        val smaller = installed.filter { (n, mb) -> n != preferred && memoryOk(availMb, mb) && (want == null || mb < want) }.maxByOrNull { it.value }
        return smaller?.key ?: preferred
    }

    /** Should the model be dropped from memory for this ComponentCallbacks2 trim level? Running-low (10), critical (15), or the process being a candidate to be killed (60+). */
    fun shouldUnload(level: Int): Boolean = level == 10 || level == 15 || level >= 60

    // ---------- a quick quality check ----------
    class Case(val en: String, val ar: String, val tag: String?)
    val cases = listOf(
        Case("Open YouTube", "افتح يوتيوب", "open"),
        Case("Set a timer for 5 minutes", "حط مؤقت لخمس دقايق", "timer"),
        Case("Remind me in one hour to call mom", "ذكرني بعد ساعة اتصل بأمي", "remind"),
        Case("Hi! Who are you?", "هلا! منو انتي؟", null)
    )

    /** Did the reply do what the question needed? A tag when an action was asked, no tag in plain chat, the right language, and not an essay. */
    fun score(c: Case, reply: String, ar: Boolean): Pair<Boolean, String> {
        val r = repairTags(clean(reply))
        if (r.isBlank()) return false to (if (ar) "رد فاضي" else "empty reply")
        val has = Regex("\\[\\[([a-z]+):").findAll(r).map { it.groupValues[1] }.toList()
        if (c.tag != null && c.tag !in has) return false to (if (ar) "ما حطت الأمر [[${c.tag}]]" else "no [[${c.tag}]] action")
        if (c.tag == null && has.isNotEmpty()) return false to (if (ar) "حطت أمر بدون طلب" else "an action nobody asked for")
        val words = r.replace(Regex("\\[\\[.*?]]"), "").trim()
        if (words.length > 320) return false to (if (ar) "رد طويل مرة" else "far too long")
        if (ar && words.isNotEmpty() && words.count { it in '\u0600'..'\u06FF' } * 3 < words.count { it.isLetter() }) return false to "ردت بلغة غير العربية"
        return true to ""
    }

    /** Shown when the phone says the process should free memory: the engine's own request. */
    fun trimNote(level: Int): String = "trim $level"
}
