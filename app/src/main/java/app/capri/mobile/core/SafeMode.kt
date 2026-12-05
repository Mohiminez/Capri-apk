package app.capri.mobile

/**
 * Crash-loop recovery, borrowed from the PC version: after repeated startup failures the settings are moved aside
 * (saved to a backup file) while the API keys, provider choice and language stay, so a bad saved setting cannot trap
 * the app in a crash loop. Pure decision logic; the file work lives in Prefs.
 */
object SafeMode {
    /** the app died this many times inside the window */
    const val LOOP = 3
    const val WINDOW_MS = 5 * 60_000L

    fun needed(recentFatal: Int): Boolean = recentFatal >= LOOP

    /** true for a setting that must survive the reset */
    fun keep(key: String): Boolean {
        val k = key.lowercase()
        if (Regex("^[kum]\\d+$").matches(k)) return true                    // each provider's key, address and model
        if (k.contains("token") || k.contains("secret") || k.contains("apikey")) return true
        return k in setOf("provider", "lang", "replylang", "firstrundone", "localmodel", "nick")
    }

    fun toReset(keys: Collection<String>): List<String> = keys.filter { !keep(it) }

    /** the backup text: one "key=value" per line, secrets never written */
    fun backupText(entries: Map<String, Any?>): String =
        entries.filter { !keep(it.key) && !it.key.lowercase().let { k -> k.contains("key") || k.contains("token") || k.contains("secret") || k.contains("pass") } }
            .entries.sortedBy { it.key }.joinToString("\n") { it.key + "=" + (it.value?.toString() ?: "").replace("\n", " ").take(300) }
}
