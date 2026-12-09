package app.capri.mobile

/**
 * Which Arabic she speaks when the app is in Arabic. Index 0 is exactly what she always did (a light Gulf flavour); the others
 * let her talk the way you do. Pure Kotlin: no Android classes.
 */
object ArabicDialect {
    const val PREF = "arDialect"

    class Opt(val en: String, val ar: String, val flavour: String)

    val options = listOf(
        Opt("Gulf (default)", "خليجي (الافتراضي)", "a light Gulf flavour"),
        Opt("Iraqi", "عراقي", "an Iraqi dialect (words like شكو ماكو, اكو, هسه, زين, شلونك, يخوي, عفيه)"),
        Opt("Saudi / Najdi", "سعودي / نجدي", "a Saudi Najdi dialect (words like وش, ايوه, ابشر, زين, الحين, يالغالي)"),
        Opt("Egyptian", "مصري", "an Egyptian dialect (words like ازيك, دلوقتي, ايه ده, خلاص, يا باشا)"),
        Opt("Levantine", "شامي", "a Levantine dialect (words like شو, هلق, كتير, يلا, تكرم)"),
        Opt("Modern Standard", "فصحى مبسطة", "simple Modern Standard Arabic, friendly and not stiff")
    )

    fun clamp(i: Int) = i.coerceIn(0, options.size - 1)

    /** The sentence that tells her how to speak Arabic. */
    fun line(index: Int, male: Boolean = false): String =
        "\nThe user chose Arabic. Reply in natural, warm, playful Arabic with " + options[clamp(index)].flavour +
            ", as " + (if (male) "a man would speak (masculine forms for yourself)" else "a girl would speak (feminine forms for yourself)") + ", in short sentences. If they write in plain Modern Standard Arabic, answer in the same register. " +
            "If they write in their own dialect, follow theirs. Keep tag names, app names and code in English. Never translate tags."

    /** Added when her words will be spoken aloud: no symbols to stumble over. */
    const val SPEAKABLE = "\nYour words may be spoken aloud: write times, numbers and short forms the way you would say them, never read out web addresses or symbols, and keep sentences short enough to say in one breath."
}
