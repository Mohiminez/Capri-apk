package app.capri.mobile

// The TOOLS grid of the Mainframe: what exists on a phone, where each tile goes, and how the grid is filtered and sorted. Pure, tested.
object MfTools {
    class Tool(val id: String, val cat: String, val glyph: String, val en: String, val ar: String, val go: String, val sectionEn: String = "", val sectionAr: String = "")

    val cats = listOf("ALL", "DO", "PLAY", "MAKE", "HER")
    val catAr = listOf("الكل", "سوّي", "العب", "اصنع", "هي")
    /** `set:` names, in the order of the old settings pages 1, 2, 3, 4, 5, 6 */
    val sections = listOf("BRAIN", "VOICE", "HER", "PLAY", "HANDS", "MORE")

    val all = listOf(
        Tool("chat", "DO", "\u2709", "Chat", "المحادثة", "act:Chat"),
        Tool("hands", "DO", "\u270B", "Her hands", "يدينها", "set:HANDS", "ACCESSIBILITY", "صلاحية الوصول"),
        Tool("watch", "DO", "\u25C9", "Watching", "المراقبة", "set:HANDS", "WATCHING", "المراقبة"),
        Tool("translate", "DO", "\u21C4", "Translate", "الترجمة", "set:HANDS", "TRANSLATE STORY GAMES", "ترجمة ألعاب القصص"),
        Tool("manga", "DO", "\u25A4", "Manga library", "مكتبة المانجا", "act:Shelf"),
        Tool("browser", "DO", "\u2318", "Browser", "المتصفح", "act:Browser"),
        Tool("security", "DO", "\u26E8", "Security", "الأمان", "act:Security"),
        Tool("guide", "DO", "?", "Guide", "الدليل", "act:Guide"),
        Tool("lite", "DO", "\u26A1", "Lite mode", "الوضع الخفيف", "set:MORE", "LITE MODE", "الوضع الخفيف"),
        Tool("chess", "PLAY", "\u265E", "Chess", "الشطرنج", "act:Chess"),
        Tool("games", "PLAY", "\u25B6", "Games", "الألعاب", "act:Games"),
        Tool("forYou", "PLAY", "\u2301", "Play for me", "تلعب عني", "set:PLAY", "PLAYING FOR YOU", "تلعب عنك"),
        Tool("clips", "PLAY", "\u23FA", "Game clips", "مقاطع الألعاب", "set:PLAY", "GAME CLIPS", "مقاطع الألعاب"),
        Tool("write", "MAKE", "\u270E", "Write", "الكتابة", "act:Write"),
        Tool("alerts", "DO", "\u25B2", "Alerts", "التنبيهات", "set:MORE", "WEBSITE ALERTS", "تنبيهات المواقع"),
        Tool("miniapps", "MAKE", "\u25A3", "Mini apps", "تطبيقات مصغّرة", "set:MORE", "MINI APPS", "التطبيقات المصغّرة"),
        Tool("webtools", "MAKE", "\u2692", "Web tools", "أدوات الويب", "set:MORE", "MY WEB TOOLS", "أدواتي (ويب)"),
        Tool("code", "MAKE", "\u2328", "Coding", "البرمجة", "set:MORE", "CODING MODE (project folder)", "وضع البرمجة (مجلد مشروع)"),
        Tool("commands", "MAKE", "\u00BB", "My commands", "أوامري", "set:MORE", "YOUR OWN COMMANDS", "أوامرك الخاصة"),
        Tool("mods", "MAKE", "\u2756", "Mods", "المودات", "tab:mods"),
        Tool("room", "HER", "\u2302", "Her room", "غرفتها", "act:Room"),
        Tool("memory", "HER", "\u2630", "Memory", "الذاكرة", "act:Memory"),
        Tool("calls", "HER", "\u260E", "Voice", "الصوت", "tab:calls"),
        Tool("brain", "HER", "\u2726", "Brain", "العقل", "set:BRAIN", "PROVIDER", "المزوّد"),
        Tool("look", "HER", "\u263A", "Her look", "شكلها", "set:HER", "HER LOOK", "شكلها"),
        Tool("colors", "HER", "\u25D0", "Her colours", "ألوانها", "set:HER", "HER COLORS", "ألوانها"),
        Tool("life", "HER", "\u2665", "Her life", "حياتها", "set:HER", "HER LIFE", "حياتها"),
        Tool("sounds", "HER", "\u266A", "Sounds", "الأصوات", "set:HER", "SOUNDS", "الأصوات"))

    fun parseUse(s: String): Map<String, Int> = s.split(',').mapNotNull { p ->
        val k = p.substringBefore(':'); val n = p.substringAfter(':', "").toIntOrNull()
        if (k.isEmpty() || n == null) null else k to n
    }.toMap()

    fun used(s: String, id: String): String {
        val m = LinkedHashMap(parseUse(s))
        m[id] = ((m[id] ?: 0) + 1).coerceAtMost(1_000_000)
        return m.entries.joinToString(",") { it.key + ":" + it.value }
    }

    /** sort: 0 by category, 1 A to Z, 2 most used */
    fun pinned(pins: String, id: String) = id in pins.split(',')

    fun togglePin(pins: String, id: String): String {
        val now = pins.split(',').filter { it.isNotEmpty() }
        return (if (id in now) now - id else now + id).joinToString(",")
    }

    fun list(cat: Int, sort: Int, use: String, arabic: Boolean, pins: String = ""): List<Tool> {
        val c = cats.getOrElse(cat) { "ALL" }
        val base = if (c == "ALL") all else all.filter { it.cat == c }
        val sorted = when (sort) {
            1 -> base.sortedBy { if (arabic) it.ar else it.en.lowercase() }
            2 -> parseUse(use).let { m -> base.sortedByDescending { m[it.id] ?: 0 } }
            else -> base.sortedBy { cats.indexOf(it.cat) }
        }
        return sorted.sortedByDescending { pinned(pins, it.id) }
    }
}
