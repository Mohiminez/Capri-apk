package app.capri.mobile

import app.capri.mobile.Initiative.Mode
import app.capri.mobile.Initiative.Why
import org.junit.Assert.*
import org.junit.Test

class InitiativeTest {
    private val noon = 12 * 60
    private val m = 60_000L
    private val cfg = Initiative.Cfg(Mode.OCCASIONAL)
    private fun d(c: Initiative.Cfg, now: Long, min: Int = noon, hist: List<Long> = emptyList(), fail: Long = 0, chat: Long = 0, blocked: Boolean = false) =
        Initiative.decide(c, now, min, hist, fail, chat, blocked)

    @Test fun offNeverSpeaks() = assertEquals(Why.OFF, d(Initiative.Cfg(Mode.OFF), 10 * Initiative.HOUR))
    @Test fun goesWhenAllClear() = assertEquals(Why.GO, d(cfg, 10 * Initiative.HOUR))
    @Test fun quietHoursAcrossMidnight() {
        assertTrue(Initiative.inQuiet(23 * 60 + 30, 23 * 60, 9 * 60)); assertTrue(Initiative.inQuiet(2 * 60, 23 * 60, 9 * 60))
        assertFalse(Initiative.inQuiet(9 * 60, 23 * 60, 9 * 60)); assertFalse(Initiative.inQuiet(12 * 60, 23 * 60, 9 * 60))
        assertFalse(Initiative.inQuiet(5, 600, 600))
        assertEquals(Why.QUIET_HOURS, d(cfg, 10 * Initiative.HOUR, 3 * 60))
        assertEquals(Why.GO, d(Initiative.Cfg(Mode.OCCASIONAL, quietOn = false), 10 * Initiative.HOUR, 3 * 60))
    }
    @Test fun blockedAndRecentChat() {
        val now = 10 * Initiative.HOUR
        assertEquals(Why.BLOCKED, d(cfg, now, blocked = true))
        assertEquals(Why.RECENT_CHAT, d(cfg, now, chat = now - 30_000))
        assertEquals(Why.GO, d(cfg, now, chat = now - 46_000))
    }
    @Test fun spacingByPreset() {
        val now = 10 * Initiative.HOUR
        assertEquals(Why.TOO_SOON, d(cfg, now, hist = listOf(now - 5 * m)))
        assertEquals(Why.GO, d(cfg, now, hist = listOf(now - 7 * m)))
        assertEquals(Why.TOO_SOON, d(Initiative.Cfg(Mode.CONVERSATIONAL), now, hist = listOf(now - 1 * m)))
        assertEquals(Why.GO, d(Initiative.Cfg(Mode.CONVERSATIONAL), now, hist = listOf(now - 3 * m)))
    }
    @Test fun hourBudget() {
        val now = 10 * Initiative.HOUR
        val ten = (1..10).map { now - it * 5 * m }            // 10 in the last 50 minutes
        assertEquals(Why.HOUR_FULL, d(Initiative.Cfg(Mode.OCCASIONAL), now, hist = ten))
        assertEquals(Why.GO, d(Initiative.Cfg(Mode.OCCASIONAL), now, hist = ten.map { it - 20 * m }))   // all older than the hour except 2..
    }
    @Test fun customLimitOverridesAndSpaces() {
        val c = Initiative.Cfg(Mode.CONVERSATIONAL, custom = 2)
        assertEquals(30 * m, Initiative.minGapMs(Mode.CONVERSATIONAL, 2))
        val now = 10 * Initiative.HOUR
        assertEquals(Why.TOO_SOON, d(c, now, hist = listOf(now - 20 * m)))
        assertEquals(Why.HOUR_FULL, d(c, now, hist = listOf(now - 58 * m, now - 31 * m)))
        assertEquals(10, Initiative.perHour(Mode.OCCASIONAL, 0)); assertEquals(10, Initiative.perHour(Mode.OCCASIONAL, 99))
    }
    @Test fun failureCooldown() {
        val now = 10 * Initiative.HOUR
        assertEquals(Why.COOLDOWN, d(cfg, now, fail = now - 30_000)); assertEquals(Why.GO, d(cfg, now, fail = now - 61_000))
    }
    @Test fun legacyToggleMigrates() {
        assertEquals(Mode.OCCASIONAL, Initiative.effective(-1, true)); assertEquals(Mode.OFF, Initiative.effective(-1, false))
        assertEquals(Mode.CONVERSATIONAL, Initiative.effective(2, false)); assertEquals(Mode.OFF, Initiative.effective(0, true))
    }
    @Test fun logKeepsOnlyTheLastHour() {
        val now = 5 * Initiative.HOUR
        val s = Initiative.addLog(Initiative.addLog("", now - 2 * Initiative.HOUR), now - 10 * m)
        assertEquals(listOf(now - 10 * m), Initiative.parseLog(Initiative.addLog("", now - 10 * m)))
        assertEquals(2, Initiative.parseLog(Initiative.addLog(s, now)).size - 0 + 0 - 0)
    }
    @Test fun promptAllowsSilence() {
        assertTrue(Initiative.prompt(Mode.OCCASIONAL, false, 21).contains("NOTHING")); assertTrue(Initiative.prompt(Mode.CONVERSATIONAL, true, 3).contains("night"))
    }
}
