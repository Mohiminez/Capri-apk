package app.capri.mobile

/**
 * "Undo that": capri-desktop's Timeline lets you take back her last actions. On the phone she can put back the two things that are safely reversible,
 * the torch and the music volume. Before she changes one she writes down how to put it back (the old volume, the torch's old state); "undo that"
 * plays the newest one back. Entries older than 15 minutes are dropped, so "undo" never reaches back to something you have forgotten.
 * Pure (tested); Actions does the phone part.
 */
object Undo {
    const val KEEP_MS = 15 * 60_000L
    const val MAX = 5

    // "undo that", "put it back", "revert", "take that back", "تراجع", "ارجعها", "رجعها زي ما كانت", "الغي اخر شي"
    private val phrase = Regex("^(?:(?:hey )?capri[, ]*)?(?:please )?(?:undo|undo that|undo it|undo the last(?: thing| one)?|put it back|put that back|revert|revert that|take that back|change it back|go back)$|^(?:يا كابري[، ]*)?(?:تراجع|تراجعي|تراجع عن (?:هذا|ذا|اخر شي|آخر شي)|ارجعها|ارجعيها|رجعها|رجعيها|رجعها (?:زي|مثل) ما كانت|رجعيها (?:زي|مثل) ما كانت|الغي (?:اخر|آخر) شي|الغي (?:اخر|آخر) شيء)$", RegexOption.IGNORE_CASE)

    fun ask(raw: String): Boolean = phrase.matches(raw.trim().trimEnd('.', '!', '؟', '?').replace(Regex("\\s+"), " "))

    class Entry(val at: Long, val tool: String, val arg: String)

    private fun read(stored: String): List<Entry> = stored.split("\n").mapNotNull { l ->
        val p = l.split("|", limit = 3); if (p.size < 3) null else Entry(p[0].toLongOrNull() ?: return@mapNotNull null, p[1], p[2])
    }

    private fun write(list: List<Entry>) = list.joinToString("\n") { it.at.toString() + "|" + it.tool + "|" + it.arg }

    /** How to put one thing back, written before it is changed. */
    fun record(stored: String, now: Long, tool: String, arg: String): String {
        val keep = read(stored).filter { now - it.at in 0..KEEP_MS }
        return write((keep + Entry(now, tool, arg.replace("\n", " ").replace("|", "/").take(60))).takeLast(MAX))
    }

    /** The newest fresh entry and what is left after taking it. */
    fun take(stored: String, now: Long): Pair<Entry?, String> {
        val all = read(stored).filter { now - it.at in 0..KEEP_MS }
        val last = all.lastOrNull() ?: return Pair(null, write(all))
        return Pair(last, write(all.dropLast(1)))
    }
}
