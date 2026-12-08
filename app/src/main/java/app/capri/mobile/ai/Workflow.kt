package app.capri.mobile

/**
 * Recorded workflows, the phone version of CapriCore's task training. Say "record workflow morning", do your usual things
 * (open an app, start music, set a timer...) by talking to her, then say "save workflow": she stores a custom command called "morning"
 * that replays the same steps. It is a normal line in your custom commands, so you can read and edit it there.
 * Only harmless, repeatable actions are recorded; jobs, screen control and anything that changes your data are left out on purpose.
 */
object Workflow {
    sealed class Cmd { class Start(val name: String) : Cmd(); object Save : Cmd(); object Cancel : Cmd() }

    private val replayable = setOf("open", "url", "music", "media", "volume", "timer", "alarm", "stopwatch", "flash", "nav", "search", "copy", "weather", "wiki", "brief", "playing", "browse", "mode")
    const val MAX_STEPS = 12

    private val start = Regex("^(?:please )?(?:record|start recording|learn) (?:a |the )?(?:workflow|routine|macro)(?: called| named)?\\s+(.{1,40})$", RegexOption.IGNORE_CASE)
    private val startAr = Regex("^(?:سجلي|سجل|تعلمي|تعلم)\\s+(?:سير عمل|روتين|ماكرو)\\s+(.{1,40})$")
    private val save = Regex("^(?:save|finish|end|stop) (?:the )?(?:workflow|routine|macro|recording)$|^(?:خزني|خزن|احفظي|احفظ|خلصي|خلص|وقفي|وقف) (?:سير العمل|الروتين|التسجيل)$", RegexOption.IGNORE_CASE)
    private val cancel = Regex("^(?:cancel|discard|drop) (?:the )?(?:workflow|routine|macro|recording)$|^(?:الغي|ألغي|الغ|ألغ) (?:سير العمل|الروتين|التسجيل)$", RegexOption.IGNORE_CASE)

    fun parse(said: String): Cmd? {
        val t = said.trim().trimEnd('.', '!', '?', '؟')
        start.find(t)?.let { return Cmd.Start(cleanName(it.groupValues[1])) }
        startAr.find(t)?.let { return Cmd.Start(cleanName(it.groupValues[1])) }
        if (save.matches(t)) return Cmd.Save
        if (cancel.matches(t)) return Cmd.Cancel
        return null
    }

    /** The phrase you will say later: lower case, no tags or the => sign, short. */
    fun cleanName(n: String) = n.replace(Regex("[\\[\\]{}|=>#\\n\\r]"), " ").replace(Regex("\\s+"), " ").trim().lowercase().take(30)

    private var name = ""
    private val steps = ArrayList<String>()
    val recording: Boolean @Synchronized get() = name.isNotEmpty()
    val label: String @Synchronized get() = name
    val count: Int @Synchronized get() = steps.size

    @Synchronized fun begin(n: String): Boolean { val c = cleanName(n); if (c.isEmpty()) return false; name = c; steps.clear(); return true }
    @Synchronized fun cancel() { name = ""; steps.clear() }

    /** Offered every action that runs; kept only while recording, only if replayable, never twice in a row. */
    @Synchronized fun note(action: String, arg: String) {
        if (name.isEmpty() || action !in replayable || steps.size >= MAX_STEPS) return
        val a = arg.replace(Regex("[\\[\\]\\n\\r]"), " ").replace("|", "/").trim().take(80)
        val tag = "[[$action:$a]]"
        if (steps.lastOrNull() != tag) steps.add(tag)
    }

    /** The custom-command line for what was recorded, or null when nothing worth saving was done. Ends the recording. */
    @Synchronized fun finish(ar: Boolean): String? {
        val n = name; val s = steps.toList(); name = ""; steps.clear()
        if (n.isEmpty() || s.isEmpty()) return null
        return n + " => " + (if (ar) "تمام. " else "On it. ") + s.joinToString(" ")
    }

    /** Puts [line] into your custom commands; a line for the same phrase is replaced, not doubled. */
    fun merge(skills: String, line: String): String {
        val phrase = line.substringBefore("=>").trim().lowercase()
        val kept = skills.lines().filter { it.isNotBlank() && it.substringBefore("=>").trim().lowercase() != phrase }
        return (kept + line).joinToString("\n")
    }

    /**
     * One call for both chat and overlay: if [said] is a workflow command, do it and return what she should say, else null.
     * [skills] holds your custom commands, [store] writes them back.
     */
    fun handle(said: String, skills: String, ar: Boolean, store: (String) -> Unit): String? {
        return when (val c = parse(said) ?: return null) {
            is Cmd.Start -> if (begin(c.name)) (if (ar) "تمام، أسجّل \"${c.name}\". سوّ اللي تبيه وبعدها قول: خزني سير العمل." else "Recording \"${c.name}\". Do your things, then say: save workflow.")
                else (if (ar) "شنو اسمه؟" else "What should I call it?")
            Cmd.Cancel -> { val was = recording; cancel(); if (was) (if (ar) "ألغيت التسجيل." else "Recording dropped.") else (if (ar) "ما أسجّل شي." else "I wasn't recording.") }
            Cmd.Save -> {
                if (!recording) return if (ar) "ما أسجّل شي الحين." else "I'm not recording anything."
                val n = label; val k = count
                val line = finish(ar)
                if (line == null) (if (ar) "ما سجلت شي مفيد، فلغيته." else "Nothing worth saving happened, so I dropped it.")
                else { store(merge(skills, line)); if (ar) "خزنته! قول \"$n\" وأسوي الـ $k خطوات." else "Saved! Say \"$n\" and I'll replay those $k steps." }
            }
        }
    }
}
