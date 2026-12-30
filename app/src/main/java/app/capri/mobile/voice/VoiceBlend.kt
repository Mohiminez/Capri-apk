package app.capri.mobile

/**
 * Voices of their own, mixed from synthetic Kokoro voices (no real person is copied). The capri recipe is the mix the desktop
 * project calls "Her own" (row 53 of its voice table). Pure Kotlin.
 */
object VoiceBlend {
    class Recipe(val name: String, val speed: Float, val parts: List<Pair<String, Float>>)

    val recipes = listOf(
        Recipe("capri", 1.10f, listOf("af_heart" to 0.45f, "af_bella" to 0.35f, "af_nicole" to 0.20f)),
        Recipe("johnny", 0.95f, listOf("am_onyx" to 0.5f, "am_michael" to 0.3f, "bm_george" to 0.2f)))

    fun of(name: String): Recipe? = recipes.firstOrNull { it.name == name }

    /** what the picker shows: the blends this pack can make, then its stock voices */
    fun names(stock: List<String>): List<String> = recipes.filter { r -> r.parts.all { it.first in stock } }.map { it.name } + stock

    /** weighted sum of the parts' style vectors; null if any part is missing */
    fun mix(r: Recipe, style: (String) -> FloatArray?): FloatArray? {
        var out: FloatArray? = null
        for ((voice, weight) in r.parts) {
            val v = style(voice) ?: return null
            val o = out ?: FloatArray(v.size).also { out = it }
            if (o.size != v.size) return null
            for (k in v.indices) o[k] += v[k] * weight
        }
        return out
    }

    /** Night City words the dictionary does not have, in the voice model's own phoneme symbols. */
    val slang = mapOf("choom" to "ʧˈum", "chooms" to "ʧˈumz", "preem" to "pɹˈim", "corpo" to "kˈɔɹpO", "corpos" to "kˈɔɹpOz", "gonk" to "ɡˈɑŋk",
        "gonks" to "ɡˈɑŋks", "eddies" to "ˈɛdiz", "klepped" to "klˈɛpt", "flatlined" to "flˈætlˌInd", "arasaka" to "ˌæɹəsˈɑkə", "kyoko" to "kiˈOkO",
        "edgerunners" to "ˈɛʤɹˌʌnəɹz", "needa" to "nˈidə", "net's" to "nˈɛts")
}
