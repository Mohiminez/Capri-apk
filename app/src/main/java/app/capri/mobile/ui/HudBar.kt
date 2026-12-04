package app.capri.mobile

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.view.View

/** Pure maths for the segmented neon bar, so it can be unit tested without Android. */
object HudBarMath {
    /** how full is segment [i] of [n] when the bar is at [pct] (0..100): 0f empty .. 1f full */
    fun fill(i: Int, n: Int, pct: Int): Float {
        if (n <= 0) return 0f
        val p = pct.coerceIn(0, 100) / 100f * n
        return (p - i).coerceIn(0f, 1f)
    }
    fun pct(done: Int, total: Int): Int = if (total <= 0) 0 else (done * 100 / total).coerceIn(0, 100)
    fun segments(widthDp: Int): Int = (widthDp / 14).coerceIn(10, 40)
}

/** A segmented neon progress bar in the Night City style. A scanning highlight runs over the filled part. */
class HudBar(ctx: Context) : View(ctx) {
    var percent = 0
        set(v) { val n = v.coerceIn(0, 100); if (n != field) { field = n; invalidate() } }
    var color = Night.cyan
    var color2 = Night.rose
    var scan = true
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private val r = RectF()
    private var t = 0f
    private val tick = object : Runnable { override fun run() {
        if (!isAttachedToWindow) return
        t = (t + 0.035f) % 1.4f; invalidate()
        postDelayed(this, 60)
    } }
    override fun onAttachedToWindow() { super.onAttachedToWindow(); if (scan && UiKit.motionOk(context)) post(tick) }
    override fun onMeasure(w: Int, h: Int) = setMeasuredDimension(MeasureSpec.getSize(w), (10 * resources.displayMetrics.density).toInt())
    override fun onDraw(c: Canvas) {
        val d = resources.displayMetrics.density
        val n = HudBarMath.segments((width / d).toInt())
        val gap = 2f * d
        val sw = (width - gap * (n - 1)) / n
        for (i in 0 until n) {
            val f = HudBarMath.fill(i, n, percent)
            val x = i * (sw + gap)
            r.set(x, 0f, x + sw, height.toFloat())
            p.style = Paint.Style.FILL
            p.color = Night.alpha(Night.white, 28)
            c.drawRoundRect(r, 2 * d, 2 * d, p)
            if (f > 0f) {
                val mix = i / (n - 1f).coerceAtLeast(1f)
                p.color = Night.alpha(blend(color, color2, mix), (90 + 165 * f).toInt())
                r.set(x, 0f, x + sw * f.coerceAtLeast(0.35f), height.toFloat())
                c.drawRoundRect(r, 2 * d, 2 * d, p)
                val head = t * n - 0.2f
                if (scan && kotlin.math.abs(i - head) < 1.2f) {
                    p.color = Night.alpha(Night.white, 120)
                    r.set(x, 0f, x + sw, height.toFloat()); c.drawRoundRect(r, 2 * d, 2 * d, p)
                }
            }
        }
    }
    private fun blend(a: Int, b: Int, m: Float): Int {
        fun ch(s: Int) = (((a shr s) and 255) * (1 - m) + ((b shr s) and 255) * m).toInt()
        return (0xFF shl 24) or (ch(16) shl 16) or (ch(8) shl 8) or ch(0)
    }
}
