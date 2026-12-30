package app.capri.mobile

// The arithmetic around the two offline comic models (bubble detector, Japanese manga reader). Pure, unit tested.
object MangaVision {
    const val BUBBLE = 0
    const val TEXT_IN_BUBBLE = 1
    const val TEXT_FREE = 2

    class Found(val kind: Int, val score: Float, val l: Int, val t: Int, val r: Int, val b: Int) {
        val area get() = (r - l).toLong() * (b - t)
    }

    private fun overlap(a: Found, b: Found): Long =
        maxOf(0, minOf(a.r, b.r) - maxOf(a.l, b.l)).toLong() * maxOf(0, minOf(a.b, b.b) - maxOf(a.t, b.t))

    /** The detector's raw rows, cleaned: weak ones, tiny ones and second sightings of the same thing are dropped. */
    fun keep(labels: IntArray, boxes: List<FloatArray>, scores: FloatArray, w: Int, h: Int, least: Float = 0.35f): List<Found> {
        val all = ArrayList<Found>()
        for (i in scores.indices) {
            if (scores[i] < least || i >= labels.size || i >= boxes.size || labels[i] !in 0..2) continue
            val x = boxes[i]
            val l = x[0].toInt().coerceIn(0, w); val t = x[1].toInt().coerceIn(0, h); val r = x[2].toInt().coerceIn(0, w); val b = x[3].toInt().coerceIn(0, h)
            if (r - l >= 6 && b - t >= 6) all.add(Found(labels[i], scores[i], l, t, r, b))
        }
        val out = ArrayList<Found>()
        for (f in all.sortedByDescending { it.score })
            if (out.none { o -> (o.kind == BUBBLE) == (f.kind == BUBBLE) && overlap(o, f) * 10 > minOf(o.area, f.area) * 6 }) out.add(f)
        return out
    }

    /** The bubble that holds most of this text, if any. */
    fun bubbleOf(text: Found, all: List<Found>): Found? =
        all.filter { it.kind == BUBBLE && overlap(it, text) * 10 > text.area * 8 }.minByOrNull { it.area }

    /** Where words may go inside a bubble's box: its middle, clear of the round edge. */
    fun inside(b: Found): IntArray {
        val x = (b.r - b.l) * 14 / 100; val y = (b.b - b.t) * 14 / 100
        return intArrayOf(b.l + x, b.t + y, b.r - x, b.b - y)
    }

    fun best(logits: FloatArray): Int { var at = 0; for (i in logits.indices) if (logits[i] > logits[at]) at = i; return at }

    /** The reader's character list ids back into text: special marks dropped, word-piece joins removed, spaces out of Japanese. */
    fun decode(ids: List<Int>, vocab: List<String>): String =
        ids.filter { it > 4 && it < vocab.size }.joinToString("") { vocab[it].removePrefix("##") }.replace("\u2025", "\u2026").trim()

    /** A small model that loses its way repeats itself; stop it there. */
    fun looping(ids: List<Int>): Boolean {
        for (n in 1..4) if (ids.size >= n * 5) {
            val tail = ids.takeLast(n)
            if ((2..5).all { k -> ids.subList(ids.size - n * k, ids.size - n * (k - 1)) == tail }) return true
        }
        return false
    }
}
