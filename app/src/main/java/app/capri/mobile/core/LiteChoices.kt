package app.capri.mobile

/** Lite mode: what each choice means in settings. Pure; the screen stages a choice and APPLY writes it. */
data class LiteChoices(
    val lowPower: Boolean = false, val stillArt: Boolean = false, val noBrain: Boolean = false,
    val voice: Boolean = true, val watch: Boolean = false, val walk: Int = 1, val offlineOnly: Boolean = false
) {
    /** pref name to value. [provider] and [liteProvider] are the current and the remembered online provider. */
    fun writes(wasMotion: Int, wasOffline: Boolean, provider: Int, liteProvider: Int, local: Int): Map<String, Any> {
        val m = LinkedHashMap<String, Any>()
        m["lowPower"] = lowPower
        // only move the motion setting when this choice changes it: AUTO and LIGHT stay as they were
        if (stillArt) m["motionMode"] = 3 else if (wasMotion == 3) m["motionMode"] = 0
        if (stillArt) m["j3dFloat"] = false else if (wasMotion == 3) m["j3dFloat"] = true
        m["noAI"] = noBrain
        m["voice"] = voice
        m["vision"] = watch
        m["wanderPace"] = walk.coerceIn(0, 3)
        m["liteOffline"] = offlineOnly
        if (offlineOnly && provider != local) { m["liteProvider"] = provider; m["provider"] = local }
        else if (!offlineOnly && wasOffline && provider == local && liteProvider >= 0) { m["provider"] = liteProvider; m["liteProvider"] = -1 }
        return m
    }

    companion object {
        val LITE = LiteChoices(lowPower = true, stillArt = true, voice = false, watch = false, walk = 0)
        val FULL = LiteChoices(walk = 2, watch = true)
    }
}
