package app.capri.mobile

/** A new text size is on trial until "keep" is tapped. Pure. */
object SizeTrial {
    const val SECONDS = 10
    const val NONE = -99

    /** what to do when the screen opens: the size to go back to, or null to ask (or when nothing is on trial) */
    fun expired(prev: Int, startedAt: Long, now: Long): Int? =
        if (prev == NONE || now - startedAt in 0 until SECONDS * 1000L) null else prev

    fun secondsLeft(startedAt: Long, now: Long): Int = ((SECONDS * 1000L - (now - startedAt) + 999) / 1000).toInt().coerceIn(0, SECONDS)
}
