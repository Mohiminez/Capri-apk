package app.capri.mobile

import org.junit.Assert.*
import org.junit.Test

class UiMathTest {
    @Test fun phonesKeepFullWidthTabletsGetMargins() {
        assertEquals(0, UiMath.sideInset(1080, 2.75f))          // a phone: 392 dp wide
        assertEquals(0, UiMath.sideInset(1440, 2f))             // 720 dp: within the slack
        assertTrue(UiMath.sideInset(2560, 2f) > 400)            // 1280 dp tablet: centred column
        assertEquals((2560 - 1360) / 2, UiMath.sideInset(2560, 2f))
    }
    @Test fun messagesStayLongEnoughToRead() {
        assertEquals(2200L, UiMath.snackMs("OK"))
        assertEquals(7000L, UiMath.snackMs("x".repeat(500)))
        assertTrue(UiMath.snackMs("x".repeat(60)) in 4000L..6000L)
    }
    @Test fun textSizeCyclesBackToSystem() {
        var l = 0; val seen = ArrayList<Float>()
        repeat(4) { l = UiMath.nextScale(l); seen.add(UiMath.fontFactor(l)) }
        assertEquals(0, l)
        assertEquals(listOf(1.15f, 1.3f, 0.9f, 1f), seen)
    }
}
