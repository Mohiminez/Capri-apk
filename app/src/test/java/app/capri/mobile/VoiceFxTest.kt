package app.capri.mobile

import org.junit.Assert.*
import org.junit.Test
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin

class VoiceFxTest {
    private val rate = 24000
    private fun tone(sec: Float = 0.5f, hz: Double = 220.0) = FloatArray((rate * sec).toInt()) { (0.6 * sin(2 * PI * hz * it / rate)).toFloat() }
    private fun noise(sec: Float = 0.5f): FloatArray { val r = java.util.Random(7); return FloatArray((rate * sec).toInt()) { (r.nextFloat() - 0.5f) * 1.6f } }

    @Test fun cleanIsUntouched() { val x = tone(); assertTrue(VoiceFx.process(x, rate, VoiceFx.byKey("clean")) === x) }
    @Test fun presetsMatchThePcVersion() {
        val c = VoiceFx.byKey("cybernetic"); assertEquals(145L, c.intensity.toLong()); assertEquals(68L, c.mix.toLong()); assertEquals(122L, c.glitch.toLong()); assertEquals(48L, c.carrierHz.toLong())
        val h = VoiceFx.byKey("holographic"); assertEquals(160L, h.reverb.toLong()); assertEquals(125L, h.delay.toLong())
        assertEquals(151L, VoiceFx.byKey("radio").filter.toLong()); assertEquals(84L, VoiceFx.byKey("synthetic").carrierHz.toLong())
    }
    @Test fun unknownKeyIsClean() { assertEquals("clean", VoiceFx.byKey("nope").key); assertEquals(0L, VoiceFx.indexOf("nope").toLong()) }
    @Test fun everyPresetIsFiniteAndBounded() {
        for (p in VoiceFx.presets) for (src in listOf(tone(), noise())) {
            val y = VoiceFx.process(src, rate, p)
            for (v in y) { assertFalse(p.key, v.isNaN() || v.isInfinite()); assertTrue(p.key + " " + v, abs(v) <= 0.9801f) }
        }
    }
    @Test fun echoAndRoomExtendTheSound() {
        val x = tone()
        assertEquals((x.size + VoiceFx.tailSamples(VoiceFx.byKey("holographic"), rate)).toLong(), VoiceFx.process(x, rate, VoiceFx.byKey("holographic")).size.toLong())
        assertTrue(VoiceFx.process(x, rate, VoiceFx.byKey("holographic")).size > x.size)
        assertEquals(x.size.toLong(), VoiceFx.process(x, rate, VoiceFx.byKey("radio")).size.toLong())
    }
    @Test fun tailNeverPassesTwoSeconds() = assertTrue(VoiceFx.tailSamples(VoiceFx.Settings("x", "", "", reverb = 200, delay = 200), rate) <= rate * 2)
    @Test fun radioThinsTheLowEnd() {
        fun energy(a: FloatArray) = a.sumOf { (it * it).toDouble() }
        val low = tone(hz = 60.0); val mid = tone(hz = 1200.0)
        val r = VoiceFx.byKey("radio")
        val lowRatio = energy(VoiceFx.process(low, rate, r)) / energy(low)
        val midRatio = energy(VoiceFx.process(mid, rate, r)) / energy(mid)
        assertTrue("low $lowRatio mid $midRatio", lowRatio < midRatio)
    }
    @Test fun syntheticChangesTheWave() { val x = tone(); val y = VoiceFx.process(x, rate, VoiceFx.byKey("synthetic")); assertTrue((0 until x.size).any { abs(x[it] - y[it]) > 0.05f }) }
    @Test fun deterministic() { val x = noise(); assertTrue(VoiceFx.process(x, rate, VoiceFx.byKey("cybernetic")).contentEquals(VoiceFx.process(x, rate, VoiceFx.byKey("cybernetic")))) }
    @Test fun emptyInput() = assertEquals(0L, VoiceFx.process(FloatArray(0), rate, VoiceFx.byKey("radio")).size.toLong())
    @Test fun works16k() { val y = VoiceFx.process(tone(), 16000, VoiceFx.byKey("holographic")); assertTrue(y.all { !it.isNaN() }) }
}
