package app.capri.mobile

/** The saved game, the clock and the game sounds. Pure Kotlin. */
object ChessSave {
    class Saved(val start: Pos, val moves: List<Move>, val playerWhite: Boolean, val level: Int, val clock: Int, val whiteMs: Long, val blackMs: Long)

    fun write(start: Pos, moves: List<Move>, playerWhite: Boolean, level: Int, clock: Int, whiteMs: Long, blackMs: Long): String =
        listOf("1", Fen.write(start), moves.joinToString(" "), if (playerWhite) "w" else "b", level, clock, whiteMs, blackMs).joinToString("|")

    /** null when anything is off: a damaged save is dropped, never half loaded */
    fun read(s: String): Saved? {
        val p = s.split('|')
        if (p.size != 8 || p[0] != "1") return null
        val start = Fen.parse(p[1]) ?: return null
        var pos = start
        val moves = ArrayList<Move>()
        for (u in p[2].split(' ').filter { it.isNotEmpty() }) {
            val m = Chess.legal(pos).firstOrNull { it.toString() == u } ?: return null
            moves.add(m); pos = Chess.make(pos, m)
        }
        val level = p[4].toIntOrNull()?.takeIf { it in 1..5 } ?: return null
        val clock = p[5].toIntOrNull()?.takeIf { it in ChessClock.controls.indices } ?: return null
        val w = p[6].toLongOrNull()?.takeIf { it >= 0 } ?: return null
        val b = p[7].toLongOrNull()?.takeIf { it >= 0 } ?: return null
        return Saved(start, moves, p[3] != "b", level, clock, w, b)
    }
}

class ChessClock(val control: Int) {
    class Control(val minutes: Int, val increment: Int)
    companion object {
        val controls = listOf(Control(0, 0), Control(3, 0), Control(5, 0), Control(10, 0), Control(15, 10), Control(30, 0))
        fun name(i: Int): String = controls[i].let { if (it.minutes == 0) "-" else if (it.increment > 0) "${it.minutes}+${it.increment}" else "${it.minutes} min" }
        fun show(ms: Long): String {
            val s = (ms.coerceAtLeast(0) + 999) / 1000
            return "%d:%02d".format(java.util.Locale.US, s / 60, s % 60)
        }
    }
    private val c = controls[control.coerceIn(0, controls.size - 1)]
    val on get() = c.minutes > 0
    var whiteMs = c.minutes * 60_000L
    var blackMs = c.minutes * 60_000L

    /** take [ms] from the side on move; true when its flag has fallen */
    fun tick(white: Boolean, ms: Long): Boolean {
        if (!on) return false
        if (white) whiteMs = (whiteMs - ms).coerceAtLeast(0) else blackMs = (blackMs - ms).coerceAtLeast(0)
        return (if (white) whiteMs else blackMs) == 0L
    }

    fun moved(white: Boolean) { if (on) { if (white) whiteMs += c.increment * 1000L else blackMs += c.increment * 1000L } }
}

object ChessSounds {
    enum class Kind { MOVE, CAPTURE, CHECK, CASTLE, PROMOTION, MATE, DRAW, ILLEGAL }

    fun kindFor(before: Pos, m: Move, after: Pos, result: String): Kind = when {
        result == "mate" -> Kind.MATE
        result != "playing" -> Kind.DRAW
        Chess.inCheck(after, after.white) -> Kind.CHECK
        m.promo != 0 -> Kind.PROMOTION
        kotlin.math.abs(before.b[m.from]) == 6 && kotlin.math.abs(m.to - m.from) == 2 -> Kind.CASTLE
        before.b[m.to] != 0 || (kotlin.math.abs(before.b[m.from]) == 1 && m.from % 8 != m.to % 8) -> Kind.CAPTURE
        else -> Kind.MOVE
    }

    const val RATE = 22050

    /** short decaying sine notes: (start seconds, hertz, length seconds) */
    private fun notes(k: Kind): List<Triple<Double, Double, Double>> = when (k) {
        Kind.MOVE -> listOf(Triple(0.0, 220.0, 0.07))
        Kind.CAPTURE -> listOf(Triple(0.0, 160.0, 0.10), Triple(0.02, 330.0, 0.06))
        Kind.CHECK -> listOf(Triple(0.0, 660.0, 0.09), Triple(0.09, 880.0, 0.12))
        Kind.CASTLE -> listOf(Triple(0.0, 220.0, 0.07), Triple(0.11, 220.0, 0.07))
        Kind.PROMOTION -> listOf(Triple(0.0, 440.0, 0.09), Triple(0.08, 660.0, 0.09), Triple(0.16, 880.0, 0.14))
        Kind.MATE -> listOf(Triple(0.0, 523.0, 0.16), Triple(0.16, 392.0, 0.16), Triple(0.32, 262.0, 0.34))
        Kind.DRAW -> listOf(Triple(0.0, 392.0, 0.14), Triple(0.15, 392.0, 0.22))
        Kind.ILLEGAL -> listOf(Triple(0.0, 98.0, 0.12))
    }

    fun samples(k: Kind): ShortArray {
        val list = notes(k)
        val out = DoubleArray((list.maxOf { it.first + it.third } * RATE).toInt() + 1)
        for ((at, hz, len) in list) {
            val from = (at * RATE).toInt(); val n = (len * RATE).toInt()
            for (i in 0 until n) {
                if (from + i >= out.size) break
                val env = minOf(1.0, i / 60.0) * kotlin.math.exp(-4.0 * i / n) * (1 - i.toDouble() / n)
                out[from + i] += kotlin.math.sin(2 * Math.PI * hz * i / RATE) * env * 0.6
            }
        }
        return ShortArray(out.size) { (out[it].coerceIn(-1.0, 1.0) * 30000).toInt().toShort() }
    }
}
