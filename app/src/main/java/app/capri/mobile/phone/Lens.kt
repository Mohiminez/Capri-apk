package app.capri.mobile

/**
 * The rules of the on-phone translator ("Lens"): reading a game's picture with OCR, picking the right alphabet, deciding what is worth
 * translating and where to draw it. Pure and unit tested; the ML Kit calls are in OfflineTranslate and the drawing is in LensView.
 */
object Lens {
    class Block(val text: String, val l: Int, val t: Int, val r: Int, val b: Int) {
        val w get() = r - l
        val h get() = b - t
        fun scaled(k: Float) = Block(text, (l * k).toInt(), (t * k).toInt(), (r * k).toInt(), (b * k).toInt())
    }

    enum class Script { LATIN, KANA, HANGUL, HAN, CYRILLIC, ARABIC, OTHER }

    /** The writing system most of the letters belong to. Any kana makes it Japanese, any hangul Korean (Chinese characters are shared). */
    fun script(text: String): Script {
        var latin = 0; var kana = 0; var hangul = 0; var han = 0; var cyr = 0; var ar = 0; var other = 0
        for (c in text) {
            if (!c.isLetter()) continue
            val code = c.code
            when {
                c in 'A'..'Z' || c in 'a'..'z' || code in 0xC0..0x24F -> latin++
                code in 0x3040..0x30FF || code in 0x31F0..0x31FF -> kana++
                code in 0xAC00..0xD7AF || code in 0x1100..0x11FF || code in 0x3130..0x318F -> hangul++
                code in 0x4E00..0x9FFF || code in 0x3400..0x4DBF -> han++
                code in 0x0400..0x04FF -> cyr++
                code in 0x0600..0x06FF || code in 0x0750..0x077F || code in 0xFB50..0xFDFF || code in 0xFE70..0xFEFF -> ar++
                else -> other++
            }
        }
        if (kana > 0) return Script.KANA
        if (hangul > 0 && hangul >= han) return Script.HANGUL
        val best = maxOf(latin, han, cyr, ar, other)
        if (best == 0) return Script.OTHER
        return when (best) { latin -> Script.LATIN; han -> Script.HAN; cyr -> Script.CYRILLIC; ar -> Script.ARABIC; else -> Script.OTHER }
    }

    /** The language code that a script alone settles; null for Latin letters (many languages) and others. */
    fun tagFor(s: Script): String? = when (s) { Script.KANA -> "ja"; Script.HANGUL -> "ko"; Script.HAN -> "zh"; Script.CYRILLIC -> "ru"; Script.ARABIC -> "ar"; else -> null }

    private val tags = mapOf("arabic" to "ar", "english" to "en", "french" to "fr", "spanish" to "es", "german" to "de", "turkish" to "tr", "russian" to "ru",
        "japanese" to "ja", "korean" to "ko", "chinese" to "zh", "persian" to "fa", "hindi" to "hi", "italian" to "it", "portuguese" to "pt")

    /** ML Kit's code for one of our language names, or null when the on-phone translator does not have it (Kurdish) so the brain does it. */
    fun tag(name: String): String? = tags[name.trim().lowercase()]

    /** Which of the four ML Kit readers to try, best first: 0 Latin, 1 Japanese, 2 Korean, 3 Chinese. [source] is a language name or "" for automatic. */
    fun readers(source: String, last: Int): List<Int> {
        when (tag(source)) {
            null -> {}
            "ja" -> return listOf(1)
            "ko" -> return listOf(2)
            "zh" -> return listOf(3)
            else -> return listOf(0)
        }
        return (listOf(last.coerceIn(0, 3), 0, 1, 2, 3)).distinct()
    }

    /** Enough real letters to be worth going on with (a stray icon read as "O" is not). */
    fun enough(blocks: List<Block>): Boolean = blocks.sumOf { b -> b.text.count { it.isLetter() } } >= 6

    /** Reading order: top to bottom, and left to right inside a row (rows are blocks whose tops are within half a block height). */
    fun order(blocks: List<Block>): List<Block> {
        val sorted = blocks.sortedWith(compareBy({ it.t }, { it.l }))
        val rows = ArrayList<MutableList<Block>>()
        for (b in sorted) {
            val row = rows.lastOrNull()
            if (row != null && Math.abs(row[0].t - b.t) <= maxOf(8, row[0].h / 2)) row.add(b) else rows.add(mutableListOf(b))
        }
        return rows.flatMap { r -> r.sortedBy { it.l } }
    }

    /** True when [text] is already written in the target's own alphabet, so translating it would be pointless. Latin targets need the language detector. */
    fun alreadyTarget(text: String, targetTag: String): Boolean {
        val s = script(text)
        return tagFor(s) == targetTag || (targetTag == "zh" && s == Script.HAN) || (targetTag == "fa" && s == Script.ARABIC)
    }

    /** A bit of text worth translating: letters, not a number, a time, a score or a single short word on a button. */
    fun worth(text: String): Boolean {
        val t = text.trim()
        val letters = t.count { it.isLetter() }
        if (letters < 3) return false
        val cjk = script(t).let { it == Script.KANA || it == Script.HANGUL || it == Script.HAN }
        if (!cjk && t.split(Regex("\\s+")).size < 2 && t.length < 12) return false
        return true
    }

    /** The biggest text size in pixels, between [minPx] and [maxPx], at which [text] fits in a box [w] x [h] (a rough 0.55 em per character, 1.2 line height). */
    fun fitPx(text: String, w: Int, h: Int, minPx: Int, maxPx: Int): Int {
        if (w <= 0 || h <= 0) return minPx
        var s = maxPx
        while (s > minPx) {
            val perLine = maxOf(1, (w / (s * 0.55f)).toInt())
            var lines = 0
            for (para in text.split("\n")) lines += maxOf(1, (para.length + perLine - 1) / perLine)
            if (lines * s * 1.2f <= h) return s
            s -= 1
        }
        return minPx
    }

    /** The same screen again (nothing new to say): both lists hold the same lines. */
    fun same(a: List<String>, b: List<String>): Boolean = a.size == b.size && a.indices.all { a[it] == b[it] }

    /**
     * Joins the blocks of one dialogue box that the reader cut apart: a block directly under another (gap under 1.3 lines), mostly lined up with it
     * (left edges close, or the two overlap sideways), becomes one paragraph. One paragraph translates far better than three torn lines.
     */
    fun merge(blocks: List<Block>): List<Block> {
        val ordered = order(blocks)
        val out = ArrayList<Block>()
        for (b in ordered) {
            val prev = out.lastOrNull()
            if (prev != null) {
                val lineH = maxOf(1, minOf(prev.h, b.h))
                val gap = b.t - prev.b
                val overlap = minOf(prev.r, b.r) - maxOf(prev.l, b.l)
                val near = Math.abs(prev.l - b.l) <= lineH * 2 || overlap > minOf(prev.w, b.w) / 2
                val sameSize = b.h <= prev.h * 3 && prev.h <= b.h * 3
                if (gap in -lineH / 2..(lineH * 13 / 10) && near && sameSize && !endsHard(prev.text)) {
                    out[out.size - 1] = Block(prev.text + " " + b.text, minOf(prev.l, b.l), prev.t, maxOf(prev.r, b.r), maxOf(prev.b, b.b))
                    continue
                }
            }
            out.add(b)
        }
        return out
    }

    private fun endsHard(t: String) = t.trimEnd().let { it.endsWith(".") || it.endsWith("!") || it.endsWith("?") || it.endsWith("\u3002") || it.endsWith("\u061F") || it.endsWith("\uFF01") } && false

    /** The part of the screen to read, as l,t,r,b in pixels: 0 whole screen, 1 bottom half, 2 bottom third, 3 top half, 4 middle band. A smaller area reads faster and ignores the HUD. */
    fun area(idx: Int, w: Int, h: Int): IntArray = when (idx) {
        1 -> intArrayOf(0, h / 2, w, h)
        2 -> intArrayOf(0, h * 2 / 3, w, h)
        3 -> intArrayOf(0, 0, w, h / 2)
        4 -> intArrayOf(0, h / 4, w, h * 3 / 4)
        else -> intArrayOf(0, 0, w, h)
    }

    /** How long to wait before the next look: [baseSec], longer while the screen has not changed (saves battery), never over 4x. */
    fun nextDelayMs(baseSec: Int, unchanged: Int): Long = baseSec * 1000L * (1 + minOf(unchanged, 3))

    /** The languages the on-phone translator has (our list). */
    val supported: Set<String> = tags.values.toSet()

    /**
     * The language of a piece of text: the alphabet when it settles it; for Latin letters the detector's answer, but only for text long enough
     * for the detector to be right and only for a language the translator has; otherwise [fallback] (English). Short game lines like "Mira: hi" are
     * what the detector gets wrong most, so they are never guessed.
     */
    fun pickSource(text: String, detected: String?, fallback: String): String {
        tagFor(script(text))?.let { return it }
        if (detected != null && text.length >= 40 && detected in supported) return detected
        return fallback
    }
}

/** Makes machine-translated Arabic read properly: Arabic punctuation, no stray spaces, one space between words. */
object ArabicFix {
    fun isArabic(s: String): Boolean { val letters = s.count { it.isLetter() }; return letters > 0 && s.count { it.code in 0x0600..0x06FF || it.code in 0x0750..0x077F } * 2 >= letters }

    fun polish(raw: String): String {
        var s = raw.replace('\u00A0', ' ').replace(Regex("[ \\t]+"), " ").trim()
        if (!isArabic(s)) return s
        s = s.replace(Regex("(?<=[\\u0600-\\u06FF]) ?\\?"), "؟").replace(Regex("(?<=[\\u0600-\\u06FF\\d]) ?,"), "،").replace(Regex("(?<=[\\u0600-\\u06FF]) ?;"), "؛")
        s = s.replace(Regex(" +([،؟؛.!:])"), "$1").replace(Regex("([،؛])(?=\\S)(?![\\d])"), "$1 ").replace("..", ".").replace(Regex("ـ+"), "")
        s = s.replace(Regex(" {2,}"), " ").trim()
        return s
    }
}
