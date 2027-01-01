package app.capri.mobile

// The reader's decisions, without Android: what a tap does, how a page sits on the screen, how far it can be dragged. Unit tested.
object ReaderKit {
    const val RTL = "rtl"          // Japanese manga
    const val LTR = "ltr"
    const val WEBTOON = "webtoon"  // one long scroll, for manhwa

    enum class Act { PREVIOUS, NEXT, MENU }

    /** Self-scrolling: whole pixels to move after [ms], the fraction carried to the next step. [level] is 1..10. */
    class Glide {
        private var owed = 0f
        fun step(level: Int, density: Float, ms: Long): Int {
            // a long pause (a busy phone) must not turn into a jump
            owed += level.coerceIn(1, 10) * 18f * density * ms.coerceIn(0, 60) / 1000f
            val whole = owed.toInt(); owed -= whole
            return whole
        }
    }

    /** Which page to download next while reading: the one on screen, a few ahead, then the one behind. -1 when those are all here. */
    fun nextToFetch(at: Int, count: Int, skip: (Int) -> Boolean): Int {
        for (i in (at..at + 4) + listOf(at - 1)) if (i in 0 until count && !skip(i)) return i
        return -1
    }

    fun mode(series: String, fallback: String): String = series.ifEmpty { fallback }.let { if (it == RTL || it == LTR || it == WEBTOON) it else WEBTOON }

    /** The sides turn the page, the middle shows the bars. In right-to-left books the left side goes forward. */
    fun tap(x: Float, width: Int, mode: String): Act {
        if (x > width * 0.33f && x < width * 0.67f) return Act.MENU
        val right = x >= width * 0.67f
        return if (right != (mode == RTL)) Act.NEXT else Act.PREVIOUS
    }

    /** Dragging the page to the left (dx < 0) in a left-to-right book is going forward; the other way round in manga. */
    fun swipe(dx: Float, mode: String): Act = if ((dx < 0) != (mode == RTL)) Act.NEXT else Act.PREVIOUS

    /** A normal page fits whole; a very tall one fits the width and is read by scrolling. */
    fun fit(pw: Int, ph: Int, vw: Int, vh: Int): Float {
        if (pw <= 0 || ph <= 0 || vw <= 0 || vh <= 0) return 1f
        val wide = vw.toFloat() / pw
        return if (ph * wide > vh * 1.5f) wide else minOf(wide, vh.toFloat() / ph)
    }

    /** Where the page's edge may be on one axis: centred when smaller than the screen, never leaving a gap when bigger. */
    fun clamp(offset: Float, size: Float, view: Int): Float = if (size <= view) (view - size) / 2f else offset.coerceIn(view - size, 0f)
}
