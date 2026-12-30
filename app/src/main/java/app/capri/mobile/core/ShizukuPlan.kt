package app.capri.mobile

/** The shell commands that SET UP EVERYTHING runs through Shizuku. Pure Kotlin, so every command is checked by a test. */
object ShizukuPlan {
    class Step(val en: String, val ar: String, val cmd: String)

    private val grantable = listOf("RECORD_AUDIO", "POST_NOTIFICATIONS", "READ_PHONE_STATE", "READ_CALENDAR", "WRITE_CALENDAR", "READ_CONTACTS", "CALL_PHONE", "CAMERA")
    private val name = Regex("[A-Za-z][A-Za-z0-9_]*(\\.[A-Za-z][A-Za-z0-9_]*)+")

    private val shapes = listOf(
        Regex("pm grant $name android\\.permission\\.[A-Z_]+"),
        Regex("appops set $name (ACCESS_RESTRICTED_SETTINGS|SYSTEM_ALERT_WINDOW|GET_USAGE_STATS) allow"),
        Regex("cmd notification allow_listener $name/$name"),
        Regex("dumpsys deviceidle whitelist \\+$name"))

    /** only the four command shapes above, with plain names in them: nothing can be smuggled into the shell */
    fun safe(cmd: String) = shapes.any { it.matches(cmd) }

    fun steps(pkg: String, sdk: Int, declared: Collection<String>, listenerClass: String): List<Step> {
        val out = ArrayList<Step>()
        fun add(en: String, ar: String, cmd: String) { if (safe(cmd)) out.add(Step(en, ar, cmd)) }
        add("Reconnect her hands by herself", "تعيد وصل يدينها لحالها", "pm grant $pkg android.permission.WRITE_SECURE_SETTINGS")
        if (sdk >= 33) add("Allow restricted settings", "السماح بالإعدادات المقيّدة", "appops set $pkg ACCESS_RESTRICTED_SETTINGS allow")
        add("Float over other apps", "الظهور فوق التطبيقات", "appops set $pkg SYSTEM_ALERT_WINDOW allow")
        for (p in grantable) {
            if ("android.permission.$p" !in declared) continue
            if (p == "POST_NOTIFICATIONS" && sdk < 33) continue
            add(p.lowercase().replace('_', ' '), p.lowercase().replace('_', ' '), "pm grant $pkg android.permission.$p")
        }
        add("Read notifications", "قراءة الإشعارات", "cmd notification allow_listener $pkg/$listenerClass")
        add("Keep running in the background", "تشتغل بالخلفية", "dumpsys deviceidle whitelist +$pkg")
        add("See which app is open", "تعرف أي تطبيق مفتوح", "appops set $pkg GET_USAGE_STATS allow")
        return out
    }
}
