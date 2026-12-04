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
        fun clear() = lines.clear()
        fun text() = lines.joinToString("\n") { "- $it" }
    }

    fun prompt(said: String, screen: String, ar: Boolean, picture: Boolean): String {
        val saw = if (picture) "You can see a picture of their screen." else "What's on their screen:\n$screen"
        val before = if (said.isBlank()) "You haven't said anything yet." else "What you already said while watching (do not repeat it):\n$said"
        return "(You are quietly watching something on their screen with them, like a friend on the couch. $saw\n$before\n" +
            "If something just happened that is worth a reaction (a joke, a twist, a big play, something surprising), reply with one short, natural line, under 20 words, " + (if (ar) "in the user's Arabic" else "in the user's language") + ". " +
            "If nothing new happened or you can't tell, reply with exactly NOTHING. Never describe the whole screen and never read text out.)"
    }

    /** The comment to say, or null when she had nothing to add. */
    fun comment(reply: String?): String? {
        val r = (reply ?: "").trim()
        if (r.isEmpty()) return null
        val first = r.lineSequence().first().trim().trim('"', '\'', '“', '”')
        if (first.uppercase().startsWith("NOTHING") || first.length < 2) return null
        return first.take(MAX_LINE)
    }

    fun canSpeak(nowMs: Long, lastSpokeMs: Long) = nowMs - lastSpokeMs >= GAP_SECONDS * 1000L
    fun expired(nowMs: Long, startedMs: Long) = nowMs - startedMs >= MAX_MINUTES * 60_000L
}
