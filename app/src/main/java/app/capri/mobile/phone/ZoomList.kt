package app.capri.mobile

import android.content.Context
import android.graphics.Canvas
import android.graphics.Matrix
import android.view.GestureDetector
import android.view.MotionEvent
import android.view.ScaleGestureDetector
import android.widget.ListView

// The long scroll, with zoom: pinch or double-tap to come closer, drag sideways to look around, and keep scrolling as usual.
class ZoomList(context: Context) : ListView(context) {
    private var zoom = 1f
    private var shift = 0f                 // how far the zoomed picture is moved sideways; never positive
    private var lastX = 0f
    private var owedScroll = 0f
    private var pinching = false

    private val pinch = ScaleGestureDetector(context, object : ScaleGestureDetector.SimpleOnScaleGestureListener() {
        override fun onScale(d: ScaleGestureDetector): Boolean { zoomTo(zoom * d.scaleFactor, d.focusX, d.focusY); return true }
    })
    private val taps = GestureDetector(context, object : GestureDetector.SimpleOnGestureListener() {
        override fun onDoubleTap(e: MotionEvent): Boolean { zoomTo(if (zoom > 1.05f) 1f else 2f, e.x, e.y); return true }
    })

    fun reset() { if (zoom != 1f || shift != 0f) zoomTo(1f, 0f, 0f) }

    private fun zoomTo(wanted: Float, x: Float, y: Float) {
        val old = zoom
        val now = ZoomMath.scale(wanted)
        if (now == old) return
        shift = ZoomMath.shift(shift, old, now, x, width.toFloat())
        zoom = now
        // the list is drawn from its top, so room is left below to bring the last page up into view
        setPadding(0, 0, 0, (height - height / now).toInt())
        clipToPadding = false
        owedScroll += y / old - y / now
        val whole = owedScroll.toInt()
        if (whole != 0) { scrollListBy(whole); owedScroll -= whole }
        invalidate()
    }

    override fun dispatchDraw(canvas: Canvas) {
        canvas.save()
        canvas.translate(shift, 0f)
        canvas.scale(zoom, zoom)
        super.dispatchDraw(canvas)
        canvas.restore()
    }

    /** The list gets the finger's place on the page as it is drawn, not on the glass. */
    private fun pass(e: MotionEvent, action: Int = e.action): Boolean {
        val copy = MotionEvent.obtain(e)
        copy.action = action
        val back = Matrix()
        Matrix().apply { setScale(zoom, zoom); postTranslate(shift, 0f) }.invert(back)
        copy.transform(back)
        return super.dispatchTouchEvent(copy).also { copy.recycle() }
    }

    override fun dispatchTouchEvent(e: MotionEvent): Boolean {
        pinch.onTouchEvent(e); taps.onTouchEvent(e)
        if (e.actionMasked == MotionEvent.ACTION_DOWN) { pinching = false; lastX = e.x }
        // two fingers are for zooming: the list is told to let go of the touch
        if (e.pointerCount > 1) { if (!pinching) { pinching = true; pass(e, MotionEvent.ACTION_CANCEL) }; return true }
        if (pinching) return true
        if (e.actionMasked == MotionEvent.ACTION_MOVE && zoom > 1f) { shift = ZoomMath.clamp(shift + e.x - lastX, zoom, width.toFloat()); invalidate() }
        lastX = e.x
        return pass(e)
    }
}

/** The numbers behind [ZoomList], on their own so they can be tested. */
object ZoomMath {
    fun scale(wanted: Float) = if (wanted < 1.02f) 1f else wanted.coerceAtMost(4f)
    fun clamp(shift: Float, zoom: Float, width: Float) = shift.coerceIn(width - width * zoom, 0f)
    /** Keeps what is under the finger at [x] under it while the zoom goes from [old] to [now]. */
    fun shift(shift: Float, old: Float, now: Float, x: Float, width: Float) = clamp(x - (x - shift) / old * now, now, width)
}
