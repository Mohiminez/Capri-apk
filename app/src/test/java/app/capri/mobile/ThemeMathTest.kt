package app.capri.mobile

import org.junit.Assert.*
import org.junit.Test

class ThemeMathTest {
    private fun hue(c: Int) = ThemeMath.hsl(c)[0]
    @Test fun roundTrip() {
        val c = 0xFF5EF0F6.toInt()
        val h = ThemeMath.hsl(c)
        val back = ThemeMath.rgb(h[0], h[1], h[2])
        for (sh in intArrayOf(16, 8, 0)) assertTrue(Math.abs(((c shr sh) and 255) - ((back shr sh) and 255)) <= 2)
    }
    @Test fun greysStay() {
        val g = 0xFF9C9C9C.toInt()
        assertEquals(g, ThemeMath.recolor(g, 264, 79, 190))
    }
    @Test fun cyanBecomesAccent() {
        val cyan = 0xFF5EF0F6.toInt()
        val out = ThemeMath.recolor(cyan, 264, 79, 190)
        assertTrue(Math.abs(hue(out) - 264f) < 12f)
    }
    @Test fun redBecomesGlitch() {
        val red = 0xFFE84246.toInt()
        val out = ThemeMath.recolor(red, 264, 79, 190)
        assertTrue(Math.abs(hue(out) - 190f) < 12f)
    }
    @Test fun lightnessIsKept() {
        val c = 0xFF091E21.toInt()
        val out = ThemeMath.recolor(c, 46, 95, 338)
        assertEquals(ThemeMath.hsl(c)[2], ThemeMath.hsl(out)[2], 0.03f)
    }
    @Test fun fivePresetsAndLookup() {
        assertEquals(5, ThemeMath.presets.size)
        assertEquals(3, ThemeMath.indexOf("overdrive"))
        assertEquals(-1, ThemeMath.indexOf("nope"))
        assertEquals(0, ThemeMath.clampHue(360)); assertEquals(350, ThemeMath.clampHue(-10)); assertEquals(35, ThemeMath.clampSat(0))
    }
}
