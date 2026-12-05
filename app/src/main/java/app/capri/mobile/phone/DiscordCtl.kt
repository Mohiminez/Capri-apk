package app.capri.mobile

/**
 * Discord voice-call control (the PC version drives Discord desktop; on a phone she presses the same buttons through the
 * accessibility service). She never types, never joins a call by herself, and only presses mute, deafen, leave or camera.
 */
object DiscordCtl {
    enum class Cmd(val key: String, val labels: List<String>) {
        MUTE("mute", listOf("mute", "unmute", "كتم", "إلغاء كتم", "ميوت")),
        DEAFEN("deafen", listOf("deafen", "undeafen", "صمم", "إلغاء الصمم")),
        LEAVE("leave", listOf("disconnect", "leave call", "leave voice", "قطع الاتصال", "مغادرة")),
        OPEN("open", emptyList());
        companion object { fun of(s: String): Cmd? = values().firstOrNull { it.key == s.trim().lowercase() } }
    }

    private val mentions = Regex("discord|ديسكورد|ديسكورت|دسكورد", RegexOption.IGNORE_CASE)

    /** "mute me on discord", "اكتم المايك بالديسكورد", "leave the discord call" → the command, or null when Discord isn't mentioned */
    fun parse(raw: String): Cmd? {
        val r = raw.lowercase()
        if (!mentions.containsMatchIn(r)) return null
        return when {
            Regex("deafen|صمم|صمّم").containsMatchIn(r) -> Cmd.DEAFEN
            Regex("unmute|mute|اكتم|كتم|ميوت|سكت").containsMatchIn(r) -> Cmd.MUTE
            Regex("leave|disconnect|hang up|اطلع|غادر|اقفل المكالم|قطع").containsMatchIn(r) -> Cmd.LEAVE
            Regex("open|افتح|شغل").containsMatchIn(r) -> Cmd.OPEN
            else -> null
        }
    }

    fun tag(c: Cmd): String = "[[discord:" + c.key + "]]"
}
