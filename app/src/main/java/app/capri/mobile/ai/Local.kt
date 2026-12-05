package app.capri.mobile

import android.content.Context
import android.os.Build
import com.google.ai.edge.litertlm.Backend
import com.google.ai.edge.litertlm.Contents
import com.google.ai.edge.litertlm.Conversation
import com.google.ai.edge.litertlm.ConversationConfig
import com.google.ai.edge.litertlm.Engine
import com.google.ai.edge.litertlm.EngineConfig
import com.google.ai.edge.litertlm.Message
import com.google.ai.edge.litertlm.SamplerConfig
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

class LocalModel(
    val label: String, val file: String, val url: String, val needMb: Int = 2500,
    val minRamMb: Int = 0, val balanced: Boolean = false, val noteEn: String = "", val noteAr: String = "", val sizeMb: Int = 0
)

/** A message meant to be shown to the person as it is (not wrapped as an error). */
class LocalNotice(msg: String) : Exception(msg)

class LocalTest(val ok: Boolean, val loadMs: Long, val genMs: Long, val text: String, val error: String?)

// Runs a .litertlm model on the phone with Google's LiteRT-LM, and downloads models from Hugging Face.
object LocalLlm {
    // Strongest first. minRamMb = the phone memory it is comfortable on; the one marked balanced is what gets recommended.
    val catalog = listOf(
        LocalModel("Gemma 4 E4B, the smartest (about 3.7 GB)", "gemma-4-e4b.litertlm",
            "https://huggingface.co/litert-community/gemma-4-E4B-it-litert-lm/resolve/main/gemma-4-E4B-it.litertlm", 3600, 7000, false,
            "Best answers and Arabic. Needs an 8 GB phone, a bit slower.", "أفضل ردود وأفضل عربي. يحتاج جوال ٨ جيجا وأبطأ شوي.", sizeMb = 3660),
        LocalModel("Gemma 4 E2B, smart and quick (about 2.6 GB)", "gemma-4-e2b.litertlm",
            "https://huggingface.co/litert-community/gemma-4-E2B-it-litert-lm/resolve/main/gemma-4-E2B-it.litertlm", 1900, 5000, true,
            "Recommended: much smarter than the small models, good Arabic, no token needed.", "الموصى به: أذكى بكثير من الموديلات الصغيرة، عربي زين، وما يحتاج توكن.", sizeMb = 2590),
        LocalModel("Qwen2.5 1.5B, balanced (about 1.6 GB)", "qwen2.5-1.5b.litertlm",
            "https://huggingface.co/litert-community/Qwen2.5-1.5B-Instruct/resolve/main/Qwen2.5-1.5B-Instruct_multi-prefill-seq_q8_ekv4096.litertlm", 2000, 3500, false,
            "For phones with 4 GB. Fine in English, weaker in Arabic.", "لجوالات ٤ جيجا. زين بالإنجليزي وأضعف بالعربي.", sizeMb = 1600),
        LocalModel("Qwen3 0.6B, light and quick (about 0.6 GB)", "qwen3-0.6b.litertlm",
            "https://huggingface.co/litert-community/Qwen3-0.6B/resolve/main/Qwen3-0.6B.litertlm", 900, 0, false,
            "For weak phones. Short simple chat only.", "للجوالات الضعيفة. دردشة قصيرة وبسيطة بس.", sizeMb = 600)
    )

    fun totalMb(ctx: Context): Int {
        val mi = android.app.ActivityManager.MemoryInfo()
        (ctx.getSystemService(Context.ACTIVITY_SERVICE) as android.app.ActivityManager).getMemoryInfo(mi)
        return (mi.totalMem / 1_000_000).toInt()
    }
    fun availMb(ctx: Context): Int {
        val mi = android.app.ActivityManager.MemoryInfo()
        (ctx.getSystemService(Context.ACTIVITY_SERVICE) as android.app.ActivityManager).getMemoryInfo(mi)
        return (mi.availMem / 1_000_000).toInt()
    }
    fun recommended(ctx: Context): LocalModel = catalog[LocalTune.recommend(totalMb(ctx), catalog.map { it.minRamMb }, catalog.map { it.balanced })]

    fun dir(ctx: Context): File = File(ctx.filesDir, "models").also { it.mkdirs() }
    fun file(ctx: Context, name: String): File = File(dir(ctx), name)

    // ---------- downloading: resumes where it stopped, retries on a bad connection ----------
    private class Attempt(val ok: Boolean, val fatal: Boolean, val msg: String)

    // Returns null on success, or a short error.
    fun download(ctx: Context, url: String, name: String, token: String, phase: (String) -> Unit = {}, progress: (Int) -> Unit): String? {
        var last = "download failed"
        for (attempt in 1..6) {
            phase("downloading")
            // after two failures on huggingface.co, try the same file on a mirror (it is blocked or slow on some networks)
            val r = try { once(ctx, LocalTune.addressFor(url, attempt), name, token, phase, progress) } catch (e: Exception) { Attempt(false, false, e.message ?: "download failed") }
            if (r.ok) return null
            if (r.fatal) return r.msg
            last = r.msg
            try { Thread.sleep(1500L * attempt) } catch (e: InterruptedException) { return last }
        }
        return last + " (what was downloaded is kept: press download again and it continues)"
    }

    private fun once(ctx: Context, url: String, name: String, token: String, phase: (String) -> Unit, progress: (Int) -> Unit): Attempt {
        val part = File(dir(ctx), "$name.part")
        val shaFile = File(dir(ctx), "$name.sha")
        var expected: String? = try { if (shaFile.exists()) LocalTune.parseEtag(shaFile.readText()) else null } catch (e: Exception) { null }
        var have = if (part.exists()) part.length() else 0L
        var u = url
        var hops = 0
        var conn: HttpURLConnection
        while (true) {
            conn = URL(u).openConnection() as HttpURLConnection
            conn.instanceFollowRedirects = false
            conn.connectTimeout = 20000
            conn.readTimeout = 45000
            conn.setRequestProperty("Accept-Encoding", "identity")
            LocalTune.rangeHeader(have)?.let { conn.setRequestProperty("Range", it) }
            // Only the Hugging Face host gets the token, never the file CDN it redirects to.
            val host = URL(u).host.lowercase()
            if (token.isNotBlank() && URL(u).protocol == "https" && (host == "huggingface.co" || host.endsWith(".huggingface.co"))) {
                conn.setRequestProperty("Authorization", "Bearer " + token.trim())
            }
            val code = conn.responseCode
            // Hugging Face tells us the file's SHA-256 on the first answer: keep it, so a finished file can be checked
            LocalTune.parseEtag(conn.getHeaderField("X-Linked-Etag"))?.let { expected = it; try { shaFile.writeText(it) } catch (e: Exception) { Swallow.note(e) } }
            if (code in 301..308 && hops < 6) {
                u = URL(URL(u), conn.getHeaderField("Location")).toString()
                hops++
                conn.disconnect()
                continue
            }
            if (code == 401 || code == 403) return Attempt(false, true, "HTTP $code: this model needs a Hugging Face token (accept its licence on huggingface.co first)")
            if (code == 404) return Attempt(false, true, "HTTP 404: that file name wasn't found, check the URL")
            if (code == 416) { part.delete(); return Attempt(false, false, "the saved part didn't match, starting over") }
            if (code != 200 && code != 206) return Attempt(false, code in 400..499, "HTTP $code")
            break
        }
        val resumed = conn.responseCode == 206
        if (!resumed && have > 0) { part.delete(); have = 0 }
        val total = if (resumed) LocalTune.contentRangeTotal(conn.getHeaderField("Content-Range")).let { if (it > 0) it else have + conn.contentLengthLong } else conn.contentLengthLong
        if (total > 8_000_000_000L) { conn.disconnect(); return Attempt(false, true, "that file is bigger than 8 GB, I won't download it") }
        if (total > 0) {
            val free = try { android.os.StatFs(dir(ctx).path).availableBytes } catch (e: Exception) { Long.MAX_VALUE }
            val need = LocalTune.spaceNeededBytes(total, have)
            if (free < need) { conn.disconnect(); return Attempt(false, true, "not enough storage: about ${need / 1_000_000} MB free are needed, you have ${free / 1_000_000} MB") }
        }
        var done = have
        var lastPct = -1
        conn.inputStream.use { ins ->
            java.io.FileOutputStream(part, resumed).use { os ->
                val buf = ByteArray(256 * 1024)
                while (true) {
                    val n = ins.read(buf)
                    if (n < 0) break
                    os.write(buf, 0, n)
                    done += n
                    if (total > 0) {
                        val p = (done * 100 / total).toInt()
                        if (p != lastPct) { lastPct = p; progress(p) }
                    }
                }
            }
        }
        if (total > 0 && done < total) return Attempt(false, false, "the connection dropped at ${done * 100 / total}%")
        if (done < 5_000_000L) { part.delete(); return Attempt(false, true, "that file is too small to be a model") }
        // is it really the file that was published? (a damaged model is the most common reason an on-phone AI "doesn't work")
        val want = expected
        if (want != null) {
            phase("checking")
            progress(0)
            val got = sha256(part, total.coerceAtLeast(done)) { progress(it) }
            if (got != want) { part.delete(); return Attempt(false, false, "the downloaded file was damaged, downloading it again") }
        }
        try { shaFile.delete() } catch (e: Exception) { Swallow.note(e) }
        val out = file(ctx, name)
        if (out.exists()) out.delete()
        if (!part.renameTo(out)) return Attempt(false, true, "couldn't save the file")
        close()
        return Attempt(true, false, "")
    }

    private fun sha256(f: File, size: Long, progress: (Int) -> Unit): String {
        val md = java.security.MessageDigest.getInstance("SHA-256")
        var read = 0L; var last = -1
        f.inputStream().use { ins ->
            val buf = ByteArray(1024 * 1024)
            while (true) {
                val n = ins.read(buf); if (n < 0) break
                md.update(buf, 0, n); read += n
                val p = (read * 100 / size.coerceAtLeast(1)).toInt().coerceAtMost(100)
                if (p != last) { last = p; progress(p) }
            }
        }
        return md.digest().joinToString("") { "%02x".format(it) }
    }

    /** Bytes of a half-finished download, so the screen can say "continue from 63%". */
    fun partial(ctx: Context, name: String): Long = File(dir(ctx), "$name.part").let { if (it.exists()) it.length() else 0L }

    fun delete(ctx: Context, name: String) {
        close()
        file(ctx, name).delete(); File(dir(ctx), "$name.part").delete(); File(dir(ctx), "$name.sha").delete()
    }

    // ---------- running ----------
    private var engine: Engine? = null
    private var loaded = ""
    private var conv: Conversation? = null
    private var convKey = ""
    private val held = ArrayList<Pair<String, String>>()
    private val idle = android.os.Handler(android.os.Looper.getMainLooper())
    private val unload = Runnable { close() }

    private fun raw(ctx: Context) = ctx.getSharedPreferences("capri", Context.MODE_PRIVATE)

    fun keepMs(ctx: Context): Long {
        val lv = Prefs(ctx).getI("localKeep", -1)
        return LocalTune.keepMs(if (lv < 0) LocalTune.defaultKeep(totalMb(ctx)) else lv)
    }

    /** Called when GPU is wanted: false if the last GPU attempt never finished (the app was killed), which also switches the setting off. */
    private fun gpuAllowed(ctx: Context, want: Boolean): Boolean {
        if (!want) return false
        val crashed = raw(ctx).getBoolean("gpuTry", false)
        if (crashed) { raw(ctx).edit().putBoolean("gpuTry", false).putBoolean("gpu", false).putBoolean("gpuCrashed", true).commit() }
        return LocalTune.useGpu(want, crashed)
    }

    @Synchronized
    private fun engineFor(ctx: Context, path: String, wantGpu: Boolean): Engine {
        val gpu = gpuAllowed(ctx, wantGpu)
        val key = "$path|$gpu"
        engine?.let { if (loaded == key) return it }
        closeConv()
        try { engine?.close() } catch (e: Exception) { Swallow.note(e) }
        engine = null
        loaded = ""
        val f = File(path)
        val modelMb = (f.length() / 1_000_000).toInt()
        val avail = availMb(ctx)
        if (!LocalTune.memoryOk(avail, modelMb))
            throw LocalNotice(if (L.ar) "ما في ذاكرة كافية لهالموديل (فاضي $avail ميجا والموديل $modelMb). سكّر تطبيقات ثانية أو اختر موديل أصغر." else "not enough free memory for this model ($avail MB free, it is $modelMb MB). Close other apps or pick a smaller model.")
        fun build(useGpu: Boolean): Engine {
            val cfg = EngineConfig(modelPath = path, backend = if (useGpu) Backend.GPU() else Backend.CPU(), cacheDir = ctx.cacheDir.path)
            val e = Engine(cfg)
            e.initialize()
            return e
        }
        var actualGpu = gpu
        val e: Engine = if (gpu) {
            raw(ctx).edit().putBoolean("gpuTry", true).commit()          // a crash inside the graphics driver can't be caught: this flag is how the next start knows
            try { build(true) } catch (x: Throwable) {
                raw(ctx).edit().putBoolean("gpuTry", false).putBoolean("gpu", false).putBoolean("gpuCrashed", true).commit()
                actualGpu = false
                build(false)
            }
        } else build(false)
        engine = e
        loaded = "$path|$actualGpu"
        return e
    }

    private fun closeConv() {
        try { conv?.close() } catch (e: Exception) { Swallow.note(e) }
        conv = null; convKey = ""; held.clear()
    }

    @Synchronized
    fun close() {
        closeConv()
        try { engine?.close() } catch (e: Exception) { Swallow.note(e) }
        engine = null
        loaded = ""
    }

    /** Loads the model before the first message so she answers fast: called when she wakes up. */
    fun warm(ctx: Context) {
        try {
            val p = Prefs(ctx)
            val name = p.getS("localModel", "")
            val f = file(ctx, name)
            if (name.isBlank() || !f.exists()) return
            if ((ctx.getSystemService(Context.POWER_SERVICE) as android.os.PowerManager).isPowerSaveMode) return      // battery saver: load it only when she is actually asked something
            synchronized(this) { engineFor(ctx, f.path, p.getB("gpu", false)) }
            idle.removeCallbacks(unload)
            idle.postDelayed(unload, keepMs(ctx))
        } catch (e: Throwable) { Swallow.note(e) }
    }

    // turns: alternating ("user"|"assistant", text) pairs that end on an assistant turn; user is the new message.
    @Synchronized
    fun chat(ctx: Context, path: String, gpu: Boolean, system: String, turns: List<Pair<String, String>>, user: String, note: String = "", onPartial: ((String) -> Unit)? = null): String {
        idle.removeCallbacks(unload)
        if (Build.VERSION.SDK_INT >= 29 && LocalTune.tooHot((ctx.getSystemService(Context.POWER_SERVICE) as android.os.PowerManager).currentThermalStatus))
            throw LocalNotice(if (L.ar) "الجوال حار مرة. أرتاح شوي عشان يبرد وبعدين نكمل." else "The phone is very hot. I'm resting a moment so it can cool down; try again in a minute.")
        val e = engineFor(ctx, path, gpu)
        val name = File(path).name
        val ctxTokens = LocalTune.ctxTokens(name)
        val (topK, topP, temp) = LocalTune.sampler(name)
        val sent = if (note.isBlank()) user else "($note)\n$user"
        val fit = LocalTune.fit(system, turns, sent, ctxTokens)
        val key = "$path|$loaded|${fit.system.hashCode()}"
        // Keeps the model's memory of the conversation between messages, so each reply only reads the new message instead of the whole prompt again.
        val reuse = conv != null && convKey == key && LocalTune.continues(held, turns) && held.size <= 14 &&
            held.sumOf { LocalTune.tokens(it.second) } + LocalTune.tokens(fit.system) + LocalTune.tokens(sent) < ctxTokens - 700
        fun fresh(): Conversation {
            closeConv()
            val initial = ArrayList<Message>()
            for (t in fit.turns) initial.add(if (t.first == "user") Message.user(t.second) else Message.model(t.second))
            val cfg = ConversationConfig(
                systemInstruction = Contents.of(fit.system),
                initialMessages = initial,
                samplerConfig = SamplerConfig(topK = topK, topP = topP, temperature = temp)
            )
            val c = e.createConversation(cfg)
            conv = c; convKey = key; held.addAll(fit.turns)
            return c
        }
        var timedOut = false
        fun send(c: Conversation, text: String): String {
            val deep = Prefs(ctx).getB("deep", false)   // Deep thinking (from the PC version): the model reasons first, at the cost of a slower answer
            val extra = mapOf<String, Any>("enable_thinking" to deep)
            // Streams the answer as it is produced (and cancels one that runs over 2.5 minutes); engines without that call use the one-shot call.
            val r = LocalStream.run(c, text, extra, onPartial?.let { cb -> { s: String -> cb(LocalTune.clean(s)) } }, if (deep) 300_000L else 150_000L)
            if (r != null) {
                if (r.timedOut) {
                    timedOut = true
                    if (r.cancelled && r.text.isBlank()) throw LocalNotice(if (L.ar) "تمام، وقفت الرد." else "Okay, I stopped the answer.")
                    if (r.text.isBlank()) throw LocalNotice(if (L.ar) "الرد طوّل مرة فوقفته. جرّب مرة ثانية أو اختر موديل أخف." else "The answer took too long, so I stopped it. Try again, or pick a lighter model.")
                }
                return r.text
            }
            // Message.toString() is the reply text in every release (the .text property only exists in newer ones).
            return c.sendMessage(text, extraContext = extra).toString()
        }
        val rawAnswer = try {
            val kept = conv
            send(if (reuse && kept != null) kept else fresh(), fit.user)
        } catch (x: Throwable) {
            if (!reuse) { closeConv(); throw x }
            send(fresh(), fit.user)                               // the kept conversation went bad: start it again once
        }
        val answer = LocalTune.repairTags(LocalTune.clean(rawAnswer))
        if (timedOut) closeConv()                                 // a cancelled conversation must not be reused
        held.add("user" to user); held.add("assistant" to answer)
        // a good answer means the graphics path works: clear the crash flag
        if (raw(ctx).getBoolean("gpuTry", false)) raw(ctx).edit().putBoolean("gpuTry", false).commit()
        idle.postDelayed(unload, keepMs(ctx))
        return answer
    }

    /** A real round trip with timing, for the TEST button: loads the model if needed, asks for one short sentence. */
    @Synchronized
    fun test(ctx: Context, path: String, gpu: Boolean, ar: Boolean): LocalTest {
        val t0 = System.currentTimeMillis()
        return try {
            val wasLoaded = engine != null
            engineFor(ctx, path, gpu)
            val t1 = System.currentTimeMillis()
            closeConv()
            val a = chat(ctx, path, gpu, "You are a friendly assistant. Answer in one short sentence.", emptyList(), if (ar) "قل مرحبا بجملة قصيرة بالعربي." else "Say hello in one short sentence.")
            val t2 = System.currentTimeMillis()
            closeConv()
            LocalTest(a.isNotBlank(), if (wasLoaded) 0L else t1 - t0, t2 - t1, a, if (a.isBlank()) "it answered with nothing" else null)
        } catch (x: Throwable) {
            LocalTest(false, 0, System.currentTimeMillis() - t0, "", LocalTune.friendly(x.message, ar))
        }
    }
}
