package app.capri.mobile

/** "Say that again": a request to repeat her last reply. Answered locally from what she last said (free, and a cloud voice plays it from the ReplyCache). Pure Kotlin. */
object RepeatAsk {
    private val PHRASES = listOf(
        "say that again", "say it again", "repeat that", "repeat it", "repeat please", "repeat that please", "can you repeat that", "come again", "what did you say", "once more",
        "كرري", "كرر", "عيدي", "عيد", "عيدي اللي قلتيه", "عيدي الي قلتيه", "كرري اللي قلتيه", "كرري الي قلتيه", "شنو قلتي", "شو قلتي", "ايش قلتي", "عيدي كلامك", "عيدي الجواب"
    )
    private fun norm(s: String) = s.lowercase().replace(Regex("[\\u064B-\\u0652\\u0640]"), "").replace(Regex("[^\\p{L}\\p{N} ]"), " ").replace(Regex("\\s+"), " ").trim()
    private val SET = PHRASES.map { norm(it) }.toSet()

    /** True only when the whole sentence is the request (so "repeat the word after me" is not caught). */
    fun matches(text: String): Boolean {
        val t = norm(text).removePrefix("please ").removeSuffix(" please").trim()
        return t in SET
    }
}
