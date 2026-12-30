package app.capri.mobile

// The word side of the offline manga translator: getting comic lettering into a shape a translator understands, and talking to the
// on-phone model in a form small models can follow. Pure, unit tested.
object MangaText {
    /**
     * Comics are lettered in ALL CAPS with words broken across lines, which the phone's translator reads as acronyms and nonsense.
     * [names] keep their capital letter.
     */
    fun prepare(text: String, source: String, names: List<String> = emptyList()): String {
        var t = text.replace('\u2019', '\'').replace(Regex("\\s+"), " ").trim()
        if (source == "ja" || source == "zh" || source == "ko") return t.replace(Regex("[\u2025\u2026]{2,}|\\.{4,}"), "\u2026")
        t = t.replace(Regex("(\\p{L})- (\\p{L})"), "$1$2").replace(Regex("\\.{3,}|\u2026+"), "\u2026").replace(Regex("([!?])\\1{1,}"), "$1")
        val letters = t.count { it.isLetter() }
        if (letters < 2 || t.count { it.isUpperCase() } * 10 < letters * 7) return t
        val low = StringBuilder(t.lowercase())
        var start = true
        for (i in low.indices) {
            val c = low[i]
            if (start && c.isLetter()) { low.setCharAt(i, c.uppercaseChar()); start = false }
            if (c == '.' || c == '!' || c == '?' || c == '\u2026') start = true
        }
        var out = Regex("\\bi\\b").replace(low.toString(), "I")
        for (n in names) if (n.length > 1) out = Regex("\\b" + Regex.escape(n) + "\\b", RegexOption.IGNORE_CASE).replace(out, n.replace("$", ""))
        return out
    }

    fun localSystem(target: String, dialect: Int): String =
        "You translate comic speech bubbles into " + Translate.styleLine(target, dialect) + ". Translate the meaning naturally, as the character would say it. " +
            "Reply with the same numbers, one translation per line, like \"1| ...\". Nothing else."

    fun localAsk(lines: List<String>, memory: String, earlier: String): String {
        val sb = StringBuilder()
        if (memory.isNotBlank()) sb.append("Names: ").append(memory.take(300)).append("\n")
        if (earlier.isNotBlank()) sb.append("Before this: ").append(earlier.takeLast(200).replace('\n', ' ')).append("\n")
        lines.forEachIndexed { i, l -> sb.append(i + 1).append("| ").append(l.replace('\n', ' ').take(200)).append("\n") }
        return sb.toString()
    }

    /** Index (from 0) to translation. Lines the model made up or left empty are ignored. */
    fun localParse(reply: String, count: Int): Map<Int, String> {
        val out = HashMap<Int, String>()
        val line = Regex("^\\s*[*-]?\\s*(\\d{1,2})\\s*[|.):\\-]\\s*(.+?)\\s*$")
        for (l in reply.lines()) {
            val m = line.find(l) ?: continue
            val i = m.groupValues[1].toInt() - 1
            val t = m.groupValues[2].trim('"', '*', ' ')
            if (i in 0 until count && t.isNotEmpty() && i !in out) out[i] = t.take(600)
        }
        // one bubble asked, answered without its number
        if (count == 1 && out.isEmpty()) reply.trim().lines().firstOrNull { it.isNotBlank() }?.let { out[0] = it.trim('"', ' ').take(600) }
        return out
    }

    // ---- corrections you made yourself: the same words are always translated your way ----

    private fun key(s: String) = s.lowercase().filter { it.isLetterOrDigit() }
    private fun flat(s: String) = s.replace('\t', ' ').replace('\n', ' ').trim()

    fun addFix(fixes: String, original: String, translation: String, max: Int = 200): String {
        val kept = fixes.lines().filter { '\t' in it && key(it.substringBefore('\t')) != key(original) }
        val line = if (flat(translation).isEmpty() || key(original).isEmpty()) emptyList() else listOf(flat(original) + "\t" + flat(translation))
        return (kept + line).takeLast(max).joinToString("\n")
    }

    fun fixFor(fixes: String, original: String): String? {
        val k = key(original)
        if (k.isEmpty()) return null
        return fixes.lines().firstOrNull { '\t' in it && key(it.substringBefore('\t')) == k }?.substringAfter('\t')
    }
}
