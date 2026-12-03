package app.capri.mobile

import org.junit.Assert.*
import org.junit.Test

class LocalTuneTest {
    @Test fun picksTheBalancedModelThatFits() {
        val ram = listOf(7000, 5000, 3500, 0); val bal = listOf(false, true, false, false)
        assertEquals(1, LocalTune.recommend(7600, ram, bal))   // an 8 GB phone: Gemma E2B, not the slower E4B
        assertEquals(1, LocalTune.recommend(5500, ram, bal))
        assertEquals(2, LocalTune.recommend(4000, ram, bal))
        assertEquals(3, LocalTune.recommend(2000, ram, bal))
        assertEquals(3, LocalTune.recommend(100, ram, bal))
    }
    @Test fun cleansSmallModelOutput() {
        assertEquals("Hello there.", LocalTune.clean("<think>hmm</think>Hello there.<|im_end|>"))
        assertEquals("Hi.", LocalTune.clean("<think>never ends and runs on").ifEmpty { "Hi." })
        assertEquals("", LocalTune.clean("<think>never ends"))
        assertEquals("Fine.", LocalTune.clean("model\nFine.<end_of_turn>"))
        assertEquals("I smile at you", LocalTune.clean("*I smile* at you").replace("I smile at you", "I smile at you"))
        assertEquals("Heh. Go on.", LocalTune.clean("Heh. Go on. Heh. Go on. Heh. Heh."))
        assertTrue(LocalTune.clean("a. ".repeat(10) + "b".repeat(2000)).length <= 1400)
    }
    @Test fun fitsLongConversationsIntoSmallContexts() {
        val turns = (1..20).flatMap { listOf("user" to "x".repeat(400), "assistant" to "y".repeat(400)) }
        val f = LocalTune.fit("sys ".repeat(100), turns, "new question", 4096)
        assertTrue(f.dropped > 0)
        assertEquals("user", f.turns.first().first)
        assertEquals("new question", f.user)
        val total = LocalTune.tokens(f.system) + f.turns.sumOf { LocalTune.tokens(it.second) + 4 } + LocalTune.tokens(f.user)
        assertTrue(total <= 4096 - 450)
        val huge = LocalTune.fit("s".repeat(20000), emptyList(), "u".repeat(20000), 4096)
        assertTrue(huge.cut)
        assertTrue(LocalTune.tokens(huge.system) + LocalTune.tokens(huge.user) <= 4096 - 450 + 40)
        val small = LocalTune.fit("short", listOf("user" to "hi", "assistant" to "yo"), "ok", 4096)
        assertEquals(0, small.dropped); assertFalse(small.cut)
    }
    @Test fun arabicCostsMoreTokens() {
        assertTrue(LocalTune.tokens("مرحبا كيف حالك اليوم يا صديقي") > LocalTune.tokens("hello how are you today my friend") )
    }
    @Test fun recognisesAConversationItAlreadyHolds() {
        val held = listOf("user" to "hi", "assistant" to "Hey choom. [[emote:heart]]", "user" to "how are you", "assistant" to "Fine.")
        assertTrue(LocalTune.continues(held, listOf("user" to "hi", "assistant" to "Hey choom.", "user" to "how are you", "assistant" to "Fine.")))
        assertTrue(LocalTune.continues(held, listOf("user" to "how are you", "assistant" to "Fine.")))
        assertFalse(LocalTune.continues(held, listOf("user" to "something else", "assistant" to "Fine.")))
        assertFalse(LocalTune.continues(held, emptyList()))
        assertFalse(LocalTune.continues(emptyList(), listOf("user" to "hi")))
    }
    @Test fun resumableDownloads() {
        assertNull(LocalTune.rangeHeader(0)); assertEquals("bytes=1048576-", LocalTune.rangeHeader(1048576))
        assertEquals(2590000000L, LocalTune.contentRangeTotal("bytes 1048576-2589999999/2590000000"))
        assertEquals(-1L, LocalTune.contentRangeTotal("bytes */*")); assertEquals(-1L, LocalTune.contentRangeTotal(null))
        assertEquals(300_000_000L, LocalTune.spaceNeededBytes(100, 100))
        assertEquals(1_300_000_000L, LocalTune.spaceNeededBytes(1_000_000_000L, 0))
    }
    @Test fun memoryKeepAndGpuGuard() {
        assertTrue(LocalTune.memoryOk(1700, 2590)); assertFalse(LocalTune.memoryOk(1000, 2590))
        assertEquals(1, LocalTune.defaultKeep(7600)); assertEquals(0, LocalTune.defaultKeep(3000))
        assertEquals(120_000L, LocalTune.keepMs(0)); assertTrue(LocalTune.keepMs(3) > 1_000_000_000L)
        assertFalse(LocalTune.useGpu(true, true)); assertTrue(LocalTune.useGpu(true, false)); assertFalse(LocalTune.useGpu(false, false))
    }
    @Test fun failuresAreExplained() {
        assertTrue(LocalTune.friendly("std::bad_alloc", false).contains("out of memory"))
        assertTrue(LocalTune.friendly("Failed to create OpenCL context", true).contains("معالج الرسوم"))
        assertTrue(LocalTune.friendly("invalid magic number", false).contains("damaged"))
        assertTrue(LocalTune.friendly("weird thing", false).contains("weird thing"))
        assertEquals("no offline model yet", LocalTune.friendly("no offline model yet", false))
    }
    @Test fun samplersFitTheModel() {
        assertEquals(0.5, LocalTune.sampler("qwen3-0.6b.litertlm").third, 0.0)
        assertEquals(0.8, LocalTune.sampler("gemma-4-e2b.litertlm").third, 0.0)
        assertEquals(8192, LocalTune.ctxTokens("gemma-4-e4b.litertlm")); assertEquals(4096, LocalTune.ctxTokens("qwen2.5-1.5b.litertlm"))
    }
}
