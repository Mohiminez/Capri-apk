package app.capri.mobile

/**
 * Live translation of story games and visual novels. Say "translate" / "ترجم" (or "translate the game to Arabic") and she reads the story text on
 * your screen, translates only what is new, and shows it neatly: one line per speaker, "Name: translation", never menus or buttons.
 * Pure rules here (parsing, what counts as new text, how the model is asked, how its answer is tidied); the loop lives in CapriService.
 */
object Translate {
    const val LOOK_SECONDS = 3
    const val MAX_MINUTES = 120
    const val MAX_LINES = 6
    const val MAX_CHARS = 460
    const val MAX_ASK_CHARS = 1500

    enum class Mode { ON, ONCE, OFF, AUTO_ADD, AUTO_REMOVE, AREA, MANGA, MANGA_OFF }
    class Cmd(val mode: Mode, val lang: String?)

    private fun norm(s: String): String = s.trim().lowercase()
        .replace(Regex("[\\u064B-\\u0652\\u0640]"), "")
        .replace('أ', 'ا').replace('إ', 'ا').replace('آ', 'ا').replace('ى', 'ي').replace('ة', 'ه')
        .replace('’', ' ').replace("'", " ").replace(Regex("[?.!؟,،]"), " ").replace(Regex("\\s+"), " ").trim()

    private val langs = linkedMapOf(
        "Arabic" to listOf("arabic", "عربي", "العربي", "العربيه", "عربيه", "بالعربي", "بالعربيه"),
        "English" to listOf("english", "انجليزي", "الانجليزي", "الانجليزيه", "انجليزيه", "بالانجليزي", "بالانجليزيه", "انكليزي", "الانكليزي"),
        "French" to listOf("french", "فرنسي", "الفرنسي", "الفرنسيه", "فرنسيه"),
        "Spanish" to listOf("spanish", "اسباني", "الاسباني", "الاسبانيه", "اسبانيه"),
        "German" to listOf("german", "الماني", "الالماني", "الالمانيه", "المانيه"),
        "Turkish" to listOf("turkish", "تركي", "التركي", "التركيه", "تركيه"),
        "Russian" to listOf("russian", "روسي", "الروسي", "الروسيه", "روسيه"),
        "Japanese" to listOf("japanese", "ياباني", "الياباني", "اليابانيه", "يابانيه"),
        "Korean" to listOf("korean", "كوري", "الكوري", "الكوريه", "كوريه"),
        "Chinese" to listOf("chinese", "صيني", "الصيني", "الصينيه", "صينيه"),
        "Persian" to listOf("persian", "farsi", "فارسي", "الفارسي", "الفارسيه", "فارسيه"),
        "Kurdish" to listOf("kurdish", "كردي", "الكردي", "الكرديه", "كرديه"),
        "Hindi" to listOf("hindi", "هندي", "الهندي", "الهنديه", "هنديه"),
        "Italian" to listOf("italian", "ايطالي", "الايطالي", "الايطاليه", "ايطاليه"),
        "Portuguese" to listOf("portuguese", "برتغالي", "البرتغالي", "البرتغاليه", "برتغاليه"))

    private fun langOf(w: String): String? { for ((name, forms) in langs) if (w in forms || ("ب$w" in forms)) return name; return null }

    private val langAlt = langs.values.flatten().joinToString("|") { Regex.escape(it) }
    private val enTarget = "(?: (?:to|into|in) ($langAlt))?"
    private val arTarget = "(?: (?:الى|ل|لل|ب|بال|الي|على)? ?($langAlt))?"

    private val enOn = Regex("^(?:capri )?(?:please )?(?:(?:auto |live |keep )?translat(?:e|ing)|start translating|turn on (?:auto )?translat(?:ion|e))(?: for me)?(?: (?:my|the|this|that|all|everything on|everything in))?(?: (?:screen|game|story|dialogue|dialog|text|subtitles|subs|conversation|chat|everything|it))?(?: for me)?(?: (?:as i play|automatically|live|continuously|while i play|while i read))?$enTarget(?: for me)?$")
    private val enOnce = Regex("^(?:capri )?(?:please )?translate (?:what s on |what is on |what you see on )?(?:my |the |this )?(?:screen|text|page|dialogue|dialog) (?:once|now|just once|one time)$|^(?:capri )?(?:please )?translate (?:this|that|it) (?:once|now|just once)$|^(?:capri )?(?:please )?translate (?:what s on |what is on )(?:my |the )?screen$")
    private val enOff = Regex("^(?:capri )?(?:please )?(?:stop|end|quit|cancel|turn off|no more) (?:the )?(?:auto )?(?:translat(?:ing|ion|e)|live translat(?:ing|ion))$|^that s enough translat(?:ing|ion)$")
    private val arOn = Regex("^(?:يا كابري )?(?:ترجم|ترجمي|ترجملي|ترجم لي|ترجمي لي|ابدا الترجمه|ابدي الترجمه|شغل الترجمه|شغلي الترجمه|فعل الترجمه|ابي ترجمه|ابغى ترجمه|ابغي ترجمه)(?: لي)?(?: (?:كل شي|كل شيء|الكل|الشاشه|شاشتي|اللعبه|لعبتي|القصه|الحوار|الكلام|الكتابه|النص|النصوص|الترجمه|هذا|هاي|هذي|الاحداث|المحادثه))?(?: (?:تلقائي|تلقائيا|اوتوماتيك|مباشر|لحظي|اول باول|اول بااول))?$arTarget(?: (?:تلقائي|تلقائيا|اوتوماتيك|مباشر|لحظي))?$|^(?:ترجمه|الترجمه) (?:تلقائيه|اوتوماتيكيه|مباشره|لحظيه)$arTarget$")
    private val arOnce = Regex("^(?:ترجم|ترجمي|ترجملي|ترجم لي)(?: لي)? (?:الشاشه|شاشتي|الي على الشاشه|اللي على الشاشه|هذا|هاي|هذي|النص|الصفحه) (?:بس |مره وحده |هالمره |الان |الحين )(?:مره وحده|هالمره|الان|الحين)?$|^(?:ترجم|ترجمي|ترجملي|ترجم لي)(?: لي)? (?:هذا|الشاشه|هاي|هذي|النص) (?:مره وحده|هالمره|الان|الحين|بس)$")
    private val arOff = Regex("^(?:وقف|وقفي|اطفي|طفي|ايقاف|اوقف|بس|كافي|الغي|الغي ال|انهي)(?: عن)? ?(?:ال)?(?:ترجمه|ترجمه تلقائيه|الترجمه التلقائيه|ترجمه الشاشه)$|^(?:وقف|وقفي|بس) (?:ترجمه|ترجم)(?: لي)?$|^(?:ما ابي|ما ابغى|مب لازم|لا) (?:ترجمه|ترجم)(?: بعد)?$")

    // "always translate this game": she then starts by herself whenever that app is on screen, with no word from you
    private val enAutoAdd = Regex("^(?:capri )?(?:please )?(?:always|automatically|every time) translat(?:e|ing) (?:this|the|my) (?:app|game|story|one)(?: (?:always|automatically|every time))?(?: (?:to|into|in) [a-z]+)?$|^(?:capri )?(?:please )?translat(?:e|ing) (?:this|the) (?:app|game|story|one) (?:always|automatically|every time|by itself|on its own)(?: (?:to|into|in) [a-z]+)?$|^(?:capri )?(?:please )?(?:remember to |keep )translat(?:e|ing) (?:this|the) (?:app|game)$")
    private val enAutoRemove = Regex("^(?:capri )?(?:please )?(?:stop|don t|do not|no more) (?:auto |always |automatically )?translat(?:e|ing) (?:this|the) (?:app|game|story|one) (?:always|automatically|every time|by itself|on its own)$|^(?:capri )?(?:please )?(?:stop|don t|do not) (?:always|auto|automatically) translat(?:e|ing)(?: (?:this|the) (?:app|game))?$|^(?:capri )?forget (?:auto )?translat(?:e|ing|ion) (?:for )?(?:this|the) (?:app|game)$")
    private val arAutoAdd = Regex("^(?:يا كابري )?(?:ترجم|ترجمي|ترجملي|ترجم لي)(?: لي)? (?:هذي|هذا|هاي|هالتطبيق|هالله?عبه|هذه) ?(?:اللعبه|اللعبة|التطبيق|القصه|لعبه|تطبيق)? ?(?:دايما|دائما|كل مره|تلقائي|تلقائيا|لحالك|من نفسك|اوتوماتيك)(?: (?:الى|ل|لل|بال|ب)?[ء-ي]+)?$|^(?:دايما|دائما|كل مره) (?:ترجم|ترجمي|ترجملي) (?:هذي|هذا|هاي|هالتطبيق|هاللعبه) ?(?:اللعبه|التطبيق|القصه)?$")
    private val arAutoRemove = Regex("^(?:لا|ما) (?:تترجم|تترجمي|ابي تترجم|ابغى تترجم) (?:هذي|هذا|هاي|هالتطبيق|هاللعبه) ?(?:اللعبه|التطبيق|القصه)? ?(?:دايما|دائما|تلقائي|تلقائيا|لحالك|من نفسك|بعد)$|^(?:وقف|وقفي|الغي|الغي لي) (?:الترجمه التلقائيه|ترجمه تلقائيه) (?:لهذي|لهذا|لهاي|ل?هالتطبيق|ل?هاللعبه|لهذي اللعبه|لهذا التطبيق)$|^(?:انسي|انسى) (?:الترجمه|ترجمه) (?:لهذي|لهذا|لهاي) ?(?:اللعبه|التطبيق)?$")

    // "translate only the bottom": reads just that part of the screen (faster, ignores the HUD), remembered for this game
    private val enArea = Regex("^(?:capri )?(?:please )?translate (?:only |just )?(?:the )?(bottom|lower|top|upper|middle|centre|center)(?: (half|third|part|band|area))?(?: of (?:the |my )?screen)?$")
    private val enAreaAll = Regex("^(?:capri )?(?:please )?translate (?:the )?(?:whole|entire|full) screen$|^(?:capri )?(?:please )?translate (?:the )?screen (?:fully|completely)$")
    private val arArea = Regex("^(?:ترجم|ترجمي|ترجملي|ترجم لي)(?: لي)? (?:بس |فقط )?(?:الجزء |النص |القسم )?(السفلي|التحتاني|الاسفل|تحت|العلوي|الفوقاني|الاعلى|فوق|الاوسط|الوسط|النص)(?: من الشاشه)?$")
    private val arAreaAll = Regex("^(?:ترجم|ترجمي|ترجملي|ترجم لي)(?: لي)? (?:كل الشاشه|الشاشه كلها|الشاشه كامله|كامل الشاشه)$")

    /** What a spoken or typed request means, or null when it is not about screen translation (so "translate hello to French" goes to the brain as usual). */
    fun parse(raw: String): Cmd? {
        val t = norm(raw)
        if (t.isEmpty() || t.length > 90) return null
        if (enAreaAll.matches(t) || arAreaAll.matches(t)) return Cmd(Mode.AREA, "0")
        enArea.find(t)?.let { m -> val w = m.groupValues[1]; val part = m.groupValues[2]
            return Cmd(Mode.AREA, when (w) { "bottom", "lower" -> if (part == "third") "2" else "1"; "top", "upper" -> "3"; else -> "4" }) }
        arArea.find(t)?.let { m -> return Cmd(Mode.AREA, when (m.groupValues[1]) { "السفلي", "التحتاني", "الاسفل", "تحت" -> "1"; "العلوي", "الفوقاني", "الاعلى", "فوق" -> "3"; else -> "4" }) }
        if (enAutoAdd.matches(t) || arAutoAdd.matches(t)) return Cmd(Mode.AUTO_ADD, langIn(t))
        if (enAutoRemove.matches(t) || arAutoRemove.matches(t)) return Cmd(Mode.AUTO_REMOVE, null)
        if (mangaOff.matches(t)) return Cmd(Mode.MANGA_OFF, null)
        if (enManga.matches(t) || arManga.matches(t)) return Cmd(Mode.MANGA, langIn(t))
        if (enOff.matches(t) || arOff.matches(t)) return Cmd(Mode.OFF, null)
        (enOnce.matches(t) || arOnce.matches(t)).let { if (it) return Cmd(Mode.ONCE, langIn(t)) }
        val m = enOn.find(t) ?: arOn.find(t) ?: return null
        val lang = m.groupValues.drop(1).firstOrNull { it.isNotEmpty() }?.let { langOf(it) }
        return Cmd(Mode.ON, lang)
    }

    private fun langIn(t: String): String? { for ((name, forms) in langs) if (forms.any { Regex("(^| )" + Regex.escape(it) + "( |$)").containsMatchIn(t) }) return name; return null }

    // the floating manga / manhwa button ([norm] already folded the Arabic letters)
    private val comicEn = "(?:manga|manhwa|manhua|webtoons?|comics?)"
    private val comicAr = "(?:ال)?(?:مانجا|مانغا|مانهوا|مانها|مانهو|ويبتون|كوميك|كوميكس)"
    private val enManga = Regex("^(?:capri )?(?:please )?(?:(?:translate|start translating) (?:my |the |this |a )?$comicEn(?: for me)?|(?:open |start |turn on )?(?:the )?$comicEn (?:translator|translation|mode)(?: on)?)$enTarget$")
    private val arManga = Regex("^(?:يا كابري )?(?:(?:ابي |ابغي |اريد )?(?:ترجم|ترجمي|ترجملي|ترجم لي|ترجمه|مترجم)(?: لي)?(?: (?:هذا|هاي|هذي))? $comicAr|(?:شغل|شغلي|افتح|افتحي) (?:مترجم|ترجمه) $comicAr)$arTarget$")
    private val mangaOff = Regex("^(?:capri )?(?:please )?(?:stop|close|turn off|quit|end) (?:the )?$comicEn (?:translator|translation|mode|button)$|^(?:وقف|وقفي|اطفي|طفي|سكر|سكري|سد|اغلق) (?:(?:مترجم|ترجمه|زر) $comicAr|زر الترجمه)$")

    /** Her default target when you did not name one: your own language. */
    fun defaultTarget(arabicApp: Boolean) = if (arabicApp) "Arabic" else "English"

    // ---- what is new on the screen ----
    fun key(line: String) = line.lowercase().replace(Regex("[^\\p{L}\\p{N}]+"), " ").trim()

    /** Lines of [lines] not in [seen] yet and worth translating (not a bare number, a price, a time, a button label). Adds them to [seen]. */
    fun fresh(seen: MutableSet<String>, lines: List<String>): List<String> {
        val out = ArrayList<String>()
        for (raw in lines) {
            val l = raw.trim().replace(Regex("\\s+"), " ")
            if (l.length < 4) continue
            val k = key(l)
            if (k.length < 4 || k.all { it.isDigit() || it == ' ' }) continue
            if (k.split(' ').size < 2 && l.length < 12) continue      // one short word: a button or a label
            if (k in seen || Fuzzy.find(seen, k) != null) continue      // the same line read a little differently is not new
            seen.add(k)
            out.add(l)
        }
        if (seen.size > 400) { val it = seen.iterator(); var drop = seen.size - 300; while (drop-- > 0 && it.hasNext()) { it.next(); it.remove() } }
        return out
    }

    /** Joined for the model, cut to [max] characters on a line boundary. */
    fun joinForAsk(lines: List<String>, max: Int = MAX_ASK_CHARS): String {
        val sb = StringBuilder()
        for (l in lines) { if (sb.length + l.length + 1 > max) break; sb.append(l).append('\n') }
        return sb.toString().trim()
    }

    /** What the player has already read and who is talking, so the next lines stay in the same voice, with the same names. */
    class Context(private val keepLines: Int = 6, private val keepNames: Int = 24) {
        private val lines = ArrayList<String>()
        private val names = LinkedHashSet<String>()
        fun add(shown: String) {
            for (l in shown.lines()) {
                val tl = l.trim(); if (tl.isEmpty()) continue
                lines.add(tl.take(160)); while (lines.size > keepLines) lines.removeAt(0)
                speaker(tl)?.let { names.remove(it); names.add(it); while (names.size > keepNames) names.remove(names.first()) }
            }
        }
        fun clear() { lines.clear(); names.clear() }
        fun lines() = lines.joinToString("\n") { "- $it" }
        fun names() = names.joinToString(", ")
        val size get() = lines.size
    }

    /** "Mira: I thought you were gone" -> "Mira"; null for narration and choices. */
    fun speaker(line: String): String? {
        val i = line.indexOf(':').takeIf { it in 1..24 } ?: return null
        val n = line.substring(0, i).trim()
        if (n.startsWith(">") || n.split(" ").size > 2 || n.any { it.isDigit() }) return null
        return n
    }

    /** The last few shown blocks, newest last, for the subtitle bar (older ones fade). */
    class History(private val keep: Int = 3) {
        private val blocks = ArrayList<String>()
        fun add(b: String): List<String> { blocks.add(b); while (blocks.size > keep) blocks.removeAt(0); return blocks.toList() }
        fun clear() = blocks.clear()
        /** The newest block replaced by a better version (the brain's polish of the phone's quick translation). */
        fun replaceLast(b: String): List<String> { if (blocks.isEmpty()) blocks.add(b) else blocks[blocks.size - 1] = b; return blocks.toList() }
    }

    private val autoSep = ","
    fun autoApps(raw: String): List<String> = raw.split(autoSep).map { it.trim() }.filter { it.isNotEmpty() }.distinct()
    fun addApp(raw: String, pkg: String): String = (autoApps(raw) + pkg.trim()).filter { it.isNotEmpty() }.distinct().take(30).joinToString(autoSep)
    fun removeApp(raw: String, pkg: String): String = autoApps(raw).filter { it != pkg }.joinToString(autoSep)

    /** An app that must never start the auto translation (the launcher, system UI, Capri herself). */
    fun neverAuto(pkg: String, own: String) = pkg.isBlank() || pkg == own || pkg == "com.android.systemui" || pkg.contains("launcher")

    fun prompt(newText: String, target: String, picture: Boolean, earlier: String = "", names: String = "", bilingual: Boolean = false, dialect: Int = 0, glossary: String = ""): String {
        val ctx = (if (earlier.isNotBlank()) "\nWhat the player has already read (for the flow only, do NOT translate it again):\n$earlier" else "") +
            (if (names.isNotBlank()) "\nCharacter names so far, keep them written exactly the same: $names." else "") +
            (if (glossary.isNotBlank()) "\nThe player's glossary, always translate these terms exactly like this: $glossary." else "")
        val what = if (picture) "You can see a picture of their screen." else "New text that just appeared on their screen (one line per piece):\n$newText"
        return "(You are translating a story game or visual novel for the player, live. $what$ctx\n" +
            "Translate ONLY the story: dialogue, narration, thoughts, subtitles and choices the player can pick. Skip menus, buttons, settings, HUD, ads, shop, prices, logins and anything that is not story. " +
            "Write the translation in ${styleLine(target, dialect)}, never word for word. " +
            "Format: one line per speaker as \"Name: translation\" (keep the character's name as it is written, do not translate names); narration on its own line; choices as \"> choice\". " +
            (if (bilingual) "After each translated line add the original wording in square brackets, like \"Name: translation [original]\". " else "") +
            "At most $MAX_LINES lines, no comments, no notes, no original text (unless asked above), no markdown. " +
            "If the text is already in $target, or there is no new story text, reply with exactly NOTHING.)"
    }

    /** Asks the brain to improve a quick translation the phone already made (the phone's version is shown first, this one replaces it a moment later). */
    fun polishPrompt(original: String, rough: String, target: String, dialect: Int, earlier: String = "", names: String = "", glossary: String = ""): String =
        "(You are polishing the live translation of a story game for the player. Original text:\n$original\n\nA quick machine translation into $target:\n$rough\n" +
            (if (earlier.isNotBlank()) "\nWhat the player already read, for the flow only:\n$earlier\n" else "") +
            (if (names.isNotBlank()) "Character names so far, keep them exactly the same: $names.\n" else "") +
            (if (glossary.isNotBlank()) "Glossary, always translate these terms exactly like this: $glossary.\n" else "") +
            "Rewrite it in ${styleLine(target, dialect)}: fix wrong meanings, make it flow, keep one line per speaker as \"Name: translation\" (names untranslated), narration on its own line, choices as \"> choice\". " +
            "At most $MAX_LINES lines, no notes, no original text, no markdown. If the quick translation is already good, repeat it unchanged.)"

    /** How the target language should sound. Arabic can be plain standard Arabic or the colloquial Gulf/Iraqi a friend would use. */
    fun styleLine(target: String, dialect: Int): String = when {
        target == "Arabic" && dialect == 1 -> "natural colloquial Gulf / Iraqi Arabic, the way a friend from Iraq would say it (still easy to read, no slang that is rude, keep character names and game terms recognisable)"
        target == "Arabic" -> "clear, natural Modern Standard Arabic (simple wording, the way a good subtitle translator writes it), with the correct Arabic punctuation (، ؟ ؛)"
        else -> "natural spoken $target"
    }

    /** The tidy text to show, or null when there was nothing to translate. */
    fun clean(reply: String?): String? {
        var r = (reply ?: "").replace(Regex("\\[\\[.*?]]"), "").replace("```", "").trim()
        if (r.isEmpty()) return null
        val lines = r.lines().map { it.trim().trimStart('*', '-', '•', '#', ' ').replace("**", "").replace("__", "").trim() }.filter { it.isNotEmpty() }
        if (lines.isEmpty() || lines.first().uppercase().startsWith("NOTHING")) return null
        r = lines.filterNot { it.uppercase() == "NOTHING" }.take(MAX_LINES).joinToString("\n")
        if (r.length > MAX_CHARS) r = r.take(MAX_CHARS).substringBeforeLast('\n', r.take(MAX_CHARS)).ifEmpty { r.take(MAX_CHARS) }
        return r.ifBlank { null }
    }

    fun expired(nowMs: Long, startedMs: Long) = nowMs - startedMs >= MAX_MINUTES * 60_000L
}
