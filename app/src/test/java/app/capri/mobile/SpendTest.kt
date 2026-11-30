package app.capri.mobile

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SpendTest {
    @Test fun usageFromAnswer() {
        val u = Spend.usageFrom("{\"choices\":[],\"usage\":{\"prompt_tokens\":123,\"completion_tokens\":45,\"total_tokens\":168}}")!!
        assertEquals(123L, u.first); assertEquals(45L, u.second)
        assertNull(Spend.usageFrom("{\"choices\":[]}"))
    }

    @Test fun quotaFromHeaders() {
        val h = mapOf("x-ratelimit-remaining-tokens" to "5400", "x-ratelimit-limit-tokens" to "6000", "x-ratelimit-remaining-requests" to "28", "x-ratelimit-limit-requests" to "30", "x-ratelimit-reset-tokens" to "2.5s")
        val q = Spend.quotaFrom({ h[it] }, 1000L)!!
        assertEquals(5400L, q.remTok); assertEquals(30L, q.limReq)
        val r = Spend.quotaRead(Spend.quotaWrite(q))!!
        assertEquals(5400L, r.remTok); assertEquals("2.5s", r.reset); assertEquals(1000L, r.at)
        assertNull(Spend.quotaFrom({ null }, 1L)); assertNull(Spend.quotaRead("junk"))
        assertTrue(Spend.quotaLine(q, "Groq", 1000L + 120000L, false).contains("5.4k of 6.0k tokens"))
        assertTrue(Spend.quotaLine(q, "Groq", 1000L, true).contains("المتبقي"))
    }

    @Test fun budget() {
        assertEquals(50, Spend.percentUsed(1000, 500)); assertEquals(100, Spend.percentUsed(1000, 5000)); assertEquals(0, Spend.percentUsed(0, 5))
        assertTrue(Spend.budgetLine(1000, 400, false).contains("600 left"))
        assertTrue(Spend.budgetLine(0, 0, true).contains("ما حددت"))
    }

    @Test fun addsAndSums() {
        var raw = ""
        raw = Spend.add(raw, 100, 10, 5); raw = Spend.add(raw, 100, 20, 5); raw = Spend.add(raw, 99, 1, 1)
        assertEquals(40L, Spend.today(raw, 100).tokens); assertEquals(2, Spend.today(raw, 100).asks); assertEquals(42L, Spend.week(raw, 100).tokens)
    }
}
