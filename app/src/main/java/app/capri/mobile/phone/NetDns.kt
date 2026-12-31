package app.capri.mobile

import java.net.HttpURLConnection
import java.net.InetAddress
import java.net.URL
import java.net.UnknownHostException

// Finding a site's address. The phone's own lookup comes first. Some networks refuse to answer for manga sites, or answer with an
// address that leads nowhere; then, and only then, the question goes to Cloudflare or Google over an encrypted connection, as Mihon's
// "DNS over HTTPS" does. They learn the site's name that way, so it can be switched off.
object NetDns {
    @Volatile var fallback = true

    private val kept = java.util.concurrent.ConcurrentHashMap<String, Pair<Long, List<InetAddress>>>()

    /** Replaced in tests. */
    @Volatile var system: (String) -> List<InetAddress> = { InetAddress.getAllByName(it).toList() }
    // the resolvers are asked by number, so this needs no lookup of its own
    @Volatile var ask: (String) -> String? = { address ->
        val c = URL(address).openConnection() as HttpURLConnection
        try {
            c.connectTimeout = 6000; c.readTimeout = 6000; c.instanceFollowRedirects = false
            c.setRequestProperty("Accept", "application/dns-json")
            if (c.responseCode == 200) c.inputStream.use { String(Zips.readCapped(it, 64 * 1024, true)) } else null
        } finally { c.disconnect() }
    }

    fun lookup(host: String): List<InetAddress> {
        var failure: UnknownHostException? = null
        val own = try { system(host) } catch (e: UnknownHostException) { failure = e; emptyList() }
        if (own.isNotEmpty() && own.all(NetGate::public)) return own
        if (fallback && isName(host)) secure(host).takeIf { list -> list.isNotEmpty() && list.all(NetGate::public) }?.let { return it }
        if (own.isNotEmpty()) return own        // the caller decides what to do with a private address
        throw failure ?: UnknownHostException(host)
    }

    private fun isName(host: String) = '.' in host && ':' !in host && host.substringAfterLast('.').toIntOrNull() == null &&
        host.all { it.isLetterOrDigit() || it == '.' || it == '-' || it == '_' }

    private fun secure(host: String): List<InetAddress> {
        kept[host]?.let { if (it.first > System.currentTimeMillis()) return it.second }
        for (server in listOf("https://1.1.1.1/dns-query", "https://8.8.8.8/resolve")) {
            val found = ArrayList<InetAddress>()
            var answered = false
            for (type in listOf("A", "AAAA")) try {
                val said = ask("$server?name=$host&type=$type") ?: continue
                answered = true
                found.addAll(addresses(said))
            } catch (e: Exception) { Swallow.note(e) }
            if (found.isNotEmpty()) { kept[host] = System.currentTimeMillis() + 5 * 60_000 to found; return found }
            if (answered) break       // the site has no address at all: asking the second one would not make one
        }
        return emptyList()
    }

    /** The addresses in a resolver's JSON answer. */
    fun addresses(json: String): List<InetAddress> = (ModJson.readObject(json)?.get("Answer") as? List<*>).orEmpty().mapNotNull { a ->
        val m = a as? Map<*, *> ?: return@mapNotNull null
        val type = (m["type"] as? Double)?.toInt()
        val data = m["data"] as? String ?: return@mapNotNull null
        // only number forms are accepted, so reading one never starts another lookup
        val number = (type == 1 && data.split('.').let { p -> p.size == 4 && p.all { it.toIntOrNull() in 0..255 } }) ||
            (type == 28 && ':' in data && data.all { it.isDigit() || it in "abcdefABCDEF:." })
        if (number) InetAddress.getByName(data) else null
    }

    fun forget() = kept.clear()
}
