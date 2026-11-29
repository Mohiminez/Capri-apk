package app.capri.mobile

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

// A plain record of what she did on the phone, so nothing she does is invisible. Kept short, stored as lines.
// What she TYPED or COPIED is never written here, only that she did it.
object ActionLog {
    private const val KEY = "actlog"
    private const val MAX = 80
    private val quiet = setOf("hands", "copy", "remember", "dictate", "remind", "reminder", "alarm", "timer", "note", "text", "type", "sms", "call", "say")

    // pure, so it can be tested
    fun push(existing: String, line: String, max: Int = MAX): String {
        val one = scrub(line.replace('\n', ' ').trim()).take(140)
        if (one.isEmpty()) return existing
        val lines = existing.split("\n").filter { it.isNotBlank() } + one
        return lines.takeLast(max).joinToString("\n")
    }

    // What goes in the log never carries personal data: addresses lose their path and query, and card numbers, emails, phones and codes are hidden.
    fun scrub(s: String): String = Shield.redact(Regex("(https?://[^/\\s?#]+)[^\\s]*").replace(s) { it.groupValues[1] + "/..." })

    fun describe(name: String, arg: String): String =
        if (name in quiet) name + (if (name == "hands") ":" + arg.substringBefore('|').take(12) else "") else if (arg.isBlank()) name else "$name: ${arg.take(60)}"

    fun add(prefs: Prefs, source: String, text: String) {
        val stamp = SimpleDateFormat("MM-dd HH:mm", Locale.US).format(Date())
        prefs.putS(KEY, push(prefs.getS(KEY, ""), "$stamp  $source  $text"))
    }

    private val askRe = Regex("^(?:(?:hey )?capri[, ]*)?(?:what (?:did|have) you (?:do|done|been doing)(?: lately| recently| today)?|what have you been up to|show (?:me )?(?:your )?(?:activity|history|log)|your activity|your history)$|^(?:يا كابري[، ]*)?(?:وش|شنو|ايش|شو|ماذا) (?:سويتي|سويتين|عملتي|سوّيتي|سوتي)(?: (?:اخر|آخر) شي| اليوم| قبل شوي)?$|^(?:سجل|سجلّ) (?:نشاطك|اعمالك|أعمالك)$", RegexOption.IGNORE_CASE)

    /** "what did you do lately?" asked out loud. */
    fun askRecent(raw: String): Boolean = askRe.matches(raw.trim().trimEnd('.', '!', '؟', '?').replace(Regex("\\s+"), " "))

    /** The last [n] things she did, newest first and numbered, ready to say. */
    fun recentAnswer(log: String, ar: Boolean, n: Int = 8): String {
        val lines = log.split("\n").filter { it.isNotBlank() }.takeLast(n).reversed()
        if (lines.isEmpty()) return if (ar) "ما سويت شي للحين." else "I haven't done anything yet."
        return (if (ar) "آخر اللي سويته:\n" else "Here's what I did lately:\n") + lines.mapIndexed { i, l -> (i + 1).toString() + ". " + l.replace(Regex("\\s{2,}"), " ") }.joinToString("\n")
    }

    fun tag(prefs: Prefs, name: String, arg: String) = add(prefs, "tag", describe(name, arg))
    fun text(prefs: Prefs): String = prefs.getS(KEY, "")
    fun clear(prefs: Prefs) = prefs.remove(KEY)
}
