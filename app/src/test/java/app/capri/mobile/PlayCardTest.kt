package app.capri.mobile

import org.junit.Assert.*
import org.junit.Test

class PlayCardTest {
    @Test fun cleansName() {
        assertEquals("Subway Surfers", PlayCard.cleanName("  Subway \n  Surfers\u0007 "))
        assertEquals(40, PlayCard.cleanName("x".repeat(100)).length)
        assertEquals("", PlayCard.cleanName("   "))
    }
    @Test fun minutes() {
        assertEquals(2, PlayCard.minutesIndex(20))
        assertEquals(1, PlayCard.minutesIndex(9))
        assertEquals(4, PlayCard.minutesIndex(500))
    }
    @Test fun chess() {
        assertTrue(PlayCard.looksLikeChess("Chess.com")); assertTrue(PlayCard.looksLikeChess("شطرنج"))
        assertFalse(PlayCard.looksLikeChess("Minecraft"))
    }
    @Test fun live() {
        assertEquals("Not playing right now", PlayCard.liveLine("", false))
        assertEquals("Opening X", PlayCard.liveLine("[GAME] Opening X", false))
    }
}
