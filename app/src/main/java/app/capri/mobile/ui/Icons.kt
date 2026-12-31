package app.capri.mobile

import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF

// Capri's own line icons on a 24 x 24 grid. Text symbols were used before, and each phone drew them differently (some as emoji).
// A path is: M x y (move), L x y (line), Q cx cy x y (curve), C c1x c1y c2x c2y x y (curve), Z (close), O cx cy r (circle), D cx cy r (dot).
object IconArt {
    val paths = mapOf(
        "chat" to "M4 5 L20 5 L20 16 L10 16 L5 20 L5 16 L4 16 Z M8 9 L16 9 M8 12 L13 12",
        "hands" to "M8 12 L8 5 Q9.5 3.5 11 5 L11 11 M11 5 L11 4 Q12.5 2.5 14 4 L14 11 M14 6 Q15.5 4.5 17 6 L17 14 Q17 21 12 21 Q9 21 7 18 L4 13 Q4.5 11 6.5 12 L8 14 L8 12",
        "watch" to "M3 12 Q7 6 12 6 Q17 6 21 12 Q17 18 12 18 Q7 18 3 12 Z O 12 12 3",
        "translate" to "M4 8 L18 8 M15 5 L18 8 L15 11 M20 16 L6 16 M9 13 L6 16 L9 19",
        "manga" to "M12 6 Q8 3.5 3 5 L3 19 Q8 17.5 12 20 Q16 17.5 21 19 L21 5 Q16 3.5 12 6 Z M12 6 L12 20",
        "browser" to "O 12 12 9 M3 12 L21 12 M12 3 Q7 7 7 12 Q7 17 12 21 M12 3 Q17 7 17 12 Q17 17 12 21",
        "security" to "M12 3 L20 6 L20 12 Q19 18 12 21 Q5 18 4 12 L4 6 Z M8.5 12 L11 14.5 L15.5 9.5",
        "guide" to "O 12 12 9 M9.5 9.5 Q10 7.5 12 7.5 Q14.5 7.5 14.5 9.5 Q14.5 11 12 12.5 L12 14 D 12 17 1",
        "lite" to "M13 3 L5 13 L11 13 L10 21 L19 10 L13 10 Z",
        "chess" to "M7 21 L17 21 M8 21 Q8 17 12 14 Q10 14 8 15 L6 12 Q9 9 11 6 L11 3 L13 5 Q18 7 17 13 Q16 17 16 21 D 11 9 0.8",
        "games" to "M7 8 L17 8 Q21 8 21 14 Q21 18 18.500 18 Q17 18 15 15 L9 15 Q7 18 5.500 18 Q3 18 3 14 Q3 8 7 8 Z M8 10 L8 13 M6.500 11.500 L9.500 11.500 D 15 11 0.9 D 17.500 12.500 0.9",
        "forYou" to "O 12 12 9 M10 8 L16 12 L10 16 Z",
        "clips" to "M4 7 L15 7 L15 17 L4 17 Z M15 11 L20 8 L20 16 L15 13 D 8 11 1.4",
        "write" to "M5 19 L6 15 L16 5 L19 8 L9 18 Z M14 7 L17 10 M13 20 L20 20",
        "alerts" to "M6 17 L6 11 Q6 5 12 5 Q18 5 18 11 L18 17 Z M4 17 L20 17 M10 20 Q12 22 14 20 M12 5 L12 3",
        "miniapps" to "M4 4 L10 4 L10 10 L4 10 Z M14 4 L20 4 L20 10 L14 10 Z M4 14 L10 14 L10 20 L4 20 Z M17 13 L17 21 M13 17 L21 17",
        "webtools" to "M14 6 Q15 3 19 4 L16 7 L17 9 L20 8 Q21 12 17 13 L15 13 L8 20 Q6 21 4.500 19.500 Q3 18 4 16 L11 9 Q11 7 14 6 Z",
        "code" to "M8 7 L3 12 L8 17 M16 7 L21 12 L16 17 M14 4 L10 20",
        "commands" to "M5 6 L11 12 L5 18 M13 18 L20 18",
        "mods" to "M12 3 L21 12 L12 21 L3 12 Z M12 8 L16 12 L12 16 L8 12 Z",
        "room" to "M3 11 L12 4 L21 11 M5 10 L5 20 L19 20 L19 10 M10 20 L10 14 L14 14 L14 20",
        "memory" to "M6 3 L18 3 L18 21 L12 17 L6 21 Z M9 8 L15 8 M9 11 L13 11",
        "calls" to "M9 5 Q9 3 12 3 Q15 3 15 5 L15 11 Q15 14 12 14 Q9 14 9 11 Z M6 11 Q6 17 12 17 Q18 17 18 11 M12 17 L12 21 M8 21 L16 21",
        "brain" to "M12 5 Q9 2 7 6 Q3 7 5 11 Q2 14 6 16 Q6 21 12 19 Q18 21 18 16 Q22 14 19 11 Q21 7 17 6 Q15 2 12 5 Z M12 5 L12 19",
        "look" to "O 12 12 9 D 9 10 1 D 15 10 1 M8 14 Q12 18 16 14",
        "colors" to "M12 3 Q18 10 18 14 Q18 20 12 20 Q6 20 6 14 Q6 10 12 3 Z M9 14 Q9 17 12 17",
        "life" to "M12 20 Q3 14 3 9 Q3 5 7 5 Q10 5 12 8 Q14 5 17 5 Q21 5 21 9 Q21 14 12 20 Z",
        "sounds" to "M4 9 L8 9 L13 5 L13 19 L8 15 L4 15 Z M16 9 Q18 12 16 15 M18.500 6 Q23 12 18.500 18",
        // the bottom bar and the header
        "home" to "M3 11 L12 4 L21 11 M6 9 L6 20 L18 20 L18 9 M10 20 L10 15 L14 15 L14 20",
        "phone" to "M5 4 L9 4 L11 9 L8.500 10.500 Q10.500 15 13.500 15.500 L15 13 L20 15 L20 19 Q20 20 18 20 Q5 19 4 6 Q4 4 5 4 Z",
        "settings" to "M4 7 L20 7 M4 12 L20 12 M4 17 L20 17 D 9 7 2.2 D 15 12 2.2 D 8 17 2.2",
        "search" to "O 11 11 6 M15.500 15.500 L20 20",
        "swap" to "M4 8 L18 8 M14 4 L18 8 L14 12 M20 16 L6 16 M10 12 L6 16 L10 20",
        "more" to "D 5 12 1.8 D 12 12 1.8 D 19 12 1.8",
        "updates" to "M12 3 L14 10 L21 12 L14 14 L12 21 L10 14 L3 12 L10 10 Z",
        "history" to "O 12 12 9 M12 7 L12 12 L16 14")

    class Op(val kind: Char, val a: FloatArray)
    private val sizes = mapOf('M' to 2, 'L' to 2, 'Q' to 4, 'C' to 6, 'Z' to 0, 'O' to 3, 'D' to 3)

    /** Throws on anything it does not understand, so a test can check every icon. */
    fun parse(s: String): List<Op> {
        val words = ArrayList<String>()
        for (w in s.trim().split(' ')) if (w.length > 1 && w[0] in sizes) { words.add(w.substring(0, 1)); words.add(w.substring(1)) } else if (w.isNotEmpty()) words.add(w)
        val out = ArrayList<Op>()
        var i = 0
        while (i < words.size) {
            val k = words[i++].single()
            val n = sizes[k] ?: throw IllegalArgumentException("unknown $k")
            out.add(Op(k, FloatArray(n) { words[i++].toFloat() }))
        }
        return out
    }

    /** Draws the icon [id] in a square of [size] at ([x], [y]). [paint] gives the colour; its style and width are set here. */
    fun draw(c: Canvas, id: String, x: Float, y: Float, size: Float, paint: Paint) {
        val k = size / 24f
        val line = Path()
        val dots = ArrayList<FloatArray>()
        for (op in parse(paths[id] ?: paths.getValue("more"))) {
            val a = op.a
            fun px(n: Int) = x + a[n] * k
            fun py(n: Int) = y + a[n] * k
            when (op.kind) {
                'M' -> line.moveTo(px(0), py(1))
                'L' -> line.lineTo(px(0), py(1))
                'Q' -> line.quadTo(px(0), py(1), px(2), py(3))
                'C' -> line.cubicTo(px(0), py(1), px(2), py(3), px(4), py(5))
                'Z' -> line.close()
                'O' -> line.addOval(RectF(px(0) - a[2] * k, py(1) - a[2] * k, px(0) + a[2] * k, py(1) + a[2] * k), Path.Direction.CW)
                'D' -> dots.add(floatArrayOf(px(0), py(1), a[2] * k))
            }
        }
        paint.style = Paint.Style.STROKE; paint.strokeWidth = 1.7f * k
        paint.strokeCap = Paint.Cap.ROUND; paint.strokeJoin = Paint.Join.ROUND
        c.drawPath(line, paint)
        paint.style = Paint.Style.FILL
        for (d in dots) c.drawCircle(d[0], d[1], d[2], paint)
    }
}

/** An icon as a drawable: centred, [part] of the shorter side. */
class IconDrawable(private val id: String, private val color: Int, private val part: Float = 1f) : MfShape() {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    override fun draw(canvas: Canvas) {
        val b = bounds
        val size = minOf(b.width(), b.height()) * part
        paint.color = color
        IconArt.draw(canvas, id, b.exactCenterX() - size / 2, b.exactCenterY() - size / 2, size, paint)
    }
}
