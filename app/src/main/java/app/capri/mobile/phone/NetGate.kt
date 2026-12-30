package app.capri.mobile

import java.net.Inet4Address
import java.net.InetAddress
import java.net.URL

// The gatekeeper for addresses that come from outside (source repositories, site pages): only the public web. Without it a source could
// point at your router, another device on your Wi-Fi or a server running on the phone itself. Pure (no Android), unit tested.
object NetGate {
    /** Looks only at the address text. */
    fun allowedUrl(address: String): Boolean {
        val u = try { URL(address) } catch (e: Exception) { return false }
        if (u.protocol != "http" && u.protocol != "https") return false
        if (u.userInfo != null) return false
        val host = u.host.lowercase().removePrefix("[").removeSuffix("]").trimEnd('.')
        if (host.isEmpty()) return false
        if (':' in host) return host.all { it.isDigit() || it in "abcdef:." } && public(InetAddress.getByName(host))   // an IPv6 literal, no lookup
        if ('.' !in host) return false                                    // "localhost", "router", and numbers like 2130706433
        if (listOf(".local", ".localhost", ".internal", ".lan", ".home", ".home.arpa").any { host.endsWith(it) }) return false
        val last = host.substringAfterLast('.')
        // a number at the end means an IP address: accept only the plain four-part form, so 127.1 or 0x7f.0.0.1 cannot slip by
        if (last.toIntOrNull() != null || last.startsWith("0x")) {
            val parts = host.split('.')
            if (parts.size != 4 || parts.any { p -> p.toIntOrNull() !in 0..255 || (p.length > 1 && p.startsWith("0")) }) return false
            return public(InetAddress.getByName(host))
        }
        return true
    }

    // 198.18/15 is left open on purpose: many VPN apps answer every name lookup with an address from it
    fun public(a: InetAddress): Boolean {
        if (a.isAnyLocalAddress || a.isLoopbackAddress || a.isLinkLocalAddress || a.isSiteLocalAddress || a.isMulticastAddress) return false
        val b = a.address.map { it.toInt() and 255 }
        if (a is Inet4Address) return !(b[0] == 0 || (b[0] == 100 && b[1] in 64..127) || b[0] >= 224 || (b[0] == 192 && b[1] == 0 && b[2] == 0))
        if (b[0] and 0xfe == 0xfc) return false                           // fc00::/7, private IPv6
        // IPv6 forms that carry an IPv4 address inside (NAT64, 6to4) are judged by that address
        val inside = when {
            b.take(4) == listOf(0, 0x64, 0xff, 0x9b) -> b.takeLast(4)
            b[0] == 0x20 && b[1] == 0x02 -> b.subList(2, 6)
            else -> return true
        }
        return public(InetAddress.getByAddress(ByteArray(4) { inside[it].toByte() }))
    }

    /** The text check plus where the name really points. Call from a worker thread. */
    fun check(address: String) {
        if (!allowedUrl(address)) throw SecurityException("blocked address")
        if (InetAddress.getAllByName(URL(address).host).any { !public(it) }) throw SecurityException("blocked address")
    }
}
