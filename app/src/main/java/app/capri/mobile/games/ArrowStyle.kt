package app.capri.mobile

/**
 * How the best-move arrow looks on the board (CapriCore lets you shape its route, line pattern, head and colour). The geometry is pure
 * and tested; BoardOverlay only draws what this gives it.
 */
object ArrowStyle {
    class Pt(val x: Float, val y: Float)

    val routes = listOf("Straight", "Curve", "Elbow", "Wave")
    val patterns = listOf("Solid", "Dashed", "Dotted")
    val heads = listOf("Triangle", "Chevron", "Diamond", "Circle")
    const val STRAIGHT = 0; const val CURVE = 1; const val ELBOW = 2; const val WAVE = 3
    const val SOLID = 0; const val DASHED = 1; const val DOTTED = 2
    const val TRIANGLE = 0; const val CHEVRON = 1; const val DIAMOND = 2; const val CIRCLE = 3

    /** The line from start to end as a list of points (the head is added by [head]). */
    fun shaft(x1: Float, y1: Float, x2: Float, y2: Float, route: Int, bend: Float = 0.22f): List<Pt> {
        val dx = x2 - x1; val dy = y2 - y1
        val len = Math.hypot(dx.toDouble(), dy.toDouble()).toFloat()
        if (len < 1f) return listOf(Pt(x1, y1), Pt(x2, y2))
        val nx = -dy / len; val ny = dx / len      // a sideways direction
        return when (route) {
            CURVE -> { val cx = (x1 + x2) / 2 + nx * len * bend; val cy = (y1 + y2) / 2 + ny * len * bend
                (0..20).map { i -> val t = i / 20f; val a = (1 - t) * (1 - t); val b = 2 * (1 - t) * t; val c = t * t; Pt(a * x1 + b * cx + c * x2, a * y1 + b * cy + c * y2) } }
            ELBOW -> if (Math.abs(dx) >= Math.abs(dy)) listOf(Pt(x1, y1), Pt(x2, y1), Pt(x2, y2)) else listOf(Pt(x1, y1), Pt(x1, y2), Pt(x2, y2))
            WAVE -> (0..30).map { i -> val t = i / 30f; val off = Math.sin(t * Math.PI * 4).toFloat() * len * 0.05f * Math.sin(t * Math.PI).toFloat()
                Pt(x1 + dx * t + nx * off, y1 + dy * t + ny * off) }
            else -> listOf(Pt(x1, y1), Pt(x2, y2))
        }
    }

    /** Direction (unit) the arrow arrives with at its tip, from the last bit of the line. */
    fun endDir(s: List<Pt>): Pt {
        val b = s.last(); var a = s[maxOf(0, s.size - 2)]
        var i = s.size - 2
        while (i >= 0 && Math.hypot((b.x - s[i].x).toDouble(), (b.y - s[i].y).toDouble()) < 3.0) i--
        if (i >= 0) a = s[i]
        val l = Math.hypot((b.x - a.x).toDouble(), (b.y - a.y).toDouble()).toFloat()
        return if (l < 1e-3f) Pt(1f, 0f) else Pt((b.x - a.x) / l, (b.y - a.y) / l)
    }

    /** Dash lengths for the paint (null = solid). Relative to the line width so thick lines get bigger dashes. */
    fun dash(pattern: Int, w: Float): FloatArray? = when (pattern) { DASHED -> floatArrayOf(w * 2.4f, w * 1.6f); DOTTED -> floatArrayOf(w * 0.05f, w * 1.9f); else -> null }

    /** The corners of the head, tip first; empty for the circle (drawn as a circle by the caller). */
    fun head(kind: Int, tip: Pt, dir: Pt, size: Float): List<Pt> {
        val px = -dir.y; val py = dir.x
        val bx = tip.x - dir.x * size; val by = tip.y - dir.y * size
        return when (kind) {
            CHEVRON -> listOf(tip, Pt(bx + px * size * 0.7f, by + py * size * 0.7f), Pt(tip.x - dir.x * size * 0.55f, tip.y - dir.y * size * 0.55f), Pt(bx - px * size * 0.7f, by - py * size * 0.7f))
            DIAMOND -> { val mx = tip.x - dir.x * size * 0.5f; val my = tip.y - dir.y * size * 0.5f
                listOf(tip, Pt(mx + px * size * 0.45f, my + py * size * 0.45f), Pt(bx, by), Pt(mx - px * size * 0.45f, my - py * size * 0.45f)) }
            CIRCLE -> emptyList()
            else -> listOf(tip, Pt(bx + px * size * 0.62f, by + py * size * 0.62f), Pt(bx - px * size * 0.62f, by - py * size * 0.62f))
        }
    }

    /** Where the line must stop so it does not poke through the head. */
    fun lineEnd(tip: Pt, dir: Pt, size: Float, kind: Int): Pt { val k = if (kind == CIRCLE) 0.3f else if (kind == CHEVRON) 0.5f else 0.85f; return Pt(tip.x - dir.x * size * k, tip.y - dir.y * size * k) }

    fun thickness(cell: Float, density: Float, percent: Int): Float = maxOf(6f * density, cell * 0.16f) * (percent.coerceIn(50, 200) / 100f)

    fun parseColor(hex: String, fallback: Int): Int = try { if (hex.isBlank()) fallback else android_free_parse(hex) } catch (e: Exception) { fallback }
    private fun android_free_parse(h: String): Int {
        val s = h.trim().removePrefix("#")
        require(s.length == 6 || s.length == 8)
        val v = s.toLong(16).toInt()
        return if (s.length == 6) v or (0xFF shl 24) else v
    }

    val colours = listOf("Default" to "", "Cyan" to "#00E5FF", "Mint" to "#3DFFC0", "Green" to "#00E86E", "Yellow" to "#FFD60A", "Orange" to "#FF7A1A", "Red" to "#FF3C68", "Pink" to "#FF5FB8", "Violet" to "#8A5CFF", "White" to "#F2F2F2")
}
