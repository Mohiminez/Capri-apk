package app.capri.mobile

/**
 * Your own glossary for translation: one "term = translation" per line (a character name, a skill, a place). The brain is told to use them, and the
 * phone translator keeps them too: the text is cut around each term, only the rest is translated, and your translation goes in between. Pure, unit tested.
 */
object Glossary {
    class Entry(val term: String, val to: String)
    class Piece(val text: String, val fixed: Boolean)

    const val MAX_ENTRIES = 60
    private val entry = Regex("^\\s*(.{1,40}?)\\s*(?:=>|->|→|=|:)\\s*(.{1,60}?)\\s*$")

    fun parse(raw: String): List<Entry> {
        val out = ArrayList<Entry>()
        for (line in raw.lines()) {
            // a real glossary line is short; a very long one made the pattern crawl
            if (line.length > 200) continue
            val m = entry.find(line) ?: continue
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

/** Small text-similarity helpers: OCR reads the same words a little differently each time, and that must not count as new text. */
object Fuzzy {
    private fun grams(s: String): Map<String, Int> {
        val t = s.lowercase().replace(Regex("[^\\p{L}\\p{N}]+"), " ").trim()
        val m = HashMap<String, Int>()
        if (t.length < 2) { if (t.isNotEmpty()) m[t] = 1; return m }
        for (i in 0 until t.length - 1) m.merge(t.substring(i, i + 2), 1, Int::plus)
        return m
    }

    /** Dice coefficient on letter pairs: 1.0 the same, 0.0 nothing in common. */
    fun dice(a: String, b: String): Double {
        val x = grams(a); val y = grams(b)
        if (x.isEmpty() || y.isEmpty()) return 0.0
        var common = 0
        for ((k, v) in x) common += minOf(v, y[k] ?: 0)
        return 2.0 * common / (x.values.sum() + y.values.sum())
    }

    /** The key in [keys] that [key] is (nearly) the same as, or null. Cheap checks first (same length band). */
    fun find(keys: Collection<String>, key: String, threshold: Double = 0.8): String? {
        if (key in keys) return key
        for (k in keys) {
            if (Math.abs(k.length - key.length) > maxOf(3, key.length / 4)) continue
            if (dice(k, key) >= threshold) return k
        }
        return null
    }
}

/** "Wait until the text stops changing": a typewriter effect, a fade or a scroll is not translated until it settles. */
class Settle {
    private var last = ""
    var unchanged = 0; private set

    /** Feed this pass's text signature. true = it is the same as the pass before (settled) and not empty. */
    fun stable(sig: String): Boolean {
        if (sig.isEmpty()) { last = ""; unchanged = 0; return false }
        if (sig == last) { unchanged++; return true }
        last = sig; unchanged = 0
        return false
    }
    fun reset() { last = ""; unchanged = 0 }
}

/** Phrases to ignore (HUD words, a player name, "TAP TO CONTINUE"): one per line, matched anywhere in the text, any case. */
object Ignore {
    fun parse(raw: String): List<String> = raw.lines().map { it.trim().lowercase() }.filter { it.length >= 2 }.distinct().take(60)
    fun skip(text: String, phrases: List<String>): Boolean { if (phrases.isEmpty()) return false; val t = text.lowercase(); return phrases.any { t.contains(it) } }
}

/** "pkg=value,pkg=value": a setting remembered for each game. */
object AppMap {
    fun get(raw: String, pkg: String, default: Int): Int = raw.split(",").map { it.trim() }.firstOrNull { it.startsWith("$pkg=") }?.substringAfter("=")?.toIntOrNull() ?: default
    fun put(raw: String, pkg: String, value: Int): String =
        (raw.split(",").map { it.trim() }.filter { it.isNotEmpty() && !it.startsWith("$pkg=") } + "$pkg=$value").takeLast(40).joinToString(",")
}
