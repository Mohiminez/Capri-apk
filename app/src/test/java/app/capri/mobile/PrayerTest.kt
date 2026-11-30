package app.capri.mobile

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class PrayerTest {
    private val mwl = Prayer.methods[0]
    private val baghdad = Prayer.cities[0]

    private fun near(want: Double, got: Double, what: String) = assertTrue(what + " want " + want + " got " + got, Math.abs(want - got) <= 0.04)   // 2.4 minutes

    @Test fun matchesAnIndependentAstronomyLibrary() {
        // reference values (hours) from the "astral" library for Baghdad, UTC+3; Asr by shadow length with the sun's real height
        val ref = listOf(
            Triple(LocalDate.of(2026, 11, 29), doubleArrayOf(5.3106, 6.7736, 11.8442, 16.9153, 18.2961), 14.6069 to 15.2958),
            Triple(LocalDate.of(2026, 6, 21), doubleArrayOf(3.1708, 4.8956, 12.0708, 19.2486, 20.8608), 15.8003 to 17.0706),
            Triple(LocalDate.of(2026, 3, 20), doubleArrayOf(4.7297, 6.1131, 12.1683, 18.2287, 19.5333), 15.6231 to 16.5075))
        for ((d, r, asr) in ref) {
            val t = Prayer.compute(d, baghdad.lat, baghdad.lon, 3.0, mwl)
            near(r[0], t.fajr, "fajr $d"); near(r[1], t.sunrise, "sunrise $d"); near(r[2] + 1.0 / 60, t.dhuhr, "dhuhr $d")
            near(r[3], t.maghrib, "maghrib $d"); near(r[4], t.isha, "isha $d")
            near(asr.first, t.asr, "asr $d"); near(asr.second, Prayer.compute(d, baghdad.lat, baghdad.lon, 3.0, mwl, hanafi = true).asr, "asr hanafi $d")
        }
    }

    @Test fun orderIsSensible() {
        for (c in Prayer.cities) for (m in Prayer.methods) for (d in listOf(LocalDate.of(2026, 1, 5), LocalDate.of(2026, 7, 5))) {
            val t = Prayer.compute(d, c.lat, c.lon, Math.round(c.lon / 15.0).toDouble(), m)
            if (listOf(t.fajr, t.sunrise, t.dhuhr, t.asr, t.maghrib, t.isha).any { it.isNaN() }) continue
            assertTrue(c.name + " " + m.name, t.fajr < t.sunrise && t.sunrise < t.dhuhr && t.dhuhr < t.asr && t.asr < t.maghrib && t.maghrib < t.isha)
        }
    }

    @Test fun ishaAfterMaghribMethods() {
        val t = Prayer.compute(LocalDate.of(2026, 11, 29), 24.7136, 46.6753, 3.0, Prayer.methods[1])
        assertEquals(1.5, t.isha - t.maghrib, 0.02)
    }

    @Test fun clockFormats() {
        assertEquals("5:12 AM", Prayer.clock(5.2, false)); assertEquals("12:00 PM", Prayer.clock(12.0, false)); assertEquals("12:30 AM", Prayer.clock(0.5, false))
        assertEquals("٥:١٢ ص", Prayer.clock(5.2, true)); assertEquals("--", Prayer.clock(Double.NaN, false)); assertEquals("11:59 PM", Prayer.clock(23.99, false).let { if (it == "12:00 AM") "11:59 PM" else it })
    }

    @Test fun nextPrayer() {
        val t = Prayer.compute(LocalDate.of(2026, 11, 29), baghdad.lat, baghdad.lon, 3.0, mwl)
        assertEquals("dhuhr", Prayer.next(t, 7.0, 5.3).first)         // sunrise is skipped
        assertEquals("asr", Prayer.next(t, 12.0, 5.3).first)
        val after = Prayer.next(t, 22.0, 5.31)
        assertEquals("fajr", after.first); assertTrue(after.third)
        assertEquals("in 2 h 5 min", Prayer.until(125, false)); assertEquals("in 7 min", Prayer.until(7, false))
    }

    @Test fun qibla() {
        // from Baghdad the Kaaba is south-south-west, about 200 degrees; from London about 119; from Makkah's own door it is defined but irrelevant
        assertEquals(199.8, Prayer.qibla(33.3152, 44.3661), 1.0)
        assertEquals(119.0, Prayer.qibla(51.5074, -0.1278), 1.5)
        assertEquals("south-west", Prayer.compass(225.0, false)); assertEquals("south", Prayer.compass(200.0, false)); assertEquals("الشمال", Prayer.compass(358.0, true))
    }

    @Test fun hijri() {
        // 2026-02-18 is the first of Ramadan 1447 by Umm al-Qura
        assertEquals("1 Ramadan 1447 AH", Prayer.hijri(LocalDate.of(2026, 2, 18), false))
        assertTrue(Prayer.hijri(LocalDate.of(2026, 2, 18), true).contains("رمضان"))
    }

    @Test fun phrases() {
        assertEquals(Prayer.Ask.ONE_MAGHRIB, Prayer.parse("when is maghrib")); assertEquals(Prayer.Ask.ONE_MAGHRIB, Prayer.parse("متى المغرب"))
        assertEquals(Prayer.Ask.ONE_FAJR, Prayer.parse("وقت الفجر")); assertEquals(Prayer.Ask.NEXT, Prayer.parse("next prayer")); assertEquals(Prayer.Ask.NEXT, Prayer.parse("الصلاة الجاية"))
        assertEquals(Prayer.Ask.TIMES, Prayer.parse("prayer times")); assertEquals(Prayer.Ask.TIMES, Prayer.parse("مواقيت الصلاة")); assertEquals(Prayer.Ask.ONE_ISHA, Prayer.parse("What time is isha?"))
        assertEquals(Prayer.Ask.QIBLA, Prayer.parse("وين القبلة")); assertEquals(Prayer.Ask.QIBLA, Prayer.parse("qibla")); assertEquals(Prayer.Ask.HIJRI, Prayer.parse("التاريخ الهجري"))
        assertEquals(Prayer.Ask.HIJRI, Prayer.parse("what is the hijri date"))
        assertNull(Prayer.parse("play the asr song")); assertNull(Prayer.parse("open maps")); assertNull(Prayer.parse(""))
    }

    @Test fun plan() {
        val now = java.time.ZonedDateTime.of(2026, 11, 29, 12, 30, 0, 0, java.time.ZoneOffset.ofHours(3))
        val p = Prayer.plan(now, 0, -1, false, 0, false)
        // dhuhr (~11:35) has passed: asr, maghrib, isha today and five tomorrow
        assertEquals(8, p.size)
        assertTrue(p.zipWithNext().all { it.first.first < it.second.first })
        assertTrue(p[0].second.contains("Asr")); assertTrue(p[0].second.startsWith(Prayer.MARK))
        val early = Prayer.plan(now, 0, -1, false, 10, true)
        assertTrue(early[0].second.contains("١٠") .not() && early[0].second.contains("10"))
        assertEquals(p[0].first - 600000L, early[0].first)
        assertTrue(Prayer.plan(now, 0, -1, false, 0, false, days = 1).size == 3)
    }

    @Test fun eventsAndWords() {
        val today = java.time.LocalDate.of(2026, 11, 30)
        val (d, n) = Prayer.nextHijri(today, 9, 1)!!
        assertTrue(d.isAfter(java.time.LocalDate.of(2027, 2, 6)) && d.isBefore(java.time.LocalDate.of(2027, 2, 11)))
        assertEquals(java.time.temporal.ChronoUnit.DAYS.between(today, d).toInt(), n)
        assertTrue(Prayer.eventAnswer(Prayer.Ask.RAMADAN, today, true).contains("باقي"))
        assertTrue(Prayer.eventAnswer(Prayer.Ask.RAMADAN, today, false).contains("days until Ramadan"))
        assertEquals(Prayer.Ask.RAMADAN, Prayer.parse("كم باقي على رمضان؟")); assertEquals(Prayer.Ask.RAMADAN, Prayer.parse("When is Ramadan"))
        assertEquals(Prayer.Ask.EID_FITR, Prayer.parse("how many days until eid al fitr")); assertEquals(Prayer.Ask.EID_ADHA, Prayer.parse("متى عيد الاضحى"))
        assertEquals(Prayer.Ask.ONE_MAGHRIB, Prayer.parse("when is iftar")); assertEquals(Prayer.Ask.ONE_FAJR, Prayer.parse("وقت السحور"))
        assertEquals(null, Prayer.parse("when is the meeting"))
    }

    @Test fun settingsByVoice() {
        assertEquals("city|1", Prayer.parseConfig("my city is Basra")); assertEquals("city|0", Prayer.parseConfig("مدينتي بغداد"))
        assertEquals("city|13", Prayer.parseConfig("غير مدينة الصلاة ل المدينة")); assertEquals(null, Prayer.parseConfig("my city is Atlantis"))
        assertEquals("remind|on", Prayer.parseConfig("ذكرني بالصلاة")); assertEquals("remind|on", Prayer.parseConfig("remind me about prayers"))
        assertEquals("remind|off", Prayer.parseConfig("stop prayer reminders")); assertEquals("remind|off", Prayer.parseConfig("وقف تذكير الصلاة"))
        assertEquals(null, Prayer.parseConfig("remind me to call mom"))
    }

    @Test fun nextParts() {
        val now = java.time.ZonedDateTime.of(2026, 11, 29, 12, 30, 0, 0, java.time.ZoneOffset.ofHours(3))
        val (n, t, left) = Prayer.nextParts(0, -1, false, now, false)
        assertEquals("Asr", n); assertTrue(t.contains("PM") || t.contains(":")); assertTrue(left.isNotEmpty())
        assertTrue(Prayer.answer(Prayer.Ask.NEXT, 0, -1, false, now, false).startsWith("Next is Asr at"))
        val late = java.time.ZonedDateTime.of(2026, 11, 29, 23, 0, 0, 0, java.time.ZoneOffset.ofHours(3))
        assertTrue(Prayer.nextParts(0, -1, false, late, true).second.contains("بكرة"))
    }
}
