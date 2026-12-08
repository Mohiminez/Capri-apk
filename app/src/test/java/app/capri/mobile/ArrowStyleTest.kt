package app.capri.mobile

import org.junit.Assert.*
import org.junit.Test

class ArrowStyleTest {
    @Test fun straightIsTwoPoints() { val s = ArrowStyle.shaft(0f, 0f, 100f, 0f, ArrowStyle.STRAIGHT); assertEquals(2, s.size) }
    @Test fun curveBendsAwayAndEndsAtTarget() {
        val s = ArrowStyle.shaft(0f, 0f, 100f, 0f, ArrowStyle.CURVE)
        assertEquals(21, s.size); assertEquals(100f, s.last().x, 0.01f); assertEquals(0f, s.last().y, 0.01f)
        assertTrue(Math.abs(s[10].y) > 5f)
    }
    @Test fun elbowGoesAlongTheLongSideFirst() {
        val s = ArrowStyle.shaft(0f, 0f, 100f, 40f, ArrowStyle.ELBOW)
        assertEquals(3, s.size); assertEquals(100f, s[1].x, 0.01f); assertEquals(0f, s[1].y, 0.01f)
        val v = ArrowStyle.shaft(0f, 0f, 30f, 90f, ArrowStyle.ELBOW); assertEquals(0f, v[1].x, 0.01f); assertEquals(90f, v[1].y, 0.01f)
    }
    @Test fun waveStartsAndEndsOnTheLine() {
        val s = ArrowStyle.shaft(0f, 0f, 0f, 120f, ArrowStyle.WAVE); assertEquals(31, s.size)
        assertEquals(0f, s.first().x, 0.01f); assertEquals(0f, s.last().x, 0.1f); assertEquals(120f, s.last().y, 0.1f)
    }
    @Test fun zeroLengthDoesNotCrash() { assertEquals(2, ArrowStyle.shaft(5f, 5f, 5f, 5f, ArrowStyle.CURVE).size) }
    @Test fun endDirectionOfElbowIsTheLastLeg() {
        val d = ArrowStyle.endDir(ArrowStyle.shaft(0f, 0f, 100f, 40f, ArrowStyle.ELBOW)); assertEquals(0f, d.x, 0.01f); assertEquals(1f, d.y, 0.01f)
    }
    @Test fun headsHaveTheRightCorners() {
        val tip = ArrowStyle.Pt(10f, 0f); val dir = ArrowStyle.Pt(1f, 0f)
        assertEquals(3, ArrowStyle.head(ArrowStyle.TRIANGLE, tip, dir, 20f).size); assertEquals(4, ArrowStyle.head(ArrowStyle.CHEVRON, tip, dir, 20f).size)
        assertEquals(4, ArrowStyle.head(ArrowStyle.DIAMOND, tip, dir, 20f).size); assertEquals(0, ArrowStyle.head(ArrowStyle.CIRCLE, tip, dir, 20f).size)
        assertEquals(10f, ArrowStyle.head(ArrowStyle.TRIANGLE, tip, dir, 20f)[0].x, 0.001f)
    }
    @Test fun dashesScaleWithWidth() { assertNull(ArrowStyle.dash(ArrowStyle.SOLID, 10f)); assertEquals(24f, ArrowStyle.dash(ArrowStyle.DASHED, 10f)!![0], 0.01f); assertEquals(2, ArrowStyle.dash(ArrowStyle.DOTTED, 10f)!!.size) }
    @Test fun thicknessScalesAndClamps() { assertEquals(12f, ArrowStyle.thickness(10f, 2f, 100), 0.01f); assertEquals(24f, ArrowStyle.thickness(10f, 2f, 500), 0.01f) }
    @Test fun colours() { assertEquals(0xFF00E5FF.toInt(), ArrowStyle.parseColor("#00E5FF", 0)); assertEquals(7, ArrowStyle.parseColor("", 7)); assertEquals(9, ArrowStyle.parseColor("zz", 9)) }
}
