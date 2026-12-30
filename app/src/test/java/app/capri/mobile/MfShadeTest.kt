package app.capri.mobile

import org.junit.Assert.assertEquals
import org.junit.Test

class MfShadeTest {
    private fun argb(a: Int, r: Int, g: Int, b: Int) = (a shl 24) or (r shl 16) or (g shl 8) or b

    @Test fun nightCityIsUntouched() {
        val wine = argb(255, 34, 14, 20)
        assertEquals(wine, MfShade.map(wine, 0)); assertEquals(wine, MfShade.map(wine, 5))
    }

    @Test fun whiteTurnsSurfacesLightAndInkDark() {
        val surface = MfShade.map(argb(255, 34, 14, 20), 2)
        assertEquals(true, (surface and 255) > 220)
        val cyan = MfShade.map(argb(255, 94, 240, 246), 2)
        assertEquals(0, cyan and 255)
        val ink = MfShade.map(argb(255, 245, 128, 120), 2)
        assertEquals(true, (ink and 255) < 100)
        assertEquals(ink and 255, (ink shr 16) and 255)
    }

    @Test fun blackKeepsSurfacesDarkAndAlphaSolidEnough() {
        val s = MfShade.map(argb(200, 40, 8, 14), 1)
        assertEquals(234, s ushr 24); assertEquals(true, (s and 255) < 20)
    }
}
