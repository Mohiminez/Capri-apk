package app.capri.mobile

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.text.Layout
import android.text.StaticLayout
import android.text.TextDirectionHeuristics
import android.text.TextPaint
import android.view.View

/** Draws each translation right over the words it replaces, like a camera translator. A full-screen overlay that never takes touches. */
class LensView(ctx: Context, private val accent: Int) : View(ctx) {
    class Item(val text: String, val l: Int, val t: Int, val r: Int, val b: Int)

    private var items: List<Item> = emptyList()

    fun set(list: List<Item>) { items = list; invalidate() }

    override fun onDraw(c: Canvas) { LensDraw.draw(c, items, accent, resources.displayMetrics.density, resources.displayMetrics.scaledDensity) }
}

/** The drawing of translated boxes, shared by the live overlay and by translated pictures. [dp] = pixels per dp, [sp] = pixels per sp. */
object LensDraw {
    fun draw(c: Canvas, items: List<LensView.Item>, accent: Int, dp: Float, sp: Float) {
        val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(236, 10, 10, 16) }
        val edge = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; color = Color.argb(190, Color.red(accent), Color.green(accent), Color.blue(accent)); strokeWidth = maxOf(1f, 1f * dp) }
        val ink = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE }
        val rect = RectF()
        val pad = 6f * dp
        val radius = 8f * dp
        for (it in items) {
            val w = (it.r - it.l + 2 * pad).toInt().coerceAtLeast(40)
            val h = (it.b - it.t + 2 * pad).toInt().coerceAtLeast(24)
            val inner = (w - 2 * pad).toInt().coerceAtLeast(20)
            val minPx = 10f * sp
            val size = Lens.fitPx(it.text, inner, (h - 2 * pad).toInt(), minPx.toInt(), (h * 0.7f).toInt().coerceAtLeast(minPx.toInt()))
            ink.textSize = size.toFloat()
            val layout = StaticLayout.Builder.obtain(it.text, 0, it.text.length, ink, inner)
                .setAlignment(Layout.Alignment.ALIGN_NORMAL).setTextDirection(TextDirectionHeuristics.FIRSTSTRONG_LTR).setLineSpacing(0f, 1.05f).build()
            val boxH = maxOf(h.toFloat(), layout.height + 2 * pad)
            val left = (it.l - pad).coerceAtLeast(0f)
            val top = (it.t - pad).coerceAtLeast(0f)
            rect.set(left, top, left + w, top + boxH)
            c.drawRoundRect(rect, radius, radius, fill)
            c.drawRoundRect(rect, radius, radius, edge)
            c.save(); c.translate(left + pad, top + pad + maxOf(0f, (boxH - 2 * pad - layout.height) / 2f)); layout.draw(c); c.restore()
        }
    }
}
