package app.capri.mobile

/**
 * Mini-apps, the same .capri-app files as capri-desktop: a header `<!-- capri-app {json} -->` and one HTML page. The page runs
 * in a box of its own: its normal web loading reaches only the https hosts its header lists (WebRTC is only hidden from it,
 * which a hostile page can get around: Android's WebView has no switch for it, so only add apps you trust), sees no files, chats or memory, and talks to her only
 * through window.capri (say, save, load, close, onMessage). It is off until you turn it on, and asks again if its file changes.
 * Parsing, the page policy and the address rule are pure (tested).
 */
object MiniApps {
    const val EXT = ".capri-app"
    const val LARGEST = 512 * 1024
    const val LARGEST_MESSAGE = 64 * 1024
    const val LARGEST_STORE = 256 * 1024
    const val LARGEST_HANDED = 32 * 1024
    const val MOST_SAID = 300
    private val fields = setOf("format", "id", "name", "version", "author", "description", "takes", "hosts", "width", "height")
    private val header = Regex("\\A\\s*<!--\\s*capri-app\\b(.*?)-->", RegexOption.DOT_MATCHES_ALL)
    private val goodId = Regex("[a-z][a-z0-9-]{0,39}")
    private val goodHost = Regex("([a-z0-9]([a-z0-9-]{0,61}[a-z0-9])?\\.)+[a-z][a-z0-9-]{1,62}")
    private val goodKey = Regex("[A-Za-z0-9_.-]{1,64}")

    class App(val id: String, val tool: String, val name: String, val version: String, val author: String, val about: String,
              val takes: String, val hosts: List<String>, val page: String)

    class Bad(msg: String) : Exception(msg)

    fun publicHost(host: String): Boolean =
        host.length <= 253 && goodHost.matches(host) && host != "localhost" && !host.endsWith(".localhost") && !host.endsWith(".local") && !host.endsWith(".internal")

    fun parse(text: String): App {
        val all = text.removePrefix("\uFEFF")
        if (all.length > LARGEST) throw Bad("A mini-app can be up to 512 KB.")
        val m = header.find(all) ?: throw Bad("A mini-app starts with its header: <!-- capri-app {...} -->.")
        val j = ModJson.readObject(m.groupValues[1].trim()) ?: throw Bad("A mini-app's header isn't valid JSON.")
        j.keys.firstOrNull { it !in fields }?.let { throw Bad("\"$it\" isn't a mini-app field.") }
        if ((j["format"] as? Number)?.toInt() != 1) throw Bad("A mini-app's format is 1.")
        fun line(k: String, max: Int): String {
            val s = ((j[k] as? String) ?: "").replace(Regex("[\\p{Cc}\\p{Cf}\\s]+"), " ").trim()
            if (s.length > max) throw Bad("\"$k\" is too long.")
            return s
        }
        val id = line("id", 40)
        if (!goodId.matches(id)) throw Bad("A mini-app's id starts with a letter: a-z, 0-9 and dashes.")
        val name = line("name", 40).ifEmpty { throw Bad("A mini-app needs a name.") }
        val about = line("description", 600).ifEmpty { throw Bad("A mini-app needs a description.") }
        val raw = j["hosts"]
        if (raw != null && raw !is List<*>) throw Bad("hosts is a list of host names.")
        val hosts = (raw as? List<*> ?: emptyList<Any>()).map { h ->
            val host = ((h as? String) ?: "").trim().lowercase()
            if (!publicHost(host)) throw Bad("\"$h\" isn't a public host name.")
            host
        }.distinct()
        if (hosts.size > 5) throw Bad("A mini-app can list up to 5 hosts.")
        val page = all.substring(m.range.last + 1)
        if (page.isBlank()) throw Bad("A mini-app needs its page after the header.")
        return App(id, id.replace('-', '_'), name, line("version", 20), line("author", 40), about, line("takes", 150), hosts, page)
    }

    fun policy(hosts: List<String>): String {
        val listed = hosts.joinToString("") { " https://$it" }
        return "default-src 'none'; script-src 'unsafe-inline' blob:; style-src 'unsafe-inline'; img-src data: blob:$listed; media-src data: blob:$listed" +
            "; font-src data:$listed; connect-src " + (if (listed.isEmpty()) "'none'" else listed.trim()) +
            "; worker-src blob:; child-src blob:; frame-src 'none'; form-action 'none'; base-uri 'none'; object-src 'none'; manifest-src 'none'"
    }

    /** Runs before the app's own script: window.capri, and WebRTC taken away since the address rules cannot see it. */
    val BRIDGE = """(function () {
  ['RTCPeerConnection', 'webkitRTCPeerConnection', 'RTCDataChannel', 'RTCSessionDescription', 'RTCIceCandidate'].forEach(function (name) {
    try { Object.defineProperty(window, name, { value: undefined, writable: false, configurable: false }); } catch (e) { }
  });
  ['contentWindow', 'contentDocument'].forEach(function (name) {
    try { Object.defineProperty(HTMLIFrameElement.prototype, name, { get: function () { return null; }, configurable: false }); } catch (e) { }
  });
  var native = window.capriNative;
  if (!native) return;
  var heard = [], waiting = {}, next = 1;
  function send(message) { try { native.post(JSON.stringify(message)); } catch (e) { } }
  Object.defineProperty(window, '__capriHear', { value: function (message) {
    if (message.type === 'loaded' && waiting[message.ask]) {
      var done = waiting[message.ask], value = null;
      delete waiting[message.ask];
      try { value = message.value == null ? null : JSON.parse(message.value); } catch (e) { }
      done(value);
    } else if (message.type === 'message') heard.slice().forEach(function (hear) { hear(String(message.text)); });
  } });
  window.addEventListener('error', function (event) {
    if (event instanceof ErrorEvent) send({ type: 'error', text: String(event.message || 'an error').slice(0, 300) });
  });
  Object.defineProperty(window, 'capri', { value: Object.freeze({
    say: function (text) { send({ type: 'say', text: String(text).slice(0, 1000) }); },
    save: function (key, value) { send({ type: 'save', key: String(key), value: value === undefined ? null : JSON.stringify(value) }); },
    load: function (key) { return new Promise(function (resolve) { var ask = next++; waiting[ask] = resolve; send({ type: 'load', key: String(key), ask: ask }); }); },
    close: function () { send({ type: 'close' }); },
    onMessage: function (hear) { if (typeof hear === 'function') heard.push(hear); }
  }), writable: false, configurable: false });
})();"""

    /** Capri's rules come first, before any of the app's own markup. */
    fun wrapped(app: App): String =
        "<!DOCTYPE html><html><head><meta http-equiv=\"Content-Security-Policy\" content=\"" + policy(app.hosts) + "\"><meta charset=\"utf-8\">" +
            "<meta name=\"viewport\" content=\"width=device-width, initial-scale=1\"><script>" + BRIDGE + "</script>\n" + app.page

    /** Its own data and blobs, and https on the normal port to a host it lists. */
    fun mayReach(uri: String, hosts: List<String>): Boolean {
        if (uri.startsWith("data:", true) || uri.startsWith("blob:", true) || uri == "about:blank") return true
        // only the scheme and authority matter, and a path may hold characters java.net.URI refuses
        val start = uri.indexOf("://")
        if (start < 0) return false
        val end = (start + 3 until uri.length).firstOrNull { uri[it] == '/' || uri[it] == '?' || uri[it] == '#' } ?: uri.length
        val u = try { java.net.URI(uri.substring(0, end) + "/") } catch (e: Exception) { return false }
        val host = u.host?.lowercase() ?: return false
        return u.scheme.equals("https", true) && (u.port == -1 || u.port == 443) && u.userInfo == null && publicHost(host) && host in hosts
    }

    fun quote(s: String): String {
        val b = StringBuilder("\"")
        for (c in s) when {
            c == '"' || c == '\\' -> b.append('\\').append(c)
            c < ' ' || c == '\u2028' || c == '\u2029' || c == '<' -> b.append(String.format("\\u%04x", c.code))
            else -> b.append(c)
        }
        return b.append('"').toString()
    }

    /** A save into an app's notes; false when the key is bad or the notes would outgrow their room. */
    fun put(store: MutableMap<String, String>, key: String, value: String?): Boolean {
        if (!goodKey.matches(key)) return false
        if (value == null) { store.remove(key); return true }
        val was = store.put(key, value)
        if (encode(store).toByteArray().size <= LARGEST_STORE) return true
        if (was == null) store.remove(key) else store[key] = was
        return false
    }

    fun encode(store: Map<String, String>): String = "{" + store.entries.joinToString(",") { quote(it.key) + ":" + quote(it.value) } + "}"

    fun decode(text: String): MutableMap<String, String> {
        val out = LinkedHashMap<String, String>()
        ModJson.readObject(text)?.forEach { (k, v) -> if (v is String) out[k] = v }
        return out
    }

    fun hash(bytes: ByteArray): String = java.security.MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }

    /** "id:hash,id:hash": on only while the file is exactly the one you said yes to. */
    fun isOn(pref: String, id: String, hash: String) = pref.split(',').contains("$id:$hash")
    fun turn(pref: String, id: String, hash: String?): String =
        (pref.split(',').filter { it.isNotEmpty() && !it.startsWith("$id:") } + listOfNotNull(hash?.let { "$id:$it" })).joinToString(",")

    fun promptLine(apps: List<App>): String {
        if (apps.isEmpty()) return ""
        return "\nMini-apps they turned on (open one only when they want it): " + apps.joinToString("; ") {
            "[[app:${it.tool}|${if (it.takes.isEmpty()) "" else "text"}]] ${it.name}: ${it.about.take(200)}" + if (it.takes.isEmpty()) "" else " Text: ${it.takes}"
        }
    }
}
