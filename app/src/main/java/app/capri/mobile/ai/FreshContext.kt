package app.capri.mobile

/**
 * Fresh context mode (idea from CapriCore's fresh-context mode): every question starts from an empty conversation.
 * For a helper used as a quick assistant ("look this up", "what is this word"), earlier turns only cost tokens and let
 * old answers leak into new ones. With the mode on, no earlier messages and no recap ride along with a question.
 * The visible chat, her notes about you and all settings are left alone. Pure Kotlin: no Android classes.
 */
object FreshContext {
    const val PREF = "freshContext"

    /** The earlier messages a turn may draw on: none in fresh mode. */
    fun <T> history(fresh: Boolean, snapshot: List<T>): List<T> = if (fresh) emptyList() else snapshot

    /** The recap of older messages: none in fresh mode. */
    fun recap(fresh: Boolean, recap: String): String = if (fresh) "" else recap

    private val ON = listOf("on", "enable", "start", "turn on", "switch on", "شغل", "شغّل", "فعل", "فعّل", "ابدي", "ابدأ", "شغلي", "فعلي", "افتحي")
    private val OFF = listOf("off", "disable", "stop", "turn off", "switch off", "وقف", "وقّف", "طفي", "طفّي", "الغي", "ألغي", "عطل", "عطّل", "وقفي", "عطلي", "الغي")
    private val WORDS = listOf("fresh context", "fresh mode", "fresh chat", "clean context", "clean slate mode", "سياق نظيف", "وضع نظيف", "سياق جديد", "وضع السياق النظيف", "محادثة نظيفة")

    private fun norm(s: String) = s.lowercase().replace(Regex("[\\u064B-\\u0652\\u0640]"), "").replace(Regex("[^\\p{L}\\p{N} ]"), " ").replace(Regex("\\s+"), " ").trim()

    /** true = switch on, false = switch off, null = not a fresh-mode command. */
    fun command(text: String): Boolean? {
        val t = norm(text)
        if (t.isEmpty() || t.length > 80 || WORDS.none { norm(it) in t }) return null
        val off = OFF.any { Regex("(^| )" + Regex.escape(norm(it)) + "( |$)").containsMatchIn(t) }
        val on = ON.any { Regex("(^| )" + Regex.escape(norm(it)) + "( |$)").containsMatchIn(t) }
        return when {
            off -> false
            on -> true
            else -> null
        }
    }
}
