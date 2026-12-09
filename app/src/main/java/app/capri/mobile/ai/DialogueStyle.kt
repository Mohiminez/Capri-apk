package app.capri.mobile

/**
 * Repetition guard, the idea from CapriCore's dialogue-style review: look at her last few replies and, if several
 * start the same way or reuse whole sentences, add one short style note so she varies. The repeated phrases
 * themselves are never put back in the prompt (that would only encourage copying them).
 */
object DialogueStyle {
    private const val RECENT = 12
    private val COMMON = setOf("i", "the", "a", "an", "it", "you", "that", "this", "and", "but", "to", "in", "of", "is", "و", "في", "من", "ما", "هذا")

    private fun clean(s: String) = s.replace(Regex("\\[\\[[^\\]]*\\]\\]"), " ").replace(Regex("\\s+"), " ").trim()

    private fun opening(s: String): String =
        clean(s).lowercase().replace(Regex("^[^\\p{L}\\p{N}]+"), "").split(Regex("[^\\p{L}\\p{N}']+")).filter { it.isNotEmpty() }.take(1).filter { it !in COMMON }.joinToString(" ")

    private fun sentences(s: String): List<String> =
        clean(s).split(Regex("(?<=[.!?؟…])\\s+")).map { it.lowercase().trim(' ', '.', '!', '?', '؟', '…') }.filter { it.split(' ').size >= 3 }

    class Report(val repeatedOpening: Boolean, val repeatedSentence: Boolean) {
        val any get() = repeatedOpening || repeatedSentence
    }

    fun analyse(replies: List<String>): Report {
        val last = replies.map { clean(it) }.filter { it.isNotEmpty() }.takeLast(RECENT)
        if (last.size < 3) return Report(false, false)
        val opens = last.map { opening(it) }.filter { it.isNotEmpty() }
        val topOpen = opens.groupingBy { it }.eachCount().maxOfOrNull { it.value } ?: 0
        val sents = last.flatMap { sentences(it).distinct() }
        val topSent = sents.groupingBy { it }.eachCount().maxOfOrNull { it.value } ?: 0
        // a quarter of her recent replies sharing one opening (at least three), or any sentence used three times
        return Report(topOpen >= 3 && topOpen * 4 >= opens.size, topSent >= 3 || (topSent >= 2 && last.size <= 4))
    }

    /** One short note for the system prompt, or empty when she is varied enough. */
    fun note(replies: List<String>): String {
        val r = analyse(replies)
        if (!r.any) return ""
        val parts = ArrayList<String>()
        if (r.repeatedOpening) parts.add("several of your recent replies began the same way; open this one differently")
        if (r.repeatedSentence) parts.add("you have reused whole sentences lately; say something fresh")
        return "\nStyle observation (never mention it): " + parts.joinToString("; ") + "."
    }
}
