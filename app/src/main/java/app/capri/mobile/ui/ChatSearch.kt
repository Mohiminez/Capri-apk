package app.capri.mobile

/**
 * Searching the chat. Every word you type has to be in the message (any order), upper or lower case alike, and Arabic spellings
 * that people write differently still meet (أ إ آ = ا, ى = ي, ة = ه, and the small marks are ignored). Pure Kotlin: no Android classes.
 */
object ChatSearch {
    fun norm(s: String): String = buildString {
        for (c in s.lowercase()) when (c) {
            'أ', 'إ', 'آ', 'ٱ' -> append('ا')
            'ى' -> append('ي')
            'ة' -> append('ه')
            'ؤ' -> append('و')
            'ئ' -> append('ي')
            in '\u064B'..'\u0652', '\u0640', '\u0670' -> {}
            else -> append(c)
        }
    }

    fun words(query: String): List<String> = norm(query).split(Regex("\\s+")).filter { it.isNotEmpty() }

    fun matches(text: String, query: String): Boolean {
        val w = words(query)
        if (w.isEmpty()) return true
        val t = norm(text)
        return w.all { it in t }
    }

    /** The items whose text matches; an empty query keeps everything. */
    fun <T> filter(items: List<T>, text: (T) -> String, query: String): List<T> =
        if (words(query).isEmpty()) items else items.filter { matches(text(it), query) }
}
