package app.capri.mobile

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ChessExtrasTest {
    private fun play(vararg u: String): Pair<Pos, List<Move>> {
        var p = Chess.start(); val out = ArrayList<Move>()
        for (x in u) { val m = Chess.legal(p).first { it.toString() == x }; out.add(m); p = Chess.make(p, m) }
        return p to out
    }

    @Test fun saveComesBackExactly() {
        val (end, moves) = play("e2e4", "e7e5", "g1f3")
        val g = ChessSave.read(ChessSave.write(Chess.start(), moves, false, 4, 2, 1000, 2000))!!
        var p = g.start; for (m in g.moves) p = Chess.make(p, m)
        assertEquals(Fen.write(end), Fen.write(p))
        assertEquals(false, g.playerWhite); assertEquals(4, g.level); assertEquals(2000L, g.blackMs)
    }

    @Test fun damagedSavesAreDropped() {
        val good = ChessSave.write(Chess.start(), play("e2e4").second, true, 3, 0, 0, 0)
        assertNotNull(ChessSave.read(good))
        for (bad in listOf("", "x", good.replace("e2e4", "e2e5"), good.replace("|3|", "|9|"), good + "|1", good.dropLast(1) + "-5")) assertNull(bad, ChessSave.read(bad))
    }

    @Test fun clockCountsAndAddsIncrement() {
        val c = ChessClock(4)
        assertEquals(900_000L, c.whiteMs)
        c.tick(true, 5000); c.moved(true)
        assertEquals(905_000L, c.whiteMs); assertEquals("15:05", ChessClock.show(c.whiteMs))
        assertTrue(c.tick(false, 2_000_000)); assertEquals(0L, c.blackMs)
        assertTrue(!ChessClock(0).tick(true, 10))
    }

    @Test fun theSoundFitsTheMove() {
        val (p, _) = play("e2e4", "d7d5")
        val m = Chess.legal(p).first { it.toString() == "e4d5" }
        assertEquals(ChessSounds.Kind.CAPTURE, ChessSounds.kindFor(p, m, Chess.make(p, m), "playing"))
        assertEquals(ChessSounds.Kind.MATE, ChessSounds.kindFor(p, m, Chess.make(p, m), "mate"))
        for (k in ChessSounds.Kind.values()) assertTrue(ChessSounds.samples(k).any { it.toInt() != 0 })
    }

    @Test fun missedWins() {
        assertEquals(Review.Grade.MISSED_WIN, Review.row(0, true, "a3", "Qh7", 100000, 50, false).grade)
        assertEquals(Review.Grade.MISSED_WIN, Review.row(0, true, "a3", "Rxd8", 500, 20, false).grade)
        assertEquals(Review.Grade.INACCURACY, Review.row(0, true, "a3", "e4", 100, 0, false).grade)
    }
}
