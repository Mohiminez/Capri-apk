package app.capri.mobile

/**
 * Remembers the last few cloud-voice replies (the sound itself) so a repeated line or "say that again" plays at once
 * with no new request and no cost. Same limits as CapriCore's voice reply cache: 8 replies by default, 20 at most,
 * 16 MB for one reply and 32 MB in total; the oldest-used reply goes first. Memory only, never written to disk.
 * Pure Kotlin: no Android classes.
 */
class ReplyCache(limit: Int = DEFAULT) {
    companion object {
        const val DEFAULT = 8
        const val MAX = 20
        const val MAX_REPLY_BYTES = 16 * 1024 * 1024
        const val MAX_TOTAL_BYTES = 32 * 1024 * 1024

        /** Same sound only when engine, voice settings and words are all the same. */
        fun key(engine: Int, voiceSig: String, text: String) = "$engine|$voiceSig|${text.trim()}"

        fun clampLimit(n: Int) = n.coerceIn(0, MAX)
    }

    private val map = object : LinkedHashMap<String, ByteArray>(16, 0.75f, true) {}
    private var bytes = 0L
    private var limit = clampLimit(limit)

    @Synchronized fun setLimit(n: Int) { limit = clampLimit(n); prune() }

    @Synchronized fun get(key: String): ByteArray? = if (limit == 0) null else map[key]

    @Synchronized fun put(key: String, sound: ByteArray) {
        if (limit == 0 || sound.isEmpty() || sound.size > MAX_REPLY_BYTES) return
        map.remove(key)?.let { bytes -= it.size }
        map[key] = sound
        bytes += sound.size
        prune()
    }

    @Synchronized fun size() = map.size

    @Synchronized fun totalBytes() = bytes

    @Synchronized fun clear() { map.clear(); bytes = 0 }

    private fun prune() {
        while (map.size > limit || bytes > MAX_TOTAL_BYTES) {
            val first = map.entries.iterator().let { if (it.hasNext()) it.next() else return }
            bytes -= first.value.size
            map.remove(first.key)
        }
    }
}
