package app.capri.mobile

import org.junit.Assert.*
import org.junit.Test

class TextToolsTest {
    @Test fun everyToolHasAPrompt() {
        for (t in TextTools.all) {
            val p = TextTools.prompt(t.id, "hello world", "Arabic", "English")
            assertTrue(t.id, p.contains("hello world") && p.contains("ONLY the result"))
        }
        assertTrue(TextTools.prompt("translate", "x y", "Arabic", "English").contains("into Arabic"))
        assertTrue(TextTools.prompt("explain", "x y", "Arabic", "Arabic").contains("simple Arabic"))
        assertNotNull(TextTools.byId("fix")); assertNull(TextTools.byId("nope")); assertEquals(9, TextTools.all.map { it.id }.distinct().size)
    }
    @Test fun cleanStripsWrappers() {
        assertEquals("مرحبا بك", TextTools.clean("\"مرحبا بك\""))
        assertEquals("See you soon", TextTools.clean("Sure, here it is:\nSee you soon"))
        assertEquals("a \"quoted\" word and more", TextTools.clean("a \"quoted\" word and more"))
        assertEquals("ok", TextTools.clean("ok [[remind:+60|x]]"))
        assertEquals("", TextTools.clean(null))
    }
    @Test fun otherDirection() { assertEquals("en", TextTools.otherTarget("ar")); assertEquals("ar", TextTools.otherTarget("en")); assertEquals("en", TextTools.otherTarget("fr")) }
}
