package app.capri.mobile

/** Android hands accessibility a black picture of windows marked secure (private tabs, banking apps). Pure Kotlin. */
object ScreenGuard {
    /** 99% of the sampled pixels darker than 8 and none brighter than 24 */
    fun isBlank(px: IntArray, w: Int, h: Int): Boolean {
        if (w <= 0 || h <= 0 || px.size < w * h) return false
        val n = w * h
        val step = (n / 4000).coerceAtLeast(1) or 1
        var seen = 0; var dark = 0; var i = 0
        while (i < n) {
            val c = px[i]
            val lum = (((c shr 16) and 255) * 3 + ((c shr 8) and 255) * 6 + (c and 255)) / 10
            if (lum >= 24) return false
            if (lum < 8) dark++
            seen++; i += step
        }
        return dark * 100 >= seen * 99
    }

    class Piece(val text: String, val l: Int, val t: Int, val r: Int, val b: Int)

    /** tidy what the window reports: no empty or repeated pieces, nothing off screen */
    fun clean(pieces: List<Piece>, screenW: Int, screenH: Int, max: Int = 60): List<Piece> = pieces.asSequence()
        .map { Piece(it.text.replace(Regex("\\s+"), " ").trim().take(400), it.l, it.t, it.r, it.b) }
        .filter { it.text.isNotEmpty() && inside(it, screenW, screenH) }
        .distinctBy { it.text + "@" + it.l + "," + it.t }
        .take(max).toList()

    fun inside(p: Piece, screenW: Int, screenH: Int) = p.r > p.l && p.b > p.t && p.l < screenW && p.t < screenH && p.r > 0 && p.b > 0

    fun note() = L.t("This window blocks pictures, so I can only read its text.", "هالشاشة تمنع التصوير، فأقدر أقرا نصها بس.")
}
