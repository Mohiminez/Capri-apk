package app.capri.mobile

import java.security.SecureRandom
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.TextStyle
import java.time.temporal.ChronoUnit
import java.util.Locale
import java.util.Random

/**
 * Everyday questions answered on the phone, instantly, with no brain and no internet: days until / since a date, what weekday a date is,
 * the date in N days, age from a birth year, the time in another city, a strong random password, splitting a bill and tips.
 * Pure and tested. [answer] returns null for anything that is not clearly one of these, so ordinary chat still reaches the brain.
 */
object Daily {
    fun answer(raw: String, ar: Boolean, now: ZonedDateTime = ZonedDateTime.now(), rnd: Random = SecureRandom()): String? {
        val s = clean(raw)
        if (s.isEmpty() || s.length > 90) return null
        return days(s, ar, now.toLocalDate()) ?: offset(s, ar, now.toLocalDate()) ?: age(s, ar, now.toLocalDate()) ?: worldTime(s, ar, now)
            ?: password(s, ar, rnd) ?: bill(s, ar)
    }

    // ---------- clean-up ----------
    private fun clean(raw: String): String {
        val sb = StringBuilder()
        for (c in raw.trim().lowercase()) sb.append(when (c) { in '٠'..'٩' -> '0' + (c - '٠'); in '۰'..'۹' -> '0' + (c - '۰'); '’' -> '\''; 'أ', 'إ', 'آ' -> 'ا'; 'ة' -> 'ه'; 'ى' -> 'ي'; else -> c })
        var s = sb.toString().replace(Regex("[\\u064B-\\u0652\\u0640]"), "").replace(Regex("\\s+"), " ").trim().trimEnd('?', '.', '!', '؟', ' ')
        s = s.replace(Regex("^(?:(?:hey |hi |ok |okay )?(?:capri|كابري)[, ،]*|يا كابري[, ،]*)?(?:(?:please|can you|could you|tell me|لو سمحت|ممكن|قولي|قول لي)[, ]*)*"), "").trim()
        return s
    }

    // ---------- dates ----------
    private val months = linkedMapOf(
        "january" to 1, "jan" to 1, "february" to 2, "feb" to 2, "march" to 3, "mar" to 3, "april" to 4, "apr" to 4, "may" to 5, "june" to 6, "jun" to 6,
        "july" to 7, "jul" to 7, "august" to 8, "aug" to 8, "september" to 9, "sept" to 9, "sep" to 9, "october" to 10, "oct" to 10, "november" to 11, "nov" to 11, "december" to 12, "dec" to 12,
        "يناير" to 1, "فبراير" to 2, "مارس" to 3, "ابريل" to 4, "مايو" to 5, "يونيو" to 6, "يوليو" to 7, "اغسطس" to 8, "سبتمبر" to 9, "اكتوبر" to 10, "نوفمبر" to 11, "ديسمبر" to 12,
        "كانون الثاني" to 1, "شباط" to 2, "اذار" to 3, "نيسان" to 4, "ايار" to 5, "حزيران" to 6, "تموز" to 7, "اب" to 8, "ايلول" to 9,
        "تشرين الاول" to 10, "تشرين الثاني" to 11, "كانون الاول" to 12)
    private val monthRx = months.keys.sortedByDescending { it.length }.joinToString("|") { Regex.escape(it) }

    /** A date in words or numbers. A date with no year is the next time it comes round ([nextIfPast]); [base] is today. */
    fun parseDate(raw: String, base: LocalDate, nextIfPast: Boolean = true): LocalDate? {
        val s = raw.trim().removePrefix("the ").removePrefix("يوم ").removePrefix("ال").let { if (it.isEmpty()) raw.trim() else it }.trim()
        when (s) {
            "today", "اليوم" -> return base
            "tomorrow", "بكره", "بكرا", "غدا", "باجر" -> return base.plusDays(1)
            "yesterday", "امس", "البارحه" -> return base.minusDays(1)
        }
        fun fix(m: Int, d: Int, y: Int?): LocalDate? {
            if (m !in 1..12 || d !in 1..31) return null
            return try {
                if (y != null) LocalDate.of(y, m, d) else {
                    var c = LocalDate.of(base.year, m, d)
                    if (nextIfPast && c.isBefore(base)) c = LocalDate.of(base.year + 1, m, d)
                    c
                }
            } catch (e: Exception) { null }
        }
        if (Regex("^(?:christmas|christmas day|عيد الميلاد|الكريسمس|كريسمس)$").matches(s)) return fix(12, 25, null)
        if (Regex("^(?:new year|new years|new year s day|new years day|new year s eve|رايس السنه|راس السنه|رأس السنه|السنه الجديده|راس السنه الميلاديه)$").matches(s))
            return if (s.endsWith("eve")) fix(12, 31, null) else LocalDate.of(base.year + 1, 1, 1)
        Regex("^(\\d{4})-(\\d{1,2})-(\\d{1,2})$").find(s)?.let { return fix(it.groupValues[2].toInt(), it.groupValues[3].toInt(), it.groupValues[1].toInt()) }
        Regex("^(\\d{1,2})[/.](\\d{1,2})[/.](\\d{4})$").find(s)?.let { return fix(it.groupValues[2].toInt(), it.groupValues[1].toInt(), it.groupValues[3].toInt()) }
        Regex("^(\\d{1,2})(?:st|nd|rd|th)? (?:of )?($monthRx)(?:,? (\\d{4}))?$").find(s)?.let { return fix(months[it.groupValues[2]]!!, it.groupValues[1].toInt(), it.groupValues[3].toIntOrNull()) }
        Regex("^($monthRx) (\\d{1,2})(?:st|nd|rd|th)?(?:,? (\\d{4}))?$").find(s)?.let { return fix(months[it.groupValues[1]]!!, it.groupValues[2].toInt(), it.groupValues[3].toIntOrNull()) }
        return null
    }

    private val wdEn = DayOfWeek.values()
    private val wdAr = mapOf(DayOfWeek.MONDAY to "الاثنين", DayOfWeek.TUESDAY to "الثلاثاء", DayOfWeek.WEDNESDAY to "الأربعاء", DayOfWeek.THURSDAY to "الخميس",
        DayOfWeek.FRIDAY to "الجمعة", DayOfWeek.SATURDAY to "السبت", DayOfWeek.SUNDAY to "الأحد")
    private fun dayName(d: LocalDate, ar: Boolean) = if (ar) wdAr[d.dayOfWeek]!! else d.dayOfWeek.getDisplayName(TextStyle.FULL, Locale.ENGLISH)
    private fun show(d: LocalDate, ar: Boolean) = dayName(d, ar) + (if (ar) " " + "%02d/%02d/%d".format(d.dayOfMonth, d.monthValue, d.year) else ", " + d.dayOfMonth + " " + d.month.getDisplayName(TextStyle.FULL, Locale.ENGLISH) + " " + d.year)

    private fun daysWord(n: Long, ar: Boolean) = if (ar) when { n == 1L -> "يوم واحد"; n == 2L -> "يومين"; n in 3..10 -> "$n أيام"; else -> "$n يوم" } else if (n == 1L) "1 day" else "$n days"

    private fun days(s: String, ar: Boolean, today: LocalDate): String? {
        Regex("^(?:how many days (?:are there |is there |are left |is left )?(?:left )?(?:until|till|to|before)|days (?:until|till|to|left until|left till)|how long (?:until|till)|countdown to)\\s+(.+)$").find(s)?.let { m ->
            val d = parseDate(m.groupValues[1], today) ?: return null
            val n = ChronoUnit.DAYS.between(today, d)
            return when { n == 0L -> if (ar) "هذا اليوم نفسه." else "That's today."
                else -> if (ar) "باقي ${daysWord(n, true)} (${show(d, true)})." else "${daysWord(n, false)} to go (${show(d, false)})." }
        }
        Regex("^(?:كم (?:يوم )?(?:باقي|بقي|فاضل|باقيه)(?: يوم)? (?:على|علي|ل|لين|الي|حتي)|باقي كم يوم (?:على|علي|ل))\\s+(.+)$").find(s)?.let { m ->
            val d = parseDate(m.groupValues[1], today) ?: return null
            val n = ChronoUnit.DAYS.between(today, d)
            return if (n == 0L) "هذا اليوم نفسه." else "باقي ${daysWord(n, true)} (${show(d, true)})."
        }
        Regex("^(?:how many days (?:since|ago was)|days since)\\s+(.+)$|^(?:كم يوم (?:مضي على|صار من|من))\\s+(.+)$").find(s)?.let { m ->
            val d = parseDate(m.groupValues[1].ifEmpty { m.groupValues[2] }, today, nextIfPast = false) ?: return null
            val n = ChronoUnit.DAYS.between(d, today)
            if (n < 0) return null
            return if (ar) "صار له ${daysWord(n, true)} (${show(d, true)})." else "${daysWord(n, false)} ago (${show(d, false)})."
        }
        Regex("^(?:what day (?:of the week )?(?:is|was|will be)(?: it on)?|which day is)\\s+(.+)$|^(?:اي|ايش|شنو|شو) يوم (?:يكون |هو |كان )?(.+)$").find(s)?.let { m ->
            val d = parseDate(m.groupValues[1].ifEmpty { m.groupValues[2] }, today) ?: return null
            return show(d, ar)
        }
        return null
    }

    private fun offset(s: String, ar: Boolean, today: LocalDate): String? {
        fun go(n: Long, unit: String): String? {
            if (n !in 0..100000) return null
            val d = when { unit.startsWith("day") || unit.startsWith("يوم") || unit.startsWith("ايام") -> today.plusDays(n)
                unit.startsWith("week") || unit.startsWith("اسبوع") || unit.startsWith("اسابيع") -> today.plusWeeks(n)
                unit.startsWith("month") || unit.startsWith("شهر") || unit.startsWith("اشهر") -> today.plusMonths(n)
                unit.startsWith("year") || unit.startsWith("سنه") || unit.startsWith("سنين") || unit.startsWith("سنوات") -> today.plusYears(n)
                else -> return null }
            return show(d, ar)
        }
        Regex("^(?:what(?:'s| is) the date|what date(?: is it| will it be)?|what day(?: is it| will it be)?|date) (?:in|after) (\\d+) (days?|weeks?|months?|years?)$|^(\\d+) (days?|weeks?|months?|years?) from (?:now|today)$").find(s)?.let { m ->
            val n = (m.groupValues[1].ifEmpty { m.groupValues[3] }).toLong(); val u = m.groupValues[2].ifEmpty { m.groupValues[4] }
            return go(n, u)
        }
        Regex("^(?:(?:شنو|ايش|اي|شو) (?:التاريخ|تاريخ|اليوم)(?: يكون)? بعد (\\d+) (يوم|ايام|اسبوع|اسابيع|شهر|اشهر|سنه|سنين|سنوات)|بعد (\\d+) (يوم|ايام|اسبوع|اسابيع|شهر|اشهر|سنه|سنين|سنوات) (?:شنو|ايش|اي|شو) (?:التاريخ|اليوم))$").find(s)?.let { m ->
            val n = (m.groupValues[1].ifEmpty { m.groupValues[3] }).toLong(); val u = m.groupValues[2].ifEmpty { m.groupValues[4] }
            return go(n, u)
        }
        return null
    }

    private fun age(s: String, ar: Boolean, today: LocalDate): String? {
        val y = Regex("^how old am i (?:if i was |if i am |when )?born (?:in )?(\\d{4})$|^(?:i was born in|born in) (\\d{4}),? how old am i$|^كم عمري (?:اذا|لو|ان)? ?(?:انا )?(?:من )?(?:مواليد|ولدت (?:سنه|عام)?|مولود (?:سنه|عام))\\s*(\\d{4})$")
            .find(s)?.groupValues?.drop(1)?.firstOrNull { it.isNotEmpty() }?.toInt() ?: return null
        if (y < 1900 || y > today.year) return null
        val a = today.year - y
        return if (ar) (if (a == 0) "ما تكمل سنة." else "عمرك $a سنة، أو ${a - 1} إذا ما جا عيد ميلادك هالسنة.") else (if (a == 0) "Under one year old." else "You're $a, or ${a - 1} if your birthday hasn't come yet this year.")
    }

    // ---------- other cities ----------
    private val zones: Map<String, String> = run {
        val m = HashMap<String, String>()
        fun add(zone: String, vararg names: String) { for (n in names) m[n] = zone }
        add("Europe/London", "london", "uk", "لندن", "بريطانيا"); add("Europe/Paris", "paris", "باريس", "france", "فرنسا")
        add("Europe/Berlin", "berlin", "germany", "برلين", "المانيا"); add("Europe/Madrid", "madrid", "مدريد", "spain", "اسبانيا")
        add("Europe/Rome", "rome", "روما", "italy", "ايطاليا"); add("Europe/Istanbul", "istanbul", "turkey", "اسطنبول", "تركيا", "انقره", "ankara")
        add("Europe/Moscow", "moscow", "russia", "موسكو", "روسيا"); add("Europe/Stockholm", "stockholm", "sweden", "ستوكهولم", "السويد")
        add("Europe/Amsterdam", "amsterdam", "netherlands", "امستردام", "هولندا"); add("Europe/Athens", "athens", "اثينا", "greece", "اليونان")
        add("Asia/Dubai", "dubai", "abu dhabi", "uae", "دبي", "ابوظبي", "الامارات"); add("Asia/Riyadh", "riyadh", "saudi", "saudi arabia", "jeddah", "mecca", "makkah", "medina", "الرياض", "السعوديه", "جده", "مكه", "المدينه")
        add("Asia/Baghdad", "baghdad", "iraq", "erbil", "basra", "mosul", "najaf", "karbala", "بغداد", "العراق", "اربيل", "البصره", "الموصل", "النجف", "كربلاء")
        add("Asia/Kuwait", "kuwait", "الكويت"); add("Asia/Qatar", "doha", "qatar", "الدوحه", "قطر"); add("Asia/Bahrain", "bahrain", "manama", "البحرين", "المنامه")
        add("Asia/Muscat", "muscat", "oman", "مسقط", "عمان"); add("Asia/Aden", "sanaa", "yemen", "aden", "صنعاء", "اليمن", "عدن")
        add("Africa/Cairo", "cairo", "egypt", "القاهره", "مصر"); add("Asia/Amman", "amman", "jordan", "الاردن"); add("Asia/Beirut", "beirut", "lebanon", "بيروت", "لبنان")
        add("Asia/Damascus", "damascus", "syria", "دمشق", "سوريا"); add("Asia/Tehran", "tehran", "iran", "طهران", "ايران")
        add("Asia/Karachi", "karachi", "pakistan", "islamabad", "كراتشي", "باكستان", "اسلام اباد"); add("Asia/Kolkata", "delhi", "mumbai", "india", "new delhi", "دلهي", "مومباي", "الهند")
        add("Asia/Dhaka", "dhaka", "bangladesh", "دكا", "بنغلاديش"); add("Asia/Bangkok", "bangkok", "thailand", "بانكوك", "تايلند")
        add("Asia/Singapore", "singapore", "سنغافوره"); add("Asia/Kuala_Lumpur", "kuala lumpur", "malaysia", "كوالالمبور", "ماليزيا")
        add("Asia/Hong_Kong", "hong kong", "هونغ كونغ"); add("Asia/Shanghai", "beijing", "shanghai", "china", "بكين", "شنغهاي", "الصين")
        add("Asia/Tokyo", "tokyo", "japan", "طوكيو", "اليابان"); add("Asia/Seoul", "seoul", "korea", "south korea", "سيول", "كوريا")
        add("Australia/Sydney", "sydney", "australia", "melbourne", "سيدني", "استراليا"); add("Pacific/Auckland", "auckland", "new zealand", "اوكلاند", "نيوزيلندا")
        add("America/New_York", "new york", "washington", "miami", "boston", "نيويورك", "واشنطن", "ميامي"); add("America/Chicago", "chicago", "houston", "dallas", "شيكاغو", "هيوستن")
        add("America/Denver", "denver", "دنفر"); add("America/Los_Angeles", "los angeles", "san francisco", "seattle", "la", "لوس انجلوس", "سان فرانسيسكو", "سياتل")
        add("America/Toronto", "toronto", "ottawa", "canada", "تورنتو", "كندا"); add("America/Vancouver", "vancouver", "فانكوفر")
        add("America/Mexico_City", "mexico city", "mexico", "المكسيك"); add("America/Sao_Paulo", "sao paulo", "brazil", "rio", "ساو باولو", "البرازيل")
        add("America/Argentina/Buenos_Aires", "buenos aires", "argentina", "الارجنتين"); add("Africa/Johannesburg", "johannesburg", "south africa", "cape town", "جوهانسبرغ", "جنوب افريقيا")
        add("Africa/Lagos", "lagos", "nigeria", "لاغوس", "نيجيريا"); add("Africa/Nairobi", "nairobi", "kenya", "نيروبي", "كينيا"); add("Africa/Casablanca", "casablanca", "rabat", "morocco", "الرباط", "المغرب", "الدار البيضاء")
        add("Africa/Tunis", "tunis", "tunisia", "تونس"); add("Africa/Algiers", "algiers", "algeria", "الجزائر"); add("Africa/Tripoli", "tripoli", "libya", "طرابلس", "ليبيا"); add("Africa/Khartoum", "khartoum", "sudan", "الخرطوم", "السودان")
        m
    }

    private fun worldTime(s: String, ar: Boolean, now: ZonedDateTime): String? {
        val city = Regex("^(?:what(?:'s| is) the )?(?:current )?time (?:is it )?in\\s+(.+)$|^what time is it in\\s+(.+)$|^(?:كم )?الساعه (?:كم )?(?:الحين )?(?:في|ب|فب)\\s*(.+)$|^كم الساعه (?:في|ب)\\s*(.+)$")
            .find(s)?.groupValues?.drop(1)?.firstOrNull { it.isNotEmpty() }?.trim()?.removePrefix("ال")?.let { if (zones.containsKey(it)) it else it } ?: return null
        val zone = zones[city] ?: zones[city.removePrefix("ال")] ?: zones["ال$city"] ?: return null
        val there = now.withZoneSameInstant(ZoneId.of(zone))
        val diff = (there.offset.totalSeconds - now.offset.totalSeconds) / 3600.0
        val hh = "%02d:%02d".format(there.hour, there.minute)
        val dayNote = when { there.toLocalDate() == now.toLocalDate() -> ""; there.toLocalDate().isAfter(now.toLocalDate()) -> if (ar) " (بكرة)" else " (tomorrow)"; else -> if (ar) " (امس)" else " (yesterday)" }
        val d = if (diff == 0.0) "" else {
            val a = Math.abs(diff); val num = if (a == Math.floor(a)) a.toInt().toString() else "%.1f".format(Locale.ENGLISH, a)
            if (ar) (if (diff > 0) " يعني $num ساعة قدامك." else " يعني $num ساعة ورا وقتك.") else (if (diff > 0) " That's $num h ahead of you." else " That's $num h behind you.")
        }
        val shown = city.replaceFirstChar { it.uppercase() }
        return (if (ar) "الساعة $hh$dayNote في $shown." else "It's $hh$dayNote in $shown.") + d
    }

    // ---------- password ----------
    private const val CHARS = "abcdefghjkmnpqrstuvwxyzABCDEFGHJKLMNPQRSTUVWXYZ23456789!@#$%&*?"

    fun makePassword(len: Int, rnd: Random): String {
        val n = len.coerceIn(8, 64)
        val sb = StringBuilder()
        while (sb.length < n) sb.append(CHARS[rnd.nextInt(CHARS.length)])
        return sb.toString()
    }

    private fun password(s: String, ar: Boolean, rnd: Random): String? {
        val m = Regex("^(?:generate|make|create|give me|suggest)(?: me)? (?:a |an )?(?:strong |random |secure |new )*password(?: (?:of|with|that is|length)? ?(\\d{1,2})(?: characters| chars| letters)?)?$|^(?:سوي|سويلي|اعطني|اعطيني|ولد|ولدلي|انشئ)(?: لي)? (?:كلمه سر|كلمه مرور|باسورد|رمز)(?: قويه| عشوائيه)?(?: (\\d{1,2}))?$").find(s) ?: return null
        val len = (m.groupValues[1].ifEmpty { m.groupValues[2] }).toIntOrNull() ?: 16
        val p = makePassword(len, rnd)
        return if (ar) "$p\nانسخها وامسحها من المحادثة بعدين (توّها اتولّدت عشوائي على جوالك)." else "$p\nCopy it, then clear the chat. It was just generated randomly on your phone."
    }

    // ---------- bills ----------
    private fun bill(s: String, ar: Boolean): String? {
        Regex("^(?:split|divide)\\s+(\\d+(?:\\.\\d+)?)\\s+(?:between|among|by|on|for)\\s+(\\d+)(?: people| persons| ways)?$|^(?:قسم|قسّم)\\s+(\\d+(?:\\.\\d+)?)\\s+(?:على|بين)\\s+(\\d+)(?: اشخاص| ناس)?$").find(s)?.let { m ->
            val a = (m.groupValues[1].ifEmpty { m.groupValues[3] }).toDouble(); val n = (m.groupValues[2].ifEmpty { m.groupValues[4] }).toInt()
            if (n < 1 || n > 1000) return null
            val each = a / n
            return if (ar) "لكل واحد ${Calc.fmt(Math.round(each * 100) / 100.0)}." else "${Calc.fmt(Math.round(each * 100) / 100.0)} each."
        }
        Regex("^(?:tip|a tip)\\s+(\\d+(?:\\.\\d+)?)\\s*%?\\s*(?:on|of|for)\\s+(\\d+(?:\\.\\d+)?)$|^(?:بقشيش|البقشيش)\\s+(\\d+(?:\\.\\d+)?)\\s*%?\\s*(?:على|من)\\s+(\\d+(?:\\.\\d+)?)$").find(s)?.let { m ->
            val p = (m.groupValues[1].ifEmpty { m.groupValues[3] }).toDouble(); val a = (m.groupValues[2].ifEmpty { m.groupValues[4] }).toDouble()
            val tip = Math.round(a * p) / 100.0
            val f = { v: Double -> Calc.fmt(Math.round(v * 100) / 100.0) }
            return if (ar) "البقشيش ${f(tip)}، والمجموع ${f(a + tip)}." else "Tip ${f(tip)}, total ${f(a + tip)}."
        }
        return null
    }
}
