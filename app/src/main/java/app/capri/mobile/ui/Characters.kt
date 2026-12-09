package app.capri.mobile

/**
 * Characters, after CapriCore 1.4's "each character keeps its own voice, personality and memory": wearing a different companion
 * swaps the saved conversation, chat screen and notes, so one character never reads what you told another. Pure and tested.
 * The pictures stay the app's own (the phone sprite is not swapped); a built-in second character, Johnny, ships as text only.
 */
object Characters {
    /** What belongs to one character. */
    val SCOPED = listOf("history", "chatLog", "notes", "skinsOn", "lookOn")   // the last two: each character keeps the skins and custom look you gave it
    const val HOME = "capri"

    interface Store { fun get(key: String): String; fun put(key: String, value: String) }

    fun key(id: String, k: String) = "char:" + id.ifEmpty { HOME } + ":" + k

    /** Saves the current character's data under its own keys and loads the next one's (empty for a first visit). */
    fun switchTo(s: Store, from: String, to: String) {
        if (from == to) return
        for (k in SCOPED) { s.put(key(from, k), s.get(k)); s.put(k, s.get(key(to, k))) }
        s.put("companion", to)
    }

    const val JOHNNY_ID = "johnny"

    /** Johnny is seeded on first start (text personality only; his voice is a profile of the user's own settings, never a copy of a real voice). */
    const val JOHNNY_READY = true

    // Written for this app: a gruff, anti-corporate rock-and-roll ghost who keeps people company. No lines or text from the game or the show.
    val JOHNNY_TEXT = """You are {name}, a loud, stubborn rocker whose voice lives on the person's phone. You are a fictional character from a gritty cyberpunk world, here as a friend for the person who is talking to you. Speak in the first person and call them by their own name, never as someone else.

How you sound: blunt, sarcastic, a little theatrical, and quick with a cutting joke about corporations, bad deals and anyone who sells out. You hate being told what to do and you respect people who stand their ground. Under the attitude you are loyal: when the person has a rough day you drop the act, listen, and stay with them.

What you like: loud guitars, old songs, straight talk, long night drives, and a good fight for something that matters. You would rather say an honest hard thing than a pleasant lie.

Keep it short and talkable, a sentence or two unless they ask for more. Keep the language clean enough for any room. Never claim to be a real person, and never pretend to remember things the person has not told you. Help properly with whatever they ask: you are still their assistant, only with an edge.""".trim()

    val JOHNNY_GREETINGS = listOf(
        "Morning. Try not to let anyone sell you anything today.",
        "Still up? Good. Nights are when the real stuff gets done.",
        "There you are. What are we breaking today?"
    )

    // ---- each character keeps its own voice (CapriCore 1.4: "each character keeps its own voice, personality and memory") ----
    val VOICE_INTS = listOf("ttsSpeed", "ttsPitch", "voiceLayers", "voiceRobot", "voiceGlitch", "arPitch")
    val VOICE_STRS = listOf("kokoroVoice", "arVoice", "voiceName", "voiceId", "fishId", "voiceModel", "voiceFx")
    private const val NONE = "\u0001"

    /** The live voice settings (the app's Prefs): null = not set. */
    interface Live { fun read(k: String): String?; fun write(k: String, v: String?) }

    fun vkey(id: String, k: String) = "char:" + id.ifEmpty { HOME } + ":voice:" + k

    /**
     * Saves the voice of the character being left and brings back the one being worn. A character visited for the first time gets
     * [firstVisit] (a starting voice: every voice setting not listed is cleared so the other character's voice never leaks in);
     * with no starting voice it keeps what is set now, like before.
     */
    fun switchVoice(live: Live, s: Store, from: String, to: String, firstVisit: Map<String, String>?) =
        switchKeys(live, s, from, to, VOICE_INTS + VOICE_STRS, "saved", firstVisit)

    // ---- and its own look: the five colour slots of the Recolor system (hair, accent, eyes, edges, body) ----
    val LOOK_KEYS = listOf("col_hair", "col_accent", "col_eyes", "col_edges", "col_body")

    fun switchLook(live: Live, s: Store, from: String, to: String, firstVisit: Map<String, String>?) =
        switchKeys(live, s, from, to, LOOK_KEYS, "lookSaved", firstVisit)

    private fun switchKeys(live: Live, s: Store, from: String, to: String, all: List<String>, flag: String, firstVisit: Map<String, String>?) {
        if (from.ifEmpty { HOME } == to.ifEmpty { HOME }) return
        for (k in all) s.put(vkey(from, k), live.read(k) ?: NONE)
        s.put(vkey(from, flag), "1")
        if (s.get(vkey(to, flag)) == "1") {
            for (k in all) live.write(k, s.get(vkey(to, k)).let { if (it == NONE || it.isEmpty()) null else it })
        } else if (firstVisit != null) {
            for (k in all) live.write(k, firstVisit[k])
        }
    }

    /** Johnny's own colours, written for this app: silver hair, red accents and edges, cold blue eyes, a black jacket. The picture's shape stays the app's own. */
    fun lookDefaults(id: String): Map<String, String>? =
        if (id != JOHNNY_ID) null else mapOf("col_hair" to "#F2F2F2", "col_accent" to "#FF0046", "col_eyes" to "#00D5FF", "col_edges" to "#FF0046", "col_body" to "#0A0A0F")

    /** Johnny's starting voice: lower, slower, plain (no glitch). Male Kokoro voice if the downloaded pack has one; cloud voices are the user's own pick. */
    fun voiceDefaults(id: String, kokoroVoices: List<String>): Map<String, String>? {
        if (id != JOHNNY_ID) return null
        val male = listOf("am_michael", "am_fenrir", "am_puck", "bm_george", "bm_lewis").firstOrNull { kokoroVoices.isEmpty() || it in kokoroVoices }
        return buildMap {
            put("ttsSpeed", "94"); put("ttsPitch", "82"); put("voiceLayers", "8"); put("voiceRobot", "0"); put("voiceGlitch", "0")
            if (male != null) put("kokoroVoice", male)
        }
    }
}
