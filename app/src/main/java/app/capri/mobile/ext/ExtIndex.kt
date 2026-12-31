package app.capri.mobile

import java.net.URL

// Mihon's extension stores, in the forms they come in: the old repo.json + index.min.json, and the newer store index as JSON or protobuf.
// Only lists are read here, no code. Pure, unit tested.
object ExtIndex {
    class Src(val id: String, val name: String, val lang: String, val home: String = "")
    class Ext(val name: String, val pkg: String, val apk: String, val lib: String, val code: Long, val version: String, val adult: Boolean, val sources: List<Src>, val icon: String = "")

    /** [list]: extensions when the file holds them; otherwise [next] is the address to read them from. [key] is the signer's fingerprint. */
    class Store(val name: String, val key: String, val list: List<Ext>?, val next: String = "", val nextIsStore: Boolean = false)

    fun supported(e: Ext) = e.lib == "1.6"

    /** A source's language code as a name a person reads, in Arabic or in English. */
    fun langName(code: String, ar: Boolean): String = when (code.lowercase()) {
        "all", "multi" -> if (ar) "كل اللغات" else "Multi-language"
        "", "other" -> if (ar) "غير محددة" else "Other"
        else -> {
            val screen = java.util.Locale.forLanguageTag(if (ar) "ar" else "en")
            java.util.Locale.forLanguageTag(code).getDisplayName(screen).ifEmpty { code }
        }
    }

    /** One language for an extension's place in the list: its own, or "multi" when its sources speak several. */
    fun group(e: Ext): String = e.sources.map { it.lang.lowercase() }.distinct().let { l -> if (l.size == 1) l[0] else if (l.isEmpty()) "other" else "multi" }

    /** The order of the language groups: the reader's own first, then English, then the rest by name, mixed ones last. */
    fun rank(code: String, ar: Boolean): String = when (code) {
        if (ar) "ar" else "en" -> "0"
        if (ar) "en" else "ar" -> "1"
        "all", "multi" -> "3"
        else -> "2" + langName(code, ar)
    }

    fun parse(bytes: ByteArray, address: String): Store {
        val first = bytes.firstOrNull { it.toInt() > 32 }?.toInt()?.toChar() ?: throw IllegalArgumentException("empty")
        return when (first) {
            '[' -> {
                // the old list alone does not say who signs: repo.json next to it does
                require(address.endsWith("/index.min.json")) { "not an extension store" }
                Store("", "", null, address.removeSuffix("index.min.json") + "repo.json", true)
            }
            '{' -> json(String(bytes), address)
            else -> proto(bytes, address)
        }
    }

    private fun join(address: String, to: String) = if (to.isEmpty()) "" else URL(URL(address), to).toString()
    private fun obj(v: Any?) = v as? Map<*, *> ?: emptyMap<String, Any>()
    private fun str(v: Any?) = when (v) { is String -> v; is Double -> v.toLong().toString(); else -> "" }
    private fun items(v: Any?) = (v as? List<*>).orEmpty().map { obj(it) }

    private fun json(text: String, address: String): Store {
        val m = ModJson.readObject(text) ?: throw IllegalArgumentException("not an extension store")
        val meta = obj(m["meta"])
        val v2 = str(m["index_v2"])
        if (v2.isNotEmpty()) return Store(str(meta["name"]), str(meta["signingKeyFingerprint"]), null, join(address, v2), true)
        if (meta.isNotEmpty()) return Store(str(meta["name"]), str(meta["signingKeyFingerprint"]), null, address.substringBeforeLast('/') + "/index.min.json")
        val next = str(m["extensionListUrl"])
        val inner = obj(m["extensionList"])
        require(next.isNotEmpty() || inner.isNotEmpty() || m["extensions"] != null) { "not an extension store" }
        val list = if (inner.isNotEmpty()) extensions(items(inner["extensions"]), address) else if (m["extensions"] != null) extensions(items(m["extensions"]), address) else null
        return Store(str(m["name"]), str(m["signingKey"]), list, join(address, next))
    }

    private fun extensions(all: List<Map<*, *>>, address: String) = all.mapNotNull { e ->
        val res = obj(e["resources"])
        val warning = e["contentWarning"].toString()
        ext(str(e["name"]), str(e["packageName"]), join(address, str(res["apkUrl"])), str(e["extensionLib"]), str(e["versionCode"]).toLongOrNull() ?: 0, str(e["versionName"]),
            warning.endsWith("NSFW") || warning == "3.0", items(e["sources"]).map { Src(str(it["id"]), str(it["name"]), str(it["language"]), str(it["homeUrl"])) }, join(address, str(res["iconUrl"])))
    }

    private fun ext(name: String, pkg: String, apk: String, lib: String, code: Long, version: String, adult: Boolean, sources: List<Src>, icon: String): Ext? =
        if (!Regex("[A-Za-z][A-Za-z0-9_]*(\\.[A-Za-z0-9_]+)+").matches(pkg) || pkg.length > 150 || !apk.startsWith("http")) null
        else Ext(name.removePrefix("Tachiyomi: ").take(100), pkg, apk, lib, code, version.take(30), adult, sources.take(100), if (icon.startsWith("http") && icon.length < 500) icon else "")

    /** The old index.min.json. */
    fun parseOld(text: String, address: String): List<Ext> {
        val root = ModJson.readObject("{\"a\":$text}") ?: return emptyList()
        return items(root["a"]).mapNotNull { e ->
            val version = str(e["version"])
            ext(str(e["name"]), str(e["pkg"]), join(address, "apk/" + str(e["apk"])), version.substringBeforeLast('.'), str(e["code"]).toLongOrNull() ?: 0, version,
                str(e["nsfw"]) == "1", items(e["sources"]).map { Src(str(it["id"]), str(it["name"]), str(it["lang"]), str(it["baseUrl"])) }, join(address, "icon/" + str(e["pkg"]) + ".png"))
        }
    }

    /** A list file named by [Store.next]: JSON or protobuf. */
    fun parseList(bytes: ByteArray, address: String): List<Ext> = when (bytes.firstOrNull { it.toInt() > 32 }?.toInt()?.toChar()) {
        '[' -> parseOld(String(bytes), address)
        '{' -> extensions(items(ModJson.readObject(String(bytes))?.get("extensions")), address)
        null -> emptyList()
        else -> protoList(Proto(bytes), address)
    }

    // ---- protobuf: just enough to walk the fields ----

    private class Proto(val b: ByteArray, var at: Int = 0, val end: Int = b.size) {
        var field = 0
        var number = 0L
        var bytes: Proto? = null

        private fun varint(): Long {
            var out = 0L
            var shift = 0
            while (true) {
                require(at < end && shift < 64) { "broken list" }
                val c = b[at++].toInt()
                out = out or ((c and 127).toLong() shl shift)
                if (c and 128 == 0) return out
                shift += 7
            }
        }

        fun next(): Boolean {
            if (at >= end) return false
            val tag = varint()
            field = (tag ushr 3).toInt(); number = 0; bytes = null
            when ((tag and 7).toInt()) {
                0 -> number = varint()
                1 -> skip(8)
                2 -> { val n = varint(); require(n >= 0 && n <= end - at) { "broken list" }; bytes = Proto(b, at, at + n.toInt()); at += n.toInt() }
                5 -> skip(4)
                else -> throw IllegalArgumentException("broken list")
            }
            return true
        }

        private fun skip(n: Int) { require(n <= end - at) { "broken list" }; at += n }
        fun text() = bytes?.let { String(b, it.at, it.end - it.at) }.orEmpty()
    }

    private fun proto(bytes: ByteArray, address: String): Store {
        val p = Proto(bytes)
        var name = ""; var key = ""; var next = ""
        var list: List<Ext>? = null
        while (p.next()) when (p.field) {
            1 -> name = p.text()
            3 -> key = p.text()
            101 -> list = p.bytes?.let { protoList(it, address) }
            102 -> next = p.text()
        }
        require(list != null || next.isNotEmpty()) { "not an extension store" }
        return Store(name, key, list, join(address, next))
    }

    private fun protoList(p: Proto, address: String): List<Ext> {
        val out = ArrayList<Ext>()
        while (p.next()) if (p.field == 1) p.bytes?.let { protoExt(it, address) }?.let { out.add(it) }
        return out
    }

    private fun protoExt(p: Proto, address: String): Ext? {
        var name = ""; var pkg = ""; var apk = ""; var lib = ""; var code = 0L; var version = ""; var warning = 0L; var icon = ""
        val sources = ArrayList<Src>()
        while (p.next()) when (p.field) {
            1 -> name = p.text()
            2 -> pkg = p.text()
            3 -> p.bytes?.let { r -> while (r.next()) when (r.field) { 1 -> apk = join(address, r.text()); 2 -> icon = join(address, r.text()) } }
            4 -> lib = p.text()
            5 -> code = p.number
            6 -> version = p.text()
            7 -> warning = p.number
            8 -> p.bytes?.let { s ->
                var id = 0L; var sn = ""; var lang = ""; var home = ""
                while (s.next()) when (s.field) { 1 -> id = s.number; 2 -> sn = s.text(); 3 -> lang = s.text(); 4 -> home = s.text() }
                sources.add(Src(id.toString(), sn, lang, home))
            }
        }
        return ext(name, pkg, apk, lib, code, version, warning == 3L, sources, icon)
    }
}
