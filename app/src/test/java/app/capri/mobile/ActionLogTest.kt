package app.capri.mobile

import org.junit.Assert.*
import org.junit.Test

class ActionLogTest {
    @Test fun keepsOnlyTheLastOnes() {
        var s = ""
        for (i in 1..100) s = ActionLog.push(s, "line $i", 80)
        val l = s.split("\n")
        assertEquals(80, l.size)
        assertEquals("line 100", l.last())
        assertEquals("line 21", l.first())
    }
    @Test fun neverLogsWhatWasTyped() {
        assertFalse(ActionLog.describe("hands", "type|my secret").contains("secret"))
        assertFalse(ActionLog.describe("copy", "hunter2").contains("hunter2"))
        assertTrue(ActionLog.describe("open", "WhatsApp").contains("WhatsApp"))
    }
    @Test fun blankAndMultilineAreHandled() {
        assertEquals("a", ActionLog.push("a", "  "))
        assertEquals("x y", ActionLog.push("", "x\ny"))
    }

    @Test fun recentAnswer() {
        assertTrue(ActionLog.askRecent("what did you do lately")); assertTrue(ActionLog.askRecent("وش سويتي")); assertFalse(ActionLog.askRecent("what did you do with my file yesterday"))
        assertEquals("I haven't done anything yet.", ActionLog.recentAnswer("", false))
        val a = ActionLog.recentAnswer("11-29 10:00  tag  open: A\n11-29 10:05  tag  open: B", false)
        assertTrue(a.indexOf("open: B") < a.indexOf("open: A")); assertTrue(a.contains("1. 11-29 10:05 tag open: B"))
    }
}
