package app.capri.mobile

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Typeface
import android.view.View

// Draws her pink ink over the whole screen (touches pass through; the window is not touchable). Shapes are on a 0 to 100 grid.
class InkView(ctx: Context, private val shapes: List<ScreenInk.Shape>) : View(ctx) {
    private val d = ctx.resources.displayMetrics.density
    private val pink = Color.parseColor("#FF2A6D")
    private val ink = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; color = pink; strokeWidth = 4f * d; strokeCap = Paint.Cap.ROUND; strokeJoin = Paint.Join.ROUND }
    private val glow = Paint(ink).apply { color = Color.argb(70, 255, 42, 109); strokeWidth = 10f * d }
    private val word = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = pink; textSize = 22f * d; typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD) }
    private val wordGlow = Paint(word).apply { color = Color.argb(90, 255, 42, 109); style = Paint.Style.STROKE; strokeWidth = 5f * d }

    override fun onDraw(c: Canvas) {
        val w = width; val h = height
        for (s in shapes) {
            val x = FloatArray(s.xs.size) { ScreenInk.px(s.xs[it], w) }; val y = FloatArray(s.ys.size) { ScreenInk.px(s.ys[it], h) }
            when (s.kind) {
                "line" -> both(c) { it.drawLine(x[0], y[0], x[1], y[1], this) }
                "arrow" -> {
                    val a = Path(); a.moveTo(x[0], y[0]); a.lineTo(x[1], y[1])
                    val ang = Math.atan2((y[1] - y[0]).toDouble(), (x[1] - x[0]).toDouble()); val len = 16f * d
                    for (side in listOf(0.5, -0.5)) a.moveTo(x[1], y[1]).also { a.lineTo((x[1] - len * Math.cos(ang + side)).toFloat(), (y[1] - len * Math.sin(ang + side)).toFloat()) }
                    both(c) { it.drawPath(a, this) }
                }
                "circle" -> both(c) { it.drawOval(minOf(x[0], x[1]), minOf(y[0], y[1]), maxOf(x[0], x[1]), maxOf(y[0], y[1]), this) }
                "box" -> both(c) { it.drawRect(minOf(x[0], x[1]), minOf(y[0], y[1]), maxOf(x[0], x[1]), maxOf(y[0], y[1]), this) }
                "path" -> {
                    val p = Path(); p.moveTo(x[0], y[0])
                    if (x.size == 2) p.lineTo(x[1], y[1])
                    else { for (i in 1 until x.size - 1) p.quadTo(x[i], y[i], (x[i] + x[i + 1]) / 2f, (y[i] + y[i + 1]) / 2f); p.lineTo(x.last(), y.last()) }
                    both(c) { it.drawPath(p, this) }
                }
                "text" -> { c.drawText(s.text ?: "", x[0], y[0], wordGlow); c.drawText(s.text ?: "", x[0], y[0], word) }
            }
        }
    }

    private fun both(c: Canvas, draw: Paint.(Canvas) -> Unit) { glow.draw(c); ink.draw(c) }
}
