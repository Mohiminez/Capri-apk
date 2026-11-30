package app.capri.mobile

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class DashTest {
    @Test fun greetings() {
        assertEquals("صباح الخير", Dash.greeting(8, true)); assertEquals("Good evening", Dash.greeting(19, false))
        assertEquals("سهرة طيبة", Dash.greeting(2, true)); assertEquals("Good afternoon", Dash.greeting(12, false))
        for (h in 0..23) assertTrue(Dash.greeting(h, true).isNotEmpty())
    }

    @Test fun dates() {
        val d = LocalDate.of(2026, 11, 30)
        assertEquals("الاثنين ٣٠ نوفمبر", Dash.dateLine(d, true)); assertEquals("Monday, November 30", Dash.dateLine(d, false))
        assertTrue(Dash.hijriLine(d, true).endsWith("هـ"))
    }

    @Test fun chips() {
        assertEquals("32k tokens · 50%", Dash.tokenChip(32000, 64000, false)); assertEquals("950 tokens", Dash.tokenChip(950, 0, false))
        assertEquals("No reminders", Dash.reminderChip(0, false)); assertEquals("1 reminder", Dash.reminderChip(1, false)); assertEquals("٣ تذكير".replace("٣", "3"), Dash.reminderChip(3, true))
        assertEquals("Start a streak", Dash.streakChip(1, false)); assertEquals("5-day streak", Dash.streakChip(5, false))
        for (h in 0..23) Dash.sky(h)
    }
}
