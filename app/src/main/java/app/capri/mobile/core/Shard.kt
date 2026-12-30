package app.capri.mobile

import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

// Her shard (from capri-desktop): Capri as one .capri-shard file, to carry her to another device or keep a copy.
// A zip with shard.json saying what it is, then only the entries named here. Nothing goes in unless it is on the lists below, so
// her keys, tokens, addresses and the phone's own details never get near it, and key-shaped text is cut out of her notes.
object Shard {
    const val EXT = ".capri-shard"
    const val FORMAT = "capri-shard"
    const val VERSION = 1
    const val MAX_FILE = 64L * 1024 * 1024
    const val MAX_ENTRIES = 200
    const val MAX_TEXT = 1024 * 1024
    const val MAX_PACK = 5 * 1024 * 1024
    const val LEFT_OUT = "[key left out]"

    class Bad(msg: String) : Exception(msg)

    /** The settings that are her rather than this phone: how she talks, sounds and looks. Keys, tokens, addresses and devices stay out. */
    val SETTINGS = setOf(
        "nick", "lang", "replyLang", "replyLen", "memoryLen", "bubbleTime", "tone", "charm", "theme", "mainframeLook", "modAccent",
        "popHi", "popLo", "popPreset", "chimeSet", "introStyle", "ttsPitch", "ttsSpeed", "voiceGlitch", "voiceLayers", "voiceRobot",
        "arPitch", "arVoice", "kokoroVoice", "briefCity", "musicApp", "favCounts", "faith", "prayerCity", "prayerMethod", "prayerHanafi", "prayerRemind", "prayerEarly", "companion", "skills", "sttLang", "replyCache", "voiceFx",
        "freshContext", "arDialect", "points", "motionMode", "uiSounds", "simpleUi", "legacyUi", "uiChosen", "mfPins", "mfAll", "legacyAllTools", "chessClock", "chessSounds",
        "j3dQuality", "j3dFps", "j3dGlasses", "j3dLight", "j3dSize", "j3dGuitar", "j3dIdle", "j3dFloat", "j3dLightMoved"
    )

    private val keyShaped = Regex(
        "(?<![A-Za-z0-9])(?:sk-(?:ant-|proj-)?[A-Za-z0-9_-]{16,}|nvapi-[A-Za-z0-9_-]{16,}|gh[pousr]_[A-Za-z0-9]{20,}|github_pat_[A-Za-z0-9_]{20,}|xox[abposr]-[A-Za-z0-9-]{10,}" +
            "|AIza[0-9A-Za-z_-]{30,}|hf_[A-Za-z0-9]{20,}|gsk_[A-Za-z0-9]{20,}|AKIA[0-9A-Z]{16}|[MN][A-Za-z0-9]{23,25}\\.[A-Za-z0-9_-]{6}\\.[A-Za-z0-9_-]{27,})"
    )
    private val packName = Regex("^mods/([a-z0-9][a-z0-9-]{0,47})\\.capri-companion$")

    fun scrub(text: String): String = keyShaped.replace(text, LEFT_OUT)

    class Contents(
        val made: String, val capri: String,
        val settings: Map<String, Any>, val notes: String, val personality: String,
        val companions: Map<String, ByteArray>
    )

    // ---- writing ----
    private fun q(s: String): String {
        val b = StringBuilder("\"")
        for (c in s) when {
            c == '"' -> b.append("\\\""); c == '\\' -> b.append("\\\\"); c == '\n' -> b.append("\\n"); c == '\r' -> b.append("\\r"); c == '\t' -> b.append("\\t")
            c < ' ' -> b.append(String.format("\\u%04x", c.code)); else -> b.append(c)
        }
        return b.append('"').toString()
    }

    private fun settingsJson(m: Map<String, Any>): String =
        m.entries.sortedBy { it.key }.joinToString(",\n", "{\n", "\n}") { (k, v) ->
            "  " + q(k) + ": " + when (v) { is Boolean -> v.toString(); is Int -> v.toString(); else -> q(scrub(v.toString()).take(4000)) }
        }

    fun make(settings: Map<String, Any>, notes: String, personality: String, companions: Map<String, ByteArray>, made: String): ByteArray {
        val keep = settings.filter { (k, v) -> k in SETTINGS && (v is Boolean || v is Int || v is String) }
        val out = ByteArrayOutputStream()
        ZipOutputStream(out).use { z ->
            fun put(name: String, data: ByteArray) { z.putNextEntry(ZipEntry(name)); z.write(data); z.closeEntry() }
            put("shard.json", ("{\n  \"format\": \"$FORMAT\",\n  \"version\": $VERSION,\n  \"made\": " + q(made) + ",\n  \"capri\": \"android\"\n}").toByteArray())
            put("settings.json", settingsJson(keep).toByteArray())
            put("her/me.md", scrub(notes).take(MAX_TEXT).toByteArray())
            put("her/personality.md", scrub(personality).take(MAX_TEXT).toByteArray())
            for ((id, bytes) in companions.entries.sortedBy { it.key }) if (packName.matches("mods/$id.capri-companion") && bytes.size <= MAX_PACK) put("mods/$id.capri-companion", bytes)
        }
        return out.toByteArray()
    }

    // ---- reading ----
    fun isShard(bytes: ByteArray): Boolean = try {
        ZipInputStream(ByteArrayInputStream(bytes)).use { z -> var n = 0; var found = false
            while (n++ < 5) { val e = z.nextEntry ?: break; if (e.name == "shard.json") { found = true; break } }
            found }
    } catch (e: Exception) { false }

    private fun readLimited(z: ZipInputStream, limit: Int): ByteArray {
        val out = ByteArrayOutputStream(); val buf = ByteArray(8192)
        while (true) { val n = z.read(buf); if (n < 0) break; out.write(buf, 0, n); if (out.size() > limit) throw Bad("That shard has a file that is too big.") }
        return out.toByteArray()
    }

    /** A tiny reader for the flat {"key": value} objects a shard holds; values are strings, whole numbers or true/false. */
    fun flatJson(raw: String): Map<String, Any> {
        val res = LinkedHashMap<String, Any>(); var i = 0; val n = raw.length
        fun ws() { while (i < n && raw[i].isWhitespace()) i++ }
        fun str(): String {
            if (i >= n || raw[i] != '"') throw Bad("That shard's settings are damaged.")
            i++; val b = StringBuilder()
            while (i < n && raw[i] != '"') {
                if (raw[i] == '\\' && i + 1 < n) {
                    i++
                    when (raw[i]) { 'n' -> b.append('\n'); 'r' -> b.append('\r'); 't' -> b.append('\t')
                        'u' -> { if (i + 4 >= n) throw Bad("That shard's settings are damaged."); b.append(raw.substring(i + 1, i + 5).toInt(16).toChar()); i += 4 }
                        else -> b.append(raw[i]) }
                } else b.append(raw[i])
                i++
            }
            if (i >= n) throw Bad("That shard's settings are damaged.")
            i++; return b.toString()
        }
        ws(); if (i >= n || raw[i] != '{') throw Bad("That shard's settings are damaged."); i++
        while (true) {
            ws(); if (i < n && raw[i] == '}') break
            val k = str(); ws(); if (i >= n || raw[i] != ':') throw Bad("That shard's settings are damaged."); i++; ws()
            val v: Any = when {
                i < n && raw[i] == '"' -> str()
                raw.startsWith("true", i) -> { i += 4; true }
                raw.startsWith("false", i) -> { i += 5; false }
                else -> { val s = i; while (i < n && (raw[i] == '-' || raw[i].isDigit())) i++; raw.substring(s, i).toIntOrNull() ?: throw Bad("That shard's settings are damaged.") }
            }
            res[k] = v; ws()
            if (i < n && raw[i] == ',') i++ else { ws(); if (i < n && raw[i] == '}') break else throw Bad("That shard's settings are damaged.") }
        }
        return res
    }

    fun read(bytes: ByteArray): Contents {
        if (bytes.size > MAX_FILE) throw Bad("That shard is too big.")
        var manifest: Map<String, Any>? = null
        var settings: Map<String, Any> = emptyMap(); var notes = ""; var persona = ""
        val packs = LinkedHashMap<String, ByteArray>()
        var count = 0
        try {
            ZipInputStream(ByteArrayInputStream(bytes)).use { z ->
                while (true) {
                    val e = z.nextEntry ?: break
                    if (++count > MAX_ENTRIES) throw Bad("That shard has too many files.")
                    if (e.isDirectory) continue
                    when (e.name) {
                        "shard.json" -> manifest = flatJson(readLimited(z, 4096).toString(Charsets.UTF_8))
                        "settings.json" -> settings = flatJson(readLimited(z, MAX_TEXT).toString(Charsets.UTF_8))
                        "her/me.md" -> notes = readLimited(z, MAX_TEXT).toString(Charsets.UTF_8)
                        "her/personality.md" -> persona = readLimited(z, MAX_TEXT).toString(Charsets.UTF_8)
                        else -> { val m = packName.matchEntire(e.name); if (m != null) packs[m.groupValues[1]] = readLimited(z, MAX_PACK) }   // anything else is ignored, never written anywhere
                    }
                }
            }
        } catch (e: Bad) { throw e } catch (e: Exception) { throw Bad("That isn't a readable shard file.") }
        val man = manifest ?: throw Bad("That isn't a Capri shard.")
        if (man["format"] != FORMAT) throw Bad("That isn't a Capri shard.")
        val v = man["version"] as? Int ?: throw Bad("That isn't a Capri shard.")
        if (v > VERSION) throw Bad("That shard is from a newer Capri. Update the app first.")
        val okSettings = settings.filter { (k, x) -> k in SETTINGS && (x is Boolean || x is Int || x is String) }
            .mapValues { (_, x) -> if (x is String) scrub(x).take(4000) else x }
        return Contents(man["made"] as? String ?: "", man["capri"] as? String ?: "", okSettings, scrub(notes), scrub(persona), packs)
    }
}
