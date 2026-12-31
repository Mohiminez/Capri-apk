package app.capri.mobile

// What a failure inside a source means, in words a reader can act on. Pure.
object ExtTrouble {
    fun words(said: String): String {
        fun t(en: String, ar: String) = L.t(en, ar)
        val host = Regex("resolve host \"([^\"]{1,120})\"").find(said)?.groupValues?.get(1) ?: Regex("UnknownHostException: (\\S{1,120})").find(said)?.groupValues?.get(1).orEmpty()
        val code = Regex("(?i)HTTP error (\\d{3})").find(said)?.groupValues?.get(1)?.toIntOrNull()
        val plain = when {
            "UnknownHostException" in said -> t("Couldn't find the site's address ($host). The site may have moved: update the extension, or set its new address in the source's settings. Your network may also be blocking it: try a VPN.",
                "ما كدرت ألكى عنوان الموقع ($host). يمكن الموقع غيّر عنوانه: حدّث الإضافة أو حط العنوان الجديد بإعدادات المصدر. ويمكن شبكتك حاجبته: جرب VPN.")
            "SocketTimeout" in said || "InterruptedIOException" in said || "took too long" in said -> t("The site didn't answer in time. Try again.", "الموقع تأخر بالرد. جرب مرة ثانية.")
            "SSL" in said || "Connection reset" in said || "ConnectException" in said -> t("The connection to the site was cut. Your network may be blocking it (try a VPN), or the site is down.",
                "انقطع الاتصال بالموقع. يمكن شبكتك حاجبته (جرب VPN) أو الموقع واقف.")
            code == 404 -> t("The site says this page isn't there (404). Update the extension, or check for new chapters.", "الموقع يگول هالصفحة ما موجودة (404). حدّث الإضافة أو شيّك على الفصول.")
            code != null && code >= 500 -> t("The site is having trouble ($code). Try later.", "الموقع بيه مشكلة ($code). جرب بعدين.")
            code == 403 || code == 401 -> t("The site refused ($code). Open it in the browser: it may want a check or a sign-in.", "الموقع رفض ($code). افتحه بالمتصفح: يمكن يريد تحقق أو تسجيل دخول.")
            else -> null
        } ?: return said
        return plain
    }
}
