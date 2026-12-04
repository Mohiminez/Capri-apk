package app.capri.mobile

import org.junit.Assert.*
import org.junit.Test

class PlayMemoryTest {
    @Test fun repeatsAndWarning() {
        val m = PlayMemory()
        m.add("tap A"); m.add("tap B"); m.add("tap B"); assertEquals(2, m.repeats()); assertFalse(m.forModel().contains("WARNING"))
        m.add("tap B"); assertEquals(3, m.repeats()); assertTrue(m.forModel().contains("WARNING"))
    }
    @Test fun keepsOnlyRecent() {
        val m = PlayMemory(3)
        for (i in 1..6) m.add("s$i")
        assertFalse(m.forModel().contains("s3")); assertTrue(m.forModel().contains("s6"))
        assertEquals("", PlayMemory().forModel())
    }
    @Test fun rescueLadder() {
        val m = PlayMemory()
        assertEquals(PlayMemory.Rescue.NONE, m.rescue(2))
        assertEquals(PlayMemory.Rescue.BACK, m.rescue(3))
        assertEquals(PlayMemory.Rescue.WAIT, m.rescue(4))
        assertEquals(PlayMemory.Rescue.TAP_MIDDLE, m.rescue(5))
        assertEquals(PlayMemory.Rescue.REOPEN, m.rescue(8))
        assertEquals(PlayMemory.Rescue.WAIT, m.rescue(9))
    }
    @Test fun summary() {
        val m = PlayMemory(); m.touched(12); m.died(); m.died(); m.menu()
        assertEquals("That's 20 minutes of Chess (12 touches, 2 deaths, 1 menus passed). Want me to keep going?", m.summary("Chess", 20, false))
        assertTrue(PlayMemory().summary("X", 5, true).contains("5 دقيقة"))
    }
}

class PlayStatsTest {
    @Test fun addsUp() {
        val a = PlayStats.add("", 10, 50, 2)
        assertEquals("1|10|50|2", a)
        assertEquals("2|30|60|3", PlayStats.add(a, 20, 10, 1))
        assertEquals("", PlayStats.line("", false))
        assertEquals("2 sessions, 30 min, 60 touches", PlayStats.line("2|30|60|3", false))
        assertEquals(0, PlayStats.parse("x|y").plays)
    }
}
