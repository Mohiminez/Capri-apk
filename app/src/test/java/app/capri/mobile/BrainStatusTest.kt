package app.capri.mobile

import org.junit.Assert.*
import org.junit.Test

class BrainStatusTest {
    @Test fun states() {
        assertEquals(BrainStatus.State.OFF, BrainStatus.of(true, false, "Gemini (free key)", "m", true, false, false).state)
        assertEquals(BrainStatus.State.READY, BrainStatus.of(false, true, "On this phone", "Gemma 4 E2B", false, true, false).state)
        assertEquals(BrainStatus.State.MODEL_MISSING, BrainStatus.of(false, true, "On this phone", "", false, false, false).state)
        assertEquals(BrainStatus.State.NEEDS_KEY, BrainStatus.of(false, false, "Groq (free key, very fast)", "x", false, false, false).state)
        val l = BrainStatus.of(false, false, "Groq (free key, very fast)", "llama", true, false, false)
        assertEquals("Groq", l.title); assertEquals("llama", l.detail)
    }
}
