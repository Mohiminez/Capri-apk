package app.capri.mobile

/**
 * Removes the original lettering from a page so the translation can sit where it was. Works on plain ARGB pixel arrays (tested off the phone).
 * Inside a speech bubble (an even background) the text box is painted with the bubble's own colour; over artwork only the letter pixels are
 * filled in from their surroundings, ring by ring.
 */
object Cleaner {
    class Result(val bg: Int, val flat: Boolean, val area: IntArray)   // area = l,t,r,b where the translation may be written

    private fun r(c: Int) = c shr 16 and 255
    private fun g(c: Int) = c shr 8 and 255
    private fun b(c: Int) = c and 255
    fun dist(a: Int, c: Int) = Math.abs(r(a) - r(c)) + Math.abs(g(a) - g(c)) + Math.abs(b(a) - b(c))
    fun light(c: Int) = (r(c) * 299 + g(c) * 587 + b(c) * 114) / 1000

    private fun median(list: IntArray, n: Int): Int {
        fun mid(f: (Int) -> Int): Int { val h = IntArray(256); for (i in 0 until n) h[f(list[i])]++; var seen = 0; for (v in 0..255) { seen += h[v]; if (seen * 2 >= n) return v }; return 255 }
        return (0xFF shl 24) or (mid(::r) shl 16) or (mid(::g) shl 8) or mid(::b)
    }

    /** The colour just outside the box and how much of that ring agrees with it. */
    private fun ring(px: IntArray, w: Int, h: Int, l: Int, t: Int, rr: Int, bb: Int): Pair<Int, Float> {
        val x0 = maxOf(0, l - 3); val x1 = minOf(w - 1, rr + 2); val y0 = maxOf(0, t - 3); val y1 = minOf(h - 1, bb + 2)
        val list = IntArray(2 * ((x1 - x0 + 1) + (y1 - y0 + 1))); var n = 0
        for (x in x0..x1) { list[n++] = px[y0 * w + x]; list[n++] = px[y1 * w + x] }
        for (y in y0..y1) { list[n++] = px[y * w + x0]; list[n++] = px[y * w + x1] }
        val m = median(list, n)
        var near = 0; for (i in 0 until n) if (dist(list[i], m) < 45) near++
        return m to near / n.toFloat()
    }

    fun clean(px: IntArray, w: Int, h: Int, left: Int, top: Int, right: Int, bottom: Int): Result {
        val pad = maxOf(2, minOf(right - left, bottom - top) / 14)
        val l = (left - pad).coerceIn(0, w - 1); val t = (top - pad).coerceIn(0, h - 1)
        val rr = (right + pad).coerceIn(l + 1, w); val bb = (bottom + pad).coerceIn(t + 1, h)
        val (bg, share) = ring(px, w, h, l, t, rr, bb)
        val flat = share >= 0.82f
        if (flat) for (y in t until bb) java.util.Arrays.fill(px, y * w + l, y * w + rr, bg)
        else inpaint(px, w, h, l, t, rr, bb, bg)
        val area = if (flat) interior(px, w, h, l, t, rr, bb, bg) else intArrayOf(l, t, rr, bb)
        return Result(bg, flat, area)
    }

    // Over art: the pixels unlike the surroundings are the letters (and their outline). They are filled from their neighbours, outside in.
    private fun inpaint(px: IntArray, w: Int, h: Int, l: Int, t: Int, rr: Int, bb: Int, bg: Int) {
        val bw = rr - l; val bh = bb - t
        val inkish = BooleanArray(bw * bh)
        // letters are either much lighter or much darker than the art around them
        val base = light(bg)
        for (y in 0 until bh) for (x in 0 until bw) { val c = px[(y + t) * w + x + l]; val v = light(c); inkish[y * bw + x] = dist(c, bg) > 110 && (v > 200 || v < 55 || Math.abs(v - base) > 90 || dist(c, bg) > 220) }   // the last one: coloured lettering
        val mask = BooleanArray(bw * bh)
        val grow = 2
        for (y in 0 until bh) for (x in 0 until bw) if (inkish[y * bw + x])
            for (dy in -grow..grow) for (dx in -grow..grow) { val xx = x + dx; val yy = y + dy; if (xx in 0 until bw && yy in 0 until bh) mask[yy * bw + xx] = true }
        var todo = ArrayList<Int>(); for (i in mask.indices) if (mask[i]) todo.add(i)
        var guard = 0
        while (todo.isNotEmpty() && guard++ < 400) {
            val later = ArrayList<Int>(); val done = ArrayList<Int>()
            val values = ArrayList<Int>()
            for (i in todo) {
                val x = i % bw + l; val y = i / bw + t
                var sr = 0; var sg = 0; var sb = 0; var n = 0
                for (dy in -1..1) for (dx in -1..1) {
                    val xx = x + dx; val yy = y + dy
                    if (xx < 0 || yy < 0 || xx >= w || yy >= h) continue
                    val inBox = xx >= l && xx < rr && yy >= t && yy < bb
                    if (inBox && mask[(yy - t) * bw + (xx - l)]) continue
                    val c = px[yy * w + xx]; sr += r(c); sg += g(c); sb += b(c); n++
                }
                if (n == 0) later.add(i) else { done.add(i); values.add((0xFF shl 24) or (sr / n shl 16) or (sg / n shl 8) or (sb / n)) }
            }
            if (done.isEmpty()) break
            for (k in done.indices) { val i = done[k]; px[(i / bw + t) * w + i % bw + l] = values[k]; mask[i] = false }
            todo = later
        }
    }

    /**
     * Where the translation may be written: the largest rectangle of the bubble's own colour around the old text. Every pixel of it is checked,
     * so it cannot cross the bubble's outline. Translations are wider than tall Japanese columns, so shorter and wider shapes are tried too.
     * In an open area (nothing encloses the text) only a little extra room is taken.
     */
    private fun interior(px: IntArray, w: Int, h: Int, l: Int, t: Int, rr: Int, bb: Int, bg: Int): IntArray {
        val bw = rr - l; val bh = bb - t
        val maxX = maxOf(bw, bh); val maxY = maxOf(bh, bw / 2)
        fun column(x: Int, y0: Int, y1: Int): Boolean { var bad = 0; for (y in y0 until y1) if (dist(px[y * w + x], bg) >= 45) bad++; return bad * 50 <= (y1 - y0) }
        fun row(y: Int, x0: Int, x1: Int): Boolean { var bad = 0; for (x in x0 until x1) if (dist(px[y * w + x], bg) >= 45) bad++; return bad * 50 <= (x1 - x0) }
        var best = intArrayOf(l, t, rr, bb)
        var bestScore = -1L
        var open = false
        for (share in intArrayOf(100, 75, 55)) {
            val high = maxOf(1, bh * share / 100)
            var a = l; var c = rr
            var u = t + (bh - high) / 2; var d = u + high
            while (true) {
                var grew = false
                // twice sideways for each step up or down: words need width
                repeat(2) {
                    if (a > 0 && l - a < maxX && column(a - 1, u, d)) { a--; grew = true }
                    if (c < w && c - rr < maxX && column(c, u, d)) { c++; grew = true }
                }
                if (u > 0 && t - u < maxY && row(u - 1, a, c)) { u--; grew = true }
                if (d < h && d - bb < maxY && row(d, a, c)) { d++; grew = true }
                if (!grew) break
            }
            if (share == 100) open = l - a >= maxX || c - rr >= maxX || t - u >= maxY || d - bb >= maxY
            val score = minOf(c - a, (d - u) * 5 / 2).toLong() * (d - u)
            if (score > bestScore) { bestScore = score; best = intArrayOf(a, u, c, d) }
        }
        if (open) return intArrayOf(l - minOf(l, bw / 5), t - minOf(t, bh / 5), rr + minOf(w - rr, bw / 5), bb + minOf(h - bb, bh / 5))
        // a little air between the words and the outline
        val mx = (best[2] - best[0]) / 20; val my = (best[3] - best[1]) / 20
        return intArrayOf(best[0] + mx, best[1] + my, best[2] - mx, best[3] - my)
    }
}
