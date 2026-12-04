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

    @Test fun saysWhoCannotRunIt() {
        assertEquals(LocalTune.Fit.GOOD, LocalTune.capability(7600, listOf("arm64-v8a", "armeabi-v7a"), 34).fit)
        assertEquals(LocalTune.Fit.TIGHT, LocalTune.capability(3000, listOf("arm64-v8a"), 30).fit)
        assertEquals(LocalTune.Fit.NO, LocalTune.capability(2000, listOf("arm64-v8a"), 30).fit)
        assertEquals(LocalTune.Fit.NO, LocalTune.capability(8000, listOf("armeabi-v7a"), 30).fit)
        assertEquals(LocalTune.Fit.NO, LocalTune.capability(8000, listOf("x86_64"), 34).fit)
        assertTrue(LocalTune.capability(2000, listOf("arm64-v8a"), 30).ar.contains("2000"))
    }
    @Test fun verifiesAndMirrorsDownloads() {
        val h = "a".repeat(64)
        assertEquals(h, LocalTune.parseEtag("\"" + h + "\"")); assertEquals(h, LocalTune.parseEtag("W/\"" + h.uppercase() + "\""))
        assertNull(LocalTune.parseEtag("abc123")); assertNull(LocalTune.parseEtag(null))
        val u = "https://huggingface.co/litert-community/x/resolve/main/m.litertlm"
        assertEquals("https://hf-mirror.com/litert-community/x/resolve/main/m.litertlm", LocalTune.mirror(u))
        assertNull(LocalTune.mirror("https://example.com/m.litertlm"))
        assertEquals(u, LocalTune.addressFor(u, 1)); assertEquals(u, LocalTune.addressFor(u, 2))
        assertTrue(LocalTune.addressFor(u, 3).startsWith("https://hf-mirror.com/"))
        assertEquals("https://example.com/m", LocalTune.addressFor("https://example.com/m", 4))
        assertFalse(LocalTune.tooHot(3)); assertTrue(LocalTune.tooHot(4))
    }

    @Test fun repairsBrokenTags() {
        assertEquals("On it. [[open:YouTube]]", LocalTune.repairTags("On it. [open:YouTube]"))
        assertEquals("On it. [[open:YouTube]]", LocalTune.repairTags("On it. [[ Open : YouTube ]]"))
        assertEquals("On it. [[open:YouTube]]", LocalTune.repairTags("On it. {{open:YouTube}}"))
        assertEquals("On it. [[open:YouTube]]", LocalTune.repairTags("On it. [[open:YouTube]"))
        assertEquals("On it. [[open:YouTube]]", LocalTune.repairTags("On it. \uFF3B\uFF3Bopen:YouTube\uFF3D\uFF3D"))
        assertEquals("Sure.", LocalTune.repairTags("Sure. [[open:You"))
        assertEquals("Ok. [[timer:300|Timer]]", LocalTune.repairTags("Ok. [[timer:300|Timer]] [[timer:300|Timer]]"))
        assertEquals("Nothing [x] here [[unknown:y]]", LocalTune.repairTags("Nothing [x] here [[unknown:y]]"))
        assertEquals("حاضر. [[open:يوتيوب]]", LocalTune.repairTags("حاضر. [open:يوتيوب]"))
    }
    @Test fun fallsBackToASmallerModelWhenMemoryIsShort() {
        val m = mapOf("big.litertlm" to 3660, "mid.litertlm" to 2590, "small.litertlm" to 600)
        assertEquals("big.litertlm", LocalTune.pickFitting(6000, "big.litertlm", m))
        assertEquals("mid.litertlm", LocalTune.pickFitting(2000, "big.litertlm", m))
        assertEquals("small.litertlm", LocalTune.pickFitting(500, "big.litertlm", m))
        assertEquals("big.litertlm", LocalTune.pickFitting(100, "big.litertlm", m))
        assertEquals("big.litertlm", LocalTune.pickFitting(100, "big.litertlm", mapOf("big.litertlm" to 3660)))
        assertTrue(LocalTune.shouldUnload(10)); assertTrue(LocalTune.shouldUnload(15)); assertFalse(LocalTune.shouldUnload(20)); assertFalse(LocalTune.shouldUnload(5)); assertTrue(LocalTune.shouldUnload(80))
    }
    @Test fun scoresTheQualityCheck() {
        val open = LocalTune.cases[0]; val chat = LocalTune.cases[3]
        assertTrue(LocalTune.score(open, "On it, choom. [open:YouTube]", false).first)
        assertFalse(LocalTune.score(open, "Sure, opening it.", false).first)
        assertFalse(LocalTune.score(chat, "Hi! [[open:YouTube]]", false).first)
        assertTrue(LocalTune.score(chat, "I'm Capri, your phone companion.", false).first)
        assertFalse(LocalTune.score(chat, "x ".repeat(400), false).first)
        assertTrue(LocalTune.score(LocalTune.cases[0], "حاضر. [[open:يوتيوب]]", true).first)
        assertFalse(LocalTune.score(LocalTune.cases[3], "I am Capri and I live on your phone.", true).first)
        assertFalse(LocalTune.score(open, "", false).first)
    }
}
