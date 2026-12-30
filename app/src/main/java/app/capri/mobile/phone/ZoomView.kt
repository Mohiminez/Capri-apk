package app.capri.mobile

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.view.GestureDetector
import android.view.MotionEvent
import android.view.ScaleGestureDetector
import android.view.View
import android.widget.OverScroller
import kotlin.math.abs

/** One page: pinch or double tap to zoom, drag to move, swipe past the edge to turn. */
class ZoomView(ctx: Context) : View(ctx) {
    var onTap: (Float) -> Unit = {}
    var onHold: () -> Unit = {}
    /** finger movement of a swipe that wants the next or previous page */
    var onSwipe: (Float) -> Unit = {}

    private var page: Bitmap? = null
    private var scale = 1f
    private var least = 1f
    private var x0 = 0f
    private var y0 = 0f
    private var zooming = false
    private var startedAtLeft = false
    private var startedAtRight = false
    private val paint = Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG)
    private val scroller = OverScroller(ctx)

    /** [keep] leaves the zoom as it is, for swapping a page with its translation. */
    fun set(b: Bitmap?, keep: Boolean = false) {
        val same = keep && b != null && page?.width == b.width && page?.height == b.height
        page = b
        if (!same) reset()
        invalidate()
    }

    private fun reset() {
        val p = page ?: return
        scroller.forceFinished(true)
        least = ReaderKit.fit(p.width, p.height, width, height); scale = least
        x0 = ReaderKit.clamp(0f, p.width * scale, width)
        y0 = if (p.height * scale <= height) (height - p.height * scale) / 2f else 0f
    }

    override fun onSizeChanged(w: Int, h: Int, ow: Int, oh: Int) { reset() }

    private fun settle() {
        val p = page ?: return
        x0 = ReaderKit.clamp(x0, p.width * scale, width); y0 = ReaderKit.clamp(y0, p.height * scale, height)
        invalidate()
    }

    private fun zoom(to: Float, fx: Float, fy: Float) {
        val next = to.coerceIn(least, least * 4f)
        x0 = fx - (fx - x0) * next / scale; y0 = fy - (fy - y0) * next / scale
        scale = next; settle()
    }

    private val pinch = ScaleGestureDetector(ctx, object : ScaleGestureDetector.SimpleOnScaleGestureListener() {
        override fun onScaleBegin(d: ScaleGestureDetector): Boolean { zooming = true; return true }
        override fun onScale(d: ScaleGestureDetector): Boolean { zoom(scale * d.scaleFactor, d.focusX, d.focusY); return true }
    })

    private val gestures = GestureDetector(ctx, object : GestureDetector.SimpleOnGestureListener() {
        override fun onDown(e: MotionEvent): Boolean {
            scroller.forceFinished(true)
            val w = (page?.width ?: 0) * scale
            startedAtLeft = x0 >= -1f; startedAtRight = x0 + w <= width + 1f
            return true
        }
        override fun onSingleTapConfirmed(e: MotionEvent): Boolean { onTap(e.x); return true }
        override fun onDoubleTap(e: MotionEvent): Boolean { zoom(if (scale > least * 1.2f) least else least * 2.2f, e.x, e.y); return true }
        override fun onLongPress(e: MotionEvent) { if (!zooming) onHold() }
        override fun onScroll(a: MotionEvent?, b: MotionEvent, dx: Float, dy: Float): Boolean { if (!pinch.isInProgress) { x0 -= dx; y0 -= dy; settle() }; return true }
        override fun onFling(a: MotionEvent?, b: MotionEvent, vx: Float, vy: Float): Boolean {
            val p = page ?: return false
            val moved = if (a == null) 0f else b.x - a.x
            if (!zooming && abs(vx) > abs(vy) && abs(moved) > width / 8 && ((moved > 0 && startedAtLeft) || (moved < 0 && startedAtRight))) { onSwipe(moved); return true }
            val w = p.width * scale; val h = p.height * scale
            scroller.fling(x0.toInt(), y0.toInt(), vx.toInt(), vy.toInt(), minOf(0, (width - w).toInt()), maxOf(0, 0), minOf(0, (height - h).toInt()), 0)
            postInvalidateOnAnimation()
            return true
        }
    })

    override fun onTouchEvent(e: MotionEvent): Boolean {
        if (e.actionMasked == MotionEvent.ACTION_DOWN) zooming = false
        pinch.onTouchEvent(e)
        gestures.onTouchEvent(e)
        return true
    }

    override fun computeScroll() {
        if (scroller.computeScrollOffset()) { x0 = scroller.currX.toFloat(); y0 = scroller.currY.toFloat(); settle(); postInvalidateOnAnimation() }
    }

    override fun onDraw(c: Canvas) {
        val p = page ?: return
        if (p.isRecycled) return
        c.save(); c.translate(x0, y0); c.scale(scale, scale); c.drawBitmap(p, 0f, 0f, paint); c.restore()
    }
}
