package app.capri.mobile

/** The saved conversation shown in the in-app chat. Pure (no Android), so it is unit tested. One message per line: role TAB time TAB text (escaped). */
object ChatStore {
    class Msg(val mine: Boolean, val text: String, val at: Long)

    const val MAX = 200

    private fun esc(s: String) = s.replace("\\", "\\\\").replace("\n", "\\n").replace("\t", "\\t")
    private fun unesc(s: String): String {
        val sb = StringBuilder(); var i = 0
        while (i < s.length) {
            val c = s[i]
            if (c == '\\' && i + 1 < s.length) { sb.append(when (s[i + 1]) { 'n' -> '\n'; 't' -> '\t'; else -> s[i + 1] }); i += 2 } else { sb.append(c); i++ }
        }
        return sb.toString()
    }

    fun encode(list: List<Msg>): String = list.takeLast(MAX).joinToString("\n") { (if (it.mine) "me" else "her") + "\t" + it.at + "\t" + esc(it.text) }

    fun decode(raw: String): List<Msg> = raw.split('\n').mapNotNull { line ->
        val p = line.split('\t', limit = 3)
        if (p.size < 3) return@mapNotNull null
        val at = p[1].toLongOrNull() ?: return@mapNotNull null
        if (p[0] != "me" && p[0] != "her") return@mapNotNull null
        Msg(p[0] == "me", unesc(p[2]), at)
    }

    fun add(list: List<Msg>, m: Msg): List<Msg> = (list + m).takeLast(MAX)

    private fun dayOf(ms: Long, offsetMs: Long) = Math.floorDiv(ms + offsetMs, 86_400_000L)

    /** a divider is shown before a message when it is on another day than the one before it */
    fun newDay(prevAt: Long?, at: Long, offsetMs: Long = 0L): Boolean = prevAt == null || dayOf(prevAt, offsetMs) != dayOf(at, offsetMs)

    fun dayLabel(at: Long, now: Long, ar: Boolean, offsetMs: Long = 0L): String {
        val d = dayOf(now, offsetMs) - dayOf(at, offsetMs)
        return when {
            d == 0L -> if (ar) "اليوم" else "Today"
            d == 1L -> if (ar) "أمس" else "Yesterday"
            else -> java.text.SimpleDateFormat("d MMM", if (ar) java.util.Locale("ar") else java.util.Locale.ENGLISH).format(java.util.Date(at))
        }
    }

    /** plain text of the whole chat, for sharing */
    fun export(list: List<Msg>, ar: Boolean): String =
        list.joinToString("\n\n") { (if (it.mine) (if (ar) "أنا: " else "Me: ") else "Capri: ") + it.text }
}
