package app.capri.mobile

import android.content.Context
import java.util.Locale

// Tiny two-language helper: t("English", "العربية").
object L {
    @Volatile var ar = false

    // 0 = follow the phone, 1 = English, 2 = Arabic, 3 = another language made by your own brain (see UiTranslate)
    fun lang(p: Prefs): Int = p.getI("lang", 0)

    /** English string -> its translation, when the interface language is "another language". */
    @Volatile var other: Map<String, String>? = null

    fun file(p: Prefs, code: String) = java.io.File(p.filesDir, "ui_" + code.replace(Regex("[^A-Za-z-]"), "") + ".tsv")

    fun loadOther(p: Prefs) {
        other = try { val f = file(p, p.getS("langCode", "")); if (f.exists()) UiTranslate.decode(f.readText()) else null } catch (e: Throwable) { Swallow.note(e); null }
    }

    fun init(p: Prefs) {
        ar = when (lang(p)) {
            1, 3 -> false
            2 -> true
            else -> Locale.getDefault().language == "ar"
        }
        if (lang(p) == 3) loadOther(p) else other = null
    }

    fun t(en: String, arabic: String): String = if (ar) arabic else (other?.get(en) ?: en)

    fun locale(p: Prefs): Locale = when (lang(p)) {
        1 -> Locale.ENGLISH
        2 -> Locale("ar")
        3 -> Locale.forLanguageTag(p.getS("langCode", "en"))
        else -> Locale.getDefault()
    }
}
