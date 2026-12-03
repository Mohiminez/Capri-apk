package app.capri.mobile

import org.junit.Assert.*
import org.junit.Test

class FxMathTest {
    @Test fun glitchSettlesExactly() {
        assertEquals(0f, FxMath.glitch(1f).first, 0f)
        assertEquals(1f, FxMath.glitch(1f).second, 0f)
        var maxDx = 0f
        for (i in 0..100) { val (dx, a) = FxMath.glitch(i / 100f); maxDx = maxOf(maxDx, Math.abs(dx)); assertTrue(a in 0.4f..1f) }
        assertTrue(maxDx in 5f..7.01f)
        assertTrue(Math.abs(FxMath.glitch(0.95f).first) < 0.1f)
    }
    @Test fun typingGrowsAndEnds() {
        assertEquals(0, FxMath.typed(10, 0f)); assertEquals(5, FxMath.typed(10, 0.5f)); assertEquals(10, FxMath.typed(10, 2f))
        assertEquals(300L, FxMath.typeMs(3)); assertEquals(1600L, FxMath.typeMs(500)); assertEquals(880L, FxMath.typeMs(40))
    }
    @Test fun readoutLine() {
        assertEquals("// NIGHT CITY  09:05  ·  BAT 82%  ·  NET OK  ·  CAPRI ONLINE", FxMath.readout(9, 5, 82, true, true))
        assertTrue(FxMath.readout(23, 59, -1, false, false).contains("BAT --  ·  NET OFF  ·  CAPRI STANDBY"))
    }
}
