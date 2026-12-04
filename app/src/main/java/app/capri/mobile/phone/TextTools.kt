package app.capri.mobile

/**
 * "Capri tools" in the text-selection menu of every app: select words anywhere (a message, a web page, a post), tap Capri tools, and pick what to do:
 * translate, explain, summarise, fix the writing, shorten, make it polite or friendly, or write a reply. In a text box the answer can replace what you selected.
 * The prompts and the tidying of the answer live here so they can be unit tested.
 */
object TextTools {
    class Tool(val id: String, val en: String, val ar: String, val writes: Boolean)   // writes: the result can replace the selection

    val all = listOf(
        Tool("translate", "Translate", "ترجم", true),
        Tool("explain", "Explain what it means", "اشرح معناه", false),
        Tool("summarize", "Summarise", "لخّص", false),
        Tool("fix", "Fix spelling and grammar", "صحّح الإملاء والنحو", true),
        Tool("shorter", "Make it shorter", "اختصره", true),
        Tool("polite", "Make it polite and professional", "خله مؤدب ورسمي", true),
        Tool("casual", "Make it friendly and casual", "خله ودّي وعفوي", true),
        Tool("gulf", "Rewrite in Gulf / Iraqi Arabic", "اكتبه بالخليجي / العراقي", true),
        Tool("reply", "Write a reply to it", "اكتب رد عليه", true))

    fun byId(id: String) = all.firstOrNull { it.id == id }

    private fun task(id: String, target: String, ui: String): String = when (id) {
        "translate" -> "Translate the text into $target. Keep names, numbers, links and emojis as they are. Natural, not word for word."
        "explain" -> "Explain what the text means in simple $ui, in at most 3 short sentences. If it is slang, a saying or a short phrase, say what it really means and when it is used."
        "summarize" -> "Summarise the text in $ui in at most 3 short sentences."
        "fix" -> "Fix the spelling, grammar and punctuation. Keep the same language, meaning, tone and layout. Change nothing else."
        "shorter" -> "Make the text shorter and clearer. Same language, same meaning."
        "polite" -> "Rewrite the text polite and professional. Same language, same meaning."
        "casual" -> "Rewrite the text friendly and casual, like a message to a friend. Same language, same meaning."
        "gulf" -> "Rewrite the text in natural colloquial Gulf / Iraqi Arabic, the way a friend would say it. Same meaning."
        "reply" -> "The text is a message someone sent. Write a short, natural reply to it, in the same language as the message."
        else -> "Help with the text."
    }

    /** The whole request for the brain; [target] is the language to translate into, [ui] the language to explain in. */
    fun prompt(id: String, text: String, target: String, ui: String): String =
        "(One task on this text, no chat. ${task(id, target, ui)}\nText:\n\"\"\"\n${text.trim().take(4000)}\n\"\"\"\n" +
            "Reply with ONLY the result text: no quotes around it, no title, no explanation, no tags.)"

    /** The answer without wrapping quotes, code fences, tags or a chatty first line. */
    fun clean(reply: String?): String {
        var r = (reply ?: "").replace(Regex("\\[\\[.*?]]"), "").replace("```", "").trim()
        val lines = r.lines().toMutableList()
        if (lines.size > 1 && Regex("^(here|sure|okay|ok|certainly|of course|تفضل|أكيد|اكيد|طبعا|حاضر)\\b.{0,80}:\\s*$", RegexOption.IGNORE_CASE).matches(lines[0].trim())) { lines.removeAt(0); r = lines.joinToString("\n").trim() }
        val pairs = listOf('"' to '"', '“' to '”', '«' to '»', '\'' to '\'')
        for ((a, b) in pairs) if (r.length >= 2 && r.first() == a && r.last() == b && r.count { it == a } <= 2) { r = r.substring(1, r.length - 1).trim(); break }
        return r
    }

    /** When the text is already in the target language, translate it the other way (Arabic text with Arabic as target goes to English, and the reverse). */
    fun otherTarget(target: String): String = if (target == "en") "ar" else "en"
}
