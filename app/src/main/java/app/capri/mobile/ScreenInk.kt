package app.capri.mobile

/**
 * Her pink ink, ported from capri-desktop's Ink: "draw me a cat", "write hi on my screen", "draw a diagram of how rain forms". She composes the drawing as a few
 * shape lines on a 0 to 100 grid (x across, y down), and it is drawn over your screen without touching it. Pure rules here; the overlay is in CapriService.
 *   line x1 y1 x2 y2; arrow x1 y1 x2 y2; circle x1 y1 x2 y2 (the box it fills); box x1 y1 x2 y2; path x1 y1 x2 y2 x3 y3 ...; text x y words
 */
object ScreenInk {
    const val MAX_SHAPES = 80
    const val MAX_POINTS = 60
    const val MAX_TEXT = 40
    const val SHOW_SECONDS = 25

    class Shape(val kind: String, val xs: FloatArray, val ys: FloatArray, val text: String? = null)

    sealed class Ask { class Draw(val what: String, val diagram: Boolean) : Ask(); object Clear : Ask() }

    private val clear = Regex("^(?:capri[, ]+)?(?:please )?(?:clear|erase|wipe|remove|delete|clean)(?: up)? (?:your |the |that |my |this )?(?:drawing|ink|doodle|sketch|screen)$|^(?:clear|erase) (?:it|that)$|^(?:امسح|امسحي|شيل|شيلي|احذف|احذفي) (?:الرسمه|الرسمة|الرسم|الحبر)$")
    private val draw = Regex("^(?:capri[, ]+)?(?:please )?(?:draw|sketch|doodle|paint)(?: me| for me| on my screen)?(?: (?:a |an |some |the )?(.+?))?(?: on my screen)?$|^(?:capri[, ]+)?(?:please )?write (.+?) on my screen$|^(?:ارسم|ارسمي|ارسم لي|ارسمي لي|خربش|خربشي) (?:لي |لنا )?(.+)$")
    private val diagram = Regex("\\b(?:diagram|flow ?chart|mind ?map|chart|graph|how .+ works?|explain)\\b|رسم توضيحي|مخطط|شرح")

    fun parseAsk(raw: String): Ask? {
        val t = raw.trim().lowercase().replace(Regex("[?.!؟,،]"), "").replace(Regex("\\s+"), " ")
        if (t.isEmpty() || t.length > 120) return null
        if (clear.matches(t)) return Ask.Clear
        val m = draw.find(t) ?: return null
        val what = (m.groups[1]?.value ?: m.groups[2]?.value?.let { "the words \"$it\"" } ?: m.groups[3]?.value ?: "").trim()
        // "draw a conclusion", "draw attention" are not drawings; a bare "draw" asks what to draw
        if (Regex("^(?:a )?(?:conclusion|blank|breath|attention|line in the sand|the line|straws?|cards?|a card)\\b").containsMatchIn(what)) return null
        if (what.isEmpty() || what == "me") return Ask.Draw("", false)
        return Ask.Draw(what.take(80), diagram.containsMatchIn(what))
    }

    fun prompt(what: String, diagram: Boolean, ar: Boolean): String =
        "(Draw this on the user's phone screen in pink ink: \"$what\". Reply with ONLY shape lines, separated by semicolons or new lines, nothing else, no explanation. " +
        "Coordinates are percentages of the screen, x from 0 to 100 across and y from 0 to 100 down. Shapes: line x1 y1 x2 y2; arrow x1 y1 x2 y2; circle x1 y1 x2 y2 (the box the ellipse fills); " +
        "box x1 y1 x2 y2; path x1 y1 x2 y2 x3 y3 ... (freehand curve through points, up to $MAX_POINTS points); text x y words (the words start at x y, short, under $MAX_TEXT characters). " +
        (if (diagram) "This teaches something, so make a clear diagram: boxes, arrows and short text labels, filling the middle of the screen, ${if (ar) "labels in Arabic" else "labels in the user's language"}. "
         else "Make it recognisable and fill the middle of the screen, roughly x 15 to 85 and y 25 to 75. Use paths for curves. ") +
        "Use at most $MAX_SHAPES shapes.)"

    /** Reads her reply. Tolerates code fences, brackets, quotes and decimals; drops anything malformed or off the grid. */
    fun parse(reply: String?): List<Shape> {
        val out = ArrayList<Shape>()
        val text = (reply ?: "").replace("```", "\n")
        for (row in text.split(';', '\n')) {
            if (out.size >= MAX_SHAPES) break
            val m = Regex("^[\\s\\[\\]\"'\\-*]*(line|arrow|circle|ellipse|box|rect|path|text)\\b(.*)$", RegexOption.IGNORE_CASE).find(row.trim()) ?: continue
            var kind = m.groupValues[1].lowercase()
            if (kind == "ellipse") kind = "circle"; if (kind == "rect") kind = "box"
            var rest = m.groupValues[2].trim()
            val nums = ArrayList<Float>()
            while (true) {
                val n = Regex("^[\\s,(]*(-?\\d+(?:\\.\\d+)?)[)\\s,]*").find(rest) ?: break
                nums.add(n.groupValues[1].toFloat()); rest = rest.substring(n.range.last + 1)
                if (kind == "text" && nums.size == 2) break
            }
            val tail = rest.trim().trim('"', '\'', ']')
            val okCount = when (kind) { "text" -> nums.size == 2 && tail.isNotEmpty(); "path" -> nums.size >= 4 && nums.size % 2 == 0 && nums.size / 2 <= MAX_POINTS; else -> nums.size == 4 }
            if (!okCount || (kind != "text" && tail.isNotEmpty())) continue
            if (nums.any { it < -5f || it > 105f }) continue
            if ((kind == "circle" || kind == "box") && (nums[0] == nums[2] || nums[1] == nums[3])) continue
            val xs = FloatArray(nums.size / 2) { nums[it * 2].coerceIn(0f, 100f) }; val ys = FloatArray(nums.size / 2) { nums[it * 2 + 1].coerceIn(0f, 100f) }
            out.add(Shape(kind, xs, ys, if (kind == "text") tail.take(MAX_TEXT) else null))
        }
        return out
    }

    fun px(v: Float, size: Int) = v / 100f * size
}
