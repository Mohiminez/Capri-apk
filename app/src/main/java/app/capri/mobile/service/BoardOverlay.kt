package app.capri.mobile

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.view.View

// A see-through layer over the other app's board: a neon arrow for the best move and, if wanted, an outline around the board.
class BoardOverlay(ctx: Context, private val color: Int) : View(ctx) {
    private var arrow: FloatArray? = null
    private var frame: RectF? = null
    private var cell = 0f
    private val d = ctx.resources.displayMetrics.density
    private val glow = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeCap = Paint.Cap.ROUND; setShadowLayer(14f * d, 0f, 0f, color) }
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL; setShadowLayer(14f * d, 0f, 0f, color) }
    private val core = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeCap = Paint.Cap.ROUND; color = 0xFFFFFFFF.toInt() }

    init { setLayerType(LAYER_TYPE_SOFTWARE, null) }

    fun setArrow(x1: Float, y1: Float, x2: Float, y2: Float, cellPx: Float) { arrow = floatArrayOf(x1, y1, x2, y2); cell = cellPx; invalidate() }
    fun setFrame(l: Float, t: Float, size: Float) { frame = RectF(l, t, l + size, t + size); invalidate() }
    fun clearArrow() { arrow = null; invalidate() }

    override fun onDraw(c: Canvas) {
        frame?.let {
            glow.color = color; glow.strokeWidth = 3f * d; glow.alpha = 200
            c.drawRoundRect(it, 6f * d, 6f * d, glow)
        }
        val a = arrow ?: return
        val x1 = a[0]; val y1 = a[1]; val x2 = a[2]; val y2 = a[3]
        if (Math.hypot((x2 - x1).toDouble(), (y2 - y1).toDouble()) < 4.0) return
        val st = Prefs(context)
        val col = ArrowStyle.parseColor(st.getS("arrowColor", ""), color)
        val w = ArrowStyle.thickness(cell, d, st.getI("arrowThick", 100))
        val kind = st.getI("arrowHead", 0)
        val route = st.getI("arrowRoute", 0)
        val shaft = ArrowStyle.shaft(x1, y1, x2, y2, route)
        val dir = ArrowStyle.endDir(shaft)
        val head = w * 2.4f
        val stop = ArrowStyle.lineEnd(ArrowStyle.Pt(x2, y2), dir, head, kind)
        val pts = shaft.dropLast(1) + ArrowStyle.Pt(stop.x, stop.y)
        val line = Path(); line.moveTo(pts[0].x, pts[0].y); for (k in 1 until pts.size) line.lineTo(pts[k].x, pts[k].y)
        val glowOn = st.getB("arrowGlow", true)
        glow.color = col; glow.alpha = 215; glow.strokeWidth = w
        glow.setShadowLayer(if (glowOn) 14f * d else 0f, 0f, 0f, col)
        fill.setShadowLayer(if (glowOn) 14f * d else 0f, 0f, 0f, col)
        val dash = ArrowStyle.dash(st.getI("arrowPattern", 0), w)
        glow.pathEffect = if (dash != null) android.graphics.DashPathEffect(dash, 0f) else null
        core.pathEffect = glow.pathEffect
        c.drawPath(line, glow)
        core.strokeWidth = w * 0.32f; core.alpha = 230
        c.drawPath(line, core)
        fill.color = col; fill.alpha = 235
        val corners = ArrowStyle.head(kind, ArrowStyle.Pt(x2, y2), dir, head)
        if (corners.isEmpty()) c.drawCircle(x2 - dir.x * head * 0.3f, y2 - dir.y * head * 0.3f, head * 0.42f, fill)
        else { val hp = Path(); hp.moveTo(corners[0].x, corners[0].y); for (k in 1 until corners.size) hp.lineTo(corners[k].x, corners[k].y); hp.close(); c.drawPath(hp, fill) }
        c.drawCircle(x1, y1, w * 0.7f, fill)
    }
}
