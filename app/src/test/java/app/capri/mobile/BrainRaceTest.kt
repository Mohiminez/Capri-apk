package app.capri.mobile

import org.junit.Assert.*
import org.junit.Test

class BrainRaceTest {
    private val rs = listOf(RaceResult("Claude", 2300, null), RaceResult("Gemini", 900, null), RaceResult("DeepSeek", 0, "HTTP 401"), RaceResult("Groq", 400, null))
    @Test fun fastestFirstFailuresLast() {
        assertEquals(listOf("Groq", "Gemini", "Claude", "DeepSeek"), BrainRace.rank(rs).map { it.name })
    }
    @Test fun linesFormat() {
        val l = BrainRace.lines(rs, false)
        assertEquals("\u2605 Groq: 400 ms  \u2190 fastest", l[0])
        assertEquals("\u2714 Claude: 2.3 s", l[2])
        assertTrue(l[3].startsWith("\u2716 DeepSeek"))
    }
    @Test fun allFailed() {
        assertTrue(BrainRace.summary(listOf(RaceResult("A", 0, "x")), false).startsWith("Every brain failed"))
        assertTrue(BrainRace.summary(emptyList(), true).contains("ما عندك"))
    }
}
