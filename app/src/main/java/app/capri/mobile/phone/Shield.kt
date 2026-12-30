package app.capri.mobile

// Privacy shield: hides things that should never leave the phone from the screen text she sends to an online model.
object Shield {
    private val card = Regex("\\b(?:\\d[ -]?){13,19}\\b")
    private fun luhn(d: String): Boolean { var sum = 0; var alt = false; for (c in d.reversed()) { var n = c - '0'; if (alt) { n *= 2; if (n > 9) n -= 9 }; sum += n; alt = !alt }; return sum % 10 == 0 }
    /**
     * Emails, found from each "@" outwards. A regex tried from every position took seconds on long text with none,
     * and this runs on the main thread.
     */
    fun redactEmails(s: String, mark: String): String {
        var at = s.indexOf('@')
        if (at < 0) return s
        fun letter(c: Char) = c in 'a'..'z' || c in 'A'..'Z'
        fun domain(c: Char) = letter(c) || c in '0'..'9' || c == '.' || c == '-'
        fun local(c: Char) = domain(c) || c == '_' || c == '%' || c == '+'
        val out = StringBuilder()
        var done = 0
        while (at >= 0) {
            var from = at
            while (from > done && at - from < 64 && local(s[from - 1])) from--
            var to = at + 1
            while (to < s.length && to - at <= 255 && domain(s[to])) to++
            // the address ends at the last ".xx" of the run
            var end = -1
            var dot = s.lastIndexOf('.', to - 1)
            while (dot > at + 1) {
                var e = dot + 1
                while (e < to && letter(s[e])) e++
                if (e - dot > 2) { end = e; break }
                dot = s.lastIndexOf('.', dot - 1)
            }
            if (from < at && end > 0) { out.append(s, done, from).append(mark); done = end }
            at = s.indexOf('@', maxOf(at + 1, done))
        }
        return out.append(s, done, s.length).toString()
    }
    private val phone = Regex("(?<![\\d-])(?:\\+\\d[\\d ()-]{8,}\\d|0\\d{2,3}[ -]?\\d{3}[ -]?\\d{4})(?![\\d-])")
    private val otp = Regex("(\\b(?:code|otp|pin|password|passcode|token|verification|رمز|كود|الكود|كلمة المرور|التحقق)[^\\n\\d]{0,20})(\\d{4,8})", RegexOption.IGNORE_CASE)
    private val token = Regex("\\b[A-Za-z0-9_]{32,}\\b")
    private val iban = Regex("\\b[A-Z]{2}\\d{2}[A-Z0-9]{11,30}\\b")

    fun redact(s: String): String {
        var t = s
        t = otp.replace(t) { it.groupValues[1] + "[code]" }
        t = iban.replace(t, "[account]")
        t = redactEmails(t, "[email]")
        t = card.replace(t) { val d = it.value.filter { c -> c.isDigit() }; if (d.length in 13..19 && luhn(d)) "[card]" else it.value }
        t = phone.replace(t, "[phone]")
        t = token.replace(t, "[token]")
        return t
    }
}
