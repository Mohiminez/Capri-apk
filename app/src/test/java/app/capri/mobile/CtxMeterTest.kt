package app.capri.mobile

import org.junit.Assert.*
import org.junit.Test

class CtxMeterTest {
    @Test fun emptyChatStillCountsHerInstructions() = assertEquals(1100, CtxMeter.used(emptyList()))
    @Test fun tokensAreRoughlyCharsOverThreeSix() = assertEquals(1000, CtxMeter.tokens(3600))
    @Test fun percentIsClamped() {
        assertEquals(50, CtxMeter.percent(2048, 4096)); assertEquals(100, CtxMeter.percent(9000, 4096)); assertEquals(0, CtxMeter.percent(5, 0))
    }
    @Test fun windows() { assertEquals(4096, CtxMeter.window(true)); assertEquals(128000, CtxMeter.window(false)) }
    @Test fun labels() {
        assertEquals("CTX 1.1k / 4.1k  26%", CtxMeter.label(1100, 4096)); assertEquals("CTX 2k / 128k  1%", CtxMeter.label(2000, 128000))
    }
}
