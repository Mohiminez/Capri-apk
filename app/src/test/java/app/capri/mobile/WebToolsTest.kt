package app.capri.mobile

import org.junit.Assert.*
import org.junit.Test

class WebToolsTest {
    @Test fun parsesGoodLines() {
        val t = WebTools.parse("# my tools\nfx | exchange rates | https://api.exchangerate.host/convert?from={q}\n- off1 | disabled one | https://example.com/?q={q}\nbad line\n")
        assertEquals(2, t.size); assertEquals("fx", t[0].name); assertTrue(t[0].on); assertFalse(t[1].on)
        assertEquals("api.exchangerate.host", t[0].host)
    }
    @Test fun blocksUnsafeHosts() {
        for (h in listOf("localhost", "127.0.0.1", "10.0.0.5", "192.168.1.1", "172.16.0.1", "172.31.255.1", "169.254.169.254", "router.local", "intranet", "100.64.0.1", "2130706433", "[::1]", "x.internal", "0.0.0.0"))
            assertFalse(h, WebTools.safeHost(h))
        for (h in listOf("example.com", "api.github.com", "8.8.8.8", "172.32.0.1")) assertTrue(h, WebTools.safeHost(h))
    }
    @Test fun rejectsHttpAndReservedNames() {
        assertEquals(0, WebTools.parse("a1 | x | http://example.com/{q}").size)
        assertEquals(0, WebTools.parse("web | x | https://example.com/{q}").size)
        assertEquals(0, WebTools.parse("n | x | https://example.com/{q}").size)
        assertEquals(0, WebTools.parse("ok | x | https://192.168.0.2/{q}").size)
    }
    @Test fun explainsWhatWasIgnored() {
        val p = WebTools.problems("fx | rates | https://example.com/{q}\nbroken\nweb | x | https://example.com/\nlan | x | https://10.1.1.1/")
        assertEquals(3, p.size); assertTrue(p[0].contains("3 parts")); assertTrue(p[1].contains("already")); assertTrue(p[2].contains("network"))
    }
    @Test fun buildsEncodedUrl() {
        val t = WebTools.parse("fx | rates | https://example.com/api?q={q}")[0]
        assertEquals("https://example.com/api?q=usd+to+iqd+%26+more", WebTools.url(t, "usd to iqd & more"))
        assertEquals(200, WebTools.url(t, "a".repeat(500)).length - "https://example.com/api?q=".length)
    }
    @Test fun findsOnlyEnabled() {
        val t = WebTools.parse("fx | rates | https://example.com/{q}\n- old | gone | https://example.com/{q}")
        assertNotNull(WebTools.find(t, " FX ")); assertNull(WebTools.find(t, "old")); assertNull(WebTools.find(t, "zzz"))
    }
    @Test fun splitsTagArgument() {
        assertEquals("fx" to "usd to iqd", WebTools.split("fx|usd to iqd")); assertEquals("fx" to "", WebTools.split("fx"))
    }
    @Test fun promptLine() {
        assertEquals("", WebTools.promptLine(emptyList()))
        val s = WebTools.promptLine(WebTools.parse("fx | exchange rates | https://example.com/{q}"))
        assertTrue(s.contains("[[tool:fx|input]] exchange rates")); assertTrue(s.contains("untrusted"))
    }
}
