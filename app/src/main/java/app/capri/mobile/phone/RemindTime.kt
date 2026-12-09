package app.capri.mobile

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.format.DateTimeFormatter

/**
 * Reminder phrases with real dates and times, the way capri-desktop reads them (Reminders.cs): "remind me tomorrow at 8am to call Mum",
 * "remind me on 5 December at 9 to renew the pass", "remind me to take my pills at 8", "remind me to call Dad in 2 days", and the Arabic
 * "ذكرني بكرة الساعة ٨ اشتري خبز". Also "what reminders do I have" and "cancel the X reminder". Pure (time is passed in), so it is unit tested.
 */
object RemindTime {
    class Due(val at: LocalDateTime, val task: String, val relSecs: Long? = null)

    private val months = listOf("january", "february", "march", "april", "may", "june", "july", "august", "september", "october", "november", "december")
    private val days = mapOf("monday" to DayOfWeek.MONDAY, "mon" to DayOfWeek.MONDAY, "tuesday" to DayOfWeek.TUESDAY, "tue" to DayOfWeek.TUESDAY, "tues" to DayOfWeek.TUESDAY,
        "wednesday" to DayOfWeek.WEDNESDAY, "wed" to DayOfWeek.WEDNESDAY, "thursday" to DayOfWeek.THURSDAY, "thu" to DayOfWeek.THURSDAY, "thurs" to DayOfWeek.THURSDAY,
        "friday" to DayOfWeek.FRIDAY, "fri" to DayOfWeek.FRIDAY, "saturday" to DayOfWeek.SATURDAY, "sat" to DayOfWeek.SATURDAY, "sunday" to DayOfWeek.SUNDAY, "sun" to DayOfWeek.SUNDAY,
        "الاثنين" to DayOfWeek.MONDAY, "الاثنين" to DayOfWeek.MONDAY, "الثلاثاء" to DayOfWeek.TUESDAY, "الاربعاء" to DayOfWeek.WEDNESDAY, "الأربعاء" to DayOfWeek.WEDNESDAY,
        "الخميس" to DayOfWeek.THURSDAY, "الجمعة" to DayOfWeek.FRIDAY, "الجمعه" to DayOfWeek.FRIDAY, "السبت" to DayOfWeek.SATURDAY, "الاحد" to DayOfWeek.SUNDAY, "الأحد" to DayOfWeek.SUNDAY)

    private fun digits(s: String): String {
        val sb = StringBuilder()
        for (c in s) sb.append(when (c) { in '٠'..'٩' -> '0' + (c - '٠'); in '۰'..'۹' -> '0' + (c - '۰'); else -> c })
        return sb.toString()
    }

    private fun norm(s: String) = digits(s).lowercase().replace(Regex("[\\u064B-\\u0652]"), "").replace(Regex("[,،.!?؟]+(?=\\s|$)"), "").replace("’", "").replace("'", "").replace(Regex("\\s+"), " ").trim()

    // ---- the time of day ----
    private const val AMPM = "(?:am|pm|a m|p m|صباحا|صباحاً|الصبح|صباح|ص|م|مساء|مساءً|العصر|الظهر|الليل|بالليل|بعد الظهر)"
    private val timeRe = Regex("^(?:at |الساعة |الساعه |ساعة |عند )?(\\d{1,2})(?::(\\d{2}))?\\s?($AMPM)?$")
    private val markedRe = Regex("^(?:at |الساعة |الساعه |ساعة |عند )(\\d{1,2})(?::(\\d{2}))?\\s?($AMPM)?$|^(\\d{1,2})(?::(\\d{2}))?\\s?($AMPM)$|^(\\d{1,2}):(\\d{2})$")

    private class Tm(val h: Int, val m: Int, val pm: Boolean?)   // pm: true/false when said, null when not

    private fun clock(s: String, needMark: Boolean): Tm? {
        if (s == "noon" || s == "midday" || s == "الظهر") return Tm(12, 0, null)
        if (s == "midnight" || s == "منتصف الليل") return Tm(0, 0, null)
        val m = (if (needMark) markedRe else timeRe).find(s) ?: return null
        val g = m.groupValues + List(9) { "" }
        val hs = g[1].ifEmpty { g[4] }.ifEmpty { g[7] }; val ms = g[2].ifEmpty { g[5] }.ifEmpty { g[8] }; val ap = g[3].ifEmpty { g[6] }
        val h = hs.toIntOrNull() ?: return null; val mi = ms.toIntOrNull() ?: 0
        if (h > 23 || mi > 59) return null
        val pm = when { ap.isEmpty() -> null; ap in setOf("pm", "p m", "م", "مساء", "مساءً", "العصر", "الظهر", "الليل", "بالليل", "بعد الظهر") -> true; else -> false }
        return Tm(h, mi, pm)
    }

    // ---- the day ----
    private sealed class Day {
        object Today : Day(); object Tomorrow : Day(); object Tonight : Day()
        class Weekday(val d: DayOfWeek, val next: Boolean) : Day()
        class Date(val d: LocalDate, val hadYear: Boolean) : Day()
    }

    private fun monthOf(w: String): Int { val i = months.indexOfFirst { it == w || (w.length >= 3 && it.startsWith(w) && w.length <= 4 && it.take(3) == w.take(3)) }; return if (i < 0) 0 else i + 1 }

    private fun day(s: String, now: LocalDate): Day? {
        when (s) { "today", "اليوم" -> return Day.Today; "tomorrow", "tmrw", "tmr", "بكرة", "بكره", "غدا", "غدا", "باجر", "باچر", "غداً" -> return Day.Tomorrow; "tonight", "الليلة", "الليله", "هالليلة", "هالليله", "this evening" -> return Day.Tonight }
        Regex("^(?:on |next |this |يوم )?(?:ال)?([\\p{L}]+)$").find(s)?.let { m -> days[m.groupValues[1]]?.let { return Day.Weekday(it, s.startsWith("next")) }; days["ال" + m.groupValues[1]]?.let { return Day.Weekday(it, s.startsWith("next")) } }
        Regex("^(?:on )?(\\d{4})-(\\d{2})-(\\d{2})$").find(s)?.let { m -> return try { Day.Date(LocalDate.of(m.groupValues[1].toInt(), m.groupValues[2].toInt(), m.groupValues[3].toInt()), true) } catch (e: Exception) { null } }
        Regex("^(?:on )?(\\d{1,2})(?:st|nd|rd|th)?(?: of)? ([a-z]+)(?: (\\d{4}))?$").find(s)?.let { m ->
            val mo = monthOf(m.groupValues[2]); if (mo == 0) return null
            return mk(m.groupValues[3], mo, m.groupValues[1].toInt(), now)
        }
        Regex("^(?:on )?([a-z]+) (\\d{1,2})(?:st|nd|rd|th)?(?:,? (\\d{4}))?$").find(s)?.let { m ->
            val mo = monthOf(m.groupValues[1]); if (mo == 0) return null
            return mk(m.groupValues[3], mo, m.groupValues[2].toInt(), now)
        }
        return null
    }

    private fun mk(year: String, month: Int, d: Int, now: LocalDate): Day? = try {
        if (year.isNotEmpty()) Day.Date(LocalDate.of(year.toInt(), month, d), true) else Day.Date(LocalDate.of(now.year, month, d), false)
    } catch (e: Exception) { null }

    // ---- "in 2 hours", "after half an hour" ----
    private val inEn = Regex("^in (?:(\\d+(?:\\.\\d+)?)|(a|an|one|half an?|half)) ?(seconds?|secs?|minutes?|mins?|hours?|hrs?|days?|weeks?)$")
    private val inAr = Regex("^(?:بعد|خلال) (?:(\\d+(?:\\.\\d+)?) )?(ثواني|ثانية|ثانيه|دقيقة|دقيقه|دقايق|دقائق|ساعة|ساعه|ساعات|يوم|ايام|أيام|اسبوع|أسبوع|اسابيع|أسابيع)$")
    private val inArWord = Regex("^(?:بعد|خلال) (يومين|ساعتين|دقيقتين|اسبوعين|أسبوعين|نص ساعة|نص ساعه|نصف ساعة|نصف ساعه|ربع ساعة|ربع ساعه)$")

    private fun relative(s: String, now: LocalDateTime): LocalDateTime? {
        inEn.find(s)?.let { m ->
            val n = m.groupValues[1].toDoubleOrNull() ?: if (m.groupValues[2].startsWith("half")) 0.5 else 1.0
            return plusUnit(now, n, m.groupValues[3])
        }
        inArWord.find(s)?.let { m ->
            return when (m.groupValues[1]) {
                "يومين" -> now.plusDays(2); "ساعتين" -> now.plusHours(2); "دقيقتين" -> now.plusMinutes(2); "اسبوعين", "أسبوعين" -> now.plusWeeks(2)
                "ربع ساعة", "ربع ساعه" -> now.plusMinutes(15); else -> now.plusMinutes(30)
            }
        }
        inAr.find(s)?.let { m ->
            val n = m.groupValues[1].toDoubleOrNull() ?: 1.0
            val u = m.groupValues[2]
            return plusUnit(now, n, when { u.startsWith("ثان") -> "second"; u.startsWith("دقيق") || u.startsWith("دقا") || u.startsWith("دقائ") -> "minute"; u.startsWith("ساع") -> "hour"; u.contains("يوم") || u == "ايام" || u == "أيام" -> "day"; else -> "week" })
        }
        return null
    }

    private fun plusUnit(now: LocalDateTime, n: Double, unit: String): LocalDateTime? {
        if (n <= 0 || n > 10_000) return null
        val secs = when { unit.startsWith("s") -> n; unit.startsWith("m") -> n * 60; unit.startsWith("h") -> n * 3600; unit.startsWith("d") -> n * 86_400; else -> n * 604_800 }
        return now.plusSeconds(secs.toLong())
    }

    /** The moment a phrase means (the whole phrase, nothing left over), or null. */
    fun whenOf(phrase: String, now: LocalDateTime): LocalDateTime? {
        val s = norm(phrase)
        if (s.isEmpty() || s.length > 60) return null
        relative(s, now)?.let { return it }
        // a day (or date) on its own: 9:00 unless it is today
        day(s, now.toLocalDate())?.let { d -> return resolve(d, null, now) }
        // a time on its own
        clock(s, true)?.let { return resolve(null, it, now) }
        // day + time, either order
        val tm = "(?:at |الساعة |الساعه |ساعة |عند )?\\d{1,2}(?::\\d{2})?(?: ?$AMPM)?|noon|midnight"
        Regex("^(.+?) ($tm)$").find(s)?.let { m ->
            val d = day(m.groupValues[1], now.toLocalDate()); val t = clock(m.groupValues[2], false)
            if (d != null && t != null && (d !is Day.Date || clockHasMark(m.groupValues[2]))) return resolve(d, t, now)
        }
        Regex("^($tm) (.+)$").find(s)?.let { m ->
            val d = day(m.groupValues[2], now.toLocalDate()); val t = clock(m.groupValues[1], false)
            if (d != null && t != null && (d !is Day.Date || clockHasMark(m.groupValues[1]))) return resolve(d, t, now)
        }
        return null
    }

    private fun clockHasMark(s: String) = Regex("^(?:at |الساعة |الساعه |ساعة |عند )|:|$AMPM$|^noon|^midnight").containsMatchIn(s)

    private fun resolve(d: Day?, t: Tm?, now: LocalDateTime): LocalDateTime? {
        val today = now.toLocalDate()
        val date: LocalDate = when (d) {
            null, is Day.Today -> today
            is Day.Tomorrow -> today.plusDays(1)
            is Day.Tonight -> today
            is Day.Weekday -> { var x = today.plusDays(1); while (x.dayOfWeek != d.d) x = x.plusDays(1); x }
            is Day.Date -> d.d
        }
        var h: Int; var m: Int
        if (t == null) { h = 9; m = 0 }
        else {
            h = t.h; m = t.m
            when (t.pm) {
                true -> if (h < 12) h += 12
                false -> if (h == 12) h = 0
                null -> if (h in 1..11) {
                    if (d is Day.Tonight) h += 12
                    else if (d == null || d is Day.Today) {            // "at 5": whichever of 5am / 5pm comes next
                        val am = LocalDateTime.of(date, LocalTime.of(h, m)); val pm = LocalDateTime.of(date, LocalTime.of(h + 12, m))
                        h = if (am.isAfter(now)) h else if (pm.isAfter(now)) h + 12 else h
                    } else if (h <= 5) h += 12                          // "tomorrow at 3" is 3 in the afternoon; 6 to 11 are mornings
                }
            }
        }
        var at = LocalDateTime.of(date, LocalTime.of(h, m))
        if (!at.isAfter(now)) {
            at = when (d) {
                null -> at.plusDays(1)
                is Day.Date -> if (!d.hadYear) at.plusYears(1) else return null
                is Day.Today, is Day.Tonight -> return null
                else -> at.plusDays(1)
            }
        }
        return at
    }

    // ---- the whole sentence ----
    private val start = Regex("^(?:(?:hey |hi )?capri[, ]+|يا كابري[، ]*)?(?:please |لو سمحت )?(?:remind me|set a reminder|ذكرني|ذكريني|نبهني|نبهيني)\\s*(.*)$")
    private val lead = Regex("^(?:to |about |that |of |ان |أن |انه |بـ ?)")

    fun parse(raw: String, now: LocalDateTime): Due? {
        val text = digits(raw.trim().trimEnd('.', '!', '؟', '?'))
        val body = start.find(norm(text))?.groupValues?.get(1) ?: return null
        // work on the original words so the task keeps its case; compare on the normalised ones
        val orig = text.split(Regex("\\s+")).filter { it.isNotEmpty() }
        val words = if (body.isEmpty()) emptyList() else orig.takeLast(body.split(" ").size)
        if (words.isEmpty()) return null
        fun task(ws: List<String>): String? { var t = ws.joinToString(" ").trim(); t = lead.replace(t, "").trim(); return if (t.length < 2) null else t.take(140) }
        // time first: "tomorrow at 8am to call Mum": the longest start that is a time
        for (j in words.size - 1 downTo 1) {
            val ph = words.take(j).joinToString(" "); val at = whenOf(ph, now) ?: continue
            return task(words.drop(j))?.let { Due(at, it, rel(ph, at, now)) }
        }
        // task first: "to call Mum at 8", "to take my pills in 2 days": the earliest end of the task whose rest is a time
        for (i in 1 until words.size) {
            val ph = words.drop(i).joinToString(" "); val at = whenOf(ph, now) ?: continue
            return task(words.take(i))?.let { Due(at, it, rel(ph, at, now)) }
        }
        return null
    }

    private val fmt = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm")
    private fun rel(ph: String, at: LocalDateTime, now: LocalDateTime): Long? =
        if (relative(norm(ph), now) != null) java.time.Duration.between(now, at).seconds.coerceAtLeast(1) else null
    fun tag(due: Due): String = (due.relSecs?.let { "+$it" } ?: due.at.format(fmt)) + "|" + due.task.replace("]", ")").replace("|", "/")

    // ---- list and cancel ----
    private val listRe = Regex("^(?:capri[, ]+)?(?:what(?: are| is| do i have)?|which) (?:my |the )?(?:reminders|alarms)(?: do i have| are there| have i got)?(?: on)?$|^(?:what s|whats) (?:on )?my reminders$|^(?:list|show|read)(?: me)?(?: my| all my| the)? reminders$|^do i have any reminders$|^(?:شنو|وش|شو|ايش) (?:هي )?تذكيراتي$|^(?:شنو|وش|شو) عندي تذكيرات$|^(?:اعرض|اعرضي|وريني|ورّيني) (?:لي )?تذكيراتي$")
    fun isList(raw: String) = listRe.matches(norm(raw))

    // "how much time is left" / "when is my next reminder", in English and Arabic (CapriCore fails these; ours is plain rules)
    private val leftRe = Regex("^(?:capri[, ]+)?(?:how (?:much )?(?:time|long)(?: is| are)?(?: there)?(?: left| remaining| until| till| before)(?: on| for| until| till| before)?(?: my| the)?(?: next)?(?: reminder| timer| alarm)?s?|how long (?:until|till|before) (?:my|the) (?:next )?(?:reminder|timer|alarm)|when (?:is|s) (?:my|the) next (?:reminder|timer|alarm)|time (?:left|remaining)(?: on| for)?(?: my| the)?(?: reminder| timer| alarm)?)$|^(?:كابري[, ]+)?(?:كم|قد ايش|قد إيش|قديش|شكثر) (?:باقي|بقى|ضل|متبقي)(?: على| ل| لين)?(?: ال)?(?:تذكير|تذكيري|مؤقت|مؤقتي|منبه|المنبه|التنبيه|الموقت)?$|^(?:كابري[, ]+)?(?:متى|وقت) (?:تذكيري|التذكير|المؤقت|المنبه) (?:الجاي|القادم|الجاية)$")
    fun isLeft(raw: String) = leftRe.matches(norm(raw))

    /** The next reminder and how long is left on it. */
    fun leftLine(items: List<Pair<LocalDateTime, String>>, now: LocalDateTime, ar: Boolean): String {
        val next = items.minByOrNull { it.first } ?: return if (ar) "ما عندك تذكيرات." else "You have no reminders."
        val mins = java.time.Duration.between(now, next.first).toMinutes().coerceAtLeast(0)
        val h = mins / 60; val m = mins % 60
        val span = if (ar) (if (h > 0) "$h ساعة و$m دقيقة" else "$m دقيقة") else (if (h > 0) "$h h $m min" else "$m min")
        return if (ar) "باقي $span على: ${next.second}." else "$span left until: ${next.second}."
    }

    private val cancelRe = Regex("^(?:capri[, ]+)?(?:please )?(?:cancel|remove|delete|forget|clear)(?: the| my)? (.+?) reminders?$|^(?:capri[, ]+)?(?:please )?(?:cancel|remove|delete|clear) (all)(?: my| of my)? reminders$|^(?:الغي|الغي لي|الغيلي|احذف|شيل|امسح) (?:تذكير|تذكيري) (.+)$|^(?:الغي|احذف|شيل|امسح) (كل) (?:ال)?تذكيرات$")
    /** The words of the reminder to cancel, "*" for all of them, or null. */
    fun cancelWhat(raw: String): String? {
        val m = cancelRe.find(norm(raw)) ?: return null
        val g = m.groupValues
        val w = (g[1].ifEmpty { g[3] }.ifEmpty { g[2] }.ifEmpty { g[4] }).trim()
        if (w.isEmpty() || w in setOf("the", "my", "a", "this", "that")) return null
        return if (w in setOf("all", "all my", "all of my", "all the", "كل")) "*" else w
    }

    fun label(at: LocalDateTime, now: LocalDateTime, ar: Boolean): String {
        val hm = at.format(DateTimeFormatter.ofPattern("HH:mm"))
        val d = java.time.temporal.ChronoUnit.DAYS.between(now.toLocalDate(), at.toLocalDate())
        return when { d == 0L -> hm; d == 1L -> (if (ar) "بكرة " else "tomorrow ") + hm; else -> at.format(DateTimeFormatter.ofPattern("d MMM", java.util.Locale.ENGLISH)) + " " + hm }
    }

    fun listLine(items: List<Pair<LocalDateTime, String>>, now: LocalDateTime, ar: Boolean): String {
        if (items.isEmpty()) return if (ar) "ما عندك تذكيرات." else "You have no reminders."
        val shown = items.take(6).joinToString("; ") { label(it.first, now, ar) + " " + it.second }
        val more = if (items.size > 6) (if (ar) " وغيرها ${items.size - 6}" else " and ${items.size - 6} more") else ""
        return (if (ar) "عندك ${items.size}: " else "You have ${items.size}: ") + shown + more + "."
    }
}
