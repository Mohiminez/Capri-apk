package app.capri.mobile

/**
 * What the game player remembers between looks, so the model stops repeating a move that does nothing,
 * and what to do (without asking the model) when the screen is frozen. Pure, so it is unit tested.
 */
class PlayMemory(private val keep: Int = 8) {
    private val steps = ArrayDeque<String>()
    var touches = 0; private set
    var deaths = 0; private set
    var turns = 0; private set
    var menus = 0; private set

    fun add(step: String) {
        val s = step.trim().take(70); if (s.isEmpty()) return
        steps.addLast(s); while (steps.size > keep) steps.removeFirst()
        turns++
    }
    fun touched(n: Int) { touches += n }
    fun died() { deaths++ }
    fun menu() { menus++ }

    /** how many of the latest steps are the same action */
    fun repeats(): Int {
        val last = steps.lastOrNull() ?: return 0
        var n = 0
        for (s in steps.reversed()) { if (s == last) n++ else break }
        return n
    }

    /** the lines handed to the model: what she just did, and a nudge when it keeps repeating */
    fun forModel(): String {
        if (steps.isEmpty()) return ""
        val sb = StringBuilder("Your last actions (oldest first): ").append(steps.joinToString(" | ")).append('\n')
        val r = repeats()
        if (r >= 3) sb.append("WARNING: you did the same thing $r times in a row. Do something different.\n")
        return sb.toString()
    }

    enum class Rescue { NONE, WAIT, BACK, TAP_MIDDLE, REOPEN }

    /** the screen did not change for [still] looks in a row */
    fun rescue(still: Int): Rescue = when {
        still < 3 -> Rescue.NONE
        still == 3 -> Rescue.BACK
        still == 5 -> Rescue.TAP_MIDDLE
        still >= 8 && still % 4 == 0 -> Rescue.REOPEN
        else -> Rescue.WAIT
    }

    fun summary(game: String, minutes: Int, ar: Boolean): String {
        val bits = ArrayList<String>()
        if (touches > 0) bits.add(if (ar) "$touches لمسة" else "$touches touches")
        if (deaths > 0) bits.add(if (ar) "$deaths مرة خسرت" else "$deaths deaths")
        if (menus > 0) bits.add(if (ar) "$menus قائمة مرّت" else "$menus menus passed")
        val tail = if (bits.isEmpty()) "" else " (" + bits.joinToString(if (ar) "، " else ", ") + ")"
        return if (ar) "هذي $minutes دقيقة من $game$tail. تبيني أكمل؟" else "That's $minutes minutes of $game$tail. Want me to keep going?"
    }
}

/** Totals kept between sessions for one game, stored as "plays|minutes|touches|deaths". */
object PlayStats {
    fun key(game: String): String = "gamestats_" + game.lowercase().replace(Regex("[^a-z0-9\u0600-\u06FF]+"), "_").trim('_').take(30)
    class Totals(val plays: Int, val minutes: Int, val touches: Int, val deaths: Int)
    fun parse(raw: String): Totals {
        val p = raw.split('|').map { it.toIntOrNull() ?: 0 }
        return Totals(p.getOrElse(0) { 0 }, p.getOrElse(1) { 0 }, p.getOrElse(2) { 0 }, p.getOrElse(3) { 0 })
    }
    fun add(raw: String, minutes: Int, touches: Int, deaths: Int): String {
        val t = parse(raw)
        return listOf(t.plays + 1, t.minutes + minutes.coerceAtLeast(0), t.touches + touches, t.deaths + deaths).joinToString("|")
    }
    fun line(raw: String, ar: Boolean): String {
        val t = parse(raw); if (t.plays == 0) return ""
        return if (ar) "${t.plays} جلسة، ${t.minutes} دقيقة، ${t.touches} لمسة" else "${t.plays} sessions, ${t.minutes} min, ${t.touches} touches"
    }
}
