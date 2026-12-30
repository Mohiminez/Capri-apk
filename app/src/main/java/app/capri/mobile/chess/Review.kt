package app.capri.mobile

import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min

/**
 * A look back at a finished (or half-played) game: for each move, how much worse it was than the engine's best (in centipawns),
 * graded, with an accuracy percentage per side (the win-chance method lichess uses). Pure: the caller does the engine work.
 */
object Review {
    enum class Grade { BRILLIANT, BEST, EXCELLENT, GOOD, INACCURACY, MISTAKE, BLUNDER, MISSED_WIN, FORCED }

    class Row(val ply: Int, val white: Boolean, val san: String, val best: String?, val loss: Int, val grade: Grade, val accuracy: Double) {
        val number get() = ply / 2 + 1
    }

    class Side(val moves: Int, val accuracy: Double, val best: Int, val good: Int, val inaccuracies: Int, val mistakes: Int, val blunders: Int, val avgLoss: Int, val excellent: Int = 0, val missed: Int = 0, val brilliant: Int = 0)

    /** Scores from a mate are huge; for judging moves they count as +-1000. */
    fun clamp(cp: Int) = cp.coerceIn(-1000, 1000)

    fun grade(loss: Int): Grade = when {
        loss <= 12 -> Grade.BEST
        loss <= 32 -> Grade.EXCELLENT
        loss <= 70 -> Grade.GOOD
        loss <= 130 -> Grade.INACCURACY
        loss <= 240 -> Grade.MISTAKE
        else -> Grade.BLUNDER
    }

    private val worth = intArrayOf(0, 100, 300, 300, 500, 900, 0)

    /**
     * A real sacrifice that still forces mate: a piece (knight to queen) worth clearly more than what it took is put where the
     * engine's own reply takes it, the move is the engine's choice and it sees a forced mate, and no other move mates on the spot.
     */
    fun sacrifice(p: Pos, m: Move, bestEval: Int, reply: Move?): Boolean {
        if (bestEval < 90000 || m.promo != 0 || reply == null || reply.to != m.to) return false
        val piece = kotlin.math.abs(p.b[m.from])
        if (piece !in 2..5 || worth[piece] - worth[kotlin.math.abs(p.b[m.to])] < 200) return false
        if (mates(p, m)) return false
        return Chess.legal(p).none { (it.from != m.from || it.to != m.to) && mates(p, it) }
    }

    private fun mates(p: Pos, m: Move): Boolean {
        val n = Chess.make(p, m)
        return Chess.inCheck(n, n.white) && Chess.legal(n).isEmpty()
    }

    /** Chance of winning, 0 to 100, from a centipawn score for the side that has it. */
    fun winPct(cp: Int): Double = 50 + 50 * (2 / (1 + exp(-0.00368208 * clamp(cp))) - 1)

    /** Accuracy of one move from the win chance before it (had the best move been played) and after what was played. */
    fun moveAccuracy(winBest: Double, winPlayed: Double): Double {
        val drop = max(0.0, winBest - winPlayed)
        return min(100.0, max(0.0, 103.1668 * exp(-0.04354 * drop) - 3.1669 + 1.0))
    }

    /**
     * @param bestEval the mover's score (centipawns) in the position before the move, with the engine's best move played
     * @param afterEval the mover's score after the move that was played (so it is minus the next position's score for the side to move)
     */
    fun row(ply: Int, white: Boolean, san: String, best: String?, bestEval: Int, afterEval: Int, forced: Boolean, brilliant: Boolean = false): Row {
        if (forced) return Row(ply, white, san, null, 0, Grade.FORCED, 100.0)
        val b = clamp(bestEval); val a = min(clamp(afterEval), b)
        val loss = b - a
        // a forced mate, or a clearly won game, that this move let go of
        val missed = (bestEval >= 90000 && afterEval < 90000 && loss >= 100) || (bestEval in 350..89999 && afterEval <= 120)
        val g = if (brilliant && best == san) Grade.BRILLIANT else if (best != null && best == san) Grade.BEST else if (missed) Grade.MISSED_WIN else grade(loss)
        return Row(ply, white, san, if (g == Grade.BEST || g == Grade.BRILLIANT) null else best, loss, g, moveAccuracy(winPct(b), winPct(a)))
    }

    fun side(rows: List<Row>, white: Boolean): Side {
        val r = rows.filter { it.white == white && it.grade != Grade.FORCED }
        if (r.isEmpty()) return Side(0, 100.0, 0, 0, 0, 0, 0, 0)
        return Side(r.size, r.map { it.accuracy }.average(),
            r.count { it.grade == Grade.BEST }, r.count { it.grade == Grade.GOOD }, r.count { it.grade == Grade.INACCURACY },
            r.count { it.grade == Grade.MISTAKE }, r.count { it.grade == Grade.BLUNDER }, r.sumOf { it.loss } / r.size,
            r.count { it.grade == Grade.EXCELLENT }, r.count { it.grade == Grade.MISSED_WIN },
            r.count { it.grade == Grade.BRILLIANT })
    }

    fun serious(g: Grade) = g == Grade.BLUNDER || g == Grade.MISTAKE || g == Grade.MISSED_WIN

    /** one line about why a move got its grade */
    fun coach(r: Row, ar: Boolean): String = when (r.grade) {
        Grade.BRILLIANT -> if (ar) "ينقدر ياخذون القطعة، بس الكش مات يبقى إجباري." else "The piece can be taken, but the mate is still forced."
        Grade.BEST -> if (ar) "هذي أحسن نقلة." else "That was the best move."
        Grade.EXCELLENT, Grade.GOOD -> if (ar) "نقلة سليمة." else "A sound move."
        Grade.INACCURACY -> if (ar) "فيه أحسن منها شوي: ${r.best}." else "${r.best} was a bit stronger."
        Grade.MISTAKE -> if (ar) "ضيّعت أفضلية. ${r.best} أحسن." else "This gives away ground. ${r.best} kept it."
        Grade.BLUNDER -> if (ar) "هذي كلّفت كثير. كان لازم ${r.best}." else "This costs a lot. ${r.best} was needed."
        Grade.MISSED_WIN -> if (ar) "كان عندك فوز بـ ${r.best}." else "${r.best} was winning."
        Grade.FORCED -> if (ar) "ما فيه غيرها." else "There was nothing else."
    }

    /** The moves worth looking at: the worst ones first, up to [n], then in game order. */
    fun keyMoments(rows: List<Row>, n: Int = 6): List<Row> =
        rows.filter { serious(it.grade) }.sortedByDescending { it.loss }.take(n).sortedBy { it.ply }

    fun mark(g: Grade) = when (g) { Grade.BRILLIANT -> "!!"; Grade.BEST -> "!"; Grade.EXCELLENT -> ""; Grade.GOOD -> ""; Grade.MISSED_WIN -> "?"; Grade.INACCURACY -> "?!"; Grade.MISTAKE -> "?"; Grade.BLUNDER -> "??"; Grade.FORCED -> "" }

    fun label(g: Grade, ar: Boolean) = when (g) {
        Grade.BRILLIANT -> if (ar) "رائعة" else "Brilliant"
        Grade.BEST -> if (ar) "الأفضل" else "Best"; Grade.EXCELLENT -> if (ar) "ممتازة" else "Excellent"; Grade.MISSED_WIN -> if (ar) "فوز ضايع" else "Missed win"; Grade.GOOD -> if (ar) "كويسة" else "Good"
        Grade.INACCURACY -> if (ar) "دقة ناقصة" else "Inaccuracy"; Grade.MISTAKE -> if (ar) "غلطة" else "Mistake"
        Grade.BLUNDER -> if (ar) "غلطة فادحة" else "Blunder"; Grade.FORCED -> if (ar) "إجبارية" else "Forced"
    }

    /** "12. Nf3" for White, "12... Nc6" for Black. */
    fun moveText(r: Row) = if (r.white) "${r.number}. ${r.san}" else "${r.number}... ${r.san}"
}
