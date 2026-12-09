package app.capri.mobile

import org.junit.Assert.*
import org.junit.Test

class ReplyCacheTest {
    private fun snd(n: Int, b: Int = 1) = ByteArray(n) { b.toByte() }
    @Test fun hitAndMiss() {
        val c = ReplyCache(); val k = ReplyCache.key(2, "v", "hello")
        assertNull(c.get(k)); c.put(k, snd(10)); assertEquals(10, c.get(k)!!.size)
    }
    @Test fun keyChangesWithEngineVoiceAndText() {
        assertNotEquals(ReplyCache.key(1, "v", "hi"), ReplyCache.key(2, "v", "hi"))
        assertNotEquals(ReplyCache.key(1, "v", "hi"), ReplyCache.key(1, "w", "hi"))
        assertNotEquals(ReplyCache.key(1, "v", "hi"), ReplyCache.key(1, "v", "ho"))
        assertEquals(ReplyCache.key(1, "v", "hi"), ReplyCache.key(1, "v", "  hi "))
    }
    @Test fun oldestGoesFirst() {
        val c = ReplyCache(2); c.put("a", snd(1)); c.put("b", snd(1)); c.put("c", snd(1))
        assertNull(c.get("a")); assertNotNull(c.get("b")); assertNotNull(c.get("c")); assertEquals(2, c.size())
    }
    @Test fun recentlyUsedStays() {
        val c = ReplyCache(2); c.put("a", snd(1)); c.put("b", snd(1)); c.get("a"); c.put("c", snd(1))
        assertNotNull(c.get("a")); assertNull(c.get("b"))
    }
    @Test fun zeroLimitDisables() {
        val c = ReplyCache(0); c.put("a", snd(1)); assertNull(c.get("a")); assertEquals(0, c.size())
    }
    @Test fun limitIsClamped() { assertEquals(20, ReplyCache.clampLimit(99)); assertEquals(0, ReplyCache.clampLimit(-3)) }
    @Test fun loweringTheLimitPrunes() {
        val c = ReplyCache(5); for (i in 1..5) c.put("k$i", snd(1)); c.setLimit(2); assertEquals(2, c.size()); assertNotNull(c.get("k5"))
    }
    @Test fun emptyAndHugeSoundsAreIgnored() {
        val c = ReplyCache(); c.put("e", ByteArray(0)); c.put("h", ByteArray(ReplyCache.MAX_REPLY_BYTES + 1))
        assertEquals(0, c.size())
    }
    @Test fun totalBytesCap() {
        val c = ReplyCache(20); val big = ReplyCache.MAX_REPLY_BYTES
        c.put("a", snd(big)); c.put("b", snd(big)); c.put("c", snd(big))
        assertTrue(c.totalBytes() <= ReplyCache.MAX_TOTAL_BYTES); assertNull(c.get("a"))
    }
    @Test fun replacingSameKeyKeepsByteCountRight() {
        val c = ReplyCache(); c.put("a", snd(100)); c.put("a", snd(40)); assertEquals(40L, c.totalBytes()); assertEquals(1, c.size())
    }
    @Test fun clearEmpties() { val c = ReplyCache(); c.put("a", snd(5)); c.clear(); assertEquals(0, c.size()); assertEquals(0L, c.totalBytes()) }
}
