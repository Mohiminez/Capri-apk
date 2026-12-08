package app.capri.mobile

/**
 * Long chats without paying for them twice. Instead of dropping everything older than the window, the old part becomes a short
 * digest (what you told her, what she answered in one line) that rides in her instructions, and the window itself is cut by size,
 * not only by count, so one huge pasted message cannot push everything else out. No extra model call, no cost. Pure and tested.
 */
object ContextWindow {
    /** role is "user" or "assistant". */
    class M(val role: String, val text: String)

    class Split(val recent: List<M>, val older: List<M>)

    /** Newest messages that fit both limits. Always keeps at least the last one (cut down if it alone is too big). */
    fun split(all: List<M>, maxMsgs: Int, maxChars: Int): Split {
        var chars = 0
        var n = 0
        for (m in all.asReversed()) {
            if (n >= maxMsgs) break
            if (n > 0 && chars + m.text.length > maxChars) break
            chars += m.text.length; n++
        }
        val cut = all.size - n
        val recent = all.drop(cut).let { r -> if (r.size == 1 && r[0].text.length > maxChars) listOf(M(r[0].role, r[0].text.take(maxChars))) else r }
        return Split(recent, all.take(cut))
    }

    private val personal = Regex("(?i)\\b(my name|i am|i'm|i live|i work|i like|i love|i hate|call me|remember|my \\w+ is)\\b|اسمي|انا |أنا |عندي|اسكن|أسكن|اشتغل|أشتغل|احب|أحب|ما احب|تذكر|لا تنسى|ناديني")

    private fun firstSentence(t: String, max: Int): String {
        val s = t.replace(Regex("\\[\\[.*?]]"), "").replace('\n', ' ').trim()
        val end = s.indexOfFirst { it == '.' || it == '!' || it == '?' || it == '؟' || it == '。' }
        val one = if (end in 8..max) s.substring(0, end + 1) else s
        return if (one.length > max) one.take(max).trimEnd() + "…" else one
    }

    /** A compact recap of the older messages, newest kept when it has to be cut. Empty when there is nothing older. */
    fun digest(older: List<M>, maxChars: Int = 900): String {
        if (older.isEmpty()) return ""
        val lines = ArrayList<String>()
        var i = 0
        while (i < older.size) {
            val m = older[i]
            if (m.role == "user") {
                val keep = personal.containsMatchIn(m.text)
                val reply = older.getOrNull(i + 1)?.takeIf { it.role == "assistant" }
                val u = firstSentence(m.text, if (keep) 160 else 70)
                val a = reply?.let { firstSentence(it.text, 70) }
                lines.add(if (a != null) "- they: $u | you: $a" else "- they: $u")
                if (reply != null) i++
            } else lines.add("- you: " + firstSentence(m.text, 70))
            i++
        }
        val out = ArrayList<String>(); var len = 0
        for (l in lines.asReversed()) { if (len + l.length + 1 > maxChars) break; out.add(l); len += l.length + 1 }
        if (out.isEmpty()) return ""
        return "Earlier in this chat (short recap, oldest first):\n" + out.asReversed().joinToString("\n")
    }
}
