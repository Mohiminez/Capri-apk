package app.capri.mobile

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LiteAndErrorsTest {
    @Test fun offlineSwitchesTheBrainAndRemembersTheOldOne() {
        val on = LiteChoices(offlineOnly = true).writes(0, false, 3, -1, 9)
        assertEquals(9, on["provider"]); assertEquals(3, on["liteProvider"])
        val off = LiteChoices().writes(0, true, 9, 3, 9)
        assertEquals(3, off["provider"]); assertEquals(-1, off["liteProvider"])
        assertNull(LiteChoices().writes(0, false, 9, -1, 9)["provider"])   // someone who chose offline themselves stays offline
    }

    @Test fun motionIsOnlyTouchedWhenTheChoiceMovesIt() {
        assertNull(LiteChoices().writes(2, false, 0, -1, 9)["motionMode"])
        assertEquals(3, LiteChoices.LITE.writes(2, false, 0, -1, 9)["motionMode"])
        assertEquals(0, LiteChoices().writes(3, false, 0, -1, 9)["motionMode"])
        assertTrue(!UiMath.motion(3, true, false)); assertTrue(UiMath.motion(1, false, false)); assertTrue(!UiMath.motion(0, false, false))
    }

    @Test fun aFloatingBodyTurnedOffStaysOff() {
        assertNull(LiteChoices().writes(0, false, 0, -1, 9)["j3dFloat"])
        assertEquals(false, LiteChoices.LITE.writes(0, false, 0, -1, 9)["j3dFloat"])
        assertEquals(true, LiteChoices().writes(3, false, 0, -1, 9)["j3dFloat"])
    }

    @Test fun historyKeepsFortyNewestFirst() {
        var f = ""
        for (i in 1..45) f = ErrorHistory.add(f, "When: $i\nline two")
        val all = ErrorHistory.read(f)
        assertEquals(40, all.size); assertTrue(all[0].startsWith("When: 45")); assertTrue(all[39].startsWith("When: 6\n"))
    }

    @Test fun scrubRemovesWhatIsPrivate() {
        val s = ErrorHistory.scrub("Mohi at /data/user/0/app.capri.mobile/files/x.txt mail a.b@mail.example.com key sk-abcdefgh12345 url?key=SECRET1&x=1", listOf("Mohi"))
        for (bad in listOf("Mohi", "/data/", "example.com", "abcdefgh", "SECRET1")) assertTrue(bad + " in " + s, !s.contains(bad))
        assertTrue(s.contains("[email]") && s.contains("[path]") && s.contains("[key]") && s.contains("x=1"))
        assertTrue(ErrorHistory.scrub("at app.capri.mobile.CapriService.onStartCommand(CapriService.kt:195)").contains("CapriService.kt:195"))
    }

    @Test fun emailsAreFoundQuickly() {
        assertEquals("to [email]. ok @x a@b c", Shield.redact("to me.too+x@a-b.co.uk. ok @x a@b c"))
        val long = "a".repeat(20000) + " " + "b.".repeat(10000) + "@"
        val t = System.currentTimeMillis()
        Shield.redact(long); ActionLog.scrub(long)
        assertTrue(System.currentTimeMillis() - t < 800)
    }

    @Test fun aTextSizeNotKeptGoesBack() {
        assertNull(SizeTrial.expired(SizeTrial.NONE, 0, 100000))
        assertNull(SizeTrial.expired(1, 1000, 5000))
        assertEquals(1, SizeTrial.expired(1, 1000, 11000)); assertEquals(1, SizeTrial.expired(1, 5000, 1000))
        assertEquals(6, SizeTrial.secondsLeft(1000, 5000))
    }
}
