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
}
