package app.capri.mobile

/** The Android side of [Characters]: seeding Johnny and making the choice stick. */
object CharacterSetup {
    /** Installs the built-in second character once (it can be removed like any other pack). */
    fun ensureBuiltIn(ctx: android.content.Context, prefs: Prefs) {
        if (!Characters.JOHNNY_READY || prefs.getB("johnnySeeded", false)) return
        try {
            val json = Companions.json("Johnny", listOf("Johnny", "Silverhand"), Characters.JOHNNY_GREETINGS, 0, 0.95)
            val text = Characters.JOHNNY_TEXT
            val p = Companions.parse(json, text.replace("{name}", "Johnny"))
            CompanionStore.save(ctx, p, json, text.replace("{name}", "Johnny"))
            prefs.putB("johnnySeeded", true)
        } catch (e: Throwable) { Swallow.note(e) }
    }

    fun store(p: Prefs) = object : Characters.Store {
        override fun get(key: String) = p.getS(key, "")
        override fun put(key: String, value: String) = p.putS(key, value)
    }

    /** The one place the choice changes, so the saved data always follows it. */
    fun wear(ctx: android.content.Context, p: Prefs, id: String) {
        val from = p.getS("companion", "")
        Characters.switchTo(store(p), from, id)
        if (id == Characters.JOHNNY_ID) PointsStore.event(ctx, "johnny")
        // her voice follows the character too: pitch, speed, effects and the chosen voices
        try {
            val live = object : Characters.Live {
                override fun read(k: String): String? = p.raw(k)?.toString()
                override fun write(k: String, v: String?) {
                    if (v == null) p.remove(k)
                    else if (k in Characters.VOICE_INTS) v.toIntOrNull()?.let { p.putI(k, it) } else p.putS(k, v)
                }
            }
            Characters.switchVoice(live, store(p), from, id, Characters.voiceDefaults(id, try { Kokoro.voices(ctx) } catch (e: Throwable) { emptyList() }))
            Characters.switchLook(live, store(p), from, id, Characters.lookDefaults(id))
        } catch (e: Throwable) { Swallow.note(e) }
        SpriteBank.clear()   // his own pictures (or hers again) replace the cached sheets
        CompanionStore.applyWake(ctx, p)
        // the running service re-reads this character's chat and pictures and lets it say hello
        if (CapriService.running) try { ctx.startForegroundService(android.content.Intent(ctx, CapriService::class.java).setAction(CapriService.ACT_CHARACTER)) } catch (e: Throwable) { Swallow.note(e) }
    }
}
