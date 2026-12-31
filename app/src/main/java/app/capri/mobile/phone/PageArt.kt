package app.capri.mobile

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.BitmapRegionDecoder
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.view.View
import java.io.File

// The long scroll's pictures. A manhwa page can be tens of thousands of pixels tall: shrinking it to fit in one bitmap made the words
// unreadable, and a bitmap past the screen chip's limit is not drawn at all. So a tall page is kept in pieces and drawn one under another.

/** The arithmetic, apart so it can be tested. */
object PageMath {
    const val SLICE = 2048
    /** How much to shrink: only for a page wider than any phone needs, or one too big for memory. */
    fun sample(width: Int, height: Int): Int {
        var s = 1
        while (width / s > 1600 || (width / s).toLong() * (height / s) > 30_000_000L) s *= 2
        return s
    }
    /** The rows of the file each piece takes, top and bottom. */
    fun slices(height: Int, sample: Int): List<Pair<Int, Int>> = (0 until height step SLICE * sample).map { it to minOf(it + SLICE * sample, height) }
}

class PageArt(val width: Int, val height: Int, val parts: List<Bitmap>) {
    val bytes get() = parts.sumOf { it.byteCount }

    companion object {
        fun load(f: File): PageArt? {
            val o = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(f.path, o)
            if (o.outWidth <= 0 || o.outHeight <= 0) return null
            val s = PageMath.sample(o.outWidth, o.outHeight)
            // half the memory per pixel; page art and lettering show no difference on a phone
            val how = BitmapFactory.Options().apply { inSampleSize = s; inPreferredConfig = Bitmap.Config.RGB_565 }
            val pieces = PageMath.slices(o.outHeight, s)
            if (pieces.size > 1) try {
                @Suppress("DEPRECATION")
                val region = BitmapRegionDecoder.newInstance(f.path, false)
                if (region != null) try {
                    val parts = pieces.map { (top, bottom) -> region.decodeRegion(Rect(0, top, o.outWidth, bottom), how) ?: throw IllegalStateException("piece") }
                    return PageArt(parts[0].width, parts.sumOf { it.height }, parts)
                } finally { region.recycle() }
            } catch (e: Exception) { Swallow.note(e) }
            val whole = BitmapFactory.decodeFile(f.path, how) ?: return null
            // a format that cannot be read by pieces is cut after reading
            val parts = if (whole.height <= PageMath.SLICE) listOf(whole)
                else PageMath.slices(whole.height, 1).map { (top, bottom) -> Bitmap.createBitmap(whole, 0, top, whole.width, bottom - top) }
            return PageArt(whole.width, whole.height, parts)
        }
    }
}

/** One page of the long scroll: as wide as the screen, as tall as the picture makes it. */
class PageView(ctx: Context) : View(ctx) {
    private var art: PageArt? = null
    private val paint = Paint(Paint.FILTER_BITMAP_FLAG)
    private val clip = Rect()
    private val into = RectF()
    val hasArt get() = art != null

    fun set(a: PageArt?) { if (a !== art) { art = a; requestLayout(); invalidate() } }

    override fun onMeasure(widthSpec: Int, heightSpec: Int) {
        val w = MeasureSpec.getSize(widthSpec)
        val a = art
        setMeasuredDimension(w, if (a == null) suggestedMinimumHeight else (w.toLong() * a.height / a.width).toInt())
    }

    override fun onDraw(canvas: Canvas) {
        val a = art ?: return
        val scale = width.toFloat() / a.width
        canvas.getClipBounds(clip)
        var y = 0
        for (p in a.parts) {
            val top = y * scale; y += p.height
            val bottom = y * scale
            if (bottom < clip.top || top > clip.bottom) continue
            // half a pixel of overlap: no hairline between pieces
            into.set(0f, top, width.toFloat(), bottom + 0.5f)
            canvas.drawBitmap(p, null, into, paint)
        }
    }
}
