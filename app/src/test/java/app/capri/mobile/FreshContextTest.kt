package app.capri.mobile

import org.junit.Assert.*
import org.junit.Test

class FreshContextTest {
    @Test fun freshDropsHistoryAndRecap() {
        assertEquals(emptyList<String>(), FreshContext.history(true, listOf("a", "b")))
        assertEquals("", FreshContext.recap(true, "old news"))
    }
    @Test fun normalKeepsEverything() {
        assertEquals(listOf("a", "b"), FreshContext.history(false, listOf("a", "b")))
        assertEquals("old news", FreshContext.recap(false, "old news"))
    }
    @Test fun englishCommands() {
        assertEquals(true, FreshContext.command("fresh context on"))
        assertEquals(true, FreshContext.command("Turn on fresh mode please"))
        assertEquals(false, FreshContext.command("turn off fresh mode"))
        assertEquals(false, FreshContext.command("fresh context off"))
    }
    @Test fun arabicCommands() {
        assertEquals(true, FreshContext.command("شغلي سياق نظيف"))
        assertEquals(false, FreshContext.command("وقفي السياق النظيف".replace("السياق النظيف", "سياق نظيف")))
        assertEquals(false, FreshContext.command("طفي وضع نظيف"))
    }
    @Test fun otherSentencesAreNotCommands() {
        assertNull(FreshContext.command("what is the weather"))
        assertNull(FreshContext.command("fresh bread recipe"))
        assertNull(FreshContext.command("fresh context"))
        assertNull(FreshContext.command(""))
    }
    @Test fun wordsInsideOtherWordsDoNotCount() = assertNull(FreshContext.command("my fresh context is confusing, so cone it"))
}
