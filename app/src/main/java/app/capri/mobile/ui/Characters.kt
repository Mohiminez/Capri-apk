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

    /** Parked: Johnny is shown as a teaser only until everything else is settled. Flip to true to seed him again. */
    const val JOHNNY_READY = false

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
}
