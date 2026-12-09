package app.capri.mobile

import android.content.Context
import android.graphics.Color

class Provider(val name: String, val url: String, val model: String, val keyPage: String = "")

object Providers {
    val all = listOf(
        Provider("Gemini (free key)", "https://generativelanguage.googleapis.com/v1beta/openai", "gemini-2.5-flash", "https://aistudio.google.com/apikey"),
        Provider("Groq (free key, very fast)", "https://api.groq.com/openai/v1", "llama-3.3-70b-versatile", "https://console.groq.com/keys"),
        Provider("NVIDIA (free key)", "https://integrate.api.nvidia.com/v1", "meta/llama-3.3-70b-instruct", "https://build.nvidia.com"),
        Provider("OpenRouter (free models)", "https://openrouter.ai/api/v1", "meta-llama/llama-3.3-70b-instruct:free", "https://openrouter.ai/keys"),
        Provider("Cerebras (free key, fast)", "https://api.cerebras.ai/v1", "llama-3.3-70b", "https://cloud.cerebras.ai"),
        Provider("Mistral", "https://api.mistral.ai/v1", "mistral-small-latest", "https://console.mistral.ai/api-keys"),
        Provider("OpenAI", "https://api.openai.com/v1", "gpt-4o-mini", "https://platform.openai.com/api-keys"),
        Provider("Claude", "https://api.anthropic.com/v1", "claude-sonnet-4-6", "https://console.anthropic.com/settings/keys"),
        Provider("DeepSeek", "https://api.deepseek.com/v1", "deepseek-chat", "https://platform.deepseek.com/api_keys"),
        Provider("xAI Grok", "https://api.x.ai/v1", "grok-3-mini", "https://console.x.ai"),
        Provider("Together", "https://api.together.xyz/v1", "meta-llama/Llama-3.3-70B-Instruct-Turbo", "https://api.together.ai/settings/api-keys"),
        Provider("SambaNova (free key)", "https://api.sambanova.ai/v1", "Meta-Llama-3.3-70B-Instruct", "https://cloud.sambanova.ai/apis"),
        Provider("Fireworks", "https://api.fireworks.ai/inference/v1", "accounts/fireworks/models/llama-v3p3-70b-instruct", "https://fireworks.ai/account/api-keys"),
        Provider("Hugging Face", "https://router.huggingface.co/v1", "meta-llama/Llama-3.3-70B-Instruct", "https://huggingface.co/settings/tokens"),
        Provider("On this phone (offline model)", "", ""),
        Provider("Custom or local server (OpenAI-compatible)", "", ""),
        // added later: appended so the numbers saved by older versions still point at the same provider
        Provider("Zhipu GLM (free flash model)", "https://api.z.ai/api/paas/v4", "glm-4.5-flash", "https://z.ai/manage-apikey/apikey-list"),
        Provider("GitHub Models (free with a token)", "https://models.github.ai/inference", "openai/gpt-4o-mini", "https://github.com/settings/tokens"),
        Provider("SiliconFlow (free small models)", "https://api.siliconflow.com/v1", "Qwen/Qwen2.5-7B-Instruct", "https://cloud.siliconflow.com/account/ak"),
        Provider("Perplexity (answers with sources)", "https://api.perplexity.ai", "sonar", "https://www.perplexity.ai/settings/api"),
        Provider("Moonshot Kimi", "https://api.moonshot.ai/v1", "kimi-latest", "https://platform.moonshot.ai/console/api-keys"),
        Provider("Qwen (Alibaba)", "https://dashscope-intl.aliyuncs.com/compatible-mode/v1", "qwen-plus", "https://bailian.console.alibabacloud.com/?apiKey=1"),
        Provider("Cohere", "https://api.cohere.ai/compatibility/v1", "command-a-03-2025", "https://dashboard.cohere.com/api-keys"),
        Provider("DeepInfra", "https://api.deepinfra.com/v1/openai", "meta-llama/Llama-3.3-70B-Instruct", "https://deepinfra.com/dash/api_keys"),
        Provider("Hyperbolic", "https://api.hyperbolic.xyz/v1", "meta-llama/Llama-3.3-70B-Instruct", "https://app.hyperbolic.xyz/settings"),
        Provider("Ollama (this phone via Termux, or your PC)", "http://127.0.0.1:11434/v1", "llama3.2", "https://ollama.com"),
        Provider("LM Studio (your PC)", "http://127.0.0.1:1234/v1", "local-model", "https://lmstudio.ai")
    )
    val LOCAL = all.indexOfFirst { it.name.startsWith("On this phone") }
    val CUSTOM = all.indexOfFirst { it.name.startsWith("Custom or local") }
    val GROQ = 1
}

class Prefs(ctx: Context) {
    val filesDir: java.io.File = ctx.applicationContext.filesDir
    private val p = ctx.getSharedPreferences("capri", Context.MODE_PRIVATE)

    // A value saved under the wrong type (an old build, a pasted backup) must never crash her: fall back to the default.
    fun getS(k: String, d: String): String = try { p.getString(k, d) ?: d } catch (e: ClassCastException) { d }
    fun putS(k: String, v: String) { p.edit().putString(k, v).apply() }
    fun getB(k: String, d: Boolean): Boolean = try { p.getBoolean(k, d) } catch (e: ClassCastException) { d }
    fun putB(k: String, v: Boolean) { p.edit().putBoolean(k, v).apply() }
    fun getI(k: String, d: Int): Int = try { p.getInt(k, d) } catch (e: ClassCastException) { d }
    fun putI(k: String, v: Int) { p.edit().putInt(k, v).apply() }
    fun getL(k: String, d: Long): Long = try { p.getLong(k, d) } catch (e: ClassCastException) { d }
    fun putL(k: String, v: Long) { p.edit().putLong(k, v).apply() }

    fun isEmpty(): Boolean = p.all.isEmpty()
    fun raw(k: String): Any? = p.all[k]
    fun remove(k: String) { p.edit().remove(k).apply() }
    /** Safe mode: save the ordinary settings to a text file in the app folder, then clear them (keys and choices stay). Returns how many were cleared. */
    fun safeReset(ctx: Context): Int {
        val all = p.all
        try { java.io.File(ctx.filesDir, "settings-backup-" + System.currentTimeMillis() + ".txt").writeText(SafeMode.backupText(all)) } catch (e: Exception) { Swallow.note(e) }
        val gone = SafeMode.toReset(all.keys)
        val ed = p.edit(); for (k in gone) ed.remove(k); ed.apply()
        return gone.size
    }
    fun keysStartingWith(prefix: String): List<String> = p.all.keys.filter { it.startsWith(prefix) }

    // Every provider keeps its own key, model and address, so several can be filled in at once.
    val cur: Int get() = getI("provider", 0).coerceIn(0, Providers.all.size - 1)
    fun url(i: Int): String = getS("u$i", Providers.all[i].url).ifBlank { Providers.all[i].url }
    fun key(i: Int): String = Secret.dec(getS("k$i", "")).trim()
    fun model(i: Int): String = getS("m$i", Providers.all[i].model).trim()
    fun putUrl(i: Int, v: String) = putS("u$i", v.trim())
    fun putKey(i: Int, v: String) = putS("k$i", Secret.enc(v.trim()))

    // Other secrets (voice key, ears key, Hugging Face token) are encrypted the same way.
    fun getSecret(k: String): String = Secret.dec(getS(k, "")).trim()
    fun putSecret(k: String, v: String) = putS(k, Secret.enc(v.trim()))

    // The key you saved for whichever provider lives at this address (so Gemini voice can reuse the Gemini brain key).
    fun keyForUrl(url: String): String {
        val host = Net.hostOf(url)
        if (host.isEmpty()) return ""
        for (i in Providers.all.indices) {
            if (i == Providers.LOCAL) continue
            if (Net.hostOf(url(i)) == host && key(i).isNotEmpty()) return key(i)
        }
        return ""
    }
    fun putModel(i: Int, v: String) = putS("m$i", v.trim())

    // Settings backup. Keys and tokens only go in when asked.
    fun dump(includeSecrets: Boolean): String {
        val o = org.json.JSONObject()
        val secret = Regex("^(k\\d+|voiceKey|sttKey|hfToken)$")
        for ((k, v) in p.all) {
            if (k == "history" || (k.startsWith("char:") && k.endsWith(":history")) || (!includeSecrets && secret.matches(k))) continue
            if (secret.matches(k) && v is String) o.put(k, Secret.dec(v))
            else if (v is Boolean || v is Int || v is String || v is Long) o.put(k, v)
        }
        return o.toString()
    }

    fun restore(json: String) {
        val o = org.json.JSONObject(json)
        val e = p.edit()
        val secret = Regex("^(k\\d+|voiceKey|sttKey|hfToken)$")
        for (k in o.keys()) {
            if (k == "pluginApi" || k == "queue" || k == "actlog") continue   // never switched on or filled in from a pasted backup
            when (val v = o.get(k)) {
                is String -> e.putString(k, if (secret.matches(k)) Secret.enc(v) else v)
                is Boolean -> e.putBoolean(k, v)
                is Int -> e.putInt(k, v)
                is Long -> e.putLong(k, v)
            }
        }
        e.apply()
    }

    fun addNote(note: String) {
        val old = getS("notes", "")
        val new = Memory.add(old, note)
        if (new != old) putS("notes", new)
    }
}

object Themes {
    val names = listOf("Night City", "Crimson", "Bubblegum", "Cyber Cyan", "Royal", "Toxic")
    private val colors = listOf("#E84246", "#FF2A6D", "#FF77C8", "#00E5FF", "#7A5CFF", "#A6FF00")

    // A mod can set its own accent; otherwise the chosen theme decides.
    fun accentHex(p: Prefs): String {
        val custom = p.getS("modAccent", "")
        return if (custom.matches(Regex("#[0-9A-Fa-f]{6}"))) custom else colors[p.getI("theme", 0).coerceIn(0, colors.size - 1)]
    }
    fun accent(p: Prefs): Int = Color.parseColor(accentHex(p))
}

// How fond she is of them. Grows as they chat and spend time with her; it colours how she talks, never shown as a number to her.
object Charm {
    private val steps = listOf(0, 40, 160, 480, 1200)
    private val en = listOf("Strangers", "Acquaintances", "Choombas", "Close", "Ride or die")
    private val ar = listOf("غرباء", "معارف", "أصدقاء", "مقرّبين", "للموت")

    fun level(points: Int): Int = steps.indexOfLast { points >= it }.coerceAtLeast(0)
    fun label(points: Int): String = (if (L.ar) ar else en)[level(points)]
    fun progress(points: Int): Int {
        val l = level(points)
        if (l >= steps.size - 1) return 100
        return ((points - steps[l]) * 100 / (steps[l + 1] - steps[l])).coerceIn(0, 100)
    }
    fun add(p: Prefs, n: Int) { p.putI("charm", p.getI("charm", 0) + n) }
}
