package app.capri.mobile

import org.junit.Assert.*
import org.junit.Test

interface FakeCb { fun onMessage(m: Any); fun onDone(); fun onError(t: Throwable) }

class FakeEngine(val chunks: List<String>, val hang: Boolean = false, val fail: Boolean = false) {
    @Volatile var cancelled = false
    @Volatile var gotExtra: Map<String, Any>? = null
    @Volatile var cb: FakeCb? = null
    fun sendMessageAsync(text: String, cb: FakeCb, extra: Map<String, Any>) {
        gotExtra = extra; this.cb = cb
        Thread {
            if (fail) { cb.onError(IllegalStateException("boom")); return@Thread }
            for (c in chunks) { Thread.sleep(5); cb.onMessage(c) }
            if (!hang) cb.onDone()
        }.start()
    }
    fun cancelProcess() { cancelled = true; cb?.onDone() }
}

class NoAsync { fun sendMessage(s: String) = s }

class LocalStreamTest {
    @Test fun gathersChunksAndStreamsThem() {
        val seen = ArrayList<String>()
        val r = LocalStream.run(FakeEngine(listOf("Hel", "lo ", "there")), "hi", mapOf("enable_thinking" to false), { seen.add(it) }, 3000)!!
        assertEquals("Hello there", r.text); assertFalse(r.timedOut)
        assertEquals(listOf("Hel", "Hello ", "Hello there"), seen)
    }
    @Test fun acceptsEnginesThatSendTheWholeTextSoFar() {
        val r = LocalStream.run(FakeEngine(listOf("Hel", "Hello", "Hello there")), "hi", emptyMap(), null, 3000)!!
        assertEquals("Hello there", r.text)
    }
    @Test fun cancelsAStuckAnswerAndKeepsWhatItSaid() {
        val e = FakeEngine(listOf("Still ", "talking"), hang = true)
        val r = LocalStream.run(e, "hi", emptyMap(), null, 300)!!
        assertTrue(r.timedOut); assertTrue(e.cancelled); assertEquals("Still talking", r.text)
    }
    @Test fun reportsErrorsOnlyWhenNothingCameBack() {
        try { LocalStream.run(FakeEngine(emptyList(), fail = true), "hi", emptyMap(), null, 3000); assertTrue("expected an error", false) } catch (e: IllegalStateException) { assertEquals("boom", e.message) }
    }
    @Test fun returnsNullWhenTheEngineHasNoStreaming() {
        assertNull(LocalStream.run(NoAsync(), "hi", emptyMap(), null, 1000))
    }
}
