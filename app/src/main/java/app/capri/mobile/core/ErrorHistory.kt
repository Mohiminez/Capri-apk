package app.capri.mobile

/** The last errors, newest first, and the scrubbing done before one leaves the phone. Pure. */
object ErrorHistory {
    const val MAX = 40
    private const val MARK = "\u001E\n"

    fun read(file: String): List<String> = file.split(MARK).filter { it.isNotBlank() }
    fun add(file: String, entry: String): String = (listOf(entry.take(3000)) + read(file)).take(MAX).joinToString(MARK)

    private val path = Regex("(?:/(?:data|storage|sdcard|home|Users)|content:|file:|[A-Za-z]:\\\\)[^\\s:)\"']*")
    private val key = Regex("\\b(?:sk-|gsk_|AIza|ghp_|github_pat_|xai-|hf_)[A-Za-z0-9_\\-]{8,}|\\b[Bb]earer\\s+[A-Za-z0-9._\\-]{8,}|([?&](?:key|token|api_key)=)[^&\\s]+|\\b(?=[A-Za-z_-]*[0-9])(?=[0-9_-]*[A-Za-z])[A-Za-z0-9_-]{32,}\\b")

    /** takes out keys, emails, file paths and the names given (the nickname) */
    fun scrub(text: String, names: List<String> = emptyList()): String {
        var s = key.replace(text) { it.groupValues[1] + "[key]" }
        s = Shield.redactEmails(s, "[email]")
        s = path.replace(s, "[path]")
        for (n in names) if (n.trim().length >= 3) s = s.replace(n.trim(), "[name]", true)
        return s
    }
}
