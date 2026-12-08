package app.capri.mobile

/**
 * Initiative: when she may speak first. The rules are deterministic and checked before any model is asked, so a quiet phone costs nothing
 * (the idea follows CapriCore's Initiative page, written for the phone). Pure logic, tested.
 *
 *  - OCCASIONAL: at least 6 minutes between comments, at most 10 in a rolling hour. CONVERSATIONAL: 2 minutes, at most 30.
 *  - A custom limit (1..30 per hour) overrides the preset; spacing is then one hour divided by the limit.
 *  - Quiet hours (default 23:00 to 09:00) can be switched off. A failed or declined attempt waits one minute.
 *  - Anything that means "not now" (typing, she is talking or thinking, a call, screen off) blocks it, and so does a recent chat (45 s).
 */
object Initiative {
    enum class Mode { OFF, OCCASIONAL, CONVERSATIONAL }
    enum class Why { GO, OFF, QUIET_HOURS, BLOCKED, RECENT_CHAT, TOO_SOON, HOUR_FULL, COOLDOWN }

    const val HOUR = 3_600_000L
    const val AFTER_CHAT = 45_000L
    const val AFTER_FAIL = 60_000L

    fun mode(i: Int) = Mode.values().getOrElse(i) { Mode.OFF }

    /** The pref is -1 until you touch it; then the old "she checks in" switch decides (on = Occasional). */
    fun effective(pref: Int, legacyCheckIn: Boolean): Mode =
        if (pref >= 0) mode(pref) else if (legacyCheckIn) Mode.OCCASIONAL else Mode.OFF

    fun perHour(m: Mode, custom: Int): Int = if (custom in 1..30 && m != Mode.OFF) custom else when (m) { Mode.OFF -> 0; Mode.OCCASIONAL -> 10; Mode.CONVERSATIONAL -> 30 }

    fun minGapMs(m: Mode, custom: Int): Long {
        val base = when (m) { Mode.OFF -> Long.MAX_VALUE; Mode.OCCASIONAL -> 6 * 60_000L; Mode.CONVERSATIONAL -> 2 * 60_000L }
        if (m == Mode.OFF) return base
        val limit = perHour(m, custom)
        return if (custom in 1..30) HOUR / limit else base
    }

    /** minute of day 0..1439. Works across midnight (23:00 to 09:00). Equal start and end means no quiet hours. */
    fun inQuiet(minute: Int, from: Int, to: Int): Boolean =
        if (from == to) false else if (from < to) minute in from until to else (minute >= from || minute < to)

    class Cfg(val mode: Mode, val custom: Int = 0, val quietOn: Boolean = true, val quietFrom: Int = 23 * 60, val quietTo: Int = 9 * 60)

    /** history: when her earlier comments were delivered (any order). lastFailAt: 0 if none. lastChatAt: your last message or her last reply. */
    fun decide(cfg: Cfg, now: Long, minuteOfDay: Int, history: List<Long>, lastFailAt: Long, lastChatAt: Long, blocked: Boolean): Why {
        if (cfg.mode == Mode.OFF) return Why.OFF
        if (cfg.quietOn && inQuiet(minuteOfDay, cfg.quietFrom, cfg.quietTo)) return Why.QUIET_HOURS
        if (blocked) return Why.BLOCKED
        if (now - lastChatAt < AFTER_CHAT) return Why.RECENT_CHAT
        if (lastFailAt > 0 && now - lastFailAt < AFTER_FAIL) return Why.COOLDOWN
        val inHour = history.count { now - it in 0 until HOUR }
        if (inHour >= perHour(cfg.mode, cfg.custom)) return Why.HOUR_FULL
        val last = history.filter { it <= now }.maxOrNull() ?: 0L
        if (last > 0 && now - last < minGapMs(cfg.mode, cfg.custom)) return Why.TOO_SOON
        return Why.GO
    }

    fun parseLog(s: String): List<Long> = s.split(',').mapNotNull { it.trim().toLongOrNull() }
    /** Adds one delivery and drops anything older than an hour (the log never grows). */
    fun addLog(s: String, now: Long): String = (parseLog(s).filter { now - it in 0 until HOUR } + now).joinToString(",")

    /** The line a settings page shows: why she is or is not about to speak. */
    fun status(w: Why, ar: Boolean): String = when (w) {
        Why.GO -> if (ar) "جاهزة تعلّق" else "Ready to comment"
        Why.OFF -> if (ar) "مطفية" else "Off"
        Why.QUIET_HOURS -> if (ar) "ساعات الهدوء" else "Quiet hours"
        Why.BLOCKED -> if (ar) "مشغولة أو الشاشة مطفية" else "Busy, or the screen is off"
        Why.RECENT_CHAT -> if (ar) "توّنا نحچي" else "We just talked"
        Why.TOO_SOON -> if (ar) "باقي شوي على الجاية" else "Waiting between comments"
        Why.HOUR_FULL -> if (ar) "خلص سقف الساعة" else "This hour's limit is used"
        Why.COOLDOWN -> if (ar) "تهدئة بعد محاولة فاشلة" else "Cooling down after a failed try"
    }

    /** What she is asked. The model may answer NOTHING and then nobody hears anything. */
    fun prompt(mode: Mode, ar: Boolean, hour: Int): String {
        val part = when (hour) { in 5..11 -> "morning"; in 12..17 -> "afternoon"; in 18..22 -> "evening"; else -> "night" }
        val style = if (mode == Mode.CONVERSATIONAL) "Be chatty and curious. One or two short sentences." else "Keep it to one short line, only if it is worth it."
        val lang = if (ar) " Speak in their dialect." else ""
        return "(It is $part and they haven't spoken to you for a while. You may say one thing unprompted: a thought, a joke, a small observation. $style Don't ask what's up and don't mention this note.$lang If nothing is worth saying, reply with exactly NOTHING.)"
    }
}
