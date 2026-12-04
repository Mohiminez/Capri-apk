package app.capri.mobile

import org.junit.Assert.*
import org.junit.Test

class HudBarTest {
    @Test fun fillEdges() {
        assertEquals(0f, HudBarMath.fill(0, 10, 0), 0.001f)
        assertEquals(1f, HudBarMath.fill(9, 10, 100), 0.001f)
        assertEquals(1f, HudBarMath.fill(0, 10, 50), 0.001f)
        assertEquals(0f, HudBarMath.fill(5, 10, 50), 0.001f)
        assertEquals(0.5f, HudBarMath.fill(2, 10, 25), 0.001f)
    }
    @Test fun clampsAndGuards() {
        assertEquals(1f, HudBarMath.fill(0, 4, 500), 0.001f)
        assertEquals(0f, HudBarMath.fill(0, 0, 50), 0.001f)
        assertEquals(0, HudBarMath.pct(1, 0))
        assertEquals(57, HudBarMath.pct(4, 7))
        assertEquals(10, HudBarMath.segments(50)); assertEquals(40, HudBarMath.segments(2000))
    }
}
