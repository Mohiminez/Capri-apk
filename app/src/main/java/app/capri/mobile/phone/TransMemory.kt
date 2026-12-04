package app.capri.mobile

import android.content.Context
import java.io.File

/**
 * Translation memory: every sentence the phone translator has done is kept (up to 3000, newest last) so the same line is instant next time, in
 * this game, the next game, after a restart, and with no internet. Keys include both languages and a salt (your glossary) so changing the glossary
 * never serves an old wording.
 */
class TransStore(private val max: Int = 3000) {
    private val map = LinkedHashMap<String, String>()
    val size get() = synchronized(map) { map.size }

    fun key(text: String, src: String, tgt: String, salt: Int = 0) = "$src>$tgt#$salt#" + text.trim().replace(Regex("\\s+"), " ").lowercase()

    fun get(k: String): String? = synchronized(map) { map.remove(k)?.also { map[k] = it } }   // re-insert = most recently used
    fun put(k: String, v: String) = synchronized(map) {
        if (v.isBlank()) return@synchronized
        map.remove(k); map[k] = v
        while (map.size > max) map.remove(map.keys.first())
    }
    fun clear() = synchronized(map) { map.clear() }

    fun dump(): String = synchronized(map) { map.entries.joinToString("\n") { esc(it.key) + "\u0001" + esc(it.value) } }
    fun load(s: String) = synchronized(map) {
        map.clear()
        for (line in s.lines()) {
            val i = line.indexOf('\u0001'); if (i <= 0) continue
            map[unesc(line.substring(0, i))] = unesc(line.substring(i + 1))
        }
        while (map.size > max) map.remove(map.keys.first())
    }
    private fun esc(s: String) = s.replace("\\", "\\\\").replace("\n", "\\n")
    private fun unesc(s: String): String {
        val sb = StringBuilder(); var i = 0
        while (i < s.length) {
            if (s[i] == '\\' && i + 1 < s.length) { sb.append(if (s[i + 1] == 'n') '\n' else s[i + 1]); i += 2 } else { sb.append(s[i]); i++ }
        }
        return sb.toString()
    }
}

object TransMemory {
    private val store = TransStore()
    @Volatile private var loaded = false
    @Volatile private var dirty = 0

    private fun file(ctx: Context) = File(ctx.filesDir, "trans-memory.txt")

    private fun ensure(ctx: Context) {
        if (loaded) return
        synchronized(this) {
            if (loaded) return
            try { val f = file(ctx); if (f.exists() && f.length() < 4_000_000) store.load(f.readText()) } catch (e: Throwable) { Swallow.note(e) }
            loaded = true
        }
    }

    /** Looks the sentence up first; otherwise runs [compute] and remembers a good answer. Saves to disk every 10 new sentences. */
    fun translate(ctx: Context, text: String, src: String, tgt: String, salt: Int, compute: () -> String?): String? {
        ensure(ctx)
        val k = store.key(text, src, tgt, salt)
        store.get(k)?.let { return it }
        val r = compute()
        if (!r.isNullOrBlank() && r.trim() != text.trim()) {
            store.put(k, r)
            if (++dirty >= 10) save(ctx)
        }
        return r
    }

    fun save(ctx: Context) {
        try { dirty = 0; file(ctx).writeText(store.dump()) } catch (e: Throwable) { Swallow.note(e) }
    }
    fun count(ctx: Context): Int { ensure(ctx); return store.size }
    fun clear(ctx: Context) { store.clear(); try { file(ctx).delete() } catch (e: Throwable) { Swallow.note(e) } }
}
