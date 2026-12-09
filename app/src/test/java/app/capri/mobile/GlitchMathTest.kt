package app.capri.mobile

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class GlitchMathTest {
    @Test fun intervalIsClamped() { assertEquals(10, GlitchMath.intervalSec(1)); assertEquals(120, GlitchMath.intervalSec(999)); assertEquals(35, GlitchMath.intervalSec(35)) }
    @Test fun nextWaitVaries() {
        assertEquals(35_000L, GlitchMath.nextMs(35, 0.5))
        assertTrue(GlitchMath.nextMs(35, 0.0) >= 20_000 && GlitchMath.nextMs(35, 1.0) <= 49_100)
    }
    @Test fun cooldown() {
        assertTrue(GlitchMath.allowed(1000, 0)); assertFalse(GlitchMath.allowed(5000, 1000)); assertTrue(GlitchMath.allowed(7000, 1000))
    }
    @Test fun strengthAndEnabled() {
        assertEquals(0f, GlitchMath.strength(-5)); assertEquals(1f, GlitchMath.strength(300)); assertEquals(0.4f, GlitchMath.strength(40))
        assertFalse(GlitchMath.enabled(true, 0, true, true, false))
        assertFalse(GlitchMath.enabled(true, 50, false, true, false))
        assertFalse(GlitchMath.enabled(true, 50, true, false, true))
        assertTrue(GlitchMath.enabled(true, 50, true, false, false))
    }
}
