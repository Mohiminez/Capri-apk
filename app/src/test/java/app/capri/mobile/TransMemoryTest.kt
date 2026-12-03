package app.capri.mobile

import org.junit.Assert.*
import org.junit.Test

class TransMemoryTest {
    @Test fun remembersIgnoringCaseAndSpaces() {
        val s = TransStore()
        s.put(s.key("Hello   World", "en", "ar"), "مرحبا")
        assertEquals("مرحبا", s.get(s.key(" hello world ", "en", "ar")))
        assertNull(s.get(s.key("hello world", "en", "fr")))
        assertNull(s.get(s.key("hello world", "en", "ar", 7)))
    }
    @Test fun forgetsOldestAndSurvivesDump() {
        val s = TransStore(3)
        for (i in 1..4) s.put("k$i", "v$i\nline")
        assertEquals(3, s.size)
        assertNull(s.get("k1"))
        val t = TransStore(3); t.load(s.dump())
        assertEquals("v4\nline", t.get("k4"))
        assertEquals("v2\nline", t.get("k2"))
    }
}
