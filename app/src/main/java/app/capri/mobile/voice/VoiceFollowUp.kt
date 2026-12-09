package app.capri.mobile

/**
 * Voice follow-up, after CapriCore's voice-follow-up module: in conversation mode the microphone reopens by itself after her reply
 * (by default only when she asked you something), and a closing phrase such as "thanks" or "bye" ends the conversation.
 * The phrase lists are written for this app (English, Arabic with Gulf wording, and a few widely spoken languages).
 */
object VoiceFollowUp {
    private val closers = setOf(
        "thanks", "thank you", "thanks a lot", "thank you so much", "thanks capri", "thank you capri", "no thanks", "no thank you",
        "bye", "goodbye", "bye bye", "see you", "see you later", "that's all", "that is all", "that's enough", "good night", "stop", "stop listening",
        "شكرا", "شكراً", "شكرا لك", "شكرا كابري", "مشكور", "مشكورة", "تسلم", "تسلمين", "يعطيك العافية", "يسلمو", "تمام شكرا", "تمام شكراً",
        "مع السلامة", "باي", "وقف", "بس", "خلاص", "خلاص شكرا", "كافي", "تصبحين على خير", "تصبح على خير", "الله يعافيك",
        "merci", "merci beaucoup", "au revoir", "gracias", "muchas gracias", "adios", "danke", "danke schön", "tschüss", "grazie", "ciao",
        "obrigado", "obrigada", "tchau", "спасибо", "пока", "до свидания", "teşekkürler", "sağ ol", "güle güle"
    )

    private fun norm(s: String): String = s.lowercase().replace("’", "'").replace(Regex("[\\p{P}\\p{S}]+"), " ").replace(Regex("^\\s*(?:capri|كابري|يا كابري)\\s+"), "")
        .replace("'", "'").replace(Regex("\\s+"), " ").trim()

    /** True when what the person said ends the voice conversation. */
    fun ends(text: String): Boolean {
        val raw = text.lowercase().replace("’", "'").trim()
        val n = norm(raw)
        if (n.isEmpty()) return false
        val withApos = raw.replace(Regex("[.!?؟،,;:…]+"), " ").replace(Regex("\\s+"), " ").trim().removePrefix("capri ").removePrefix("كابري ").removePrefix("يا كابري ")
        return n in closers || withApos in closers
    }

    private val question = Regex("[?？؟][\\s\\p{Pe}\\p{Pf}\"'»]*$")

    /** Whether the microphone should reopen after this reply. [afterAnyReply] keeps the old "always listen again" behaviour. */
    fun reopens(reply: String, afterAnyReply: Boolean): Boolean {
        val r = reply.trim()
        if (r.isEmpty()) return false
        return afterAnyReply || question.containsMatchIn(r)
    }
}
