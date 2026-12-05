package app.capri.mobile

/**
 * Ready-made effect settings, so her voice can sound like HER (an original Night City voice) with one press.
 * These are only effect sliders on top of whatever voice you picked; nothing imitates a real person.
 */
object VoicePreset {
    class Preset(val key: String, val en: String, val ar: String, val values: Map<String, Int>)

    val all = listOf(
        Preset("night", "Night City (her signature)", "نايت سيتي (صوتها المميز)", mapOf("ttsSpeed" to 104, "ttsPitch" to 108, "voiceLayers" to 30, "voiceRobot" to 12, "voiceGlitch" to 8)),
        Preset("soft", "Soft and close", "ناعم وقريب", mapOf("ttsSpeed" to 96, "ttsPitch" to 102, "voiceLayers" to 15, "voiceRobot" to 0, "voiceGlitch" to 0)),
        Preset("chaos", "Chaotic", "مجنونة", mapOf("ttsSpeed" to 112, "ttsPitch" to 116, "voiceLayers" to 45, "voiceRobot" to 25, "voiceGlitch" to 22)),
        Preset("clean", "Clean (no effects)", "نقي (بدون مؤثرات)", mapOf("ttsSpeed" to 100, "ttsPitch" to 100, "voiceLayers" to 0, "voiceRobot" to 0, "voiceGlitch" to 0))
    )

    val keys = setOf("ttsSpeed", "ttsPitch", "voiceLayers", "voiceRobot", "voiceGlitch")

    fun byKey(k: String): Preset? = all.firstOrNull { it.key == k }

    /** which preset the current slider values match exactly, or null when they were tuned by hand */
    fun matching(current: Map<String, Int>): Preset? = all.firstOrNull { p -> p.values.all { (k, v) -> current[k] == v } }
}
