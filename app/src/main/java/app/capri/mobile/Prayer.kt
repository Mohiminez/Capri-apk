package app.capri.mobile

import java.time.LocalDate
import java.time.chrono.HijrahDate
import kotlin.math.abs
import kotlin.math.acos
import kotlin.math.asin
import kotlin.math.atan
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.tan

/**
 * Prayer times, the qibla and the Hijri date, worked out on the phone from the sun's position: no internet, no account, no location permission.
 * The city is chosen once in the app. Pure and tested against an independent astronomy library (within about two minutes; mosques' printed
 * timetables add a minute or two of caution, so treat these as a good guide, not a fatwa).
 */
object Prayer {
    class City(val name: String, val ar: String, val lat: Double, val lon: Double, val method: Int)
    class Method(val name: String, val ar: String, val fajr: Double, val isha: Double, val ishaAfterMaghrib: Int = 0, val maghribAngle: Double = 0.0)

    // fajr/isha are sun angles below the horizon; ishaAfterMaghrib > 0 means "isha = maghrib + N minutes" (Umm al-Qura style); maghribAngle > 0 for Jafari
    val methods = listOf(
        Method("Muslim World League", "رابطة العالم الإسلامي", 18.0, 17.0),
        Method("Umm al-Qura (Makkah)", "أم القرى (مكة)", 18.5, 0.0, 90),
        Method("Gulf region", "منطقة الخليج", 19.5, 0.0, 90),
        Method("Kuwait", "الكويت", 18.0, 17.5),
        Method("Qatar", "قطر", 18.0, 0.0, 90),
        Method("Egyptian authority", "الهيئة المصرية", 19.5, 17.5),
        Method("Karachi", "كراتشي", 18.0, 18.0),
        Method("Jafari (Shia)", "الجعفري (شيعي)", 16.0, 14.0, 0, 4.0)
    )

    val cities = listOf(
        City("Baghdad", "بغداد", 33.3152, 44.3661, 0), City("Basra", "البصرة", 30.5085, 47.7835, 0), City("Mosul", "الموصل", 36.34, 43.13, 0),
        City("Erbil", "أربيل", 36.19, 44.01, 0), City("Najaf", "النجف", 32.0, 44.34, 7), City("Karbala", "كربلاء", 32.616, 44.024, 7),
        City("Kirkuk", "كركوك", 35.4681, 44.3922, 0), City("Sulaymaniyah", "السليمانية", 35.557, 45.4351, 0), City("Nasiriyah", "الناصرية", 31.0586, 46.2573, 0),
        City("Kuwait City", "الكويت", 29.3759, 47.9774, 3), City("Riyadh", "الرياض", 24.7136, 46.6753, 1), City("Jeddah", "جدة", 21.4858, 39.1925, 1),
        City("Makkah", "مكة", 21.3891, 39.8579, 1), City("Madinah", "المدينة", 24.5247, 39.5692, 1), City("Dammam", "الدمام", 26.4207, 50.0888, 1),
        City("Dubai", "دبي", 25.2048, 55.2708, 2), City("Abu Dhabi", "أبوظبي", 24.4539, 54.3773, 2), City("Doha", "الدوحة", 25.2854, 51.531, 4),
        City("Manama", "المنامة", 26.2285, 50.586, 2), City("Muscat", "مسقط", 23.588, 58.3829, 2), City("Amman", "عمّان", 31.9454, 35.9284, 0),
        City("Damascus", "دمشق", 33.5138, 36.2765, 0), City("Beirut", "بيروت", 33.8938, 35.5018, 0), City("Cairo", "القاهرة", 30.0444, 31.2357, 5),
        City("Istanbul", "إسطنبول", 41.0082, 28.9784, 0), City("Tehran", "طهران", 35.6892, 51.389, 7), City("London", "لندن", 51.5074, -0.1278, 0)
    )

    /** Times as hours after local midnight (can be fractional); NaN where the sun never reaches the angle (far north in summer). */
    class Times(val fajr: Double, val sunrise: Double, val dhuhr: Double, val asr: Double, val maghrib: Double, val isha: Double) {
        fun list(): List<Pair<String, Double>> = listOf("fajr" to fajr, "sunrise" to sunrise, "dhuhr" to dhuhr, "asr" to asr, "maghrib" to maghrib, "isha" to isha)
    }

    private fun rad(d: Double) = Math.toRadians(d)
    private fun deg(r: Double) = Math.toDegrees(r)
    private fun fix(h: Double, m: Double) = ((h % m) + m) % m

    private fun julian(d: LocalDate): Double {
        var y = d.year; var m = d.monthValue; val dd = d.dayOfMonth
        if (m <= 2) { y -= 1; m += 12 }
        val a = Math.floor(y / 100.0); val b = 2 - a + Math.floor(a / 4)
        return Math.floor(365.25 * (y + 4716)) + Math.floor(30.6001 * (m + 1)) + dd + b - 1524.5
    }

    /** Sun declination (degrees) and equation of time (hours) at a Julian date. */
    private fun sun(jd: Double): Pair<Double, Double> {
        val d = jd - 2451545.0
        val g = fix(357.529 + 0.98560028 * d, 360.0)
        val q = fix(280.459 + 0.98564736 * d, 360.0)
        val l = fix(q + 1.915 * sin(rad(g)) + 0.020 * sin(rad(2 * g)), 360.0)
        val e = 23.439 - 0.00000036 * d
        val ra = fix(deg(atan2(cos(rad(e)) * sin(rad(l)), cos(rad(l)))), 360.0) / 15.0
        var eqt = q / 15.0 - ra
        if (eqt > 12) eqt -= 24 else if (eqt < -12) eqt += 24
        return Pair(deg(asin(sin(rad(e)) * sin(rad(l)))), eqt)
    }

    /** Hour of the day when the sun is [angle] degrees below (positive) the horizon, before noon (west = false) or after it (west = true). */
    private fun at(angle: Double, jd: Double, lat: Double, lon: Double, tz: Double, west: Boolean): Double {
        var t = 12.0
        repeat(2) {
            val (decl, eqt) = sun(jd + t / 24.0 - tz / 24.0)
            val noon = 12 + tz - lon / 15.0 - eqt
            val c = (-sin(rad(angle)) - sin(rad(decl)) * sin(rad(lat))) / (cos(rad(decl)) * cos(rad(lat)))
            if (c < -1.0 || c > 1.0) return Double.NaN
            val v = deg(acos(c)) / 15.0
            t = if (west) noon + v else noon - v
        }
        return t
    }

    fun compute(date: LocalDate, lat: Double, lon: Double, tz: Double, method: Method, hanafi: Boolean = false): Times {
        val jd = julian(date)
        val (_, eqt0) = sun(jd + 0.5 - tz / 24.0)
        val dhuhr = 12 + tz - lon / 15.0 - eqt0
        val sunrise = at(0.833, jd, lat, lon, tz, false)
        val sunset = at(0.833, jd, lat, lon, tz, true)
        val fajr = at(method.fajr, jd, lat, lon, tz, false)
        val maghrib = if (method.maghribAngle > 0) at(method.maghribAngle, jd, lat, lon, tz, true) else sunset
        val isha = if (method.ishaAfterMaghrib > 0) sunset + method.ishaAfterMaghrib / 60.0 else at(method.isha, jd, lat, lon, tz, true)
        val factor = if (hanafi) 2.0 else 1.0
        val (decl, eqt) = sun(jd + (dhuhr + 3) / 24.0 - tz / 24.0)
        val noon2 = 12 + tz - lon / 15.0 - eqt
        val angle = -deg(atan(1.0 / (factor + tan(rad(abs(lat - decl))))))
        val c = (-sin(rad(angle)) - sin(rad(decl)) * sin(rad(lat))) / (cos(rad(decl)) * cos(rad(lat)))
        val asr = if (c < -1 || c > 1) Double.NaN else noon2 + deg(acos(c)) / 15.0
        return Times(fajr, sunrise, dhuhr + 1.0 / 60.0, asr, maghrib, isha)   // dhuhr is a minute after the sun passes its peak
    }

    /** "5:12 AM" or "٥:١٢ ص"; "--" when there is no such time. */
    fun clock(h: Double, ar: Boolean): String {
        if (h.isNaN()) return "--"
        val total = Math.round(fix(h, 24.0) * 60).toInt() % 1440
        val hh = total / 60; val mm = total % 60
        val h12 = if (hh % 12 == 0) 12 else hh % 12
        val s = "$h12:" + (if (mm < 10) "0" else "") + mm
        val ap = if (hh < 12) (if (ar) "ص" else "AM") else (if (ar) "م" else "PM")
        return if (ar) arabicDigits(s) + " " + ap else "$s $ap"
    }

    fun arabicDigits(s: String): String = s.map { if (it in '0'..'9') '٠' + (it - '0') else it }.joinToString("")

    val names = mapOf("fajr" to ("Fajr" to "الفجر"), "sunrise" to ("Sunrise" to "الشروق"), "dhuhr" to ("Dhuhr" to "الظهر"), "asr" to ("Asr" to "العصر"), "maghrib" to ("Maghrib" to "المغرب"), "isha" to ("Isha" to "العشاء"))

    /** The next prayer (sunrise is not one) after [nowHour]; after Isha it is tomorrow's Fajr, given by the caller as [tomorrowFajr]. Returns (key, hour, isTomorrow). */
    fun next(t: Times, nowHour: Double, tomorrowFajr: Double): Triple<String, Double, Boolean> {
        for ((k, h) in t.list()) if (k != "sunrise" && !h.isNaN() && h > nowHour) return Triple(k, h, false)
        return Triple("fajr", tomorrowFajr, true)
    }

    /** "in 2 h 5 min" / "بعد ساعتين و٥ دقائق" style, simple and short. */
    fun until(minutes: Int, ar: Boolean): String {
        val h = minutes / 60; val m = minutes % 60
        return if (ar) "بعد " + (if (h > 0) arabicDigits("$h") + " س و" else "") + arabicDigits("$m") + " د" else "in " + (if (h > 0) "$h h " else "") + "$m min"
    }

    /** Qibla: compass bearing (0 = north, clockwise) from a place to the Kaaba, great-circle. */
    fun qibla(lat: Double, lon: Double): Double {
        val kl = rad(21.4225); val kn = rad(39.8262); val p = rad(lat); val dl = kn - rad(lon)
        return fix(deg(atan2(sin(dl), cos(p) * tan(kl) - sin(p) * cos(dl))), 360.0)
    }

    fun compass(b: Double, ar: Boolean): String {
        val en = listOf("north", "north-east", "east", "south-east", "south", "south-west", "west", "north-west")
        val a = listOf("الشمال", "الشمال الشرقي", "الشرق", "الجنوب الشرقي", "الجنوب", "الجنوب الغربي", "الغرب", "الشمال الغربي")
        val i = ((b + 22.5) / 45.0).toInt() % 8
        return if (ar) a[i] else en[i]
    }

    private val monthsAr = listOf("محرم", "صفر", "ربيع الأول", "ربيع الآخر", "جمادى الأولى", "جمادى الآخرة", "رجب", "شعبان", "رمضان", "شوال", "ذو القعدة", "ذو الحجة")
    private val monthsEn = listOf("Muharram", "Safar", "Rabi al-Awwal", "Rabi al-Thani", "Jumada al-Ula", "Jumada al-Akhira", "Rajab", "Shaban", "Ramadan", "Shawwal", "Dhu al-Qadah", "Dhu al-Hijjah")

    /** Hijri date by the Umm al-Qura calendar; local moon sighting can differ by a day. */
    fun hijri(d: LocalDate, ar: Boolean): String {
        val h = HijrahDate.from(d)
        val day = h.get(java.time.temporal.ChronoField.DAY_OF_MONTH); val mon = h.get(java.time.temporal.ChronoField.MONTH_OF_YEAR); val yr = h.get(java.time.temporal.ChronoField.YEAR)
        return if (ar) arabicDigits("$day") + " " + monthsAr[mon - 1] + " " + arabicDigits("$yr") + " هـ" else "$day ${monthsEn[mon - 1]} $yr AH"
    }

    // ---------- asked out loud ----------
    private val ask = Regex("^(?:(?:when|what time) (?:is|s) |what s |what is |when s |when )?(?:the )?(?:next )?(fajr|dawn|imsak|suhoor|sehri|sunrise|dhuhr|zuhr|duhr|asr|maghrib|sunset|iftar|isha|ishaa|prayer|prayers|salah|salat|adhan|azan|athan|prayer times?)(?: time| times| today)?$|^(?:متى |كم |شكثر |وقت |الساعه كم |ساعه كم )?(?:اذان |أذان |صلاه |صلاة )?(?:ال)?(فجر|الفجر|امساك|الامساك|سحور|السحور|شروق|الشروق|ظهر|الظهر|عصر|العصر|مغرب|المغرب|افطار|الافطار|عشاء|العشاء|الصلاه|الصلاة|الصلاه الجايه|الصلاة الجاية|الصلاه الجاية|الصلوات|مواقيت الصلاه|مواقيت الصلاة|اوقات الصلاه|أوقات الصلاة|الاذان|الأذان)(?: اليوم| الجاي| الجايه| الجاية)?$", RegexOption.IGNORE_CASE)
    private val qiblaAsk = Regex("^(?:what s |where s |where is |which way is |show )?(?:the )?qibla(?: direction)?(?: from here)?$|^(?:وين |اين |أين |شنو |اتجاه )?(?:ال)?(?:قبله|قبلة)(?: وين| اين| أين)?$", RegexOption.IGNORE_CASE)
    private val hijriAsk = Regex("^(?:what s |what is |whats )?(?:the |today s |todays )?(?:hijri|islamic)(?: date)?(?: today)?$|^(?:شنو |ما |كم |وش )?(?:ال)?(?:تاريخ )?(?:ال)?(?:هجري|هجريه|هجرية)(?: اليوم)?$|^التاريخ الهجري(?: اليوم)?$|^اليوم كم هجري$", RegexOption.IGNORE_CASE)

    private val eventAsk = Regex("^(?:when is|when s|whens|how long until|how long till|how many days until|how many days till|how many days to|days until|days to|countdown to)\\s+(?:the )?(ramadan|eid al fitr|eid ul fitr|eid al adha|eid ul adha|ashura|hijri new year|islamic new year)$" +
        "|^(?:متى|كم باقي على|كم باقي ل|كم باقي|باقي كم على|كم يوم باقي على|كم يوم باقي ل|كم يوم على)\\s*(?:على |ل)?(?:ال)?(رمضان|عيد الفطر|عيد الاضحى|عيد الاضحي|العيد|عاشوراء|راس السنه الهجريه|راس السنه|راس السنة الهجرية)$")

    private fun eventOf(w: String): Ask = when {
        w.startsWith("ramadan") || w == "رمضان" -> Ask.RAMADAN
        w.contains("adha") || w.contains("اضح") || w.contains("العيد") -> Ask.EID_ADHA
        w.contains("fitr") || w.contains("الفطر") -> Ask.EID_FITR
        w.contains("ashura") || w.contains("عاشوراء") -> Ask.ASHURA
        else -> Ask.NEW_YEAR
    }

    enum class Ask { TIMES, NEXT, QIBLA, HIJRI, ONE_FAJR, ONE_SUNRISE, ONE_DHUHR, ONE_ASR, ONE_MAGHRIB, ONE_ISHA, RAMADAN, EID_FITR, EID_ADHA, ASHURA, NEW_YEAR }

    fun parse(raw: String): Ask? {
        val s = raw.trim().lowercase().replace('’', '\'').replace("'", "").replace(Regex("[?.!؟,]"), "").replace(Regex("\\s+"), " ").replace('أ', 'ا').trim()
        eventAsk.find(s)?.let { m -> return eventOf(m.groupValues[1].ifEmpty { m.groupValues[2] }) }
        if (qiblaAsk.matches(s)) return Ask.QIBLA
        if (hijriAsk.matches(s)) return Ask.HIJRI
        val m = ask.find(s) ?: return null
        if (Regex("prayers?( times?)?( today)?$|prayer times?|الصلوات|مواقيت|اوقات|أوقات").containsMatchIn(s) && !Regex("^(?:next|when|what time)").containsMatchIn(s) || Regex("prayer times?|مواقيت|اوقات|الصلوات").containsMatchIn(s)) return Ask.TIMES
        val w = (m.groupValues[1].ifEmpty { m.groupValues[2] }).removePrefix("ال")
        return when (w) {
            "fajr", "dawn", "imsak", "suhoor", "sehri", "فجر", "امساك", "سحور" -> Ask.ONE_FAJR
            "sunrise", "شروق" -> Ask.ONE_SUNRISE
            "dhuhr", "zuhr", "duhr", "ظهر" -> Ask.ONE_DHUHR
            "asr", "عصر" -> Ask.ONE_ASR
            "maghrib", "sunset", "iftar", "مغرب", "افطار" -> Ask.ONE_MAGHRIB
            "isha", "ishaa", "عشاء" -> Ask.ONE_ISHA
            "prayer", "salah", "salat", "adhan", "azan", "athan", "صلاه", "صلاة", "الصلاه الجايه", "صلاه الجايه", "الصلاة الجاية", "صلاة الجاية", "صلاه الجاية", "اذان", "أذان" -> Ask.NEXT
            else -> Ask.TIMES
        }
    }

    /** Everything for one answer, pure: [now] carries the zone. [methodIdx] < 0 means the city's own usual method. */
    fun answer(ask: Ask, cityIdx: Int, methodIdx: Int, hanafi: Boolean, now: java.time.ZonedDateTime, ar: Boolean): String {
        val c = cities[cityIdx.coerceIn(0, cities.size - 1)]
        val m = methods[(if (methodIdx < 0) c.method else methodIdx).coerceIn(0, methods.size - 1)]
        val tz = now.offset.totalSeconds / 3600.0
        val today = now.toLocalDate()
        val t = compute(today, c.lat, c.lon, tz, m, hanafi)
        val city = if (ar) c.ar else c.name
        fun nm(k: String) = if (ar) names.getValue(k).second else names.getValue(k).first
        return when (ask) {
            Ask.RAMADAN, Ask.EID_FITR, Ask.EID_ADHA, Ask.ASHURA, Ask.NEW_YEAR -> eventAnswer(ask, today, ar)
            Ask.QIBLA -> { val b = qibla(c.lat, c.lon); val n = Math.round(b).toInt(); (if (ar) "القبلة من $city: ${arabicDigits("$n")}° باتجاه ${compass(b, true)}." else "Qibla from $city: $n° toward the ${compass(b, false)}.") }
            Ask.HIJRI -> (if (ar) "اليوم " else "Today is ") + hijri(today, ar) + (if (ar) " (حسب أم القرى)." else " (Umm al-Qura).")
            Ask.TIMES -> t.list().joinToString("\n", prefix = (if (ar) "مواقيت $city اليوم:\n" else "Prayer times for $city today:\n")) { (k, h) -> nm(k) + ": " + clock(h, ar) }
            Ask.NEXT -> {
                val (name, time, left) = nextParts(cityIdx, methodIdx, hanafi, now, ar)
                if (ar) "الصلاة الجاية $name الساعة $time، $left." else "Next is $name at $time, $left."
            }
            else -> {
                val k = when (ask) { Ask.ONE_FAJR -> "fajr"; Ask.ONE_SUNRISE -> "sunrise"; Ask.ONE_DHUHR -> "dhuhr"; Ask.ONE_ASR -> "asr"; Ask.ONE_MAGHRIB -> "maghrib"; else -> "isha" }
                val h = t.list().first { it.first == k }.second
                if (ar) "${nm(k)} اليوم في $city ${clock(h, true)}." else "${nm(k)} today in $city is at ${clock(h, false)}."
            }
        }
    }

    const val MARK = "\u200B"   // invisible start of a prayer reminder's text, so the app can tell them from yours

    /** Reminders still to come for [days] days from [now]: (epoch millis, text). [early] minutes before each prayer; sunrise has none. */
    fun plan(now: java.time.ZonedDateTime, cityIdx: Int, methodIdx: Int, hanafi: Boolean, early: Int, ar: Boolean, days: Int = 2): List<Pair<Long, String>> {
        val c = cities[cityIdx.coerceIn(0, cities.size - 1)]
        val m = methods[(if (methodIdx < 0) c.method else methodIdx).coerceIn(0, methods.size - 1)]
        val tz = now.offset.totalSeconds / 3600.0
        val out = ArrayList<Pair<Long, String>>()
        for (d in 0 until days) {
            val date = now.toLocalDate().plusDays(d.toLong())
            val t = compute(date, c.lat, c.lon, tz, m, hanafi)
            for ((k, h) in t.list()) {
                if (k == "sunrise" || h.isNaN()) continue
                val at = date.atStartOfDay(now.zone).toInstant().toEpochMilli() + Math.round(h * 3600000.0) - early * 60000L
                if (at <= now.toInstant().toEpochMilli() + 30000L) continue
                val nm = if (ar) names.getValue(k).second else names.getValue(k).first
                val text = if (early > 0) (if (ar) "باقي $early دقيقة على أذان $nm" else "$nm in $early min")
                           else (if (ar) "حان وقت أذان $nm" else "It's time for $nm")
                out.add(at to MARK + text)
            }
        }
        return out
    }

    /** The next day (today counts) on which the Hijri calendar shows [month]/[day], and how many days away it is; null if not within about 13 months. */
    fun nextHijri(today: LocalDate, month: Int, day: Int): Pair<LocalDate, Int>? {
        for (d in 0..400) {
            val date = today.plusDays(d.toLong())
            val h = HijrahDate.from(date)
            if (h.get(java.time.temporal.ChronoField.MONTH_OF_YEAR) == month && h.get(java.time.temporal.ChronoField.DAY_OF_MONTH) == day) return date to d
        }
        return null
    }

    private val monthsAr2 = listOf("يناير", "فبراير", "مارس", "أبريل", "مايو", "يونيو", "يوليو", "أغسطس", "سبتمبر", "أكتوبر", "نوفمبر", "ديسمبر")

    private fun dateWords(d: LocalDate, ar: Boolean): String =
        if (ar) arabicDigits("${d.dayOfMonth}") + " " + monthsAr2[d.monthValue - 1] + " " + arabicDigits("${d.year}")
        else d.month.getDisplayName(java.time.format.TextStyle.FULL, java.util.Locale.ENGLISH) + " ${d.dayOfMonth}, ${d.year}"

    /** "How long until Ramadan / Eid": days left and the date by Umm al-Qura (the sighting may move it a day). */
    fun eventAnswer(ask: Ask, today: LocalDate, ar: Boolean): String {
        val (month, day, nameEn, nameAr) = when (ask) {
            Ask.RAMADAN -> Quad(9, 1, "Ramadan", "رمضان")
            Ask.EID_FITR -> Quad(10, 1, "Eid al-Fitr", "عيد الفطر")
            Ask.EID_ADHA -> Quad(12, 10, "Eid al-Adha", "عيد الأضحى")
            Ask.ASHURA -> Quad(1, 10, "Ashura", "عاشوراء")
            else -> Quad(1, 1, "the Hijri new year", "رأس السنة الهجرية")
        }
        val hn = HijrahDate.from(today).get(java.time.temporal.ChronoField.MONTH_OF_YEAR)
        val hd = HijrahDate.from(today).get(java.time.temporal.ChronoField.DAY_OF_MONTH)
        if (ask == Ask.RAMADAN && hn == 9) return if (ar) "نحن بشهر رمضان، اليوم ${arabicDigits("$hd")} رمضان. الله يتقبل منا ومنكم." else "It is Ramadan now, today is day $hd."
        val (date, n) = nextHijri(today, month, day) ?: return if (ar) "ما قدرت أحسبه." else "I couldn't work that out."
        val note = if (ar) " (حسب أم القرى، وممكن يتغير يوم برؤية الهلال)" else " (Umm al-Qura; moon sighting can move it a day)"
        return when (n) {
            0 -> if (ar) "اليوم $nameAr! كل عام وأنتم بخير." else "Today is $nameEn!"
            1 -> if (ar) "بكرة $nameAr" + " (" + dateWords(date, true) + ")." + note else "$nameEn is tomorrow (${dateWords(date, false)})." + note
            else -> if (ar) "باقي ${arabicDigits("$n")} يوم على $nameAr، يوم " + dateWords(date, true) + "." + note else "$n days until $nameEn, on ${dateWords(date, false)}." + note
        }
    }

    private data class Quad(val a: Int, val b: Int, val c: String, val d: String)

    // ---- settings by voice ----
    private val cityCmd = Regex("^(?:my city is|set my city to|set prayer city to|change prayer city to|change my prayer city to|prayer city is|prayer city)\\s+(.+)$|^(?:مدينتي|غير مدينه الصلاه ل|غير مدينه الصلاه الى|مدينه الصلاه|حط مدينتي)\\s*(?:هي |ل|الى )?(.+)$")
    private val remindOn = Regex("^(?:turn on |enable |start )?prayer (?:reminders|alerts|notifications)(?: on)?$|^remind me (?:of|about|at) (?:the )?prayers?(?: times)?$|^(?:فعل|شغل|ابدا) (?:تذكير|تنبيه|تنبيهات|اشعارات|تذكيرات) (?:ال)?صلاه$|^ذكرني (?:ب|عند )?(?:ال)?(?:صلاه|صلوات|اذان)$")
    private val remindOff = Regex("^(?:turn off |disable |stop )prayer (?:reminders|alerts|notifications)$|^prayer (?:reminders|alerts|notifications) off$|^(?:وقف|طفي|الغي|اوقف|عطل) (?:تذكير|تنبيه|تنبيهات|اشعارات|تذكيرات) (?:ال)?صلاه$")

    private fun clean(raw: String) = raw.trim().lowercase().replace('’', '\'').replace("'", "").replace(Regex("[?.!؟,]"), "").replace(Regex("\\s+"), " ").replace('أ', 'ا').replace('إ', 'ا').replace('ة', 'ه').replace('ى', 'ي').trim()

    fun cityIndex(name: String): Int {
        val q = clean(name).removePrefix("ال").trim()
        if (q.length < 2) return -1
        val i = cities.indexOfFirst { clean(it.name) == q || clean(it.ar).removePrefix("ال") == q }
        return if (i >= 0) i else cities.indexOfFirst { clean(it.name).startsWith(q) && q.length >= 3 }
    }

    /** "my city is Basra" / "ذكرني بالصلاة": the settings argument for the [[prayercfg:...]] tag ("city|3", "remind|on", "remind|off"), or null. */
    fun parseConfig(raw: String): String? {
        val s = clean(raw)
        if (remindOff.matches(s)) return "remind|off"
        if (remindOn.matches(s)) return "remind|on"
        cityCmd.find(s)?.let { m ->
            val i = cityIndex(m.groupValues[1].ifEmpty { m.groupValues[2] })
            if (i >= 0) return "city|$i"
        }
        return null
    }

    /** The next prayer as three pieces for a card: (name, clock time, "in 45 min"). "Tomorrow" is added to the time when it is the next day's Fajr. */
    fun nextParts(cityIdx: Int, methodIdx: Int, hanafi: Boolean, now: java.time.ZonedDateTime, ar: Boolean): Triple<String, String, String> {
        val c = cities[cityIdx.coerceIn(0, cities.size - 1)]
        val m = methods[(if (methodIdx < 0) c.method else methodIdx).coerceIn(0, methods.size - 1)]
        val tz = now.offset.totalSeconds / 3600.0
        val today = now.toLocalDate()
        val t = compute(today, c.lat, c.lon, tz, m, hanafi)
        val nowH = now.hour + now.minute / 60.0
        val tom = compute(today.plusDays(1), c.lat, c.lon, tz, m, hanafi)
        val (k, h, tomorrow) = next(t, nowH, tom.fajr)
        val mins = Math.round(((if (tomorrow) h + 24 else h) - nowH) * 60).toInt()
        val nm = if (ar) names.getValue(k).second else names.getValue(k).first
        return Triple(nm, clock(h, ar) + (if (tomorrow) (if (ar) " بكرة" else " tomorrow") else ""), until(mins, ar))
    }
}
