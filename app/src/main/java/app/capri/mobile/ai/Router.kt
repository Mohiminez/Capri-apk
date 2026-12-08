package app.capri.mobile

// Which brain gets a message, and what to do with messages that could not be sent because the phone is offline.
object Router {
    // Short, simple chat goes to the fast brain (if you chose one). Anything with a picture, or longer, stays with the main brain.
    fun pick(text: String, main: Int, fast: Int, hasImage: Boolean): Int {
        if (fast < 0 || hasImage) return main
        val t = text.trim()
        if (t.length > 60 || t.contains('\n')) return main
        if (Regex("(?i)\\b(explain|write|summar|translate|code|plan|compare|why|how)\\b|اشرح|اكتب|لخص|ترجم|قارن|ليش|كيف").containsMatchIn(t)) return main
        return fast
    }
}

// Picks the best of YOUR ready providers for what you asked, by topic. Keeps the main brain when it is already a good fit.
object AutoRoute {
    enum class Topic { CODE, FAST, WRITING, LONG, VISION, GENERAL }

    fun topic(text: String, hasImage: Boolean): Topic {
        val t = text.trim()
        if (hasImage) return Topic.VISION
        if (t.length > 1500) return Topic.LONG
        if (Regex("(?i)\\b(code|function|bug|error|python|kotlin|java|javascript|regex|sql|algorithm|calculate|equation|prove|math|debug)\\b|```|كود|برمجة|دالة|خطأ برمجي|معادلة|احسب").containsMatchIn(t)) return Topic.CODE
        if (Regex("(?i)\\b(translate|essay|story|poem|email|letter|rewrite|summari[sz]e|write)\\b|ترجم|لخص|اكتب لي|قصة|قصيدة|رسالة|اعد صياغة").containsMatchIn(t)) return Topic.WRITING
        if (t.length <= 60 && !t.contains('\n')) return Topic.FAST
        return Topic.GENERAL
    }

    // provider-name keywords, best first (every topic has a list now, so ordinary chat is judged too)
    private fun rank(tp: Topic): List<String> = when (tp) {
        Topic.CODE -> listOf("claude", "deepseek", "openai", "gemini", "xai", "nvidia", "groq")
        Topic.FAST -> listOf("groq", "cerebras", "sambanova", "gemini", "mistral")
        Topic.WRITING -> listOf("gemini", "claude", "openai", "mistral")
        Topic.LONG -> listOf("gemini", "claude", "openai")
        Topic.VISION -> listOf("gemini", "openai", "claude")
        Topic.GENERAL -> listOf("gemini", "claude", "openai", "deepseek", "mistral", "xai", "groq", "cerebras")
    }

    /** What the app has seen of one brain lately. avgMs = 0 means nothing measured yet. */
    class Stat(val cooling: Boolean = false, val avgMs: Long = 0L, val fails: Int = 0, val quotaLeft: Int = -1)

    /** Score of one brain for a topic: how well it fits, minus trouble, plus speed where speed matters. Higher is better. */
    fun score(name: String, tp: Topic, st: Stat): Int {
        val n = name.lowercase()
        val at = rank(tp).indexOfFirst { n.contains(it) }
        var s = if (at < 0) 10 else 100 - at * 12
        if (st.cooling) s -= 500                       // just failed: only if nothing else is left
        s -= st.fails.coerceAtMost(3) * 8
        // its own rate limit is nearly used up: let another one answer before it starts refusing
        if (st.quotaLeft in 0..2) s -= 300 else if (st.quotaLeft in 3..10) s -= 40
        if (st.avgMs > 0) {
            val slow = (st.avgMs / 1000L).toInt()      // each second of average wait
            s -= if (tp == Topic.FAST) slow * 9 else if (tp == Topic.LONG || tp == Topic.CODE) slow else slow * 3
            if (tp == Topic.FAST && st.avgMs < 1500) s += 10
        }
        return s
    }

    // Stay with your own brain unless another one is clearly better (so it doesn't hop for nothing).
    const val STICK = 18

    /** names: provider display names by index. ready(i): has a key/address. stat(i): recent health. Returns an index. */
    fun pick(text: String, hasImage: Boolean, main: Int, names: List<String>, ready: (Int) -> Boolean, local: Int,
             stat: (Int) -> Stat = { Stat() }): Int {
        if (main == local) return main                     // offline stays offline
        val tp = topic(text, hasImage)
        val cands = names.indices.filter { it != local && (it == main || ready(it)) }
        if (cands.isEmpty()) return main
        fun sc(i: Int) = score(names[i], tp, stat(i)) + (if (i == main) STICK else 0)
        var best = cands.first(); var bs = Int.MIN_VALUE
        for (i in cands) { val v = sc(i); if (v > bs || (v == bs && i == main)) { bs = v; best = i } }
        return best
    }

    /** One line saying why, for the chat chip and the Brain card. */
    fun why(tp: Topic, chosen: String, main: String, switched: Boolean): String {
        val t = when (tp) { Topic.CODE -> "code"; Topic.FAST -> "quick chat"; Topic.WRITING -> "writing"; Topic.LONG -> "long text"; Topic.VISION -> "picture"; Topic.GENERAL -> "chat" }
        return if (switched) "Auto: $t \u2192 $chosen (instead of $main)" else "Auto: $t \u2192 $chosen"
    }
}

object OfflineQueue {
    private const val MAX = 5

    fun isNetworkError(msg: String?): Boolean =
        msg != null && Regex("(?i)unable to resolve|unknownhost|timed out|timeout|failed to connect|no address|network|connection (?:reset|refused|closed)|software caused|ENETUNREACH|ssl|شبكة|اتصال").containsMatchIn(msg)

    fun push(existing: String, text: String): String {
        val one = text.replace('\n', ' ').trim().take(300)
        if (one.isEmpty()) return existing
        val l = existing.split("\n").filter { it.isNotBlank() }.filter { it != one } + one
        return l.takeLast(MAX).joinToString("\n")
    }

    // the oldest waiting message and what is left
    fun pop(existing: String): Pair<String, String>? {
        val l = existing.split("\n").filter { it.isNotBlank() }
        if (l.isEmpty()) return null
        return Pair(l.first(), l.drop(1).joinToString("\n"))
    }
}
