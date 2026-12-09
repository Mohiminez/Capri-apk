package app.capri.mobile

/** Visual glitch rules, after CapriCore's Appearance settings: power 0-100, a background interval of 10-120 s with variation, and a six-second cooldown so events never pile up. */
object GlitchMath {
    const val COOLDOWN_MS = 6_000L

    fun intervalSec(v: Int) = v.coerceIn(10, 120)

    /** Next background wait: the interval plus or minus up to 40% (rnd is 0..1). */
    fun nextMs(everySec: Int, rnd: Double): Long = (intervalSec(everySec) * 1000 * (0.6 + 0.8 * rnd.coerceIn(0.0, 1.0))).toLong()

    /** Ignored events are dropped, never queued: true only when enough time has passed since the last one. */
    fun allowed(now: Long, last: Long): Boolean = last == 0L || now - last >= COOLDOWN_MS

    /** 0..1 strength for the split and ghost offsets. */
    fun strength(power: Int): Float = power.coerceIn(0, 100) / 100f

    /** Whether an event of this kind may fire at all. */
    fun enabled(on: Boolean, power: Int, motionOk: Boolean, burst: Boolean, isBurst: Boolean) = on && power > 0 && motionOk && (burst || !isBurst)
}
