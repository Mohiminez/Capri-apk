package app.capri.mobile

// Stacking skins, the rules (pure, unit tested). A ".capri-skin" from capri-desktop is a zip with skin.json and PNG strips named like her
// own animations (idle.png ...). The bottom skin is drawn whole; an "accessory" skin (cat ears, a hat) is see-through except what it adds
// and goes on top of whatever is under it. A strip only counts when it is exactly as tall as her frame and a whole number of frames wide.
object SkinStack {
    class Meta(val id: String, val name: String, val accessory: Boolean)

    fun slug(s: String): String = s.lowercase().replace(Regex("[^a-z0-9]+"), "-").trim('-').take(40)

    private fun str(json: String, key: String): String? =
        Regex("\"" + key + "\"\\s*:\\s*\"((?:[^\"\\\\]|\\\\.)*)\"").find(json)?.groupValues?.get(1)?.replace("\\\"", "\"")?.replace("\\\\", "\\")

    /** skin.json -> Meta, or null when it has no usable id. */
    fun meta(json: String): Meta? {
        val name = (str(json, "name") ?: "").trim().take(60)
        val id = slug(str(json, "id") ?: name)
        if (id.isEmpty()) return null
        val acc = Regex("\"accessory\"\\s*:\\s*true").containsMatchIn(json)
        return Meta(id, name.ifEmpty { id }, acc)
    }

    /** A zip entry that may be read: a top-level lowercase strip name. Folders, "..", other extensions and odd names are refused. */
    fun stripName(entry: String): String? {
        val m = Regex("^([a-z0-9_]{1,40})\\.png$").matchEntire(entry) ?: return null
        return m.groupValues[1]
    }

    /** Turn a skin on, or off if it is already on. Turning on puts it on top ("newest on top"). */
    fun toggle(on: List<String>, id: String): List<String> = if (id in on) on.filter { it != id } else on + id

    /** The stack bottom to top, without skins that are no longer installed or repeated. */
    fun usable(on: List<String>, installed: Set<String>): List<String> = on.filter { it in installed }.distinct()

    /** Number of frames in a strip that fits her frame size (frame w x h), or 0 when it doesn't fit. */
    fun frames(sheetW: Int, sheetH: Int, w: Int, h: Int): Int =
        if (w <= 0 || h <= 0 || sheetH != h || sheetW < w || sheetW % w != 0 || sheetW / w > 240) 0 else sheetW / w

    /** Skins to draw, bottom to top: only the newest whole skin counts (an older one would only leak mismatched parts through), accessories all stay. */
    fun effective(stack: List<String>, accessory: Map<String, Boolean>): List<String> {
        val order = stack.distinct()
        val lastWhole = order.indexOfLast { accessory[it] != true }
        return order.filterIndexed { i, id -> accessory[id] == true || i == lastWhole }
    }

    /** Turn [id] on (or off if on). Turning a whole skin on turns the other whole skins off; accessories stay. */
    fun toggleExclusive(on: List<String>, id: String, accessory: Map<String, Boolean>): List<String> {
        if (id in on) return on.filter { it != id }
        val rest = if (accessory[id] == true) on else on.filter { accessory[it] == true }
        return rest + id
    }

    /** How many frames a strip really holds for her frame size, even when the strip was drawn at another height (scaled to her height first). 0 = unusable. */
    fun framesLoose(sheetW: Int, sheetH: Int, w: Int, h: Int): Int {
        if (w <= 0 || h <= 0 || sheetW <= 0 || sheetH <= 0) return 0
        val exact = frames(sheetW, sheetH, w, h); if (exact > 0) return exact
        val n = Math.round(sheetW.toDouble() * h / sheetH / w).toInt()
        return if (n in 1..240) n else 0
    }

    /** Which skin frame to show in her frame [i] of [total] when the skin has [have] frames (the same moment of the loop). */
    fun pick(i: Int, total: Int, have: Int): Int = if (total <= 0 || have <= 0) 0 else (i.toLong() * have / total).toInt().coerceIn(0, have - 1)
}
