package app.capri.mobile

/**
 * Speech-recognition language chosen on its own (CapriCore keeps interface, conversation, recognition and voice
 * languages separate). Empty = follow the app language, as before. Pure Kotlin: no Android classes.
 */
object SpeechLang {
    const val PREF = "sttLang"

    class Opt(val tag: String, val en: String, val ar: String)

    val options: List<Opt> = listOf(
        Opt("", "Same as the app language", "نفس لغة التطبيق"),
        Opt("ar-IQ", "Arabic (Iraq)", "العربية (العراق)"),
        Opt("ar-SA", "Arabic (Saudi Arabia)", "العربية (السعودية)"),
        Opt("ar-AE", "Arabic (UAE)", "العربية (الإمارات)"),
        Opt("ar-EG", "Arabic (Egypt)", "العربية (مصر)"),
        Opt("en-US", "English (US)", "الإنجليزية (أمريكا)"),
        Opt("en-GB", "English (UK)", "الإنجليزية (بريطانيا)"),
        Opt("fr-FR", "French", "الفرنسية"),
        Opt("de-DE", "German", "الألمانية"),
        Opt("es-ES", "Spanish", "الإسبانية"),
        Opt("it-IT", "Italian", "الإيطالية"),
        Opt("pt-BR", "Portuguese (Brazil)", "البرتغالية (البرازيل)"),
        Opt("tr-TR", "Turkish", "التركية"),
        Opt("fa-IR", "Persian", "الفارسية"),
        Opt("ur-PK", "Urdu", "الأردية"),
        Opt("hi-IN", "Hindi", "الهندية"),
        Opt("ru-RU", "Russian", "الروسية"),
    )

    fun valid(tag: String) = options.any { it.tag == tag }

    /** The tag to hand to the recogniser: the saved choice if it is one we list, else the app language. */
    fun resolve(saved: String, appTag: String): String = if (saved.isNotEmpty() && valid(saved)) saved else appTag

    /** The two-letter code Whisper-style servers want: from the saved choice ("ar-IQ" gives "ar"), else from the app language code. */
    fun whisperCode(saved: String, appCode: String): String =
        if (saved.isNotEmpty() && valid(saved)) saved.substringBefore('-').lowercase() else appCode

    fun indexOf(saved: String): Int = options.indexOfFirst { it.tag == saved }.let { if (it < 0) 0 else it }

    fun tagAt(index: Int): String = options.getOrNull(index)?.tag ?: ""
}
