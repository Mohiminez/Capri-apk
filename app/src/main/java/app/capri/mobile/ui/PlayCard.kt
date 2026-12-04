package app.capri.mobile

/** Pure helpers for the "Play for me" card on Home. */
object PlayCard {
    val minuteChoices = listOf(5, 10, 20, 30, 60)

    /** what the person typed, made safe to hand to the game launcher */
    fun cleanName(raw: String): String =
        raw.filter { !it.isISOControl() }.replace(Regex("\\s+"), " ").trim().take(40)

    fun minutesIndex(minutes: Int): Int {
        val i = minuteChoices.indexOf(minutes)
        if (i >= 0) return i
        return minuteChoices.indices.minByOrNull { Math.abs(minuteChoices[it] - minutes) } ?: 2
    }

    /** a chess app by its label or package, so the card can offer the chess buttons for it */
    fun looksLikeChess(label: String): Boolean {
        val l = label.lowercase()
        return Regex("chess|lichess|شطرنج|chesscom").containsMatchIn(l)
    }

    /** what the live line on the card says; empty text means she is not playing */
    fun liveLine(note: String, ar: Boolean): String =
        if (note.isBlank()) (if (ar) "ما ألعب الحين" else "Not playing right now")
        else note.removePrefix("[GAME] ").removePrefix("[لعبة] ").take(80)
}
