package app.capri.mobile

/**
 * "Open my browser / music / chat": capri-desktop's Favourites idea on the phone. Say the kind of app instead of its name and she opens the one
 * you actually use most (counted each time you open apps through her, older counts fade), falling back to the first installed one in a sensible order.
 * Pure (tested); Actions.findApp and Actions.openApp do the phone part.
 */
object Favourites {
    val kinds: Map<String, List<String>> = linkedMapOf(
        "browser" to listOf("com.android.chrome", "org.mozilla.firefox", "org.mozilla.fenix", "com.brave.browser", "com.microsoft.emmx", "com.sec.android.app.sbrowser", "com.opera.browser", "com.vivaldi.browser", "com.duckduckgo.mobile.android", "com.kiwibrowser.browser"),
        "music" to listOf("com.spotify.music", "com.anghami", "deezer.android.app", "com.google.android.apps.youtube.music", "com.soundcloud.android", "com.apple.android.music", "com.aspiro.tidal"),
        "chat" to listOf("com.whatsapp", "org.telegram.messenger", "com.discord", "org.thoughtcrime.securesms", "com.facebook.orca", "com.snapchat.android"),
        "video" to listOf("com.google.android.youtube", "com.netflix.mediaclient", "com.zhiliaoapp.musically", "tv.twitch.android.app"),
        "maps" to listOf("com.google.android.apps.maps", "com.waze"),
        "mail" to listOf("com.google.android.gm", "com.microsoft.office.outlook", "com.yahoo.mobile.client.android.mail"),
        "notes" to listOf("com.google.android.keep", "com.samsung.android.app.notes", "com.microsoft.office.onenote", "com.evernote"),
        "camera" to listOf("com.android.camera", "com.android.camera2", "com.google.android.GoogleCamera", "com.sec.android.app.camera", "com.oppo.camera", "com.miui.camera")
    )

    private val asked: Map<String, String> = mapOf(
        "browser" to "browser", "web browser" to "browser", "internet" to "browser", "المتصفح" to "browser", "متصفح" to "browser", "النت" to "browser",
        "music" to "music", "music app" to "music", "music player" to "music", "الموسيقى" to "music", "الاغاني" to "music", "الأغاني" to "music", "الموسيقي" to "music",
        "chat" to "chat", "chat app" to "chat", "messenger" to "chat", "messaging" to "chat", "الشات" to "chat", "المراسلة" to "chat", "الدردشة" to "chat",
        "video" to "video", "videos" to "video", "video app" to "video", "الفيديو" to "video", "فيديو" to "video",
        "maps" to "maps", "map" to "maps", "navigation" to "maps", "الخريطة" to "maps", "الخرائط" to "maps",
        "mail" to "mail", "email" to "mail", "e-mail" to "mail", "inbox" to "mail", "الايميل" to "mail", "الإيميل" to "mail", "البريد" to "mail",
        "notes" to "notes", "notes app" to "notes", "notepad" to "notes", "الملاحظات" to "notes",
        "camera" to "camera", "الكاميرا" to "camera"
    )

    /** "my browser", "the music app", "المتصفح" -> the kind; a real app name (even "chrome") -> null. */
    fun kindOf(ask: String): String? {
        var s = ask.trim().lowercase().trimEnd('.', '!', '؟', '?')
        for (p in listOf("my ", "the ", "a ", "any ", "default ", "my default ", "حق ", "حقي ")) if (s.startsWith(p)) { s = s.removePrefix(p).trim(); break }
        s = s.removeSuffix(" app").removeSuffix(" application").trim().let { if (asked.containsKey(it)) it else s }
        return asked[s]
    }

    fun kindOfPackage(pkg: String): String? = kinds.entries.firstOrNull { pkg in it.value }?.key

    fun parse(s: String): Map<String, Double> =
        s.split(';').mapNotNull { e -> val i = e.lastIndexOf('='); if (i <= 0) null else e.substring(0, i) to (e.substring(i + 1).toDoubleOrNull() ?: return@mapNotNull null) }.toMap()

    fun format(m: Map<String, Double>): String = m.entries.joinToString(";") { it.key + "=" + String.format(java.util.Locale.US, "%.2f", it.value) }

    /** One more open of [pkg]: its count goes up by one and the others of its kind fade a little, so a new habit takes over in a few days. */
    fun bump(stored: String, pkg: String): String {
        val kind = kindOfPackage(pkg) ?: return stored
        val m = LinkedHashMap(parse(stored))
        for (k in m.keys.toList()) if (kindOfPackage(k) == kind && k != pkg) m[k] = m[k]!! * 0.9
        m[pkg] = (m[pkg] ?: 0.0) + 1.0
        m.entries.removeAll { it.value < 0.2 }
        return format(m.entries.sortedByDescending { it.value }.take(40).associate { it.key to it.value })
    }

    /** The package to open for a kind: the most used one that is installed, else the first installed in the default order. */
    fun choose(kind: String, installed: Set<String>, counts: Map<String, Double>): String? {
        val list = kinds[kind] ?: return null
        val have = list.filter { it in installed }
        if (have.isEmpty()) return null
        val best = have.maxByOrNull { counts[it] ?: 0.0 }!!
        return if ((counts[best] ?: 0.0) >= 2.0) best else have.first()
    }
}
