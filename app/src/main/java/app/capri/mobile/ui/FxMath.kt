package app.capri.mobile

/** The numbers behind the interface effects (glitch, typing, the readout line). Pure, so they are tested without Android. */
object FxMath {
    /** One frame of the glitch: [t] runs 0..1. Returns (sideways shift in dp, opacity). Strong at the start, calm by the end, exactly (0, 1) at 1. */
    fun glitch(t: Float): Pair<Float, Float> {
        if (t >= 1f) return 0f to 1f
        val k = 1f - t.coerceIn(0f, 1f)
        val step = (t * 18).toInt()
        val dx = (if (step % 2 == 0) 1f else -1f) * 7f * k * k
        val a = if (step % 3 == 1) 0.45f + 0.4f * t else 1f
        return dx to a
    }

    /** How many characters of a [len]-long line are shown [t] (0..1) of the way through typing it. */
    fun typed(len: Int, t: Float): Int = (len * t.coerceIn(0f, 1f)).toInt().coerceIn(0, len)

    /** How long typing a line takes: 22 ms a character, between 300 ms and 1.6 s. */
    fun typeMs(len: Int): Long = (len * 22L).coerceIn(300L, 1600L)

    /** The status line at the top of the home screen. [battery] < 0 = unknown. */
    fun readout(hour: Int, minute: Int, battery: Int, online: Boolean, awake: Boolean): String =
        "// NIGHT CITY  %02d:%02d  ·  BAT %s  ·  NET %s  ·  CAPRI %s".format(hour, minute, if (battery < 0) "--" else "$battery%", if (online) "OK" else "OFF", if (awake) "ONLINE" else "STANDBY")
}
