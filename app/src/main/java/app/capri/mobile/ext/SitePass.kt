package app.capri.mobile

import android.content.Context
import java.net.URL

// "Are you human?" pages (Cloudflare and the like). Capri never answers them: the person does, in a browser screen, and what the site
// hands back as proof (and nothing else) is carried on that extension's requests to that site. This file is the pure part and its store.
object SitePass {
    /** [cookies] as a Cookie header holds them. [agent] is the browser that earned them: sites reject them from any other. */
    class Pass(val host: String, val cookies: String, val agent: String)

    /** Thrown when a site asked for a check: [url] is what to open for the person. */
    class Needed(val url: String, val pkg: String) : Exception(L.t("The site wants to check that you're human. Open it in the browser, pass the check, then try again.",
        "الموقع يريد يتأكد إنك إنسان. افتحه بالمتصفح، اعبر التحقق، وبعدين جرب مرة ثانية."))

    private val PROOF = listOf("cf_clearance", "cf_chl_", "__cf_bm", "__cflb", "_cfuvid", "__ddg", "sucuri_cloudproxy_uuid_")

    /** Only anti-bot cookies: the person's sign-ins on the same site never reach an extension. */
    fun proof(cookieHeader: String): String = cookieHeader.split(';').map { it.trim() }
        .filter { c -> val n = c.substringBefore('=', ""); PROOF.any { p -> n == p || ((p.endsWith("_")) && n.startsWith(p)) || (p == "__ddg" && n.startsWith(p)) } }
        .joinToString("; ")

    fun challenged(code: Int, headers: List<Pair<String, String>>, body: ByteArray): Boolean {
        fun header(n: String) = headers.firstOrNull { it.first.equals(n, true) }?.second.orEmpty().lowercase()
        if (header("cf-mitigated") == "challenge") return true
        if (code != 403 && code != 503) return false
        val server = header("server")
        if (server.startsWith("ddos-guard")) return true
        if (!server.startsWith("cloudflare")) return false
        val page = String(body, 0, minOf(body.size, 200_000), Charsets.ISO_8859_1)
        return listOf("challenge-error-", "challenge-platform", "cf_chl_opt", "cf-chl-", "Just a moment").any { it in page }
    }

    /** A pass earned on a site holds for it and for the names under it, never for another. */
    fun covers(passHost: String, host: String): Boolean {
        val p = passHost.lowercase().removePrefix("www."); val h = host.lowercase().removePrefix("www.")
        return p.isNotEmpty() && (h == p || h.endsWith(".$p"))
    }

    /** The request's headers with the pass in them: its browser name replaces the source's, its cookies win over older ones. */
    fun dress(headers: List<Pair<String, String>>, pass: Pass?): List<Pair<String, String>> {
        if (pass == null || pass.cookies.isEmpty()) return headers
        fun names(c: String) = c.split(';').map { it.substringBefore('=').trim() }.toSet()
        val mine = names(pass.cookies)
        val old = headers.filter { it.first.equals("cookie", true) }.flatMap { it.second.split(';') }.map { it.trim() }.filter { it.isNotEmpty() && it.substringBefore('=').trim() !in mine }
        // the client hints would name a different browser than the one that passed
        return headers.filter { val n = it.first.lowercase(); n != "cookie" && n != "user-agent" && !n.startsWith("sec-ch-ua") } +
            ("User-Agent" to pass.agent) + ("Cookie" to (old + pass.cookies).joinToString("; "))
    }

    // ---- kept per extension ----

    private fun store(ctx: Context) = ctx.getSharedPreferences("ext_pass", Context.MODE_PRIVATE)

    fun save(ctx: Context, pkg: String, address: String, cookieHeader: String, agent: String): Boolean {
        val host = try { URL(address).host.lowercase() } catch (e: Exception) { return false }
        val cookies = proof(cookieHeader)
        if (cookies.isEmpty() || host.isEmpty()) return false
        store(ctx).edit().putString("$pkg|$host", "$agent\n$cookies").apply()
        return true
    }

    fun find(ctx: Context, pkg: String, url: URL): Pass? {
        for ((key, value) in store(ctx).all) {
            if (!key.startsWith("$pkg|")) continue
            val host = key.substringAfter('|')
            val text = value as? String ?: continue
            if (covers(host, url.host)) return Pass(host, text.substringAfter('\n', ""), text.substringBefore('\n'))
        }
        return null
    }

    fun forget(ctx: Context, pkg: String) {
        val e = store(ctx).edit()
        for (key in store(ctx).all.keys) if (key.startsWith("$pkg|")) e.remove(key)
        e.apply()
    }
}
