package app.capri.mobile

/**
 * The first-run flow, the same order as capri-desktop's first-run card: Capri says hello and asks for a brain (on this phone, a free key, a plan or key of your own, or no AI),
 * connects it, lets you make her yours (name, vibe, look) while a downloaded brain comes down, then voice, screen access, extras and her first job.
 * Pure data and rules, so it is unit tested; the screens are in FirstRunActivity.
 */
object Onboarding {
    const val PICK = 0; const val KEY = 1; const val ME = 2; const val VOICE = 3; const val ACCESS = 4; const val EXTRAS = 5; const val JOB = 6; const val DONE = 7
    const val LOCAL = 0; const val FREE = 1; const val OWN = 2; const val NOAI = 3

    // ---- her lines (the desktop's words, with "PC" turned into "phone") ----
    fun hello(ar: Boolean) = if (ar) "هلا يا چوم. أنا كابري، ذكاء اصطناعي أعيش على جوالك. أحتاج عقل قبل لا أرد عليك. اختار واحد." else "Hey, choom. I'm Capri, an AI who lives on your phone. I need a brain before I can talk back. Pick one."
    fun whileLine(ar: Boolean) = if (ar) "عقلي ينزل. وهو ينزل، سوّيني على ذوقك." else "My brain's on its way. While it comes down, make me yours."
    fun meLine(ar: Boolean) = if (ar) "سوّيني لك. شنو أناديك، وكيف أبين؟" else "Make me yours. What do I call you, and how should I look?"
    fun voiceLine(ar: Boolean) = if (ar) "هذا صوتي المجاني. اضغط جرّبه وتأكد أنك تسمعني." else "This is my free voice. Press Hear me and check you can hear me."
    fun accessLine(ar: Boolean) = if (ar) "عشان أقعد على شاشتك أحتاج إذن الظهور فوق التطبيقات." else "To sit on your screen I need permission to show over other apps."
    fun extrasLine(ar: Boolean) = if (ar) "هذي تكلف شوي أو تستخدم المايك، فهي اختيارك. بعدها عطني أول مهمة." else "These cost a little or use your mic, so they're your pick. Then give me my first job."
    fun jobLine(ar: Boolean) = if (ar) "عطني مهمة حقيقية وأسويها الحين." else "Give me a real job and I'll do it right now."
    fun jobWaitLine(ar: Boolean) = if (ar) "اختار أول مهمة. أسويها لحظة ما ينزل عقلي." else "Pick my first job. I'll do it the second my brain's in."
    fun aloneLine(ar: Boolean) = if (ar) "تمام، بس أنا. أقدر أفتح التطبيقات وأضبط المؤقتات بدون ذكاء اصطناعي." else "Got it, just me. I can still open apps and set timers with no AI."

    // ---- brains ----
    /** Free key pages, the desktop's three plus Groq (very fast): provider index, how to get the key. */
    class FreeKey(val provider: Int, val note: String, val noteAr: String, val step: String, val stepAr: String)
    val freeKeys = listOf(
        FreeKey(0, "Any Google account works.", "أي حساب قوقل يشتغل.", "Press Create API key", "اضغط Create API key"),
        FreeKey(1, "Free and very fast. Sign up with an email.", "مجاني وسريع جداً. سجّل بإيميل.", "Press Create API Key", "اضغط Create API Key"),
        FreeKey(2, "It may ask for a phone number.", "ممكن يطلب رقم جوال.", "Press Generate API Key", "اضغط Generate API Key"),
        FreeKey(3, "Pick a free model.", "اختار موديل مجاني.", "Press Create Key", "اضغط Create Key")
    )
    /** Paid or own: OpenAI, Claude, DeepSeek, Mistral, xAI Grok, then Ollama on this phone or a PC. */
    val ownKeys = listOf("OpenAI", "Claude", "DeepSeek", "Mistral", "xAI Grok", "Ollama")

    /** What follows each step. NO AI skips the key and the first job, as the desktop's NO AI path does. */
    fun after(step: Int, choice: Int): Int = when (step) {
        PICK -> if (choice == NOAI || choice == LOCAL) ME else KEY
        KEY -> ME
        ME -> VOICE
        VOICE -> ACCESS
        ACCESS -> EXTRAS
        EXTRAS -> if (choice == NOAI) DONE else JOB
        else -> DONE
    }

    fun before(step: Int, choice: Int): Int = when (step) {
        KEY -> PICK
        ME -> if (choice == FREE || choice == OWN) KEY else PICK
        VOICE -> ME
        ACCESS -> VOICE
        EXTRAS -> ACCESS
        JOB -> EXTRAS
        else -> PICK
    }

    /** A pasted key, tidied. Null when it cannot be one (empty, spaces inside, absurdly long). */
    fun cleanKey(raw: String?): String? {
        val k = (raw ?: "").trim().trim('"', '\'', '`')
        if (k.length < 8 || k.length > 300 || k.any { it.isWhitespace() }) return null
        return k
    }

    // ---- her looks: the desktop's five, in her five colour slots (hair, accent, eyes, edges, body) ----
    class Look(val name: String, val nameAr: String, val colours: List<String>?)
    val looks = listOf(
        Look("Hers", "الأصلي", null),
        Look("Cyber Cyan", "سايبر سيان", listOf("#00D8FF", "#FF2BD6", "#FFD000", "#7A5CFF", "")),
        Look("Toxic", "سام", listOf("#7CFF00", "#FF2E63", "#00E5FF", "#00A86B", "#0B1F12")),
        Look("Royal", "ملكي", listOf("#8A2BE2", "#FFD54A", "#00C2FF", "#FF4FA3", "#120A26")),
        Look("Bubblegum", "علكة", listOf("#FF7AC6", "#7DF9FF", "#B14CFF", "#FFFFFF", "#3A1B3F"))
    )

    /** Which look the saved colours are (0 = hers, -1 = colours of their own). */
    fun lookOf(saved: List<String>): Int {
        if (saved.all { it.isBlank() }) return 0
        for (i in 1 until looks.size) if (looks[i].colours!!.indices.all { s -> looks[i].colours!![s].equals(saved.getOrElse(s) { "" }, true) }) return i
        return -1
    }

    // ---- vibe = her existing reply length ----
    val vibes = listOf("Chill", "Balanced", "Chatty")
    val vibesAr = listOf("هادية", "متوازنة", "حچاية")
    val vibeNotes = listOf("Short, easy replies.", "A bit more to say.", "Long replies when there's more to tell.")
    val vibeNotesAr = listOf("ردود قصيرة وخفيفة.", "تحچي شوي أكثر.", "ردود طويلة إذا في شي تقوله.")
    fun vibeOf(replyLen: Int) = replyLen.coerceIn(0, 2)

    // ---- voice styles: speed and pitch presets for the phone voice ----
    class Style(val name: String, val nameAr: String, val speed: Int, val pitch: Int)
    val styles = listOf(Style("Usual", "عادي", 100, 100), Style("Bright", "ساطع", 106, 118), Style("Deep", "عميق", 96, 85))

    // ---- first job ----
    class Job(val label: String, val labelAr: String, val said: String)
    fun jobs(hour: Int): List<Job> = listOf(
        Job("Remind me to stretch", "ذكرني أتمدد", "Remind me to stretch in 20 minutes"),
        if (hour >= 21 || hour < 5) Job("Play something chill", "شغّل شي هادي", "Open YouTube and play some lo-fi") else Job("Put on some music", "شغّل موسيقى", "Open YouTube and play some lo-fi"),
        Job("How's my phone?", "شلون جوالي؟", "How is my phone doing? battery and storage")
    )

    fun job(typed: String?): String? {
        var t = (typed ?: "").trim()
        if (t.length > 500) t = t.take(500).trimEnd()
        return t.ifEmpty { null }
    }

    /** True for someone who has never set anything up: no first-run done, no brain chosen, no key, no model, and the news dialog never shown. */
    fun needed(done: Boolean, brainChosen: Boolean, seenNews: Int): Boolean = !done && !brainChosen && seenNews == 0
}
