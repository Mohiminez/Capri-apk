package app.capri.mobile

/** The pure arithmetic behind UiKit, kept apart so it can be tested without Android. */
object UiMath {
    const val LIGHT = 2

    /** Pure: may things move? Motion setting 0 = auto (follow the phone), 1 = full, 2 = light, 3 = off. */
    fun motion(mode: Int, phoneAnimates: Boolean, calm: Boolean): Boolean = when (mode) { 1 -> !calm; 3 -> false; else -> phoneAnimates && !calm }

    /** Pure: how much empty space to leave on each side so content never stretches wider than [maxDp] (tablets, foldables, landscape). */
    fun sideInset(widthPx: Int, density: Float, maxDp: Int = 680): Int {
        val maxPx = (maxDp * density).toInt()
        return if (widthPx > maxPx + (40 * density).toInt()) (widthPx - maxPx) / 2 else 0
    }

    /** Pure: how long a message should stay on screen. About 60 ms a character, between 2.2 and 7 seconds. */
    fun snackMs(text: String): Long = (1600L + text.length * 60L).coerceIn(2200L, 7000L)

    /** Pure: the text-size choice (pref "uiScale": 0 = as the system says, 1 = large, 2 = extra large, -1 = small) as a multiplier on the system font scale. */
    fun fontFactor(level: Int): Float = when (level) { 1 -> 1.15f; 2 -> 1.3f; -1 -> 0.9f; else -> 1f }

    /** The name of the next text size when the button is tapped: system > large > extra large > small > system. */
    fun nextScale(level: Int): Int = when (level) { 0 -> 1; 1 -> 2; 2 -> -1; else -> 0 }

}
