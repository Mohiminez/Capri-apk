package app.capri.mobile

import java.time.DayOfWeek
import java.time.LocalDate

/** The words and colours of the new "Today" card on the home screen. Pure, so it is unit tested. */
object Dash {
    fun greeting(hour: Int, ar: Boolean): String = when (hour) {
        in 5..11 -> if (ar) "صباح الخير" else "Good morning"
        in 12..16 -> if (ar) "نهارك سعيد" else "Good afternoon"
        in 17..21 -> if (ar) "مساء الخير" else "Good evening"
        else -> if (ar) "سهرة طيبة" else "Good night"
    }

    private val daysAr = mapOf(DayOfWeek.MONDAY to "الاثنين", DayOfWeek.TUESDAY to "الثلاثاء", DayOfWeek.WEDNESDAY to "الأربعاء", DayOfWeek.THURSDAY to "الخميس",
        DayOfWeek.FRIDAY to "الجمعة", DayOfWeek.SATURDAY to "السبت", DayOfWeek.SUNDAY to "الأحد")
    private val monthsAr = listOf("يناير", "فبراير", "مارس", "أبريل", "مايو", "يونيو", "يوليو", "أغسطس", "سبتمبر", "أكتوبر", "نوفمبر", "ديسمبر")

    /** "الاثنين ٣٠ نوفمبر" and, on the next line's worth of text, the Hijri date. */
    fun dateLine(d: LocalDate, ar: Boolean): String {
        if (!ar) return d.dayOfWeek.getDisplayName(java.time.format.TextStyle.FULL, java.util.Locale.ENGLISH) + ", " +
            d.month.getDisplayName(java.time.format.TextStyle.FULL, java.util.Locale.ENGLISH) + " ${d.dayOfMonth}"
        return daysAr.getValue(d.dayOfWeek) + " " + Prayer.arabicDigits("${d.dayOfMonth}") + " " + monthsAr[d.monthValue - 1]
    }

    fun hijriLine(d: LocalDate, ar: Boolean): String = try { Prayer.hijri(d, ar) } catch (e: Throwable) { "" }

    /** Two soft colours (ARGB, translucent) for the card's sky: dawn, day, dusk, night. */
    fun sky(hour: Int): Pair<Int, Int> = when (hour) {
        in 4..6 -> 0x66FF9E7A.toInt() to 0x663A2A6B
        in 7..16 -> 0x5546B8E8.toInt() to 0x55234B7A
        in 17..19 -> 0x66FF6B6B.toInt() to 0x66401F5C
        else -> 0x663B2F8F to 0x66101028
    }

    /** "32k tokens" with the share of your own budget when there is one. */
    fun tokenChip(tokensToday: Long, budget: Long, ar: Boolean): String {
        val base = Spend.tokens(tokensToday) + (if (ar) " توكن" else " tokens")
        return if (budget > 0) base + " · " + Spend.percentUsed(budget, tokensToday) + (if (ar) "٪" else "%") else base
    }

    fun reminderChip(n: Int, ar: Boolean): String = if (ar) (if (n == 0) "بدون تذكيرات" else "$n تذكير") else (if (n == 0) "No reminders" else if (n == 1) "1 reminder" else "$n reminders")

    fun streakChip(days: Int, ar: Boolean): String = if (days < 2) (if (ar) "ابدأ سلسلتك" else "Start a streak") else if (ar) "سلسلة $days يوم" else "$days-day streak"
}
