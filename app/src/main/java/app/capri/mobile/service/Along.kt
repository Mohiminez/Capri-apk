package app.capri.mobile

/**
 * "Watch this with me", ported from capri-desktop's WatchAlong: she follows what is on your screen (a video, a stream, a match) and reacts now and then
 * in one short line, remembering what she has already said so she does not repeat herself. Pure rules here; the loop lives in CapriService.
 */
object Along {
    const val MAX_MINUTES = 90        // like the desktop's EndSeconds idea: it does not run forever
    const val LOOK_SECONDS = 15       // how often she looks
    const val GAP_SECONDS = 30        // least time between two of her comments
    const val KEEP = 8                // comments she remembers
    const val MAX_LINE = 180
    const val MAX_SCENE = 200
    const val QUIET_AFTER_YOU_MS = 10_000L   // after you type or talk she keeps quiet (CapriCore uses the same ten seconds)
    const val SCENE_FRESH_MS = 60_000L
    const val SCENE_DROP_MS = 90_000L
    const val SAME_PERCENT = 4               // a picture that changed less than this is the same: no model call

    private val start = Regex("^(?:capri[, ]+)?(?:please )?(?:watch (?:this |the |that )?(?:video |stream |movie |match |game |show )?(?:along )?with me|watch along|watch along with me|let s watch (?:this )?together|watch this together)$|^(?:شاهد|شاهدي|شوف|شوفي|تفرج|تفرجي|تابع|تابعي)(?: هذا| هاي| هالفيديو)? معي$|^(?:خلنا|يلا) (?:نشوف|نتفرج|نشاهد) (?:هذا |هاي )?(?:سوا|مع بعض)$")
    private val stop = Regex("^(?:stop|end|quit|cancel) (?:watching (?:along|with me)|the watch along|watch along)$|^(?:that s enough watching|no more watching along)$|^(?:وقف|وقفي|بس|كافي|انهي) (?:المشاهده|المشاهدة|التفرج|المتابعه|المتابعة)(?: معي)?$")

    private fun norm(s: String) = s.trim().lowercase().replace('’', ' ').replace("'", " ").replace(Regex("[?.!؟,،]"), "").replace(Regex("\\s+"), " ")

    /** true = start, false = stop, null = not about this. */
    fun parse(raw: String): Boolean? {
        val t = norm(raw)
        if (t.isEmpty() || t.length > 80) return null
        if (stop.matches(t)) return false
        if (start.matches(t)) return true
        return null
    }

    /** What she has said so far, newest last, so the model can avoid repeating. */
    class Memory(private val keep: Int = KEEP) {
        private val lines = ArrayList<String>()
        val size get() = lines.size
        fun add(line: String) { val l = line.trim().take(MAX_LINE); if (l.isEmpty()) return; lines.add(l); while (lines.size > keep) lines.removeAt(0) }
        fun clear() { lines.clear(); bad.clear() }
        private val bad = ArrayList<String>()
        /** A comment she should not make again (less of that). */
        fun dislike(line: String) { val l = line.trim().take(MAX_LINE); if (l.isNotEmpty() && l !in bad) { bad.add(l); while (bad.size > 5) bad.removeAt(0) } }
        fun dislikes() = bad.joinToString("\n") { "- $it" }
        fun last(): String = lines.lastOrNull() ?: ""
        fun text() = lines.joinToString("\n") { "- $it" }
    }

    fun prompt(said: String, screen: String, ar: Boolean, picture: Boolean, media: String = "", dislikes: String = ""): String {
        val saw = if (picture) "You can see a picture of their screen." else "What's on their screen:\n$screen"
        val before = if (said.isBlank()) "You haven't said anything yet." else "What you already said while watching (do not repeat it):\n$said"
        val playing = if (media.isBlank()) "" else "\nPlaying on their phone: $media"
        val less = if (dislikes.isBlank()) "" else "\nThey asked for less of this kind of comment, so skip these topics:\n$dislikes"
        return "(You are quietly watching something on their screen with them, like a friend on the couch. $saw$playing\n$before$less\n" +
            "Line 1: if something just happened that is worth a reaction (a joke, a twist, a big play, something surprising), one short, natural line, under 20 words, " + (if (ar) "in the user's Arabic dialect" else "in plain words") + "; otherwise exactly NOTHING. Never describe the whole screen and never read text out.\n" +
            "Line 2, always: SCENE: one short factual sentence of what is on screen right now (no opinions).)"
    }

    /** The factual scene line she adds under her comment, or null. It is kept in memory so an ordinary question can use it. */
    fun scene(reply: String?): String? {
        val l = (reply ?: "").lineSequence().map { it.trim() }.firstOrNull { it.uppercase().startsWith("SCENE:") } ?: return null
        val t = l.substring(6).trim().trim('"')
        return if (t.length < 3) null else t.take(MAX_SCENE)
    }

    /** The comment to say, or null when she had nothing to add. */
    fun comment(reply: String?): String? {
        val r = (reply ?: "").trim()
        if (r.isEmpty()) return null
        val first = r.lineSequence().first().trim().trim('"', '\'', '“', '”')
        if (first.uppercase().startsWith("NOTHING") || first.uppercase().startsWith("SCENE:") || first.length < 2) return null
        return first.take(MAX_LINE)
    }

    // ---- settings you can change (CapriCore: interval 15 to 300 s, a bounded session) ----
    fun lookSeconds(v: Int) = if (v <= 0) LOOK_SECONDS else v.coerceIn(10, 300)
    fun gapSeconds(v: Int) = if (v <= 0) GAP_SECONDS else v.coerceIn(10, 600)
    fun maxMinutes(v: Int) = if (v <= 0) MAX_MINUTES else v.coerceIn(5, 180)

    // ---- skip the model when nothing changed ----
    /** Average brightness difference of two small grids (e.g. 16x9), 0..100. Different sizes count as changed. */
    fun lumaDiff(a: IntArray, b: IntArray): Int {
        if (a.size != b.size || a.isEmpty()) return 100
        var sum = 0L; for (i in a.indices) sum += Math.abs(a[i] - b[i])
        return (sum * 100 / (a.size * 255L)).toInt()
    }
    fun pictureChanged(prev: IntArray?, cur: IntArray) = prev == null || lumaDiff(prev, cur) >= SAME_PERCENT

    /** A fingerprint of the screen text that ignores digits and spacing, so a clock ticking or a counter does not count as a change. */
    fun textSig(txt: String): Int = txt.filter { !it.isDigit() && !it.isWhitespace() }.hashCode()

    // ---- the scene she remembers, for ordinary questions ----
    /** 0 current, 1 may be out of date, 2 too old to use. */
    fun sceneState(ageMs: Long) = if (ageMs <= SCENE_FRESH_MS) 0 else if (ageMs <= SCENE_DROP_MS) 1 else 2

    /** What is added (unseen) to your next ordinary message while she is watching, or empty when there is nothing usable. */
    fun sceneContext(scene: String, ageMs: Long): String {
        if (scene.isBlank()) return ""
        return when (sceneState(ageMs)) {
            0 -> "\n(What is on their screen right now: $scene)"
            1 -> "\n(What was on their screen a moment ago, it may have changed: $scene)"
            else -> ""
        }
    }

    private val less = Regex("^(?:less of that|less like that|stop commenting on that|don t comment on that|no more of those|that s enough of that)$|^(?:قللي من هالنوع|بلا هالتعليقات|لا تعلقين على هذا|لا تعلقين على هالشي|قللي هالتعليقات)$")
    /** less of that, said while she watches. */
    fun parseLess(raw: String) = less.matches(norm(raw))

    fun quietAfterYou(nowMs: Long, engagedMs: Long) = nowMs - engagedMs < QUIET_AFTER_YOU_MS

    fun canSpeak(nowMs: Long, lastSpokeMs: Long, gapSec: Int = GAP_SECONDS) = nowMs - lastSpokeMs >= gapSec * 1000L
    fun expired(nowMs: Long, startedMs: Long, maxMin: Int = MAX_MINUTES) = nowMs - startedMs >= maxMin * 60_000L
}
