package app.capri.mobile

/**
 * Where a "harmless" error was swallowed. Empty catch blocks used to hide everything; now each one leaves a
 * count and the app line it came from, so Diagnostics can show what keeps failing quietly. Thread safe, tiny, never throws.
 */
object Swallow {
    private val counts = LinkedHashMap<String, Int>()
    private val last = HashMap<String, String>()
    private const val MAX_KEYS = 40

    /** the first line of our own code in the stack, e.g. "Access.kt:212" */
    fun where(e: Throwable): String {
        for (f in e.stackTrace) if (f.className.startsWith("app.capri.mobile")) return "${f.fileName ?: f.className}:${f.lineNumber}"
        val f = e.stackTrace.firstOrNull() ?: return "unknown"
        return "${f.fileName ?: f.className}:${f.lineNumber}"
    }

    @Synchronized
    fun note(e: Throwable) {
        try {
            val k = where(e)
            if (!counts.containsKey(k) && counts.size >= MAX_KEYS) return
            counts[k] = (counts[k] ?: 0) + 1
            last[k] = (e.javaClass.simpleName + ": " + (e.message ?: "")).take(100)
        } catch (x: Throwable) { }
    }

    @Synchronized
    fun report(top: Int = 12): List<String> =
        counts.entries.sortedByDescending { it.value }.take(top).map { "${it.value}x ${it.key} ${last[it.key] ?: ""}" }

    @Synchronized fun total(): Int = counts.values.sum()
    @Synchronized fun clear() { counts.clear(); last.clear() }
}
