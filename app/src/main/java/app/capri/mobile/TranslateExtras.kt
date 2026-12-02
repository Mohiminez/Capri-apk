package app.capri.mobile

/**
 * Your own glossary for translation: one "term = translation" per line (a character name, a skill, a place). The brain is told to use them, and the
 * phone translator keeps them too: the text is cut around each term, only the rest is translated, and your translation goes in between. Pure, unit tested.
 */
object Glossary {
    class Entry(val term: String, val to: String)
    class Piece(val text: String, val fixed: Boolean)

    const val MAX_ENTRIES = 60

    fun parse(raw: String): List<Entry> {
        val out = ArrayList<Entry>()
        for (line in raw.lines()) {
            val m = Regex("^\\s*(.{1,40}?)\\s*(?:=>|->|→|=|:)\\s*(.{1,60}?)\\s*$").find(line) ?: continue
            val term = m.groupValues[1].trim(); val to = m.groupValues[2].trim()
            if (term.isEmpty() || to.isEmpty() || out.any { it.term.equals(term, true) }) continue
            out.add(Entry(term, to)); if (out.size >= MAX_ENTRIES) break
        }
        return out
    }

    private fun regexFor(term: String): Regex {
        val q = Regex.escape(term)
        val latin = term.any { it in 'A'..'Z' || it in 'a'..'z' }
        return if (latin) Regex("(?<![\\\\p{L}\\\\p{N}])$q(?![\\\\p{L}\\\\p{N}])", RegexOption.IGNORE_CASE) else Regex(q)
    }

    /** The glossary lines that matter for [text], for the brain's prompt (empty when none appear). */
    fun forPrompt(entries: List<Entry>, text: String): String {
        val hits = entries.filter { regexFor(it.term).containsMatchIn(text) }
        return if (hits.isEmpty()) "" else hits.joinToString("; ") { "${it.term} = ${it.to}" }
    }

    /** [text] cut into pieces: the glossary terms (fixed, already translated) and what lies between them (still to translate). Longest terms win. */
    fun split(text: String, entries: List<Entry>): List<Piece> {
        if (entries.isEmpty()) return listOf(Piece(text, false))
        val found = ArrayList<Triple<Int, Int, String>>()   // start, end, translation
        for (e in entries.sortedByDescending { it.term.length }) for (m in regexFor(e.term).findAll(text)) {
            if (found.none { m.range.first < it.second && m.range.last + 1 > it.first }) found.add(Triple(m.range.first, m.range.last + 1, e.to))
        }
        if (found.isEmpty()) return listOf(Piece(text, false))
        found.sortBy { it.first }
        val out = ArrayList<Piece>(); var at = 0
        for ((s, e, to) in found) { if (s > at) out.add(Piece(text.substring(at, s), false)); out.add(Piece(to, true)); at = e }
        if (at < text.length) out.add(Piece(text.substring(at), false))
        return out
    }

    /** Puts the pieces back together; [translate] is called for each loose piece that has letters (null = it failed, so the whole line fails). */
    fun join(pieces: List<Piece>, translate: (String) -> String?): String? {
        val sb = StringBuilder()
        for (p in pieces) {
            val part = if (p.fixed || p.text.none { it.isLetter() }) p.text else (translate(p.text.trim()) ?: return null)
            if (sb.isNotEmpty() && !sb.endsWith(" ") && part.isNotEmpty() && !part.startsWith(" ") && part[0] !in ",.!?;:،؟؛") sb.append(' ')
            sb.append(part)
        }
        return sb.toString().replace(Regex(" {2,}"), " ").trim().ifEmpty { null }
    }
}

/** The log of what was translated, so you can read back what you missed. Stored as one line per sentence, newest last. */
object TranslateLog {
    const val MAX = 120

    fun add(stored: String, block: String): String {
        val lines = if (stored.isEmpty()) ArrayList() else ArrayList(stored.split("\n"))
        for (l in block.lines()) { val t = l.trim(); if (t.isNotEmpty() && lines.lastOrNull() != t) lines.add(t.take(300)) }
        while (lines.size > MAX) lines.removeAt(0)
        return lines.joinToString("\n")
    }

    fun last(stored: String, n: Int): List<String> = if (stored.isEmpty()) emptyList() else stored.split("\n").takeLast(n)
}
