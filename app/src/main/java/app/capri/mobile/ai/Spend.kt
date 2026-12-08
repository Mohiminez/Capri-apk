package app.capri.mobile

/**
 * How much she has used the brain: asks and tokens per day, kept for two weeks (like capri-desktop's Spend, minus prices,
 * which go stale). Stored as one pref string "day:asks:in:out;day:asks:in:out". Pure, so it is unit tested.
 */
object Spend {
    class Row(val day: Int, val asks: Int, val tokIn: Long, val tokOut: Long) { val tokens get() = tokIn + tokOut }

    const val KEEP_DAYS = 14

    fun parse(raw: String): List<Row> = raw.split(";").mapNotNull { p ->
        val f = p.split(":")
        if (f.size != 4) null else try { Row(f[0].toInt(), f[1].toInt(), f[2].toLong(), f[3].toLong()) } catch (e: NumberFormatException) { null }
    }

    private fun write(rows: List<Row>) = rows.joinToString(";") { "${it.day}:${it.asks}:${it.tokIn}:${it.tokOut}" }

    /** Adds one ask to today's row and drops anything older than two weeks. */
    fun add(raw: String, day: Int, tokIn: Long, tokOut: Long): String {
        val rows = parse(raw).filter { it.day > day - KEEP_DAYS }.toMutableList()
        val i = rows.indexOfFirst { it.day == day }
        if (i >= 0) { val r = rows[i]; rows[i] = Row(day, r.asks + 1, r.tokIn + tokIn.coerceAtLeast(0), r.tokOut + tokOut.coerceAtLeast(0)) }
        else rows.add(Row(day, 1, tokIn.coerceAtLeast(0), tokOut.coerceAtLeast(0)))
        return write(rows.sortedBy { it.day })
    }

    fun today(raw: String, day: Int): Row = parse(raw).firstOrNull { it.day == day } ?: Row(day, 0, 0, 0)

    fun week(raw: String, day: Int): Row {
        val rs = parse(raw).filter { it.day > day - 7 && it.day <= day }
        return Row(day, rs.sumOf { it.asks }, rs.sumOf { it.tokIn }, rs.sumOf { it.tokOut })
    }

    /** About 4 characters to a token, when a provider does not say. */
    fun estimate(chars: Int): Long = (chars / 4 + 1).toLong()

    fun tokens(n: Long): String = when {
        n >= 1_000_000 -> String.format(java.util.Locale.US, "%.1fM", n / 1_000_000.0)
        n >= 10_000 -> "${n / 1000}k"
        n >= 1000 -> String.format(java.util.Locale.US, "%.1fk", n / 1000.0)
        else -> n.toString()
    }

    fun line(raw: String, day: Int, ar: Boolean): String {
        val t = today(raw, day); val w = week(raw, day)
        return if (ar) "اليوم: ${t.asks} طلب، ${tokens(t.tokens)} توكن  ·  الأسبوع: ${w.asks} طلب، ${tokens(w.tokens)} توكن"
        else "Today: ${t.asks} asks, ${tokens(t.tokens)} tokens  ·  7 days: ${w.asks} asks, ${tokens(w.tokens)} tokens"
    }

    // ---- real numbers from the provider, and what is left ----

    private val inRe = Regex("\"prompt_tokens\"\\s*:\\s*(\\d+)")
    private val outRe = Regex("\"completion_tokens\"\\s*:\\s*(\\d+)")

    /** (tokens in, tokens out) as the provider counted them, or null when the answer carries no usage block. */
    fun usageFrom(body: String): Pair<Long, Long>? {
        val a = inRe.find(body)?.groupValues?.get(1)?.toLongOrNull() ?: return null
        val c = outRe.find(body)?.groupValues?.get(1)?.toLongOrNull() ?: 0L
        return a to c
    }

    /** What a provider says is left of its free allowance, from the x-ratelimit-* headers (Groq, OpenAI, Mistral and others send them). */
    class Quota(val remTok: Long?, val limTok: Long?, val remReq: Long?, val limReq: Long?, val reset: String, val at: Long)

    fun quotaFrom(header: (String) -> String?, now: Long): Quota? {
        fun n(k: String) = header(k)?.trim()?.toDoubleOrNull()?.toLong()
        val rt = n("x-ratelimit-remaining-tokens"); val lt = n("x-ratelimit-limit-tokens")
        val rr = n("x-ratelimit-remaining-requests"); val lr = n("x-ratelimit-limit-requests")
        if (rt == null && rr == null) return null
        return Quota(rt, lt, rr, lr, (header("x-ratelimit-reset-tokens") ?: header("x-ratelimit-reset-requests") ?: "").trim().take(20), now)
    }

    /** How much of the provider's own limit is left, 0..100, from its last answer; -1 when unknown or too old to mean anything (limits reset by the minute). */
    fun quotaLeft(q: Quota?, now: Long): Int {
        if (q == null || now - q.at > 90_000L) return -1
        val t = if (q.remTok != null && q.limTok != null && q.limTok > 0) (q.remTok * 100 / q.limTok).toInt() else -1
        val r = if (q.remReq != null && q.limReq != null && q.limReq > 0) (q.remReq * 100 / q.limReq).toInt() else -1
        val known = listOf(t, r).filter { it >= 0 }
        return if (known.isEmpty()) -1 else known.min().coerceIn(0, 100)
    }

    fun quotaWrite(q: Quota) = listOf(q.remTok ?: "", q.limTok ?: "", q.remReq ?: "", q.limReq ?: "", q.reset.replace("|", ""), q.at).joinToString("|")

    fun quotaRead(raw: String): Quota? {
        val f = raw.split("|"); if (f.size != 6) return null
        return Quota(f[0].toLongOrNull(), f[1].toLongOrNull(), f[2].toLongOrNull(), f[3].toLongOrNull(), f[4], f[5].toLongOrNull() ?: return null)
    }

    private fun ago(ms: Long, ar: Boolean): String {
        val m = (ms / 60000).toInt()
        return if (ar) (if (m < 1) "الحين" else if (m < 60) "قبل $m د" else "قبل ${m / 60} س") else (if (m < 1) "just now" else if (m < 60) "$m min ago" else "${m / 60} h ago")
    }

    /** "Left (as Groq said, 2 min ago): 5.4k of 6k tokens, 28 of 30 requests". */
    fun quotaLine(q: Quota, provider: String, now: Long, ar: Boolean): String {
        val parts = ArrayList<String>()
        if (q.remTok != null) parts.add(tokens(q.remTok) + (if (q.limTok != null) (if (ar) " من " else " of ") + tokens(q.limTok) else "") + (if (ar) " توكن" else " tokens"))
        if (q.remReq != null) parts.add("${q.remReq}" + (if (q.limReq != null) (if (ar) " من " else " of ") + q.limReq else "") + (if (ar) " طلب" else " requests"))
        val w = ago(now - q.at, ar)
        return (if (ar) "المتبقي ($provider، $w): " else "Left ($provider, $w): ") + parts.joinToString(if (ar) "، " else ", ")
    }

    /** Your own daily budget minus what you used today (never below zero), as 0..100 percent used. */
    fun percentUsed(budget: Long, used: Long): Int = if (budget <= 0) 0 else (used * 100 / budget).toInt().coerceIn(0, 100)

    fun budgetLine(budget: Long, used: Long, ar: Boolean): String {
        if (budget <= 0) return if (ar) "ما حددت ميزانية يومية." else "No daily budget set."
        val left = (budget - used).coerceAtLeast(0)
        return if (ar) "الميزانية اليومية: استخدمت ${tokens(used)} من ${tokens(budget)} توكن (${percentUsed(budget, used)}٪)، والمتبقي ${tokens(left)}."
        else "Daily budget: used ${tokens(used)} of ${tokens(budget)} tokens (${percentUsed(budget, used)}%), ${tokens(left)} left."
    }
}
