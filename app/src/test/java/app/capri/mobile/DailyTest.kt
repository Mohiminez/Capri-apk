package app.capri.mobile

import org.junit.Assert.*
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime
import java.util.Random

class DailyTest {
    private val now = ZonedDateTime.of(2026, 12, 3, 15, 0, 0, 0, ZoneId.of("Asia/Baghdad"))
    private fun a(s: String, ar: Boolean = false) = Daily.answer(s, ar, now, Random(1))

    @Test fun daysUntil() {
        assertEquals("22 days to go (Friday, 25 December 2026)", a("How many days until Christmas?")!!.trimEnd('.'))
        assertTrue(a("كم باقي على 25 كانون الاول", true)!!.contains("22 يوم"))
        assertEquals("1 day to go (Friday, 4 December 2026).", a("days until 4 december"))
        assertEquals("That's today.", a("days until 3 december"))
        assertNull(a("how many days until the weekend"))
    }
    @Test fun sinceAndWeekday() {
        assertEquals("3 days ago (Monday, 30 November 2026).", a("how many days since 30 november"))
        assertTrue(a("what day is 1 january 2027")!!.startsWith("Friday"))
        assertTrue(a("شنو يوم 25 ديسمبر", true)!!.startsWith("الجمعة"))
        assertNull(a("what day is the best"))
    }
    @Test fun offsetAndAge() {
        assertEquals("Thursday, 10 December 2026", a("what's the date in 1 week"))
        assertEquals("Monday, 7 December 2026", a("4 days from now"))
        assertTrue(a("how old am i if i was born 1990")!!.contains("36"))
        assertNull(a("how old am i if i was born 1800"))
    }
    @Test fun otherCities() {
        assertEquals("It's 21:00 in Tokyo. That's 6 h ahead of you.", a("what time is it in tokyo"))
        assertTrue(a("كم الساعه في لندن", true)!!.startsWith("الساعة 12:00"))
        assertTrue(a("time in new york")!!.contains("07:00"))
        assertNull(a("time in atlantis"))
        assertNull(a("what time is it"))
    }
    @Test fun passwordAndBills() {
        val p = a("generate a strong password 20")!!.lines()[0]
        assertEquals(20, p.length)
        assertEquals(16, a("make me a password")!!.lines()[0].length)
        assertEquals(64, Daily.makePassword(500, Random(2)).length)
        assertEquals("25 each.", a("split 100 between 4"))
        assertEquals("Tip 12, total 92.", a("tip 15% on 80"))
    }
    @Test fun ordinaryChatIsLeftAlone() {
        for (s in listOf("hello", "how are you", "what is the capital of france", "tell me a joke", "ترجم هذا"))
            assertNull(a(s))
    }
}
