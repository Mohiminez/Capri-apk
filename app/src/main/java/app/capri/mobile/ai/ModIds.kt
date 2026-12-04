package app.capri.mobile

// Two mods that carry the same internal id used to overwrite each other, or both showed as "on" together, or one was hidden for sharing a built-in's id.
// Every installed mod now gets its own id: the same mod installed again updates itself, a different one that asks for a taken id gets "-2", "-3"...
object ModIds {
    /** [taken]: ids already used (built-in ones and installed ones). [sameOwner]: the id that already holds THIS mod (same name), if any. */
    fun unique(wanted: String, taken: Set<String>, sameOwner: String?): String {
        val base = wanted.ifEmpty { "mod" }
        if (sameOwner != null && sameOwner == base) return base
        if (base !in taken) return base
        var n = 2
        while ("$base-$n" in taken) n++
        return "$base-$n"
    }

    private val idKey = Regex("\"id\"\\s*:\\s*\"(?:[^\"\\\\]|\\\\.)*\"")

    /** The mod's JSON with its "id" set to [id] (added when missing). */
    fun withId(json: String, id: String): String {
        val field = "\"id\": \"$id\""
        return if (idKey.containsMatchIn(json)) idKey.replaceFirst(json, java.util.regex.Matcher.quoteReplacement(field))
        else json.replaceFirst("{", "{ $field,")
    }
}
