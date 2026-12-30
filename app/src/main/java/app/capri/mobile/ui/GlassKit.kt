package app.capri.mobile

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorFilter
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PixelFormat
import android.graphics.Rect
import android.graphics.Shader
import android.graphics.drawable.Drawable

// The Glass Mainframe of capri-desktop 1.0.4: its colours and shapes. One unit = the panel design width / 484.
object Mf {
    const val DESIGN_W = 484f

    private fun c(r: Int, g: Int, b: Int) = shade(255, r, g, b)
    /** a glass colour as the chosen look draws it */
    fun shade(a: Int, r: Int, g: Int, b: Int): Int = MfShade.map((a shl 24) or (r shl 16) or (g shl 8) or b, Night.look)
    val BASE get() = c(22, 10, 14)
    val WINE get() = c(34, 14, 20)
    val BORDER get() = c(232, 66, 70)
    val INK get() = c(245, 128, 120)
    val CORAL get() = c(240, 96, 90)
    val RED get() = c(255, 95, 88)
    val HEAD get() = c(240, 90, 94)
    val DIM get() = c(181, 112, 107)
    val FAINT get() = c(128, 84, 84)
    val WHITE get() = c(242, 236, 238)
    val CYAN get() = c(94, 240, 246)
    val GOLD get() = c(244, 214, 70)
    val SPINE get() = c(238, 90, 82)

    /** pixels per design unit for a panel this wide (tablets stop growing at 1.6dp per unit) */
    fun unit(widthPx: Int, density: Float): Float = (widthPx / DESIGN_W).coerceAtMost(1.6f * density)
}

/**
 * How the desktop redraws its glass for the Black, White and Grey looks (GlassLook.Map): dark surfaces and bright ink each
 * get their own grey ramp, cyan becomes the strongest ink. Night City and the accent themes are left as they are.
 */
object MfShade {
    fun map(argb: Int, look: Int): Int {
        val a = argb ushr 24
        if (a == 0 || look !in 1..3) return argb
        val r = (argb shr 16) and 255; val g = (argb shr 8) and 255; val b = argb and 255
        val luma = .299f * r + .587f * g + .114f * b
        val surface = luma < 90
        val lift = ((luma - 90) / 116f).coerceIn(0f, 1f)
        val cyan = isCyan(r, g, b)
        val tone = when (look) {
            1 -> if (surface) luma * .55f else if (cyan) 255f else 178 + 62 * lift
            2 -> if (surface) 255 - luma * .45f else if (cyan) 0f else 92 - 70 * lift
            else -> if (surface) 50 + luma * .4f else if (cyan) 255f else 190 + 36 * lift
        }
        val grey = Math.round(tone.coerceIn(0f, 255f))
        val alpha = if (surface && a >= 190) maxOf(a, if (look == 2) 242 else 234) else a
        return (alpha shl 24) or (grey shl 16) or (grey shl 8) or grey
    }

    private fun isCyan(r: Int, g: Int, b: Int): Boolean {
        val hi = maxOf(r, g, b) / 255f; val lo = minOf(r, g, b) / 255f
        val d = hi - lo
        if (d == 0f) return false
        val light = (hi + lo) / 2
        val sat = d / (1 - kotlin.math.abs(2 * light - 1))
        val rf = r / 255f; val gf = g / 255f; val bf = b / 255f
        var hue = 60 * when (hi) { rf -> ((gf - bf) / d) % 6; gf -> (bf - rf) / d + 2; else -> (rf - gf) / d + 4 }
        if (hue < 0) hue += 360
        return sat > .35f && hue in 160f..200f && light > .3f
    }
}

abstract class MfShape : Drawable() {
    override fun setAlpha(alpha: Int) {}
    override fun setColorFilter(colorFilter: ColorFilter?) {}
    @Deprecated("Deprecated in Java")
    override fun getOpacity(): Int = PixelFormat.TRANSLUCENT
}

/** The main panel: (0,0) (W-22,0) (W,22) (W,336) (W-8,344) (W-8,H-20) (W-28,H) (0,H), red grid, scan lines, 1.5 edge. */
class MfPanel(private val u: Float) : MfShape() {
    private val path = Path()
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Mf.WINE; alpha = 248 }
    private val grid = Paint().apply { color = Mf.BORDER; alpha = 8 }
    private val scan = Paint().apply { color = Color.WHITE; alpha = 6 }
    private val edge = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 1.5f * u; color = Mf.BORDER }

    override fun onBoundsChange(b: Rect) {
        val l = b.left + 1f; val t = b.top + 1f; val r = b.right - 1f; val h = b.bottom - 1f
        path.reset()
        path.moveTo(l, t); path.lineTo(r - 22 * u, t); path.lineTo(r, t + 22 * u)
        path.lineTo(r, t + 336 * u); path.lineTo(r - 8 * u, t + 344 * u)
        path.lineTo(r - 8 * u, h - 20 * u); path.lineTo(r - 28 * u, h); path.lineTo(l, h)
        path.close()
    }

    override fun draw(canvas: Canvas) {
        val b = bounds
        canvas.drawPath(path, fill)
        canvas.save()
        canvas.clipPath(path)
        var x = b.left.toFloat()
        while (x < b.right) { canvas.drawRect(x, b.top.toFloat(), x + u, b.bottom.toFloat(), grid); x += 32 * u }
        var y = b.top.toFloat()
        while (y < b.bottom) { canvas.drawRect(b.left.toFloat(), y, b.right.toFloat(), y + u, grid); y += 32 * u }
        y = b.top.toFloat()
        val step = (3 * u).coerceAtLeast(3f)
        while (y < b.bottom) { canvas.drawRect(b.left.toFloat(), y, b.right.toFloat(), y + 1f, scan); y += step }
        canvas.restore()
        canvas.drawPath(path, edge)
    }
}

/** The red spine on the left: (0,10) (10,0) (30,0) (30,H) (0,H), a notch at 49% and the version written up from the bottom. */
class MfSpine(private val u: Float, private val version: String) : MfShape() {
    private val path = Path()
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Mf.SPINE }
    private val dark = Paint().apply { color = Color.BLACK; alpha = 40 }
    private val notch = Paint().apply { color = Mf.BASE }
    private val ink = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Mf.BASE; textSize = 12 * u; letterSpacing = 0.16f; isFakeBoldText = true }

    override fun onBoundsChange(b: Rect) {
        val l = b.left.toFloat(); val t = b.top.toFloat(); val h = b.bottom.toFloat()
        path.reset()
        path.moveTo(l, t + 10 * u); path.lineTo(l + 10 * u, t); path.lineTo(l + 30 * u, t); path.lineTo(l + 30 * u, h); path.lineTo(l, h)
        path.close()
    }

    override fun draw(canvas: Canvas) {
        val b = bounds
        canvas.drawPath(path, fill)
        canvas.save()
        canvas.clipPath(path)
        var y = b.top.toFloat()
        val step = (3 * u).coerceAtLeast(3f)
        while (y < b.bottom) { canvas.drawRect(b.left.toFloat(), y, b.right.toFloat(), y + 1f, dark); y += step }
        val ny = b.top + b.height() * 0.49f
        canvas.drawRect(b.left.toFloat(), ny, b.left + 20 * u, ny + 58 * u, notch)
        canvas.save()
        canvas.rotate(-90f, b.left + 19 * u, b.bottom - 14 * u)
        canvas.drawText(version, b.left + 19 * u, b.bottom - 14 * u, ink)
        canvas.restore()
        canvas.restore()
    }
}

/** A tool tile: red gradient with diagonal stripes; picked = cyan rim, stripes and corner brackets. */
class MfTile(private val u: Float, private val picked: Boolean) : MfShape() {
    private val fill = Paint()
    private val stripe = Paint(Paint.ANTI_ALIAS_FLAG).apply { strokeWidth = 3 * u; color = if (picked) Mf.CYAN else Mf.BORDER; alpha = 23 }
    private val rim = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = u.coerceAtLeast(1f); color = if (picked) Mf.CYAN else Mf.BORDER; alpha = if (picked) 140 else 77 }
    private val corner = Paint(Paint.ANTI_ALIAS_FLAG).apply { strokeWidth = 2 * u; color = Mf.CYAN }

    override fun onBoundsChange(b: Rect) {
        fill.shader = LinearGradient(0f, b.top.toFloat(), 0f, b.bottom.toFloat(), Mf.shade(97, 110, 22, 34), Mf.shade(128, 40, 8, 14), Shader.TileMode.CLAMP)
    }

    override fun draw(canvas: Canvas) {
        val b = bounds
        val l = b.left.toFloat(); val t = b.top.toFloat(); val r = b.right.toFloat(); val bt = b.bottom.toFloat()
        canvas.drawRect(b, fill)
        canvas.save()
        canvas.clipRect(b)
        var x = l - b.height()
        while (x < r) { canvas.drawLine(x, bt, x + b.height(), t, stripe); x += 10 * u }
        canvas.restore()
        canvas.drawRect(l + 0.5f, t + 0.5f, r - 0.5f, bt - 0.5f, rim)
        if (picked) {
            val n = 12 * u
            for ((cx, cy) in listOf(l to t, r to t, l to bt, r to bt)) {
                val dx = if (cx == l) n else -n
                val dy = if (cy == t) n else -n
                canvas.drawLine(cx, cy, cx + dx, cy, corner)
                canvas.drawLine(cx, cy, cx, cy + dy, corner)
            }
        }
    }
}

/** A rectangular chip; selected = cyan ring. */
class MfChip(private val u: Float, private val selected: Boolean) : MfShape() {
    private val fill = Paint().apply { color = Mf.shade(46, 90, 18, 28) }
    private val rim = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = (if (selected) 2 else 1) * u; color = if (selected) Mf.CYAN else Mf.shade(255, 95, 88, 89) }
    override fun draw(canvas: Canvas) {
        canvas.drawRect(bounds, fill)
        val i = rim.strokeWidth / 2
        canvas.drawRect(bounds.left + i, bounds.top + i, bounds.right - i, bounds.bottom - i, rim)
    }
}
