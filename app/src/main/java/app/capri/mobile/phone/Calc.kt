package app.capri.mobile

import java.util.Random

/**
 * Answers sums, percentages, unit conversions, coin flips, dice and "pick one" on the phone, with no brain and no internet:
 * instant, free, and exact (a language model is the wrong tool for arithmetic). Works in English and Arabic, with Arabic-Indic digits.
 * Pure and tested. [answer] returns null for anything that is not clearly one of these, so ordinary chat still reaches the brain.
 */
object Calc {
    fun answer(raw: String, ar: Boolean, rnd: Random = Random()): String? {
        val s = clean(raw)
        if (s.isEmpty() || s.length > 90) return null
        return chance(s, ar, rnd) ?: convert(s, ar) ?: percent(s, ar) ?: sum(s, ar)
    }

    // ---------- text clean-up ----------
    private fun digits(s: String): String {
        val sb = StringBuilder()
        for (c in s) sb.append(when (c) { in '٠'..'٩' -> '0' + (c - '٠'); in '۰'..'۹' -> '0' + (c - '۰'); '٫' -> '.'; '٪' -> '%'; '×' -> '*'; '÷' -> '/'; else -> c })
        return sb.toString()
    }

    private val lead = Regex("^(?:(?:hey |hi |ok |okay )?(?:capri|كابري)[, ،]*)?(?:(?:please|can you|could you|لو سمحت|ممكن)[, ]*)*")

    private fun clean(raw: String): String {
        var s = digits(raw.trim().lowercase()).replace('’', '\'').replace(Regex("(?<=\\d),(?=\\d{3}\\b)"), "")
        s = s.replace(Regex("\\s+"), " ").trim().trimEnd('?', '.', '!', '=', '؟', ' ')
        s = s.replace(lead, "").trim()
        return s
    }

    private val ask = Regex("^(?:what(?:'s| is| are)|how much is|how many is|calculate|calc|compute|work out|solve|convert|احسب(?:ي)?(?: لي)?|كم (?:يساوي|هو|هي)?|شكثر|شنو ناتج|ناتج)\\s+")

    private fun hadAsk(s: String) = ask.containsMatchIn(s)
    private fun noAsk(s: String) = s.replace(ask, "").trim()

    // ---------- coin, dice, random, choose ----------
    private fun chance(s: String, ar: Boolean, rnd: Random): String? {
        if (Regex("^(?:flip|toss) (?:a |the )?coin$|^heads or tails$|^(?:اقلب|اقلبي|ارمي|ارم|ارمِ) (?:لي )?(?:عمله|عملة|قطعه|قطعة)(?: معدنيه| معدنية)?$|^صوره ولا كتابه$|^صورة ولا كتابة$").matches(s))
            return if (rnd.nextBoolean()) (if (ar) "صورة." else "Heads.") else (if (ar) "كتابة." else "Tails.")
        Regex("^(?:roll|throw) (?:a |an |the )?(?:die|dice|d(\\d{1,3}))(?: ?d(\\d{1,3}))?$|^(?:ارمي|ارم|رمي|اقلبي) (?:لي )?(?:النرد|نرد|الزهر|زهر)$").find(s)?.let { m ->
            val sides = (m.groupValues.getOrNull(1)?.toIntOrNull() ?: m.groupValues.getOrNull(2)?.toIntOrNull() ?: 6).coerceIn(2, 1000)
            return (if (ar) "طلع " else "You rolled ") + (rnd.nextInt(sides) + 1) + (if (sides != 6) (if (ar) " (من $sides)." else " (d$sides).") else ".")
        }
        Regex("^(?:pick|give me|choose|say) (?:a |me a )?(?:random )?number (?:between|from) (-?\\d+) (?:and|to) (-?\\d+)$|^random number (?:between|from) (-?\\d+) (?:and|to) (-?\\d+)$|^(?:اختاري?|اعطني|هات) (?:لي )?(?:رقم|رقما|عدد)(?: عشوائي)? (?:بين|من) (-?\\d+) (?:و|الى|إلى|لين) (-?\\d+)$|^رقم عشوائي (?:بين|من) (-?\\d+) (?:و|الى|إلى) (-?\\d+)$").find(s)?.let { m ->
            val g = m.groupValues.drop(1).filter { it.isNotEmpty() }
            val a = g.getOrNull(0)?.toLongOrNull(); val b = g.getOrNull(1)?.toLongOrNull()
            if (a == null || b == null || Math.abs(a) > 1_000_000_000L || Math.abs(b) > 1_000_000_000L) return null
            val lo = minOf(a, b); val hi = maxOf(a, b)
            return (if (ar) "الرقم: " else "Number: ") + (lo + (rnd.nextDouble() * (hi - lo + 1)).toLong().coerceAtMost(hi - lo))
        }
        Regex("^(?:choose|pick|decide) (?:between|one of) (.{1,40}?) (?:or|and) (.{1,40})$|^(?:اختاري?|قرري?) (?:لي )?بين (.{1,40}?) (?:و|ولا|او|أو) (.{1,40})$").find(s)?.let { m ->
            val g = m.groupValues.drop(1).filter { it.isNotEmpty() }
            if (g.size >= 2 && !g[0].contains(" or ") && !g[1].contains(" or ")) return (if (ar) "أختار: " else "I pick: ") + g[rnd.nextInt(2)].trim()
        }
        return null
    }

    // ---------- percentages ----------
    private val num = "(-?\\d+(?:\\.\\d+)?)"

    private fun percent(raw: String, ar: Boolean): String? {
        val s = noAsk(raw)
        Regex("^$num ?(?:%|percent|بالمئه|بالمئة|بالمية|في المية|في المئة) (?:of|من) $num$").find(s)?.let { m ->
            return say(m.groupValues[1].toDouble() * m.groupValues[2].toDouble() / 100.0, ar)
        }
        Regex("^(?:what )?(?:percent|percentage|%) (?:is|of) $num (?:of|from|out of) $num$|^$num (?:is what percent of|as a percent of) $num$").find(s)?.let { m ->
            val g = m.groupValues.drop(1).filter { it.isNotEmpty() }
            val a = g[0].toDouble(); val b = g[1].toDouble()
            if (b == 0.0) return null
            return say(a / b * 100.0, ar) + "%"
        }
        Regex("^(?:add|plus) $num ?% (?:to|on) $num$|^$num \\+ $num ?%$").find(s)?.let { m ->
            val g = m.groupValues.drop(1).filter { it.isNotEmpty() }
            val a = g[0].toDouble(); val b = g[1].toDouble()
            return say(if (m.value.startsWith("add") || m.value.startsWith("plus")) b * (1 + a / 100.0) else a * (1 + b / 100.0), ar)
        }
        Regex("^(?:take off|subtract|minus) $num ?% (?:from|off) $num$|^$num (?:minus|-) $num ?%$").find(s)?.let { m ->
            val g = m.groupValues.drop(1).filter { it.isNotEmpty() }
            val a = g[0].toDouble(); val b = g[1].toDouble()
            return say(if (m.value.startsWith("take") || m.value.startsWith("sub") || m.value.startsWith("minus")) b * (1 - a / 100.0) else a * (1 - b / 100.0), ar)
        }
        return null
    }

    // ---------- units ----------
    private class U(val dim: String, val f: Double)  // factor to the dimension's base unit
    private val units: Map<String, U> = HashMap<String, U>().apply {
        fun add(dim: String, f: Double, vararg names: String) { for (n in names) put(n, U(dim, f)) }
        add("len", 1.0, "m", "meter", "meters", "metre", "metres", "متر", "امتار", "أمتار")
        add("len", 1000.0, "km", "kilometer", "kilometers", "kilometre", "kilometres", "كيلومتر", "كيلومترات")
        add("len", 0.01, "cm", "centimeter", "centimeters", "centimetre", "centimetres", "سم", "سنتيمتر", "سنتي")
        add("len", 0.001, "mm", "millimeter", "millimeters", "ملم", "مليمتر")
        add("len", 1609.344, "mile", "miles", "mi", "ميل", "اميال", "أميال")
        add("len", 0.9144, "yard", "yards", "yd", "ياردة", "يارده")
        add("len", 0.3048, "foot", "feet", "ft", "قدم")
        add("len", 0.0254, "inch", "inches", "in", "انش", "إنش", "بوصة", "بوصه")
        add("mass", 1.0, "kg", "kilo", "kilos", "kilogram", "kilograms", "كيلو", "كغ", "كيلوغرام", "كيلوجرام")
        add("mass", 0.001, "g", "gram", "grams", "غرام", "جرام", "غم")
        add("mass", 0.45359237, "lb", "lbs", "pound", "pounds", "رطل", "باوند")
        add("mass", 0.028349523125, "oz", "ounce", "ounces", "اونصة", "أونصة", "اونصه")
        add("mass", 1000.0, "ton", "tons", "tonne", "tonnes", "طن")
        add("vol", 1.0, "l", "liter", "liters", "litre", "litres", "لتر", "ليتر")
        add("vol", 0.001, "ml", "milliliter", "milliliters", "millilitre", "مل", "ملل")
        add("vol", 3.785411784, "gallon", "gallons", "gal", "جالون")
        add("vol", 0.2365882365, "cup", "cups", "كوب")
        add("speed", 1.0, "kmh", "km/h", "kph", "كم/س", "كيلومتر/ساعة")
        add("speed", 1.609344, "mph", "ميل/ساعة")
        add("speed", 3.6, "m/s", "mps", "م/ث")
        add("data", 1.0, "b", "byte", "bytes", "بايت")
        add("data", 1024.0, "kb", "كيلوبايت")
        add("data", 1048576.0, "mb", "ميجا", "ميغا", "ميجابايت", "ميغابايت")
        add("data", 1073741824.0, "gb", "جيجا", "غيغا", "جيجابايت", "غيغابايت")
        add("data", 1099511627776.0, "tb", "تيرا", "تيرابايت")
        add("time", 1.0, "s", "sec", "secs", "second", "seconds", "ثانية", "ثواني", "ثانيه")
        add("time", 60.0, "min", "mins", "minute", "minutes", "دقيقة", "دقائق", "دقيقه")
        add("time", 3600.0, "h", "hr", "hrs", "hour", "hours", "ساعة", "ساعات", "ساعه")
        add("time", 86400.0, "day", "days", "يوم", "ايام", "أيام")
        add("time", 604800.0, "week", "weeks", "اسبوع", "أسبوع", "اسابيع", "أسابيع")
        for (t in listOf("c", "celsius", "°c", "درجة مئوية", "مئوية")) put(t, U("tc", 0.0))
        for (t in listOf("f", "fahrenheit", "°f", "فهرنهايت")) put(t, U("tf", 0.0))
        for (t in listOf("k", "kelvin", "كلفن")) put(t, U("tk", 0.0))
    }

    private fun convert(raw: String, ar: Boolean): String? {
        val s = noAsk(raw).replace("°", "").replace(Regex("^(?:convert )"), "")
        val m = Regex("^$num ?([a-z/؀-ۿ ]{1,22}?) (?:to|in|into|as|الى|إلى|بال|ب|كم) ?([a-z/؀-ۿ ]{1,22})$").find(s.replace(Regex("(\\d)([a-z؀-ۿ])"), "$1 $2")) ?: return null
        val v = m.groupValues[1].toDouble()
        val from = units[m.groupValues[2].trim()] ?: return null
        val to = units[m.groupValues[3].trim()] ?: return null
        if (from.dim.startsWith("t") && from.dim.length == 2 && to.dim.startsWith("t") && to.dim.length == 2) {
            val c = when (from.dim) { "tc" -> v; "tf" -> (v - 32) * 5 / 9; else -> v - 273.15 }
            val out = when (to.dim) { "tc" -> c; "tf" -> c * 9 / 5 + 32; else -> c + 273.15 }
            return say(out, ar)
        }
        if (from.dim != to.dim) return null
        return say(v * from.f / to.f, ar)
    }

    // ---------- sums ----------
    private fun sum(raw: String, ar: Boolean): String? {
        val asked = hadAsk(raw)
        var e = noAsk(raw)
        e = e.replace(Regex("\\bsquare root of ([\\d.]+)"), "sqrt($1)").replace(Regex("\\bsqrt of ([\\d.]+)"), "sqrt($1)").replace("جذر ", "sqrt ")
        e = e.replace(Regex("\\b(?:plus|and)\\b|زائد|زايد|زائد"), "+").replace(Regex("\\bminus\\b|ناقص"), "-")
            .replace(Regex("\\btimes\\b|\\bmultiplied by\\b|\\bx\\b|ضرب|في(?= \\d)"), "*").replace(Regex("\\bdivided by\\b|\\bover\\b|قسمه على|قسمة على|على(?= \\d)"), "/")
            .replace(Regex("\\bto the power of\\b|\\bpower\\b|اس"), "^").replace("**", "^")
        e = e.replace(Regex("(?<=\\d) ?% ?$"), "/100").replace(Regex("\\s+"), "")
        if (!Regex("^[0-9+\\-*/^().]*(?:sqrt\\()?[0-9+\\-*/^().]*$").matches(e) && !Regex("^[0-9+\\-*/^().sqrt]+$").matches(e)) return null
        if (!Regex("\\d").containsMatchIn(e)) return null
        // plain digits with a lone dash (phone numbers, dates, ranges) are not a sum unless she was asked to calculate
        val hasOp = Regex("[+*/^]|sqrt").containsMatchIn(e) || (asked && e.indexOf('-', 1) > 0)
        if (!hasOp) return null
        val v = try { Eval(e).run() } catch (x: Exception) { return if (asked) (if (ar) "ما قدرت أحسبها." else "I couldn't work that out.") else null }
        if (v.isNaN() || v.isInfinite()) return if (ar) "ما ينفع (قسمة على صفر؟)." else "That can't be done (divide by zero?)."
        return say(v, ar)
    }

    private class Eval(val s: String) {
        var i = 0
        fun run(): Double { val v = expr(); if (i != s.length) throw IllegalArgumentException(); return v }
        fun expr(): Double { var v = term(); while (i < s.length && (s[i] == '+' || s[i] == '-')) { val op = s[i++]; val r = term(); v = if (op == '+') v + r else v - r }; return v }
        fun term(): Double { var v = power(); while (i < s.length && (s[i] == '*' || s[i] == '/')) { val op = s[i++]; val r = power(); v = if (op == '*') v * r else v / r }; return v }
        fun power(): Double { val b = unary(); if (i < s.length && s[i] == '^') { i++; return Math.pow(b, power()) }; return b }
        fun unary(): Double { if (i < s.length && s[i] == '-') { i++; return -unary() }; if (i < s.length && s[i] == '+') { i++; return unary() }; return primary() }
        fun primary(): Double {
            if (s.startsWith("sqrt", i)) { i += 4; val a = if (i < s.length && s[i] == '(') primary() else unary(); return Math.sqrt(a) }
            if (i < s.length && s[i] == '(') { i++; val v = expr(); if (i >= s.length || s[i] != ')') throw IllegalArgumentException(); i++; return v }
            val st = i
            while (i < s.length && (s[i].isDigit() || s[i] == '.')) i++
            if (st == i) throw IllegalArgumentException()
            return s.substring(st, i).toDouble()
        }
    }

    /** 12 -> "12", 0.1+0.2 -> "0.3", 1/3 -> "0.333333". */
    fun fmt(v: Double): String {
        if (Math.abs(v) < 1e15 && v == Math.rint(v)) return v.toLong().toString()
        var t = String.format(Locale0.US, "%.6f", v).trimEnd('0').trimEnd('.')
        if (t == "-0" || t.isEmpty()) t = "0"
        return t
    }

    private fun say(v: Double, ar: Boolean) = (if (ar) "= " else "= ") + fmt(v)

    private object Locale0 { val US: java.util.Locale = java.util.Locale.US }
}
