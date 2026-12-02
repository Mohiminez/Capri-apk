package app.capri.mobile

import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.text.SpannableString
import android.text.Spanned
import android.text.style.ForegroundColorSpan
import android.text.style.StyleSpan
import android.view.Gravity
import android.widget.LinearLayout
import android.widget.TextView

/** The translation bar: a dark, see-through strip at the bottom of the screen, like subtitles on a film. Newest block bright, older ones faded. Never takes touches. */
class SubtitleBar(ctx: Context, private val accent: Int) : LinearLayout(ctx) {
    init {
        orientation = VERTICAL
        val d = resources.displayMetrics.density
        background = GradientDrawable().apply { setColor(Color.argb(205, 8, 8, 14)); cornerRadius = 12 * d; setStroke((1 * d).toInt().coerceAtLeast(1), Color.argb(170, Color.red(accent), Color.green(accent), Color.blue(accent))) }
        setPadding((14 * d).toInt(), (9 * d).toInt(), (14 * d).toInt(), (10 * d).toInt())
        elevation = 6 * d
    }

    /** [blocks] oldest first; [sp] text size. */
    fun show(blocks: List<String>, sp: Float) {
        removeAllViews()
        val d = resources.displayMetrics.density
        blocks.forEachIndexed { i, b ->
            val newest = i == blocks.size - 1
            val tv = TextView(context).apply {
                text = styled(b)
                textSize = if (newest) sp else sp - 2
                setTextColor(if (newest) Color.WHITE else Color.argb(150, 255, 255, 255))
                setLineSpacing(0f, 1.1f)
                gravity = Gravity.START
                textDirection = TEXT_DIRECTION_FIRST_STRONG
                if (!newest) maxLines = 2
            }
            addView(tv, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT).apply { if (i > 0) topMargin = (7 * d).toInt() })
        }
    }

    private fun styled(block: String): CharSequence {
        val sp = SpannableString(block)
        var start = 0
        for (line in block.split("\n")) {
            val who = Translate.speaker(line)
            if (who != null) {
                val s = block.indexOf(line, start)
                if (s >= 0) {
                    sp.setSpan(ForegroundColorSpan(accent), s, s + who.length + 1, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                    sp.setSpan(StyleSpan(Typeface.BOLD), s, s + who.length + 1, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                }
            } else if (line.startsWith(">")) {
                val s = block.indexOf(line, start)
                if (s >= 0) sp.setSpan(ForegroundColorSpan(accent), s, s + line.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
            }
            start += line.length + 1
        }
        return sp
    }
}
