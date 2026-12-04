package app.capri.mobile

/**
 * Shopping, to-do and plain lists by voice or typing, offline: "add milk to my shopping list", "what's on my list", "remove milk from my list", "clear my to-do list"
 * (and the Arabic forms). Pure: [run] takes the stored text and returns the new stored text and what she says. Stored as lines "list<TAB>item".
 */
object Lists {
    const val SHOPPING = "shopping"; const val TODO = "todo"; const val PLAIN = "list"
    private const val MAX_ITEMS = 50

    sealed class Ask(val list: String) {
        class Add(list: String, val item: String) : Ask(list)
        class Remove(list: String, val item: String) : Ask(list)
        class Show(list: String) : Ask(list)
        class Clear(list: String) : Ask(list)
    }

    private fun kind(w: String?): String = when ((w ?: "").lowercase().removePrefix("ال")) {
        "shopping", "grocery", "groceries", "تسوق", "مشتريات" -> SHOPPING
        "todo", "to-do", "task", "tasks", "مهام", "مهمات" -> TODO
        else -> PLAIN
    }

    private fun cleanItem(s: String) = s.replace(Regex("[\\[\\]|\\t\\n]"), " ").replace(Regex("\\s+"), " ").trim().trim('"', '\'', '.', '،', ',').take(60)

    private val en = "(?:(shopping|grocery|groceries|to-?do|tasks?) )?list"
    private val arName = "(?:ال)?قائمة(?: (?:ال)?(تسوق|مشتريات|مهام|مهمات))?"
    private val my = "(?:my |the |our )?"

    private val enAdd = Regex("^(?:add|put) (.+?) (?:to|on|onto|in) $my$en$", RegexOption.IGNORE_CASE)
    private val enRemove = Regex("^(?:remove|delete|take|cross off|cross|strike) (.+?) (?:off|from|out of) $my$en$", RegexOption.IGNORE_CASE)
    private val enShow = Regex("^(?:what(?:'s| is| do i have) on|what(?:'s| is) in|show|read|read out|open|show me|list) $my$en$", RegexOption.IGNORE_CASE)
    private val enClear = Regex("^(?:clear|empty|wipe|delete|reset) $my$en$", RegexOption.IGNORE_CASE)
    private val arAdd = Regex("^(?:ضيف|ضيفي|اضف|أضف|اضيفي|سجل|سجلي|حط|حطي) (.+?) (?:الى|إلى|في|على) $arName$", RegexOption.IGNORE_CASE)
    private val arRemove = Regex("^(?:شيل|شيلي|احذف|احذفي|امسح|امسحي|الغي|الغِ|اشطب|اشطبي) (.+?) (?:من|عن) $arName$", RegexOption.IGNORE_CASE)
    private val arShow = Regex("^(?:شنو|شو|وش|ايش|إيش|اعرض|اعرضي|وريني|ورّيني|اقرا|اقرأ|اقرأي|قولي) (?:الي |اللي |ما )?(?:(?:في|فيه|على) )?$arName$", RegexOption.IGNORE_CASE)
    private val arClear = Regex("^(?:امسح|امسحي|فضي|فضّي|احذف|احذفي|صفري|صفّري) $arName$", RegexOption.IGNORE_CASE)

    private fun norm(raw: String): String {
        var s = raw.trim().replace('’', '\'').replace(Regex("\\s+"), " ").trimEnd('?', '.', '!', '؟', ' ')
        s = s.replace(Regex("^(?:(?:hey |hi |ok |okay )?(?:capri|كابري)[, ،]*)?(?:please |لو سمحت |ممكن )?", RegexOption.IGNORE_CASE), "")
        s = s.replace(Regex("(?:قايمتي|لستتي|قائمتي|قايمة|لستة|ليستة)"), "قائمة").replace(Regex("(^| )لل(قائمة)"), "$1الى ال$2")
        s = s.replace(Regex("(^| )ل(قائمة)"), "$1الى $2").replace(Regex("(^| )ب(قائمة)"), "$1في $2")
        s = s.replace(Regex("(^| )(?:بال|فال)(قائمة)"), "$1في $2")
        return s
    }

    fun parse(raw: String): Ask? {
        val s = norm(raw)
        if (s.isEmpty() || s.length > 140 || !(s.contains("list", true) || s.contains("قائمة"))) return null
        enAdd.find(s)?.let { val i = cleanItem(it.groupValues[1]); return if (i.isEmpty()) null else Ask.Add(kind(it.groupValues[2]), i) }
        enRemove.find(s)?.let { val i = cleanItem(it.groupValues[1]); return if (i.isEmpty()) null else Ask.Remove(kind(it.groupValues[2]), i) }
        enShow.find(s)?.let { return Ask.Show(kind(it.groupValues[1])) }
        enClear.find(s)?.let { return Ask.Clear(kind(it.groupValues[1])) }
        arAdd.find(s)?.let { val i = cleanItem(it.groupValues[1]); return if (i.isEmpty()) null else Ask.Add(kind(it.groupValues[2]), i) }
        arRemove.find(s)?.let { val i = cleanItem(it.groupValues[1]); return if (i.isEmpty()) null else Ask.Remove(kind(it.groupValues[2]), i) }
        arShow.find(s)?.let { return Ask.Show(kind(it.groupValues[1])) }
        arClear.find(s)?.let { return Ask.Clear(kind(it.groupValues[1])) }
        return null
    }

    // ---- the tag that carries an ask from the matcher to the action ----
    fun tag(a: Ask): String = when (a) {
        is Ask.Add -> "add|${a.list}|${a.item}"; is Ask.Remove -> "remove|${a.list}|${a.item}"
        is Ask.Show -> "show|${a.list}|"; is Ask.Clear -> "clear|${a.list}|"
    }

    fun fromTag(arg: String): Ask? {
        val p = arg.split("|", limit = 3)
        val l = p.getOrElse(1) { PLAIN }.let { if (it == SHOPPING || it == TODO) it else PLAIN }
        val item = cleanItem(p.getOrElse(2) { "" })
        return when (p.getOrNull(0)) {
            "add" -> if (item.isEmpty()) null else Ask.Add(l, item)
            "remove" -> if (item.isEmpty()) null else Ask.Remove(l, item)
            "show" -> Ask.Show(l); "clear" -> Ask.Clear(l); else -> null
        }
    }

    // ---- storage ----
    fun decode(store: String): LinkedHashMap<String, MutableList<String>> {
        val m = LinkedHashMap<String, MutableList<String>>()
        for (line in store.split('\n')) {
            val t = line.indexOf('\t'); if (t <= 0) continue
            val item = line.substring(t + 1).trim(); if (item.isEmpty()) continue
            m.getOrPut(line.substring(0, t)) { ArrayList() }.add(item)
        }
        return m
    }

    fun encode(m: Map<String, List<String>>): String = m.entries.flatMap { (k, v) -> v.map { "$k\t$it" } }.joinToString("\n")

    fun name(list: String, ar: Boolean): String = when (list) {
        SHOPPING -> if (ar) "قائمة التسوق" else "shopping list"
        TODO -> if (ar) "قائمة المهام" else "to-do list"
        else -> if (ar) "القائمة" else "list"
    }

    fun items(store: String, list: String): List<String> = decode(store)[list] ?: emptyList()

    /** Applies the ask. Returns the new stored text and what she says. */
    fun run(store: String, a: Ask, ar: Boolean): Pair<String, String> {
        val m = decode(store)
        val cur = m.getOrPut(a.list) { ArrayList() }
        val nm = name(a.list, ar)
        val say: String = when (a) {
            is Ask.Add -> when {
                cur.any { it.equals(a.item, true) } -> if (ar) "\"${a.item}\" موجود من قبل في $nm." else "\"${a.item}\" is already on your $nm."
                cur.size >= MAX_ITEMS -> if (ar) "$nm ممتلئة ($MAX_ITEMS). شيلي منها شي أول." else "Your $nm is full ($MAX_ITEMS items). Remove something first."
                else -> { cur.add(a.item); if (ar) "ضفت \"${a.item}\" إلى $nm. صار فيها ${cur.size}." else "Added \"${a.item}\" to your $nm. ${cur.size} item${if (cur.size == 1) "" else "s"} now." }
            }
            is Ask.Remove -> {
                val hit = cur.firstOrNull { it.equals(a.item, true) } ?: cur.firstOrNull { it.contains(a.item, true) }
                if (hit == null) { if (ar) "ما لقيت \"${a.item}\" في $nm." else "I couldn't find \"${a.item}\" on your $nm." }
                else { cur.remove(hit); if (ar) "شلت \"$hit\" من $nm." else "Removed \"$hit\" from your $nm." }
            }
            is Ask.Show -> if (cur.isEmpty()) (if (ar) "$nm فاضية." else "Your $nm is empty.")
                else (if (ar) "$nm: " else "Your $nm: ") + cur.withIndex().joinToString(if (ar) "، " else "; ") { (i, s) -> "${i + 1}. $s" }
            is Ask.Clear -> { val n = cur.size; cur.clear(); if (ar) "فضيت $nm ($n)." else "Cleared your $nm ($n removed)." }
        }
        if (cur.isEmpty()) m.remove(a.list)
        return encode(m) to say
    }
}
