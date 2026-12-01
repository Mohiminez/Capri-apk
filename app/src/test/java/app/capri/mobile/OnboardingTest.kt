package app.capri.mobile

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class OnboardingTest {
    @Test fun flowFollowsTheDesktopOrder() {
        assertEquals(Onboarding.KEY, Onboarding.after(Onboarding.PICK, Onboarding.FREE))
        assertEquals(Onboarding.KEY, Onboarding.after(Onboarding.PICK, Onboarding.OWN))
        assertEquals(Onboarding.ME, Onboarding.after(Onboarding.PICK, Onboarding.LOCAL))
        assertEquals(Onboarding.ME, Onboarding.after(Onboarding.PICK, Onboarding.NOAI))
        var s = Onboarding.ME; val seen = ArrayList<Int>()
        while (s != Onboarding.DONE) { seen.add(s); s = Onboarding.after(s, Onboarding.FREE) }
        assertEquals(listOf(Onboarding.ME, Onboarding.VOICE, Onboarding.ACCESS, Onboarding.EXTRAS, Onboarding.JOB), seen)
        assertEquals(Onboarding.DONE, Onboarding.after(Onboarding.EXTRAS, Onboarding.NOAI))
    }

    @Test fun backGoesTheWayWeCame() {
        assertEquals(Onboarding.KEY, Onboarding.before(Onboarding.ME, Onboarding.FREE))
        assertEquals(Onboarding.PICK, Onboarding.before(Onboarding.ME, Onboarding.LOCAL))
        assertEquals(Onboarding.PICK, Onboarding.before(Onboarding.KEY, Onboarding.OWN))
        assertEquals(Onboarding.EXTRAS, Onboarding.before(Onboarding.JOB, Onboarding.FREE))
    }

    @Test fun keys() {
        assertEquals("AIzaSyABCDEFGH", Onboarding.cleanKey("  \"AIzaSyABCDEFGH\"\n"))
        assertNull(Onboarding.cleanKey("")); assertNull(Onboarding.cleanKey("short")); assertNull(Onboarding.cleanKey("two words here")); assertNull(Onboarding.cleanKey("a".repeat(400)))
        assertNull(Onboarding.cleanKey(null))
    }

    @Test fun looksAreFoundAgain() {
        assertEquals(0, Onboarding.lookOf(listOf("", "", "", "", "")))
        for (i in 1 until Onboarding.looks.size) {
            val c = Onboarding.looks[i].colours!!
            assertEquals(5, c.size); assertEquals(i, Onboarding.lookOf(c.map { it.lowercase() }))
            assertTrue(c.all { it.isEmpty() || Regex("^#[0-9A-Fa-f]{6}$").matches(it) })
        }
        assertEquals(-1, Onboarding.lookOf(listOf("#123456", "", "", "", "")))
    }

    @Test fun jobsAndVibes() {
        for (h in listOf(9, 23)) { val j = Onboarding.jobs(h); assertEquals(3, j.size); assertTrue(j.all { it.label.length <= 24 && Onboarding.job(it.said) == it.said }); assertEquals(3, j.map { it.said }.distinct().size) }
        assertNull(Onboarding.job("   ")); assertEquals("remind me", Onboarding.job(" remind me ")); assertEquals(500, Onboarding.job("a".repeat(900))!!.length)
        assertEquals(0, Onboarding.vibeOf(-3)); assertEquals(2, Onboarding.vibeOf(9)); assertEquals(3, Onboarding.vibes.size)
    }

    @Test fun onlyNewcomersSeeIt() {
        assertTrue(Onboarding.needed(false, false, 0))
        assertFalse(Onboarding.needed(true, false, 0)); assertFalse(Onboarding.needed(false, true, 0)); assertFalse(Onboarding.needed(false, false, 60))
    }
}
