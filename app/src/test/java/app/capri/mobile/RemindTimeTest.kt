package app.capri.mobile

import org.junit.Assert.*
import org.junit.Test
import java.time.LocalDateTime

class RemindTimeTest {
    private val now = LocalDateTime.of(2026, 12, 1, 10, 0)   // a Tuesday
    private fun p(s: String) = RemindTime.parse(s, now)
    private fun at(s: String) = p(s)?.at?.toString()

    @Test fun tomorrowTimeFirst() {
        val d = p("remind me tomorrow at 8am to call Mum")!!
        assertEquals("2026-12-02T08:00", d.at.toString()); assertEquals("call Mum", d.task)
    }
    @Test fun taskFirstDate() {
        val d = p("Remind me to renew the pass on 5 December at 9")!!
        assertEquals("2026-12-05T09:00", d.at.toString()); assertEquals("renew the pass", d.task)
    }
    @Test fun monthFirstNoTime() { assertEquals("2026-12-25T09:00", at("remind me on December 25 to buy gifts")) }
    @Test fun pastDateGoesNextYear() { assertEquals("2027-03-02T09:00", at("remind me on 2 March to pay rent")) }
    @Test fun inDays() { val d = p("remind me to call Dad in 2 days")!!; assertEquals("2026-12-03T10:00", d.at.toString()); assertEquals("call Dad", d.task) }
    @Test fun inHalfHour() { val d = p("remind me in half an hour to stretch")!!; assertEquals(1800L, d.relSecs); assertEquals("stretch", d.task) }
    @Test fun relativeTag() { assertEquals("+600|call Mum", RemindTime.tag(p("remind me to call Mum in 10 minutes")!!)) }
    @Test fun atNextOccurrence() { assertEquals("2026-12-01T17:00", at("remind me at 5 to leave")) }
    @Test fun atTimePassedTomorrow() { assertEquals("2026-12-02T08:00", at("remind me to take pills at 8am")) }
    @Test fun tonight() { assertEquals("2026-12-01T21:00", at("remind me tonight at 9 to lock up")) }
    @Test fun twentyFourHour() { assertEquals("2026-12-01T21:30", at("remind me to stand up at 21:30")) }
    @Test fun weekday() { assertEquals("2026-12-04T09:00", at("remind me on friday to send the report")) }
    @Test fun arabicTomorrow() { val d = p("ذكرني بكرة الساعة ٨ الصبح اشتري خبز")!!; assertEquals("2026-12-02T08:00", d.at.toString()); assertEquals("اشتري خبز", d.task) }
    @Test fun arabicAfterTwoDays() { val d = p("ذكرني بعد يومين اتصل بأمي")!!; assertEquals("2026-12-03T10:00", d.at.toString()); assertEquals("اتصل بأمي", d.task) }
    @Test fun notAReminder() { assertNull(p("what is the weather tomorrow")); assertNull(p("remind me to call Mum")) }
    @Test fun list() { assertTrue(RemindTime.isList("What reminders do I have?")); assertTrue(RemindTime.isList("شنو تذكيراتي")); assertFalse(RemindTime.isList("remind me to list reminders")) }
    @Test fun cancel() {
        assertEquals("call mum", RemindTime.cancelWhat("Cancel the call Mum reminder"))
        assertEquals("*", RemindTime.cancelWhat("cancel all my reminders"))
        assertEquals("خبز", RemindTime.cancelWhat("الغي تذكير خبز"))
        assertNull(RemindTime.cancelWhat("cancel the meeting"))
    }
    @Test fun listLine() {
        assertEquals("You have no reminders.", RemindTime.listLine(emptyList(), now, false))
        assertTrue(RemindTime.listLine(listOf(now.plusDays(1) to "call Mum"), now, false).contains("tomorrow 10:00 call Mum"))
    }

    @Test fun leftQuestionsAreRecognised() {
        for (q in listOf("how much time is left", "How long until my reminder?", "when is my next reminder", "time left on my timer", "كم باقي", "كم باقي على المؤقت", "قد ايش باقي على التذكير"))
            assertTrue(q, RemindTime.isLeft(q))
        for (q in listOf("remind me in 10 minutes to call mum", "what time is it", "كم الساعة")) assertFalse(q, RemindTime.isLeft(q))
    }
    @Test fun leftLineSaysHowLong() {
        val now = java.time.LocalDateTime.of(2026, 12, 8, 10, 0)
        val items = listOf(now.plusMinutes(95) to "call mum", now.plusMinutes(10) to "tea")
        assertEquals("10 min left until: tea.", RemindTime.leftLine(items, now, false))
        assertEquals("باقي 1 ساعة و35 دقيقة على: call mum.", RemindTime.leftLine(listOf(items[0]), now, true))
        assertEquals("You have no reminders.", RemindTime.leftLine(emptyList(), now, false))
    }
}
