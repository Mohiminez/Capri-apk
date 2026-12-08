package app.capri.mobile

/**
 * The CTX meter (like CapriCore's): how much of the brain's reading window the current chat fills.
 * An estimate only (about 3.6 characters per token plus her fixed instructions), good enough to see a chat getting heavy.
 * What does not fit is not lost: ContextWindow turns it into a short recap.
 */
object CtxMeter {
    const val SYSTEM_TOKENS = 1100
    const val LOCAL_WINDOW = 4096
    const val ONLINE_WINDOW = 128_000

    fun tokens(chars: Int) = (chars / 3.6).toInt()

    /** chars: the sizes of the messages that really go with the next request (the window, newest last). */
    fun used(chars: List<Int>): Int = SYSTEM_TOKENS + chars.sumOf { tokens(it) }

    fun percent(used: Int, window: Int): Int = if (window <= 0) 0 else (used.toLong() * 100 / window).toInt().coerceIn(0, 100)

    fun window(local: Boolean) = if (local) LOCAL_WINDOW else ONLINE_WINDOW

    fun label(used: Int, window: Int): String = "CTX " + compact(used) + " / " + compact(window) + "  " + percent(used, window) + "%"

    private fun compact(n: Int) = if (n >= 1000) (if (n % 1000 == 0) "${n / 1000}k" else String.format(java.util.Locale.US, "%.1fk", n / 1000.0)) else n.toString()
}
