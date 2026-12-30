package app.capri.mobile

/** "Quiz me on X": the request, the questions from the brain, the answers and the score. Pure. */
object Quiz {
    class Request(val topic: String, val count: Int)
    class Question(val q: String, val options: List<String>, val answer: Int, val why: String)

    private val en = Regex("^(?:(?:hey )?capri[, ]+)?(?:quiz me|test me|give me a quiz)(?: (?:on|about))? (.+)$", RegexOption.IGNORE_CASE)
    private val ar = Regex("^(?:يا ?)?(?:كابري[،, ]+)?(?:اختبرني|امتحني|امتحنّي|سوي لي (?:اختبار|كويز)|سويلي (?:اختبار|كويز)|كويز)(?: (?:في|عن|ب))? (.+)$")
    private val howMany = Regex("[,،]?\\s*\\b?([0-9٠-٩]{1,2})\\s*(?:questions?|سؤال|أسئلة|اسئلة|أسئله|اسئله)\\s*$", RegexOption.IGNORE_CASE)

    private fun digits(s: String) = s.map { if (it in '٠'..'٩') '0' + (it - '٠') else it }.joinToString("")

    fun request(text: String): Request? {
        val t = text.trim().trimEnd('.', '!', '?', '؟')
        if (t.length > 200) return null
        var topic = (en.matchEntire(t) ?: ar.matchEntire(t))?.groupValues?.get(1)?.trim() ?: return null
        var count = 5
        howMany.find(topic)?.let { m -> count = digits(m.groupValues[1]).toInt().coerceIn(1, 15); topic = topic.removeRange(m.range).trim().trimEnd(',', '،').trim() }
        return if (topic.isEmpty()) null else Request(topic, count)
    }

    const val SYSTEM = "You write quizzes. Reply with JSON only, no other text."

    fun prompt(r: Request, arabic: Boolean): String =
        "Write ${r.count} multiple choice questions about: ${r.topic}. Language: ${if (arabic) "Arabic" else "the language of the topic"}. " +
        "Reply with exactly this JSON array and nothing else: [{\"q\":\"question\",\"o\":[\"four\",\"different\",\"short\",\"options\"],\"a\":0,\"w\":\"one line saying why\"}] where a is the index of the right option. Check that every answer is correct."

    /** the questions that are well formed; a bad one is left out */
    fun parse(reply: String, max: Int = 15): List<Question> {
        val from = reply.indexOf('['); val to = reply.lastIndexOf(']')
        if (from < 0 || to <= from) return emptyList()
        val list = try { ModJson.Reader(reply.substring(from, to + 1)).value() as? List<*> } catch (e: Exception) { null } ?: return emptyList()
        val out = ArrayList<Question>()
        for (x in list) {
            val m = x as? Map<*, *> ?: continue
            val q = (m["q"] as? String)?.trim().orEmpty()
            val o = (m["o"] as? List<*>)?.map { it?.toString()?.trim().orEmpty() } ?: continue
            val a = (m["a"] as? Number)?.toInt() ?: continue
            if (q.isEmpty() || o.size != 4 || o.any { it.isEmpty() } || o.map { it.lowercase() }.toSet().size != 4 || a !in 0..3) continue
            out.add(Question(q, o, a, (m["w"] as? String)?.trim().orEmpty()))
            if (out.size >= max) break
        }
        return out
    }

    private val stop = setOf("stop", "quit", "exit", "cancel", "stop quiz", "end quiz", "وقف", "خلاص", "بس", "انهي", "إنهاء", "الغاء", "إلغاء", "وقف الاختبار")

    fun stops(text: String) = text.trim().trimEnd('.', '!').lowercase() in stop

    /** which option [text] means, or null. The option's own words win, so a question about letters or numbers works. */
    fun choice(text: String, options: List<String>): Int? {
        val t = text.trim().trimEnd('.', '!', ')', '؟', '?').trimStart('(').lowercase()
        if (t.isEmpty()) return null
        val words = options.indexOfFirst { it.trimEnd('.').lowercase() == t }
        if (words >= 0) return words
        val w = digits(t).removePrefix("answer ").removePrefix("option ").removePrefix("الجواب ").removePrefix("رقم ").trim()
        for (list in listOf(listOf("a", "b", "c", "d"), listOf("1", "2", "3", "4"), listOf("أ", "ب", "ج", "د"))) {
            val i = list.indexOf(if (w == "ا") "أ" else w)
            if (i >= 0) return i
        }
        return null
    }

    class Session(val questions: List<Question>, private val arabic: Boolean) {
        var index = 0; private set
        var score = 0; private set
        val over get() = index >= questions.size
        private fun t(en: String, ar: String) = if (arabic) ar else en
        private val letters = if (arabic) listOf("أ", "ب", "ج", "د") else listOf("A", "B", "C", "D")

        fun ask(): String {
            val q = questions[index]
            return "${index + 1}/${questions.size}  ${q.q}\n" + q.options.mapIndexed { i, o -> "${letters[i]}) $o" }.joinToString("\n")
        }

        fun summary(): String = t("Score: $score of $index.", "النتيجة: $score من $index.") + when {
            index == 0 -> ""
            score == index -> t(" Flawless.", " ولا غلطة.")
            score * 2 >= index -> t(" Not bad.", " مو بطالة.")
            else -> t(" We can go again.", " نعيدها مرة ثانية.")
        }

        /** the reply to an answer, or null when [text] is not one (the quiz stays where it is) */
        fun answer(text: String): String? {
            if (over) return null
            if (stops(text)) { val s = t("Quiz stopped. ", "وقفنا الاختبار. ") + summary(); index = questions.size; return s }
            val q = questions[index]
            val c = choice(text, q.options) ?: return null
            val right = c == q.answer
            if (right) score++
            index++
            val said = if (right) t("Right.", "صح.") else t("No. It's ", "غلط. الجواب ") + letters[q.answer] + ") " + q.options[q.answer]
            val why = if (q.why.isEmpty()) "" else " " + q.why
            return said + why + "\n\n" + (if (over) summary() else ask())
        }
    }
}
