package app.capri.mobile

import org.junit.Assert.*
import org.junit.Test

class ContextWindowTest {
    private fun u(t: String) = ContextWindow.M("user", t)
    private fun a(t: String) = ContextWindow.M("assistant", t)

    @Test fun countLimitSplitsOldFromRecent() {
        val all = (1..10).map { u("m$it") }
        val s = ContextWindow.split(all, 4, 10_000)
        assertEquals(listOf("m7", "m8", "m9", "m10"), s.recent.map { it.text })
        assertEquals(6, s.older.size)
    }
    @Test fun sizeLimitBeatsCount() {
        val all = listOf(u("a"), u("b"), u("x".repeat(5000)), u("c"))
        val s = ContextWindow.split(all, 20, 1000)
        assertEquals(listOf("c"), s.recent.map { it.text })
        assertEquals(3, s.older.size)
    }
    @Test fun lastMessageAlwaysKeptButCut() {
        val s = ContextWindow.split(listOf(u("x".repeat(5000))), 20, 1000)
        assertEquals(1000, s.recent[0].text.length)
    }
    @Test fun nothingOlderMeansNoDigest() {
        assertEquals("", ContextWindow.digest(emptyList()))
    }
    @Test fun digestKeepsPersonalFactsLonger() {
        val d = ContextWindow.digest(listOf(u("My name is Ali and I live in Basra, near the old market square by the river."), a("Nice to meet you, Ali. Anything else?")))
        assertTrue(d.contains("Basra"))
        assertTrue(d.contains("you: Nice to meet you, Ali."))
    }
    @Test fun digestDropsActionTags() {
        val d = ContextWindow.digest(listOf(u("open youtube"), a("[[open:youtube]] Opening it now.")))
        assertFalse(d.contains("[["))
    }
    @Test fun digestIsBoundedAndKeepsNewest() {
        val older = (1..100).flatMap { listOf(u("question number $it about something"), a("answer number $it here.")) }
        val d = ContextWindow.digest(older, 400)
        assertTrue(d.length <= 400 + 80)
        assertTrue(d.contains("number 100"))
        assertFalse(d.contains("number 1 "))
    }
    @Test fun arabicSentenceEnds() {
        val d = ContextWindow.digest(listOf(u("اسمي محمد؟ وانا اسكن بغداد"), a("اهلا محمد. كيف اقدر اساعدك؟")))
        assertTrue(d.contains("اسمي"))
    }
}
