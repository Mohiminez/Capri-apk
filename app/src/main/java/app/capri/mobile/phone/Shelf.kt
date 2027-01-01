package app.capri.mobile

// The manga library: series, their chapters, where you stopped. Pure (no Android), unit tested.
object Shelf {
    class Chapter(val id: String, var name: String, var number: Double, var ref: String, var at: Int = 0, var pages: Int = 0, var read: Boolean = false, var translated: Boolean = false, var opened: Long = 0,
                  var found: Long = 0, var mark: Boolean = false, var order: Int = -1)

    /** [source]: "files", "mangadex", "web" or the id of a source from a repository. */
    class Series(val id: String, var title: String, var source: String, var ref: String, var cover: String = "", val chapters: MutableList<Chapter> = ArrayList(), var opened: Long = 0, var fresh: Int = 0,
                 var about: String = "", var author: String = "", var status: String = "", var category: String = "", var mode: String = "", var added: Long = 0, var genre: String = "") {
        val unread get() = chapters.count { !it.read }
    }

    private val chapterWord = "(?:chapters?|chap\\.?|ch\\.?|episode|ep\\.?|الفصل|فصل|الحلقه|الحلقة|第|화|#)"

    /** "Solo Leveling - Chapter 012.cbz" -> ("Solo Leveling", 12.0). The number is -1 when the name has none. */
    fun parseName(file: String): Pair<String, Double> {
        var name = file.substringAfterLast('/').replace(Regex("\\.(cbz|cbr|zip|pdf|jpe?g|png|webp)$", RegexOption.IGNORE_CASE), "")
        name = name.replace('_', ' ').replace(Regex("\\[[^\\]]*\\]|\\([^)]*\\)"), " ").replace(Regex("\\s+"), " ").trim()
        val marked = Regex("(?i)$chapterWord\\s*(\\d+(?:\\.\\d+)?)\\s*(?:화|話|话|章)?").find(name)
        val last = Regex("(\\d+(?:\\.\\d+)?)\\D{0,3}$").find(name)
        val m = marked ?: last
        val number = m?.groupValues?.get(1)?.toDoubleOrNull() ?: -1.0
        val title = (if (m != null) name.substring(0, m.range.first) else name).replace(Regex("(?i)[\\s\\-.,:]*(?:vol(?:ume)?\\.?\\s*\\d+)?[\\s\\-.,:]*$"), "").trim()
        return title to number
    }

    fun chapterNumber(text: String, address: String = ""): Double {
        Regex("(?i)$chapterWord[\\s\\-_/]*(\\d+(?:[.\\-]\\d+)?)").find(text)?.let { return it.groupValues[1].replace('-', '.').toDoubleOrNull() ?: -1.0 }
        Regex("(?i)(?:chapter|chap|ch|ep|episode)[\\-_/=]*(\\d+(?:[.\\-]\\d+)?)").find(address)?.let { return it.groupValues[1].replace('-', '.').toDoubleOrNull() ?: -1.0 }
        return Regex("(\\d+(?:\\.\\d+)?)").find(text)?.groupValues?.get(1)?.toDoubleOrNull() ?: -1.0
    }

    fun label(number: Double) = if (number < 0) "" else if (number == Math.floor(number)) number.toLong().toString() else number.toString()

    /**
     * By number. But where numbers repeat (a second season starting again at 1) or are missing, and the source gave its own order,
     * that order is the true one.
     */
    fun sorted(chapters: List<Chapter>): List<Chapter> {
        val ordered = chapters.isNotEmpty() && chapters.all { it.order >= 0 }
        val unsure = ordered && chapters.size - chapters.map { it.number }.filter { it >= 0 }.distinct().size > chapters.size / 20
        return if (unsure) chapters.sortedBy { it.order } else chapters.sortedWith(compareBy({ if (it.number < 0) Double.MAX_VALUE else it.number }, { it.name }))
    }

    /** [newestFirst] is a source's chapter list as it gave it; each chapter remembers its place, the oldest being 0. */
    fun place(s: Series, newestFirst: List<Chapter>) {
        val places = HashMap<String, Int>()
        for ((i, c) in newestFirst.asReversed().withIndex()) places[key(c.ref)] = i
        // one that left the source keeps the place it had
        for (c in s.chapters) places[key(c.ref)]?.let { c.order = it }
    }

    fun step(s: Series, id: String, by: Int): Chapter? {
        val list = sorted(s.chapters)
        val at = list.indexOfFirst { it.id == id }
        return if (at < 0) null else list.getOrNull(at + by)
    }

    /** Where "continue" goes: the chapter you were last in if unfinished, else the first unread after it, else the first. */
    fun resume(s: Series): Chapter? {
        val list = sorted(s.chapters)
        val last = list.filter { it.opened > 0 }.maxByOrNull { it.opened } ?: return list.firstOrNull { !it.read } ?: list.firstOrNull()
        if (!last.read) return last
        return list.drop(list.indexOf(last) + 1).firstOrNull { !it.read } ?: last
    }

    /** Where chapter [number] is in a list as shown: that number exactly, else the closest; -1 when nothing there is numbered. */
    fun nearest(shown: List<Chapter>, number: Double): Int =
        shown.indices.filter { shown[it].number >= 0 }.minByOrNull { Math.abs(shown[it].number - number) } ?: -1

    /** The next [count] unread chapters from where the reader is, in reading order. */
    fun ahead(s: Series, count: Int): List<Chapter> {
        val from = resume(s) ?: return emptyList()
        val list = sorted(s.chapters)
        return list.drop(list.indexOf(from).coerceAtLeast(0)).filter { !it.read }.take(count)
    }

    /** Adds the chapters that are new (by address); returns how many. */
    fun key(ref: String) = ref.substringBefore('\t')          // extensions keep extra data after a tab, which may change

    /** [byNumber] drops a second copy of a chapter number (another group's upload). */
    fun merge(s: Series, found: List<Chapter>, stamp: Long = 0, byNumber: Boolean = true): Int {
        val fresh = found.associate { key(it.ref) to it.ref }
        for (c in s.chapters) fresh[key(c.ref)]?.let { c.ref = it }
        val have = s.chapters.map { key(it.ref) }.toHashSet()
        val numbers = s.chapters.map { it.number }.filter { it >= 0 }.toHashSet()
        var n = 0
        for (c in found) if (key(c.ref) !in have && (!byNumber || c.number < 0 || c.number !in numbers)) { c.found = stamp; s.chapters.add(c); have.add(key(c.ref)); if (c.number >= 0) numbers.add(c.number); n++ }
        return n
    }

    // ---- the library's views ----

    /** [sort]: "read" (last read), "title", "unread", "added". */
    fun view(all: List<Series>, query: String, category: String, unreadOnly: Boolean, sort: String): List<Series> {
        val q = query.trim().lowercase()
        val kept = all.filter { s -> (q.isEmpty() || q in s.title.lowercase() || q in s.author.lowercase()) && (category.isEmpty() || s.category == category) && (!unreadOnly || s.unread > 0) }
        return when (sort) {
            "title" -> kept.sortedBy { it.title.lowercase() }
            "unread" -> kept.sortedByDescending { it.unread }
            "added" -> kept.sortedByDescending { it.added }
            else -> kept.sortedByDescending { it.opened }
        }
    }

    fun categories(all: List<Series>) = all.map { it.category }.filter { it.isNotEmpty() }.distinct().sorted()

    /** New chapters found by update checks, newest first. */
    fun updates(all: List<Series>, max: Int = 100): List<Pair<Series, Chapter>> =
        all.flatMap { s -> s.chapters.filter { it.found > 0 }.map { s to it } }.sortedWith(compareByDescending<Pair<Series, Chapter>> { it.second.found }.thenByDescending { it.second.number }).take(max)

    /** The last chapter read in each series, latest first. */
    fun history(all: List<Series>): List<Pair<Series, Chapter>> =
        all.mapNotNull { s -> s.chapters.filter { it.opened > 0 }.maxByOrNull { it.opened }?.let { s to it } }.sortedByDescending { it.second.opened }

    fun quote(s: String): String {
        val out = StringBuilder("\"")
        for (c in s) when {
            c == '"' || c == '\\' -> out.append('\\').append(c)
            c == '\n' -> out.append("\\n")
            c < ' ' || c == '\u2028' || c == '\u2029' -> out.append("\\u%04x".format(c.code))
            else -> out.append(c)
        }
        return out.append('"').toString()
    }

    fun toJson(s: Series): String = "{\"id\":" + quote(s.id) + ",\"title\":" + quote(s.title) + ",\"source\":" + quote(s.source) + ",\"ref\":" + quote(s.ref) +
        ",\"cover\":" + quote(s.cover) + ",\"opened\":" + s.opened + ",\"fresh\":" + s.fresh + ",\"about\":" + quote(s.about) + ",\"author\":" + quote(s.author) +
        ",\"status\":" + quote(s.status) + ",\"category\":" + quote(s.category) + ",\"mode\":" + quote(s.mode) + ",\"added\":" + s.added + ",\"genre\":" + quote(s.genre) + ",\"chapters\":[" +
        s.chapters.joinToString(",") { c ->
            "{\"id\":" + quote(c.id) + ",\"name\":" + quote(c.name) + ",\"number\":" + c.number + ",\"ref\":" + quote(c.ref) + ",\"at\":" + c.at + ",\"pages\":" + c.pages +
                ",\"read\":" + c.read + ",\"translated\":" + c.translated + ",\"opened\":" + c.opened + ",\"found\":" + c.found + ",\"mark\":" + c.mark + ",\"order\":" + c.order + "}"
        } + "]}"

    private fun safeId(id: String) = id.isNotEmpty() && id.length <= 80 && id.all { it.isLetterOrDigit() || it == '-' || it == '_' }

    fun fromJson(text: String): Series? {
        val m = ModJson.readObject(text) ?: return null
        val id = m["id"] as? String ?: return null
        if (!safeId(id)) return null               // ids name folders
        fun num(v: Any?) = (v as? Double) ?: 0.0
        val s = Series(id, m["title"] as? String ?: "", m["source"] as? String ?: "files", m["ref"] as? String ?: "", m["cover"] as? String ?: "",
            opened = num(m["opened"]).toLong(), fresh = num(m["fresh"]).toInt(), about = m["about"] as? String ?: "", author = m["author"] as? String ?: "",
            status = m["status"] as? String ?: "", category = m["category"] as? String ?: "", mode = m["mode"] as? String ?: "", added = num(m["added"]).toLong(), genre = m["genre"] as? String ?: "")
        for (c in (m["chapters"] as? List<*>).orEmpty().filterIsInstance<Map<*, *>>()) {
            val cid = c["id"] as? String ?: continue
            if (!safeId(cid)) continue
            s.chapters.add(Chapter(cid, c["name"] as? String ?: "", num(c["number"]), c["ref"] as? String ?: "", num(c["at"]).toInt(), num(c["pages"]).toInt(),
                c["read"] == true, c["translated"] == true, num(c["opened"]).toLong(), num(c["found"]).toLong(), c["mark"] == true, (c["order"] as? Double)?.toInt() ?: -1))
        }
        return s
    }
}
