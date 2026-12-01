package app.capri.mobile

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AlongTest {
    @Test fun phrases() {
        for (s in listOf("watch this with me", "Watch along", "capri, watch this video with me", "watch along with me!", "let's watch this together", "شاهد معي", "شوفي معي", "تفرج معي", "خلنا نشوف هذا سوا"))
            assertEquals(s, true, Along.parse(s))
        for (s in listOf("stop watching along", "stop watching with me", "وقف المشاهدة", "بس التفرج"))
            assertEquals(s, false, Along.parse(s))
        for (s in listOf("watch the download for me", "stop watching", "what should I watch", "watch out", "tell me a story"))
            assertNull(Along.parse(s))
    }

    @Test fun memoryKeepsTheNewest() {
        val m = Along.Memory(3)
        for (i in 1..5) m.add("line $i")
        assertEquals(3, m.size); assertEquals("- line 3\n- line 4\n- line 5", m.text())
        m.add("   "); assertEquals(3, m.size); m.clear(); assertEquals("", m.text())
        m.add("x".repeat(500)); assertEquals(Along.MAX_LINE + 2, m.text().length)
    }

    @Test fun replies() {
        assertNull(Along.comment("NOTHING")); assertNull(Along.comment("  nothing happened ")); assertNull(Along.comment("")); assertNull(Along.comment(null))
        assertEquals("Ha, he fell!", Along.comment("\"Ha, he fell!\"\nsecond line"))
        assertEquals(Along.MAX_LINE, Along.comment("y".repeat(400))!!.length)
    }

    @Test fun promptAndPacing() {
        val p = Along.prompt("- Ha, he fell!", "SCREEN TEXT", false, false)
        assertTrue(p.contains("SCREEN TEXT") && p.contains("do not repeat") && p.contains("NOTHING"))
        assertFalse(Along.prompt("", "S", true, true).contains("S\n"))
        assertTrue(Along.prompt("", "x", false, true).contains("picture"))
        assertFalse(Along.canSpeak(10_000, 0)); assertTrue(Along.canSpeak(31_000, 0))
        assertTrue(Along.expired(91 * 60_000L, 0)); assertFalse(Along.expired(60 * 60_000L, 0))
    }
}
