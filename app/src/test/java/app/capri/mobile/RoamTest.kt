package app.capri.mobile

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class RoamTest {
    @Test fun delayStaysWithinTwentyPercent() {
        for (r in listOf(0.0, 0.25, 0.5, 1.0)) {
            val d = Roam.delayMs(120, r)
            assertTrue(d in 96_000..144_000)
        }
        assertEquals(120_000L, Roam.delayMs(120, 0.5))
    }
    @Test fun delayIsClamped() {
        assertTrue(Roam.delayMs(1, 0.5) >= 24_000)
        assertTrue(Roam.delayMs(99999, 0.5) <= 2_160_000)
    }
    @Test fun stepsAndLabels() {
        assertEquals(0, Roam.seconds(-3))
        assertEquals(1800, Roam.seconds(99))
        assertEquals("Every 5 minutes", Roam.label(300, false))
        assertEquals("Every minute", Roam.label(60, false))
        assertEquals("Every 30 seconds", Roam.label(30, false))
    }
    @Test fun goneAndGhosts() {
        assertEquals(1500L, Roam.goneMs(15))
        assertEquals(3000L, Roam.goneMs(500))
        assertEquals(5, Roam.ghosts(2)); assertEquals(0, Roam.ghosts(1))
    }
}
