package app.capri.mobile

import java.io.File

/**
 * Her GIFs, ported from capri-desktop's GifShelf: GIFs you saved play in her speech bubble when she sends one ("send me a gif", "send the cat gif",
 * or a [[gif:name]] she picks herself). Names, limits and checks follow the desktop. Pure and file-based (no Context) so it is unit tested.
 */
object Gifs {
    const val MOST = 60                       // GIFs kept
    const val LONGEST = 40                    // characters in a name
    const val MOST_BYTES = 8L * 1024 * 1024
    const val REST_SECONDS = 45               // she holds off sending another one for this long
    private val reserved = Regex("^(?:con|prn|aux|nul|com[0-9]|lpt[0-9])$", RegexOption.IGNORE_CASE)
    private val anyOne = Regex("^(?:random|any|anything|any one|whatever|surprise me|you pick|your pick|عشوائي|اي واحد|أي واحد)$", RegexOption.IGNORE_CASE)

    fun clean(name: String?): String {
        val kept = StringBuilder()
        for (c in java.text.Normalizer.normalize(name ?: "", java.text.Normalizer.Form.NFC)) kept.append(if (c.isLetterOrDigit() || c == '-' || c == '_' || c == '\'') c else ' ')
        var s = kept.toString().replace(Regex("\\s+"), " ").trim(' ', '-', '_', '\'')
        if (s.length > LONGEST) s = s.substring(0, LONGEST).trimEnd(' ', '-', '_', '\'')
        if (s.isEmpty()) s = "gif"
        if (reserved.matches(s)) s += " gif"
        return s
    }

    /** Null when it is a usable GIF, otherwise what is wrong. */
    fun check(bytes: ByteArray, shown: String): String? {
        if (bytes.size.toLong() > MOST_BYTES) return "$shown is over 8 MB."
        val magic = if (bytes.size < 6) "" else String(bytes, 0, 6, Charsets.US_ASCII)
        if (magic != "GIF87a" && magic != "GIF89a") return "$shown isn't a GIF."
        if (bytes.size < 14) return "$shown isn't a GIF."
        return null
    }

    fun names(dir: File): List<String> =
        (dir.listFiles { f -> f.isFile && f.extension.equals("gif", true) } ?: emptyArray()).map { it.nameWithoutExtension }.sortedBy { it.lowercase() }

    fun pathOf(dir: File, name: String): File? = names(dir).firstOrNull { it.equals(name, true) }?.let { File(dir, "$it.gif") }

    fun unique(taken: List<String>, wanted: String): String {
        var tried = wanted; var n = 2
        while (taken.any { it.equals(tried, true) }) { val tail = " $n"; tried = wanted.take(minOf(wanted.length, LONGEST - tail.length)).trimEnd(' ', '-', '_', '\'') + tail; n++ }
        return tried
    }

    /** Saves it. Returns the saved name, or null with the reason in [why]. */
    class Saved(val name: String?, val why: String?)
    fun save(dir: File, shown: String, bytes: ByteArray): Saved {
        check(bytes, shown)?.let { return Saved(null, it) }
        dir.mkdirs()
        val have = names(dir)
        if (have.size >= MOST) return Saved(null, "That's $MOST GIFs, the most I keep. Remove one first.")
        val name = unique(have, clean(shown.substringBeforeLast('.')))
        File(dir, "$name.gif").writeBytes(bytes)
        return Saved(name, null)
    }

    fun remove(dir: File, name: String): Boolean = pathOf(dir, name)?.delete() ?: false

    /** Which one to send: the one asked for (exact, then a name that contains it), or any when it is "random" or blank. Null when none fits. */
    fun choose(names: List<String>, wanted: String, pick: (Int) -> Int): String? {
        if (names.isEmpty()) return null
        val w = wanted.trim()
        if (w.isEmpty() || anyOne.matches(w)) return names[pick(names.size).coerceIn(0, names.size - 1)]
        names.firstOrNull { it.equals(w, true) }?.let { return it }
        val hits = names.filter { it.contains(w, true) || w.contains(it, true) }
        return if (hits.isEmpty()) null else hits[pick(hits.size).coerceIn(0, hits.size - 1)]
    }

    private val enAsk = Regex("^(?:capri[, ]+)?(?:please )?(?:send|show|give|post|drop|throw|play)(?: me)? (?:a |an |the |one )?(?:random |any )?gif(?: (?:of|with|called|named) (.+?))?$|^(?:capri[, ]+)?(?:please )?(?:send|show|give|post|drop|play)(?: me)? (?:a |an |the |one )?(.+?) gif$|^(?:a )?gif please$")
    private val arAsk = Regex("^(?:ارسل|ارسلي|ابعث|ابعثي|وريني|ورّيني|عطني|سوي لي|شغل|شغلي)(?: لي| لنا)? (?:جيف|gif)(?: (.+))?$")

    /** "" = any GIF, a name = that one, null = not a GIF ask. */
    fun parse(raw: String): String? {
        val t = raw.trim().lowercase().replace(Regex("[?.!؟,،]"), "").replace(Regex("\\s+"), " ")
        if (t.isEmpty() || t.length > 80) return null
        enAsk.find(t)?.let { m -> return (m.groups[1]?.value ?: m.groups[2]?.value ?: "").trim().removePrefix("the ").trim() }
        arAsk.find(t)?.let { m -> return (m.groups[1]?.value ?: "").trim() }
        return null
    }

    fun promptLine(names: List<String>): String =
        if (names.isEmpty()) "" else "\nSaved GIFs you can send in your speech bubble: " + names.take(25).joinToString(", ") + ". Send one with [[gif:name]] (or [[gif:random]]) only when a reaction really suits it, rarely, and never twice in a row."

    fun hold(nowMs: Long, lastMs: Long) = nowMs - lastMs < REST_SECONDS * 1000L
}
