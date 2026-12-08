package app.capri.mobile

/**
 * Accent themes in the style of CapriCore's interface themes (Capri, Blackwall, Amethyst, Overdrive, Cyberpunk 2077 and a custom one):
 * the app keeps its Night City colour layout, and this re-colours it. Colours near the accent (cyan) take the theme's accent hue,
 * colours near the glitch colour (red) take its glitch hue; greys and everything else stay. Pure maths, no Android classes.
 */
object ThemeMath {
    class Preset(val id: String, val en: String, val ar: String, val hue: Int, val sat: Int, val glitch: Int)

    val presets = listOf(
        Preset("capri", "Capri", "كابري", 174, 84, 344),
        Preset("blackwall", "Blackwall", "بلاك وول", 346, 91, 284),
        Preset("amethyst", "Amethyst", "أمثيست", 264, 79, 190),
        Preset("overdrive", "Overdrive", "أوفردرايف", 46, 95, 338),
        Preset("cyberpunk-2077", "Cyberpunk 2077", "سايبربانك 2077", 355, 94, 351)
    )
    const val CUSTOM = 5   // the index after the presets

    fun hsl(c: Int): FloatArray {
        val r = (c shr 16 and 255) / 255f; val g = (c shr 8 and 255) / 255f; val b = (c and 255) / 255f
        val mx = maxOf(r, g, b); val mn = minOf(r, g, b); val l = (mx + mn) / 2f; val d = mx - mn
        if (d < 1e-6f) return floatArrayOf(0f, 0f, l)
        val s = d / (1f - Math.abs(2f * l - 1f))
        val h = when (mx) { r -> ((g - b) / d + (if (g < b) 6f else 0f)); g -> (b - r) / d + 2f; else -> (r - g) / d + 4f } * 60f
        return floatArrayOf(h, s.coerceIn(0f, 1f), l)
    }

    fun rgb(h: Float, s: Float, l: Float): Int {
        val c = (1f - Math.abs(2f * l - 1f)) * s
        val hh = ((h % 360f) + 360f) % 360f / 60f
        val x = c * (1f - Math.abs(hh % 2f - 1f))
        val (r1, g1, b1) = when (hh.toInt()) { 0 -> Triple(c, x, 0f); 1 -> Triple(x, c, 0f); 2 -> Triple(0f, c, x); 3 -> Triple(0f, x, c); 4 -> Triple(x, 0f, c); else -> Triple(c, 0f, x) }
        val m = l - c / 2f
        fun p(v: Float) = Math.round(((v + m).coerceIn(0f, 1f)) * 255f)
        return (0xFF shl 24) or (p(r1) shl 16) or (p(g1) shl 8) or p(b1)
    }

    private fun near(h: Float, center: Float, width: Float): Boolean {
        var d = Math.abs(h - center) % 360f; if (d > 180f) d = 360f - d
        return d <= width
    }

    /** One colour: accent-hued ones (cyan 130..230) take [accent], glitch-hued ones (red/pink around 350) take [glitch]. */
    fun recolor(c: Int, accent: Int, accentSat: Int, glitch: Int): Int {
        val a = hsl(c)
        if (a[1] < 0.22f) return c                       // greys and near-greys stay
        val sat = (accentSat / 84f)                       // the Capri preset is the reference
        return when {
            near(a[0], 185f, 55f) -> rgb(accent + (a[0] - 185f) * 0.15f, (a[1] * sat).coerceIn(0f, 1f), a[2])
            near(a[0], 350f, 40f) -> rgb(glitch + (if (a[0] > 180f) a[0] - 360f else a[0]) * 0.15f - 0f, a[1], a[2])
            else -> c
        }
    }

    fun recolorAll(base: IntArray, accent: Int, accentSat: Int, glitch: Int): IntArray =
        IntArray(base.size) { recolor(base[it], accent, accentSat, glitch) }

    fun clampHue(h: Int) = ((h % 360) + 360) % 360
    fun clampSat(s: Int) = s.coerceIn(35, 100)

    /** The preset index of an id, or -1. */
    fun indexOf(id: String) = presets.indexOfFirst { it.id == id }
}
