package app.capri.mobile

/**
 * Playing without eyes: a small on-phone model cannot be handed a picture, so it is handed a numbered list of the
 * buttons and words the phone read on the screen and answers with a number. Good for menus, puzzle and turn-based
 * games; hopeless for fast action, and she says so. Pure, so it is unit tested.
 */
object TextPlay {
    class Option(val label: String, val cx: Float, val cy: Float)   // cx, cy are fractions 0..1 of the screen

    enum class Kind { TAP, BACK, WAIT, DONE, NONE }
    class Choice(val kind: Kind, val option: Option? = null)

    /** the things worth pressing: readable words, no prices or buying, no duplicates, biggest first, then top to bottom */
    fun options(words: List<Word>, risky: Regex, max: Int = 12): List<Option> {
        val seen = HashSet<String>()
        return words.asSequence()
            .filter { it.text.trim().length in 2..24 && !risky.containsMatchIn(it.text) }
            .filter { seen.add(it.text.trim().lowercase()) }
            .sortedByDescending { it.w * it.h }
            .take(max)
            .sortedWith(compareBy({ it.cy }, { it.x }))
            .map { Option(it.text.trim(), it.cx, it.cy) }
            .toList()
    }

    val system =
        "You play a mobile game for the owner of the phone by choosing what to press. You cannot see the screen: you get the words the phone read on it as a numbered list. " +
        "Reply with ONLY one of: the number of the word to press, BACK, WAIT, or DONE (when the owner's goal is met). No other words. " +
        "Prefer buttons that start or continue the game (play, next, continue, start, retry, ok, claim). Never choose anything about buying, ads that need paying, or logging in."

    fun prompt(game: String, screenKind: String, options: List<Option>, recent: String, ar: Boolean): String {
        val sb = StringBuilder("Game: ").append(game).append('\n')
        if (screenKind.isNotBlank()) sb.append("Screen: ").append(screenKind).append('\n')
        if (recent.isNotBlank()) sb.append(recent.trim()).append('\n')
        if (options.isEmpty()) sb.append("Nothing readable on the screen.\n")
        else options.forEachIndexed { i, o -> sb.append(i + 1).append(". ").append(o.label).append('\n') }
        sb.append("Answer with a number, BACK, WAIT or DONE.")
        return sb.toString()
    }

    fun parse(reply: String, options: List<Option>): Choice {
        val r = reply.trim()
        val up = r.uppercase()
        Regex("\\b(\\d{1,2})\\b").find(r)?.let { m ->
            val n = m.groupValues[1].toInt()
            if (n in 1..options.size) return Choice(Kind.TAP, options[n - 1])
        }
        return when {
            Regex("\\bBACK\\b").containsMatchIn(up) -> Choice(Kind.BACK)
            Regex("\\bDONE\\b").containsMatchIn(up) -> Choice(Kind.DONE)
            Regex("\\bWAIT\\b").containsMatchIn(up) -> Choice(Kind.WAIT)
            else -> {
                // the model wrote the button's own text instead of its number
                val hit = options.firstOrNull { r.contains(it.label, ignoreCase = true) }
                if (hit != null) Choice(Kind.TAP, hit) else Choice(Kind.NONE)
            }
        }
    }
}
