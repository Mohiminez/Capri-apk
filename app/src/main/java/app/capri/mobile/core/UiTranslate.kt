package app.capri.mobile

/**
 * The whole interface in any language, made by your own brain. Every English interface string is in assets/ui_strings.txt; the phone
 * sends them in small numbered batches to the brain you already use, checks every answer (placeholders and tags must survive, the length
 * must be sane), and keeps the result in a file. Nothing here talks to the network: it only builds the questions and checks the answers.
 * English and Arabic stay hand-written. Pure logic, tested.
 */
object UiTranslate {
    class Lang(val code: String, val name: String, val native: String, val rtl: Boolean = false)

    val languages = listOf(
        Lang("es", "Spanish", "Español"), Lang("fr", "French", "Français"), Lang("de", "German", "Deutsch"), Lang("it", "Italian", "Italiano"),
        Lang("pt", "Portuguese", "Português"), Lang("ru", "Russian", "Русский"), Lang("uk", "Ukrainian", "Українська"), Lang("pl", "Polish", "Polski"),
        Lang("nl", "Dutch", "Nederlands"), Lang("sv", "Swedish", "Svenska"), Lang("no", "Norwegian", "Norsk"), Lang("da", "Danish", "Dansk"),
        Lang("fi", "Finnish", "Suomi"), Lang("cs", "Czech", "Čeština"), Lang("ro", "Romanian", "Română"), Lang("hu", "Hungarian", "Magyar"),
        Lang("el", "Greek", "Ελληνικά"), Lang("tr", "Turkish", "Türkçe"), Lang("fa", "Persian", "فارسی", true), Lang("ur", "Urdu", "اردو", true),
        Lang("he", "Hebrew", "עברית", true), Lang("ku", "Kurdish (Sorani)", "کوردی", true), Lang("hi", "Hindi", "हिन्दी"), Lang("bn", "Bengali", "বাংলা"),
        Lang("ta", "Tamil", "தமிழ்"), Lang("te", "Telugu", "తెలుగు"), Lang("id", "Indonesian", "Indonesia"), Lang("ms", "Malay", "Bahasa Melayu"),
        Lang("vi", "Vietnamese", "Tiếng Việt"), Lang("th", "Thai", "ไทย"), Lang("zh", "Chinese (Simplified)", "简体中文"), Lang("zh-TW", "Chinese (Traditional)", "繁體中文"),
        Lang("ja", "Japanese", "日本語"), Lang("ko", "Korean", "한국어"), Lang("sw", "Swahili", "Kiswahili"), Lang("af", "Afrikaans", "Afrikaans"),
        Lang("bg", "Bulgarian", "Български"), Lang("sr", "Serbian", "Српски"), Lang("hr", "Croatian", "Hrvatski"), Lang("sk", "Slovak", "Slovenčina"),
        Lang("lt", "Lithuanian", "Lietuvių"), Lang("lv", "Latvian", "Latviešu"), Lang("et", "Estonian", "Eesti"), Lang("tl", "Filipino", "Filipino")
    )

    fun byCode(code: String) = languages.firstOrNull { it.code == code }

    const val MAX_ITEMS = 40
    const val MAX_CHARS = 3000
    const val NL = "\u23CE"        // a line break inside one string travels as this sign

    /** assets/ui_strings.txt: one string per line, \n and \\ escaped. */
    fun parseList(text: String): List<String> = text.lines().filter { it.isNotBlank() }.map { unescape(it) }.distinct()

    private fun unescape(s: String): String { val sb = StringBuilder(); var i = 0
        while (i < s.length) { val c = s[i]; if (c == '\\' && i + 1 < s.length) { sb.append(if (s[i + 1] == 'n') '\n' else s[i + 1]); i += 2 } else { sb.append(c); i++ } }
        return sb.toString() }

    /** Strings still to translate, in small batches (by count and by size). Already translated ones are skipped. */
    fun batches(all: List<String>, done: Map<String, String>): List<List<String>> {
        val out = ArrayList<List<String>>(); var cur = ArrayList<String>(); var chars = 0
        for (s in all) {
            if (done.containsKey(s)) continue
            if (cur.isNotEmpty() && (cur.size >= MAX_ITEMS || chars + s.length > MAX_CHARS)) { out.add(cur); cur = ArrayList(); chars = 0 }
            cur.add(s); chars += s.length
        }
        if (cur.isNotEmpty()) out.add(cur)
        return out
    }

    fun prompt(lang: Lang, items: List<String>): String {
        val sb = StringBuilder()
        sb.append("Translate these user-interface strings of a phone app from English into ${lang.name} (${lang.native}).\n")
        sb.append("Rules: keep the same numbers. Output one line per string, exactly like  N|translation  and nothing else (no comments, no code block).\n")
        sb.append("Keep untranslated: brand and product names (Capri, Gemini, Groq, Claude, OpenAI, Discord, Spotify...), numbers, %s %d, {braces}, [[tags]], emoji and symbols.\n")
        sb.append("Keep the tone short and natural, like buttons and settings. Where the English is ALL CAPS and the language has capitals, keep it in capitals. $NL means a line break, keep it.\n\n")
        items.forEachIndexed { i, s -> sb.append(i + 1).append('|').append(s.replace("\n", NL)).append('\n') }
        return sb.toString()
    }

    /** The checked translations of one reply: only lines whose number is in range and whose text passes [ok]. */
    fun parse(reply: String, items: List<String>): Map<String, String> {
        val out = LinkedHashMap<String, String>()
        for (line in reply.lines()) {
            val l = line.trim().removePrefix("```").trim()
            val bar = l.indexOf('|'); if (bar < 1) continue
            val n = l.substring(0, bar).trim().toIntOrNull() ?: continue
            if (n < 1 || n > items.size) continue
            val en = items[n - 1]
            val tr = l.substring(bar + 1).trim().replace(NL, "\n")
            if (ok(en, tr)) out[en] = tr
        }
        return out
    }

    private val tokenRe = Regex("%[sdf]|%\\d\\$[sd]|\\{[a-zA-Z0-9_]+\\}|\\[\\[[^\\]]*\\]]")

    /** A translation is accepted only if it kept every placeholder and tag and its length is believable. */
    fun ok(en: String, tr: String): Boolean {
        if (tr.isBlank()) return false
        val a = tokenRe.findAll(en).map { it.value }.sorted().toList(); val b = tokenRe.findAll(tr).map { it.value }.sorted().toList()
        if (a != b) return false
        if (tr.length > en.length * 5 + 20) return false
        if (en.length >= 12 && tr.length < en.length / 8) return false
        if (tr.contains("N|") && tr.length > 60 && tr.startsWith("1|")) return false
        return true
    }

    // ---- the saved file: key TAB value, with \t \n \\ escaped ----
    fun encode(m: Map<String, String>): String = m.entries.joinToString("\n") { esc(it.key) + "\t" + esc(it.value) }
    fun decode(text: String): Map<String, String> {
        val out = HashMap<String, String>()
        for (l in text.lines()) { val t = l.indexOf('\t'); if (t > 0) out[unesc(l.substring(0, t))] = unesc(l.substring(t + 1)) }
        return out
    }
    private fun esc(s: String) = s.replace("\\", "\\\\").replace("\t", "\\t").replace("\n", "\\n")
    private fun unesc(s: String): String { val sb = StringBuilder(); var i = 0
        while (i < s.length) { val c = s[i]; if (c == '\\' && i + 1 < s.length) { sb.append(when (s[i + 1]) { 'n' -> '\n'; 't' -> '\t'; else -> s[i + 1] }); i += 2 } else { sb.append(c); i++ } }
        return sb.toString() }

    fun percent(done: Int, total: Int) = if (total <= 0) 100 else (done * 100 / total).coerceIn(0, 100)
}
