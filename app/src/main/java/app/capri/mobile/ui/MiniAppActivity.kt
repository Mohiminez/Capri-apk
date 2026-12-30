package app.capri.mobile

import android.annotation.SuppressLint
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.webkit.JavascriptInterface
import android.webkit.RenderProcessGoneDetail
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Toast
import java.io.File

/** Mini-app files and their notes: filesDir/miniapps/<id>.capri-app and <id>.json. */
object MiniAppStore {
    class Entry(val app: MiniApps.App, val hash: String, val on: Boolean)

    private fun dir(ctx: Context) = File(ctx.filesDir, "miniapps").also { it.mkdirs() }
    private fun file(ctx: Context, id: String) = File(dir(ctx), id + MiniApps.EXT)

    fun all(ctx: Context): List<Entry> {
        val pref = Prefs(ctx).getS("miniAppsOn", "")
        return (dir(ctx).listFiles() ?: emptyArray()).filter { it.name.endsWith(MiniApps.EXT) && it.length() <= MiniApps.LARGEST }.sortedBy { it.name }.mapNotNull { f ->
            try {
                val bytes = f.readBytes()
                val app = MiniApps.parse(bytes.toString(Charsets.UTF_8))
                val hash = MiniApps.hash(bytes)
                if (app.id + MiniApps.EXT != f.name) null else Entry(app, hash, MiniApps.isOn(pref, app.id, hash))
            } catch (e: Exception) { Swallow.note(e); null }
        }
    }

    /** True when another file already has this id. */
    fun replaces(ctx: Context, id: String, bytes: ByteArray) = file(ctx, id).let { it.exists() && !it.readBytes().contentEquals(bytes) }

    /** Saves a picked file. It stays off until you turn it on, and a different file never inherits the old one's notes. */
    fun install(ctx: Context, bytes: ByteArray): MiniApps.App {
        val app = MiniApps.parse(bytes.toString(Charsets.UTF_8))
        if (replaces(ctx, app.id, bytes)) notes(ctx, app.id).delete()
        file(ctx, app.id).writeBytes(bytes)
        turn(ctx, app.id, null)
        return app
    }

    fun turn(ctx: Context, id: String, hash: String?) {
        val p = Prefs(ctx)
        p.putS("miniAppsOn", MiniApps.turn(p.getS("miniAppsOn", ""), id, hash))
    }

    fun remove(ctx: Context, id: String) { turn(ctx, id, null); file(ctx, id).delete(); notes(ctx, id).delete() }

    fun notes(ctx: Context, id: String) = File(dir(ctx), "$id.json")

    fun saveNotes(ctx: Context, id: String, text: String) {
        val tmp = File(dir(ctx), "$id.json.new")
        tmp.writeText(text)
        if (!tmp.renameTo(notes(ctx, id))) throw java.io.IOException("could not save notes")
    }

    fun promptLine(ctx: Context): String = MiniApps.promptLine(all(ctx).filter { it.on }.map { it.app })

    /** Opens a mini-app that is on, by its tool name. False when none has that name. */
    fun open(ctx: Context, tool: String, text: String): Boolean {
        val e = all(ctx).firstOrNull { it.on && it.app.tool == tool.trim().lowercase() } ?: return false
        var handed = text.trim()
        if (handed.length > MiniApps.LARGEST_HANDED) return false
        handed = Shield.redact(handed)   // never hand a key to a mini-app
        ctx.startActivity(Intent(ctx, MiniAppActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK).putExtra("id", e.app.id).putExtra("text", handed))
        return true
    }
}

class MiniAppActivity : Activity() {
    private var web: WebView? = null
    private var app: MiniApps.App? = null
    private var notes: MutableMap<String, String> = LinkedHashMap()
    private var lastSaid = 0L
    private var second = 0L
    private var heard = 0

    @SuppressLint("SetJavaScriptEnabled", "AddJavascriptInterface")
    override fun onCreate(state: Bundle?) {
        super.onCreate(state)
        val entry = MiniAppStore.all(this).firstOrNull { it.app.id == intent.getStringExtra("id") && it.on }
        if (entry == null) { finish(); return }
        val a = entry.app
        app = a
        title = a.name
        notes = try { MiniApps.decode(MiniAppStore.notes(this, a.id).takeIf { it.exists() && it.length() <= MiniApps.LARGEST_STORE }?.readText() ?: "") } catch (e: Exception) { LinkedHashMap() }
        val w = WebView(this)
        web = w
        val s = w.settings
        s.javaScriptEnabled = true
        s.allowFileAccess = false
        s.allowContentAccess = false
        s.databaseEnabled = false
        s.domStorageEnabled = false
        s.setGeolocationEnabled(false)
        s.javaScriptCanOpenWindowsAutomatically = false
        s.cacheMode = WebSettings.LOAD_NO_CACHE
        s.blockNetworkLoads = a.hosts.isEmpty()
        w.addJavascriptInterface(Bridge(), "capriNative")
        w.webViewClient = object : WebViewClient() {
            // the app never leaves its own page
            override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest) = true
            override fun shouldInterceptRequest(view: WebView, request: WebResourceRequest): WebResourceResponse? =
                if (MiniApps.mayReach(request.url.toString(), a.hosts)) null
                else WebResourceResponse("text/plain", "utf-8", 403, "Blocked", emptyMap<String, String>(), "".byteInputStream())
            // a page that runs its renderer out of memory closes its own box, not Capri
            override fun onRenderProcessGone(view: WebView, detail: RenderProcessGoneDetail): Boolean { web = null; view.destroy(); finish(); return true }
            override fun onPageFinished(view: WebView, url: String?) { hand(intent.getStringExtra("text") ?: "") }
        }
        setContentView(w)
        w.loadDataWithBaseURL("https://miniapp.invalid/", MiniApps.wrapped(a), "text/html", "utf-8", null)
    }

    private fun tellPage(json: String) { web?.evaluateJavascript("window.__capriHear && window.__capriHear($json)", null) }
    private fun hand(text: String) { if (text.isNotEmpty()) tellPage("{\"type\":\"message\",\"text\":" + MiniApps.quote(text) + "}") }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        // another app's text must never land in the one on screen
        if (intent.getStringExtra("id") != app?.id) { setIntent(intent); recreate(); return }
        hand(intent.getStringExtra("text") ?: "")
    }

    inner class Bridge {
        @JavascriptInterface
        fun post(json: String) {
            if (json.length > MiniApps.LARGEST_MESSAGE) return
            runOnUiThread { message(json) }
        }
    }

    // One message from the page. Anything unknown or too much is dropped.
    private fun message(json: String) {
        val a = app ?: return
        val now = System.currentTimeMillis()
        if (now / 1000 != second) { second = now / 1000; heard = 0 }
        if (++heard > 50) return
        val m = ModJson.readObject(json) ?: return
        when (m["type"] as? String) {
            "say" -> {
                val line = (m["text"] as? String ?: "").replace(Regex("[\\p{Cc}\\p{Cf}\\s]+"), " ").trim().take(MiniApps.MOST_SAID)
                if (line.isNotEmpty() && now - lastSaid >= 3000) { lastSaid = now; Toast.makeText(this, a.name + ": " + line, Toast.LENGTH_LONG).show() }
            }
            "save" -> if (MiniApps.put(notes, m["key"] as? String ?: "", m["value"] as? String)) {
                try { MiniAppStore.saveNotes(this, a.id, MiniApps.encode(notes)) } catch (e: Exception) { Swallow.note(e) }
            }
            "load" -> {
                val ask = (m["ask"] as? Number)?.toInt() ?: return
                val value = notes[m["key"] as? String ?: ""]
                tellPage("{\"type\":\"loaded\",\"ask\":$ask,\"value\":" + (value?.let { MiniApps.quote(it) } ?: "null") + "}")
            }
            "close" -> finish()
            "error" -> Toast.makeText(this, a.name + ": " + (m["text"] as? String ?: "").take(200), Toast.LENGTH_SHORT).show()
        }
    }

    override fun onDestroy() {
        web?.let { it.removeJavascriptInterface("capriNative"); it.destroy() }
        web = null
        super.onDestroy()
    }
}
