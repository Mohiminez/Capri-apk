package app.capri.mobile

// Desktop-style roaming schedule (CapriCore 1.3: "time between moves", 30 s to 30 min, pauses vary by up to 20%).
object Roam {
    val STEPS = intArrayOf(0, 30, 60, 120, 300, 600, 900, 1800)

    fun seconds(index: Int): Int = STEPS[index.coerceIn(0, STEPS.size - 1)]

    fun label(sec: Int, ar: Boolean): String = when {
        sec <= 0 -> if (ar) "الطريقة القديمة (عشوائي سريع)" else "Classic (quick random)"
        sec < 60 -> if (ar) "كل $sec ثانية" else "Every $sec seconds"
        sec == 60 -> if (ar) "كل دقيقة" else "Every minute"
        else -> if (ar) "كل ${sec / 60} دقيقة" else "Every ${sec / 60} minutes"
    }

    /** The wait before the next move: the chosen interval, plus or minus up to 20% (rnd is 0..1). */
    fun delayMs(sec: Int, rnd: Double): Long {
        val s = sec.coerceIn(30, 1800)
        val f = 0.8 + 0.4 * rnd.coerceIn(0.0, 1.0)
        return (s * 1000 * f).toLong()
    }

    /** How long she stays gone when she teleports (the slider is in 100 ms steps). */
    fun goneMs(setting: Int): Long = setting.coerceIn(0, 30) * 100L

    /** Afterimages for the Sandevistan look: how many ghosts and how long they last. */
    fun ghosts(look: Int): Int = if (look == 2) 5 else 0
}
